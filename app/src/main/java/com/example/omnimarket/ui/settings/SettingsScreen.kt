package com.example.omnimarket.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.omnimarket.domain.model.AiPerformanceMode
import com.example.omnimarket.domain.model.AiProviderType
import com.example.omnimarket.domain.model.AiResponseLength
import com.example.omnimarket.domain.model.AppThemeMode
import com.example.omnimarket.domain.model.ChartColorPreset
import com.example.omnimarket.domain.model.ChartRenderQuality
import com.example.omnimarket.domain.model.DisplayCurrency
import com.example.omnimarket.domain.model.GlobalMarketRegistry
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketChartStyle
import com.example.omnimarket.domain.model.MarketCountry
import com.example.omnimarket.domain.model.NewsCategory
import com.example.omnimarket.domain.model.TickerSpeed
import com.example.omnimarket.domain.model.UiFontScale
import com.example.omnimarket.ui.components.CountryFlagIcon
import com.example.omnimarket.ui.components.GlassCard
import com.example.ui.theme.LocalOmniMarketPalette
import com.example.ui.theme.OmniTypographyTokens
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetPreferredCurrency: (DisplayCurrency) -> Unit,
    onSetConvertToPreferredCurrency: (Boolean) -> Unit,
    onSetDefaultCategory: (MarketCategory) -> Unit,
    onSetRefreshInterval: (Int) -> Unit,
    onSetNotificationsEnabled: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    onDismissCacheMessage: () -> Unit,
    modifier: Modifier = Modifier,
    onSetThemeMode: (AppThemeMode) -> Unit = {},
    onSetChartStyle: (MarketChartStyle) -> Unit = {},
    onSetChartColorPreset: (ChartColorPreset) -> Unit = {},
    onSetFontScale: (UiFontScale) -> Unit = {},
    onSetCompactLayout: (Boolean) -> Unit = {},
    onSetDefaultCountryAndExchange: (String?, String?) -> Unit = { _, _ -> },
    onSetTickerEnabled: (Boolean) -> Unit = {},
    onSetTickerSpeed: (TickerSpeed) -> Unit = {},
    onSetTickerShowPrice: (Boolean) -> Unit = {},
    onSetTickerShowPercent: (Boolean) -> Unit = {},
    onToggleTickerCategory: (MarketCategory) -> Unit = {},
    onSelectAiProvider: (AiProviderType) -> Unit = {},
    onSelectAiModel: (String) -> Unit = {},
    onUpdateCustomEndpoint: (String) -> Unit = {},
    onUpdateApiKeyInput: (String) -> Unit = {},
    onSetAiStreamingEnabled: (Boolean) -> Unit = {},
    onSetAiResponseLength: (AiResponseLength) -> Unit = {},
    onSetAiTemperature: (Float) -> Unit = {},
    onSetAiPerformanceMode: (AiPerformanceMode) -> Unit = {},
    onSaveAiConfiguration: () -> Unit = {},
    onClearAiCredentials: () -> Unit = {},
    onFetchAiModels: () -> Unit = {},
    onTestAiConnection: () -> Unit = {},
    onSetPreferredNewsCategory: (NewsCategory) -> Unit = {},
    onSetNewsThumbnailsEnabled: (Boolean) -> Unit = {},
    onSetInAppNewsReaderEnabled: (Boolean) -> Unit = {},
    onSetBreakingNewsAlertsEnabled: (Boolean) -> Unit = {},
    onSetReduceAnimations: (Boolean) -> Unit = {},
    onSetDataSaverMode: (Boolean) -> Unit = {},
    onSetChartRenderQuality: (ChartRenderQuality) -> Unit = {}
) {
    val palette = LocalOmniMarketPalette.current
    val prefs = uiState.preferences

    var appearanceExpanded by remember { mutableStateOf(true) }
    var marketsExpanded by remember { mutableStateOf(true) }
    var aiExpanded by remember { mutableStateOf(true) }
    var newsExpanded by remember { mutableStateOf(true) }
    var perfExpanded by remember { mutableStateOf(true) }
    var showApiKeyPlain by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "settings_header", contentType = "header") {
            Column {
                Text(
                    text = "Settings",
                    style = OmniTypographyTokens.pageTitle,
                    color = palette.primaryText
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Appearance, global markets, AI providers, news & performance",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
            }
        }

        // 1. APPEARANCE
        item(key = "settings_section_appearance", contentType = "section") {
            CollapsibleSettingsSection(
                title = "1. Appearance",
                subtitle = "Theme mode, Classic/Pro chart style, colors & typography",
                icon = Icons.Filled.Palette,
                accent = palette.primaryAccent,
                expanded = appearanceExpanded,
                onToggleExpanded = { appearanceExpanded = !appearanceExpanded },
                testTag = "section_appearance"
            ) {
                SectionLabel("Theme Mode")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        SelectionChip(
                            label = mode.label,
                            selected = prefs.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            testTag = "theme_mode_${mode.name.lowercase()}"
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                SettingToggleRow(
                    title = "Dark Glassmorphism Theme",
                    subtitle = "Enable dark palette (turn OFF for Light theme)",
                    checked = prefs.isDarkTheme,
                    onCheckedChange = onSetDarkTheme,
                    testTag = "settings_dark_theme_switch"
                )

                SectionDivider()
                SectionLabel("Market Chart Style")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MarketChartStyle.entries.forEach { style ->
                        SelectionChip(
                            label = style.label,
                            selected = prefs.chartStyle == style,
                            onClick = { onSetChartStyle(style) },
                            testTag = "chart_style_${style.name.lowercase()}"
                        )
                    }
                }
                Text(
                    text = prefs.chartStyle.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText,
                    modifier = Modifier.padding(top = 4.dp)
                )

                SectionDivider()
                SectionLabel("Chart Color Preset")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChartColorPreset.entries.forEach { preset ->
                        SelectionChip(
                            label = preset.label,
                            selected = prefs.chartColorPreset == preset,
                            onClick = { onSetChartColorPreset(preset) },
                            testTag = "chart_preset_${preset.name.lowercase()}"
                        )
                    }
                }

                SectionDivider()
                SectionLabel("Font Size")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UiFontScale.entries.forEach { scale ->
                        SelectionChip(
                            label = scale.label,
                            selected = prefs.fontScale == scale,
                            onClick = { onSetFontScale(scale) },
                            testTag = "font_scale_${scale.name.lowercase()}"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                SettingToggleRow(
                    title = "Compact Row Density",
                    subtitle = "Tighter vertical padding for dense watchlists and feeds",
                    checked = prefs.compactLayout,
                    onCheckedChange = onSetCompactLayout,
                    testTag = "settings_compact_layout_switch"
                )
            }
        }

        // 2. MARKET PREFERENCES
        item(key = "settings_section_markets", contentType = "section") {
            CollapsibleSettingsSection(
                title = "2. Market Preferences",
                subtitle = "Default country, exchange, currency conversion & live ticker",
                icon = Icons.Filled.Public,
                accent = palette.limeAccent,
                expanded = marketsExpanded,
                onToggleExpanded = { marketsExpanded = !marketsExpanded },
                testTag = "section_markets"
            ) {
                SectionLabel("Default Market Category")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MarketCategory.entries.forEach { category ->
                        SelectionChip(
                            label = category.shortLabel,
                            selected = prefs.defaultCategory == category,
                            onClick = { onSetDefaultCategory(category) },
                            testTag = "default_cat_${category.name.lowercase()}"
                        )
                    }
                }

                SectionDivider()
                SectionLabel("Default Country & Exchange")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SelectionChip(
                        label = "All Global",
                        selected = prefs.defaultCountryCode == null,
                        onClick = { onSetDefaultCountryAndExchange(null, null) },
                        testTag = "default_country_all"
                    )
                    MarketCountry.entries.forEach { country ->
                        SelectionChip(
                            label = country.shortName,
                            selected = prefs.defaultCountryCode == country.code,
                            onClick = { onSetDefaultCountryAndExchange(country.code, null) },
                            leadingContent = {
                                CountryFlagIcon(countryCode = country.code, size = 15.dp)
                            },
                            testTag = "default_country_${country.code.lowercase()}"
                        )
                    }
                }

                val activeCountry = MarketCountry.fromCode(prefs.defaultCountryCode)
                if (activeCountry != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SelectionChip(
                            label = "All ${activeCountry.shortName}",
                            selected = prefs.defaultExchangeCode == null,
                            onClick = { onSetDefaultCountryAndExchange(activeCountry.code, null) },
                            testTag = "default_exchange_all"
                        )
                        GlobalMarketRegistry.exchangesForCountry(activeCountry).forEach { ex ->
                            SelectionChip(
                                label = ex.code,
                                selected = prefs.defaultExchangeCode == ex.code,
                                onClick = { onSetDefaultCountryAndExchange(activeCountry.code, ex.code) },
                                testTag = "default_exchange_${ex.code.lowercase()}"
                            )
                        }
                    }
                }

                SectionDivider()
                SettingToggleRow(
                    title = "Convert Prices to Preferred Currency",
                    subtitle = "OFF keeps native exchange quotes (USD, INR, JPY, EUR). ON converts via FX rates.",
                    checked = prefs.convertToPreferredCurrency,
                    onCheckedChange = onSetConvertToPreferredCurrency,
                    testTag = "settings_convert_currency_switch"
                )
                Spacer(modifier = Modifier.height(8.dp))
                SectionLabel("Preferred Display Currency")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DisplayCurrency.entries.forEach { currency ->
                        SelectionChip(
                            label = "${currency.code} (${currency.symbol.trim()})",
                            selected = prefs.preferredCurrency == currency,
                            onClick = { onSetPreferredCurrency(currency) },
                            testTag = "currency_chip_${currency.code}"
                        )
                    }
                }

                SectionDivider()
                SettingToggleRow(
                    title = "Live Market Movement Ticker",
                    subtitle = "Continuous scrolling quote strip on Home dashboard",
                    checked = prefs.tickerEnabled,
                    onCheckedChange = onSetTickerEnabled,
                    testTag = "settings_ticker_enabled_switch"
                )
                if (prefs.tickerEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    SectionLabel("Ticker Speed")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TickerSpeed.entries.forEach { speed ->
                            SelectionChip(
                                label = speed.label,
                                selected = prefs.tickerSpeed == speed,
                                onClick = { onSetTickerSpeed(speed) },
                                testTag = "ticker_speed_${speed.name.lowercase()}"
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingToggleRow(
                        title = "Show Quote Prices in Ticker",
                        subtitle = "Display live price next to ticker symbol",
                        checked = prefs.tickerShowPrice,
                        onCheckedChange = onSetTickerShowPrice,
                        testTag = "settings_ticker_price_switch"
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    SettingToggleRow(
                        title = "Show % Change in Ticker",
                        subtitle = "Display daily percentage change badge",
                        checked = prefs.tickerShowPercent,
                        onCheckedChange = onSetTickerShowPercent,
                        testTag = "settings_ticker_percent_switch"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SectionLabel("Ticker Categories")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MarketCategory.entries.forEach { cat ->
                            SelectionChip(
                                label = cat.shortLabel,
                                selected = cat in prefs.tickerSelectedCategories,
                                onClick = { onToggleTickerCategory(cat) },
                                testTag = "ticker_cat_${cat.name.lowercase()}"
                            )
                        }
                    }
                }

                SectionDivider()
                SectionLabel("Foreground Refresh Interval")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(30 to "30s", 60 to "1 min", 120 to "2 min", 300 to "5 min").forEach { (sec, label) ->
                        SelectionChip(
                            label = label,
                            selected = prefs.refreshIntervalSeconds == sec,
                            onClick = { onSetRefreshInterval(sec) },
                            testTag = "refresh_interval_$sec"
                        )
                    }
                }
            }
        }

        // 3. AI ASSISTANT
        item(key = "settings_section_ai", contentType = "section") {
            CollapsibleSettingsSection(
                title = "3. AI Assistant",
                subtitle = "Provider, model, encrypted API key, streaming & temperature",
                icon = Icons.Filled.AutoAwesome,
                accent = palette.violetAccent,
                expanded = aiExpanded,
                onToggleExpanded = { aiExpanded = !aiExpanded },
                testTag = "section_ai"
            ) {
                SectionLabel("Active Provider")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiProviderType.entries.forEach { provider ->
                        SelectionChip(
                            label = provider.label,
                            selected = uiState.selectedAiProvider == provider,
                            onClick = { onSelectAiProvider(provider) },
                            testTag = "ai_provider_${provider.name.lowercase()}"
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = uiState.selectedAiProvider.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )

                if (uiState.selectedAiProvider == AiProviderType.FAST_LIGHTWEIGHT) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = palette.warning.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.7.dp, palette.warning.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Note: Lightweight / Fast uses cloud Gemini 3.5 Flash-Lite via Firebase AI Logic. No offline local LLM model is bundled.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.warning,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (uiState.selectedAiProvider == AiProviderType.OPENAI_COMPATIBLE) {
                    Spacer(modifier = Modifier.height(10.dp))
                    SectionLabel("Endpoint Base URL (HTTPS or Local Network)")
                    OutlinedTextField(
                        value = uiState.customEndpointInput,
                        onValueChange = onUpdateCustomEndpoint,
                        singleLine = true,
                        placeholder = { Text("https://openrouter.ai/api/v1") },
                        colors = textFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_endpoint_input")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "OpenRouter" to "https://openrouter.ai/api/v1",
                            "Groq" to "https://api.groq.com/openai/v1",
                            "Together" to "https://api.together.xyz/v1"
                        ).forEach { (name, url) ->
                            SelectionChip(
                                label = name,
                                selected = uiState.customEndpointInput.trim() == url,
                                onClick = { onUpdateCustomEndpoint(url) },
                                testTag = "ai_preset_${name.lowercase()}"
                            )
                        }
                    }
                }

                val supportsApiKey = uiState.selectedAiProvider in setOf(
                    AiProviderType.GOOGLE_GEMINI,
                    AiProviderType.OPENAI,
                    AiProviderType.OPENAI_COMPATIBLE
                )
                if (supportsApiKey) {
                    Spacer(modifier = Modifier.height(10.dp))
                    SectionLabel(
                        if (uiState.selectedAiProvider == AiProviderType.GOOGLE_GEMINI) {
                            "Gemini API Key (Optional — blank uses keyless Firebase AI)"
                        } else {
                            "Provider API Key (Stored Encrypted Locally)"
                        }
                    )
                    if (uiState.hasStoredKey) {
                        Text(
                            text = "Saved key: ${uiState.maskedKeyPreview} (enter a new key below to replace)",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.positive,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    OutlinedTextField(
                        value = uiState.apiKeyInput,
                        onValueChange = onUpdateApiKeyInput,
                        singleLine = true,
                        placeholder = {
                            Text(if (uiState.hasStoredKey) "•••••••• (stored securely)" else "Paste API key...")
                        },
                        visualTransformation = if (showApiKeyPlain) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showApiKeyPlain = !showApiKeyPlain }) {
                                Icon(
                                    imageVector = if (showApiKeyPlain) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showApiKeyPlain) "Hide API key" else "Show API key",
                                    tint = palette.secondaryText
                                )
                            }
                        },
                        colors = textFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_api_key_input")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel("Model (${uiState.selectedAiModelId})")
                    if (uiState.selectedAiProvider in setOf(
                            AiProviderType.GOOGLE_GEMINI,
                            AiProviderType.OPENAI,
                            AiProviderType.OPENAI_COMPATIBLE
                        )
                    ) {
                        OutlinedButton(
                            onClick = onFetchAiModels,
                            enabled = !uiState.isDiscoveringModels,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("ai_fetch_models_button")
                        ) {
                            if (uiState.isDiscoveringModels) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Fetch Models", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.availableAiModels.forEach { model ->
                        SelectionChip(
                            label = model,
                            selected = uiState.selectedAiModelId == model,
                            onClick = { onSelectAiModel(model) },
                            testTag = "ai_model_chip_$model"
                        )
                    }
                }

                SectionDivider()
                SettingToggleRow(
                    title = "Stream AI Responses",
                    subtitle = "Show tokens live as they arrive",
                    checked = uiState.aiStreamingEnabled,
                    onCheckedChange = onSetAiStreamingEnabled,
                    testTag = "ai_streaming_switch"
                )
                Spacer(modifier = Modifier.height(8.dp))
                SectionLabel("Response Length")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiResponseLength.entries.forEach { length ->
                        SelectionChip(
                            label = length.label,
                            selected = uiState.aiResponseLength == length,
                            onClick = { onSetAiResponseLength(length) },
                            testTag = "ai_length_${length.name.lowercase()}"
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                SectionLabel("Performance Mode (${uiState.aiPerformanceMode.label})")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiPerformanceMode.entries.forEach { mode ->
                        SelectionChip(
                            label = mode.label,
                            selected = uiState.aiPerformanceMode == mode,
                            onClick = { onSetAiPerformanceMode(mode) },
                            testTag = "ai_perf_mode_${mode.name.lowercase()}"
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = uiState.aiPerformanceMode.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionLabel("Temperature")
                    Text(
                        text = String.format(Locale.US, "%.1f", uiState.aiTemperature),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.primaryAccent
                    )
                }
                Slider(
                    value = uiState.aiTemperature,
                    onValueChange = onSetAiTemperature,
                    valueRange = 0f..1.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.primaryAccent,
                        activeTrackColor = palette.primaryAccent
                    )
                )

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSaveAiConfiguration,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryAccent,
                            contentColor = Color(0xFF080D19)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_save_config_button")
                    ) {
                        Text("Save Config", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onTestAiConnection,
                        enabled = !uiState.isTestingAiConnection,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.violetAccent),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_test_connection_button")
                    ) {
                        if (uiState.isTestingAiConnection) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Test Connection", color = palette.primaryText)
                        }
                    }
                }

                if (uiState.hasStoredKey) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onClearAiCredentials,
                        border = BorderStroke(1.dp, palette.negative.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_clear_key_button")
                    ) {
                        Text("Clear Credentials for ${uiState.selectedAiProvider.label}", color = palette.negative)
                    }
                }

                if (uiState.aiStatusMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = (if (uiState.aiStatusIsError) palette.negative else palette.positive).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            0.7.dp,
                            (if (uiState.aiStatusIsError) palette.negative else palette.positive).copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_test_status_banner")
                    ) {
                        Text(
                            text = uiState.aiStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (uiState.aiStatusIsError) palette.negative else palette.positive,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // 4. NEWS PREFERENCES
        item(key = "settings_section_news", contentType = "section") {
            CollapsibleSettingsSection(
                title = "4. News",
                subtitle = "Default feed category, thumbnails, in-app reader & alerts",
                icon = Icons.Filled.Newspaper,
                accent = Color(0xFF38BDF8),
                expanded = newsExpanded,
                onToggleExpanded = { newsExpanded = !newsExpanded },
                testTag = "section_news"
            ) {
                SectionLabel("Default News Category")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NewsCategory.entries.forEach { cat ->
                        SelectionChip(
                            label = cat.label,
                            selected = prefs.preferredNewsCategory == cat,
                            onClick = { onSetPreferredNewsCategory(cat) },
                            testTag = "news_pref_cat_${cat.name.lowercase()}"
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                SettingToggleRow(
                    title = "Show Article Thumbnails",
                    subtitle = "Load headline preview images (disabled automatically in Data Saver)",
                    checked = prefs.newsThumbnailsEnabled,
                    onCheckedChange = onSetNewsThumbnailsEnabled,
                    testTag = "settings_news_thumbnails_switch"
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingToggleRow(
                    title = "Open Articles in In-App Reader",
                    subtitle = "Clean distraction-free summary + embedded publisher view",
                    checked = prefs.inAppNewsReaderEnabled,
                    onCheckedChange = onSetInAppNewsReaderEnabled,
                    testTag = "settings_in_app_reader_switch"
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingToggleRow(
                    title = "Breaking News Highlight Alerts",
                    subtitle = "Surface breaking market news banners on feed",
                    checked = prefs.breakingNewsAlertsEnabled,
                    onCheckedChange = onSetBreakingNewsAlertsEnabled,
                    testTag = "settings_breaking_alerts_switch"
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingToggleRow(
                    title = "Price Alert Notifications",
                    subtitle = "Off by default; observation alerts when enabled",
                    checked = prefs.notificationsEnabled,
                    onCheckedChange = onSetNotificationsEnabled,
                    testTag = "settings_notifications_switch"
                )
            }
        }

        // 5. PERFORMANCE & DATA
        item(key = "settings_section_performance", contentType = "section") {
            CollapsibleSettingsSection(
                title = "5. Performance & Data",
                subtitle = "Animations, Data Saver, chart rendering, cache & data sources",
                icon = Icons.Filled.Speed,
                accent = palette.positive,
                expanded = perfExpanded,
                onToggleExpanded = { perfExpanded = !perfExpanded },
                testTag = "section_performance"
            ) {
                SettingToggleRow(
                    title = "Reduce Animations",
                    subtitle = "Freezes auto-scrolling ticker & disables chart glow shaders",
                    checked = prefs.reduceAnimations,
                    onCheckedChange = onSetReduceAnimations,
                    testTag = "settings_reduce_animations_switch"
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingToggleRow(
                    title = "Data Saver Mode",
                    subtitle = "Suppresses RSS thumbnail image downloads on mobile data",
                    checked = prefs.dataSaverMode,
                    onCheckedChange = onSetDataSaverMode,
                    testTag = "settings_data_saver_switch"
                )

                SectionDivider()
                SectionLabel("Chart Render Quality")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChartRenderQuality.entries.forEach { quality ->
                        SelectionChip(
                            label = quality.label,
                            selected = prefs.chartRenderQuality == quality,
                            onClick = { onSetChartRenderQuality(quality) },
                            testTag = "chart_quality_${quality.name.lowercase()}"
                        )
                    }
                }

                SectionDivider()
                Text(
                    text = "Local Cache Storage",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.primaryText
                )
                Text(
                    text = "Clears cached Room quotes, non-bookmarked RSS articles & recent views. Your Watchlist & Saved Articles remain intact.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onClearCache,
                    border = BorderStroke(1.dp, palette.negative),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.negative),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_clear_cache_button")
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Clear Cached Data")
                }
                if (uiState.cacheClearedMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = uiState.cacheClearedMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.positive,
                        modifier = Modifier.clickable { onDismissCacheMessage() }
                    )
                }

                SectionDivider()
                Text(
                    text = "Active Providers & Educational Notice",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.primaryText
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "• Global Equities (12 Countries / 15 Exchanges): Yahoo Finance Public Feed (DELAYED)\n" +
                        "• Forex & Converter (13 Currencies): ExchangeRate-API & Frankfurter ECB\n" +
                        "• Crypto: Binance Live WebSocket / CoinGecko API\n" +
                        "• Metals: Gold-API Live XAU/XAG + COMEX Chart\n" +
                        "• News: Public RSS 2.0 (Yahoo Finance, Google News, Reuters wires)\n" +
                        "• Omni AI: Keyless Firebase AI Logic or optional BYO Encrypted API Key",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.observation_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.primaryAccent
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Version 4.1.0 (com.omnimarket.app)",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.secondaryText
                )
            }
        }
    }
}

@Composable
private fun CollapsibleSettingsSection(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    testTag: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggleExpanded)
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.primaryText
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = palette.secondaryText
            )
        }
        if (expanded) {
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 0.7.dp, color = palette.subtleBorder.copy(alpha = 0.7f))
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val palette = LocalOmniMarketPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = palette.secondaryText,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun SectionDivider() {
    val palette = LocalOmniMarketPalette.current
    Spacer(modifier = Modifier.height(10.dp))
    HorizontalDivider(thickness = 0.6.dp, color = palette.subtleBorder.copy(alpha = 0.55f))
    Spacer(modifier = Modifier.height(10.dp))
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val palette = LocalOmniMarketPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.primaryText
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF080D19),
                checkedTrackColor = palette.primaryAccent
            )
        )
    }
}

@Composable
private fun SelectionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    leadingContent: (@Composable () -> Unit)? = null
) {
    val palette = LocalOmniMarketPalette.current
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = if (selected) palette.primaryAccent.copy(alpha = 0.22f) else Color.Transparent,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (selected) palette.primaryAccent else palette.subtleBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            leadingContent?.invoke()
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) palette.primaryText else palette.secondaryText,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun textFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    focusedBorderColor = LocalOmniMarketPalette.current.primaryAccent,
    unfocusedBorderColor = LocalOmniMarketPalette.current.subtleBorder,
    focusedTextColor = LocalOmniMarketPalette.current.primaryText,
    unfocusedTextColor = LocalOmniMarketPalette.current.primaryText
)
