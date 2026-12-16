package com.example.omnimarket.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.omnimarket.data.local.UserPreferencesRepository
import com.example.omnimarket.domain.model.DisplayCurrency
import com.example.omnimarket.domain.model.GlobalMarketRegistry
import com.example.omnimarket.domain.model.HomeDashboardSection
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketChartStyle
import com.example.omnimarket.domain.model.MarketCountry
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.NewsArticle
import com.example.omnimarket.domain.model.NewsCategory
import com.example.omnimarket.domain.model.TickerSpeed
import com.example.omnimarket.domain.repository.MarketDataRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoryOverviewItem(
    val category: MarketCategory,
    val leadAsset: MarketAsset?,
    val instrumentCount: Int,
    val status: MarketDataStatus
)

data class CountryShortcutItem(
    val country: MarketCountry,
    val exchangeLabel: String,
    val leadIndex: MarketAsset?
)

data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val lastUpdatedEpochMs: Long = 0L,
    val preferredCurrency: DisplayCurrency = DisplayCurrency.USD,
    val convertToPreferredCurrency: Boolean = false,
    val fxRatesFromUsd: Map<String, Double> = mapOf("USD" to 1.0),
    val countryShortcuts: List<CountryShortcutItem> = emptyList(),
    val categoryOverviews: List<CategoryOverviewItem> = emptyList(),
    val globalIndices: List<MarketAsset> = emptyList(),
    val featuredAssets: List<MarketAsset> = emptyList(),
    val newsPreview: List<NewsArticle> = emptyList(),
    val favouriteAssets: List<MarketAsset> = emptyList(),
    val topGainers: List<MarketAsset> = emptyList(),
    val topLosers: List<MarketAsset> = emptyList(),
    val recentlyViewedAssets: List<MarketAsset> = emptyList(),
    val watchlistedIds: Set<String> = emptySet(),
    val hiddenSections: Set<HomeDashboardSection> = setOf(HomeDashboardSection.TOP_MOVERS),
    val allTickerAssets: List<MarketAsset> = emptyList(),
    val chartStyle: MarketChartStyle = MarketChartStyle.AUTO,
    val compactLayout: Boolean = false,
    val reduceAnimations: Boolean = false,
    val tickerEnabled: Boolean = true,
    val tickerSpeed: TickerSpeed = TickerSpeed.NORMAL,
    val tickerShowPrice: Boolean = true,
    val tickerShowPercent: Boolean = true,
    val tickerSelectedCategories: Set<MarketCategory> = MarketCategory.entries.toSet(),
    val noticeMessage: String? = null
)

