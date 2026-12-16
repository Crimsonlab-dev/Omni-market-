package com.example.omnimarket.ui.assetdetails

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.omnimarket.data.local.UserPreferencesRepository
import com.example.omnimarket.domain.model.ChartRenderQuality
import com.example.omnimarket.domain.model.ChartTimeframe
import com.example.omnimarket.domain.model.DisplayCurrency
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketChartStyle
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.MetalUnit
import com.example.omnimarket.domain.model.OhlcCandle
import com.example.omnimarket.domain.model.PricePoint
import com.example.omnimarket.domain.repository.MarketDataRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AssetDetailsUiState(
    val isLoading: Boolean = true,
    val asset: MarketAsset? = null,
    val isWatchlisted: Boolean = false,
    val preferredCurrency: DisplayCurrency = DisplayCurrency.USD,
    val convertToPreferredCurrency: Boolean = false,
    val fxRatesFromUsd: Map<String, Double> = mapOf("USD" to 1.0),
    val selectedMetalUnit: MetalUnit = MetalUnit.TROY_OUNCE,
    val selectedTimeframe: ChartTimeframe = ChartTimeframe.D1,
    val chartPoints: List<PricePoint> = emptyList(),
    val chartCandles: List<OhlcCandle> = emptyList(),
    val isChartLoading: Boolean = false,
    val chartStatus: MarketDataStatus = MarketDataStatus.CACHED,
    val chartProviderName: String = "",
    val chartError: String? = null,
    val preferredChartStyle: MarketChartStyle = MarketChartStyle.AUTO,
    val chartRenderQuality: ChartRenderQuality = ChartRenderQuality.HIGH
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AssetDetailsViewModel(
    private val assetId: String,
    private val repository: MarketDataRepository,
    preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val loadedAsset = MutableStateFlow<MarketAsset?>(null)
    private val selectedMetalUnit = MutableStateFlow(MetalUnit.TROY_OUNCE)
    private val selectedTimeframe = MutableStateFlow(ChartTimeframe.D1)
    private val chartPoints = MutableStateFlow<List<PricePoint>>(emptyList())
    private val chartCandles = MutableStateFlow<List<OhlcCandle>>(emptyList())
    private val isChartLoading = MutableStateFlow(false)
    private val chartStatus = MutableStateFlow(MarketDataStatus.CACHED)
    private val chartProviderName = MutableStateFlow("")
    private val chartError = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            repository.recordAssetView(assetId)
            val asset = repository.getAssetById(assetId)
            loadedAsset.value = asset
            if (asset != null) {
                val initialFrame = asset.supportedTimeframes.firstOrNull { it == ChartTimeframe.D1 }
                    ?: asset.supportedTimeframes.firstOrNull()
                    ?: ChartTimeframe.W1
                selectedTimeframe.value = initialFrame
                loadChart(asset, initialFrame)
            }
        }

        // Real-time Binance WebSocket tick stream for crypto assets
        viewModelScope.launch {
            loadedAsset
                .filterNotNull()
                .distinctUntilChanged { old, new -> old.id == new.id && old.category == new.category }
                .flatMapLatest { asset ->
                    if (asset.category == MarketCategory.CRYPTO) {
                        repository.observeCryptoLiveTicks(asset)
                    } else {
                        kotlinx.coroutines.flow.emptyFlow()
                    }
                }
                .collectLatest { tick ->
                    val currentCandles = chartCandles.value
                    if (currentCandles.isNotEmpty()) {
                        val last = currentCandles.last()
                        val updatedLast = last.copy(
                            close = tick.lastPrice,
                            high = maxOf(last.high, tick.lastPrice),
                            low = minOf(last.low, tick.lastPrice)
                        )
                        val nextCandles = currentCandles.dropLast(1) + updatedLast
                        chartCandles.value = nextCandles
                        chartPoints.value = nextCandles.map { PricePoint(it.timestampEpochMs, it.close) }
                        chartStatus.value = MarketDataStatus.LIVE
                    }
                }
        }

        // Lifecycle-respectful controlled quote refresh when open
        viewModelScope.launch {
            combine(
                loadedAsset.filterNotNull().map { it.id to it.category }.distinctUntilChanged(),
                preferencesRepository.preferences.map { it.refreshIntervalSeconds }.distinctUntilChanged()
            ) { pair, intervalSec -> pair to intervalSec.coerceAtLeast(15) }
                .flatMapLatest { (assetPair, intervalSec) ->
                    flow {
                        while (true) {
                            delay(intervalSec * 1000L)
                            emit(assetPair)
                        }
                    }
                }
                .collectLatest { (_, category) ->
                    if (category != MarketCategory.CRYPTO) {
                        repository.refreshCategory(category, force = true)
                    }
                }
        }
    }

    val uiState: StateFlow<AssetDetailsUiState> = combine(
        repository.marketSnapshot,
        repository.watchlistEntries,
        preferencesRepository.preferences,
        combine(loadedAsset, selectedMetalUnit, selectedTimeframe) { a, u, tf -> Triple(a, u, tf) },
        combine(chartPoints, chartCandles, isChartLoading, chartStatus, combine(chartProviderName, chartError) { p, e -> p to e }) { pts, cnd, loading, st, pe ->
            ChartBundle(pts, cnd, loading, st, pe.first, pe.second)
        }
    ) { snapshot, watchlist, prefs, assetTriple, chart ->
        val (fallbackAsset, metalUnit, timeframe) = assetTriple
        val liveOrCached = snapshot.assets.firstOrNull { it.id == assetId } ?: fallbackAsset
        AssetDetailsUiState(
            isLoading = liveOrCached == null,
            asset = liveOrCached,
            isWatchlisted = watchlist.any { it.assetId == assetId },
            preferredCurrency = prefs.preferredCurrency,
            convertToPreferredCurrency = prefs.convertToPreferredCurrency,
            fxRatesFromUsd = snapshot.fxRatesFromUsd,
            selectedMetalUnit = metalUnit,
            selectedTimeframe = timeframe,
            chartPoints = chart.points,
            chartCandles = chart.candles,
            isChartLoading = chart.isLoading,
            chartStatus = chart.status,
            chartProviderName = chart.providerName,
            chartError = chart.error,
            preferredChartStyle = prefs.chartStyle,
            chartRenderQuality = prefs.chartRenderQuality
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AssetDetailsUiState()
    )

    fun selectTimeframe(timeframe: ChartTimeframe) {
        val asset = uiState.value.asset ?: return
        if (timeframe !in asset.supportedTimeframes) return
        selectedTimeframe.value = timeframe
        viewModelScope.launch {
            loadChart(asset, timeframe)
        }
    }

    fun selectMetalUnit(unit: MetalUnit) {
        selectedMetalUnit.value = unit
    }

    fun toggleWatchlist() {
        val asset = uiState.value.asset ?: return
        viewModelScope.launch {
            if (uiState.value.isWatchlisted) {
                repository.removeFromWatchlist(asset.id)
            } else {
                repository.addToWatchlist(asset)
            }
        }
    }

    fun refreshAsset() {
        val asset = uiState.value.asset ?: return
        viewModelScope.launch {
            repository.refreshCategory(asset.category, force = true)
            loadChart(asset, selectedTimeframe.value)
        }
    }

    private suspend fun loadChart(asset: MarketAsset, timeframe: ChartTimeframe) {
        if (asset.supportedTimeframes.isEmpty()) {
            chartPoints.value = emptyList()
            chartCandles.value = emptyList()
            chartError.value = "Historical chart not provided by ${asset.providerName}"
            return
        }
        isChartLoading.value = true
        chartError.value = null
        val result = repository.getHistoricalChart(asset, timeframe)
        chartPoints.value = result.points
        chartCandles.value = result.candles
        chartStatus.value = result.dataStatus
        chartProviderName.value = result.providerName
        chartError.value = result.errorMessage
        isChartLoading.value = false
    }

    private data class ChartBundle(
        val points: List<PricePoint>,
        val candles: List<OhlcCandle>,
        val isLoading: Boolean,
        val status: MarketDataStatus,
        val providerName: String,
        val error: String?
    )

    class Factory(
        private val assetId: String,
        private val repository: MarketDataRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AssetDetailsViewModel(assetId, repository, preferencesRepository) as T
        }
    }
}
