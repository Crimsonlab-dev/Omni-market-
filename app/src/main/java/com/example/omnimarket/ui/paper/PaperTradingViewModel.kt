package com.example.omnimarket.ui.paper

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.omnimarket.data.local.UserPreferencesRepository
import com.example.omnimarket.domain.model.ChartTimeframe
import com.example.omnimarket.domain.model.DEFAULT_VIRTUAL_CASH_INR
import com.example.omnimarket.domain.model.EducationalMutualFund
import com.example.omnimarket.domain.model.HistoricalChartResult
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketChartStyle
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.PaperLanguage
import com.example.omnimarket.domain.model.PaperOrderRequest
import com.example.omnimarket.domain.model.PaperOrderSide
import com.example.omnimarket.domain.model.PaperOrderType
import com.example.omnimarket.domain.model.PaperPracticeTaskId
import com.example.omnimarket.domain.model.PaperTradingDashboardState
import com.example.omnimarket.domain.model.UserPreferences
import com.example.omnimarket.domain.model.VirtualMutualFundHolding
import com.example.omnimarket.domain.paper.PaperTradingEngine
import com.example.omnimarket.domain.repository.MarketDataRepository
import com.example.omnimarket.domain.repository.PaperTradingRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale
import java.util.UUID

data class PaperTicketDraft(
    val selectedTab: Int = 0,
    val selectedAssetId: String? = null,
    val assetFilterQuery: String = "",
    val orderSide: PaperOrderSide = PaperOrderSide.BUY,
    val orderType: PaperOrderType = PaperOrderType.MARKET,
    val quantityInput: String = "1",
    val targetPriceInput: String = "",
    val stopLossInput: String = "",
    val takeProfitInput: String = "",
    val selectedTimeframe: ChartTimeframe = ChartTimeframe.D1,
    val chartResult: HistoricalChartResult = HistoricalChartResult(
        points = emptyList(),
        dataStatus = MarketDataStatus.DELAYED,
        providerName = "",
        fetchedAtEpochMs = 0L
    ),
    val isLoadingChart: Boolean = false,
    val isRefreshing: Boolean = false,
    val isSubmitting: Boolean = false,
    val feedbackMessage: String? = null,
    val isFeedbackError: Boolean = false
)

data class PaperTradingUiState(
    val dashboard: PaperTradingDashboardState = PaperTradingDashboardState(),
    val availableAssets: List<MarketAsset> = emptyList(),
    val filteredAssets: List<MarketAsset> = emptyList(),
    val selectedAsset: MarketAsset? = null,
    val fxRatesFromUsd: Map<String, Double> = emptyMap(),
    val chartStyle: MarketChartStyle = MarketChartStyle.PRO,
    val highQualityCharts: Boolean = true,
    val selectedTab: Int = 0,
    val assetFilterQuery: String = "",
    val orderSide: PaperOrderSide = PaperOrderSide.BUY,
    val orderType: PaperOrderType = PaperOrderType.MARKET,
    val quantityInput: String = "1",
    val targetPriceInput: String = "",
    val stopLossInput: String = "",
    val takeProfitInput: String = "",
    val selectedTimeframe: ChartTimeframe = ChartTimeframe.D1,
    val chartResult: HistoricalChartResult = HistoricalChartResult(
        points = emptyList(),
        dataStatus = MarketDataStatus.DELAYED,
        providerName = "",
        fetchedAtEpochMs = 0L
    ),
    val isLoadingChart: Boolean = false,
    val isRefreshing: Boolean = false,
    val isSubmitting: Boolean = false,
    val isAdvancedMode: Boolean = false,
    val mutualFundCatalog: List<EducationalMutualFund> = PaperTradingEngine.educationalMutualFundsCatalog,
    val mutualFundHoldings: List<VirtualMutualFundHolding> = emptyList(),
    val feedbackMessage: String? = null,
    val isFeedbackError: Boolean = false
)

