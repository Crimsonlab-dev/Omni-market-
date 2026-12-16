package com.example.omnimarket.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.omnimarket.core.security.AiCredentialsStore
import com.example.omnimarket.data.local.UserPreferencesRepository
import com.example.omnimarket.data.remote.FirebaseOmniAiAssistant
import com.example.omnimarket.data.remote.OmniAiAssistant
import com.example.omnimarket.domain.model.AiPerformanceMode
import com.example.omnimarket.domain.model.AiProviderConfig
import com.example.omnimarket.domain.model.AiProviderType
import com.example.omnimarket.domain.model.AiResponseLength
import com.example.omnimarket.domain.model.AppThemeMode
import com.example.omnimarket.domain.model.ChartColorPreset
import com.example.omnimarket.domain.model.ChartRenderQuality
import com.example.omnimarket.domain.model.DisplayCurrency
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketChartStyle
import com.example.omnimarket.domain.model.NewsCategory
import com.example.omnimarket.domain.model.TickerSpeed
import com.example.omnimarket.domain.model.UiFontScale
import com.example.omnimarket.domain.model.UserPreferences
import com.example.omnimarket.domain.repository.MarketDataRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val cacheClearedMessage: String? = null,
    val selectedAiProvider: AiProviderType = AiProviderType.AUTO,
    val selectedAiModelId: String = FirebaseOmniAiAssistant.PRIMARY_MODEL_ID,
    val customEndpointInput: String = "",
    val apiKeyInput: String = "",
    val hasStoredKey: Boolean = false,
    val maskedKeyPreview: String = "",
    val aiStreamingEnabled: Boolean = true,
    val aiResponseLength: AiResponseLength = AiResponseLength.BALANCED,
    val aiTemperature: Float = 0.4f,
    val aiPerformanceMode: AiPerformanceMode = AiPerformanceMode.BALANCED,
    val availableAiModels: List<String> = listOf(
        FirebaseOmniAiAssistant.PRIMARY_MODEL_ID,
        FirebaseOmniAiAssistant.FALLBACK_MODEL_ID
    ),
    val isDiscoveringModels: Boolean = false,
    val isTestingAiConnection: Boolean = false,
    val aiStatusMessage: String? = null,
    val aiStatusIsError: Boolean = false
)

class SettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val marketRepository: MarketDataRepository,
    private val credentialsStore: AiCredentialsStore? = null,
    private val aiAssistant: OmniAiAssistant? = null
) : ViewModel() {

    private val cacheClearedMessage = MutableStateFlow<String?>(null)
    private val selectedAiProvider = MutableStateFlow(AiProviderType.AUTO)
    private val selectedAiModelId = MutableStateFlow(FirebaseOmniAiAssistant.PRIMARY_MODEL_ID)
    private val customEndpointInput = MutableStateFlow("")
    private val apiKeyInput = MutableStateFlow("")
    private val hasStoredKey = MutableStateFlow(false)
    private val maskedKeyPreview = MutableStateFlow("")
    private val aiStreamingEnabled = MutableStateFlow(true)
    private val aiResponseLength = MutableStateFlow(AiResponseLength.BALANCED)
    private val aiTemperature = MutableStateFlow(0.4f)
    private val aiPerformanceMode = MutableStateFlow(AiPerformanceMode.BALANCED)
    private val availableAiModels = MutableStateFlow(defaultModelsFor(AiProviderType.AUTO))
    private val isDiscoveringModels = MutableStateFlow(false)
    private val isTestingAiConnection = MutableStateFlow(false)
    private val aiStatusMessage = MutableStateFlow<String?>(null)
    private val aiStatusIsError = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            selectedAiProvider.value = prefs.aiProviderType
            selectedAiModelId.value = prefs.aiSelectedModelId.ifBlank { defaultModelFor(prefs.aiProviderType) }
            customEndpointInput.value = prefs.aiCustomEndpointUrl.ifBlank { prefs.aiProviderType.defaultEndpoint }
            aiStreamingEnabled.value = prefs.aiStreamingEnabled
            aiResponseLength.value = prefs.aiResponseLength
            aiTemperature.value = prefs.aiTemperature
            aiPerformanceMode.value = prefs.aiPerformanceMode
            availableAiModels.value = defaultModelsFor(prefs.aiProviderType)
            refreshKeyPreview(prefs.aiProviderType)
        }
    }

    private val aiDraftBundle = combine(
        combine(selectedAiProvider, selectedAiModelId, customEndpointInput, apiKeyInput) { p, m, ep, k ->
            AiFieldsA(p, m, ep, k)
        },
        combine(hasStoredKey, maskedKeyPreview, aiStreamingEnabled, aiResponseLength, aiTemperature) { has, mask, st, len, temp ->
            AiFieldsB(has, mask, st, len, temp)
        },
        combine(availableAiModels, isDiscoveringModels, isTestingAiConnection, aiStatusMessage, aiStatusIsError) { models, disc, test, msg, isErr ->
            AiFieldsC(models, disc, test, msg, isErr)
        }
    ) { a, b, c -> Triple(a, b, c) }

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferences,
        cacheClearedMessage,
        aiDraftBundle,
        aiPerformanceMode
    ) { prefs, cacheMsg, aiTriple, perfMode ->
        val (a, b, c) = aiTriple
        SettingsUiState(
            preferences = prefs,
            cacheClearedMessage = cacheMsg,
            selectedAiProvider = a.provider,
            selectedAiModelId = a.modelId,
            customEndpointInput = a.endpoint,
            apiKeyInput = a.apiKey,
            hasStoredKey = b.hasKey,
            maskedKeyPreview = b.maskedPreview,
            aiStreamingEnabled = b.streaming,
            aiResponseLength = b.length,
            aiTemperature = b.temperature,
            aiPerformanceMode = perfMode,
            availableAiModels = c.models,
            isDiscoveringModels = c.discovering,
            isTestingAiConnection = c.testing,
            aiStatusMessage = c.statusMsg,
            aiStatusIsError = c.isError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState()
    )

    // --- Section 1: Appearance ---
    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDarkTheme(enabled) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setChartStyle(style: MarketChartStyle) {
        viewModelScope.launch { preferencesRepository.setChartStyle(style) }
    }

    fun setChartColorPreset(preset: ChartColorPreset) {
        viewModelScope.launch { preferencesRepository.setChartColorPreset(preset) }
    }

    fun setFontScale(scale: UiFontScale) {
        viewModelScope.launch { preferencesRepository.setFontScale(scale) }
    }

    fun setCompactLayout(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setCompactLayout(enabled) }
    }

    // --- Section 2: Market & Ticker Preferences ---
    fun setPreferredCurrency(currency: DisplayCurrency) {
        viewModelScope.launch { preferencesRepository.setPreferredCurrency(currency) }
    }

    fun setConvertToPreferredCurrency(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setConvertToPreferredCurrency(enabled) }
    }

    fun setDefaultCategory(category: MarketCategory) {
        viewModelScope.launch { preferencesRepository.setDefaultCategory(category) }
    }

    fun setDefaultCountryAndExchange(countryCode: String?, exchangeCode: String?) {
        viewModelScope.launch { preferencesRepository.setDefaultCountryAndExchange(countryCode, exchangeCode) }
    }

    fun setRefreshInterval(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setRefreshInterval(seconds) }
    }

    fun setTickerEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setTickerEnabled(enabled) }
    }

    fun setTickerSpeed(speed: TickerSpeed) {
        viewModelScope.launch { preferencesRepository.setTickerSpeed(speed) }
    }

    fun setTickerShowPrice(show: Boolean) {
        viewModelScope.launch { preferencesRepository.setTickerShowPrice(show) }
    }

    fun setTickerShowPercent(show: Boolean) {
        viewModelScope.launch { preferencesRepository.setTickerShowPercent(show) }
    }

    fun toggleTickerCategory(category: MarketCategory) {
        viewModelScope.launch { preferencesRepository.toggleTickerCategory(category) }
    }

    // --- Section 3: AI Assistant ---
    fun selectAiProvider(provider: AiProviderType) {
        selectedAiProvider.value = provider
        selectedAiModelId.value = defaultModelFor(provider)
        availableAiModels.value = defaultModelsFor(provider)
        if (customEndpointInput.value.isBlank() || provider != AiProviderType.OPENAI_COMPATIBLE) {
            customEndpointInput.value = provider.defaultEndpoint
        }
        apiKeyInput.value = ""
        aiStatusMessage.value = null
        aiStatusIsError.value = false
        refreshKeyPreview(provider)
    }

    fun selectAiModel(modelId: String) {
        selectedAiModelId.value = modelId
    }

    fun updateCustomEndpoint(url: String) {
        customEndpointInput.value = url
    }

    fun updateApiKeyInput(key: String) {
        apiKeyInput.value = key
    }

    fun setAiStreamingEnabled(enabled: Boolean) {
        aiStreamingEnabled.value = enabled
    }

    fun setAiResponseLength(length: AiResponseLength) {
        aiResponseLength.value = length
    }

    fun setAiTemperature(temp: Float) {
        aiTemperature.value = temp.coerceIn(0f, 1.5f)
    }

    fun setAiPerformanceMode(mode: AiPerformanceMode) {
        aiPerformanceMode.value = mode
        viewModelScope.launch { preferencesRepository.setAiPerformanceMode(mode) }
    }

    fun saveAiConfiguration() {
        viewModelScope.launch {
            val provider = selectedAiProvider.value
            val enteredKey = apiKeyInput.value.trim()
            if (enteredKey.isNotEmpty()) {
                credentialsStore?.saveApiKey(provider, enteredKey)
                apiKeyInput.value = ""
                refreshKeyPreview(provider)
            }
            preferencesRepository.saveAiConfiguration(
                providerType = provider,
                modelId = selectedAiModelId.value.ifBlank { defaultModelFor(provider) },
                customEndpointUrl = customEndpointInput.value.trim(),
                streamingEnabled = aiStreamingEnabled.value,
                responseLength = aiResponseLength.value,
                temperature = aiTemperature.value,
                performanceMode = aiPerformanceMode.value
            )
            aiStatusIsError.value = false
            aiStatusMessage.value = "Saved ${provider.label} configuration locally."
        }
    }

    fun clearAiCredentials() {
        val provider = selectedAiProvider.value
        credentialsStore?.clearApiKey(provider)
        apiKeyInput.value = ""
        refreshKeyPreview(provider)
        aiStatusIsError.value = false
        aiStatusMessage.value = "Encrypted API key cleared for ${provider.label}."
    }

    fun fetchAiModels() {
        val assistant = aiAssistant ?: return
        if (isDiscoveringModels.value) return
        viewModelScope.launch {
            isDiscoveringModels.value = true
            aiStatusMessage.value = null
            val config = currentDraftConfig()
            assistant.discoverModels(config).fold(
                onSuccess = { models ->
                    availableAiModels.value = models
                    if (models.isNotEmpty() && selectedAiModelId.value !in models) {
                        selectedAiModelId.value = models.first()
                    }
                    aiStatusIsError.value = false
                    aiStatusMessage.value = "Discovered ${models.size} models."
                },
                onFailure = { err ->
                    aiStatusIsError.value = true
                    aiStatusMessage.value = err.message ?: "Unable to fetch model list."
                }
            )
            isDiscoveringModels.value = false
        }
    }

    fun testAiConnection() {
        val assistant = aiAssistant ?: return
        if (isTestingAiConnection.value) return
        viewModelScope.launch {
            isTestingAiConnection.value = true
            aiStatusMessage.value = null
            val config = currentDraftConfig()
            assistant.testConnection(config).fold(
                onSuccess = { msg ->
                    aiStatusIsError.value = false
                    aiStatusMessage.value = msg
                },
                onFailure = { err ->
                    aiStatusIsError.value = true
                    aiStatusMessage.value = err.message ?: "Connection test failed."
                }
            )
            isTestingAiConnection.value = false
        }
    }

    // --- Section 4: News ---
    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNotificationsEnabled(enabled) }
    }

    fun setPreferredNewsCategory(category: NewsCategory) {
        viewModelScope.launch { preferencesRepository.setPreferredNewsCategory(category) }
    }

    fun setNewsThumbnailsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNewsThumbnailsEnabled(enabled) }
    }

    fun setInAppNewsReaderEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setInAppNewsReaderEnabled(enabled) }
    }

    fun setBreakingNewsAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBreakingNewsAlertsEnabled(enabled) }
    }

    // --- Section 5: Performance & Data ---
    fun setReduceAnimations(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setReduceAnimations(enabled) }
    }

    fun setDataSaverMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDataSaverMode(enabled) }
    }

    fun setChartRenderQuality(quality: ChartRenderQuality) {
        viewModelScope.launch { preferencesRepository.setChartRenderQuality(quality) }
    }

    fun clearCachedData() {
        viewModelScope.launch {
            marketRepository.clearCachedData()
            cacheClearedMessage.value = "Cached market quotes, non-saved news & recent views cleared. Watchlist & saved articles preserved."
        }
    }

    fun dismissCacheMessage() {
        cacheClearedMessage.value = null
    }

    private fun refreshKeyPreview(provider: AiProviderType) {
        val has = credentialsStore?.hasApiKey(provider) ?: false
        hasStoredKey.value = has
        maskedKeyPreview.value = if (has) credentialsStore?.getMaskedPreview(provider).orEmpty() else ""
    }

    private fun currentDraftConfig(): AiProviderConfig {
        val provider = selectedAiProvider.value
        val activeKey = apiKeyInput.value.trim().ifBlank {
            credentialsStore?.getApiKey(provider).orEmpty()
        }
        return AiProviderConfig(
            providerType = provider,
            selectedModelId = selectedAiModelId.value.ifBlank { defaultModelFor(provider) },
            customEndpointUrl = customEndpointInput.value.trim(),
            apiKey = activeKey,
            streamingEnabled = aiStreamingEnabled.value,
            responseLength = aiResponseLength.value,
            temperature = aiTemperature.value,
            performanceMode = aiPerformanceMode.value
        )
    }

    private fun defaultModelFor(provider: AiProviderType): String = when (provider) {
        AiProviderType.AUTO -> FirebaseOmniAiAssistant.PRIMARY_MODEL_ID
        AiProviderType.GOOGLE_GEMINI -> FirebaseOmniAiAssistant.PRIMARY_MODEL_ID
        AiProviderType.FAST_LIGHTWEIGHT -> FirebaseOmniAiAssistant.FALLBACK_MODEL_ID
        AiProviderType.OPENAI -> "gpt-4o-mini"
        AiProviderType.OPENAI_COMPATIBLE -> "llama-3.3-70b-versatile"
    }

    private fun defaultModelsFor(provider: AiProviderType): List<String> = when (provider) {
        AiProviderType.AUTO -> listOf(
            FirebaseOmniAiAssistant.PRIMARY_MODEL_ID,
            FirebaseOmniAiAssistant.FALLBACK_MODEL_ID
        )
        AiProviderType.FAST_LIGHTWEIGHT -> listOf(
            FirebaseOmniAiAssistant.FALLBACK_MODEL_ID
        )
        AiProviderType.GOOGLE_GEMINI -> listOf(
            FirebaseOmniAiAssistant.PRIMARY_MODEL_ID,
            FirebaseOmniAiAssistant.FALLBACK_MODEL_ID
        )
        AiProviderType.OPENAI -> listOf("gpt-4o-mini", "gpt-4o", "o4-mini")
        AiProviderType.OPENAI_COMPATIBLE -> listOf(
            "llama-3.3-70b-versatile",
            "deepseek/deepseek-chat",
            "qwen/qwen-2.5-72b-instruct"
        )
    }

    private data class AiFieldsA(
        val provider: AiProviderType,
        val modelId: String,
        val endpoint: String,
        val apiKey: String
    )

    private data class AiFieldsB(
        val hasKey: Boolean,
        val maskedPreview: String,
        val streaming: Boolean,
        val length: AiResponseLength,
        val temperature: Float
    )

    private data class AiFieldsC(
        val models: List<String>,
        val discovering: Boolean,
        val testing: Boolean,
        val statusMsg: String?,
        val isError: Boolean
    )

    class Factory(
        private val preferencesRepository: UserPreferencesRepository,
        private val marketRepository: MarketDataRepository,
        private val credentialsStore: AiCredentialsStore? = null,
        private val aiAssistant: OmniAiAssistant? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                preferencesRepository = preferencesRepository,
                marketRepository = marketRepository,
                credentialsStore = credentialsStore,
                aiAssistant = aiAssistant
            ) as T
        }
    }
}
