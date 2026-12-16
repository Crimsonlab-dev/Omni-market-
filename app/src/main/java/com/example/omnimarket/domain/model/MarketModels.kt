package com.example.omnimarket.domain.model

import kotlinx.serialization.Serializable

enum class MarketCategory(val label: String, val shortLabel: String) {
    STOCKS("Global Stocks", "Stocks"),
    FOREX("Forex", "Forex"),
    CRYPTO("Cryptocurrency", "Crypto"),
    GOLD("Gold", "Gold"),
    SILVER("Silver", "Silver")
}

enum class MarketDataStatus(val label: String, val description: String) {
    LIVE("LIVE", "Real-time or latest active provider quote"),
    DELAYED("DELAYED", "Delayed public feed from provider"),
    CACHED("CACHED", "Stored locally on device; may not reflect latest prices"),
    DEMO("DEMO", "Sample fallback data; live provider unavailable"),
    UNAVAILABLE("UNAVAILABLE", "Exchange or quote feed unsupported by current provider")
}

enum class MarketSessionStatus(val label: String) {
    OPEN("OPEN"),
    PRE_MARKET("PRE-MARKET"),
    AFTER_HOURS("AFTER-HOURS"),
    CLOSED("CLOSED"),
    LIVE_24_7("24/7"),
    UNKNOWN("SESSION")
}

enum class DisplayCurrency(
    val code: String,
    val symbol: String,
    val displayName: String,
    val fractionDigits: Int = 2
) {
    USD("USD", "$", "US Dollar (USD)", 2),
    INR("INR", "₹", "Indian Rupee (INR)", 2),
    EUR("EUR", "€", "Euro (EUR)", 2),
    GBP("GBP", "£", "British Pound (GBP)", 2),
    JPY("JPY", "¥", "Japanese Yen (JPY)", 0),
    KRW("KRW", "₩", "South Korean Won (KRW)", 0),
    CNY("CNY", "CN¥", "Chinese Yuan (CNY)", 2),
    HKD("HKD", "HK$", "Hong Kong Dollar (HKD)", 2),
    SGD("SGD", "S$", "Singapore Dollar (SGD)", 2),
    AUD("AUD", "A$", "Australian Dollar (AUD)", 2),
    CAD("CAD", "C$", "Canadian Dollar (CAD)", 2),
    CHF("CHF", "CHF ", "Swiss Franc (CHF)", 2),
    AED("AED", "AED ", "UAE Dirham (AED)", 2);

    companion object {
        fun fromCode(code: String): DisplayCurrency? =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }
}

enum class MetalUnit(val label: String, val shortUnit: String) {
    TROY_OUNCE("Troy Ounce", "oz t"),
    GRAM("Gram", "g"),
    KILOGRAM("Kilogram", "kg")
}

enum class ChartTimeframe(val label: String) {
    MIN1("1m"),
    MIN5("5m"),
    MIN15("15m"),
    MIN30("30m"),
    H1("1H"),
    H4("4H"),
    D1("1D"),
    W1("1W"),
    M1("1M"),
    Y1("1Y"),
    ALL("ALL")
}

enum class StockSubFilter(val label: String) {
    ALL("All"),
    INDICES("Indices"),
    MOST_ACTIVE("Most Active"),
    GAINERS("Gainers"),
    LOSERS("Losers")
}

@Serializable
data class PricePoint(
    val timestampEpochMs: Long,
    val price: Double
)

@Serializable
data class OhlcCandle(
    val timestampEpochMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double = 0.0
)

