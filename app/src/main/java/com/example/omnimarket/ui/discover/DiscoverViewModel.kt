package com.example.omnimarket.ui.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.omnimarket.data.local.UserPreferencesRepository
import com.example.omnimarket.domain.model.DisplayCurrency
import com.example.omnimarket.domain.model.ExchangeDefinition
import com.example.omnimarket.domain.model.GlobalMarketRegistry
import com.example.omnimarket.domain.model.InstrumentSuggestion
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketCountry
import com.example.omnimarket.domain.model.RecentSearchItem
import com.example.omnimarket.domain.repository.MarketDataRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DiscoverUiState(
    val searchQuery: String = "",
    val selectedCategory: MarketCategory? = null,
    val selectedCountry: MarketCountry? = null,
    val selectedExchangeCode: String? = null,
    val availableExchanges: List<ExchangeDefinition> = GlobalMarketRegistry.exchanges,
    val indicesOnly: Boolean = false,
    val popularGlobal: List<MarketAsset> = emptyList(),
    val globalBenchmarks: List<MarketAsset> = emptyList(),
    val popularCrypto: List<MarketAsset> = emptyList(),
    val majorForex: List<MarketAsset> = emptyList(),
    val preciousMetals: List<MarketAsset> = emptyList(),
    val directoryResults: List<MarketAsset> = emptyList(),
    val suggestions: List<InstrumentSuggestion> = emptyList(),
    val recentSearches: List<RecentSearchItem> = emptyList(),
    val isSearchingRemote: Boolean = false,
    val hasMorePages: Boolean = false,
    val isLoadingMore: Boolean = false,
    val watchlistedIds: Set<String> = emptySet(),
    val preferredCurrency: DisplayCurrency = DisplayCurrency.USD,
    val convertToPreferredCurrency: Boolean = false,
    val fxRatesFromUsd: Map<String, Double> = mapOf("USD" to 1.0),
    val isRefreshing: Boolean = false
)

private data class DiscoverFilterState(
    val query: String = "",
    val category: MarketCategory? = null,
    val country: MarketCountry? = null,
    val exchangeCode: String? = null,
    val indicesOnly: Boolean = false
)

private data class DiscoverRemoteState(
    val results: List<MarketAsset>? = null,
    val activeQuery: String = "",
    val page: Int = 0,
    val hasMorePages: Boolean = false,
    val isSearching: Boolean = false,
    val isLoadingMore: Boolean = false
)

