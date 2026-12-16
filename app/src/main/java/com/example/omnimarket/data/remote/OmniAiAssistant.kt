package com.example.omnimarket.data.remote

import android.util.Log
import com.example.omnimarket.core.security.AiCredentialsStore
import com.example.omnimarket.data.local.UserPreferencesRepository
import com.example.omnimarket.domain.model.AiChatMessage
import com.example.omnimarket.domain.model.AiChatRole
import com.example.omnimarket.domain.model.AiPerformanceMode
import com.example.omnimarket.domain.model.AiProviderConfig
import com.example.omnimarket.domain.model.AiProviderType
import com.example.omnimarket.domain.model.AiResponseLength
import com.example.omnimarket.domain.model.AiTurnPhase
import com.example.omnimarket.domain.model.OmniAiStatus
import java.util.concurrent.ConcurrentHashMap
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException

data class AiStreamChunk(
    val accumulatedText: String,
    val modelId: String,
    val providerLabel: String = "Firebase AI",
    val phase: AiTurnPhase = AiTurnPhase.STREAMING
)

enum class AiFailureType {
    TRANSIENT_OVERLOAD,
    QUOTA_EXCEEDED,
    AUTH_OR_CONFIG,
    NETWORK,
    TIMEOUT,
    UNKNOWN
}

class OmniAiException(
    val failureType: AiFailureType,
    val targetStatus: OmniAiStatus,
    override val message: String,
    val isRetryableManually: Boolean = true,
    cause: Throwable? = null
) : IllegalStateException(message, cause)

interface AiModelStreamingClient {
    fun streamContent(modelName: String, input: List<Content>): Flow<String>
    fun streamContent(
        modelName: String,
        input: List<Content>,
        temperature: Float,
        maxOutputTokens: Int
    ): Flow<String> = streamContent(modelName, input)
}

interface OmniAiAssistant {
    fun askQuestionStream(
        question: String,
        marketContext: String,
        history: List<AiChatMessage>
    ): Flow<AiStreamChunk>

    fun askQuestionStream(
        question: String,
        marketContext: String,
        history: List<AiChatMessage>,
        bypassCache: Boolean
    ): Flow<AiStreamChunk> = askQuestionStream(question, marketContext, history)

    suspend fun discoverModels(config: AiProviderConfig): Result<List<String>> =
        Result.success(
            listOf(
                FirebaseOmniAiAssistant.PRIMARY_MODEL_ID,
                FirebaseOmniAiAssistant.FALLBACK_MODEL_ID
            )
        )

    suspend fun testConnection(config: AiProviderConfig): Result<String> =
        Result.success("Firebase AI Logic ready (${FirebaseOmniAiAssistant.PRIMARY_MODEL_ID})")
}

private class FirebaseAiModelClient(
    private val systemPromptText: String
) : AiModelStreamingClient {

    private fun buildModel(modelName: String, temperature: Float?, maxTokens: Int?) =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(systemPromptText) },
            generationConfig = if (temperature != null || maxTokens != null) {
                generationConfig {
                    if (temperature != null) this.temperature = temperature
                    if (maxTokens != null) this.maxOutputTokens = maxTokens
                }
            } else {
                null
            }
        )

    private val primaryModel by lazy {
        buildModel(FirebaseOmniAiAssistant.PRIMARY_MODEL_ID, null, null)
    }

    private val fallbackModel by lazy {
        buildModel(FirebaseOmniAiAssistant.FALLBACK_MODEL_ID, null, null)
    }

    override fun streamContent(modelName: String, input: List<Content>): Flow<String> =
        streamInternal(modelName, input, temperature = null, maxOutputTokens = null)

    override fun streamContent(
        modelName: String,
        input: List<Content>,
        temperature: Float,
        maxOutputTokens: Int
    ): Flow<String> = streamInternal(modelName, input, temperature, maxOutputTokens)

    private fun streamInternal(
        modelName: String,
        input: List<Content>,
        temperature: Float?,
        maxOutputTokens: Int?
    ): Flow<String> = flow {
        val model = when {
            temperature != null || maxOutputTokens != null -> {
                if (modelName !in FirebaseOmniAiAssistant.VERIFIED_SUPPORTED_MODELS) {
                    throw OmniAiException(
                        failureType = AiFailureType.AUTH_OR_CONFIG,
                        targetStatus = OmniAiStatus.CONFIGURATION_REQUIRED,
                        message = "Unsupported AI model ID configured: $modelName",
                        isRetryableManually = false
                    )
                }
                buildModel(modelName, temperature, maxOutputTokens)
            }
            modelName == FirebaseOmniAiAssistant.PRIMARY_MODEL_ID -> primaryModel
            modelName == FirebaseOmniAiAssistant.FALLBACK_MODEL_ID -> fallbackModel
            else -> throw OmniAiException(
                failureType = AiFailureType.AUTH_OR_CONFIG,
                targetStatus = OmniAiStatus.CONFIGURATION_REQUIRED,
                message = "Unsupported AI model ID configured: $modelName",
                isRetryableManually = false
            )
        }
        model.generateContentStream(input).collect { chunk ->
            val piece = chunk.text.orEmpty()
            if (piece.isNotEmpty()) emit(piece)
        }
    }
}

/**
 * Reliable Firebase AI Logic assistant featuring:
 * - Verified primary model (`gemini-3.8-flash`) and verified fast fallback (`gemini-3.5-flash-lite`)
 * - Exponential backoff for temporary 503 / high-demand spikes (max 2 retries on primary)
 * - Separate 429 quota, 401/403 App Check/auth, and invalid model handling (no infinite retries)
 * - Bilingual English & Hindi support grounded in retrieved app quotes and news links
 */