data class MarketAsset(
    val id: String,
    val symbol: String,
    val name: String,
    val category: MarketCategory,
    val currentPrice: Double,
    val previousClose: Double?,
    val changePercent: Double?,
    val high24h: Double? = null,
    val low24h: Double? = null,
    val volume: Double? = null,
    val marketCap: Double? = null,
    val currencyCode: String = "USD",
    val exchangeOrSource: String,
    val unitLabel: String? = null,
    val sparkline: List<Double> = emptyList(),
    val supportedTimeframes: List<ChartTimeframe> = emptyList(),
    val dataStatus: MarketDataStatus,
    val providerName: String,
    val lastUpdatedEpochMs: Long,
    val isPopular: Boolean = false,
    val countryCode: String? = null,
    val countryName: String? = null,
    val exchangeCode: String? = null,
    val isIndex: Boolean = false,
    val isMostActive: Boolean = false,
    val openPrice: Double? = null,
    val marketSessionStatus: MarketSessionStatus = MarketSessionStatus.UNKNOWN,
    val exchangeTimezone: String? = null,
    val dataDelayMinutes: Int? = null,
    val recentCandles: List<OhlcCandle> = emptyList(),
    val dataWarning: String? = null
)

data class WatchlistEntry(
    val assetId: String,
    val symbol: String,
    val name: String,
    val category: MarketCategory,
    val sortOrder: Int,
    val addedAtEpochMs: Long
)

data class MarketSnapshot(
    val assets: List<MarketAsset> = emptyList(),
    val fxRatesFromUsd: Map<String, Double> = mapOf("USD" to 1.0),
    val fxProviderName: String = "Reference FX Feed",
    val fxUpdatedEpochMs: Long = 0L,
    val fxStatus: MarketDataStatus = MarketDataStatus.DELAYED,
    val lastUpdatedEpochMs: Long = 0L,
    val isOffline: Boolean = false,
    val isRefreshing: Boolean = false,
    val noticeMessage: String? = null
)

data class HistoricalChartResult(
    val points: List<PricePoint>,
    val dataStatus: MarketDataStatus,
    val providerName: String,
    val fetchedAtEpochMs: Long,
    val errorMessage: String? = null,
    val candles: List<OhlcCandle> = emptyList()
)

enum class AppThemeMode(val label: String) {
    DARK("Dark"),
    AMOLED("AMOLED"),
    SYSTEM("System")
}

enum class MarketChartStyle(val label: String, val subtitle: String) {
    CLASSIC("Classic", "Smooth line & area charts"),
    PRO("Pro", "OHLC candlesticks & volume"),
    AUTO("Auto", "Classic previews, Pro details")
}

enum class ChartColorPreset(val label: String) {
    EMERALD_CLASSIC("Emerald & Crimson"),
    PRO_TRADING("Neon Trading"),
    HIGH_CONTRAST("High Contrast")
}

enum class UiFontScale(val label: String, val multiplier: Float) {
    SMALL("Small", 0.92f),
    MEDIUM("Medium", 1.0f),
    LARGE("Large", 1.12f)
}

enum class ChartRenderQuality(val label: String) {
    STANDARD("Standard"),
    HIGH("High Quality")
}

enum class TickerSpeed(val label: String, val durationMultiplier: Float) {
    SLOW("Slow", 1.45f),
    NORMAL("Normal", 1.0f),
    FAST("Fast", 0.65f)
}

