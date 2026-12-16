package com.example.omnimarket.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.domain.model.ChartTimeframe
import com.example.omnimarket.domain.model.MarketChartStyle
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.MarketSessionStatus
import com.example.omnimarket.domain.model.OhlcCandle
import com.example.omnimarket.domain.model.PricePoint
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOmniChartColors
import com.example.ui.theme.LocalOmniMarketPalette
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class CandleGestureMode {
    UNDECIDED,
    PAN_X,
    YIELD_VERTICAL_SCROLL,
    CROSSHAIR,
    PINCH
}

data class TradeOverlayLine(
    val label: String,
    val price: Double,
    val color: Color
)

data class CandleViewportState(
    val visibleCountFloat: Float,
    val startIndexFloat: Float
)

object ChartViewportCalculator {
    const val MIN_ZOOMED_CANDLES = 3

    fun minVisibleCount(totalCandles: Int): Int =
        min(MIN_ZOOMED_CANDLES, totalCandles).coerceAtLeast(1)

    fun applyZoomAndPan(
        current: CandleViewportState,
        totalCandles: Int,
        zoomChange: Float,
        panXPx: Float,
        centroidFraction: Float,
        plotWidthPx: Float
    ): CandleViewportState {
        if (totalCandles <= 1) {
            return CandleViewportState(totalCandles.toFloat().coerceAtLeast(1f), 0f)
        }
        val minWin = minVisibleCount(totalCandles).toFloat()
        val maxWin = totalCandles.toFloat()
        val oldVisible = current.visibleCountFloat.coerceIn(minWin, maxWin)
        val safeZoom = if (zoomChange.isFinite() && zoomChange > 0.05f) zoomChange else 1f
        val newVisible = (oldVisible / safeZoom).coerceIn(minWin, maxWin)

        val anchorFrac = centroidFraction.coerceIn(0f, 1f)
        val oldMaxStart = (maxWin - oldVisible).coerceAtLeast(0f)
        val clampedOldStart = current.startIndexFloat.coerceIn(0f, oldMaxStart)
        val anchoredCandle = clampedOldStart + anchorFrac * oldVisible
        var newStart = anchoredCandle - anchorFrac * newVisible

        if (abs(panXPx) > 0.25f && plotWidthPx > 1f) {
            val deltaBars = -(panXPx / plotWidthPx) * newVisible
            newStart += deltaBars
        }

        val newMaxStart = (maxWin - newVisible).coerceAtLeast(0f)
        return CandleViewportState(
            visibleCountFloat = newVisible,
            startIndexFloat = newStart.coerceIn(0f, newMaxStart)
        )
    }
}