class HomeViewModel(
    private val repository: MarketDataRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    init {
        viewModelScope.launch {
            repository.refreshNews(NewsCategory.GLOBAL, tickerQuery = null, force = false)
        }
    }

    val uiState: StateFlow<HomeUiState> = combine(
        repository.marketSnapshot,
        repository.watchlistEntries,
        repository.recentlyViewedAssetIds,
        repository.newsFeedState,
        preferencesRepository.preferences
    ) { snapshot, watchlist, recentIds, newsState, prefs ->
        val assetsById = snapshot.assets.associateBy { it.id }
        val watchIds = watchlist.map { it.assetId }.toSet()

        val overviews = MarketCategory.entries.map { category ->
            val catAssets = snapshot.assets.filter { it.category == category }
            val lead = catAssets.firstOrNull { it.isPopular && !it.isIndex }
                ?: catAssets.firstOrNull { it.isPopular }
                ?: catAssets.firstOrNull()
            val status = catAssets.firstOrNull()?.dataStatus ?: MarketDataStatus.DEMO
            CategoryOverviewItem(
                category = category,
                leadAsset = lead,
                instrumentCount = catAssets.size,
                status = status
            )
        }

        val indices = snapshot.assets.filter { it.isIndex }
        val countryShortcuts = MarketCountry.entries.map { country ->
            val exList = GlobalMarketRegistry.exchangesForCountry(country)
            val exSummary = exList.joinToString(" / ") { it.code }
            val leadIdx = indices.firstOrNull { it.countryCode == country.code }
            CountryShortcutItem(
                country = country,
                exchangeLabel = exSummary,
                leadIndex = leadIdx
            )
        }

        val favourites = watchlist.mapNotNull { entry -> assetsById[entry.assetId] }
        val recentAssets = recentIds.mapNotNull { id -> assetsById[id] }

        val rankedWithChange = snapshot.assets.filter { it.changePercent != null }
        val gainers = rankedWithChange
            .filter { (it.changePercent ?: 0.0) > 0.0 }
            .sortedByDescending { it.changePercent }
            .take(6)
        val losers = rankedWithChange
            .filter { (it.changePercent ?: 0.0) < 0.0 }
            .sortedBy { it.changePercent }
            .take(6)

        val featuredStocks = snapshot.assets
            .filter { it.category == MarketCategory.STOCKS && !it.isIndex }
            .sortedByDescending { it.isPopular }
            .take(12)
        val featuredCrypto = snapshot.assets
            .filter { it.category == MarketCategory.CRYPTO }
            .take(8)
        val featuredForex = snapshot.assets
            .filter { it.category == MarketCategory.FOREX }
            .take(8)
        val featuredMetals = snapshot.assets
            .filter { it.category == MarketCategory.GOLD || it.category == MarketCategory.SILVER }
        val featured = (featuredStocks + featuredCrypto + featuredForex + featuredMetals)
            .distinctBy { it.id }

        HomeUiState(
            isLoading = snapshot.assets.isEmpty() && snapshot.isRefreshing,
            isRefreshing = snapshot.isRefreshing,
            isOffline = snapshot.isOffline,
            lastUpdatedEpochMs = snapshot.lastUpdatedEpochMs,
            preferredCurrency = prefs.preferredCurrency,
            convertToPreferredCurrency = prefs.convertToPreferredCurrency,
            fxRatesFromUsd = snapshot.fxRatesFromUsd,
            countryShortcuts = countryShortcuts,
            categoryOverviews = overviews,
            globalIndices = indices,
            featuredAssets = featured,
            newsPreview = newsState.articles.take(3),
            favouriteAssets = favourites,
            topGainers = gainers,
            topLosers = losers,
            recentlyViewedAssets = recentAssets,
            watchlistedIds = watchIds,
            hiddenSections = prefs.hiddenHomeSections,
            allTickerAssets = snapshot.assets,
            chartStyle = prefs.chartStyle,
            compactLayout = prefs.compactLayout,
            reduceAnimations = prefs.reduceAnimations,
            tickerEnabled = prefs.tickerEnabled,
            tickerSpeed = prefs.tickerSpeed,
            tickerShowPrice = prefs.tickerShowPrice,
            tickerShowPercent = prefs.tickerShowPercent,
            tickerSelectedCategories = prefs.tickerSelectedCategories,
            noticeMessage = snapshot.noticeMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    fun refresh() {
        viewModelScope.launch {
            repository.refreshAllMarkets(force = true)
            repository.refreshNews(NewsCategory.GLOBAL, tickerQuery = null, force = true)
        }
    }

    fun toggleWatchlist(asset: MarketAsset) {
        viewModelScope.launch {
            if (uiState.value.watchlistedIds.contains(asset.id)) {
                repository.removeFromWatchlist(asset.id)
            } else {
                repository.addToWatchlist(asset)
            }
        }
    }

    fun setSectionVisible(section: HomeDashboardSection, visible: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setHomeSectionVisible(section, visible)
        }
    }

    fun resetDashboardLayout() {
        viewModelScope.launch {
            preferencesRepository.resetHomeSectionsToDefault()
        }
    }

    class Factory(
        private val repository: MarketDataRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(repository, preferencesRepository) as T
        }
    }
}
