package com.example.omnimarket

import com.example.omnimarket.data.remote.AiFailureType
import com.example.omnimarket.data.remote.AiModelStreamingClient
import com.example.omnimarket.data.remote.AiStreamChunk
import com.example.omnimarket.data.remote.ConfigurableOmniAiAssistant
import com.example.omnimarket.data.remote.FirebaseOmniAiAssistant
import com.example.omnimarket.data.remote.OmniAiAssistant
import com.example.omnimarket.data.remote.OmniAiException
import com.example.omnimarket.domain.model.AiChatMessage
import com.example.omnimarket.domain.model.AiChatRole
import com.example.omnimarket.domain.model.AiProviderConfig
import com.example.omnimarket.domain.model.AiProviderType
import com.example.omnimarket.domain.model.ChartTimeframe
import com.example.omnimarket.domain.model.CurrencyConversionRecord
import com.example.omnimarket.domain.model.DirectoryPageResult
import com.example.omnimarket.domain.model.FxRatesResult
import com.example.omnimarket.domain.model.HistoricalChartResult
import com.example.omnimarket.domain.model.InstrumentSuggestion
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketCountry
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.MarketSnapshot
import com.example.omnimarket.domain.model.NewsArticle
import com.example.omnimarket.domain.model.NewsCategory
import com.example.omnimarket.domain.model.OmniAiStatus
import com.example.omnimarket.domain.model.RecentSearchItem
import com.example.omnimarket.domain.model.WatchlistEntry
import com.example.omnimarket.domain.repository.MarketDataRepository
import com.example.omnimarket.domain.repository.NewsFeedState
import com.example.omnimarket.ui.ai.OmniAiViewModel
import com.google.firebase.ai.type.Content
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OmniAiReliabilityTest {

    private val testScheduler = kotlinx.coroutines.test.TestCoroutineScheduler()
    private val testDispatcher = UnconfinedTestDispatcher(testScheduler)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `primary model retries transient 503 with exponential backoff and succeeds on third attempt`() = runTest {
        val calls = mutableListOf<String>()
        val client = object : AiModelStreamingClient {
            override fun streamContent(modelName: String, input: List<Content>): Flow<String> = flow {
                calls += modelName
                if (calls.size < 3) {
                    throw RuntimeException("HTTP 503: This model is currently experiencing high demand.")
                }
                emit("NIFTY 50 closed higher ")
                emit("on bank strength.")
            }
        }
        val assistant = FirebaseOmniAiAssistant(
            client = client,
            backoffDelaysMs = listOf(0L, 0L),
            requestTimeoutMs = 5_000L
        )

        val chunks = assistant.askQuestionStream("Explain NIFTY 50", "Context", emptyList()).toList()
        assertEquals(listOf("gemini-3.8-flash", "gemini-3.8-flash", "gemini-3.8-flash"), calls)
        assertEquals("NIFTY 50 closed higher on bank strength.", chunks.last().accumulatedText)
        assertEquals("gemini-3.8-flash", chunks.last().modelId)
    }

    @Test
    fun `primary 503 exhaustion fails over to verified fallback gemini-3-5-flash-lite`() = runTest {
        val calls = mutableListOf<String>()
        val client = object : AiModelStreamingClient {
            override fun streamContent(modelName: String, input: List<Content>): Flow<String> = flow {
                calls += modelName
                if (modelName == FirebaseOmniAiAssistant.PRIMARY_MODEL_ID) {
                    throw RuntimeException("503 Service Unavailable - overloaded")
                }
                emit("Fallback explanation ready.")
            }
        }
        val assistant = FirebaseOmniAiAssistant(
            client = client,
            backoffDelaysMs = listOf(0L, 0L),
            requestTimeoutMs = 5_000L
        )

        val chunks = assistant.askQuestionStream("Explain DAX", "Context", emptyList()).toList()
        assertEquals(
            listOf(
                "gemini-3.8-flash",
                "gemini-3.8-flash",
                "gemini-3.8-flash",
                "gemini-3.5-flash-lite"
            ),
            calls
        )
        assertEquals("gemini-3.5-flash-lite", chunks.last().modelId)
        assertEquals("Fallback explanation ready.", chunks.last().accumulatedText)
    }

    @Test
    fun `429 quota on primary fails over once to gemini-3-5-flash-lite and caches cooldown`() = runTest {
        val calls = mutableListOf<String>()
        var fakeNow = 1_000L
        val client = object : AiModelStreamingClient {
            override fun streamContent(modelName: String, input: List<Content>): Flow<String> = flow {
                calls += modelName
                if (modelName == FirebaseOmniAiAssistant.PRIMARY_MODEL_ID) {
                    throw RuntimeException("HTTP 429 RESOURCE_EXHAUSTED quota exceeded")
                }
                emit("Served by flash-lite")
            }
        }
        val assistant = FirebaseOmniAiAssistant(
            client = client,
            backoffDelaysMs = listOf(0L, 0L),
            requestTimeoutMs = 5_000L,
            quotaCooldownMs = 60_000L,
            clockMs = { fakeNow }
        )

        val first = assistant.askQuestionStream("Summarize market news", "Context", emptyList()).toList()
        assertEquals("gemini-3.5-flash-lite", first.last().modelId)
        assertEquals("Served by flash-lite", first.last().accumulatedText)

        // Subsequent call during 60s cooldown routes directly to flash-lite without hitting primary 429 again
        fakeNow += 5_000L
        val second = assistant.askQuestionStream("Explain Apple", "Context", emptyList()).toList()
        assertEquals("gemini-3.5-flash-lite", second.last().modelId)
        assertEquals(
            listOf("gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-3.5-flash-lite"),
            calls
        )
    }

    @Test
    fun `429 quota on both primary and fallback stops cleanly and maps to TEMPORARILY_UNAVAILABLE`() = runTest {
        val calls = mutableListOf<String>()
        val client = object : AiModelStreamingClient {
            override fun streamContent(modelName: String, input: List<Content>): Flow<String> = flow {
                calls += modelName
                throw RuntimeException("HTTP 429 RESOURCE_EXHAUSTED quota exceeded")
            }
        }
        val assistant = FirebaseOmniAiAssistant(
            client = client,
            backoffDelaysMs = listOf(0L, 0L),
            requestTimeoutMs = 5_000L
        )

        var thrown: OmniAiException? = null
        try {
            assistant.askQuestionStream("Summarize market news", "Context", emptyList()).toList()
        } catch (e: OmniAiException) {
            thrown = e
        }

        assertEquals(listOf("gemini-3.8-flash", "gemini-3.5-flash-lite"), calls)
        assertEquals(AiFailureType.QUOTA_EXCEEDED, thrown?.failureType)
        assertEquals(OmniAiStatus.TEMPORARILY_UNAVAILABLE, thrown?.targetStatus)
        assertTrue(thrown?.isRetryableManually == true)
    }

    @Test
    fun `403 App Check and 404 invalid model never retry and map to CONFIGURATION_REQUIRED`() = runTest {
        var authCalls = 0
        val authClient = object : AiModelStreamingClient {
            override fun streamContent(modelName: String, input: List<Content>): Flow<String> = flow {
                authCalls++
                throw RuntimeException("HTTP 403 App Check token rejected")
            }
        }
        val authAssistant = FirebaseOmniAiAssistant(authClient, backoffDelaysMs = listOf(0L, 0L))
        var authErr: OmniAiException? = null
        try {
            authAssistant.askQuestionStream("Hello", "Context", emptyList()).toList()
        } catch (e: OmniAiException) {
            authErr = e
        }
        assertEquals(1, authCalls)
        assertEquals(AiFailureType.AUTH_OR_CONFIG, authErr?.failureType)
        assertEquals(OmniAiStatus.CONFIGURATION_REQUIRED, authErr?.targetStatus)

        var modelCalls = 0
        val invalidModelClient = object : AiModelStreamingClient {
            override fun streamContent(modelName: String, input: List<Content>): Flow<String> = flow {
                modelCalls++
                throw RuntimeException("HTTP 404 model_not_found")
            }
        }
        val modelAssistant = FirebaseOmniAiAssistant(invalidModelClient, backoffDelaysMs = listOf(0L, 0L))
        var modelErr: OmniAiException? = null
        try {
            modelAssistant.askQuestionStream("Hello", "Context", emptyList()).toList()
        } catch (e: OmniAiException) {
            modelErr = e
        }
        assertEquals(1, modelCalls)
        assertEquals(AiFailureType.AUTH_OR_CONFIG, modelErr?.failureType)
        assertEquals(OmniAiStatus.CONFIGURATION_REQUIRED, modelErr?.targetStatus)
        assertFalse(modelErr?.isRetryableManually ?: true)
    }

    @Test
    fun `network IOException with unavailable message fails fast as NETWORK without 503 retry`() = runTest {
        var calls = 0
        val netClient = object : AiModelStreamingClient {
            override fun streamContent(modelName: String, input: List<Content>): Flow<String> = flow {
                calls++
                throw java.io.IOException("Network is unavailable")
            }
        }
        val assistant = FirebaseOmniAiAssistant(netClient, backoffDelaysMs = listOf(0L, 0L))
        var netErr: OmniAiException? = null
        try {
            assistant.askQuestionStream("Explain Gold", "Context", emptyList()).toList()
        } catch (e: OmniAiException) {
            netErr = e
        }
        assertEquals(1, calls)
        assertEquals(AiFailureType.NETWORK, netErr?.failureType)
        assertEquals(OmniAiStatus.TEMPORARILY_UNAVAILABLE, netErr?.targetStatus)
    }

    @Test
    fun `OmniAiViewModel blocks duplicate send, supports cancellation, and retries cleanly preserving history`() = runTest(testScheduler) {
        val gate = CompletableDeferred<Unit>()
        var invocationCount = 0
        var shouldFail = true

        val assistant = object : OmniAiAssistant {
            override fun askQuestionStream(
                question: String,
                marketContext: String,
                history: List<AiChatMessage>
            ): Flow<AiStreamChunk> = flow {
                invocationCount++
                if (invocationCount == 1) {
                    emit(AiStreamChunk("Partial insight", "gemini-3.8-flash"))
                    gate.await()
                } else if (shouldFail) {
                    throw OmniAiException(
                        failureType = AiFailureType.TRANSIENT_OVERLOAD,
                        targetStatus = OmniAiStatus.TEMPORARILY_UNAVAILABLE,
                        message = "Temporary spike",
                        isRetryableManually = true
                    )
                } else {
                    emit(AiStreamChunk("Recovered answer in Hindi: निफ्टी 50 मजबूत रहा।", "gemini-3.5-flash-lite"))
                }
            }
        }

        val vm = OmniAiViewModel(assistant, MinimalAiRepo())
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        // 1. Duplicate send guard while streaming + cancellation
        vm.updateInput("First question")
        vm.sendCurrentPrompt()
        vm.updateInput("Duplicate while generating")
        vm.sendCurrentPrompt() // must be ignored while inFlight
        assertEquals(1, invocationCount)
        assertEquals(OmniAiStatus.PROCESSING, vm.uiState.value.aiStatus)

        vm.cancelGeneration()
        assertFalse(vm.uiState.value.isGenerating)
        assertTrue(vm.uiState.value.messages.last().content.contains("[Generation stopped]"))

        // 2. Failure followed by manual Retry preserves history without duplicating user bubble
        vm.updateInput("Second question")
        vm.sendCurrentPrompt()
        assertEquals(2, invocationCount)
        assertEquals(OmniAiStatus.TEMPORARILY_UNAVAILABLE, vm.uiState.value.aiStatus)
        assertTrue(vm.uiState.value.canRetryLast)
        assertEquals(4, vm.uiState.value.messages.size) // u1, a1, u2, err2

        shouldFail = false
        vm.retryLastFailedPrompt()
        assertEquals(3, invocationCount)
        assertEquals(OmniAiStatus.CONNECTED, vm.uiState.value.aiStatus)
        assertEquals(4, vm.uiState.value.messages.size) // u1, a1, u2, recovered a2
        assertFalse(vm.uiState.value.messages.last().isError)
        assertEquals("gemini-3.5-flash-lite", vm.uiState.value.activeModelId)

        gate.complete(Unit)
        job.cancel()
    }

    @Test
    fun `ConfigurableOmniAiAssistant parses SSE deltas, models, redacts keys, and enforces HTTPS`() {
        val streamJson = """{"choices":[{"delta":{"content":"NIFTY 50 "}}]}"""
        val fallbackChoiceJson = """{"choices":[{"message":{"content":"Full choice body"}}]}"""
        assertEquals("NIFTY 50 ", ConfigurableOmniAiAssistant.parseOpenAiSseDelta(streamJson))
        assertEquals("Full choice body", ConfigurableOmniAiAssistant.parseOpenAiSseDelta(fallbackChoiceJson))

        val modelsRaw = """{"data":[{"id":"gpt-4o"},{"id":"gpt-4o-mini"},{"id":"gpt-4o"}]}"""
        assertEquals(listOf("gpt-4o", "gpt-4o-mini"), ConfigurableOmniAiAssistant.parseOpenAiModelsJson(modelsRaw))

        val secret = "sk-test-super-secret-999"
        val redacted = ConfigurableOmniAiAssistant.redactSecret("Bearer $secret rejected", secret)
        assertFalse(redacted.contains(secret))
        assertTrue(redacted.contains("[REDACTED]"))

        assertEquals(
            "https://openrouter.ai/api/v1",
            ConfigurableOmniAiAssistant.resolveOpenAiBaseUrl(
                AiProviderConfig(
                    providerType = AiProviderType.OPENAI_COMPATIBLE,
                    customEndpointUrl = "https://openrouter.ai/api/v1/"
                )
            )
        )
        assertEquals(
            "http://127.0.0.1:11434/v1",
            ConfigurableOmniAiAssistant.resolveOpenAiBaseUrl(
                AiProviderConfig(
                    providerType = AiProviderType.OPENAI_COMPATIBLE,
                    customEndpointUrl = "http://127.0.0.1:11434/v1"
                )
            )
        )

        var rejectedPlainHttp = false
        try {
            ConfigurableOmniAiAssistant.resolveOpenAiBaseUrl(
                AiProviderConfig(
                    providerType = AiProviderType.OPENAI_COMPATIBLE,
                    customEndpointUrl = "http://example.com/v1"
                )
            )
        } catch (e: OmniAiException) {
            rejectedPlainHttp = e.failureType == AiFailureType.AUTH_OR_CONFIG
        }
        assertTrue(rejectedPlainHttp)
    }

    @Test
    fun `AI assistant removes deprecated gemini-2_5 models and supports AiPerformanceMode cache with bypass`() = runTest {
        assertFalse(FirebaseOmniAiAssistant.PRIMARY_MODEL_ID.contains("2.5"))
        assertFalse(FirebaseOmniAiAssistant.FALLBACK_MODEL_ID.contains("2.5"))

        var calls = 0
        val client = object : AiModelStreamingClient {
            override fun streamContent(modelName: String, input: List<Content>): Flow<String> = flow {
                calls++
                emit("Response #$calls")
            }

            override fun streamContent(
                modelName: String,
                input: List<Content>,
                temperature: Float,
                maxOutputTokens: Int
            ): Flow<String> = flow {
                calls++
                emit("Response #$calls")
            }
        }
        val fb = FirebaseOmniAiAssistant(client = client, backoffDelaysMs = listOf(0L))
        val context = android.content.ContextWrapper(
            androidx.test.core.app.ApplicationProvider.getApplicationContext()
        )
        val prefsRepo = com.example.omnimarket.data.local.UserPreferencesRepository(context)
        prefsRepo.setAiPerformanceMode(com.example.omnimarket.domain.model.AiPerformanceMode.FAST)
        val creds = com.example.omnimarket.core.security.AiCredentialsStore(context)
        var now = 10_000L
        val assistant = ConfigurableOmniAiAssistant(
            okHttpClient = okhttp3.OkHttpClient(),
            credentialsStore = creds,
            preferencesRepository = prefsRepo,
            firebaseAssistant = fb,
            clockMs = { now }
        )

        val discovered = assistant.discoverModels(AiProviderConfig(providerType = AiProviderType.AUTO)).getOrThrow()
        assertTrue(discovered.none { it.contains("gemini-2.5") })

        val first = assistant.askQuestionStream("What is NIFTY 50?", "NIFTY 24200", emptyList(), bypassCache = false).toList()
        assertEquals("Response #1", first.last().accumulatedText)
        assertEquals(1, calls)

        // Cached hit within 90s TTL should NOT invoke underlying model again
        now += 5_000L
        val cached = assistant.askQuestionStream("What is NIFTY 50?", "NIFTY 24200", emptyList(), bypassCache = false).toList()
        assertEquals("Response #1", cached.last().accumulatedText)
        assertTrue(cached.last().providerLabel.contains("Cached"))
        assertEquals(1, calls)

        // bypassCache = true forces fresh regeneration
        val regenerated = assistant.askQuestionStream("What is NIFTY 50?", "NIFTY 24200", emptyList(), bypassCache = true).toList()
        assertEquals("Response #2", regenerated.last().accumulatedText)
        assertEquals(2, calls)
    }

    private class MinimalAiRepo : MarketDataRepository {
        override val marketSnapshot = MutableStateFlow(MarketSnapshot())
        override val watchlistEntries = MutableStateFlow<List<WatchlistEntry>>(emptyList())
        override val recentlyViewedAssetIds = MutableStateFlow<List<String>>(emptyList())
        override val newsFeedState = MutableStateFlow(NewsFeedState())
        override val conversionHistory = MutableStateFlow<List<CurrencyConversionRecord>>(emptyList())
        override val recentSearches = MutableStateFlow<List<RecentSearchItem>>(emptyList())

        override suspend fun refreshAllMarkets(force: Boolean) {}
        override suspend fun refreshCategory(category: MarketCategory, force: Boolean) {}
        override suspend fun refreshCountryStocks(country: MarketCountry, force: Boolean) {}
        override suspend fun loadCountryDirectoryPage(country: MarketCountry, exchangeCode: String?, page: Int, pageSize: Int) =
            Result.success(DirectoryPageResult(emptyList(), page, pageSize, 0, false, "Test"))
        override suspend fun searchDirectory(query: String, country: MarketCountry?, exchangeCode: String?, page: Int, pageSize: Int) =
            Result.success(DirectoryPageResult(emptyList(), page, pageSize, 0, false, "Test"))
        override suspend fun fetchSearchSuggestions(query: String, country: MarketCountry?) =
            Result.success(emptyList<InstrumentSuggestion>())
        override suspend fun recordRecentSearch(
            symbol: String,
            name: String,
            countryName: String?,
            exchangeCode: String?
        ) {}
        override suspend fun clearRecentSearches() {}
        override suspend fun lookupStockSymbol(querySymbol: String): Result<MarketAsset> =
            Result.failure(UnsupportedOperationException())
        override suspend fun getAssetById(assetId: String): MarketAsset? = null
        override suspend fun getHistoricalChart(asset: MarketAsset, timeframe: ChartTimeframe) =
            HistoricalChartResult(emptyList(), MarketDataStatus.DELAYED, "Test", 0L)
        override suspend fun refreshFxRatesForConverter(force: Boolean) =
            Result.success(FxRatesResult(mapOf("USD" to 1.0), "Test", MarketDataStatus.DELAYED, 0L))
        override suspend fun saveConversionRecord(record: CurrencyConversionRecord) {}
        override suspend fun clearConversionHistory() {}
        override suspend fun refreshNews(category: NewsCategory, tickerQuery: String?, force: Boolean) {}
        override suspend fun toggleNewsBookmark(articleId: String): Boolean = false
        override suspend fun getNewsArticleById(articleId: String): NewsArticle? = null
        override suspend fun addToWatchlist(asset: MarketAsset) {}
        override suspend fun removeFromWatchlist(assetId: String) {}
        override suspend fun moveWatchlistItem(assetId: String, moveUp: Boolean) {}
        override suspend fun recordAssetView(assetId: String) {}
        override suspend fun clearCachedData() {}
    }
}