class PaperTradingViewModel(
    private val paperRepository: PaperTradingRepository,
    private val marketRepository: MarketDataRepository,
    private val preferencesRepository: UserPreferencesRepository? = null,
    initialAssetId: String? = null,
    initialTab: Int = 0
) : ViewModel() {

    private val draft = MutableStateFlow(
        PaperTicketDraft(
            selectedTab = initialTab.coerceIn(0, 4),
            selectedAssetId = initialAssetId
        )
    )
    private val localAdvancedMode = MutableStateFlow<Boolean?>(null)
    private val localMutualFunds = MutableStateFlow<List<VirtualMutualFundHolding>?>(null)
    private var chartJob: Job? = null
    private var lastLoadedChartKey: String? = null

    private val jsonCodec = Json { ignoreUnknownKeys = true }
    private val prefsFlow = preferencesRepository?.preferences ?: flowOf(UserPreferences())

    init {
        viewModelScope.launch {
            paperRepository.ensureInitialized()
            paperRepository.evaluatePendingOrdersAgainstLiveMarket()
        }
    }

    val uiState: StateFlow<PaperTradingUiState> = combine(
        paperRepository.dashboardState,
        marketRepository.marketSnapshot,
        draft,
        prefsFlow,
        combine(localAdvancedMode, localMutualFunds) { adv, mf -> adv to mf }
    ) { dashboard, snapshot, ticket, prefs, localPair ->
        val (advOverride, mfOverride) = localPair
        val tradeableAssets = snapshot.assets
            .filter { it.currentPrice.isFinite() && it.currentPrice > 0.0 }
            .sortedWith(
                compareByDescending<MarketAsset> { it.id in dashboard.positions.map { p -> p.assetId } }
                    .thenByDescending { it.isPopular }
                    .thenBy { it.symbol }
            )
        val query = ticket.assetFilterQuery.trim()
        val filtered = if (query.isEmpty()) {
            tradeableAssets
        } else {
            tradeableAssets.filter {
                it.symbol.contains(query, ignoreCase = true) ||
                    it.name.contains(query, ignoreCase = true) ||
                    it.exchangeCode?.contains(query, ignoreCase = true) == true
            }
        }
        val resolvedAsset = tradeableAssets.firstOrNull { it.id == ticket.selectedAssetId }
            ?: tradeableAssets.firstOrNull()
        if (resolvedAsset != null) {
            val chartKey = "${resolvedAsset.id}_${ticket.selectedTimeframe.name}"
            if (chartKey != lastLoadedChartKey) {
                lastLoadedChartKey = chartKey
                loadChartForAsset(resolvedAsset, ticket.selectedTimeframe)
            }
        }

        val resolvedMfHoldings = mfOverride ?: runCatching {
            jsonCodec.decodeFromString<List<VirtualMutualFundHolding>>(prefs.virtualMutualFundsJson)
        }.getOrDefault(emptyList())

        PaperTradingUiState(
            dashboard = dashboard,
            availableAssets = tradeableAssets,
            filteredAssets = filtered,
            selectedAsset = resolvedAsset,
            fxRatesFromUsd = snapshot.fxRatesFromUsd,
            chartStyle = prefs.chartStyle,
            highQualityCharts = prefs.chartRenderQuality.name == "HIGH",
            selectedTab = ticket.selectedTab,
            assetFilterQuery = ticket.assetFilterQuery,
            orderSide = ticket.orderSide,
            orderType = ticket.orderType,
            quantityInput = ticket.quantityInput,
            targetPriceInput = ticket.targetPriceInput,
            stopLossInput = ticket.stopLossInput,
            takeProfitInput = ticket.takeProfitInput,
            selectedTimeframe = ticket.selectedTimeframe,
            chartResult = ticket.chartResult,
            isLoadingChart = ticket.isLoadingChart,
            isRefreshing = ticket.isRefreshing || snapshot.isRefreshing,
            isSubmitting = ticket.isSubmitting,
            isAdvancedMode = advOverride ?: prefs.paperAdvancedMode,
            mutualFundCatalog = PaperTradingEngine.educationalMutualFundsCatalog,
            mutualFundHoldings = resolvedMfHoldings,
            feedbackMessage = ticket.feedbackMessage,
            isFeedbackError = ticket.isFeedbackError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PaperTradingUiState(selectedTab = initialTab.coerceIn(0, 4))
    )

    fun selectTab(index: Int) {
        draft.update { it.copy(selectedTab = index.coerceIn(0, 4)) }
    }

    fun setTradingMode(advanced: Boolean) {
        localAdvancedMode.value = advanced
        if (!advanced) {
            draft.update { it.copy(orderType = PaperOrderType.MARKET, feedbackMessage = null) }
        }
        viewModelScope.launch {
            preferencesRepository?.setPaperAdvancedMode(advanced)
        }
    }

    fun addVirtualMutualFundSimulation(
        fund: EducationalMutualFund,
        isSip: Boolean,
        amountInr: Double
    ) {
        if (!amountInr.isFinite() || amountInr <= 0.0) {
            draft.update { it.copy(feedbackMessage = "Enter a virtual amount greater than zero.", isFeedbackError = true) }
            return
        }
        val units = amountInr / fund.navInr.coerceAtLeast(1.0)
        val holding = VirtualMutualFundHolding(
            id = "mf_${UUID.randomUUID().toString().take(10)}",
            fundId = fund.id,
            fundName = fund.nameEn,
            categoryLabel = fund.categoryEn,
            modeLabel = if (isSip) "Monthly Virtual SIP" else "Virtual Lump-Sum",
            investedInr = amountInr,
            currentValueInr = amountInr,
            units = units,
            nav = fund.navInr,
            expectedAnnualReturnPct = fund.illustrativeAnnualReturnPct,
            createdAtEpochMs = System.currentTimeMillis()
        )
        val updatedList = listOf(holding) + uiState.value.mutualFundHoldings
        localMutualFunds.value = updatedList
        viewModelScope.launch {
            preferencesRepository?.saveVirtualMutualFundsJson(jsonCodec.encodeToString(updatedList))
        }
        draft.update {
            it.copy(
                feedbackMessage = "Simulated ${holding.modeLabel}: ₹${String.format(Locale.US, "%,.0f", amountInr)} in ${fund.nameEn} (Educational Demo).",
                isFeedbackError = false
            )
        }
    }

    fun removeVirtualMutualFundHolding(holdingId: String) {
        val updatedList = uiState.value.mutualFundHoldings.filterNot { it.id == holdingId }
        localMutualFunds.value = updatedList
        viewModelScope.launch {
            preferencesRepository?.saveVirtualMutualFundsJson(jsonCodec.encodeToString(updatedList))
        }
    }

    fun selectAsset(assetId: String, switchToTradeTab: Boolean = false) {
        val chosen = uiState.value.availableAssets.firstOrNull { it.id == assetId }
        lastLoadedChartKey = null
        draft.update {
            it.copy(
                selectedAssetId = assetId,
                selectedTab = if (switchToTradeTab) 1 else it.selectedTab,
                targetPriceInput = chosen?.currentPrice?.let { p -> formatNumericInput(p) } ?: "",
                stopLossInput = "",
                takeProfitInput = "",
                feedbackMessage = null
            )
        }
    }

    fun updateAssetFilterQuery(query: String) {
        draft.update { it.copy(assetFilterQuery = query) }
    }

    fun selectTimeframe(timeframe: ChartTimeframe) {
        lastLoadedChartKey = null
        draft.update { it.copy(selectedTimeframe = timeframe) }
        uiState.value.selectedAsset?.let { loadChartForAsset(it, timeframe) }
    }

    fun setChartStyle(style: MarketChartStyle) {
        viewModelScope.launch {
            preferencesRepository?.setChartStyle(style)
        }
    }

    fun setOrderSide(side: PaperOrderSide) {
        draft.update { it.copy(orderSide = side, feedbackMessage = null) }
    }

    fun setOrderType(type: PaperOrderType) {
        val currentPrice = uiState.value.selectedAsset?.currentPrice
        draft.update {
            val prefill = if (type != PaperOrderType.MARKET && it.targetPriceInput.isBlank() && currentPrice != null) {
                formatNumericInput(currentPrice)
            } else {
                it.targetPriceInput
            }
            it.copy(orderType = type, targetPriceInput = prefill, feedbackMessage = null)
        }
    }

    fun updateQuantityInput(value: String) {
        draft.update { it.copy(quantityInput = filterDecimalInput(value), feedbackMessage = null) }
    }

    fun updateTargetPriceInput(value: String) {
        draft.update { it.copy(targetPriceInput = filterDecimalInput(value), feedbackMessage = null) }
    }

    fun updateStopLossInput(value: String) {
        draft.update { it.copy(stopLossInput = filterDecimalInput(value), feedbackMessage = null) }
    }

    fun updateTakeProfitInput(value: String) {
        draft.update { it.copy(takeProfitInput = filterDecimalInput(value), feedbackMessage = null) }
    }

    fun applyCashPercentagePreset(fractionOfCash: Double) {
        val state = uiState.value
        val asset = state.selectedAsset ?: return
        if (state.orderSide == PaperOrderSide.SELL) {
            val held = state.dashboard.positions.firstOrNull { it.assetId == asset.id }?.quantity ?: 0.0
            if (held > 0.0) {
                val qty = (held * fractionOfCash).coerceAtMost(held)
                draft.update { it.copy(quantityInput = formatNumericInput(qty), feedbackMessage = null) }
            }
            return
        }
        val fx = PaperTradingEngine.fxToInr(asset.currencyCode, state.fxRatesFromUsd)
        val unitCostInr = asset.currentPrice * fx * (1.0 + (state.dashboard.account.feePercent / 100.0) + 0.002)
        if (unitCostInr <= 0.0) return
        val budgetInr = state.dashboard.account.virtualCashInr * fractionOfCash.coerceIn(0.05, 0.98)
        val rawQty = budgetInr / unitCostInr
        val roundedQty = if (rawQty >= 1.0) kotlin.math.floor(rawQty).coerceAtLeast(1.0) else (kotlin.math.floor(rawQty * 1000.0) / 1000.0)
        if (roundedQty > 0.0) {
            draft.update { it.copy(quantityInput = formatNumericInput(roundedQty), feedbackMessage = null) }
        }
    }

    fun submitOrder() {
        val state = uiState.value
        val asset = state.selectedAsset
        if (asset == null) {
            draft.update { it.copy(feedbackMessage = "Select a market instrument first.", isFeedbackError = true) }
            return
        }
        val qty = state.quantityInput.toDoubleOrNull()
        if (qty == null || !qty.isFinite() || qty <= 0.0) {
            draft.update { it.copy(feedbackMessage = "Enter a valid quantity greater than zero.", isFeedbackError = true) }
            return
        }
        val target = if (state.orderType == PaperOrderType.MARKET) null else state.targetPriceInput.toDoubleOrNull()
        if (state.orderType != PaperOrderType.MARKET && (target == null || target <= 0.0)) {
            draft.update { it.copy(feedbackMessage = "Enter a valid ${state.orderType.label} trigger price.", isFeedbackError = true) }
            return
        }
        val sl = state.stopLossInput.trim().takeIf { it.isNotEmpty() }?.let {
            val parsed = it.toDoubleOrNull()
            if (parsed == null || parsed <= 0.0) {
                draft.update { d -> d.copy(feedbackMessage = "Stop-Loss price must be a positive number.", isFeedbackError = true) }
                return
            }
            parsed
        }
        val tp = state.takeProfitInput.trim().takeIf { it.isNotEmpty() }?.let {
            val parsed = it.toDoubleOrNull()
            if (parsed == null || parsed <= 0.0) {
                draft.update { d -> d.copy(feedbackMessage = "Take-Profit price must be a positive number.", isFeedbackError = true) }
                return
            }
            parsed
        }

        viewModelScope.launch {
            draft.update { it.copy(isSubmitting = true, feedbackMessage = null) }
            val result = paperRepository.placeDemoOrder(
                PaperOrderRequest(
                    assetId = asset.id,
                    side = state.orderSide,
                    orderType = state.orderType,
                    quantity = qty,
                    targetPriceNative = target,
                    stopLossNative = sl,
                    takeProfitNative = tp
                )
            )
            draft.update {
                it.copy(
                    isSubmitting = false,
                    feedbackMessage = result.message,
                    isFeedbackError = !result.accepted,
                    stopLossInput = if (result.accepted) "" else it.stopLossInput,
                    takeProfitInput = if (result.accepted) "" else it.takeProfitInput
                )
            }
        }
    }

    fun quickClosePosition(assetId: String) {
        val pos = uiState.value.dashboard.positions.firstOrNull { it.assetId == assetId } ?: return
        viewModelScope.launch {
            val res = paperRepository.placeDemoOrder(
                PaperOrderRequest(
                    assetId = pos.assetId,
                    side = PaperOrderSide.SELL,
                    orderType = PaperOrderType.MARKET,
                    quantity = pos.quantity
                )
            )
            draft.update {
                it.copy(
                    feedbackMessage = res.message,
                    isFeedbackError = !res.accepted
                )
            }
        }
    }

    fun cancelOrder(orderId: String) {
        viewModelScope.launch {
            val ok = paperRepository.cancelPendingOrder(orderId)
            draft.update {
                it.copy(
                    feedbackMessage = if (ok) "Pending demo order cancelled." else "Order could not be cancelled.",
                    isFeedbackError = !ok
                )
            }
        }
    }

    fun refreshMarketAndEvaluate() {
        viewModelScope.launch {
            draft.update { it.copy(isRefreshing = true) }
            marketRepository.refreshAllMarkets(force = true)
            paperRepository.evaluatePendingOrdersAgainstLiveMarket()
            uiState.value.selectedAsset?.let { loadChartForAsset(it, draft.value.selectedTimeframe) }
            draft.update { it.copy(isRefreshing = false) }
        }
    }

    fun resetAccount(startingCashInr: Double = DEFAULT_VIRTUAL_CASH_INR) {
        viewModelScope.launch {
            paperRepository.resetVirtualAccount(startingCashInr)
            draft.update {
                it.copy(
                    feedbackMessage = "DEMO balance reset to ₹${String.format(Locale.US, "%,.0f", startingCashInr)} (Virtual Money Only).",
                    isFeedbackError = false
                )
            }
        }
    }

    fun updateSimulationConfig(feePercent: Double, spreadBps: Double, slippageBps: Double) {
        viewModelScope.launch {
            paperRepository.updateSimulationConfig(feePercent, spreadBps, slippageBps)
            draft.update {
                it.copy(
                    feedbackMessage = "Simulation costs updated (Fee ${feePercent}%, Spread ${spreadBps.toInt()} bps).",
                    isFeedbackError = false
                )
            }
        }
    }

    fun setLearningLanguage(language: PaperLanguage) {
        viewModelScope.launch {
            paperRepository.setLearningLanguage(language)
        }
    }

    fun markLessonCompleted(lessonId: String) {
        viewModelScope.launch {
            paperRepository.markLessonCompleted(lessonId)
        }
    }

    fun markPracticeTaskCompleted(taskId: PaperPracticeTaskId) {
        viewModelScope.launch {
            paperRepository.markPracticeTaskCompleted(taskId)
            draft.update {
                it.copy(
                    feedbackMessage = "Practice exercise '${taskId.titleEn}' marked completed!",
                    isFeedbackError = false
                )
            }
        }
    }

    fun dismissFeedback() {
        draft.update { it.copy(feedbackMessage = null) }
    }

    private fun loadChartForAsset(asset: MarketAsset, timeframe: ChartTimeframe) {
        chartJob?.cancel()
        chartJob = viewModelScope.launch {
            draft.update { it.copy(isLoadingChart = true) }
            val result = marketRepository.getHistoricalChart(asset, timeframe)
            draft.update {
                it.copy(
                    chartResult = if (result.points.isEmpty() && result.candles.isEmpty()) {
                        result.copy(dataStatus = MarketDataStatus.CACHED)
                    } else {
                        result
                    },
                    isLoadingChart = false
                )
            }
        }
    }

    private fun filterDecimalInput(raw: String): String {
        val cleaned = raw.filter { it.isDigit() || it == '.' }
        val firstDot = cleaned.indexOf('.')
        return if (firstDot == -1) cleaned
        else cleaned.substring(0, firstDot + 1) + cleaned.substring(firstDot + 1).replace(".", "")
    }

    private fun formatNumericInput(value: Double): String {
        return when {
            value >= 100.0 -> String.format(Locale.US, "%.2f", value)
            value >= 1.0 -> String.format(Locale.US, "%.2f", value)
            else -> String.format(Locale.US, "%.4f", value)
        }
    }

    class Factory(
        private val paperRepository: PaperTradingRepository,
        private val marketRepository: MarketDataRepository,
        private val preferencesRepository: UserPreferencesRepository? = null,
        private val initialAssetId: String? = null,
        private val initialTab: Int = 0
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PaperTradingViewModel(
                paperRepository = paperRepository,
                marketRepository = marketRepository,
                preferencesRepository = preferencesRepository,
                initialAssetId = initialAssetId,
                initialTab = initialTab
            ) as T
        }
    }
}
