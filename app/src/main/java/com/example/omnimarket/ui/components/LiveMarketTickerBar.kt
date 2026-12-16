package com.example.omnimarket.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.domain.model.DisplayCurrency
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.TickerSpeed
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOmniChartColors
import com.example.ui.theme.LocalOmniMarketPalette
import kotlinx.coroutines.isActive

@Composable
fun LiveMarketTickerBar(
    assets: List<MarketAsset>,
    preferredCurrency: DisplayCurrency,
    fxRatesFromUsd: Map<String, Double>,
    convertToPreferredCurrency: Boolean,
    tickerSpeed: TickerSpeed,
    showPrice: Boolean,
    showPercent: Boolean,
    selectedCategories: Set<MarketCategory>,
    reduceAnimations: Boolean,
    onOpenAsset: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tickerItems = remember(assets, selectedCategories) {
        val filtered = assets.filter {
            it.category in selectedCategories && it.currentPrice > 0.0
        }.ifEmpty {
            assets.filter { it.currentPrice > 0.0 }
        }
        val prioritized = (
            filtered.filter { it.isIndex } +
                filtered.filter { it.category == MarketCategory.CRYPTO && it.isPopular } +
                filtered.filter { it.category == MarketCategory.GOLD || it.category == MarketCategory.SILVER } +
                filtered.filter { it.category == MarketCategory.FOREX } +
                filtered.filter { it.isPopular || it.isMostActive } +
                filtered
            ).distinctBy { it.id }.take(18)
        prioritized
    }

    if (tickerItems.isEmpty()) return

    val palette = LocalOmniMarketPalette.current
    val chartColors = LocalOmniChartColors.current
    val scrollState = rememberScrollState()
    var userTouching by remember { mutableStateOf(false) }

    val repeatList = remember(tickerItems, reduceAnimations) {
        if (reduceAnimations) tickerItems else tickerItems + tickerItems
    }

    LaunchedEffect(tickerItems, tickerSpeed, reduceAnimations, userTouching) {
        if (reduceAnimations || tickerItems.size < 2 || userTouching) return@LaunchedEffect
        val speedPxPerSec = when (tickerSpeed) {
            TickerSpeed.SLOW -> 38f
            TickerSpeed.NORMAL -> 64f
            TickerSpeed.FAST -> 98f
        }
        var lastNanos = 0L
        var carry = 0f
        while (isActive && !userTouching) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    carry += speedPxPerSec * dtSec
                    val step = carry.toInt()
                    if (step >= 1) {
                        carry -= step
                        val maxScroll = scrollState.maxValue
                        if (maxScroll > 0) {
                            val halfPoint = maxScroll / 2
                            val next = scrollState.value + step
                            if (halfPoint > 0 && next >= halfPoint) {
                                scrollState.dispatchRawDelta((next - halfPoint - scrollState.value).toFloat())
                            } else {
                                scrollState.dispatchRawDelta(step.toFloat())
                            }
                        }
                    }
                }
                lastNanos = frameNanos
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_market_ticker"),
        shape = RoundedCornerShape(14.dp),
        color = if (palette.isDark) palette.glassSurfaceElevated else palette.glassSurface,
        border = BorderStroke(0.8.dp, palette.subtleBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        userTouching = true
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.none { it.pressed }) break
                        }
                        userTouching = false
                    }
                }
                .horizontalScroll(scrollState)
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            repeatList.forEachIndexed { idx, asset ->
                val displayPrice = remember(
                    asset.id,
                    asset.currentPrice,
                    asset.currencyCode,
                    preferredCurrency,
                    convertToPreferredCurrency,
                    fxRatesFromUsd
                ) {
                    val resolved = MarketFormatters.resolveDisplayPrice(
                        rawPrice = asset.currentPrice,
                        nativeCurrencyCode = asset.currencyCode,
                        convertToPreferred = convertToPreferredCurrency,
                        preferredCurrency = preferredCurrency,
                        fxRatesFromUsd = fxRatesFromUsd,
                        isForexPair = asset.category == MarketCategory.FOREX
                    )
                    MarketFormatters.formatPrice(
                        price = resolved.price,
                        currencyCode = resolved.currencyCode,
                        isForexPair = asset.category == MarketCategory.FOREX
                    )
                }
                val isPositive = (asset.changePercent ?: 0.0) >= 0.0
                val deltaColor = when {
                    asset.changePercent == null -> palette.secondaryText
                    isPositive -> chartColors.bullish
                    else -> chartColors.bearish
                }
                val statusDotColor = when (asset.dataStatus) {
                    MarketDataStatus.LIVE -> chartColors.bullish
                    MarketDataStatus.DELAYED -> palette.warning
                    else -> palette.secondaryText
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenAsset(asset.id) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .let { mod ->
                            if (idx < tickerItems.size) mod.testTag("ticker_item_${asset.id}") else mod
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(statusDotColor)
                    )
                    Text(
                        text = asset.symbol.removePrefix("^"),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = palette.primaryText,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (showPrice) {
                        Text(
                            text = displayPrice,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.secondaryText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (showPercent) {
                        Text(
                            text = MarketFormatters.formatPercentChange(asset.changePercent),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = deltaColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (idx < repeatList.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(14.dp)
                            .background(palette.subtleBorder.copy(alpha = 0.7f))
                    )
                }
            }
        }
    }
}
