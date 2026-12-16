package com.example.omnimarket.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.omnimarket.domain.model.AiPerformanceMode
import com.example.omnimarket.domain.model.AiProviderType
import com.example.omnimarket.domain.model.AiResponseLength
import com.example.omnimarket.domain.model.AppThemeMode
import com.example.omnimarket.domain.model.ChartColorPreset
import com.example.omnimarket.domain.model.ChartRenderQuality
import com.example.omnimarket.domain.model.DisplayCurrency
import com.example.omnimarket.domain.model.HomeDashboardSection
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketChartStyle
import com.example.omnimarket.domain.model.NewsCategory
import com.example.omnimarket.domain.model.TickerSpeed
import com.example.omnimarket.domain.model.UiFontScale
import com.example.omnimarket.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.omniPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "omnimarket_user_preferences"
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val PREFERRED_CURRENCY = stringPreferencesKey("preferred_currency")
        val CONVERT_TO_PREFERRED = booleanPreferencesKey("convert_to_preferred_currency")
        val DEFAULT_CATEGORY = stringPreferencesKey("default_category")
        val REFRESH_INTERVAL_SEC = intPreferencesKey("refresh_interval_seconds")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val HIDDEN_HOME_SECTIONS = stringSetPreferencesKey("hidden_home_sections")

        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CHART_STYLE = stringPreferencesKey("chart_style")
        val CHART_COLOR_PRESET = stringPreferencesKey("chart_color_preset")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val COMPACT_LAYOUT = booleanPreferencesKey("compact_layout")
        val DEFAULT_COUNTRY_CODE = stringPreferencesKey("default_country_code")
        val DEFAULT_EXCHANGE_CODE = stringPreferencesKey("default_exchange_code")

        val TICKER_ENABLED = booleanPreferencesKey("ticker_enabled")
        val TICKER_SPEED = stringPreferencesKey("ticker_speed")
        val TICKER_SHOW_PRICE = booleanPreferencesKey("ticker_show_price")
        val TICKER_SHOW_PERCENT = booleanPreferencesKey("ticker_show_percent")
        val TICKER_CATEGORIES = stringSetPreferencesKey("ticker_categories")

        val REDUCE_ANIMATIONS = booleanPreferencesKey("reduce_animations")
        val DATA_SAVER_MODE = booleanPreferencesKey("data_saver_mode")
        val CHART_RENDER_QUALITY = stringPreferencesKey("chart_render_quality")

        val PREFERRED_NEWS_CATEGORY = stringPreferencesKey("preferred_news_category")
        val NEWS_THUMBNAILS_ENABLED = booleanPreferencesKey("news_thumbnails_enabled")
        val IN_APP_NEWS_READER_ENABLED = booleanPreferencesKey("in_app_news_reader_enabled")
        val BREAKING_NEWS_ALERTS_ENABLED = booleanPreferencesKey("breaking_news_alerts_enabled")

        val AI_PROVIDER_TYPE = stringPreferencesKey("ai_provider_type")
        val AI_SELECTED_MODEL_ID = stringPreferencesKey("ai_selected_model_id")
        val AI_CUSTOM_ENDPOINT_URL = stringPreferencesKey("ai_custom_endpoint_url")
        val AI_STREAMING_ENABLED = booleanPreferencesKey("ai_streaming_enabled")
        val AI_RESPONSE_LENGTH = stringPreferencesKey("ai_response_length")
        val AI_TEMPERATURE = floatPreferencesKey("ai_temperature")
        val AI_PERFORMANCE_MODE = stringPreferencesKey("ai_performance_mode")

        val PAPER_ADVANCED_MODE = booleanPreferencesKey("paper_advanced_mode")
        val VIRTUAL_MF_JSON = stringPreferencesKey("virtual_mutual_funds_json")
    }

    private val defaultHidden = setOf(HomeDashboardSection.TOP_MOVERS.name)
    private val defaultTickerCats = MarketCategory.entries.map { it.name }.toSet()

    val preferences: Flow<UserPreferences> = context.omniPreferencesDataStore.data.map { prefs ->
        val currencyName = prefs[Keys.PREFERRED_CURRENCY] ?: DisplayCurrency.USD.name
        val categoryName = prefs[Keys.DEFAULT_CATEGORY] ?: MarketCategory.STOCKS.name
        val hiddenNames = prefs[Keys.HIDDEN_HOME_SECTIONS] ?: defaultHidden
        val hiddenSections = hiddenNames.mapNotNull { name ->
            runCatching { HomeDashboardSection.valueOf(name) }.getOrNull()
        }.toSet()
        val tickerCatNames = prefs[Keys.TICKER_CATEGORIES] ?: defaultTickerCats
        val tickerCategories = tickerCatNames.mapNotNull { name ->
            runCatching { MarketCategory.valueOf(name) }.getOrNull()
        }.toSet().ifEmpty { MarketCategory.entries.toSet() }

        UserPreferences(
            isDarkTheme = prefs[Keys.DARK_THEME] ?: true,
            preferredCurrency = enumOrDefault(prefs[Keys.PREFERRED_CURRENCY], DisplayCurrency.USD),
            convertToPreferredCurrency = prefs[Keys.CONVERT_TO_PREFERRED] ?: false,
            defaultCategory = enumOrDefault(categoryName, MarketCategory.STOCKS),
            refreshIntervalSeconds = prefs[Keys.REFRESH_INTERVAL_SEC] ?: 60,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false,
            hiddenHomeSections = hiddenSections,
            themeMode = enumOrDefault(prefs[Keys.THEME_MODE], AppThemeMode.DARK),
            chartStyle = enumOrDefault(prefs[Keys.CHART_STYLE], MarketChartStyle.AUTO),
            chartColorPreset = enumOrDefault(prefs[Keys.CHART_COLOR_PRESET], ChartColorPreset.EMERALD_CLASSIC),
            fontScale = enumOrDefault(prefs[Keys.FONT_SCALE], UiFontScale.MEDIUM),
            compactLayout = prefs[Keys.COMPACT_LAYOUT] ?: false,
            defaultCountryCode = prefs[Keys.DEFAULT_COUNTRY_CODE]?.takeIf { it.isNotBlank() },
            defaultExchangeCode = prefs[Keys.DEFAULT_EXCHANGE_CODE]?.takeIf { it.isNotBlank() },
            tickerEnabled = prefs[Keys.TICKER_ENABLED] ?: true,
            tickerSpeed = enumOrDefault(prefs[Keys.TICKER_SPEED], TickerSpeed.NORMAL),
            tickerShowPrice = prefs[Keys.TICKER_SHOW_PRICE] ?: true,
            tickerShowPercent = prefs[Keys.TICKER_SHOW_PERCENT] ?: true,
            tickerSelectedCategories = tickerCategories,
            reduceAnimations = prefs[Keys.REDUCE_ANIMATIONS] ?: false,
            dataSaverMode = prefs[Keys.DATA_SAVER_MODE] ?: false,
            chartRenderQuality = enumOrDefault(prefs[Keys.CHART_RENDER_QUALITY], ChartRenderQuality.HIGH),
            preferredNewsCategory = enumOrDefault(prefs[Keys.PREFERRED_NEWS_CATEGORY], NewsCategory.GLOBAL),
            newsThumbnailsEnabled = prefs[Keys.NEWS_THUMBNAILS_ENABLED] ?: true,
            inAppNewsReaderEnabled = prefs[Keys.IN_APP_NEWS_READER_ENABLED] ?: true,
            breakingNewsAlertsEnabled = prefs[Keys.BREAKING_NEWS_ALERTS_ENABLED] ?: false,
            aiProviderType = enumOrDefault(prefs[Keys.AI_PROVIDER_TYPE], AiProviderType.AUTO),
            aiSelectedModelId = prefs[Keys.AI_SELECTED_MODEL_ID] ?: "gemini-3.8-flash",
            aiCustomEndpointUrl = prefs[Keys.AI_CUSTOM_ENDPOINT_URL].orEmpty(),
            aiStreamingEnabled = prefs[Keys.AI_STREAMING_ENABLED] ?: true,
            aiResponseLength = enumOrDefault(prefs[Keys.AI_RESPONSE_LENGTH], AiResponseLength.BALANCED),
            aiTemperature = (prefs[Keys.AI_TEMPERATURE] ?: 0.4f).coerceIn(0f, 1.5f),
            aiPerformanceMode = enumOrDefault(prefs[Keys.AI_PERFORMANCE_MODE], AiPerformanceMode.BALANCED),
            paperAdvancedMode = prefs[Keys.PAPER_ADVANCED_MODE] ?: false,
            virtualMutualFundsJson = prefs[Keys.VIRTUAL_MF_JSON] ?: "[]"
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, fallback: T): T {
        if (name.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.omniPreferencesDataStore.edit {
            it[Keys.DARK_THEME] = enabled
            if (!enabled) {
                it[Keys.THEME_MODE] = AppThemeMode.DARK.name
            }
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.omniPreferencesDataStore.edit {
            it[Keys.THEME_MODE] = mode.name
            if (mode == AppThemeMode.AMOLED || mode == AppThemeMode.DARK) {
                it[Keys.DARK_THEME] = true
            }
        }
    }

    suspend fun setChartStyle(style: MarketChartStyle) {
        context.omniPreferencesDataStore.edit { it[Keys.CHART_STYLE] = style.name }
    }

    suspend fun setChartColorPreset(preset: ChartColorPreset) {
        context.omniPreferencesDataStore.edit { it[Keys.CHART_COLOR_PRESET] = preset.name }
    }

    suspend fun setFontScale(scale: UiFontScale) {
        context.omniPreferencesDataStore.edit { it[Keys.FONT_SCALE] = scale.name }
    }

    suspend fun setCompactLayout(enabled: Boolean) {
        context.omniPreferencesDataStore.edit { it[Keys.COMPACT_LAYOUT] = enabled }
    }

    suspend fun setPreferredCurrency(currency: DisplayCurrency) {
        context.omniPreferencesDataStore.edit { it[Keys.PREFERRED_CURRENCY] = currency.name }
    }

    suspend fun setConvertToPreferredCurrency(enabled: Boolean) {
        context.omniPreferencesDataStore.edit { it[Keys.CONVERT_TO_PREFERRED] = enabled }
    }

    suspend fun setDefaultCategory(category: MarketCategory) {
        context.omniPreferencesDataStore.edit { it[Keys.DEFAULT_CATEGORY] = category.name }
    }

    suspend fun setDefaultCountryAndExchange(countryCode: String?, exchangeCode: String?) {
        context.omniPreferencesDataStore.edit {
            if (countryCode.isNullOrBlank()) it.remove(Keys.DEFAULT_COUNTRY_CODE)
            else it[Keys.DEFAULT_COUNTRY_CODE] = countryCode
            if (exchangeCode.isNullOrBlank()) it.remove(Keys.DEFAULT_EXCHANGE_CODE)
            else it[Keys.DEFAULT_EXCHANGE_CODE] = exchangeCode
        }
    }

    suspend fun setRefreshInterval(seconds: Int) {
        context.omniPreferencesDataStore.edit { it[Keys.REFRESH_INTERVAL_SEC] = seconds }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.omniPreferencesDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setTickerEnabled(enabled: Boolean) {
        context.omniPreferencesDataStore.edit { it[Keys.TICKER_ENABLED] = enabled }
    }

    suspend fun setTickerSpeed(speed: TickerSpeed) {
        context.omniPreferencesDataStore.edit { it[Keys.TICKER_SPEED] = speed.name }
    }

    suspend fun setTickerShowPrice(show: Boolean) {
        context.omniPreferencesDataStore.edit { it[Keys.TICKER_SHOW_PRICE] = show }
    }

    suspend fun setTickerShowPercent(show: Boolean) {
        context.omniPreferencesDataStore.edit { it[Keys.TICKER_SHOW_PERCENT] = show }
    }

    suspend fun toggleTickerCategory(category: MarketCategory) {
        context.omniPreferencesDataStore.edit { prefs ->
            val current = (prefs[Keys.TICKER_CATEGORIES] ?: defaultTickerCats).toMutableSet()
            if (category.name in current && current.size > 1) {
                current.remove(category.name)
            } else {
                current.add(category.name)
            }
            prefs[Keys.TICKER_CATEGORIES] = current
        }
    }

    suspend fun setReduceAnimations(enabled: Boolean) {
        context.omniPreferencesDataStore.edit { it[Keys.REDUCE_ANIMATIONS] = enabled }
    }

    suspend fun setDataSaverMode(enabled: Boolean) {
        context.omniPreferencesDataStore.edit { it[Keys.DATA_SAVER_MODE] = enabled }
    }

    suspend fun setChartRenderQuality(quality: ChartRenderQuality) {
        context.omniPreferencesDataStore.edit { it[Keys.CHART_RENDER_QUALITY] = quality.name }
    }

    suspend fun setPreferredNewsCategory(category: NewsCategory) {
        context.omniPreferencesDataStore.edit { it[Keys.PREFERRED_NEWS_CATEGORY] = category.name }
    }

    suspend fun setNewsThumbnailsEnabled(enabled: Boolean) {
        context.omniPreferencesDataStore.edit { it[Keys.NEWS_THUMBNAILS_ENABLED] = enabled }
    }

    suspend fun setInAppNewsReaderEnabled(enabled: Boolean) {
        context.omniPreferencesDataStore.edit { it[Keys.IN_APP_NEWS_READER_ENABLED] = enabled }
    }

    suspend fun setBreakingNewsAlertsEnabled(enabled: Boolean) {
        context.omniPreferencesDataStore.edit { it[Keys.BREAKING_NEWS_ALERTS_ENABLED] = enabled }
    }

    suspend fun setAiPerformanceMode(mode: AiPerformanceMode) {
        context.omniPreferencesDataStore.edit { it[Keys.AI_PERFORMANCE_MODE] = mode.name }
    }

    suspend fun saveAiConfiguration(
        providerType: AiProviderType,
        modelId: String,
        customEndpointUrl: String,
        streamingEnabled: Boolean,
        responseLength: AiResponseLength,
        temperature: Float,
        performanceMode: AiPerformanceMode? = null
    ) {
        context.omniPreferencesDataStore.edit {
            it[Keys.AI_PROVIDER_TYPE] = providerType.name
            it[Keys.AI_SELECTED_MODEL_ID] = modelId
            it[Keys.AI_CUSTOM_ENDPOINT_URL] = customEndpointUrl.trim()
            it[Keys.AI_STREAMING_ENABLED] = streamingEnabled
            it[Keys.AI_RESPONSE_LENGTH] = responseLength.name
            it[Keys.AI_TEMPERATURE] = temperature.coerceIn(0f, 1.5f)
            if (performanceMode != null) {
                it[Keys.AI_PERFORMANCE_MODE] = performanceMode.name
            }
        }
    }

    suspend fun setHomeSectionVisible(section: HomeDashboardSection, visible: Boolean) {
        context.omniPreferencesDataStore.edit { prefs ->
            val current = (prefs[Keys.HIDDEN_HOME_SECTIONS] ?: defaultHidden).toMutableSet()
            if (visible) current.remove(section.name) else current.add(section.name)
            prefs[Keys.HIDDEN_HOME_SECTIONS] = current
        }
    }

    suspend fun resetHomeSectionsToDefault() {
        context.omniPreferencesDataStore.edit { prefs ->
            prefs[Keys.HIDDEN_HOME_SECTIONS] = defaultHidden
        }
    }

    suspend fun setPaperAdvancedMode(enabled: Boolean) {
        context.omniPreferencesDataStore.edit { prefs ->
            prefs[Keys.PAPER_ADVANCED_MODE] = enabled
        }
    }

    suspend fun saveVirtualMutualFundsJson(json: String) {
        context.omniPreferencesDataStore.edit { prefs ->
            prefs[Keys.VIRTUAL_MF_JSON] = json
        }
    }
}
