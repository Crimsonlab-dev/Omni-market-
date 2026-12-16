package com.example.omnimarket.ui.assetdetails

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.domain.model.ChartRenderQuality
import com.example.omnimarket.domain.model.ChartTimeframe
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketChartStyle
import com.example.omnimarket.domain.model.MetalUnit
import com.example.omnimarket.ui.components.CircularGlassIconButton
import com.example.omnimarket.ui.components.CompanyLogoBadge
import com.example.omnimarket.ui.components.CountryFlagIcon
import com.example.omnimarket.ui.components.DataStatusBadge
import com.example.omnimarket.ui.components.ErrorState
import com.example.omnimarket.ui.components.LoadingState
import com.example.omnimarket.ui.components.MarketChart
import com.example.omnimarket.ui.components.MarketSessionBadge
import com.example.omnimarket.ui.components.OmniIcons
import com.example.omnimarket.ui.components.OmniPrimaryGradientButton
import com.example.ui.theme.AccentGold
import com.example.ui.theme.LocalOmniMarketPalette
import com.example.ui.theme.OmniTypographyTokens

@Composable
fun AssetDetailsScreen(
    uiState: AssetDetailsUiState,
    onBack: () -> Unit,
    onSelectTimeframe: (ChartTimeframe) -> Unit,
    onSelectMetalUnit: (MetalUnit) -> Unit,
    onToggleWatchlist: () -> Unit,
    onRefresh: () -> Unit,
    onOpenRelatedNews: (String) -> Unit,
    onAskOmniAi: (String) -> Unit,
    modifier: Modifier = Modifier,
    onPracticeInDemo: (String) -> Unit = {}
) {
    val palette = LocalOmniMarketPalette.current
    val asset = uiState.asset
    val isMetal = asset != null && (asset.category == MarketCategory.GOLD || asset.category == MarketCategory.SILVER)
    val isForex = asset?.category == MarketCategory.FOREX
    var isChartFullscreen by remember(asset?.id) { mutableStateOf(false) }
    var localChartStyleOverride by remember(asset?.id, uiState.preferredChartStyle) {
        mutableStateOf<MarketChartStyle?>(null)
    }
    val effectiveChartStyle = localChartStyleOverride ?: if (uiState.preferredChartStyle == MarketChartStyle.AUTO) {
        MarketChartStyle.PRO
    } else {
        uiState.preferredChartStyle
    }
    val highQualityChart = uiState.chartRenderQuality == ChartRenderQuality.HIGH

    fun convertValue(raw: Double): Pair<Double, String> {
        val currentAsset = asset ?: return raw to "USD"
        val unitAdjusted = if (isMetal) {
            MarketFormatters.convertMetalPrice(raw, uiState.selectedMetalUnit)
        } else {
            raw
        }
        val resolved = MarketFormatters.resolveDisplayPrice(
            rawPrice = unitAdjusted,
            nativeCurrencyCode = currentAsset.currencyCode,
            convertToPreferred = uiState.convertToPreferredCurrency,
            preferredCurrency = uiState.preferredCurrency,
            fxRatesFromUsd = uiState.fxRatesFromUsd,
            isForexPair = isForex
        )
        return resolved.price to resolved.currencyCode
    }

    val (displayPrice, displayCurrencyCode) = if (asset != null) {
        convertValue(asset.currentPrice)
    } else {
        0.0 to "USD"
    }
    val convertedPoints = remember(
        uiState.chartPoints,
        asset?.currencyCode,
        asset?.category,
        uiState.selectedMetalUnit,
        uiState.convertToPreferredCurrency,
        uiState.preferredCurrency,
        uiState.fxRatesFromUsd
    ) {
        if (asset == null) {
            emptyList()
        } else {
            uiState.chartPoints.map { pt ->
                pt.copy(price = convertValue(pt.price).first)
            }
        }
    }
    val convertedCandles = remember(
        uiState.chartCandles,
        asset?.currencyCode,
        asset?.category,
        uiState.selectedMetalUnit,
        uiState.convertToPreferredCurrency,
        uiState.preferredCurrency,
        uiState.fxRatesFromUsd
    ) {
        if (asset == null) {
            emptyList()
        } else {
            uiState.chartCandles.map { candle ->
                candle.copy(
                    open = convertValue(candle.open).first,
                    high = convertValue(candle.high).first,
                    low = convertValue(candle.low).first,
                    close = convertValue(candle.close).first
                )
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("asset_details_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "details_top_bar", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularGlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = palette.primaryText,
                    onClick = onBack,
                    modifier = Modifier.testTag("details_back_button")
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = asset?.symbol?.removePrefix("^") ?: "Asset Details",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (asset != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (!asset.countryCode.isNullOrBlank()) {
                                CountryFlagIcon(
                                    countryCode = asset.countryCode,
                                    size = 14.dp,
                                    contentDescription = "${asset.countryName ?: asset.countryCode} flag"
                                )
                            }
                            Text(
                                text = "${asset.exchangeCode ?: asset.exchangeOrSource} • $displayCurrencyCode",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                CircularGlassIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.cd_refresh),
                    tint = palette.primaryAccent,
                    onClick = onRefresh
                )
                CircularGlassIconButton(
                    icon = OmniIcons.watchlist(selected = uiState.isWatchlisted),
                    contentDescription = if (uiState.isWatchlisted) {
                        stringResource(R.string.cd_remove_watchlist)
                    } else {
                        stringResource(R.string.cd_add_watchlist)
                    },
                    tint = if (uiState.isWatchlisted) AccentGold else palette.secondaryText,
                    highlighted = uiState.isWatchlisted,
                    onClick = onToggleWatchlist,
                    modifier = Modifier.testTag("details_star_button")
                )
            }
        }

        if (uiState.isLoading) {
            item(key = "details_loading", contentType = "loading") {
                LoadingState("Loading instrument telemetry...")
            }
        } else if (asset == null) {
            item(key = "details_error", contentType = "error") {
                ErrorState(
                    message = "Instrument details could not be loaded.",
                    onRetry = onRefresh
                )
            }
        } else {
            val highText = asset.high24h?.let {
                val (v, c) = convertValue(it)
                MarketFormatters.formatPrice(v, c, isForex)
            } ?: "—"
            val lowText = asset.low24h?.let {
                val (v, c) = convertValue(it)
                MarketFormatters.formatPrice(v, c, isForex)
            } ?: "—"
            val prevText = asset.previousClose?.let {
                val (v, c) = convertValue(it)
                MarketFormatters.formatPrice(v, c, isForex)
            } ?: "—"

            // Company Logo Identity Row + 3 Stat Pills + Hero Price (Right screen of Random Trader mockup)
            item(key = "details_hero", contentType = "hero") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CompanyLogoBadge(asset = asset, size = 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = asset.symbol.removePrefix("^"),
                                style = OmniTypographyTokens.stockSymbol,
                                color = palette.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = asset.name,
                                style = OmniTypographyTokens.companyName,
                                color = palette.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        MarketSessionBadge(
                            sessionStatus = asset.marketSessionStatus,
                            delayMinutes = asset.dataDelayMinutes
                        )
                        DataStatusBadge(status = asset.dataStatus)
                        Surface(
                            color = palette.glassSurfaceElevated,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.8.dp, palette.subtleBorder)
                        ) {
                            Text(
                                text = displayCurrencyCode,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.primaryText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    val openText = asset.openPrice?.let {
                        val (v, c) = convertValue(it)
                        MarketFormatters.formatPrice(v, c, isForex)
                    }

                    // Colored Stat Pills (Open / High / Low / Prev Close)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (openText != null) {
                            StatBadgePill(
                                badgeSymbol = "◎",
                                badgeColor = palette.violetAccent,
                                badgeTextColor = Color.White,
                                label = "Open",
                                value = openText
                            )
                        }
                        StatBadgePill(
                            badgeSymbol = "▲",
                            badgeColor = palette.limeAccent,
                            badgeTextColor = if (palette.isDark) Color(0xFF0A0E12) else Color.White,
                            label = "Day High",
                            value = highText
                        )
                        StatBadgePill(
                            badgeSymbol = "▼",
                            badgeColor = palette.negative,
                            badgeTextColor = Color.White,
                            label = "Day Low",
                            value = lowText
                        )
                        StatBadgePill(
                            badgeSymbol = "≈",
                            badgeColor = palette.primaryAccent,
                            badgeTextColor = if (palette.isDark) Color(0xFF0A0E12) else Color.White,
                            label = "Prev Close",
                            value = prevText
                        )
                    }

                    // Bold Price + Inline % Change + Timestamp
                    val isPos = (asset.changePercent ?: 0.0) >= 0.0
                    val deltaTint = if (isPos) palette.positive else palette.negative
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = MarketFormatters.formatPrice(displayPrice, displayCurrencyCode, isForex),
                                style = OmniTypographyTokens.marketPriceHero,
                                color = palette.primaryText,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = MarketFormatters.formatPercentChange(asset.changePercent),
                                style = OmniTypographyTokens.percentChange,
                                color = deltaTint,
                                modifier = Modifier.padding(bottom = 4.dp),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Text(
                            text = MarketFormatters.formatTimestamp(asset.lastUpdatedEpochMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryText,
                            maxLines = 1
                        )
                    }
                    if (isMetal) {
                        Text(
                            text = "Quoted per ${uiState.selectedMetalUnit.label} ($displayCurrencyCode)",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText
                        )
                    } else if (uiState.convertToPreferredCurrency && !displayCurrencyCode.equals(asset.currencyCode, ignoreCase = true)) {
                        Text(
                            text = "Converted from ${asset.currencyCode} (${MarketFormatters.formatPrice(asset.currentPrice, asset.currencyCode, isForex)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.warning
                        )
                    }
                    if (!asset.dataWarning.isNullOrBlank()) {
                        Surface(
                            color = palette.warning.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.8.dp, palette.warning.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("asset_data_warning_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "Data verification notice",
                                    tint = palette.warning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = asset.dataWarning,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.warning
                                )
                            }
                        }
                    }
                }
            }

            // Metal unit selector if Gold or Silver
            if (isMetal) {
                item(key = "details_metal_units", contentType = "units") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetalUnit.entries.forEach { unit ->
                            val selected = unit == uiState.selectedMetalUnit
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectMetalUnit(unit) },
                                color = if (selected) palette.primaryAccent.copy(alpha = 0.2f) else palette.glassSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) palette.primaryAccent else palette.subtleBorder
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = unit.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) palette.primaryText else palette.secondaryText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Interactive Real OHLC Candlestick + Volume Chart
            item(key = "details_chart", contentType = "chart") {
                MarketChart(
                    points = convertedPoints,
                    currencyCode = displayCurrencyCode,
                    isForexPair = isForex,
                    supportedTimeframes = asset.supportedTimeframes,
                    selectedTimeframe = uiState.selectedTimeframe,
                    onSelectTimeframe = onSelectTimeframe,
                    isLoading = uiState.isChartLoading,
                    dataStatus = uiState.chartStatus,
                    errorMessage = uiState.chartError,
                    candles = convertedCandles,
                    marketSessionStatus = asset.marketSessionStatus,
                    exchangeTimezone = asset.exchangeTimezone,
                    dataDelayMinutes = asset.dataDelayMinutes,
                    onToggleFullscreen = { isChartFullscreen = true },
                    isFullscreen = false,
                    chartStyle = effectiveChartStyle,
                    onSelectChartStyle = { localChartStyleOverride = it },
                    highQuality = highQualityChart
                )
            }

            // 3-Column Compact Metric Tiles (matching the 6 rounded stat tiles in Random Trader screen 3)
            item(key = "details_metrics", contentType = "metrics") {
                val volText = asset.volume?.let { MarketFormatters.formatCompactNumber(it) } ?: "—"
                val capText = asset.marketCap?.let {
                    val resolvedCap = MarketFormatters.resolveDisplayPrice(
                        rawPrice = it,
                        nativeCurrencyCode = asset.currencyCode,
                        convertToPreferred = uiState.convertToPreferredCurrency,
                        preferredCurrency = uiState.preferredCurrency,
                        fxRatesFromUsd = uiState.fxRatesFromUsd
                    )
                    MarketFormatters.formatCompactNumber(resolvedCap.price, resolvedCap.currencyCode)
                } ?: "—"
                val exchText = asset.exchangeCode ?: asset.exchangeOrSource

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompactMetricTile(
                            label = "Day High",
                            value = highText,
                            accent = palette.limeAccent,
                            arrow = "↗",
                            modifier = Modifier.weight(1f)
                        )
                        CompactMetricTile(
                            label = "Day Low",
                            value = lowText,
                            accent = palette.negative,
                            arrow = "↘",
                            modifier = Modifier.weight(1f)
                        )
                        CompactMetricTile(
                            label = "Prev Close",
                            value = prevText,
                            accent = palette.primaryAccent,
                            arrow = "•",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompactMetricTile(
                            label = "Volume",
                            value = volText,
                            accent = palette.secondaryText,
                            arrow = "",
                            modifier = Modifier.weight(1f)
                        )
                        CompactMetricTile(
                            label = "Market Cap",
                            value = capText,
                            accent = palette.secondaryText,
                            arrow = "",
                            modifier = Modifier.weight(1f)
                        )
                        CompactMetricTile(
                            label = "Exchange",
                            value = exchText,
                            accent = palette.primaryAccent,
                            arrow = "",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = "${asset.countryName?.let { "$it • " } ?: ""}${asset.dataStatus.label} via ${asset.providerName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryText,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            // Quick Actions: Observation-Only Watchlist + Related News + Ask Omni AI
            item(key = "details_actions", contentType = "actions") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (uiState.isWatchlisted) {
                        OutlinedButton(
                            onClick = onToggleWatchlist,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("details_watchlist_cta"),
                            border = BorderStroke(1.dp, palette.negative)
                        ) {
                            Icon(OmniIcons.watchlist(selected = true), contentDescription = null, tint = AccentGold)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Remove from Watchlist", color = palette.primaryText)
                        }
                    } else {
                        OmniPrimaryGradientButton(
                            label = "Add to Watchlist",
                            leadingIcon = OmniIcons.watchlist(selected = false),
                            onClick = onToggleWatchlist,
                            modifier = Modifier.testTag("details_watchlist_cta")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onOpenRelatedNews(asset.symbol) },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, palette.subtleBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("details_open_news")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Newspaper,
                                contentDescription = null,
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Related News", color = palette.primaryText)
                        }
                        OutlinedButton(
                            onClick = { onAskOmniAi("Explain ${asset.name} (${asset.symbol}) and summarize its recent movement.") },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("details_open_ai")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = palette.limeAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ask Omni AI", color = palette.primaryText)
                        }
                    }

                    OutlinedButton(
                        onClick = { onPracticeInDemo(asset.id) },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, palette.limeAccent.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("details_practice_demo")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = "Practice in OmniTrade Demo",
                            tint = palette.limeAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Practice in Demo (Virtual Money Only)",
                            style = OmniTypographyTokens.importantButton,
                            color = palette.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (isChartFullscreen && asset != null) {
        Dialog(
            onDismissRequest = { isChartFullscreen = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            BackHandler { isChartFullscreen = false }
            val isPos = (asset.changePercent ?: 0.0) >= 0.0
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("chart_fullscreen_dialog"),
                color = palette.background
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.systemBars)
                ) {
                    val isLandscape = maxWidth > maxHeight
                    val dynamicChartHeight = (maxHeight - if (isLandscape) 180.dp else 245.dp)
                        .coerceIn(190.dp, 540.dp)

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = if (isLandscape) 8.dp else 12.dp),
                        verticalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CompanyLogoBadge(asset = asset, size = 34.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${asset.symbol.removePrefix("^")} • ${asset.exchangeCode ?: asset.exchangeOrSource}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = MarketFormatters.formatPrice(displayPrice, displayCurrencyCode, isForex),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = palette.primaryText
                                    )
                                    Text(
                                        text = MarketFormatters.formatPercentChange(asset.changePercent),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (isPos) palette.positive else palette.negative
                                    )
                                }
                            }
                            CircularGlassIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Close fullscreen chart",
                                tint = palette.primaryText,
                                onClick = { isChartFullscreen = false },
                                modifier = Modifier.testTag("chart_fullscreen_close")
                            )
                        }

                        MarketChart(
                            points = convertedPoints,
                            currencyCode = displayCurrencyCode,
                            isForexPair = isForex,
                            supportedTimeframes = asset.supportedTimeframes,
                            selectedTimeframe = uiState.selectedTimeframe,
                            onSelectTimeframe = onSelectTimeframe,
                            isLoading = uiState.isChartLoading,
                            dataStatus = uiState.chartStatus,
                            errorMessage = uiState.chartError,
                            candles = convertedCandles,
                            marketSessionStatus = asset.marketSessionStatus,
                            exchangeTimezone = asset.exchangeTimezone,
                            dataDelayMinutes = asset.dataDelayMinutes,
                            onToggleFullscreen = { isChartFullscreen = false },
                            isFullscreen = true,
                            chartStyle = effectiveChartStyle,
                            onSelectChartStyle = { localChartStyleOverride = it },
                            highQuality = highQualityChart,
                            chartHeightOverride = dynamicChartHeight
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBadgePill(
    badgeSymbol: String,
    badgeColor: Color,
    badgeTextColor: Color,
    label: String,
    value: String
) {
    val palette = LocalOmniMarketPalette.current
    Surface(
        color = palette.glassSurfaceElevated,
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.8.dp, palette.subtleBorder)
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeSymbol,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = badgeTextColor
                )
            }
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondaryText,
                    maxLines = 1
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.primaryText,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun CompactMetricTile(
    label: String,
    value: String,
    accent: Color,
    arrow: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = palette.glassSurface,
        border = BorderStroke(0.8.dp, palette.subtleBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (arrow.isNotEmpty()) {
                    Text(
                        text = arrow,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (arrow == "↗" || arrow == "↘") accent else palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
