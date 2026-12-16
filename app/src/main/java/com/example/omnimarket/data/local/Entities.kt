package com.example.omnimarket.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "watchlist")
data class WatchlistEntity(
    @PrimaryKey val assetId: String,
    val symbol: String,
    val name: String,
    val categoryName: String,
    val sortOrder: Int,
    val addedAtEpochMs: Long
)

@Entity(tableName = "cached_assets")
data class CachedAssetEntity(
    @PrimaryKey val id: String,
    val symbol: String,
    val name: String,
    val categoryName: String,
    val currentPrice: Double,
    val previousClose: Double?,
    val changePercent: Double?,
    val high24h: Double?,
    val low24h: Double?,
    val volume: Double?,
    val marketCap: Double?,
    val currencyCode: String,
    val exchangeOrSource: String,
    val unitLabel: String?,
    val sparklineCsv: String,
    val supportedTimeframesCsv: String,
    val originalStatusName: String,
    val providerName: String,
    val lastUpdatedEpochMs: Long,
    val isPopular: Boolean,
    val countryCode: String? = null,
    val countryName: String? = null,
    val exchangeCode: String? = null,
    val isIndex: Boolean = false,
    val isMostActive: Boolean = false,
    val openPrice: Double? = null,
    val marketSessionStateName: String = "UNKNOWN",
    val exchangeTimezone: String? = null,
    val dataDelayMinutes: Int? = null
)

@Entity(tableName = "recently_viewed")
data class RecentlyViewedEntity(
    @PrimaryKey val assetId: String,
    val viewedAtEpochMs: Long
)

@Entity(tableName = "cached_news")
data class CachedNewsEntity(
    @PrimaryKey val id: String,
    val title: String,
    val summary: String,
    val sourceName: String,
    val publishedAtEpochMs: Long,
    val articleUrl: String,
    val categoryName: String,
    val relatedTicker: String?,
    val cachedAtEpochMs: Long,
    val imageUrl: String? = null,
    val isBookmarked: Boolean = false,
    val isBreaking: Boolean = false,
    val videoEmbedUrl: String? = null,
    val videoDurationLabel: String? = null,
    val isVideo: Boolean = false
)

@Entity(tableName = "conversion_history")
data class ConversionHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val amount: Double,
    val fromCurrency: String,
    val toCurrency: String,
    val rate: Double,
    val convertedAmount: Double,
    val providerName: String,
    val timestampEpochMs: Long
)

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey val symbol: String,
    val name: String,
    val countryName: String?,
    val exchangeCode: String?,
    val searchedAtEpochMs: Long
)

@Entity(tableName = "paper_account")
data class PaperAccountEntity(
    @PrimaryKey val id: Int = 1,
    val virtualCashInr: Double,
    val initialCashInr: Double,
    val realizedPnlInr: Double,
    val feePercent: Double,
    val spreadBps: Double,
    val slippageBps: Double,
    val preferredLanguageName: String,
    val resetCount: Int,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "paper_positions")
data class PaperPositionEntity(
    @PrimaryKey val assetId: String,
    val symbol: String,
    val name: String,
    val categoryName: String,
    val currencyCode: String,
    val quantity: Double,
    val avgEntryNative: Double,
    val avgEntryInr: Double,
    val stopLossNative: Double? = null,
    val takeProfitNative: Double? = null,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "paper_orders")
data class PaperOrderEntity(
    @PrimaryKey val id: String,
    val assetId: String,
    val symbol: String,
    val name: String,
    val currencyCode: String,
    val sideName: String,
    val orderTypeName: String,
    val statusName: String,
    val quantity: Double,
    val limitOrStopPriceNative: Double? = null,
    val stopLossNative: Double? = null,
    val takeProfitNative: Double? = null,
    val executedPriceNative: Double? = null,
    val executedPriceInr: Double? = null,
    val feeInr: Double,
    val totalInr: Double,
    val note: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "paper_trades")
data class PaperTradeEntity(
    @PrimaryKey val id: String,
    val orderId: String,
    val assetId: String,
    val symbol: String,
    val name: String,
    val currencyCode: String,
    val sideName: String,
    val orderTypeName: String,
    val quantity: Double,
    val executionPriceNative: Double,
    val executionPriceInr: Double,
    val fxToInr: Double,
    val feeInr: Double,
    val grossInr: Double,
    val netInr: Double,
    val realizedPnlInr: Double? = null,
    val isLosingTrade: Boolean,
    val executedAtEpochMs: Long
)

@Entity(tableName = "paper_lesson_progress")
data class PaperLessonProgressEntity(
    @PrimaryKey val lessonId: String,
    val completedAtEpochMs: Long
)

@Entity(tableName = "paper_practice_progress")
data class PaperPracticeProgressEntity(
    @PrimaryKey val taskId: String,
    val completedAtEpochMs: Long
)

