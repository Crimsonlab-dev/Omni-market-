package com.example.omnimarket.ui.converter

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.domain.model.CurrencyConversionRecord
import com.example.omnimarket.domain.model.DisplayCurrency
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.repository.MarketDataRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CurrencyConverterUiState(
    val amountInput: String = "100",
    val fromCurrency: DisplayCurrency = DisplayCurrency.USD,
    val toCurrency: DisplayCurrency = DisplayCurrency.INR,
    val exchangeRate: Double? = null,
    val convertedAmount: Double? = null,
    val providerName: String = "Reference FX Feed",
    val dataStatus: MarketDataStatus = MarketDataStatus.DELAYED,
    val updatedAtEpochMs: Long = 0L,
    val isOffline: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val history: List<CurrencyConversionRecord> = emptyList()
)

class CurrencyConverterViewModel(
    private val repository: MarketDataRepository
) : ViewModel() {

    private val amountInput = MutableStateFlow("100")
    private val fromCurrency = MutableStateFlow(DisplayCurrency.USD)
    private val toCurrency = MutableStateFlow(DisplayCurrency.INR)
    private val isRefreshing = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)

    init {
        refreshRates()
    }

    val uiState: StateFlow<CurrencyConverterUiState> = combine(
        repository.marketSnapshot,
        repository.conversionHistory,
        combine(amountInput, fromCurrency, toCurrency) { amt, from, to -> Triple(amt, from, to) },
        combine(isRefreshing, errorMessage) { loading, err -> loading to err }
    ) { snapshot, history, inputTriple, statusPair ->
        val (rawAmt, from, to) = inputTriple
        val (loading, err) = statusPair
        val parsedAmount = rawAmt.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
        val rate = MarketFormatters.computeDirectExchangeRate(
            sourceCurrency = from.code,
            targetCurrency = to.code,
            fxRatesFromUsd = snapshot.fxRatesFromUsd
        )
        val converted = if (parsedAmount != null && rate != null) parsedAmount * rate else null

        CurrencyConverterUiState(
            amountInput = rawAmt,
            fromCurrency = from,
            toCurrency = to,
            exchangeRate = rate,
            convertedAmount = converted,
            providerName = snapshot.fxProviderName,
            dataStatus = snapshot.fxStatus,
            updatedAtEpochMs = snapshot.fxUpdatedEpochMs.takeIf { it > 0L } ?: snapshot.lastUpdatedEpochMs,
            isOffline = snapshot.isOffline,
            isRefreshing = loading,
            errorMessage = err ?: if (rate == null) "Exchange rate unavailable for ${from.code}/${to.code}" else null,
            history = history
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CurrencyConverterUiState()
    )

    fun updateAmount(input: String) {
        // Allow digits and at most one decimal point
        val filtered = buildString {
            var dotSeen = false
            for (ch in input) {
                if (ch.isDigit()) append(ch)
                else if (ch == '.' && !dotSeen) {
                    dotSeen = true
                    append(ch)
                }
            }
        }
        amountInput.value = filtered
    }

    fun selectFromCurrency(currency: DisplayCurrency) {
        fromCurrency.value = currency
    }

    fun selectToCurrency(currency: DisplayCurrency) {
        toCurrency.value = currency
    }

    fun swapCurrencies() {
        val currentFrom = fromCurrency.value
        fromCurrency.value = toCurrency.value
        toCurrency.value = currentFrom
    }

    fun clearAmount() {
        amountInput.value = ""
    }

    fun saveCurrentConversion() {
        val state = uiState.value
        val amt = state.amountInput.toDoubleOrNull() ?: return
        val rate = state.exchangeRate ?: return
        val converted = state.convertedAmount ?: return
        if (amt <= 0.0) return
        viewModelScope.launch {
            repository.saveConversionRecord(
                CurrencyConversionRecord(
                    amount = amt,
                    fromCurrency = state.fromCurrency.code,
                    toCurrency = state.toCurrency.code,
                    rate = rate,
                    convertedAmount = converted,
                    providerName = state.providerName,
                    timestampEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearConversionHistory()
        }
    }

    fun refreshRates() {
        viewModelScope.launch {
            isRefreshing.value = true
            errorMessage.value = null
            repository.refreshFxRatesForConverter(force = true)
                .onFailure { err ->
                    errorMessage.value = err.message ?: "Unable to refresh FX rates"
                }
            isRefreshing.value = false
        }
    }

    class Factory(
        private val repository: MarketDataRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CurrencyConverterViewModel(repository) as T
        }
    }
}
