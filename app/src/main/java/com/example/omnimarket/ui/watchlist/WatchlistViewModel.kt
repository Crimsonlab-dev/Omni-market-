package com.example.omnimarket.ui.watchlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.omnimarket.data.local.UserPreferencesRepository
import com.example.omnimarket.domain.model.DisplayCurrency
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.repository.MarketDataRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WatchlistUiState(
    val items: List<MarketAsset> = emptyList(),
    val preferredCurrency: DisplayCurrency = DisplayCurrency.USD,
    val convertToPreferredCurrency: Boolean = false,
    val fxRatesFromUsd: Map<String, Double> = mapOf("USD" to 1.0),
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false
)

class WatchlistViewModel(
    private val repository: MarketDataRepository,
    preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val uiState: StateFlow<WatchlistUiState> = combine(
        repository.watchlistEntries,
        repository.marketSnapshot,
        preferencesRepository.preferences
    ) { entries, snapshot, prefs ->
        val assetsById = snapshot.assets.associateBy { it.id }
        val resolved = entries.map { entry ->
            assetsById[entry.assetId] ?: MarketAsset(
                id = entry.assetId,
                symbol = entry.symbol,
                name = entry.name,
                category = entry.category,
                currentPrice = 0.0,
                previousClose = null,
                changePercent = null,
                currencyCode = "USD",
                exchangeOrSource = entry.category.label,
                dataStatus = MarketDataStatus.CACHED,
                providerName = "Room Watchlist",
                lastUpdatedEpochMs = entry.addedAtEpochMs
            )
        }
        WatchlistUiState(
            items = resolved,
            preferredCurrency = prefs.preferredCurrency,
            convertToPreferredCurrency = prefs.convertToPreferredCurrency,
            fxRatesFromUsd = snapshot.fxRatesFromUsd,
            isRefreshing = snapshot.isRefreshing,
            isOffline = snapshot.isOffline
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WatchlistUiState()
    )

    fun moveUp(assetId: String) {
        viewModelScope.launch { repository.moveWatchlistItem(assetId, moveUp = true) }
    }

    fun moveDown(assetId: String) {
        viewModelScope.launch { repository.moveWatchlistItem(assetId, moveUp = false) }
    }

    fun remove(assetId: String) {
        viewModelScope.launch { repository.removeFromWatchlist(assetId) }
    }

    fun refresh() {
        viewModelScope.launch { repository.refreshAllMarkets(force = true) }
    }

    class Factory(
        private val repository: MarketDataRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WatchlistViewModel(repository, preferencesRepository) as T
        }
    }
}