data class UserPreferences(
    val isDarkTheme: Boolean = true,
    val preferredCurrency: DisplayCurrency = DisplayCurrency.USD,
    val convertToPreferredCurrency: Boolean = false,
    val defaultCategory: MarketCategory = MarketCategory.STOCKS,
    val refreshIntervalSeconds: Int = 60,
    val notificationsEnabled: Boolean = false,
    val hiddenHomeSections: Set<HomeDashboardSection> = setOf(HomeDashboardSection.TOP_MOVERS),
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val chartStyle: MarketChartStyle = MarketChartStyle.AUTO,
    val chartColorPreset: ChartColorPreset = ChartColorPreset.EMERALD_CLASSIC,
    val fontScale: UiFontScale = UiFontScale.MEDIUM,
    val compactLayout: Boolean = false,
    val defaultCountryCode: String? = null,
    val defaultExchangeCode: String? = null,
    val tickerEnabled: Boolean = true,
    val tickerSpeed: TickerSpeed = TickerSpeed.NORMAL,
    val tickerShowPrice: Boolean = true,
    val tickerShowPercent: Boolean = true,
    val tickerSelectedCategories: Set<MarketCategory> = MarketCategory.entries.toSet(),
    val reduceAnimations: Boolean = false,
    val dataSaverMode: Boolean = false,
    val chartRenderQuality: ChartRenderQuality = ChartRenderQuality.HIGH,
    val preferredNewsCategory: NewsCategory = NewsCategory.GLOBAL,
    val newsThumbnailsEnabled: Boolean = true,
    val inAppNewsReaderEnabled: Boolean = true,
    val breakingNewsAlertsEnabled: Boolean = false,
    val aiProviderType: AiProviderType = AiProviderType.AUTO,
    val aiSelectedModelId: String = "gemini-3.8-flash",
    val aiCustomEndpointUrl: String = "",
    val aiStreamingEnabled: Boolean = true,
    val aiResponseLength: AiResponseLength = AiResponseLength.BALANCED,
    val aiTemperature: Float = 0.4f,
    val aiPerformanceMode: AiPerformanceMode = AiPerformanceMode.BALANCED,
    val paperAdvancedMode: Boolean = false,
    val virtualMutualFundsJson: String = "[]"
)

// --- Market News Models ---

enum class NewsCategory(val label: String) {
    BREAKING("Breaking"),
    TRENDING("Trending Now"),
    VIDEOS("Videos"),
    GLOBAL("Global Markets"),
    INDIA("Indian Markets"),
    US("US Markets"),
    ASIA("Asian Markets"),
    EUROPE("European Markets"),
    CRYPTO("Crypto"),
    METALS("Gold & Silver")
}

data class NewsArticle(
    val id: String,
    val title: String,
    val summary: String,
    val sourceName: String,
    val publishedAtEpochMs: Long,
    val articleUrl: String,
    val category: NewsCategory,
    val relatedTicker: String? = null,
    val dataStatus: MarketDataStatus = MarketDataStatus.DELAYED,
    val imageUrl: String? = null,
    val isBookmarked: Boolean = false,
    val isBreaking: Boolean = false,
    val videoEmbedUrl: String? = null,
    val videoDurationLabel: String? = null,
    val isVideo: Boolean = false
)

// --- Currency Converter Models ---

data class CurrencyConversionRecord(
    val id: Long = 0L,
    val amount: Double,
    val fromCurrency: String,
    val toCurrency: String,
    val rate: Double,
    val convertedAmount: Double,
    val providerName: String,
    val timestampEpochMs: Long
)

data class FxRatesResult(
    val ratesFromUsd: Map<String, Double>,
    val providerName: String,
    val dataStatus: MarketDataStatus,
    val updatedAtEpochMs: Long
)

// --- Omni AI Assistant Models ---

enum class AiChatRole {
    USER,
    ASSISTANT
}

enum class OmniAiStatus(val label: String) {
    CONNECTED("Connected"),
    PROCESSING("Processing"),
    TEMPORARILY_UNAVAILABLE("Temporarily unavailable"),
    CONFIGURATION_REQUIRED("Configuration required")
}

enum class AiProviderType(
    val label: String,
    val subtitle: String,
    val requiresApiKey: Boolean,
    val defaultEndpoint: String
) {
    AUTO(
        label = "Auto (Recommended)",
        subtitle = "Keyless Gemini 3.8 Flash + Flash-Lite fallback",
        requiresApiKey = false,
        defaultEndpoint = ""
    ),
    GOOGLE_GEMINI(
        label = "Google Gemini",
        subtitle = "Firebase AI Logic or optional Gemini API key",
        requiresApiKey = false,
        defaultEndpoint = "https://generativelanguage.googleapis.com/v1beta"
    ),
    FAST_LIGHTWEIGHT(
        label = "Lightweight / Fast",
        subtitle = "Low-latency Gemini 3.5 Flash-Lite (cloud; no bundled local LLM)",
        requiresApiKey = false,
        defaultEndpoint = ""
    ),
    OPENAI(
        label = "OpenAI",
        subtitle = "GPT models via api.openai.com",
        requiresApiKey = true,
        defaultEndpoint = "https://api.openai.com/v1"
    ),
    OPENAI_COMPATIBLE(
        label = "OpenAI-Compatible",
        subtitle = "Custom endpoint (OpenRouter, Groq, Together, LM Studio)",
        requiresApiKey = true,
        defaultEndpoint = "https://api.openai.com/v1"
    )
}

