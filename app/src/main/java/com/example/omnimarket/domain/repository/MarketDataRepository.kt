package com.example.omnimarket.domain.repository

import com.example.omnimarket.domain.model.ChartTimeframe
import com.example.omnimarket.domain.model.CurrencyConversionRecord
import com.example.omnimarket.domain.model.DirectoryPageResult
import com.example.omnimarket.domain.model.FxRatesResult
import com.example.omnimarket.domain.model.HistoricalChartResult
import com.example.omnimarket.domain.model.InstrumentSuggestion
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketCountry
import com.example.omnimarket.domain.model.MarketSnapshot
import com.example.omnimarket.domain.model.NewsArticle
import com.example.omnimarket.domain.model.NewsCategory
import com.example.omnimarket.data.remote.CryptoLiveTick
import com.example.omnimarket.domain.model.RecentSearchItem
import com.example.omnimarket.domain.model.WatchlistEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

data class NewsFeedState(
    val articles: List<NewsArticle> = emptyList(),
    val isLoading: Boolean = false,
    val isOffline: Boolean = false,
    val errorMessage: String? = null,
    val lastUpdatedEpochMs: Long = 0L
)

interface MarketDataRepository {
    val marketSnapshot: Flow<MarketSnapshot>
    val watchlistEntries: Flow<List<WatchlistEntry>>
    val recentlyViewedAssetIds: Flow<List<String>>
    val recentSearches: Flow<List<RecentSearchItem>>
    val newsFeedState: Flow<NewsFeedState>
    val conversionHistory: Flow<List<CurrencyConversionRecord>>

    suspend fun refreshAllMarkets(force: Boolean = false)
    suspend fun refreshCategory(category: MarketCategory, force: Boolean = false)
    suspend fun refreshCountryStocks(country: MarketCountry, force: Boolean = false)
    suspend fun loadCountryDirectoryPage(
        country: MarketCountry,
        exchangeCode: String? = null,
        page: Int = 0,
        pageSize: Int = 12
    ): Result<DirectoryPageResult>
    suspend fun searchDirectory(
        query: String,
        country: MarketCountry? = null,
        exchangeCode: String? = null,
        page: Int = 0,
        pageSize: Int = 12
    ): Result<DirectoryPageResult>
    suspend fun fetchSearchSuggestions(
        query: String,
        country: MarketCountry? = null
    ): Result<List<InstrumentSuggestion>>
    suspend fun lookupStockSymbol(querySymbol: String): Result<MarketAsset>
    suspend fun recordRecentSearch(
        symbol: String,
        name: String,
        countryName: String?,
        exchangeCode: String?
    )
    suspend fun clearRecentSearches()
    suspend fun getAssetById(assetId: String): MarketAsset?
    suspend fun getHistoricalChart(asset: MarketAsset, timeframe: ChartTimeframe): HistoricalChartResult

    fun observeCryptoLiveTicks(asset: MarketAsset): Flow<CryptoLiveTick> = emptyFlow()

    suspend fun refreshFxRatesForConverter(force: Boolean = false): Result<FxRatesResult>
    suspend fun saveConversionRecord(record: CurrencyConversionRecord)
    suspend fun clearConversionHistory()

    suspend fun refreshNews(category: NewsCategory, tickerQuery: String? = null, force: Boolean = false)
    suspend fun toggleNewsBookmark(articleId: String): Boolean = false
    suspend fun getNewsArticleById(articleId: String): NewsArticle? = null

    suspend fun addToWatchlist(asset: MarketAsset)
    suspend fun removeFromWatchlist(assetId: String)
    suspend fun moveWatchlistItem(assetId: String, moveUp: Boolean)
    suspend fun recordAssetView(assetId: String)
    suspend fun clearCachedData()
}