class DiscoverViewModel(
    private val repository: MarketDataRepository,
    preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedCategory = MutableStateFlow<MarketCategory?>(null)
    private val selectedCountry = MutableStateFlow<MarketCountry?>(null)
    private val selectedExchangeCode = MutableStateFlow<String?>(null)
    private val indicesOnly = MutableStateFlow(false)
    private val suggestions = MutableStateFlow<List<InstrumentSuggestion>>(emptyList())
    private val remoteState = MutableStateFlow(DiscoverRemoteState())

    private var suggestionJob: Job? = null
    private var searchJob: Job? = null

    private val filterFlow = combine(
        searchQuery,
        selectedCategory,
        selectedCountry,
        selectedExchangeCode,
        indicesOnly
    ) { q, c, ctry, ex, idxOnly ->
        DiscoverFilterState(q, c, ctry, ex, idxOnly)
    }

    val uiState: StateFlow<DiscoverUiState> = combine(
        repository.marketSnapshot,
        repository.watchlistEntries,
        preferencesRepository.preferences,
        filterFlow,
        combine(suggestions, repository.recentSearches, remoteState) { s, r, rem -> Triple(s, r, rem) }
    ) { snapshot, watchlist, prefs, filter, assist ->
        val (currentSuggestions, recentList, remote) = assist
        val trimmed = filter.query.trim()
        val allAssets = snapshot.assets
        val exchangesForCountry = if (filter.country != null) {
            GlobalMarketRegistry.exchangesForCountry(filter.country)
        } else {
            GlobalMarketRegistry.exchanges
        }

        val localFiltered = allAssets.filter { asset ->
            val catMatch = if (filter.indicesOnly) {
                asset.category == MarketCategory.STOCKS
            } else {
                filter.category == null || asset.category == filter.category
            }
            val countryMatch = filter.country == null ||
                asset.countryCode.equals(filter.country.code, ignoreCase = true)
            val exchangeMatch = filter.exchangeCode == null ||
                asset.exchangeCode.equals(filter.exchangeCode, ignoreCase = true)
            val indexMatch = !filter.indicesOnly || asset.isIndex
            val queryMatch = trimmed.isEmpty() ||
                asset.name.contains(trimmed, ignoreCase = true) ||
                asset.symbol.contains(trimmed, ignoreCase = true) ||
                asset.exchangeOrSource.contains(trimmed, ignoreCase = true) ||
                (asset.countryName?.contains(trimmed, ignoreCase = true) == true)
            catMatch && countryMatch && exchangeMatch && indexMatch && queryMatch
        }

        val combinedDirectory = if (
            remote.results != null &&
            trimmed.equals(remote.activeQuery, ignoreCase = true) &&
            trimmed.isNotEmpty()
        ) {
            (remote.results + localFiltered).distinctBy { it.id }
        } else {
            localFiltered
        }

        DiscoverUiState(
            searchQuery = filter.query,
            selectedCategory = filter.category,
            selectedCountry = filter.country,
            selectedExchangeCode = filter.exchangeCode,
            availableExchanges = exchangesForCountry,
            indicesOnly = filter.indicesOnly,
            globalBenchmarks = allAssets.filter { it.category == MarketCategory.STOCKS && it.isIndex },
            popularGlobal = allAssets.filter { it.category == MarketCategory.STOCKS && it.isPopular && !it.isIndex },
            popularCrypto = allAssets.filter { it.category == MarketCategory.CRYPTO && it.isPopular },
            majorForex = allAssets.filter { it.category == MarketCategory.FOREX && it.isPopular },
            preciousMetals = allAssets.filter {
                it.category == MarketCategory.GOLD || it.category == MarketCategory.SILVER
            },
            directoryResults = combinedDirectory,
            suggestions = if (trimmed.isEmpty()) emptyList() else currentSuggestions,
            recentSearches = recentList,
            isSearchingRemote = remote.isSearching,
            hasMorePages = remote.hasMorePages,
            isLoadingMore = remote.isLoadingMore,
            watchlistedIds = watchlist.map { it.assetId }.toSet(),
            preferredCurrency = prefs.preferredCurrency,
            convertToPreferredCurrency = prefs.convertToPreferredCurrency,
            fxRatesFromUsd = snapshot.fxRatesFromUsd,
            isRefreshing = snapshot.isRefreshing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DiscoverUiState()
    )

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            suggestions.value = emptyList()
            remoteState.value = DiscoverRemoteState()
            return
        }
        if (trimmed.length >= 2) {
            suggestionJob?.cancel()
            suggestionJob = viewModelScope.launch {
                delay(250)
                repository.fetchSearchSuggestions(trimmed, country = selectedCountry.value)
                    .onSuccess { list -> suggestions.value = list }
            }
        }
    }

    fun selectCategory(category: MarketCategory?) {
        selectedCategory.value = category
        if (category != null && category != MarketCategory.STOCKS) {
            selectedCountry.value = null
            selectedExchangeCode.value = null
            indicesOnly.value = false
        }
    }

    fun selectCountry(country: MarketCountry?) {
        selectedCountry.value = country
        selectedExchangeCode.value = null
        if (country != null && selectedCategory.value != null && selectedCategory.value != MarketCategory.STOCKS) {
            selectedCategory.value = MarketCategory.STOCKS
        }
        if (country != null) {
            viewModelScope.launch {
                repository.refreshCountryStocks(country, force = false)
            }
        }
    }

    fun selectExchange(exchangeCode: String?) {
        selectedExchangeCode.value = exchangeCode
    }

    fun toggleIndicesOnly(enabled: Boolean) {
        indicesOnly.value = enabled
        if (enabled && selectedCategory.value != null && selectedCategory.value != MarketCategory.STOCKS) {
            selectedCategory.value = MarketCategory.STOCKS
        }
    }

    fun submitDirectorySearch() {
        val trimmed = searchQuery.value.trim()
        if (trimmed.isEmpty()) return
        suggestions.value = emptyList()
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            remoteState.value = DiscoverRemoteState(isSearching = true, activeQuery = trimmed)
            repository.searchDirectory(
                query = trimmed,
                country = selectedCountry.value,
                exchangeCode = selectedExchangeCode.value,
                page = 0,
                pageSize = 12
            )
                .onSuccess { res ->
                    res.items.firstOrNull()?.let { first ->
                        repository.recordRecentSearch(
                            symbol = first.symbol,
                            name = first.name,
                            countryName = first.countryName,
                            exchangeCode = first.exchangeCode
                        )
                    }
                    remoteState.value = DiscoverRemoteState(
                        results = res.items,
                        activeQuery = trimmed,
                        page = 0,
                        hasMorePages = res.hasMorePages,
                        isSearching = false
                    )
                }
                .onFailure {
                    remoteState.value = remoteState.value.copy(isSearching = false)
                }
        }
    }

    fun selectSuggestion(suggestion: InstrumentSuggestion) {
        suggestions.value = emptyList()
        searchQuery.value = suggestion.symbol
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            remoteState.value = DiscoverRemoteState(isSearching = true, activeQuery = suggestion.symbol)
            repository.recordRecentSearch(
                symbol = suggestion.symbol,
                name = suggestion.name,
                countryName = suggestion.countryName,
                exchangeCode = suggestion.exchangeCode
            )
            repository.lookupStockSymbol(suggestion.symbol)
                .onSuccess { asset ->
                    remoteState.value = DiscoverRemoteState(
                        results = listOf(asset),
                        activeQuery = suggestion.symbol,
                        page = 0,
                        hasMorePages = false,
                        isSearching = false
                    )
                }
                .onFailure {
                    remoteState.value = remoteState.value.copy(isSearching = false)
                }
        }
    }

    fun selectRecentSearch(item: RecentSearchItem) {
        suggestions.value = emptyList()
        searchQuery.value = item.symbol
        submitDirectorySearch()
    }

    fun loadMoreSearchResults() {
        val current = remoteState.value
        if (current.isLoadingMore || !current.hasMorePages || current.activeQuery.isEmpty()) return
        val nextPage = current.page + 1
        viewModelScope.launch {
            remoteState.value = current.copy(isLoadingMore = true)
            repository.searchDirectory(
                query = current.activeQuery,
                country = selectedCountry.value,
                exchangeCode = selectedExchangeCode.value,
                page = nextPage,
                pageSize = 12
            )
                .onSuccess { res ->
                    val merged = ((current.results.orEmpty()) + res.items).distinctBy { it.id }
                    remoteState.value = current.copy(
                        results = merged,
                        page = nextPage,
                        hasMorePages = res.hasMorePages,
                        isLoadingMore = false
                    )
                }
                .onFailure {
                    remoteState.value = current.copy(isLoadingMore = false)
                }
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { repository.clearRecentSearches() }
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
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DiscoverViewModel(repository, preferencesRepository) as T
        }
    }
}
