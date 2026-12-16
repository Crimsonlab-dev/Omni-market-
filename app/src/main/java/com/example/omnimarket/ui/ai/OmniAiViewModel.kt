package com.example.omnimarket.ui.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.data.local.UserPreferencesRepository
import com.example.omnimarket.data.remote.OmniAiAssistant
import com.example.omnimarket.data.remote.OmniAiException
import com.example.omnimarket.domain.model.AiChatMessage
import com.example.omnimarket.domain.model.AiChatRole
import com.example.omnimarket.domain.model.AiTurnPhase
import com.example.omnimarket.domain.model.OmniAiStatus
import com.example.omnimarket.domain.model.UserPreferences
import com.example.omnimarket.domain.repository.MarketDataRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class OmniAiUiState(
    val messages: List<AiChatMessage> = emptyList(),
    val inputText: String = "",
    val isGenerating: Boolean = false,
    val isOffline: Boolean = false,
    val aiStatus: OmniAiStatus = OmniAiStatus.CONNECTED,
    val activeModelId: String? = null,
    val activeProviderLabel: String = "Auto (Recommended)",
    val configuredModelId: String = "gemini-3.8-flash",
    val turnPhase: AiTurnPhase = AiTurnPhase.IDLE,
    val errorMessage: String? = null,
    val canRetryLast: Boolean = false,
    val suggestedPrompts: List<String> = DEFAULT_PROMPTS
) {
    companion object {
        val DEFAULT_PROMPTS = listOf(
            "Why are global stock markets moving today?",
            "Compare Apple and Microsoft using app data",
            "Explain NIFTY 50 & SENSEX in Hindi (हिन्दी में समझाएं)",
            "Summarize the latest market news with source links",
            "Explain P/E ratio and company fundamentals",
            "What affects Gold, Silver, and USD/INR?"
        )
    }
}