@Composable
fun MarketChart(
    points: List<PricePoint>,
    currencyCode: String,
    isForexPair: Boolean,
    supportedTimeframes: List<ChartTimeframe>,
    selectedTimeframe: ChartTimeframe,
    onSelectTimeframe: (ChartTimeframe) -> Unit,
    isLoading: Boolean,
    dataStatus: MarketDataStatus,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    candles: List<OhlcCandle> = emptyList(),
    marketSessionStatus: MarketSessionStatus = MarketSessionStatus.UNKNOWN,
    exchangeTimezone: String? = null,
    dataDelayMinutes: Int? = null,
    onToggleFullscreen: (() -> Unit)? = null,
    isFullscreen: Boolean = false,
    chartStyle: MarketChartStyle = MarketChartStyle.PRO,
    onSelectChartStyle: ((MarketChartStyle) -> Unit)? = null,
    highQuality: Boolean = true,
    tradeOverlays: List<TradeOverlayLine> = emptyList(),
    chartHeightOverride: Dp? = null
) {
    val palette = LocalOmniMarketPalette.current
    val chartColors = LocalOmniChartColors.current
    val hasCandles = candles.size >= 2
    val useCandlestickMode = hasCandles && chartStyle != MarketChartStyle.CLASSIC
    val showDateOnly = selectedTimeframe in setOf(
        ChartTimeframe.D1,
        ChartTimeframe.W1,
        ChartTimeframe.M1,
        ChartTimeframe.Y1,
        ChartTimeframe.ALL
    )

    val effectivePoints = remember(points, candles) {
        if (points.size >= 2) {
            points
        } else if (candles.size >= 2) {
            candles.map { PricePoint(it.timestampEpochMs, it.close) }
        } else {
            points
        }
    }

    val totalCandles = candles.size
    val minWindowCount = remember(totalCandles) { ChartViewportCalculator.minVisibleCount(totalCandles) }
    val defaultWindowCount = remember(totalCandles) { min(36, totalCandles).coerceAtLeast(1) }
    val defaultStartIndex = remember(totalCandles, defaultWindowCount) {
        (totalCandles - defaultWindowCount).coerceAtLeast(0).toFloat()
    }
    var visibleCountFloat by remember(candles) { mutableFloatStateOf(defaultWindowCount.toFloat()) }
    var startIndexFloat by remember(candles) { mutableFloatStateOf(defaultStartIndex) }
    var yScaleFactor by remember(candles) { mutableFloatStateOf(1f) } // 1 = standard fit, >1 = zoomed in vertically
    var scrubbedCandleOffset by remember(candles) { mutableStateOf<Int?>(null) }
    var scrubbedPointIdx by remember(effectivePoints) { mutableStateOf<Int?>(null) }

    val visibleCount = if (useCandlestickMode) {
        visibleCountFloat.roundToInt().coerceIn(minWindowCount, totalCandles.coerceAtLeast(minWindowCount))
    } else {
        0
    }
    val maxStartIndex = (totalCandles - visibleCount).coerceAtLeast(0)
    val startIndex = startIndexFloat.roundToInt().coerceIn(0, maxStartIndex)
    val endIndex = (startIndex + visibleCount).coerceAtMost(totalCandles)
    val visibleCandles = remember(candles, startIndex, endIndex, useCandlestickMode) {
        if (useCandlestickMode && startIndex < endIndex) candles.subList(startIndex, endIndex) else emptyList()
    }

    val activeCandle = scrubbedCandleOffset?.let { visibleCandles.getOrNull(it) }
        ?: visibleCandles.lastOrNull()
    val activePoint = scrubbedPointIdx?.let { effectivePoints.getOrNull(it) }

    val chartHeight = chartHeightOverride ?: if (isFullscreen) 380.dp else 258.dp
    val plotSurfaceColor = if (palette.isDark) Color(0xFF060912) else palette.background

    val isFitAll = useCandlestickMode && visibleCount >= totalCandles && totalCandles > defaultWindowCount
    val isModifiedViewport = useCandlestickMode && (
        visibleCount != defaultWindowCount ||
            abs(startIndex - defaultStartIndex) > 0.6f ||
            abs(yScaleFactor - 1f) > 0.05f ||
            scrubbedCandleOffset != null
        )

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = if (isFullscreen) 18.dp else 22.dp
    ) {
        // Header: Selected OHLC / Price + Badges + Classic/Pro Switch + Fullscreen
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val headlineText = when {
                    useCandlestickMode && activeCandle != null -> {
                        val prefix = if (scrubbedCandleOffset != null) "Close " else ""
                        "$prefix${MarketFormatters.formatPrice(activeCandle.close, currencyCode, isForexPair)}"
                    }
                    activePoint != null -> {
                        MarketFormatters.formatPrice(activePoint.price, currencyCode, isForexPair)
                    }
                    effectivePoints.lastOrNull() != null -> {
                        MarketFormatters.formatPrice(effectivePoints.last().price, currencyCode, isForexPair)
                    }
                    else -> "Market Chart"
                }
                Text(
                    text = headlineText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.primaryText,
                    maxLines = 1
                )
                val subtitleText = when {
                    useCandlestickMode && scrubbedCandleOffset != null && activeCandle != null -> {
                        MarketFormatters.formatChartAxisTime(activeCandle.timestampEpochMs, showDateOnly)
                    }
                    activePoint != null -> {
                        MarketFormatters.formatChartAxisTime(activePoint.timestampEpochMs, showDateOnly)
                    }
                    useCandlestickMode -> {
                        buildString {
                            append("Pinch zoom • Drag pan • Hold OHLC")
                            if (!exchangeTimezone.isNullOrBlank()) {
                                append(" • $exchangeTimezone")
                            }
                        }
                    }
                    else -> "Touch & slide curve to inspect values"
                }
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (marketSessionStatus != MarketSessionStatus.UNKNOWN) {
                    MarketSessionBadge(
                        sessionStatus = marketSessionStatus,
                        delayMinutes = dataDelayMinutes
                    )
                }
                DataStatusBadge(status = dataStatus)
                if (onToggleFullscreen != null) {
                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .testTag("chart_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            contentDescription = if (isFullscreen) "Exit fullscreen chart" else "Fullscreen chart",
                            tint = palette.primaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Inline Chart Style & Interactive Zoom/Fit/Y-Scale Strip
        if (onSelectChartStyle != null || useCandlestickMode) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onSelectChartStyle != null) {
                    val classicSelected = chartStyle == MarketChartStyle.CLASSIC
                    val proSelected = chartStyle != MarketChartStyle.CLASSIC
                    SmallChartChip(
                        label = "Classic",
                        selected = classicSelected,
                        accent = chartColors.bullish,
                        modifier = Modifier.testTag("chart_style_toggle_classic"),
                        onClick = { onSelectChartStyle(MarketChartStyle.CLASSIC) }
                    )
                    SmallChartChip(
                        label = "Pro",
                        selected = proSelected,
                        accent = palette.violetAccent,
                        modifier = Modifier.testTag("chart_style_toggle_pro"),
                        onClick = { onSelectChartStyle(MarketChartStyle.PRO) }
                    )
                }

                if (useCandlestickMode) {
                    SmallChartChip(
                        label = "+",
                        selected = visibleCount <= 5,
                        accent = palette.violetAccent,
                        leadingIcon = Icons.Rounded.Add,
                        modifier = Modifier.testTag("chart_zoom_in_button"),
                        onClick = {
                            val next = ChartViewportCalculator.applyZoomAndPan(
                                current = CandleViewportState(visibleCountFloat, startIndexFloat),
                                totalCandles = totalCandles,
                                zoomChange = 1.45f,
                                panXPx = 0f,
                                centroidFraction = if (abs(startIndex - maxStartIndex) <= 1) 1f else 0.5f,
                                plotWidthPx = 300f
                            )
                            visibleCountFloat = next.visibleCountFloat
                            startIndexFloat = next.startIndexFloat
                            scrubbedCandleOffset = null
                        }
                    )
                    SmallChartChip(
                        label = "-",
                        selected = false,
                        accent = palette.violetAccent,
                        leadingIcon = Icons.Rounded.Remove,
                        modifier = Modifier.testTag("chart_zoom_out_button"),
                        onClick = {
                            val next = ChartViewportCalculator.applyZoomAndPan(
                                current = CandleViewportState(visibleCountFloat, startIndexFloat),
                                totalCandles = totalCandles,
                                zoomChange = 1f / 1.45f,
                                panXPx = 0f,
                                centroidFraction = if (abs(startIndex - maxStartIndex) <= 1) 1f else 0.5f,
                                plotWidthPx = 300f
                            )
                            visibleCountFloat = next.visibleCountFloat
                            startIndexFloat = next.startIndexFloat
                            scrubbedCandleOffset = null
                        }
                    )
                    if (totalCandles > defaultWindowCount) {
                        SmallChartChip(
                            label = if (isFitAll) "Latest $defaultWindowCount" else "Fit All ($totalCandles)",
                            selected = isFitAll,
                            accent = palette.violetAccent,
                            leadingIcon = Icons.Rounded.FitScreen,
                            modifier = Modifier.testTag("chart_fit_button"),
                            onClick = {
                                if (isFitAll) {
                                    visibleCountFloat = defaultWindowCount.toFloat()
                                    startIndexFloat = defaultStartIndex
                                } else {
                                    visibleCountFloat = totalCandles.toFloat()
                                    startIndexFloat = 0f
                                }
                                scrubbedCandleOffset = null
                            }
                        )
                    }
                    SmallChartChip(
                        label = "Y+",
                        selected = yScaleFactor > 1.05f,
                        accent = palette.violetAccent,
                        modifier = Modifier.testTag("chart_yscale_in_button"),
                        onClick = { yScaleFactor = (yScaleFactor * 1.25f).coerceIn(0.65f, 3.0f) }
                    )
                    SmallChartChip(
                        label = "Y-",
                        selected = yScaleFactor < 0.95f,
                        accent = palette.violetAccent,
                        modifier = Modifier.testTag("chart_yscale_out_button"),
                        onClick = { yScaleFactor = (yScaleFactor / 1.25f).coerceIn(0.65f, 3.0f) }
                    )
                    if (isModifiedViewport) {
                        SmallChartChip(
                            label = "Reset",
                            selected = false,
                            accent = palette.violetAccent,
                            leadingIcon = Icons.Rounded.ZoomOutMap,
                            modifier = Modifier.testTag("chart_reset_button"),
                            onClick = {
                                visibleCountFloat = defaultWindowCount.toFloat()
                                startIndexFloat = defaultStartIndex
                                yScaleFactor = 1f
                                scrubbedCandleOffset = null
                            }
                        )
                    }
                }
            }
        }

        // OHLCV HUD Strip when in Pro Candlestick mode
        if (useCandlestickMode && activeCandle != null) {
            Spacer(modifier = Modifier.height(8.dp))
            val isBull = activeCandle.close >= activeCandle.open
            val candleAccent = if (isBull) chartColors.bullish else chartColors.bearish
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (palette.isDark) Color(0xFF0C1017) else palette.glassSurfaceElevated)
                    .border(0.7.dp, palette.subtleBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OhlcHudItem("O", MarketFormatters.formatPrice(activeCandle.open, currencyCode, isForexPair), candleAccent)
                OhlcHudItem("H", MarketFormatters.formatPrice(activeCandle.high, currencyCode, isForexPair), chartColors.bullish)
                OhlcHudItem("L", MarketFormatters.formatPrice(activeCandle.low, currencyCode, isForexPair), chartColors.bearish)
                OhlcHudItem("C", MarketFormatters.formatPrice(activeCandle.close, currencyCode, isForexPair), candleAccent)
                if (activeCandle.volume > 0.0) {
                    OhlcHudItem("V", MarketFormatters.formatCompactNumber(activeCandle.volume, null), palette.secondaryText)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .clip(RoundedCornerShape(14.dp))
                .background(plotSurfaceColor)
                .border(0.8.dp, palette.subtleBorder, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            when {
                isLoading -> {
                    CircularProgressIndicator(color = palette.violetAccent)
                }
                useCandlestickMode -> {
                    CandlestickAndVolumeCanvas(
                        candles = visibleCandles,
                        totalCandleCount = totalCandles,
                        currencyCode = currencyCode,
                        isForexPair = isForexPair,
                        showDateOnly = showDateOnly,
                        yScaleFactor = yScaleFactor,
                        scrubbedIndex = scrubbedCandleOffset,
                        onScrubIndexChange = { scrubbedCandleOffset = it },
                        onPinchZoomAndPan = { zoomChange, panX, centroidFrac, widthPx ->
                            val next = ChartViewportCalculator.applyZoomAndPan(
                                current = CandleViewportState(visibleCountFloat, startIndexFloat),
                                totalCandles = totalCandles,
                                zoomChange = zoomChange,
                                panXPx = panX,
                                centroidFraction = centroidFrac,
                                plotWidthPx = widthPx
                            )
                            visibleCountFloat = next.visibleCountFloat
                            startIndexFloat = next.startIndexFloat
                        },
                        onDoubleTapReset = {
                            visibleCountFloat = defaultWindowCount.toFloat()
                            startIndexFloat = defaultStartIndex
                            yScaleFactor = 1f
                            scrubbedCandleOffset = null
                        },
                        positiveColor = chartColors.bullish,
                        negativeColor = chartColors.bearish,
                        accentColor = palette.violetAccent,
                        gridColor = palette.subtleBorder,
                        labelColor = palette.secondaryText,
                        highQuality = highQuality,
                        tradeOverlays = tradeOverlays,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("interactive_market_chart")
                    )
                }
                effectivePoints.size < 2 -> {
                    Text(
                        text = errorMessage ?: "Historical chart data unavailable for this timeframe.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryText,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                else -> {
                    LineAreaFallbackCanvas(
                        points = effectivePoints,
                        currencyCode = currencyCode,
                        isForexPair = isForexPair,
                        showDateOnly = showDateOnly,
                        scrubbedIndex = scrubbedPointIdx,
                        onScrubIndexChange = { scrubbedPointIdx = it },
                        positiveColor = chartColors.bullish,
                        negativeColor = chartColors.bearish,
                        gridColor = palette.subtleBorder,
                        labelColor = palette.secondaryText,
                        highQuality = highQuality,
                        tradeOverlays = tradeOverlays,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("interactive_market_chart")
                    )
                }
            }
        }

        val rangeHigh = remember(visibleCandles, effectivePoints, useCandlestickMode) {
            if (useCandlestickMode) visibleCandles.maxOfOrNull { it.high } else effectivePoints.maxOfOrNull { it.price }
        }
        val rangeLow = remember(visibleCandles, effectivePoints, useCandlestickMode) {
            if (useCandlestickMode) visibleCandles.minOfOrNull { it.low } else effectivePoints.minOfOrNull { it.price }
        }
        if (rangeHigh != null && rangeLow != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Low: ${MarketFormatters.formatPrice(rangeLow, currencyCode, isForexPair)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.secondaryText
                )
                if (useCandlestickMode && totalCandles > visibleCount) {
                    Text(
                        text = "$visibleCount / $totalCandles bars",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.secondaryText.copy(alpha = 0.8f)
                    )
                }
                Text(
                    text = "High: ${MarketFormatters.formatPrice(rangeHigh, currencyCode, isForexPair)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.secondaryText
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Provider-supported timeframe pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            supportedTimeframes.forEach { timeframe ->
                val selected = timeframe == selectedTimeframe
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectTimeframe(timeframe) }
                        .testTag("chart_tf_${timeframe.name.lowercase()}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) {
                        if (chartStyle == MarketChartStyle.CLASSIC) chartColors.bullish else palette.violetAccent
                    } else if (palette.isDark) {
                        Color(0xFF10151E)
                    } else {
                        palette.glassSurface
                    },
                    border = BorderStroke(
                        width = 0.9.dp,
                        color = if (selected) {
                            if (chartStyle == MarketChartStyle.CLASSIC) chartColors.bullish else palette.violetAccent
                        } else {
                            palette.subtleBorder
                        }
                    )
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = timeframe.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) {
                                if (chartStyle == MarketChartStyle.CLASSIC) Color(0xFF04110A) else Color.White
                            } else {
                                palette.secondaryText
                            },
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CandlestickAndVolumeCanvas(
    candles: List<OhlcCandle>,
    totalCandleCount: Int,
    currencyCode: String,
    isForexPair: Boolean,
    showDateOnly: Boolean,
    yScaleFactor: Float,
    scrubbedIndex: Int?,
    onScrubIndexChange: (Int?) -> Unit,
    onPinchZoomAndPan: (zoomChange: Float, panX: Float, centroidFraction: Float, plotWidth: Float) -> Unit,
    onDoubleTapReset: () -> Unit,
    positiveColor: Color,
    negativeColor: Color,
    accentColor: Color,
    gridColor: Color,
    labelColor: Color,
    highQuality: Boolean,
    tradeOverlays: List<TradeOverlayLine> = emptyList(),
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val axisTextStyle = remember(labelColor) {
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = labelColor
        )
    }
    val pillTextStyle = remember {
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }

    val rawMinLow = remember(candles) { candles.minOf { it.low } }
    val rawMaxHigh = remember(candles) { candles.maxOf { it.high } }
    val visibleOverlays = remember(tradeOverlays, rawMinLow, rawMaxHigh) {
        val base = rawMaxHigh.coerceAtLeast(1.0)
        tradeOverlays.filter { overlay ->
            overlay.price.isFinite() &&
                overlay.price > 0.0 &&
                overlay.price in (rawMinLow * 0.80)..(base * 1.20)
        }
    }
    val minLow = remember(rawMinLow, visibleOverlays) {
        (visibleOverlays.minOfOrNull { it.price }?.let { min(rawMinLow, it) } ?: rawMinLow)
    }
    val maxHigh = remember(rawMaxHigh, visibleOverlays) {
        (visibleOverlays.maxOfOrNull { it.price }?.let { max(rawMaxHigh, it) } ?: rawMaxHigh)
    }
    val rawSpan = (maxHigh - minLow).takeIf { it > 0.0 } ?: (maxHigh * 0.02).coerceAtLeast(0.01)
    val midPrice = (maxHigh + minLow) * 0.5
    val scaledHalfSpan = (rawSpan * 0.56) / yScaleFactor.coerceIn(0.6f, 3.5f)
    val paddedMin = midPrice - scaledHalfSpan
    val paddedMax = midPrice + scaledHalfSpan
    val priceSpan = (paddedMax - paddedMin).coerceAtLeast(0.0001)
    val maxVolume = remember(candles) { candles.maxOfOrNull { it.volume }?.takeIf { it > 0.0 } ?: 1.0 }

    var lastTapMs by remember { mutableLongStateOf(0L) }

    Canvas(
        modifier = modifier.pointerInput(candles, totalCandleCount) {
            awaitEachGesture {
                val firstDown = awaitFirstDown(requireUnconsumed = false)
                val downTimeMs = System.currentTimeMillis()
                val startPos = firstDown.position
                val touchSlop = viewConfiguration.touchSlop
                val axisReservedPx = 64.dp.toPx()
                val plotW = (size.width - axisReservedPx).coerceAtLeast(1f)
                var mode = CandleGestureMode.UNDECIDED

                while (true) {
                    val event = awaitPointerEvent()
                    val pressedCount = event.changes.count { it.pressed }
                    if (pressedCount == 0) {
                        if (mode == CandleGestureMode.UNDECIDED) {
                            val now = System.currentTimeMillis()
                            if (now - lastTapMs <= 280L) {
                                lastTapMs = 0L
                                onDoubleTapReset()
                            } else {
                                lastTapMs = now
                                val lastPos = event.changes.firstOrNull()?.position ?: startPos
                                val frac = (lastPos.x / plotW).coerceIn(0f, 1f)
                                val idx = (frac * (candles.size - 1)).roundToInt().coerceIn(0, candles.lastIndex)
                                onScrubIndexChange(if (scrubbedIndex == idx) null else idx)
                            }
                        } else if (mode == CandleGestureMode.CROSSHAIR) {
                            onScrubIndexChange(null)
                        }
                        break
                    }

                    if (pressedCount >= 2) {
                        mode = CandleGestureMode.PINCH
                        onScrubIndexChange(null)
                        val zoom = event.calculateZoom()
                        val pan = event.calculatePan()
                        val centroid = event.calculateCentroid(useCurrent = false)
                        val centroidFrac = if (centroid != Offset.Unspecified) {
                            (centroid.x / plotW).coerceIn(0f, 1f)
                        } else {
                            0.5f
                        }
                        onPinchZoomAndPan(zoom, pan.x, centroidFrac, plotW)
                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                    } else if (mode == CandleGestureMode.YIELD_VERTICAL_SCROLL) {
                        // Let parent LazyColumn scroll freely without consuming pointer events
                    } else {
                        val change = event.changes.first()
                        val totalDx = change.position.x - startPos.x
                        val totalDy = change.position.y - startPos.y
                        val elapsed = System.currentTimeMillis() - downTimeMs

                        if (mode == CandleGestureMode.UNDECIDED) {
                            when {
                                elapsed >= 260L && abs(totalDx) < touchSlop * 1.4f && abs(totalDy) < touchSlop * 1.4f -> {
                                    mode = CandleGestureMode.CROSSHAIR
                                    val frac = (change.position.x / plotW).coerceIn(0f, 1f)
                                    val idx = (frac * (candles.size - 1)).roundToInt().coerceIn(0, candles.lastIndex)
                                    onScrubIndexChange(idx)
                                    change.consume()
                                }
                                abs(totalDy) > abs(totalDx) * 1.2f && abs(totalDy) > touchSlop -> {
                                    mode = CandleGestureMode.YIELD_VERTICAL_SCROLL
                                }
                                abs(totalDx) >= touchSlop -> {
                                    mode = CandleGestureMode.PAN_X
                                    onScrubIndexChange(null)
                                    val dx = change.position.x - change.previousPosition.x
                                    onPinchZoomAndPan(1f, dx, 0.5f, plotW)
                                    change.consume()
                                }
                            }
                        } else if (mode == CandleGestureMode.PAN_X && change.positionChanged()) {
                            val dx = change.position.x - change.previousPosition.x
                            onPinchZoomAndPan(1f, dx, 0.5f, plotW)
                            change.consume()
                        } else if (mode == CandleGestureMode.CROSSHAIR && change.positionChanged()) {
                            val frac = (change.position.x / plotW).coerceIn(0f, 1f)
                            val idx = (frac * (candles.size - 1)).roundToInt().coerceIn(0, candles.lastIndex)
                            onScrubIndexChange(idx)
                            change.consume()
                        }
                    }
                }
            }
        }
    ) {
        val rightAxisWidth = 64.dp.toPx()
        val topPad = 10.dp.toPx()
        val bottomAxisHeight = 20.dp.toPx()
        val leftPad = 6.dp.toPx()
        val plotRight = (size.width - rightAxisWidth).coerceAtLeast(leftPad + 10f)
        val plotWidth = plotRight - leftPad
        val plotBottom = (size.height - bottomAxisHeight).coerceAtLeast(topPad + 20f)
        val totalPlotHeight = plotBottom - topPad

        val candleTop = topPad
        val candleHeight = totalPlotHeight * 0.74f
        val volTop = candleTop + candleHeight + 6.dp.toPx()
        val volHeight = (plotBottom - volTop).coerceAtLeast(8f)

        val gridDash = if (highQuality) PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) else null

        fun priceToY(price: Double): Float {
            val norm = ((price - paddedMin) / priceSpan).toFloat().coerceIn(0f, 1f)
            return candleTop + candleHeight * (1f - norm)
        }

        // 1. Horizontal price grid + right-side scale labels (non-overlapping spacing)
        val latestCloseY = candles.lastOrNull()?.let { priceToY(it.close) }
        listOf(0.08f, 0.36f, 0.64f, 0.92f).forEach { frac ->
            val y = candleTop + candleHeight * frac
            val priceAtY = paddedMax - (priceSpan * frac)
            drawLine(
                color = gridColor.copy(alpha = 0.55f),
                start = Offset(leftPad, y),
                end = Offset(plotRight, y),
                strokeWidth = 0.8.dp.toPx(),
                pathEffect = gridDash
            )
            if (latestCloseY == null || abs(y - latestCloseY) > 16.dp.toPx()) {
                val label = formatAxisPrice(priceAtY, currencyCode, isForexPair)
                val layout = textMeasurer.measure(label, axisTextStyle)
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(
                        x = plotRight + 5.dp.toPx(),
                        y = (y - layout.size.height * 0.5f).coerceIn(0f, plotBottom - layout.size.height)
                    )
                )
            }
        }

        // Right axis vertical divider
        drawLine(
            color = gridColor.copy(alpha = 0.65f),
            start = Offset(plotRight, topPad * 0.4f),
            end = Offset(plotRight, plotBottom),
            strokeWidth = 0.8.dp.toPx()
        )

        // 2. Candlesticks + lower volume bars (dynamic scale down to 3–5 zoomed candles without clipping/overlap)
        val slotW = plotWidth / candles.size.coerceAtLeast(1)
        val maxBodyPx = min(44.dp.toPx(), slotW * 0.85f).coerceAtLeast(2.2.dp.toPx())
        val bodyW = (slotW * 0.68f).coerceIn(2.2.dp.toPx(), maxBodyPx)
        val wickW = (bodyW * 0.18f).coerceIn(1.2.dp.toPx(), 4.dp.toPx())

        candles.forEachIndexed { idx, candle ->
            val centerX = leftPad + idx * slotW + slotW * 0.5f
            val isBull = candle.close >= candle.open
            val color = if (isBull) positiveColor else negativeColor

            val highY = priceToY(candle.high)
            val lowY = priceToY(candle.low)
            drawLine(
                color = color,
                start = Offset(centerX, highY),
                end = Offset(centerX, lowY),
                strokeWidth = wickW,
                cap = StrokeCap.Round
            )

            val openY = priceToY(candle.open)
            val closeY = priceToY(candle.close)
            val bodyTop = min(openY, closeY)
            val bodyBottom = max(openY, closeY)
            val bodyHeight = (bodyBottom - bodyTop).coerceAtLeast(1.8.dp.toPx())
            drawRoundRect(
                color = color,
                topLeft = Offset(centerX - bodyW * 0.5f, bodyTop),
                size = Size(bodyW, bodyHeight),
                cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx())
            )

            if (candle.volume > 0.0) {
                val volRatio = (candle.volume / maxVolume).toFloat().coerceIn(0.08f, 1f)
                val barH = volHeight * volRatio
                drawRoundRect(
                    color = color.copy(alpha = 0.36f),
                    topLeft = Offset(centerX - bodyW * 0.5f, plotBottom - barH),
                    size = Size(bodyW, barH),
                    cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                )
            }
        }

        // 3. Dashed Current Price Line & Right-Axis Pill
        candles.lastOrNull()?.let { latest ->
            val currentY = priceToY(latest.close)
            val isLastBull = latest.close >= latest.open
            val pillColor = if (isLastBull) positiveColor else negativeColor
            drawLine(
                color = pillColor.copy(alpha = 0.85f),
                start = Offset(leftPad, currentY),
                end = Offset(plotRight, currentY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = gridDash
            )
            val priceText = formatAxisPrice(latest.close, currencyCode, isForexPair)
            val textLayout = textMeasurer.measure(priceText, pillTextStyle)
            val pillW = (rightAxisWidth - 4.dp.toPx()).coerceAtLeast(textLayout.size.width + 8.dp.toPx())
            val pillH = textLayout.size.height + 5.dp.toPx()
            val pillTop = (currentY - pillH * 0.5f).coerceIn(0f, plotBottom - pillH)
            drawRoundRect(
                color = pillColor,
                topLeft = Offset(plotRight + 2.dp.toPx(), pillTop),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            drawText(
                textLayoutResult = textLayout,
                topLeft = Offset(
                    x = plotRight + 5.dp.toPx(),
                    y = pillTop + 2.5.dp.toPx()
                )
            )
        }

        // 3b. Trade Overlay Lines (Entry, Exit, Stop-Loss, Take-Profit)
        visibleOverlays.forEach { overlay ->
            if (overlay.price in paddedMin..paddedMax) {
                val overlayY = priceToY(overlay.price)
                drawLine(
                    color = overlay.color.copy(alpha = 0.9f),
                    start = Offset(leftPad, overlayY),
                    end = Offset(plotRight, overlayY),
                    strokeWidth = 1.3.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                )
                val badgeText = "${overlay.label} ${formatAxisPrice(overlay.price, currencyCode, isForexPair)}"
                val badgeLayout = textMeasurer.measure(badgeText, pillTextStyle)
                val badgeW = badgeLayout.size.width + 10.dp.toPx()
                val badgeH = badgeLayout.size.height + 4.dp.toPx()
                val badgeTop = (overlayY - badgeH - 2.dp.toPx()).coerceIn(candleTop, plotBottom - badgeH)
                drawRoundRect(
                    color = overlay.color.copy(alpha = 0.92f),
                    topLeft = Offset(leftPad + 4.dp.toPx(), badgeTop),
                    size = Size(badgeW, badgeH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
                drawText(
                    textLayoutResult = badgeLayout,
                    topLeft = Offset(leftPad + 9.dp.toPx(), badgeTop + 2.dp.toPx())
                )
            }
        }

        // 4. Bottom Time Scale (non-overlapping start, mid, end)
        if (candles.size >= 3) {
            val timeIndices = listOf(0, candles.size / 2, candles.lastIndex).distinct()
            var lastDrawnRight = Float.NEGATIVE_INFINITY
            timeIndices.forEach { tIdx ->
                val label = MarketFormatters.formatChartAxisTime(candles[tIdx].timestampEpochMs, showDateOnly)
                val layout = textMeasurer.measure(label, axisTextStyle)
                val rawX = leftPad + tIdx * slotW + slotW * 0.5f - layout.size.width * 0.5f
                val clampedX = rawX.coerceIn(leftPad, (plotRight - layout.size.width).coerceAtLeast(leftPad))
                if (clampedX >= lastDrawnRight + 8.dp.toPx()) {
                    drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(clampedX, plotBottom + 3.dp.toPx())
                    )
                    lastDrawnRight = clampedX + layout.size.width
                }
            }
        }

        // 5. Crosshair overlay when scrubbing a candle
        if (scrubbedIndex != null && scrubbedIndex in candles.indices) {
            val target = candles[scrubbedIndex]
            val cx = leftPad + scrubbedIndex * slotW + slotW * 0.5f
            val cy = priceToY(target.close)
            drawLine(
                color = accentColor.copy(alpha = 0.85f),
                start = Offset(cx, topPad * 0.5f),
                end = Offset(cx, plotBottom),
                strokeWidth = 1.1.dp.toPx(),
                pathEffect = gridDash
            )
            drawLine(
                color = accentColor.copy(alpha = 0.85f),
                start = Offset(leftPad, cy),
                end = Offset(plotRight, cy),
                strokeWidth = 1.1.dp.toPx(),
                pathEffect = gridDash
            )
            drawCircle(color = accentColor.copy(alpha = 0.35f), radius = 9.dp.toPx(), center = Offset(cx, cy))
            drawCircle(color = accentColor, radius = 4.dp.toPx(), center = Offset(cx, cy))
        }
    }
}

@Composable
private fun LineAreaFallbackCanvas(
    points: List<PricePoint>,
    currencyCode: String,
    isForexPair: Boolean,
    showDateOnly: Boolean,
    scrubbedIndex: Int?,
    onScrubIndexChange: (Int?) -> Unit,
    positiveColor: Color,
    negativeColor: Color,
    gridColor: Color,
    labelColor: Color,
    highQuality: Boolean,
    tradeOverlays: List<TradeOverlayLine> = emptyList(),
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val axisTextStyle = remember(labelColor) {
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = labelColor
        )
    }
    val overlayPillTextStyle = remember {
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
    val rawMin = remember(points) { points.minOf { it.price } }
    val rawMax = remember(points) { points.maxOf { it.price } }
    val visibleOverlays = remember(tradeOverlays, rawMin, rawMax) {
        val base = rawMax.coerceAtLeast(1.0)
        tradeOverlays.filter { overlay ->
            overlay.price.isFinite() &&
                overlay.price > 0.0 &&
                overlay.price in (rawMin * 0.80)..(base * 1.20)
        }
    }
    val minPrice = remember(rawMin, visibleOverlays) {
        visibleOverlays.minOfOrNull { it.price }?.let { min(rawMin, it) } ?: rawMin
    }
    val maxPrice = remember(rawMax, visibleOverlays) {
        visibleOverlays.maxOfOrNull { it.price }?.let { max(rawMax, it) } ?: rawMax
    }
    val span = remember(minPrice, maxPrice) { (maxPrice - minPrice).takeIf { it > 0.0 } ?: 1.0 }
    val strokeColor = if ((points.lastOrNull()?.price ?: 0.0) >= (points.firstOrNull()?.price ?: 0.0)) {
        positiveColor
    } else {
        negativeColor
    }

    Box(
        modifier = modifier
            .pointerInput(points) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startPos = down.position
                    val touchSlop = viewConfiguration.touchSlop
                    val plotW = (size.width - 64.dp.toPx()).coerceAtLeast(1f)
                    var scrubbing = false
                    var yieldVertical = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed == 0) {
                            onScrubIndexChange(null)
                            break
                        }
                        if (yieldVertical) continue
                        val change = event.changes.first()
                        val dx = abs(change.position.x - startPos.x)
                        val dy = abs(change.position.y - startPos.y)
                        if (!scrubbing) {
                            if (dy > dx * 1.2f && dy > touchSlop) {
                                yieldVertical = true
                                continue
                            } else if (dx >= touchSlop) {
                                scrubbing = true
                            }
                        }
                        if (scrubbing || (dx < touchSlop && dy < touchSlop)) {
                            val idx = ((change.position.x / plotW).coerceIn(0f, 1f) * (points.size - 1))
                                .roundToInt()
                                .coerceIn(0, points.lastIndex)
                            onScrubIndexChange(idx)
                            if (scrubbing) change.consume()
                        }
                    }
                }
            }
            .drawWithCache {
                val rightAxisW = 64.dp.toPx()
                val topPad = 14.dp.toPx()
                val bottomAxisH = 22.dp.toPx()
                val leftPad = 6.dp.toPx()
                val plotRight = (size.width - rightAxisW).coerceAtLeast(leftPad + 10f)
                val plotW = plotRight - leftPad
                val usableH = (size.height - topPad - bottomAxisH).coerceAtLeast(1f)
                val gridEffect = if (highQuality) PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f) else null

                val coords = points.mapIndexed { index, pt ->
                    val x = leftPad + (index.toFloat() / (points.size - 1)) * plotW
                    val norm = ((pt.price - minPrice) / span).toFloat()
                    val y = topPad + usableH * (1f - norm)
                    Offset(x, y)
                }
                val linePath = Path().apply {
                    coords.forEachIndexed { idx, pt ->
                        if (idx == 0) {
                            moveTo(pt.x, pt.y)
                        } else if (highQuality) {
                            val prev = coords[idx - 1]
                            val ctrlX = (prev.x + pt.x) * 0.5f
                            cubicTo(ctrlX, prev.y, ctrlX, pt.y, pt.x, pt.y)
                        } else {
                            lineTo(pt.x, pt.y)
                        }
                    }
                }
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, topPad + usableH)
                    lineTo(coords.first().x, topPad + usableH)
                    close()
                }
                val fillBrush = Brush.verticalGradient(
                    colors = listOf(strokeColor.copy(alpha = 0.28f), strokeColor.copy(alpha = 0.04f), Color.Transparent)
                )
                val lineStroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

                onDrawBehind {
                    listOf(0.15f, 0.5f, 0.85f).forEach { ratio ->
                        val y = topPad + usableH * ratio
                        drawLine(
                            color = gridColor.copy(alpha = 0.55f),
                            start = Offset(leftPad, y),
                            end = Offset(plotRight, y),
                            strokeWidth = 0.8.dp.toPx(),
                            pathEffect = gridEffect
                        )
                    }
                    drawPath(path = fillPath, brush = fillBrush)
                    drawPath(path = linePath, color = strokeColor, style = lineStroke)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val rightAxisW = 64.dp.toPx()
            val topPad = 14.dp.toPx()
            val bottomAxisH = 22.dp.toPx()
            val leftPad = 6.dp.toPx()
            val plotRight = (size.width - rightAxisW).coerceAtLeast(leftPad + 10f)
            val plotW = plotRight - leftPad
            val usableH = (size.height - topPad - bottomAxisH).coerceAtLeast(1f)

            listOf(0.15f, 0.5f, 0.85f).forEach { ratio ->
                val y = topPad + usableH * ratio
                val priceAtY = maxPrice - span * ratio
                val layout = textMeasurer.measure(formatAxisPrice(priceAtY, currencyCode, isForexPair), axisTextStyle)
                drawText(layout, topLeft = Offset(plotRight + 5.dp.toPx(), y - layout.size.height * 0.5f))
            }

            if (points.size >= 3) {
                var lastRight = Float.NEGATIVE_INFINITY
                listOf(0, points.size / 2, points.lastIndex).distinct().forEach { tIdx ->
                    val label = MarketFormatters.formatChartAxisTime(points[tIdx].timestampEpochMs, showDateOnly)
                    val layout = textMeasurer.measure(label, axisTextStyle)
                    val rawX = leftPad + (tIdx.toFloat() / (points.size - 1)) * plotW - layout.size.width * 0.5f
                    val clamped = rawX.coerceIn(leftPad, (plotRight - layout.size.width).coerceAtLeast(leftPad))
                    if (clamped >= lastRight + 8.dp.toPx()) {
                        drawText(
                            layout,
                            topLeft = Offset(clamped, topPad + usableH + 3.dp.toPx())
                        )
                        lastRight = clamped + layout.size.width
                    }
                }
            }

            val idx = scrubbedIndex ?: points.lastIndex
            val pt = points.getOrNull(idx) ?: return@Canvas
            val x = leftPad + (idx.toFloat() / (points.size - 1)) * plotW
            val norm = ((pt.price - minPrice) / span).toFloat()
            val target = Offset(x, topPad + usableH * (1f - norm))
            if (scrubbedIndex != null) {
                drawLine(
                    color = strokeColor.copy(alpha = 0.65f),
                    start = Offset(target.x, topPad),
                    end = Offset(target.x, topPad + usableH),
                    strokeWidth = 1.2.dp.toPx()
                )
            }
            drawCircle(color = strokeColor.copy(alpha = 0.28f), radius = 9.dp.toPx(), center = target)
            drawCircle(color = strokeColor, radius = 4.dp.toPx(), center = target)
            drawCircle(color = Color.White, radius = 2.dp.toPx(), center = target)

            visibleOverlays.forEach { overlay ->
                if (overlay.price in minPrice..maxPrice) {
                    val normOv = ((overlay.price - minPrice) / span).toFloat()
                    val ovY = topPad + usableH * (1f - normOv)
                    drawLine(
                        color = overlay.color.copy(alpha = 0.9f),
                        start = Offset(leftPad, ovY),
                        end = Offset(plotRight, ovY),
                        strokeWidth = 1.3.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                    )
                    val badgeText = "${overlay.label} ${formatAxisPrice(overlay.price, currencyCode, isForexPair)}"
                    val badgeLayout = textMeasurer.measure(badgeText, overlayPillTextStyle)
                    val badgeW = badgeLayout.size.width + 10.dp.toPx()
                    val badgeH = badgeLayout.size.height + 4.dp.toPx()
                    val badgeTop = (ovY - badgeH - 2.dp.toPx()).coerceIn(topPad, topPad + usableH - badgeH)
                    drawRoundRect(
                        color = overlay.color.copy(alpha = 0.92f),
                        topLeft = Offset(leftPad + 4.dp.toPx(), badgeTop),
                        size = Size(badgeW, badgeH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    drawText(
                        textLayoutResult = badgeLayout,
                        topLeft = Offset(leftPad + 9.dp.toPx(), badgeTop + 2.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun OhlcHudItem(label: String, value: String, color: Color) {
    val palette = LocalOmniMarketPalette.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            ),
            color = palette.secondaryText
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                fontFeatureSettings = "tnum"
            ),
            color = color,
            maxLines = 1
        )
    }
}

@Composable
private fun SmallChartChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    val palette = LocalOmniMarketPalette.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        color = if (selected) accent else Color.Transparent,
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.8.dp, if (selected) accent else palette.subtleBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = label,
                    tint = if (selected) Color.White else palette.secondaryText,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) Color.White else palette.secondaryText,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun formatAxisPrice(price: Double, currencyCode: String, isForexPair: Boolean): String {
    return when {
        isForexPair -> String.format(Locale.US, "%.4f", price)
        currencyCode.equals("JPY", ignoreCase = true) || currencyCode.equals("KRW", ignoreCase = true) -> {
            String.format(Locale.US, "%,.0f", price)
        }
        price >= 1000.0 -> String.format(Locale.US, "%,.0f", price)
        price >= 10.0 -> String.format(Locale.US, "%.2f", price)
        else -> String.format(Locale.US, "%.4f", price)
    }
}