class FirebaseOmniAiAssistant(
    private val client: AiModelStreamingClient = FirebaseAiModelClient(SYSTEM_INSTRUCTIONS),
    private val backoffDelaysMs: List<Long> = listOf(1_000L, 2_500L),
    private val requestTimeoutMs: Long = 55_000L,
    private val quotaCooldownMs: Long = 60_000L,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) : OmniAiAssistant {

    @Volatile
    private var primaryQuotaCooldownUntilMs: Long = 0L

    companion object {
        private const val TAG = "OmniAiAssistant"
        const val PRIMARY_MODEL_ID = "gemini-3.8-flash"
        const val FALLBACK_MODEL_ID = "gemini-3.5-flash-lite"

        val VERIFIED_SUPPORTED_MODELS = setOf(PRIMARY_MODEL_ID, FALLBACK_MODEL_ID)

        val SYSTEM_INSTRUCTIONS = """
            You are Omni AI, the educational global financial market observer assistant inside the OmniMarket Android app.
            Follow these rules strictly:
            1. Observation & Education Only: Never provide personalized financial advice, buy/sell recommendations, brokerage actions, or guaranteed price targets.
            2. Grounding & Honesty: Distinguish clearly between "Retrieved Market Data" (quotes, timestamps, currencies, and data statuses such as LIVE, DELAYED, CACHED, DEMO, UNAVAILABLE supplied in context) and "Educational Interpretation".
            3. Never Fabricate: Never invent current prices, ticker values, market movements, news events, or URLs not present in the context. If live data for an instrument is missing or UNAVAILABLE, state that clearly.
            4. Capabilities:
               - Explain global stock market, index, forex, gold, and silver movements.
               - Explain financial terminology and company fundamentals clearly.
               - Summarize retrieved financial news and compare companies using available data.
               - Provide verified source URLs from the retrieved news/provider context whenever referencing retrieved news or external data sources.
            5. Language Support (English & Hindi): Reply in the same language as the user's question (English or Hindi/Devanagari). If the user asks in Hindi or requests a Hindi explanation, respond cleanly in clear Hindi while keeping ticker symbols and currency codes accurate.
        """.trimIndent()
    }

    override fun askQuestionStream(
        question: String,
        marketContext: String,
        history: List<AiChatMessage>
    ): Flow<AiStreamChunk> = askWithOptions(
        question = question,
        marketContext = marketContext,
        history = history,
        preferredModelId = PRIMARY_MODEL_ID,
        allowFallback = true,
        providerLabel = "Firebase AI Logic",
        temperature = null,
        maxOutputTokens = null,
        streamingEnabled = true
    )

    fun askWithOptions(
        question: String,
        marketContext: String,
        history: List<AiChatMessage>,
        preferredModelId: String = PRIMARY_MODEL_ID,
        allowFallback: Boolean = true,
        providerLabel: String = "Firebase AI Logic",
        temperature: Float? = null,
        maxOutputTokens: Int? = null,
        streamingEnabled: Boolean = true,
        timeoutOverrideMs: Long? = null,
        maxRetriesOverride: Int? = null
    ): Flow<AiStreamChunk> = flow {
        val trimmedQuestion = question.trim()
        require(trimmedQuestion.isNotEmpty()) { "Please enter a question for Omni AI." }

        val historyContents = history
            .filter { !it.isError && it.content.isNotBlank() && !it.isStreaming }
            .takeLast(6)
            .map { msg ->
                val roleName = if (msg.role == AiChatRole.USER) "user" else "model"
                content(roleName) { text(msg.content) }
            }

        val groundedPrompt = buildGroundedPrompt(trimmedQuestion, marketContext)
        val fullInput = historyContents + content("user") { text(groundedPrompt) }

        val targetModel = if (preferredModelId in VERIFIED_SUPPORTED_MODELS) {
            preferredModelId
        } else {
            PRIMARY_MODEL_ID
        }

        val effectiveTimeoutMs = timeoutOverrideMs ?: requestTimeoutMs
        var lastException: OmniAiException? = null
        val isPrimaryInQuotaCooldown =
            targetModel == PRIMARY_MODEL_ID && allowFallback && clockMs() < primaryQuotaCooldownUntilMs

        if (!isPrimaryInQuotaCooldown) {
            val maxPrimaryAttempts = 1 + (maxRetriesOverride ?: backoffDelaysMs.size).coerceIn(0, 2)
            for (attempt in 0 until maxPrimaryAttempts) {
                var streamedAny = false
                val accumulated = StringBuilder()
                try {
                    withTimeout(effectiveTimeoutMs) {
                        val source = if (temperature != null || maxOutputTokens != null) {
                            client.streamContent(
                                modelName = targetModel,
                                input = fullInput,
                                temperature = temperature ?: 0.4f,
                                maxOutputTokens = maxOutputTokens ?: AiResponseLength.BALANCED.maxOutputTokens
                            )
                        } else {
                            client.streamContent(targetModel, fullInput)
                        }
                        source.collect { piece ->
                            if (piece.isNotEmpty()) {
                                streamedAny = true
                                accumulated.append(piece)
                                if (streamingEnabled) {
                                    emit(
                                        AiStreamChunk(
                                            accumulatedText = accumulated.toString(),
                                            modelId = targetModel,
                                            providerLabel = providerLabel,
                                            phase = AiTurnPhase.STREAMING
                                        )
                                    )
                                }
                            }
                        }
                    }
                    if (accumulated.isNotBlank()) {
                        if (!streamingEnabled) {
                            emit(
                                AiStreamChunk(
                                    accumulatedText = accumulated.toString(),
                                    modelId = targetModel,
                                    providerLabel = providerLabel,
                                    phase = AiTurnPhase.COMPLETED
                                )
                            )
                        }
                        return@flow
                    }
                    throw OmniAiException(
                        failureType = AiFailureType.UNKNOWN,
                        targetStatus = OmniAiStatus.TEMPORARILY_UNAVAILABLE,
                        message = "Omni AI returned an empty response. Please try again."
                    )
                } catch (e: CancellationException) {
                    if (e is TimeoutCancellationException) {
                        val mapped = OmniAiException(
                            failureType = AiFailureType.TIMEOUT,
                            targetStatus = OmniAiStatus.TEMPORARILY_UNAVAILABLE,
                            message = "Request timed out while waiting for $targetModel.",
                            cause = e
                        )
                        lastException = mapped
                        Log.w(TAG, "Primary model timed out on attempt ${attempt + 1}", e)
                        break
                    }
                    throw e
                } catch (e: Exception) {
                    val classified = classifyException(e, targetModel)
                    lastException = classified
                    Log.e(TAG, "Attempt ${attempt + 1} failed [${classified.failureType}]", e)

                    if (streamedAny ||
                        classified.failureType == AiFailureType.AUTH_OR_CONFIG ||
                        classified.failureType == AiFailureType.NETWORK
                    ) {
                        throw classified
                    }

                    if (classified.failureType == AiFailureType.QUOTA_EXCEEDED) {
                        if (targetModel == PRIMARY_MODEL_ID) {
                            primaryQuotaCooldownUntilMs = clockMs() + quotaCooldownMs
                        }
                        Log.w(TAG, "$targetModel hit quota limit; failing over if allowed")
                        break
                    }

                    val delayMs = backoffDelaysMs.getOrNull(attempt)
                    if (attempt < maxPrimaryAttempts - 1 && delayMs != null) {
                        delay(delayMs)
                    }
                }
            }
        } else {
            Log.d(TAG, "Primary model in quota cooldown; routing directly to $FALLBACK_MODEL_ID")
        }

        val primaryErr = lastException
        val shouldTryFallback = allowFallback && targetModel != FALLBACK_MODEL_ID && (
            isPrimaryInQuotaCooldown || (
                primaryErr != null &&
                    (primaryErr.failureType == AiFailureType.TRANSIENT_OVERLOAD ||
                        primaryErr.failureType == AiFailureType.TIMEOUT ||
                        primaryErr.failureType == AiFailureType.QUOTA_EXCEEDED)
                )
            )

        if (shouldTryFallback) {
            Log.w(TAG, "Using verified high-volume model $FALLBACK_MODEL_ID")
            val fallbackAccumulated = StringBuilder()
            try {
                withTimeout(effectiveTimeoutMs) {
                    val source = if (temperature != null || maxOutputTokens != null) {
                        client.streamContent(
                            modelName = FALLBACK_MODEL_ID,
                            input = fullInput,
                            temperature = temperature ?: 0.4f,
                            maxOutputTokens = maxOutputTokens ?: AiResponseLength.BALANCED.maxOutputTokens
                        )
                    } else {
                        client.streamContent(FALLBACK_MODEL_ID, fullInput)
                    }
                    source.collect { piece ->
                        if (piece.isNotEmpty()) {
                            fallbackAccumulated.append(piece)
                            if (streamingEnabled) {
                                emit(
                                    AiStreamChunk(
                                        accumulatedText = fallbackAccumulated.toString(),
                                        modelId = FALLBACK_MODEL_ID,
                                        providerLabel = providerLabel,
                                        phase = AiTurnPhase.STREAMING
                                    )
                                )
                            }
                        }
                    }
                }
                if (fallbackAccumulated.isNotBlank()) {
                    if (!streamingEnabled) {
                        emit(
                            AiStreamChunk(
                                accumulatedText = fallbackAccumulated.toString(),
                                modelId = FALLBACK_MODEL_ID,
                                providerLabel = providerLabel,
                                phase = AiTurnPhase.COMPLETED
                            )
                        )
                    }
                    return@flow
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    throw OmniAiException(
                        failureType = AiFailureType.TIMEOUT,
                        targetStatus = OmniAiStatus.TEMPORARILY_UNAVAILABLE,
                        message = "Both $PRIMARY_MODEL_ID and fallback $FALLBACK_MODEL_ID timed out. Please tap Retry.",
                        cause = e
                    )
                }
                throw e
            } catch (e: Exception) {
                val fallbackClassified = classifyException(e, FALLBACK_MODEL_ID)
                Log.e(TAG, "Verified fallback $FALLBACK_MODEL_ID failed [${fallbackClassified.failureType}]", e)
                throw fallbackClassified
            }
        }

        throw (lastException ?: OmniAiException(
            failureType = AiFailureType.UNKNOWN,
            targetStatus = OmniAiStatus.TEMPORARILY_UNAVAILABLE,
            message = "Omni AI is temporarily unavailable. Please tap Retry."
        ))
    }

    internal fun classifyException(error: Throwable, modelId: String): OmniAiException {
        if (error is OmniAiException) return error

        val raw = buildString {
            append(error::class.java.simpleName)
            append(": ")
            append(error.message.orEmpty())
            error.cause?.let {
                append(" | ")
                append(it::class.java.simpleName)
                append(": ")
                append(it.message.orEmpty())
            }
        }
        val lower = raw.lowercase()

        return when {
            lower.contains("403") ||
                lower.contains("401") ||
                lower.contains("app check") ||
                lower.contains("appcheck") ||
                lower.contains("permission_denied") ||
                lower.contains("unauthenticated") ||
                lower.contains("firebase app") ||
                lower.contains("api key") -> OmniAiException(
                failureType = AiFailureType.AUTH_OR_CONFIG,
                targetStatus = OmniAiStatus.CONFIGURATION_REQUIRED,
                message = "AI security check (Firebase App Check) or authentication failed. Launch the app from AI Studio or verify your provider credentials in Settings.",
                isRetryableManually = true,
                cause = error
            )

            lower.contains("404") ||
                lower.contains("not found") ||
                lower.contains("invalid model") ||
                lower.contains("unsupported model") ||
                lower.contains("model_not_found") -> OmniAiException(
                failureType = AiFailureType.AUTH_OR_CONFIG,
                targetStatus = OmniAiStatus.CONFIGURATION_REQUIRED,
                message = "Configured AI model '$modelId' is unavailable or not enabled for this provider.",
                isRetryableManually = false,
                cause = error
            )

            lower.contains("429") ||
                lower.contains("quota") ||
                lower.contains("resource_exhausted") ||
                lower.contains("rate limit") ||
                lower.contains("too many requests") -> OmniAiException(
                failureType = AiFailureType.QUOTA_EXCEEDED,
                targetStatus = OmniAiStatus.TEMPORARILY_UNAVAILABLE,
                message = "AI request limit reached on both $PRIMARY_MODEL_ID and $FALLBACK_MODEL_ID (HTTP 429). Wait ~30-60 seconds, then tap Retry.",
                isRetryableManually = true,
                cause = error
            )

            error is UnknownHostException ||
                (error is IOException && error !is SocketTimeoutException) ||
                lower.contains("unable to resolve host") ||
                lower.contains("network") ||
                lower.contains("failed to connect") ||
                lower.contains("connection reset") ||
                lower.contains("no address associated") -> OmniAiException(
                failureType = AiFailureType.NETWORK,
                targetStatus = OmniAiStatus.TEMPORARILY_UNAVAILABLE,
                message = "Internet connection is unavailable. Check your connection and tap Retry.",
                isRetryableManually = true,
                cause = error
            )

            lower.contains("503") ||
                lower.contains("high demand") ||
                lower.contains("overloaded") ||
                lower.contains("service unavailable") ||
                lower.contains("unavailable") ||
                lower.contains("try again later") ||
                error is SocketTimeoutException -> OmniAiException(
                failureType = AiFailureType.TRANSIENT_OVERLOAD,
                targetStatus = OmniAiStatus.TEMPORARILY_UNAVAILABLE,
                message = "Both $PRIMARY_MODEL_ID and fallback $FALLBACK_MODEL_ID are experiencing temporary high demand. Your chat history is saved — please tap Retry in a moment.",
                isRetryableManually = true,
                cause = error
            )

            else -> OmniAiException(
                failureType = AiFailureType.UNKNOWN,
                targetStatus = OmniAiStatus.TEMPORARILY_UNAVAILABLE,
                message = error.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Omni AI could not complete your request. Please tap Retry.",
                isRetryableManually = true,
                cause = error
            )
        }
    }
}

