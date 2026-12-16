package com.example.omnimarket.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.omnimarket.data.local.UserPreferencesRepository
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketSnapshot
import com.example.omnimarket.domain.model.UserPreferences
import com.example.omnimarket.domain.repository.MarketDataRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: MarketDataRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UserPreferences()
    )

    val snapshot: StateFlow<MarketSnapshot> = repository.marketSnapshot.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MarketSnapshot(isRefreshing = true)
    )

    private var autoRefreshJob: Job? = null

    init {
        viewModelScope.launch {
            repository.refreshAllMarkets(force = false)
        }
    }

    fun startForegroundAutoRefresh() {
        if (autoRefreshJob?.isActive == true) return
        autoRefreshJob = viewModelScope.launch {
            while (isActive) {
                val intervalSec = preferences.value.refreshIntervalSeconds.coerceAtLeast(30)
                delay(intervalSec * 1000L)
                repository.refreshAllMarkets(force = false)
            }
        }
    }

    fun stopForegroundAutoRefresh() {
        autoRefreshJob?.cancel()
        autoRefreshJob = null
    }

    fun refreshNow() {
        viewModelScope.launch {
            repository.refreshAllMarkets(force = true)
        }
    }

    fun toggleWatchlist(asset: MarketAsset, currentlyWatchlisted: Boolean) {
        viewModelScope.launch {
            if (currentlyWatchlisted) {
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
            return MainViewModel(repository, preferencesRepository) as T
        }
    }
}