class OmniAiViewModel(
    private val aiAssistant: OmniAiAssistant,
    private val repository: MarketDataRepository,
    initialPrompt: String? = null,
    private val preferencesRepository: UserPreferencesRepository? = null
) : ViewModel() {

    private val messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    private val inputText = MutableStateFlow(initialPrompt.orEmpty())
    private val isGenerating = MutableStateFlow(false)
    private val aiStatusOverride = MutableStateFlow<OmniAiStatus?>(null)
    private val activeModelId = MutableStateFlow<String?>(null)
    private val activeProviderLabel = MutableStateFlow<String?>(null)
    private val turnPhase = MutableStateFlow(AiTurnPhase.IDLE)
    private val errorMessage = MutableStateFlow<String?>(null)

    private var streamJob: Job? = null
    private var lastQuestionAttempted: String? = null
    @Volatile
    private var inFlightLock = false

    private val prefsFlow = preferencesRepository?.preferences ?: flowOf(UserPreferences())

    private val streamMetaFlow = combine(
        isGenerating,
        aiStatusOverride,
        activeModelId,
        activeProviderLabel,
        turnPhase
    ) { generating, overrideStatus, modelId, providerLabel, phase ->
        StreamMeta(generating, overrideStatus, modelId, providerLabel, phase)
    }

    val uiState: StateFlow<OmniAiUiState> = combine(
        messages,
        inputText,
        streamMetaFlow,
        errorMessage,
        combine(repository.marketSnapshot, prefsFlow) { snap, prefs -> snap to prefs }
    ) { msgs, input, meta, err, snapAndPrefs ->
        val (snapshot, prefs) = snapAndPrefs
        val resolvedStatus = when {
            meta.isGenerating -> OmniAiStatus.PROCESSING
            meta.overrideStatus != null -> meta.overrideStatus
            snapshot.isOffline -> OmniAiStatus.TEMPORARILY_UNAVAILABLE
            else -> OmniAiStatus.CONNECTED
        }
        val lastIsRetryableError = msgs.lastOrNull()?.let { it.isError && it.canRetry } == true
        OmniAiUiState(
            messages = msgs,
            inputText = input,
            isGenerating = meta.isGenerating,
            isOffline = snapshot.isOffline,
            aiStatus = resolvedStatus,
            activeModelId = meta.activeModelId,
            activeProviderLabel = meta.activeProviderLabel ?: prefs.aiProviderType.label,
            configuredModelId = prefs.aiSelectedModelId,
            turnPhase = meta.turnPhase,
            errorMessage = err,
            canRetryLast = lastIsRetryableError && !meta.isGenerating
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = OmniAiUiState(inputText = initialPrompt.orEmpty())
    )

    fun updateInput(text: String) {
        inputText.value = text
    }

    fun clearConversation() {
        streamJob?.cancel()
        inFlightLock = false
        isGenerating.value = false
        aiStatusOverride.value = null
        activeModelId.value = null
        activeProviderLabel.value = null
        turnPhase.value = AiTurnPhase.IDLE
        errorMessage.value = null
        lastQuestionAttempted = null
        messages.value = emptyList()
    }

    fun cancelGeneration() {
        if (!isGenerating.value) return
        streamJob?.cancel()
        inFlightLock = false
        isGenerating.value = false
        aiStatusOverride.value = null
        turnPhase.value = AiTurnPhase.IDLE
        messages.value = messages.value.mapNotNull { item ->
            if (item.isStreaming) {
                if (item.content.isBlank()) null
                else item.copy(isStreaming = false, content = "${item.content}\n\n[Generation stopped]")
            } else {
                item
            }
        }
    }

    fun sendSuggestedPrompt(prompt: String) {
        if (inFlightLock || isGenerating.value) return
        inputText.value = prompt
        sendCurrentPrompt()
    }

    fun sendCurrentPrompt() {
        val question = inputText.value.trim()
        if (question.isEmpty() || inFlightLock || isGenerating.value) return
        executePrompt(question = question, isRetry = false)
    }

    fun retryLastFailedPrompt() {
        if (inFlightLock || isGenerating.value) return
        val retryQuestion = lastQuestionAttempted
            ?: messages.value.lastOrNull { it.role == AiChatRole.USER }?.content
            ?: return

        val cleanedHistory = if (messages.value.lastOrNull()?.isError == true) {
            messages.value.dropLast(1)
        } else {
            messages.value
        }
        val baseHistory = if (cleanedHistory.lastOrNull()?.role == AiChatRole.USER &&
            cleanedHistory.lastOrNull()?.content == retryQuestion
        ) {
            cleanedHistory.dropLast(1)
        } else {
            cleanedHistory
        }
        messages.value = baseHistory
        executePrompt(question = retryQuestion, isRetry = true)
    }

    fun regenerateLastResponse() {
        if (inFlightLock || isGenerating.value) return
        val current = messages.value
        val lastUserIdx = current.indexOfLast { it.role == AiChatRole.USER }
        if (lastUserIdx < 0) return
        val prompt = current[lastUserIdx].content
        messages.value = current.take(lastUserIdx)
        executePrompt(question = prompt, isRetry = true)
    }

    private fun executePrompt(question: String, isRetry: Boolean) {
        inFlightLock = true
        lastQuestionAttempted = question
        val priorHistory = messages.value
        val userMsg = AiChatMessage(
            id = "u_${UUID.randomUUID()}",
            role = AiChatRole.USER,
            content = question,
            timestampEpochMs = System.currentTimeMillis()
        )
        val assistantMsgId = "a_${UUID.randomUUID()}"
        val placeholderMsg = AiChatMessage(
            id = assistantMsgId,
            role = AiChatRole.ASSISTANT,
            content = "",
            timestampEpochMs = System.currentTimeMillis(),
            isStreaming = true
        )

        if (!isRetry) inputText.value = ""
        errorMessage.value = null
        aiStatusOverride.value = null
        activeModelId.value = null
        turnPhase.value = AiTurnPhase.CONNECTING
        isGenerating.value = true
        messages.value = priorHistory + userMsg + placeholderMsg

        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            try {
                turnPhase.value = AiTurnPhase.RETRIEVING_DATA
                val contextSummary = withContext(Dispatchers.Default) {
                    buildGroundedMarketContext(question)
                }
                turnPhase.value = AiTurnPhase.THINKING
                aiAssistant.askQuestionStream(
                    question = question,
                    marketContext = contextSummary,
                    history = priorHistory,
                    bypassCache = isRetry
                ).collect { chunk ->
                    activeModelId.value = chunk.modelId
                    if (!chunk.providerLabel.isNullOrBlank()) {
                        activeProviderLabel.value = chunk.providerLabel
                    }
                    turnPhase.value = chunk.phase
                    messages.value = messages.value.map { item ->
                        if (item.id == assistantMsgId) {
                            item.copy(
                                content = chunk.accumulatedText,
                                isStreaming = true,
                                modelUsed = chunk.modelId,
                                providerUsed = chunk.providerLabel
                            )
                        } else {
                            item
                        }
                    }
                }
                aiStatusOverride.value = OmniAiStatus.CONNECTED
                turnPhase.value = AiTurnPhase.COMPLETED
                messages.value = messages.value.map { item ->
                    if (item.id == assistantMsgId) {
                        item.copy(
                            isStreaming = false,
                            isError = false,
                            canRetry = false,
                            timestampEpochMs = System.currentTimeMillis()
                        )
                    } else {
                        item
                    }
                }
            } catch (e: CancellationException) {
                turnPhase.value = AiTurnPhase.IDLE
                throw e
            } catch (e: Exception) {
                val aiEx = e as? OmniAiException
                val errText = aiEx?.message ?: e.localizedMessage ?: "Unable to get a response from Omni AI."
                val targetStatus = aiEx?.targetStatus ?: OmniAiStatus.TEMPORARILY_UNAVAILABLE
                val canRetry = aiEx?.isRetryableManually ?: true

                aiStatusOverride.value = targetStatus
                turnPhase.value = AiTurnPhase.FAILED
                errorMessage.value = errText
                messages.value = messages.value.map { item ->
                    if (item.id == assistantMsgId) {
                        item.copy(
                            content = errText,
                            isStreaming = false,
                            isError = true,
                            canRetry = canRetry,
                            timestampEpochMs = System.currentTimeMillis()
                        )
                    } else {
                        item
                    }
                }
            } finally {
                isGenerating.value = false
                inFlightLock = false
            }
        }
    }

    private suspend fun buildGroundedMarketContext(question: String): String {
        val snapshot = repository.marketSnapshot.first()
        val newsFeed = repository.newsFeedState.first()
        val qLower = question.lowercase()
        val matchedAssets = snapshot.assets.filter { asset ->
            val cleanSym = asset.symbol.substringBefore('.').removePrefix("^").lowercase()
            qLower.contains(asset.symbol.lowercase()) ||
                (cleanSym.length >= 2 && qLower.contains(cleanSym)) ||
                qLower.contains(asset.name.lowercase())
        }
        val prioritizedAssets = (matchedAssets + snapshot.assets).distinctBy { it.id }.take(10)

        return buildString {
            appendLine("Offline=${snapshot.isOffline}; Updated=${MarketFormatters.formatTimestamp(snapshot.lastUpdatedEpochMs)}; FX=${snapshot.fxProviderName}")
            appendLine("Quotes:")
            prioritizedAssets.forEach { asset ->
                val price = MarketFormatters.formatPrice(asset.currentPrice, asset.currencyCode)
                val pct = MarketFormatters.formatPercentChange(asset.changePercent)
                val vol = MarketFormatters.formatCompactNumber(asset.volume)
                appendLine(
                    "- ${asset.symbol} (${asset.name}, ${asset.exchangeOrSource}): $price ($pct), Vol $vol [${asset.dataStatus.label}]"
                )
            }
            if (newsFeed.articles.isNotEmpty()) {
                appendLine("Headlines:")
                newsFeed.articles.take(4).forEach { article ->
                    appendLine("- [${article.sourceName}] ${article.title} (${article.articleUrl})")
                }
            }
        }
    }

    private data class StreamMeta(
        val isGenerating: Boolean,
        val overrideStatus: OmniAiStatus?,
        val activeModelId: String?,
        val activeProviderLabel: String?,
        val turnPhase: AiTurnPhase
    )

    class Factory(
        private val aiAssistant: OmniAiAssistant,
        private val repository: MarketDataRepository,
        private val initialPrompt: String? = null,
        private val preferencesRepository: UserPreferencesRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OmniAiViewModel(aiAssistant, repository, initialPrompt, preferencesRepository) as T
        }
    }
}