internal fun buildGroundedPrompt(question: String, marketContext: String): String = buildString {
    appendLine("=== RETRIEVED APP MARKET & NEWS SNAPSHOT ===")
    appendLine(marketContext.ifBlank { "No live quotes loaded yet." })
    appendLine("=== USER QUESTION ===")
    append(question.trim())
}

/**
 * Multi-provider assistant routing Auto (Firebase AI Logic), Google Gemini (Firebase or optional key),
 * Lightweight/Fast (Gemini 3.5 Flash-Lite), OpenAI, and custom OpenAI-compatible APIs.
 */
class ConfigurableOmniAiAssistant(
    private val okHttpClient: OkHttpClient,
    private val credentialsStore: AiCredentialsStore,
    private val preferencesRepository: UserPreferencesRepository,
    private val firebaseAssistant: FirebaseOmniAiAssistant = FirebaseOmniAiAssistant(),
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) : OmniAiAssistant {

    private data class CachedAiResponse(
        val text: String,
        val modelId: String,
        val providerLabel: String,
        val cachedAtEpochMs: Long
    )

    private val responseCache = ConcurrentHashMap<String, CachedAiResponse>()

    override fun askQuestionStream(
        question: String,
        marketContext: String,
        history: List<AiChatMessage>
    ): Flow<AiStreamChunk> = askQuestionStream(
        question = question,
        marketContext = marketContext,
        history = history,
        bypassCache = false
    )

    override fun askQuestionStream(
        question: String,
        marketContext: String,
        history: List<AiChatMessage>,
        bypassCache: Boolean
    ): Flow<AiStreamChunk> = flow {
        val prefs = preferencesRepository.preferences.first()
        val apiKey = credentialsStore.getApiKey(prefs.aiProviderType)
        val perfMode = prefs.aiPerformanceMode
        val config = AiProviderConfig(
            providerType = prefs.aiProviderType,
            selectedModelId = prefs.aiSelectedModelId.ifBlank { FirebaseOmniAiAssistant.PRIMARY_MODEL_ID },
            customEndpointUrl = prefs.aiCustomEndpointUrl,
            apiKey = apiKey,
            streamingEnabled = prefs.aiStreamingEnabled,
            responseLength = prefs.aiResponseLength,
            temperature = prefs.aiTemperature,
            performanceMode = perfMode
        )

        val resolvedMaxTokens = when (perfMode) {
            AiPerformanceMode.FAST -> minOf(config.responseLength.maxOutputTokens, perfMode.maxTokensCap)
            AiPerformanceMode.BALANCED -> minOf(config.responseLength.maxOutputTokens, perfMode.maxTokensCap)
            AiPerformanceMode.DEEP_ANALYSIS -> maxOf(config.responseLength.maxOutputTokens, 1536)
        }
        val effectiveModelForKey = when {
            config.providerType == AiProviderType.FAST_LIGHTWEIGHT -> FirebaseOmniAiAssistant.FALLBACK_MODEL_ID
            perfMode == AiPerformanceMode.FAST &&
                (config.providerType == AiProviderType.AUTO ||
                    (config.providerType == AiProviderType.GOOGLE_GEMINI && config.apiKey.isBlank())) ->
                FirebaseOmniAiAssistant.FALLBACK_MODEL_ID
            else -> config.selectedModelId
        }
        val historyHash = history
            .filter { !it.isError && it.content.isNotBlank() && !it.isStreaming }
            .takeLast(6)
            .joinToString("|") { "${it.role.name}:${it.content.hashCode()}" }
            .hashCode()
        val cacheKey = "${config.providerType.name}|$effectiveModelForKey|${perfMode.name}|${config.responseLength.name}|${question.trim().lowercase()}|${marketContext.hashCode()}|$historyHash"

        if (!bypassCache) {
            val cached = responseCache[cacheKey]
            if (cached != null && (clockMs() - cached.cachedAtEpochMs) < RESPONSE_CACHE_TTL_MS) {
                emit(
                    AiStreamChunk(
                        accumulatedText = cached.text,
                        modelId = cached.modelId,
                        providerLabel = "${cached.providerLabel} · Cached",
                        phase = AiTurnPhase.COMPLETED
                    )
                )
                return@flow
            }
        }

        var lastChunk: AiStreamChunk? = null
        val sourceFlow: Flow<AiStreamChunk> = when (config.providerType) {
            AiProviderType.AUTO -> {
                val targetAutoModel = if (perfMode == AiPerformanceMode.FAST) {
                    FirebaseOmniAiAssistant.FALLBACK_MODEL_ID
                } else {
                    FirebaseOmniAiAssistant.PRIMARY_MODEL_ID
                }
                firebaseAssistant.askWithOptions(
                    question = question,
                    marketContext = marketContext,
                    history = history,
                    preferredModelId = targetAutoModel,
                    allowFallback = targetAutoModel == FirebaseOmniAiAssistant.PRIMARY_MODEL_ID,
                    providerLabel = "Auto · Firebase AI",
                    temperature = config.temperature,
                    maxOutputTokens = resolvedMaxTokens,
                    streamingEnabled = config.streamingEnabled,
                    timeoutOverrideMs = perfMode.timeoutMs,
                    maxRetriesOverride = perfMode.maxRetries
                )
            }

            AiProviderType.FAST_LIGHTWEIGHT -> {
                firebaseAssistant.askWithOptions(
                    question = question,
                    marketContext = marketContext,
                    history = history,
                    preferredModelId = FirebaseOmniAiAssistant.FALLBACK_MODEL_ID,
                    allowFallback = false,
                    providerLabel = "Lightweight Cloud",
                    temperature = config.temperature,
                    maxOutputTokens = resolvedMaxTokens,
                    streamingEnabled = config.streamingEnabled,
                    timeoutOverrideMs = perfMode.timeoutMs,
                    maxRetriesOverride = perfMode.maxRetries
                )
            }

            AiProviderType.GOOGLE_GEMINI -> {
                if (config.apiKey.isNotBlank()) {
                    streamGeminiWithUserKey(
                        question = question,
                        marketContext = marketContext,
                        history = history,
                        config = config,
                        maxOutputTokens = resolvedMaxTokens,
                        timeoutMs = perfMode.timeoutMs
                    )
                } else {
                    val targetModel = if (perfMode == AiPerformanceMode.FAST) {
                        FirebaseOmniAiAssistant.FALLBACK_MODEL_ID
                    } else {
                        config.selectedModelId
                    }
                    firebaseAssistant.askWithOptions(
                        question = question,
                        marketContext = marketContext,
                        history = history,
                        preferredModelId = targetModel,
                        allowFallback = true,
                        providerLabel = "Google Gemini",
                        temperature = config.temperature,
                        maxOutputTokens = resolvedMaxTokens,
                        streamingEnabled = config.streamingEnabled,
                        timeoutOverrideMs = perfMode.timeoutMs,
                        maxRetriesOverride = perfMode.maxRetries
                    )
                }
            }

            AiProviderType.OPENAI, AiProviderType.OPENAI_COMPATIBLE -> {
                streamOpenAiCompatible(
                    question = question,
                    marketContext = marketContext,
                    history = history,
                    config = config,
                    maxOutputTokens = resolvedMaxTokens,
                    timeoutMs = perfMode.timeoutMs
                )
            }
        }

        sourceFlow.collect { chunk ->
            lastChunk = chunk
            emit(chunk)
        }

        val completed = lastChunk
        if (completed != null && completed.accumulatedText.isNotBlank()) {
            if (responseCache.size >= MAX_RESPONSE_CACHE_ENTRIES) {
                val oldestKey = responseCache.entries.minByOrNull { it.value.cachedAtEpochMs }?.key
                if (oldestKey != null) responseCache.remove(oldestKey)
            }
            responseCache[cacheKey] = CachedAiResponse(
                text = completed.accumulatedText,
                modelId = completed.modelId,
                providerLabel = completed.providerLabel,
                cachedAtEpochMs = clockMs()
            )
        }
    }

    override suspend fun discoverModels(config: AiProviderConfig): Result<List<String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                when (config.providerType) {
                    AiProviderType.AUTO -> listOf(
                        FirebaseOmniAiAssistant.PRIMARY_MODEL_ID,
                        FirebaseOmniAiAssistant.FALLBACK_MODEL_ID
                    )

                    AiProviderType.FAST_LIGHTWEIGHT -> listOf(
                        FirebaseOmniAiAssistant.FALLBACK_MODEL_ID
                    )

                    AiProviderType.GOOGLE_GEMINI -> {
                        val curated = listOf(
                            FirebaseOmniAiAssistant.PRIMARY_MODEL_ID,
                            FirebaseOmniAiAssistant.FALLBACK_MODEL_ID
                        )
                        val key = config.apiKey.ifBlank { credentialsStore.getApiKey(AiProviderType.GOOGLE_GEMINI) }
                        if (key.isBlank()) {
                            curated
                        } else {
                            val req = Request.Builder()
                                .url("https://generativelanguage.googleapis.com/v1beta/models")
                                .header("x-goog-api-key", key)
                                .header("Accept", "application/json")
                                .get()
                                .build()
                            okHttpClient.newCall(req).execute().use { resp ->
                                val raw = resp.body?.string().orEmpty()
                                if (!resp.isSuccessful) {
                                    throw mapHttpError(resp.code, raw, "Google Gemini", key)
                                }
                                parseGeminiModelsJson(raw).ifEmpty { curated }
                            }
                        }
                    }

                    AiProviderType.OPENAI, AiProviderType.OPENAI_COMPATIBLE -> {
                        val key = config.apiKey.ifBlank { credentialsStore.getApiKey(config.providerType) }
                        val base = resolveOpenAiBaseUrl(config)
                        val reqBuilder = Request.Builder()
                            .url("$base/models")
                            .header("Accept", "application/json")
                            .get()
                        if (key.isNotBlank()) {
                            reqBuilder.header("Authorization", "Bearer $key")
                        }
                        okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                            val raw = resp.body?.string().orEmpty()
                            if (!resp.isSuccessful) {
                                throw mapHttpError(resp.code, raw, config.providerType.label, key)
                            }
                            parseOpenAiModelsJson(raw).also { models ->
                                if (models.isEmpty()) {
                                    throw IllegalStateException("Endpoint returned 0 chat models.")
                                }
                            }
                        }
                    }
                }
            }
        }

    override suspend fun testConnection(config: AiProviderConfig): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val startMs = clockMs()
                when (config.providerType) {
                    AiProviderType.AUTO -> {
                        val models = discoverModels(config).getOrThrow()
                        val elapsed = (clockMs() - startMs).coerceAtLeast(1L)
                        "Auto mode active via Firebase AI Logic (${models.joinToString(" + ")} fallback, ${elapsed}ms)."
                    }

                    AiProviderType.FAST_LIGHTWEIGHT -> {
                        val elapsed = (clockMs() - startMs).coerceAtLeast(1L)
                        "Lightweight Cloud active via Firebase AI Logic (${FirebaseOmniAiAssistant.FALLBACK_MODEL_ID}, ${elapsed}ms). Note: cloud-hosted, no offline model bundled."
                    }

                    AiProviderType.GOOGLE_GEMINI -> {
                        val key = config.apiKey.ifBlank { credentialsStore.getApiKey(AiProviderType.GOOGLE_GEMINI) }
                        if (key.isBlank()) {
                            val elapsed = (clockMs() - startMs).coerceAtLeast(1L)
                            "Google Gemini ready via keyless Firebase AI Logic (${config.selectedModelId}, ${elapsed}ms)."
                        } else {
                            val models = discoverModels(config.copy(apiKey = key)).getOrThrow()
                            val elapsed = (clockMs() - startMs).coerceAtLeast(1L)
                            "Gemini API key verified (${models.size} models available, ${elapsed}ms)."
                        }
                    }

                    AiProviderType.OPENAI, AiProviderType.OPENAI_COMPATIBLE -> {
                        val key = config.apiKey.ifBlank { credentialsStore.getApiKey(config.providerType) }
                        val base = resolveOpenAiBaseUrl(config)
                        if (config.providerType == AiProviderType.OPENAI && key.isBlank()) {
                            throw OmniAiException(
                                failureType = AiFailureType.AUTH_OR_CONFIG,
                                targetStatus = OmniAiStatus.CONFIGURATION_REQUIRED,
                                message = "Enter your OpenAI API key first.",
                                isRetryableManually = false
                            )
                        }
                        val models = discoverModels(config.copy(apiKey = key)).getOrThrow()
                        val elapsed = (clockMs() - startMs).coerceAtLeast(1L)
                        "Connected to $base (${models.size} models discovered, ${elapsed}ms)."
                    }
                }
            }
        }

    private fun streamOpenAiCompatible(
        question: String,
        marketContext: String,
        history: List<AiChatMessage>,
        config: AiProviderConfig,
        maxOutputTokens: Int = config.responseLength.maxOutputTokens,
        timeoutMs: Long = 60_000L
    ): Flow<AiStreamChunk> = flow {
        val baseUrl = resolveOpenAiBaseUrl(config)
        val key = config.apiKey
        if (config.providerType == AiProviderType.OPENAI && key.isBlank()) {
            throw OmniAiException(
                failureType = AiFailureType.AUTH_OR_CONFIG,
                targetStatus = OmniAiStatus.CONFIGURATION_REQUIRED,
                message = "OpenAI API key is not configured. Open Settings -> AI Assistant to add your key or switch to Auto.",
                isRetryableManually = false
            )
        }
        val modelId = config.selectedModelId.ifBlank {
            if (config.providerType == AiProviderType.OPENAI) "gpt-4o-mini" else "llama-3.3-70b-versatile"
        }

        val messagesJson = JSONArray().apply {
            put(
                JSONObject()
                    .put("role", "system")
                    .put("content", FirebaseOmniAiAssistant.SYSTEM_INSTRUCTIONS)
            )
            history
                .filter { !it.isError && it.content.isNotBlank() && !it.isStreaming }
                .takeLast(6)
                .forEach { msg ->
                    put(
                        JSONObject()
                            .put("role", if (msg.role == AiChatRole.USER) "user" else "assistant")
                            .put("content", msg.content)
                    )
                }
            put(
                JSONObject()
                    .put("role", "user")
                    .put("content", buildGroundedPrompt(question, marketContext))
            )
        }

        val payload = JSONObject()
            .put("model", modelId)
            .put("messages", messagesJson)
            .put("temperature", config.temperature.toDouble())
            .put("max_tokens", maxOutputTokens)
            .put("stream", config.streamingEnabled)

        val requestBuilder = Request.Builder()
            .url("$baseUrl/chat/completions")
            .header("Content-Type", "application/json")
            .header("Accept", if (config.streamingEnabled) "text/event-stream" else "application/json")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
        if (key.isNotBlank()) {
            requestBuilder.header("Authorization", "Bearer $key")
        }

        val providerLabel = if (config.providerType == AiProviderType.OPENAI) "OpenAI" else "Custom AI"
        val accumulated = StringBuilder()

        withTimeout(timeoutMs) {
            okHttpClient.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    val errorBody = response.body?.string().orEmpty()
                    throw mapHttpError(response.code, errorBody, providerLabel, key)
                }
                val body = response.body ?: throw OmniAiException(
                    failureType = AiFailureType.UNKNOWN,
                    targetStatus = OmniAiStatus.TEMPORARILY_UNAVAILABLE,
                    message = "$providerLabel returned an empty response body."
                )

                if (!config.streamingEnabled) {
                    val text = parseOpenAiCompletionText(body.string())
                    if (text.isBlank()) {
                        throw OmniAiException(
                            failureType = AiFailureType.UNKNOWN,
                            targetStatus = OmniAiStatus.TEMPORARILY_UNAVAILABLE,
                            message = "$providerLabel returned an empty answer."
                        )
                    }
                    emit(AiStreamChunk(text, modelId, providerLabel, AiTurnPhase.COMPLETED))
                } else {
                    val source = body.source()
                    while (!source.exhausted()) {
                        currentCoroutineContext().ensureActive()
                        val line = source.readUtf8Line() ?: break
                        if (!line.startsWith("data:")) continue
                        val data = line.removePrefix("data:").trim()
                        if (data == "[DONE]" || data.isEmpty()) {
                            if (data == "[DONE]") break
                            continue
                        }
                        val delta = parseOpenAiSseDelta(data)
                        if (delta.isNotEmpty()) {
                            accumulated.append(delta)
                            emit(
                                AiStreamChunk(
                                    accumulatedText = accumulated.toString(),
                                    modelId = modelId,
                                    providerLabel = providerLabel,
                                    phase = AiTurnPhase.STREAMING
                                )
                            )
                        }
                    }
                    if (accumulated.isBlank()) {
                        throw OmniAiException(
                            failureType = AiFailureType.UNKNOWN,
                            targetStatus = OmniAiStatus.TEMPORARILY_UNAVAILABLE,
                            message = "$providerLabel stream completed with no text."
                        )
                    }
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun streamGeminiWithUserKey(
        question: String,
        marketContext: String,
        history: List<AiChatMessage>,
        config: AiProviderConfig,
        maxOutputTokens: Int = config.responseLength.maxOutputTokens,
        timeoutMs: Long = 60_000L
    ): Flow<AiStreamChunk> = flow {
        val modelId = config.selectedModelId.ifBlank { FirebaseOmniAiAssistant.PRIMARY_MODEL_ID }
        val key = config.apiKey

        val contentsArray = JSONArray().apply {
            history
                .filter { !it.isError && it.content.isNotBlank() && !it.isStreaming }
                .takeLast(6)
                .forEach { msg ->
                    put(
                        JSONObject()
                            .put("role", if (msg.role == AiChatRole.USER) "user" else "model")
                            .put("parts", JSONArray().put(JSONObject().put("text", msg.content)))
                    )
                }
            put(
                JSONObject()
                    .put("role", "user")
                    .put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", buildGroundedPrompt(question, marketContext)))
                    )
            )
        }

        val payload = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", FirebaseOmniAiAssistant.SYSTEM_INSTRUCTIONS))
                )
            )
            .put("contents", contentsArray)
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", config.temperature.toDouble())
                    .put("maxOutputTokens", maxOutputTokens)
            )

        val endpoint = if (config.streamingEnabled) {
            "https://generativelanguage.googleapis.com/v1beta/models/$modelId:streamGenerateContent?alt=sse"
        } else {
            "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent"
        }

        val request = Request.Builder()
            .url(endpoint)
            .header("x-goog-api-key", key)
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val accumulated = StringBuilder()
        withTimeout(timeoutMs) {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw mapHttpError(response.code, response.body?.string().orEmpty(), "Gemini API", key)
                }
                val body = response.body ?: throw OmniAiException(
                    failureType = AiFailureType.UNKNOWN,
                    targetStatus = OmniAiStatus.TEMPORARILY_UNAVAILABLE,
                    message = "Gemini API returned an empty response."
                )
                if (!config.streamingEnabled) {
                    val text = parseGeminiCandidateText(body.string())
                    emit(AiStreamChunk(text, modelId, "Gemini API Key", AiTurnPhase.COMPLETED))
                } else {
                    val source = body.source()
                    while (!source.exhausted()) {
                        currentCoroutineContext().ensureActive()
                        val line = source.readUtf8Line() ?: break
                        if (!line.startsWith("data:")) continue
                        val data = line.removePrefix("data:").trim()
                        if (data.isEmpty() || data == "[DONE]") continue
                        val piece = parseGeminiCandidateText(data)
                        if (piece.isNotEmpty()) {
                            accumulated.append(piece)
                            emit(
                                AiStreamChunk(
                                    accumulatedText = accumulated.toString(),
                                    modelId = modelId,
                                    providerLabel = "Gemini API Key",
                                    phase = AiTurnPhase.STREAMING
                                )
                            )
                        }
                    }
                    if (accumulated.isBlank()) {
                        throw OmniAiException(
                            failureType = AiFailureType.UNKNOWN,
                            targetStatus = OmniAiStatus.TEMPORARILY_UNAVAILABLE,
                            message = "Gemini API returned no output."
                        )
                    }
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    companion object {
        private const val RESPONSE_CACHE_TTL_MS = 90_000L
        private const val MAX_RESPONSE_CACHE_ENTRIES = 24

        fun resolveOpenAiBaseUrl(config: AiProviderConfig): String {
            val raw = if (config.providerType == AiProviderType.OPENAI) {
                config.providerType.defaultEndpoint
            } else {
                config.customEndpointUrl.trim().ifBlank { config.providerType.defaultEndpoint }
            }.trimEnd('/')

            val uri = runCatching { URI(raw) }.getOrNull()
                ?: throw OmniAiException(
                    failureType = AiFailureType.AUTH_OR_CONFIG,
                    targetStatus = OmniAiStatus.CONFIGURATION_REQUIRED,
                    message = "Invalid AI endpoint URL.",
                    isRetryableManually = false
                )
            val scheme = uri.scheme?.lowercase().orEmpty()
            val host = uri.host?.lowercase().orEmpty()
            val isLocalHost = host == "localhost" ||
                host == "127.0.0.1" ||
                host == "10.0.2.2" ||
                host.startsWith("192.168.") ||
                host.startsWith("10.")
            if (scheme != "https" && !(scheme == "http" && isLocalHost)) {
                throw OmniAiException(
                    failureType = AiFailureType.AUTH_OR_CONFIG,
                    targetStatus = OmniAiStatus.CONFIGURATION_REQUIRED,
                    message = "Remote AI endpoints must use HTTPS (HTTP allowed only for local network servers).",
                    isRetryableManually = false
                )
            }
            return raw
        }

        fun parseOpenAiModelsJson(raw: String): List<String> = runCatching {
            val data = JSONObject(raw).optJSONArray("data") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until data.length()) {
                    val id = data.optJSONObject(i)?.optString("id")?.trim().orEmpty()
                    if (id.isNotEmpty()) add(id)
                }
            }.distinct().sorted()
        }.getOrDefault(emptyList())

        fun parseGeminiModelsJson(raw: String): List<String> = runCatching {
            val models = JSONObject(raw).optJSONArray("models") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until models.length()) {
                    val obj = models.optJSONObject(i) ?: continue
                    val methods = obj.optJSONArray("supportedGenerationMethods")?.toString().orEmpty()
                    if (!methods.contains("generateContent")) continue
                    val id = obj.optString("name").removePrefix("models/").trim()
                    if (id.isNotEmpty()) add(id)
                }
            }.distinct()
        }.getOrDefault(emptyList())

        fun parseOpenAiSseDelta(jsonLine: String): String = runCatching {
            val choices = JSONObject(jsonLine).optJSONArray("choices") ?: return@runCatching ""
            if (choices.length() == 0) return@runCatching ""
            val choice = choices.optJSONObject(0) ?: return@runCatching ""
            val delta = choice.optJSONObject("delta")
            if (delta != null) {
                delta.optString("content", "")
            } else {
                choice.optJSONObject("message")?.optString("content", "").orEmpty()
            }
        }.getOrDefault("")

        fun parseOpenAiCompletionText(raw: String): String = runCatching {
            val choices = JSONObject(raw).optJSONArray("choices") ?: return@runCatching ""
            if (choices.length() == 0) return@runCatching ""
            choices.optJSONObject(0)?.optJSONObject("message")?.optString("content", "").orEmpty()
        }.getOrDefault("")

        fun parseGeminiCandidateText(raw: String): String = runCatching {
            val candidates = JSONObject(raw).optJSONArray("candidates") ?: return@runCatching ""
            if (candidates.length() == 0) return@runCatching ""
            val parts = candidates.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts") ?: return@runCatching ""
            buildString {
                for (i in 0 until parts.length()) {
                    append(parts.optJSONObject(i)?.optString("text", "").orEmpty())
                }
            }
        }.getOrDefault("")

        fun redactSecret(text: String, secret: String): String {
            if (secret.isBlank()) return text
            return text.replace(secret, "[REDACTED]")
        }

        private fun mapHttpError(
            statusCode: Int,
            errorBody: String,
            providerLabel: String,
            secretToRedact: String
        ): OmniAiException {
            val safeSnippet = redactSecret(errorBody, secretToRedact)
                .replace(Regex("\\s+"), " ")
                .take(140)
            return when (statusCode) {
                401, 403 -> OmniAiException(
                    failureType = AiFailureType.AUTH_OR_CONFIG,
                    targetStatus = OmniAiStatus.CONFIGURATION_REQUIRED,
                    message = "$providerLabel authentication failed (HTTP $statusCode). Check your API key in Settings -> AI Assistant.",
                    isRetryableManually = false
                )

                404 -> OmniAiException(
                    failureType = AiFailureType.AUTH_OR_CONFIG,
                    targetStatus = OmniAiStatus.CONFIGURATION_REQUIRED,
                    message = "$providerLabel endpoint or model not found (HTTP 404). Verify model ID & base URL.",
                    isRetryableManually = false
                )

                429 -> OmniAiException(
                    failureType = AiFailureType.QUOTA_EXCEEDED,
                    targetStatus = OmniAiStatus.TEMPORARILY_UNAVAILABLE,
                    message = "$providerLabel rate limit or quota exceeded (HTTP 429). Wait briefly or switch provider in Settings.",
                    isRetryableManually = true
                )

                in 500..599 -> OmniAiException(
                    failureType = AiFailureType.TRANSIENT_OVERLOAD,
                    targetStatus = OmniAiStatus.TEMPORARILY_UNAVAILABLE,
                    message = "$providerLabel server is temporarily overloaded (HTTP $statusCode). Please retry.",
                    isRetryableManually = true
                )

                else -> OmniAiException(
                    failureType = AiFailureType.UNKNOWN,
                    targetStatus = OmniAiStatus.TEMPORARILY_UNAVAILABLE,
                    message = "$providerLabel request failed (HTTP $statusCode): $safeSnippet",
                    isRetryableManually = true
                )
            }
        }
    }
}