enum class AiTurnPhase(val label: String) {
    IDLE("Ready"),
    RETRIEVING_DATA("Retrieving market data..."),
    CONNECTING("Connecting..."),
    THINKING("Thinking..."),
    STREAMING("Streaming..."),
    COMPLETED("Completed"),
    FAILED("Failed")
}

enum class AiPerformanceMode(
    val label: String,
    val subtitle: String,
    val timeoutMs: Long,
    val maxRetries: Int,
    val maxTokensCap: Int
) {
    FAST(
        label = "Fast",
        subtitle = "Low latency · concise answers",
        timeoutMs = 20_000L,
        maxRetries = 1,
        maxTokensCap = 640
    ),
    BALANCED(
        label = "Balanced",
        subtitle = "Best accuracy & speed",
        timeoutMs = 38_000L,
        maxRetries = 2,
        maxTokensCap = 1024
    ),
    DEEP_ANALYSIS(
        label = "Deep Analysis",
        subtitle = "Thorough multi-factor breakdown",
        timeoutMs = 55_000L,
        maxRetries = 2,
        maxTokensCap = 2048
    )
}

enum class AiResponseLength(val label: String, val maxOutputTokens: Int) {
    CONCISE("Concise", 512),
    BALANCED("Balanced", 1024),
    DETAILED("Detailed", 2048)
}

data class AiProviderConfig(
    val providerType: AiProviderType = AiProviderType.AUTO,
    val selectedModelId: String = "gemini-3.8-flash",
    val customEndpointUrl: String = "",
    val apiKey: String = "",
    val streamingEnabled: Boolean = true,
    val responseLength: AiResponseLength = AiResponseLength.BALANCED,
    val temperature: Float = 0.4f,
    val performanceMode: AiPerformanceMode = AiPerformanceMode.BALANCED
)

data class AiChatMessage(
    val id: String,
    val role: AiChatRole,
    val content: String,
    val timestampEpochMs: Long,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val canRetry: Boolean = false,
    val modelUsed: String? = null,
    val providerUsed: String? = null
)

// --- Global Stock Directory & Suggestions ---

data class InstrumentSuggestion(
    val symbol: String,
    val name: String,
    val exchangeCode: String,
    val countryName: String?,
    val quoteType: String
)

data class DirectoryPageResult(
    val items: List<MarketAsset>,
    val page: Int,
    val pageSize: Int,
    val totalCandidates: Int,
    val hasMorePages: Boolean,
    val providerName: String,
    val notice: String? = null
)

data class RecentSearchItem(
    val symbol: String,
    val name: String,
    val countryName: String?,
    val exchangeCode: String?,
    val searchedAtEpochMs: Long
)

// --- Home Dashboard Customization ---

enum class HomeDashboardSection(val label: String, val defaultVisible: Boolean = true) {
    COUNTRY_SHORTCUTS("Countries & Exchanges", true),
    MAJOR_INDICES("Major Global Indices", true),
    CATEGORY_OVERVIEWS("Category Overviews (Stocks, FX, Crypto, Metals)", true),
    MARKET_NEWS("Market News Headlines", true),
    FAVOURITES("Favourite Assets", true),
    TOP_MOVERS("Top Gainers & Losers", false),
    RECENTLY_VIEWED("Recently Viewed", true)
}
