package com.example.omnimarket.ui.converter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.domain.model.CurrencyConversionRecord
import com.example.omnimarket.domain.model.DisplayCurrency
import com.example.omnimarket.ui.components.DataStatusBadge
import com.example.omnimarket.ui.components.GlassCard
import com.example.omnimarket.ui.components.GlassFilterChip
import com.example.omnimarket.ui.components.OmniIcons
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOmniMarketPalette
import java.util.Locale

@Composable
fun CurrencyConverterScreen(
    uiState: CurrencyConverterUiState,
    onBack: (() -> Unit)?,
    onAmountChange: (String) -> Unit,
    onSelectFromCurrency: (DisplayCurrency) -> Unit,
    onSelectToCurrency: (DisplayCurrency) -> Unit,
    onSwapCurrencies: () -> Unit,
    onClearAmount: () -> Unit,
    onSaveConversion: () -> Unit,
    onClearHistory: () -> Unit,
    onRefreshRates: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("converter_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "converter_header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("converter_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = palette.primaryText
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Currency Converter",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.primaryText
                    )
                    Text(
                        text = "12 global currencies with local conversion history",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText
                    )
                }
                IconButton(
                    onClick = onRefreshRates,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("converter_refresh_button")
                ) {
                    if (uiState.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = palette.primaryAccent
                        )
                    } else {
                        Icon(
                            imageVector = OmniIcons.refresh(),
                            contentDescription = stringResource(R.string.cd_refresh),
                            tint = palette.primaryAccent
                        )
                    }
                }
            }
        }

        // Amount & Result Glass Card
        item(key = "converter_card", contentType = "converter_box") {
            GlassCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Amount (${uiState.fromCurrency.code})",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.secondaryText
                    )
                    DataStatusBadge(status = uiState.dataStatus)
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = uiState.amountInput,
                    onValueChange = onAmountChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("converter_amount_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    prefix = {
                        Text(
                            text = uiState.fromCurrency.symbol,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.primaryAccent
                        )
                    },
                    trailingIcon = {
                        if (uiState.amountInput.isNotEmpty()) {
                            IconButton(
                                onClick = onClearAmount,
                                modifier = Modifier.testTag("converter_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = "Clear amount",
                                    tint = palette.secondaryText
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = palette.secondaryBackground.copy(alpha = 0.6f),
                        unfocusedContainerColor = palette.secondaryBackground.copy(alpha = 0.45f),
                        focusedBorderColor = palette.primaryAccent,
                        unfocusedBorderColor = palette.glassBorder,
                        focusedTextColor = palette.primaryText,
                        unfocusedTextColor = palette.primaryText,
                        cursorColor = palette.primaryAccent
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "From Currency",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.secondaryText
                )
                Spacer(modifier = Modifier.height(6.dp))
                CurrencyChipStrip(
                    selected = uiState.fromCurrency,
                    onSelect = onSelectFromCurrency,
                    prefix = "from"
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    OutlinedButton(
                        onClick = onSwapCurrencies,
                        border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("converter_swap_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapVert,
                            contentDescription = stringResource(R.string.cd_swap_currencies),
                            tint = palette.primaryAccent
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Swap ${uiState.fromCurrency.code} ↔ ${uiState.toCurrency.code}",
                            color = palette.primaryText
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "To Currency",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.secondaryText
                )
                Spacer(modifier = Modifier.height(6.dp))
                CurrencyChipStrip(
                    selected = uiState.toCurrency,
                    onSelect = onSelectToCurrency,
                    prefix = "to"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Converted Result Display
                val resultText = uiState.convertedAmount?.let {
                    MarketFormatters.formatConverterAmount(it, uiState.toCurrency.code)
                } ?: "—"
                val rateLine = uiState.exchangeRate?.let { rate ->
                    "1 ${uiState.fromCurrency.code} = ${String.format(Locale.US, "%.4f", rate)} ${uiState.toCurrency.code}"
                } ?: "Exchange rate unavailable"

                Text(
                    text = "Converted Amount (${uiState.toCurrency.code})",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.secondaryText
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = resultText,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.positive,
                    modifier = Modifier.testTag("converter_result_text")
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = rateLine,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = palette.primaryAccent
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Source: ${uiState.providerName} • ${MarketFormatters.formatTimestamp(uiState.updatedAtEpochMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )

                if (uiState.errorMessage != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warning
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = onSaveConversion,
                    enabled = uiState.convertedAmount != null && (uiState.amountInput.toDoubleOrNull() ?: 0.0) > 0.0,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = Color(0xFF080D19)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("converter_save_button")
                ) {
                    Icon(Icons.Filled.BookmarkAdd, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save Conversion to History", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.converter_disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
            }
        }

        // Saved History Header
        item(key = "converter_history_header", contentType = "section") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Conversion History (${uiState.history.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryText
                )
                if (uiState.history.isNotEmpty()) {
                    TextButton(
                        onClick = onClearHistory,
                        modifier = Modifier.testTag("converter_clear_history")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = null,
                            tint = palette.negative,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear", color = palette.negative)
                    }
                }
            }
        }

        if (uiState.history.isEmpty()) {
            item(key = "converter_history_empty", contentType = "empty") {
                GlassCard {
                    Text(
                        text = "No saved conversions yet. Tap 'Save Conversion to History' to log a reference conversion locally.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText
                    )
                }
            }
        } else {
            items(
                items = uiState.history,
                key = { "conv_${it.id}" },
                contentType = { "conversion_record" }
            ) { record ->
                ConversionHistoryCard(record)
            }
        }
    }
}

@Composable
private fun CurrencyChipStrip(
    selected: DisplayCurrency,
    onSelect: (DisplayCurrency) -> Unit,
    prefix: String
) {
    val palette = LocalOmniMarketPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DisplayCurrency.entries.forEach { currency ->
            GlassFilterChip(
                label = "${currency.code} ${currency.symbol.trim()}",
                selected = selected == currency,
                accentColor = palette.primaryAccent,
                onClick = { onSelect(currency) },
                testTag = "conv_${prefix}_${currency.code}"
            )
        }
    }
}

@Composable
private fun ConversionHistoryCard(record: CurrencyConversionRecord) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(contentPadding = PaddingValues(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${MarketFormatters.formatConverterAmount(record.amount, record.fromCurrency)} → " +
                        MarketFormatters.formatConverterAmount(record.convertedAmount, record.toCurrency),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = palette.primaryText
                )
                Text(
                    text = "Rate: ${String.format(Locale.US, "%.4f", record.rate)} • ${record.providerName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
            }
            Text(
                text = MarketFormatters.formatRelativeTime(record.timestampEpochMs),
                style = MaterialTheme.typography.labelSmall,
                color = palette.secondaryText
            )
        }
    }
}
