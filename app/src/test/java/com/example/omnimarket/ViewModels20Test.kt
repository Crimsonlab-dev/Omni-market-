package com.example.omnimarket

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.omnimarket.data.local.UserPreferencesRepository
import com.example.omnimarket.data.remote.AiFailureType
import com.example.omnimarket.data.remote.AiStreamChunk
import com.example.omnimarket.data.remote.OmniAiAssistant
import com.example.omnimarket.data.remote.OmniAiException
import com.example.omnimarket.domain.model.AiChatMessage
import com.example.omnimarket.domain.model.AiChatRole
import com.example.omnimarket.domain.model.ChartTimeframe
import com.example.omnimarket.domain.model.CurrencyConversionRecord
import com.example.omnimarket.domain.model.DirectoryPageResult
import com.example.omnimarket.domain.model.DisplayCurrency
import com.example.omnimarket.domain.model.FxRatesResult
import com.example.omnimarket.domain.model.HistoricalChartResult
import com.example.omnimarket.domain.model.HomeDashboardSection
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
import com.example.omnimarket.domain.model.StockSubFilter
import com.example.omnimarket.domain.model.WatchlistEntry
import com.example.omnimarket.domain.repository.MarketDataRepository
import com.example.omnimarket.domain.repository.NewsFeedState
import com.example.omnimarket.ui.ai.OmniAiViewModel
import com.example.omnimarket.ui.converter.CurrencyConverterViewModel
import com.example.omnimarket.ui.home.HomeViewModel
import com.example.omnimarket.ui.markets.MarketsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ViewModels20Test {

    private val testScheduler = kotlinx.coroutines.test.TestCoroutineScheduler()
    private val testDispatcher = UnconfinedTestDispatcher(testScheduler)
    private lateinit var preferencesRepository: UserPreferencesRepository

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        preferencesRepository = UserPreferencesRepository(context)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `MarketsViewModel filters by country, exchange, sub-filter, and debounced search query`() = runTest(testScheduler) {
        val repo = FakeMarketDataRepository()
        val vm = MarketsViewModel(repo, preferencesRepository, MarketCategory.STOCKS)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        // Wait until DataStore preferences + repository snapshot have emitted into uiState
        vm.uiState.first { it.assets.isNotEmpty() }

        vm.selectCountry(MarketCountry.INDIA)
        val indiaState = vm.uiState.first { it.selectedCountry == MarketCountry.INDIA }
        assertEquals(listOf("NSE", "BSE"), indiaState.availableExchanges.map { it.code })
        assertTrue(indiaState.assets.isNotEmpty())
        assertTrue(indiaState.assets.all { it.countryCode == "IN" })

        vm.selectExchange("NSE")
        val nseState = vm.uiState.first { it.selectedExchangeCode == "NSE" }
        assertTrue(nseState.assets.isNotEmpty())
        assertTrue(nseState.assets.all { it.exchangeCode == "NSE" })

        vm.selectStockSubFilter(StockSubFilter.INDICES)
        val indicesState = vm.uiState.first { it.selectedStockSubFilter == StockSubFilter.INDICES }
        assertEquals(listOf("^NSEI"), indicesState.assets.map { it.symbol })

        vm.selectStockSubFilter(StockSubFilter.GAINERS)
        val gainersState = vm.uiState.first { it.selectedStockSubFilter == StockSubFilter.GAINERS }
        assertTrue(gainersState.assets.isNotEmpty())
        assertTrue(gainersState.assets.all { (it.changePercent ?: 0.0) > 0.0 })

        vm.selectStockSubFilter(StockSubFilter.ALL)
        vm.updateSearchQuery("Reliance")
        advanceTimeBy(300)
        testScheduler.runCurrent()
        val searchState = vm.uiState.first { it.assets.map { a -> a.symbol } == listOf("RELIANCE.NS") }
        assertEquals(listOf("RELIANCE.NS"), searchState.assets.map { it.symbol })

        collectJob.cancel()
    }

    @Test
    fun `CurrencyConverterViewModel validates input, swaps currencies, and persists history`() = runTest {
        val repo = FakeMarketDataRepository()
        val vm = CurrencyConverterViewModel(repo)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        vm.updateAmount("100..5a")
        assertEquals("100.5", vm.uiState.value.amountInput)
        assertEquals(84.5, vm.uiState.value.exchangeRate!!, 0.001)
        assertEquals(8492.25, vm.uiState.value.convertedAmount!!, 0.1)

        vm.saveCurrentConversion()
        assertEquals(1, vm.uiState.value.history.size)

        vm.swapCurrencies()
        assertEquals(DisplayCurrency.INR, vm.uiState.value.fromCurrency)
        assertEquals(DisplayCurrency.USD, vm.uiState.value.toCurrency)

        vm.clearAmount()
        assertEquals("", vm.uiState.value.amountInput)
        assertNull(vm.uiState.value.convertedAmount)

        vm.clearHistory()
        assertEquals(0, vm.uiState.value.history.size)

        collectJob.cancel()
    }

    @Test
    fun `HomeViewModel persists customizable dashboard sections and resets to defaults`() = runTest(testScheduler) {
        val repo = FakeMarketDataRepository()
        val vm = HomeViewModel(repo, preferencesRepository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        val initial = vm.uiState.first { it.countryShortcuts.isNotEmpty() }
        assertEquals(12, initial.countryShortcuts.size)
        assertTrue(HomeDashboardSection.TOP_MOVERS in initial.hiddenSections)

        vm.setSectionVisible(HomeDashboardSection.TOP_MOVERS, true)
        val shownMovers = vm.uiState.first { HomeDashboardSection.TOP_MOVERS !in it.hiddenSections }
        assertFalse(HomeDashboardSection.TOP_MOVERS in shownMovers.hiddenSections)

        vm.setSectionVisible(HomeDashboardSection.MARKET_NEWS, false)
        val hiddenNews = vm.uiState.first { HomeDashboardSection.MARKET_NEWS in it.hiddenSections }
        assertTrue(HomeDashboardSection.MARKET_NEWS in hiddenNews.hiddenSections)

        vm.resetDashboardLayout()
        val resetState = vm.uiState.first {
            HomeDashboardSection.MARKET_NEWS !in it.hiddenSections &&
                HomeDashboardSection.TOP_MOVERS in it.hiddenSections
        }
        assertEquals(setOf(HomeDashboardSection.TOP_MOVERS), resetState.hiddenSections)

        collectJob.cancel()
    }

    @Test
    fun `OmniAiViewModel streams grounded responses and propagates real errors without mocking`() = runTest {
        val repo = FakeMarketDataRepository()
        var capturedContext = ""
        val streamingAssistant = object : OmniAiAssistant {
            override fun askQuestionStream(
                question: String,
                marketContext: String,
                history: List<AiChatMessage>
            ): Flow<AiStreamChunk> = flow {
                capturedContext = marketContext
                emit(AiStreamChunk("NIFTY 50 tracks ", "gemini-3.8-flash"))
                emit(AiStreamChunk("NIFTY 50 tracks 50 large NSE stocks.", "gemini-3.8-flash"))
            }
        }

        val vm = OmniAiViewModel(streamingAssistant, repo)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        vm.sendSuggestedPrompt("Explain NIFTY 50")
        val messages = vm.uiState.value.messages
        assertEquals(2, messages.size)
        assertEquals(AiChatRole.USER, messages[0].role)
        assertEquals(AiChatRole.ASSISTANT, messages[1].role)
        assertEquals("NIFTY 50 tracks 50 large NSE stocks.", messages[1].content)
        assertEquals("gemini-3.8-flash", messages[1].modelUsed)
        assertFalse(messages[1].isStreaming)
        assertFalse(messages[1].isError)
        assertTrue(capturedContext.contains("^NSEI"))
        assertTrue(capturedContext.contains("India stocks hit record high"))

        // Error case: verify transparent error state propagation + CONFIGURATION_REQUIRED status
        val failingAssistant = object : OmniAiAssistant {
            override fun askQuestionStream(
                question: String,
                marketContext: String,
                history: List<AiChatMessage>
            ): Flow<AiStreamChunk> = flow {
                throw OmniAiException(
                    failureType = AiFailureType.AUTH_OR_CONFIG,
                    targetStatus = OmniAiStatus.CONFIGURATION_REQUIRED,
                    message = "App Check failed (HTTP 403)",
                    isRetryableManually = true
                )
            }
        }
        val failingVm = OmniAiViewModel(failingAssistant, repo)
        val failJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            failingVm.uiState.collect {}
        }
        failingVm.sendSuggestedPrompt("Why is market down?")
        val failMessages = failingVm.uiState.value.messages
        assertEquals(2, failMessages.size)
        assertTrue(failMessages[1].isError)
        assertEquals("App Check failed (HTTP 403)", failMessages[1].content)
        assertEquals(OmniAiStatus.CONFIGURATION_REQUIRED, failingVm.uiState.value.aiStatus)

        collectJob.cancel()
        failJob.cancel()
    }

    private class FakeMarketDataRepository : MarketDataRepository {
        private val sampleAssets = listOf(
            MarketAsset(
                id = "stock_^NSEI", symbol = "^NSEI", name = "NIFTY 50",
                category = MarketCategory.STOCKS, currentPrice = 24250.0,
                previousClose = 24100.0, changePercent = 0.62,
                currencyCode = "INR", exchangeOrSource = "NSE",
                supportedTimeframes = listOf(ChartTimeframe.D1),
                dataStatus = MarketDataStatus.DELAYED, providerName = "Yahoo",
                lastUpdatedEpochMs = 1_762_940_000_000L,
                countryCode = "IN", countryName = "India", exchangeCode = "NSE",
                isIndex = true, isMostActive = true
            ),
            MarketAsset(
                id = "stock_RELIANCE.NS", symbol = "RELIANCE.NS", name = "Reliance Industries",
                category = MarketCategory.STOCKS, currentPrice = 1280.0,
                previousClose = 1290.0, changePercent = -0.78,
                currencyCode = "INR", exchangeOrSource = "NSE",
                supportedTimeframes = listOf(ChartTimeframe.D1),
                dataStatus = MarketDataStatus.DELAYED, providerName = "Yahoo",
                lastUpdatedEpochMs = 1_762_940_000_000L,
                countryCode = "IN", countryName = "India", exchangeCode = "NSE",
                isIndex = false, isMostActive = true
            ),
            MarketAsset(
                id = "stock_^BSESN", symbol = "^BSESN", name = "BSE SENSEX",
                category = MarketCategory.STOCKS, currentPrice = 79500.0,
                previousClose = 79200.0, changePercent = 0.38,
                currencyCode = "INR", exchangeOrSource = "BSE",
                supportedTimeframes = listOf(ChartTimeframe.D1),
                dataStatus = MarketDataStatus.DELAYED, providerName = "Yahoo",
                lastUpdatedEpochMs = 1_762_940_000_000L,
                countryCode = "IN", countryName = "India", exchangeCode = "BSE",
                isIndex = true
            ),
            MarketAsset(
                id = "stock_AAPL", symbol = "AAPL", name = "Apple Inc.",
                category = MarketCategory.STOCKS, currentPrice = 225.0,
                previousClose = 220.0, changePercent = 2.27,
                currencyCode = "USD", exchangeOrSource = "NASDAQ",
                supportedTimeframes = listOf(ChartTimeframe.D1),
                dataStatus = MarketDataStatus.DELAYED, providerName = "Yahoo",
                lastUpdatedEpochMs = 1_762_940_000_000L,
                countryCode = "US", countryName = "United States", exchangeCode = "NASDAQ"
            )
        )

        override val marketSnapshot = MutableStateFlow(
            MarketSnapshot(
                assets = sampleAssets,
                fxRatesFromUsd = mapOf("USD" to 1.0, "INR" to 84.5, "EUR" to 0.92),
                fxProviderName = "ExchangeRate-API",
                fxStatus = MarketDataStatus.DELAYED,
                fxUpdatedEpochMs = 1_762_940_000_000L,
                lastUpdatedEpochMs = 1_762_940_000_000L
            )
        )
        override val watchlistEntries = MutableStateFlow<List<WatchlistEntry>>(emptyList())
        override val recentlyViewedAssetIds = MutableStateFlow<List<String>>(emptyList())
        override val newsFeedState = MutableStateFlow(
            NewsFeedState(
                articles = listOf(
                    NewsArticle(
                        id = "n1",
                        title = "India stocks hit record high",
                        summary = "Banking shares led gains.",
                        sourceName = "Reuters",
                        publishedAtEpochMs = 1_762_940_000_000L,
                        articleUrl = "https://example.com/1",
                        category = NewsCategory.INDIA
                    )
                )
            )
        )
        override val conversionHistory = MutableStateFlow<List<CurrencyConversionRecord>>(emptyList())
        override val recentSearches = MutableStateFlow<List<RecentSearchItem>>(emptyList())

        override suspend fun refreshAllMarkets(force: Boolean) {}
        override suspend fun refreshCategory(category: MarketCategory, force: Boolean) {}
        override suspend fun refreshCountryStocks(country: MarketCountry, force: Boolean) {}
        override suspend fun loadCountryDirectoryPage(
            country: MarketCountry,
            exchangeCode: String?,
            page: Int,
            pageSize: Int
        ): Result<DirectoryPageResult> {
            val filtered = sampleAssets.filter {
                it.countryCode == country.code &&
                    (exchangeCode == null || it.exchangeCode.equals(exchangeCode, ignoreCase = true))
            }
            return Result.success(
                DirectoryPageResult(
                    items = filtered,
                    page = page,
                    pageSize = pageSize,
                    totalCandidates = filtered.size,
                    hasMorePages = false,
                    providerName = "Test Stocks"
                )
            )
        }
        override suspend fun searchDirectory(
            query: String,
            country: MarketCountry?,
            exchangeCode: String?,
            page: Int,
            pageSize: Int
        ): Result<DirectoryPageResult> {
            val filtered = sampleAssets.filter {
                (country == null || it.countryCode == country.code) &&
                    (exchangeCode == null || it.exchangeCode.equals(exchangeCode, ignoreCase = true)) &&
                    (it.symbol.contains(query, ignoreCase = true) || it.name.contains(query, ignoreCase = true))
            }
            return Result.success(
                DirectoryPageResult(
                    items = filtered,
                    page = page,
                    pageSize = pageSize,
                    totalCandidates = filtered.size,
                    hasMorePages = false,
                    providerName = "Test Stocks"
                )
            )
        }
        override suspend fun fetchSearchSuggestions(
            query: String,
            country: MarketCountry?
        ): Result<List<InstrumentSuggestion>> = Result.success(
            sampleAssets.filter {
                (country == null || it.countryCode == country.code) &&
                    (it.symbol.contains(query, ignoreCase = true) || it.name.contains(query, ignoreCase = true))
            }.map {
                InstrumentSuggestion(
                    symbol = it.symbol,
                    name = it.name,
                    exchangeCode = it.exchangeCode ?: it.exchangeOrSource,
                    countryName = it.countryName,
                    quoteType = if (it.isIndex) "INDEX" else "EQUITY"
                )
            }
        )
        override suspend fun recordRecentSearch(
            symbol: String,
            name: String,
            countryName: String?,
            exchangeCode: String?
        ) {
            val item = RecentSearchItem(
                symbol = symbol,
                name = name,
                countryName = countryName,
                exchangeCode = exchangeCode,
                searchedAtEpochMs = System.currentTimeMillis()
            )
            recentSearches.value = (listOf(item) + recentSearches.value.filterNot { it.symbol == symbol }).take(10)
        }
        override suspend fun clearRecentSearches() {
            recentSearches.value = emptyList()
        }
        override suspend fun lookupStockSymbol(querySymbol: String): Result<MarketAsset> =
            Result.failure(UnsupportedOperationException())
        override suspend fun getAssetById(assetId: String): MarketAsset? =
            sampleAssets.firstOrNull { it.id == assetId }
        override suspend fun getHistoricalChart(asset: MarketAsset, timeframe: ChartTimeframe) =
            HistoricalChartResult(emptyList(), MarketDataStatus.DELAYED, "Test", 0L)
        override suspend fun refreshFxRatesForConverter(force: Boolean) =
            Result.success(
                FxRatesResult(
                    ratesFromUsd = marketSnapshot.value.fxRatesFromUsd,
                    providerName = "ExchangeRate-API",
                    dataStatus = MarketDataStatus.DELAYED,
                    updatedAtEpochMs = 1_762_940_000_000L
                )
            )
        override suspend fun saveConversionRecord(record: CurrencyConversionRecord) {
            conversionHistory.value = listOf(record.copy(id = (conversionHistory.value.size + 1).toLong())) + conversionHistory.value
        }
        override suspend fun clearConversionHistory() {
            conversionHistory.value = emptyList()
        }
        override suspend fun refreshNews(category: NewsCategory, tickerQuery: String?, force: Boolean) {}
        override suspend fun toggleNewsBookmark(articleId: String): Boolean {
            var nextState = false
            newsFeedState.value = newsFeedState.value.copy(
                articles = newsFeedState.value.articles.map {
                    if (it.id == articleId) {
                        nextState = !it.isBookmarked
                        it.copy(isBookmarked = nextState)
                    } else {
                        it
                    }
                }
            )
            return nextState
        }
        override suspend fun getNewsArticleById(articleId: String): NewsArticle? =
            newsFeedState.value.articles.firstOrNull { it.id == articleId }
        override suspend fun addToWatchlist(asset: MarketAsset) {}
        override suspend fun removeFromWatchlist(assetId: String) {}
        override suspend fun moveWatchlistItem(assetId: String, moveUp: Boolean) {}
        override suspend fun recordAssetView(assetId: String) {}
        override suspend fun clearCachedData() {}
    }
}
