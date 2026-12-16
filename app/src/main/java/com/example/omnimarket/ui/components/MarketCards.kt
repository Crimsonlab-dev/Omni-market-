package com.example.omnimarket.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.domain.model.DisplayCurrency
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketChartStyle
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.MetalUnit
import com.example.omnimarket.domain.model.NewsArticle
import com.example.omnimarket.domain.model.OhlcCandle
import com.example.ui.theme.AccentGold
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOmniChartColors
import com.example.ui.theme.LocalOmniMarketPalette
import com.example.ui.theme.OmniTypographyTokens
import kotlin.math.max
import kotlin.math.min

/**
 * Clean divider-separated market list row matching the reference Random Trader UI:
 * Company/asset logo on left, mini sparkline in center, tabular price & % delta on right.
 */
@Composable
fun CompactMarketRow(
    asset: MarketAsset,
    preferredCurrency: DisplayCurrency,
    fxRatesFromUsd: Map<String, Double>,
    isWatchlisted: Boolean,
    onClick: () -> Unit,
    onToggleWatchlist: () -> Unit,
    modifier: Modifier = Modifier,
    convertToPreferredCurrency: Boolean = false,
    metalUnit: MetalUnit = MetalUnit.TROY_OUNCE,
    showDivider: Boolean = true,
    showStarAction: Boolean = true,
    chartStyle: MarketChartStyle = MarketChartStyle.AUTO,
    compactLayout: Boolean = false
) {
    val palette = LocalOmniMarketPalette.current
    val chartColors = LocalOmniChartColors.current
    val displayResult = remember(
        asset.currentPrice,
        asset.currencyCode,
        asset.category,
        metalUnit,
        convertToPreferredCurrency,
        preferredCurrency,
        fxRatesFromUsd
    ) {
        val unitAdjustedPrice = if (asset.category == MarketCategory.GOLD || asset.category == MarketCategory.SILVER) {
            MarketFormatters.convertMetalPrice(asset.currentPrice, metalUnit)
        } else {
            asset.currentPrice
        }
        MarketFormatters.resolveDisplayPrice(
            rawPrice = unitAdjustedPrice,
            nativeCurrencyCode = asset.currencyCode,
            convertToPreferred = convertToPreferredCurrency,
            preferredCurrency = preferredCurrency,
            fxRatesFromUsd = fxRatesFromUsd,
            isForexPair = asset.category == MarketCategory.FOREX
        )
    }

    val formattedPrice = remember(asset.dataStatus, asset.currentPrice, displayResult, asset.category) {
        if (asset.dataStatus == MarketDataStatus.UNAVAILABLE && asset.currentPrice <= 0.0) {
            "—"
        } else {
            MarketFormatters.formatPrice(
                price = displayResult.price,
                currencyCode = displayResult.currencyCode,
                isForexPair = asset.category == MarketCategory.FOREX
            )
        }
    }

    val isPositive = (asset.changePercent ?: 0.0) >= 0.0
    val deltaColor = when {
        asset.changePercent == null -> palette.secondaryText
        isPositive -> chartColors.bullish
        else -> chartColors.bearish
    }
    val sparkColor = if (isPositive) chartColors.bullish else chartColors.bearish
    val effectiveSparkline = remember(asset.sparkline, asset.recentCandles) {
        if (asset.sparkline.size >= 2) asset.sparkline
        else asset.recentCandles.map { it.close }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("market_card_${asset.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = if (compactLayout) 7.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompanyLogoBadge(
                asset = asset,
                size = if (compactLayout) 34.dp else 38.dp
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = asset.symbol.removePrefix("^"),
                    style = OmniTypographyTokens.stockSymbol,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = buildString {
                        append(asset.name)
                        if (asset.category == MarketCategory.GOLD || asset.category == MarketCategory.SILVER) {
                            append(" (${metalUnit.shortUnit})")
                        } else if (!asset.exchangeCode.isNullOrBlank()) {
                            append(" · ${asset.exchangeCode}")
                        }
                    },
                    style = OmniTypographyTokens.companyName,
                    color = palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (chartStyle == MarketChartStyle.PRO && asset.recentCandles.size >= 3) {
                Spacer(modifier = Modifier.width(8.dp))
                MiniCandlestickPreview(
                    candles = asset.recentCandles,
                    positiveColor = chartColors.bullish,
                    negativeColor = chartColors.bearish,
                    modifier = Modifier
                        .width(46.dp)
                        .height(24.dp)
                )
            } else if (effectiveSparkline.size >= 2) {
                Spacer(modifier = Modifier.width(8.dp))
                MiniSparkline(
                    values = effectiveSparkline,
                    lineColor = sparkColor,
                    modifier = Modifier
                        .width(46.dp)
                        .height(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.widthIn(min = 90.dp)
            ) {
                Text(
                    text = formattedPrice,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.primaryText,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = MarketFormatters.formatPercentChange(asset.changePercent),
                    style = OmniTypographyTokens.percentChange,
                    color = deltaColor,
                    maxLines = 1,
                    softWrap = false
                )
            }

            if (showStarAction) {
                IconButton(
                    onClick = onToggleWatchlist,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .testTag("star_btn_${asset.id}")
                ) {
                    Icon(
                        imageVector = OmniIcons.watchlist(selected = isWatchlisted),
                        contentDescription = if (isWatchlisted) {
                            stringResource(R.string.cd_remove_watchlist)
                        } else {
                            stringResource(R.string.cd_add_watchlist)
                        },
                        tint = if (isWatchlisted) AccentGold else palette.secondaryText.copy(alpha = 0.65f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = 0.7.dp,
                color = palette.subtleBorder.copy(alpha = 0.55f)
            )
        }
    }
}

@Composable
fun MarketPriceCard(
    asset: MarketAsset,
    preferredCurrency: DisplayCurrency,
    fxRatesFromUsd: Map<String, Double>,
    isWatchlisted: Boolean,
    onClick: () -> Unit,
    onToggleWatchlist: () -> Unit,
    modifier: Modifier = Modifier,
    convertToPreferredCurrency: Boolean = false,
    metalUnit: MetalUnit = MetalUnit.TROY_OUNCE,
    chartStyle: MarketChartStyle = MarketChartStyle.AUTO
) {
    val palette = LocalOmniMarketPalette.current
    val chartColors = LocalOmniChartColors.current

    val displayResult = remember(
        asset.currentPrice,
        asset.currencyCode,
        asset.category,
        metalUnit,
        convertToPreferredCurrency,
        preferredCurrency,
        fxRatesFromUsd
    ) {
        val unitAdjustedPrice = if (asset.category == MarketCategory.GOLD || asset.category == MarketCategory.SILVER) {
            MarketFormatters.convertMetalPrice(asset.currentPrice, metalUnit)
        } else {
            asset.currentPrice
        }
        MarketFormatters.resolveDisplayPrice(
            rawPrice = unitAdjustedPrice,
            nativeCurrencyCode = asset.currencyCode,
            convertToPreferred = convertToPreferredCurrency,
            preferredCurrency = preferredCurrency,
            fxRatesFromUsd = fxRatesFromUsd,
            isForexPair = asset.category == MarketCategory.FOREX
        )
    }

    val formattedPrice = remember(asset.dataStatus, asset.currentPrice, displayResult, asset.category) {
        if (asset.dataStatus == MarketDataStatus.UNAVAILABLE && asset.currentPrice <= 0.0) {
            "Unavailable"
        } else {
            MarketFormatters.formatPrice(
                price = displayResult.price,
                currencyCode = displayResult.currencyCode,
                isForexPair = asset.category == MarketCategory.FOREX
            )
        }
    }

    val subtitleParts = remember(
        asset.symbol,
        asset.countryName,
        asset.exchangeCode,
        asset.exchangeOrSource,
        asset.category,
        asset.currencyCode,
        metalUnit
    ) {
        buildList {
            add(asset.symbol)
            if (!asset.countryName.isNullOrBlank()) {
                add("${asset.countryName} (${asset.exchangeCode ?: asset.exchangeOrSource})")
            } else {
                add(asset.exchangeOrSource)
            }
            if (asset.category == MarketCategory.GOLD || asset.category == MarketCategory.SILVER) {
                add("per ${metalUnit.shortUnit}")
            } else if (asset.category != MarketCategory.FOREX) {
                add(asset.currencyCode)
            }
        }.joinToString(" • ")
    }

    val effectiveSpark = remember(asset.sparkline, asset.recentCandles) {
        if (asset.sparkline.size >= 2) asset.sparkline
        else asset.recentCandles.map { it.close }
    }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("market_card_${asset.id}"),
        onClick = onClick,
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompanyLogoBadge(asset = asset, size = 42.dp)

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = asset.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitleParts,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onToggleWatchlist,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("star_btn_${asset.id}")
            ) {
                Icon(
                    imageVector = OmniIcons.watchlist(selected = isWatchlisted),
                    contentDescription = if (isWatchlisted) {
                        stringResource(R.string.cd_remove_watchlist)
                    } else {
                        stringResource(R.string.cd_add_watchlist)
                    },
                    tint = if (isWatchlisted) AccentGold else palette.secondaryText
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DataStatusBadge(status = asset.dataStatus)
                if (asset.isIndex) {
                    SmallMetaPill(label = "INDEX", color = palette.primaryAccent)
                } else if (displayResult.isConverted) {
                    SmallMetaPill(label = "≈ ${displayResult.currencyCode}", color = palette.warning)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (chartStyle == MarketChartStyle.PRO && asset.recentCandles.size >= 3) {
                    MiniCandlestickPreview(
                        candles = asset.recentCandles,
                        positiveColor = chartColors.bullish,
                        negativeColor = chartColors.bearish,
                        modifier = Modifier
                            .width(48.dp)
                            .height(24.dp)
                    )
                } else if (effectiveSpark.size >= 2) {
                    MiniSparkline(
                        values = effectiveSpark,
                        lineColor = if ((asset.changePercent ?: 0.0) >= 0.0) chartColors.bullish else chartColors.bearish,
                        modifier = Modifier
                            .width(48.dp)
                            .height(24.dp)
                    )
                }
                Text(
                    text = formattedPrice,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.primaryText,
                    maxLines = 1,
                    softWrap = false
                )
                PercentageChangeIndicator(changePercent = asset.changePercent)
            }
        }
    }
}

@Composable
fun SmallMetaPill(label: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.75.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun MiniCandlestickPreview(
    candles: List<OhlcCandle>,
    positiveColor: Color,
    negativeColor: Color,
    modifier: Modifier = Modifier
) {
    val sample = remember(candles) { if (candles.size > 14) candles.takeLast(14) else candles }
    Spacer(
        modifier = modifier.drawWithCache {
            if (sample.size < 2) {
                onDrawBehind { }
            } else {
                val minLow = sample.minOf { it.low }
                val maxHigh = sample.maxOf { it.high }
                val span = (maxHigh - minLow).takeIf { it > 0.0 } ?: 1.0
                val slot = size.width / sample.size
                val bodyW = (slot * 0.62f).coerceIn(2f, 6f)
                val wickW = (bodyW * 0.3f).coerceAtLeast(1f)
                val usableH = size.height * 0.84f
                val topPad = size.height * 0.08f

                fun toY(v: Double): Float {
                    val norm = ((v - minLow) / span).toFloat().coerceIn(0f, 1f)
                    return topPad + usableH * (1f - norm)
                }

                onDrawBehind {
                    sample.forEachIndexed { idx, c ->
                        val color = if (c.close >= c.open) positiveColor else negativeColor
                        val cx = idx * slot + slot * 0.5f
                        drawLine(
                            color = color,
                            start = Offset(cx, toY(c.high)),
                            end = Offset(cx, toY(c.low)),
                            strokeWidth = wickW,
                            cap = StrokeCap.Round
                        )
                        val oY = toY(c.open)
                        val cY = toY(c.close)
                        val top = min(oY, cY)
                        val h = (max(oY, cY) - top).coerceAtLeast(1.5f)
                        drawRect(
                            color = color,
                            topLeft = Offset(cx - bodyW * 0.5f, top),
                            size = Size(bodyW, h)
                        )
                    }
                }
            }
        }
    )
}

@Composable
fun MiniSparkline(
    values: List<Double>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    Spacer(
        modifier = modifier.drawWithCache {
            if (values.size < 2) {
                onDrawBehind { }
            } else {
                val min = values.minOrNull() ?: 0.0
                val max = values.maxOrNull() ?: 0.0
                val span = (max - min).takeIf { it > 0.0 } ?: 1.0
                val points = values.mapIndexed { index, value ->
                    val x = (index.toFloat() / (values.size - 1)) * size.width
                    val normY = ((value - min) / span).toFloat()
                    val y = size.height - (normY * size.height * 0.78f + size.height * 0.11f)
                    Offset(x, y)
                }
                val linePath = Path().apply {
                    points.forEachIndexed { index, pt ->
                        if (index == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                    }
                }
                val areaPath = Path().apply {
                    addPath(linePath)
                    lineTo(points.last().x, size.height)
                    lineTo(points.first().x, size.height)
                    close()
                }
                val fillBrush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
                )
                val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                onDrawBehind {
                    drawPath(path = areaPath, brush = fillBrush)
                    drawPath(path = linePath, color = lineColor, style = stroke)
                }
            }
        }
    )
}

@Composable
fun BiDirectionalSparkBars(
    values: List<Double>,
    positiveColor: Color,
    negativeColor: Color,
    modifier: Modifier = Modifier
) {
    Spacer(
        modifier = modifier.drawWithCache {
            if (values.size < 2) {
                onDrawBehind { }
            } else {
                val deltas = (1 until values.size).map { idx -> values[idx] - values[idx - 1] }
                val sample = if (deltas.size > 14) deltas.takeLast(14) else deltas
                val maxAbs = sample.maxOfOrNull { kotlin.math.abs(it) }?.takeIf { it > 0.0 } ?: 1.0
                val count = sample.size.coerceAtLeast(1)
                val barSlot = size.width / count
                val barWidth = (barSlot * 0.54f).coerceAtLeast(2f)
                val midY = size.height * 0.5f
                val corner = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)
                onDrawBehind {
                    sample.forEachIndexed { idx, delta ->
                        val ratio = (kotlin.math.abs(delta) / maxAbs).toFloat().coerceIn(0.15f, 1f)
                        val barH = (size.height * 0.44f) * ratio
                        val x = idx * barSlot + (barSlot - barWidth) * 0.5f
                        val isPos = delta >= 0.0
                        val y = if (isPos) midY - barH else midY
                        drawRoundRect(
                            color = if (isPos) positiveColor else negativeColor,
                            topLeft = Offset(x, y),
                            size = Size(barWidth, barH),
                            cornerRadius = corner
                        )
                    }
                }
            }
        }
    )
}

@Composable
fun WatchlistItem(
    asset: MarketAsset,
    preferredCurrency: DisplayCurrency,
    fxRatesFromUsd: Map<String, Double>,
    convertToPreferredCurrency: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current
    val catColor = categoryAccentColor(asset.category)
    val formattedPrice = remember(
        asset.currentPrice,
        asset.currencyCode,
        asset.category,
        convertToPreferredCurrency,
        preferredCurrency,
        fxRatesFromUsd
    ) {
        val displayResult = MarketFormatters.resolveDisplayPrice(
            rawPrice = asset.currentPrice,
            nativeCurrencyCode = asset.currencyCode,
            convertToPreferred = convertToPreferredCurrency,
            preferredCurrency = preferredCurrency,
            fxRatesFromUsd = fxRatesFromUsd,
            isForexPair = asset.category == MarketCategory.FOREX
        )
        MarketFormatters.formatPrice(
            price = displayResult.price,
            currencyCode = displayResult.currencyCode,
            isForexPair = asset.category == MarketCategory.FOREX
        )
    }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("watchlist_item_${asset.id}"),
        onClick = onClick,
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompanyLogoBadge(asset = asset, size = 38.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = asset.symbol,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${asset.name} • ${asset.countryName ?: asset.category.shortLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onMoveUp,
                enabled = canMoveUp,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.ArrowUpward,
                    contentDescription = stringResource(R.string.cd_move_up),
                    tint = if (canMoveUp) palette.primaryText else palette.secondaryText.copy(alpha = 0.3f)
                )
            }
            IconButton(
                onClick = onMoveDown,
                enabled = canMoveDown,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.ArrowDownward,
                    contentDescription = stringResource(R.string.cd_move_down),
                    tint = if (canMoveDown) palette.primaryText else palette.secondaryText.copy(alpha = 0.3f)
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("remove_watchlist_${asset.id}")
            ) {
                Icon(
                    imageVector = OmniIcons.watchlist(selected = true),
                    contentDescription = stringResource(R.string.cd_remove_watchlist),
                    tint = AccentGold
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DataStatusBadge(status = asset.dataStatus)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = formattedPrice,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.primaryText,
                    maxLines = 1,
                    softWrap = false
                )
                PercentageChangeIndicator(changePercent = asset.changePercent)
            }
        }
    }
}

@Composable
fun NewsArticleCard(
    article: NewsArticle,
    onOpenArticle: (NewsArticle) -> Unit,
    modifier: Modifier = Modifier,
    showThumbnails: Boolean = true,
    onToggleBookmark: ((String) -> Unit)? = null
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("news_card_${article.id}"),
        onClick = { onOpenArticle(article) },
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (article.isBreaking) {
                    SmallMetaPill(label = "BREAKING", color = palette.negative)
                }
                if (article.isVideo) {
                    val videoLabel = article.videoDurationLabel
                        ?.takeIf { it.isNotBlank() && !it.equals("VIDEO", ignoreCase = true) }
                        ?.let { "VIDEO · $it" } ?: "VIDEO"
                    SmallMetaPill(label = videoLabel, color = palette.violetAccent)
                }
                SmallMetaPill(label = article.category.label, color = palette.primaryAccent)
                if (!article.relatedTicker.isNullOrBlank()) {
                    SmallMetaPill(label = article.relatedTicker, color = palette.positive)
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (article.publishedAtEpochMs > 0L) {
                    MarketFormatters.formatRelativeTime(article.publishedAtEpochMs)
                } else {
                    "Recent"
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.secondaryText,
                maxLines = 1,
                softWrap = false
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryText,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = article.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showThumbnails && !article.imageUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.glassSurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = article.imageUrl,
                        contentDescription = article.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    if (article.isVideo) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.65f))
                                .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play video",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = article.sourceName,
                style = MaterialTheme.typography.labelMedium,
                color = palette.primaryAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onToggleBookmark != null) {
                    IconButton(
                        onClick = { onToggleBookmark(article.id) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .testTag("news_bookmark_${article.id}")
                    ) {
                        Icon(
                            imageVector = if (article.isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (article.isBookmarked) "Remove saved article" else "Save article",
                            tint = if (article.isBookmarked) AccentGold else palette.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                TextButton(
                    onClick = { onOpenArticle(article) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (article.isVideo) "Watch" else "Read",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primaryAccent
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = stringResource(R.string.cd_open_article),
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FeaturedNewsCarouselCard(
    article: NewsArticle,
    onOpenArticle: (NewsArticle) -> Unit,
    onToggleBookmark: (String) -> Unit,
    showThumbnail: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(
        modifier = modifier
            .width(280.dp)
            .testTag("featured_news_card_${article.id}"),
        onClick = { onOpenArticle(article) },
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        if (showThumbnail && !article.imageUrl.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.glassSurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = article.imageUrl,
                    contentDescription = article.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                if (article.isVideo) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play video briefing",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (article.isBreaking) {
                    SmallMetaPill(label = "BREAKING", color = palette.negative)
                }
                if (article.isVideo) {
                    SmallMetaPill(label = "VIDEO", color = palette.violetAccent)
                }
                if (!article.relatedTicker.isNullOrBlank()) {
                    SmallMetaPill(label = article.relatedTicker, color = palette.primaryAccent)
                } else if (!article.isVideo) {
                    SmallMetaPill(label = article.category.label, color = palette.violetAccent)
                }
            }
            IconButton(
                onClick = { onToggleBookmark(article.id) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(36.dp)
            ) {
                Icon(
                    imageVector = if (article.isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (article.isBookmarked) "Remove saved article" else "Save article",
                    tint = if (article.isBookmarked) AccentGold else palette.secondaryText,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = article.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = palette.primaryText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = article.sourceName,
                style = MaterialTheme.typography.labelSmall,
                color = palette.primaryAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (article.publishedAtEpochMs > 0L) {
                    MarketFormatters.formatRelativeTime(article.publishedAtEpochMs)
                } else {
                    "Recent"
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.secondaryText
            )
        }
    }
}

@Composable
fun VideoNewsCard(
    article: NewsArticle,
    onOpenArticle: (NewsArticle) -> Unit,
    modifier: Modifier = Modifier,
    showThumbnails: Boolean = true,
    onToggleBookmark: ((String) -> Unit)? = null
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("news_card_${article.id}"),
        onClick = { onOpenArticle(article) },
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            palette.violetAccent.copy(alpha = 0.25f),
                            palette.glassSurfaceElevated
                        )
                    )
                )
        ) {
            if (showThumbnails && !article.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = article.imageUrl,
                    contentDescription = article.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.12f),
                                Color.Black.copy(alpha = 0.70f)
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (article.isBreaking) {
                    SmallMetaPill(label = "BREAKING", color = palette.negative)
                }
                SmallMetaPill(label = article.sourceName, color = palette.violetAccent)
            }
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play video",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                Text(
                    text = article.videoDurationLabel?.takeIf { it.isNotBlank() } ?: "VIDEO",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = article.title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.primaryText,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (!article.relatedTicker.isNullOrBlank()) {
                    SmallMetaPill(label = article.relatedTicker, color = palette.positive)
                }
                Text(
                    text = if (article.publishedAtEpochMs > 0L) {
                        MarketFormatters.formatRelativeTime(article.publishedAtEpochMs)
                    } else {
                        "Recent"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondaryText,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onToggleBookmark != null) {
                    IconButton(
                        onClick = { onToggleBookmark(article.id) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .testTag("news_bookmark_${article.id}")
                    ) {
                        Icon(
                            imageVector = if (article.isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (article.isBookmarked) "Remove saved article" else "Save article",
                            tint = if (article.isBookmarked) AccentGold else palette.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                TextButton(
                    onClick = { onOpenArticle(article) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "Watch",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.primaryAccent
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = stringResource(R.string.cd_open_article),
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
