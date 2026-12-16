package com.example.omnimarket.ui.markets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.omnimarket.data.local.UserPreferencesRepository
import com.example.omnimarket.domain.model.DisplayCurrency
import com.example.omnimarket.domain.model.ExchangeCapability
import com.example.omnimarket.domain.model.ExchangeDefinition
import com.example.omnimarket.domain.model.GlobalMarketRegistry
import com.example.omnimarket.domain.model.InstrumentSuggestion
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketChartStyle
import com.example.omnimarket.domain.model.MarketCountry
import com.example.omnimarket.domain.model.MetalUnit
import com.example.omnimarket.domain.model.RecentSearchItem
import com.example.omnimarket.domain.model.StockSubFilter
import com.example.omnimarket.domain.model.TickerSpeed
import com.example.omnimarket.domain.repository.MarketDataRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MarketsUiState(
    val selectedCategory: MarketCategory = MarketCategory.STOCKS,
    val selectedCountry: MarketCountry? = null,
    val selectedExchangeCode: String? = null,
    val availableExchanges: List<ExchangeDefinition> = GlobalMarketRegistry.exchanges,
    val activeCapability: ExchangeCapability? = null,
    val selectedStockSubFilter: StockSubFilter = StockSubFilter.ALL,
    val searchQuery: String = "",
    val selectedMetalUnit: MetalUnit = MetalUnit.TROY_OUNCE,
    val countryIndices: List<MarketAsset> = emptyList(),
    val assets: List<MarketAsset> = emptyList(),
    val suggestions: List<InstrumentSuggestion> = emptyList(),
    val recentSearches: List<RecentSearchItem> = emptyList(),
    val hasMorePages: Boolean = false,
    val isLoadingMore: Boolean = false,
    val totalDirectoryCount: Int = 0,
    val preferredCurrency: DisplayCurrency = DisplayCurrency.USD,
    val convertToPreferredCurrency: Boolean = false,
    val fxRatesFromUsd: Map<String, Double> = mapOf("USD" to 1.0),
    val watchlistedIds: Set<String> = emptySet(),
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val isLookingUpTicker: Boolean = false,
    val tickerLookupError: String? = null,
    val tickerAssets: List<MarketAsset> = emptyList(),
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

private data class DirectoryPagingState(
    val page: Int = 0,
    val hasMorePages: Boolean = false,
    val isLoadingMore: Boolean = false,
    val totalCandidates: Int = 0,
    val activeSearchResults: List<MarketAsset>? = null,
    val activeSearchQuery: String = ""
)

@OptIn(FlowPreview::class)
class MarketsViewModel(
    private val repository: MarketDataRepository,
    private val preferencesRepository: UserPreferencesRepository,
    initialCategory: MarketCategory? = null,
    initialCountryCode: String? = null
) : ViewModel() {

    private val initialCountry = MarketCountry.fromCode(initialCountryCode)
    private val selectedCategory = MutableStateFlow(
        if (initialCountry != null) MarketCategory.STOCKS else (initialCategory ?: MarketCategory.STOCKS)
    )
    private val selectedCountry = MutableStateFlow(initialCountry)
    private val selectedExchangeCode = MutableStateFlow<String?>(null)
    private val selectedStockSubFilter = MutableStateFlow(StockSubFilter.ALL)
    private val searchQuery = MutableStateFlow("")
    private val debouncedQuery = searchQuery.debounce(180)
    private val selectedMetalUnit = MutableStateFlow(MetalUnit.TROY_OUNCE)
    private val isLookingUpTicker = MutableStateFlow(false)
    private val tickerLookupError = MutableStateFlow<String?>(null)
    private val suggestions = MutableStateFlow<List<InstrumentSuggestion>>(emptyList())
    private val pagingState = MutableStateFlow(DirectoryPagingState())

    private var countryRefreshJob: Job? = null
    private var lookupJob: Job? = null
    private var suggestionJob: Job? = null

    init {
        if (initialCategory == null && initialCountry == null) {
            viewModelScope.launch {
                val prefs = preferencesRepository.preferences.first()
                selectedCategory.value = prefs.defaultCategory
                val defCountry = MarketCountry.fromCode(prefs.defaultCountryCode)
                if (prefs.defaultCategory == MarketCategory.STOCKS && defCountry != null) {
                    selectedCountry.value = defCountry
                    selectedExchangeCode.value = prefs.defaultExchangeCode
                    loadDirectoryForSelection(defCountry, prefs.defaultExchangeCode, page = 0)
                }
            }
        }
        if (initialCountry != null) {
            loadDirectoryForSelection(initialCountry, null, page = 0)
        }
    }

    private val stockFilterFlow = combine(
        selectedCountry,
        selectedExchangeCode,
        selectedStockSubFilter
    ) { country, ex, sub -> Triple(country, ex, sub) }

    private val queryAndMetalFlow = combine(
        searchQuery,
        debouncedQuery,
        selectedMetalUnit
    ) { raw, debounced, unit -> Triple(raw, debounced, unit) }

    private val directoryAssistFlow = combine(
        suggestions,
        repository.recentSearches,
        pagingState
    ) { sug, recent, page -> Triple(sug, recent, page) }

    val uiState: StateFlow<MarketsUiState> = combine(
        repository.marketSnapshot,
        repository.watchlistEntries,
        preferencesRepository.preferences,
        combine(selectedCategory, stockFilterFlow) { c, sf -> c to sf },
        combine(
            combine(queryAndMetalFlow, isLookingUpTicker, tickerLookupError) { qm, loading, err ->
                Triple(qm, loading, err)
            },
            directoryAssistFlow
        ) { qAndLookup, dirAssist -> qAndLookup to dirAssist }
    ) { snapshot, watchlist, prefs, catAndStockFilter, tail ->
        val (category, stockFilterTriple) = catAndStockFilter
        val (country, exchangeCode, subFilter) = stockFilterTriple
        val (qAndLookup, dirAssist) = tail
        val (queryTriple, lookupLoading, lookupErr) = qAndLookup
        val (rawQuery, activeQuery, metalUnit) = queryTriple
        val (currentSuggestions, recentSearchList, pageState) = dirAssist
        val trimmedQuery = activeQuery.trim()

        val availableExchanges = if (country != null) {
            GlobalMarketRegistry.exchangesForCountry(country)
        } else {
            GlobalMarketRegistry.exchanges
        }
        val activeCapability = GlobalMarketRegistry.capabilityFor(exchangeCode)

        val categoryAssets = snapshot.assets.filter { it.category == category }
        val countryIndices = if (category == MarketCategory.STOCKS && country != null) {
            categoryAssets.filter { it.countryCode == country.code && it.isIndex }
        } else {
            emptyList()
        }

        val stockScoped = if (category == MarketCategory.STOCKS) {
            val baseList = if (pageState.activeSearchResults != null &&
                trimmedQuery.equals(pageState.activeSearchQuery, ignoreCase = true) &&
                trimmedQuery.isNotEmpty()
            ) {
                pageState.activeSearchResults
            } else {
                val byCountry = if (country != null) {
                    categoryAssets.filter { it.countryCode == country.code }
                } else {
                    categoryAssets
                }
                if (exchangeCode != null) {
                    byCountry.filter {
                        it.exchangeCode.equals(exchangeCode, ignoreCase = true) ||
                            it.exchangeOrSource.equals(exchangeCode, ignoreCase = true)
                    }
                } else {
                    byCountry
                }
            }

            when (subFilter) {
                StockSubFilter.ALL -> baseList
                StockSubFilter.INDICES -> baseList.filter { it.isIndex }
                StockSubFilter.MOST_ACTIVE -> baseList.filter { it.isMostActive || !it.isIndex }
                    .sortedByDescending { it.volume ?: 0.0 }
                StockSubFilter.GAINERS -> baseList
                    .filter { (it.changePercent ?: 0.0) > 0.0 }
                    .sortedByDescending { it.changePercent }
                StockSubFilter.LOSERS -> baseList
                    .filter { (it.changePercent ?: 0.0) < 0.0 }
                    .sortedBy { it.changePercent }
            }
        } else {
            categoryAssets
        }

        val filtered = if (trimmedQuery.isEmpty() || pageState.activeSearchResults != null) {
            stockScoped
        } else {
            stockScoped.filter { asset ->
                asset.name.contains(trimmedQuery, ignoreCase = true) ||
                    asset.symbol.contains(trimmedQuery, ignoreCase = true) ||
                    asset.exchangeOrSource.contains(trimmedQuery, ignoreCase = true) ||
                    (asset.countryName?.contains(trimmedQuery, ignoreCase = true) == true)
            }
        }

        MarketsUiState(
            selectedCategory = category,
            selectedCountry = country,
            selectedExchangeCode = exchangeCode,
            availableExchanges = availableExchanges,
            activeCapability = activeCapability,
            selectedStockSubFilter = subFilter,
            searchQuery = rawQuery,
            selectedMetalUnit = metalUnit,
            countryIndices = countryIndices,
            assets = filtered,
            suggestions = if (rawQuery.trim().isEmpty()) emptyList() else currentSuggestions,
            recentSearches = recentSearchList,
            hasMorePages = pageState.hasMorePages,
            isLoadingMore = pageState.isLoadingMore,
            totalDirectoryCount = pageState.totalCandidates,
            preferredCurrency = prefs.preferredCurrency,
            convertToPreferredCurrency = prefs.convertToPreferredCurrency,
            fxRatesFromUsd = snapshot.fxRatesFromUsd,
            watchlistedIds = watchlist.map { it.assetId }.toSet(),
            isRefreshing = snapshot.isRefreshing,
            isOffline = snapshot.isOffline,
            isLookingUpTicker = lookupLoading,
            tickerLookupError = lookupErr,
            tickerAssets = snapshot.assets,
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
        initialValue = MarketsUiState(
            selectedCategory = if (initialCountry != null) MarketCategory.STOCKS else (initialCategory ?: MarketCategory.STOCKS),
            selectedCountry = initialCountry
        )
    )

    fun selectCategory(category: MarketCategory) {
        selectedCategory.value = category
        tickerLookupError.value = null
        suggestions.value = emptyList()
    }

    fun selectCountry(country: MarketCountry?) {
        selectedCountry.value = country
        selectedExchangeCode.value = null
        tickerLookupError.value = null
        pagingState.value = DirectoryPagingState()
        if (country != null) {
            loadDirectoryForSelection(country, exchangeCode = null, page = 0)
        }
    }

    fun selectExchange(exchangeCode: String?) {
        selectedExchangeCode.value = exchangeCode
        tickerLookupError.value = null
        pagingState.value = DirectoryPagingState()
        val exchangeCountry = exchangeCode?.let { GlobalMarketRegistry.findExchange(it)?.country }
        if (selectedCountry.value == null && exchangeCountry != null) {
            selectedCountry.value = exchangeCountry
        }
        val country = selectedCountry.value
        if (country != null) {
            loadDirectoryForSelection(country, exchangeCode = exchangeCode, page = 0)
        }
    }

    fun selectStockSubFilter(filter: StockSubFilter) {
        selectedStockSubFilter.value = filter
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
        tickerLookupError.value = null
        if (query.trim().isEmpty()) {
            suggestions.value = emptyList()
            if (pagingState.value.activeSearchResults != null) {
                pagingState.value = pagingState.value.copy(
                    activeSearchResults = null,
                    activeSearchQuery = ""
                )
            }
            return
        }
        if (selectedCategory.value == MarketCategory.STOCKS && query.trim().length >= 2) {
            suggestionJob?.cancel()
            suggestionJob = viewModelScope.launch {
                delay(250)
                repository.fetchSearchSuggestions(query.trim(), selectedCountry.value)
                    .onSuccess { list -> suggestions.value = list }
            }
        }
    }

    fun selectSuggestion(suggestion: InstrumentSuggestion) {
        suggestions.value = emptyList()
        searchQuery.value = suggestion.symbol
        lookupJob?.cancel()
        lookupJob = viewModelScope.launch {
            isLookingUpTicker.value = true
            tickerLookupError.value = null
            repository.recordRecentSearch(
                symbol = suggestion.symbol,
                name = suggestion.name,
                countryName = suggestion.countryName,
                exchangeCode = suggestion.exchangeCode
            )
            repository.lookupStockSymbol(suggestion.symbol)
                .onSuccess { asset ->
                    pagingState.value = DirectoryPagingState(
                        page = 0,
                        hasMorePages = false,
                        totalCandidates = 1,
                        activeSearchResults = listOf(asset),
                        activeSearchQuery = suggestion.symbol
                    )
                }
                .onFailure { err ->
                    tickerLookupError.value = err.message ?: "Symbol '${suggestion.symbol}' unavailable"
                }
            isLookingUpTicker.value = false
        }
    }

    fun selectRecentSearch(item: RecentSearchItem) {
        suggestions.value = emptyList()
        searchQuery.value = item.symbol
        lookupJob?.cancel()
        lookupJob = viewModelScope.launch {
            isLookingUpTicker.value = true
            tickerLookupError.value = null
            repository.lookupStockSymbol(item.symbol)
                .onSuccess { asset ->
                    pagingState.value = DirectoryPagingState(
                        page = 0,
                        hasMorePages = false,
                        totalCandidates = 1,
                        activeSearchResults = listOf(asset),
                        activeSearchQuery = item.symbol
                    )
                }
                .onFailure { err ->
                    tickerLookupError.value = err.message ?: "Unable to fetch ${item.symbol}"
                }
            isLookingUpTicker.value = false
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            repository.clearRecentSearches()
        }
    }

    fun selectMetalUnit(unit: MetalUnit) {
        selectedMetalUnit.value = unit
    }

    fun refreshCurrentCategory() {
        viewModelScope.launch {
            val country = selectedCountry.value
            if (selectedCategory.value == MarketCategory.STOCKS && country != null) {
                loadDirectoryForSelection(country, selectedExchangeCode.value, page = 0)
            } else {
                repository.refreshCategory(selectedCategory.value, force = true)
            }
        }
    }

    fun lookupStockSymbol() {
        val raw = searchQuery.value.trim()
        if (raw.isEmpty() || selectedCategory.value != MarketCategory.STOCKS) return
        suggestions.value = emptyList()

        lookupJob?.cancel()
        lookupJob = viewModelScope.launch {
            isLookingUpTicker.value = true
            tickerLookupError.value = null
            val res = repository.searchDirectory(
                query = raw,
                country = selectedCountry.value,
                exchangeCode = selectedExchangeCode.value,
                page = 0,
                pageSize = 12
            )
            res.fold(
                onSuccess = { pageRes ->
                    if (pageRes.items.isNotEmpty()) {
                        val first = pageRes.items.first()
                        repository.recordRecentSearch(
                            symbol = first.symbol,
                            name = first.name,
                            countryName = first.countryName,
                            exchangeCode = first.exchangeCode
                        )
                        pagingState.value = DirectoryPagingState(
                            page = 0,
                            hasMorePages = pageRes.hasMorePages,
                            isLoadingMore = false,
                            totalCandidates = pageRes.totalCandidates,
                            activeSearchResults = pageRes.items,
                            activeSearchQuery = raw
                        )
                    } else {
                        tickerLookupError.value = "No supported stocks matched '$raw'"
                    }
                },
                onFailure = { err ->
                    tickerLookupError.value = err.message ?: "Unable to search '$raw'"
                }
            )
            isLookingUpTicker.value = false
        }
    }

    fun loadMoreStocks() {
        val current = pagingState.value
        if (current.isLoadingMore || !current.hasMorePages) return
        val nextPage = current.page + 1

        viewModelScope.launch {
            pagingState.value = current.copy(isLoadingMore = true)
            val activeQuery = current.activeSearchQuery
            if (current.activeSearchResults != null && activeQuery.isNotEmpty()) {
                repository.searchDirectory(
                    query = activeQuery,
                    country = selectedCountry.value,
                    exchangeCode = selectedExchangeCode.value,
                    page = nextPage,
                    pageSize = 12
                ).onSuccess { res ->
                    val merged = (current.activeSearchResults + res.items).distinctBy { it.id }
                    pagingState.value = current.copy(
                        page = nextPage,
                        hasMorePages = res.hasMorePages,
                        isLoadingMore = false,
                        totalCandidates = res.totalCandidates,
                        activeSearchResults = merged
                    )
                }.onFailure {
                    pagingState.value = current.copy(isLoadingMore = false)
                }
            } else {
                val country = selectedCountry.value
                if (country != null) {
                    repository.loadCountryDirectoryPage(
                        country = country,
                        exchangeCode = selectedExchangeCode.value,
                        page = nextPage,
                        pageSize = 12
                    ).onSuccess { res ->
                        pagingState.value = current.copy(
                            page = nextPage,
                            hasMorePages = res.hasMorePages,
                            isLoadingMore = false,
                            totalCandidates = res.totalCandidates
                        )
                    }.onFailure {
                        pagingState.value = current.copy(isLoadingMore = false)
                    }
                } else {
                    pagingState.value = current.copy(isLoadingMore = false, hasMorePages = false)
                }
            }
        }
    }

    private fun loadDirectoryForSelection(
        country: MarketCountry,
        exchangeCode: String?,
        page: Int
    ) {
        countryRefreshJob?.cancel()
        countryRefreshJob = viewModelScope.launch {
            pagingState.value = pagingState.value.copy(isLoadingMore = true)
            repository.loadCountryDirectoryPage(
                country = country,
                exchangeCode = exchangeCode,
                page = page,
                pageSize = 12
            ).onSuccess { res ->
                pagingState.value = DirectoryPagingState(
                    page = res.page,
                    hasMorePages = res.hasMorePages,
                    isLoadingMore = false,
                    totalCandidates = res.totalCandidates
                )
            }.onFailure {
                pagingState.value = pagingState.value.copy(isLoadingMore = false)
                repository.refreshCountryStocks(country, force = false)
            }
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

    class Factory(
        private val repository: MarketDataRepository,
        private val preferencesRepository: UserPreferencesRepository,
        private val initialCategory: MarketCategory?,
        private val initialCountryCode: String? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MarketsViewModel(
                repository = repository,
                preferencesRepository = preferencesRepository,
                initialCategory = initialCategory,
                initialCountryCode = initialCountryCode
            ) as T
        }
    }
}
