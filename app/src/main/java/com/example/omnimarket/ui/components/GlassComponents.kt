package com.example.omnimarket.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.MarketSessionStatus
import com.example.ui.theme.AccentCrypto
import com.example.ui.theme.AccentForex
import com.example.ui.theme.AccentGold
import com.example.ui.theme.AccentSilver
import com.example.ui.theme.AccentStocks
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOmniMarketPalette

@Composable
fun OmniMarketBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    val baseBrush = remember(palette.isDark, palette.isAmoled, palette.background, palette.secondaryBackground) {
        when {
            palette.isDark && palette.isAmoled -> Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF000000),
                    Color(0xFF050A17),
                    Color(0xFF000000)
                )
            )
            palette.isDark -> Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF03050B),
                    Color(0xFF091224),
                    Color(0xFF04060C)
                )
            )
            else -> Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFF5F8FC),
                    Color(0xFFEAF0F9),
                    Color(0xFFF4F7FB)
                )
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBrush)
            .drawWithCache {
                val topGlowCenter = Offset(size.width * 0.85f, size.height * 0.06f)
                val topGlowRadius = size.width * 0.78f
                val topGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        palette.violetAccent.copy(alpha = if (palette.isDark) 0.14f else 0.07f),
                        Color.Transparent
                    ),
                    center = topGlowCenter,
                    radius = topGlowRadius
                )
                val lowerGlowCenter = Offset(size.width * 0.15f, size.height * 0.88f)
                val lowerGlowRadius = size.width * 0.72f
                val lowerGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        palette.positive.copy(alpha = if (palette.isDark) 0.08f else 0.04f),
                        Color.Transparent
                    ),
                    center = lowerGlowCenter,
                    radius = lowerGlowRadius
                )

                onDrawBehind {
                    drawCircle(brush = topGlowBrush, center = topGlowCenter, radius = topGlowRadius)
                    drawCircle(brush = lowerGlowBrush, center = lowerGlowCenter, radius = lowerGlowRadius)
                }
            }
    ) {
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadius: Dp = 22.dp,
    highlighted: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }

    val borderBrush = remember(
        highlighted,
        palette.isDark,
        palette.violetAccent,
        palette.glassBorder,
        palette.subtleBorder
    ) {
        if (highlighted) {
            Brush.linearGradient(
                colors = listOf(
                    palette.violetAccent.copy(alpha = 0.65f),
                    palette.primaryAccent.copy(alpha = 0.28f),
                    palette.subtleBorder
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    if (palette.isDark) Color(0xFF28334A) else palette.glassBorder,
                    if (palette.isDark) Color(0xFF182032) else palette.subtleBorder
                )
            )
        }
    }

    val surfaceBrush = remember(
        highlighted,
        palette.isDark,
        palette.isAmoled,
        palette.glassSurface,
        palette.glassSurfaceElevated
    ) {
        if (palette.isDark) {
            if (palette.isAmoled) {
                Brush.verticalGradient(
                    colors = listOf(
                        if (highlighted) Color(0xFF121829) else Color(0xFF0A0E17),
                        if (highlighted) Color(0xFF090D16) else Color(0xFF06080E)
                    )
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(
                        if (highlighted) Color(0xFF161F33) else Color(0xFF101727),
                        if (highlighted) Color(0xFF0C1220) else Color(0xFF0A0E19)
                    )
                )
            }
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    if (highlighted) palette.glassSurfaceElevated else palette.glassSurface,
                    Color(0xF0F8FAFC)
                )
            )
        }
    }

    val cardInteractionSource = if (onClick != null) {
        remember { MutableInteractionSource() }
    } else {
        null
    }

    val interactiveModifier = if (cardInteractionSource != null) {
        val isPressed by cardInteractionSource.collectIsPressedAsState()
        val pressScale by animateFloatAsState(
            targetValue = if (isPressed) 0.985f else 1f,
            animationSpec = tween(durationMillis = 100),
            label = "glassCardScale"
        )
        modifier.graphicsLayer {
            if (pressScale != 1f) {
                scaleX = pressScale
                scaleY = pressScale
            }
        }
    } else {
        modifier
    }

    val baseModifier = interactiveModifier
        .let { mod ->
            if (highlighted) {
                mod.shadow(
                    elevation = if (palette.isDark) 8.dp else 4.dp,
                    shape = shape,
                    ambientColor = palette.primaryAccent.copy(alpha = 0.16f),
                    spotColor = Color.Black.copy(alpha = 0.30f)
                )
            } else {
                mod
            }
        }
        .clip(shape)
        .background(surfaceBrush, shape)
        .drawWithCache {
            val sheenAlpha = when {
                palette.isDark && highlighted -> 0.14f
                palette.isDark -> 0.06f
                else -> 0.65f
            }
            val sheenBrush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = sheenAlpha),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.14f, 0f),
                radius = size.width * 0.75f
            )
            val cr = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
            onDrawBehind {
                drawRoundRect(brush = sheenBrush, cornerRadius = cr)
            }
        }
        .border(width = 0.9.dp, brush = borderBrush, shape = shape)
        .let { mod ->
            if (onClick != null && cardInteractionSource != null) {
                mod.clickable(
                    interactionSource = cardInteractionSource,
                    indication = LocalIndication.current,
                    onClick = onClick
                )
            } else {
                mod
            }
        }
        .padding(contentPadding)

    Column(modifier = baseModifier, content = content)
}

@Composable
fun CircularGlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalOmniMarketPalette.current.primaryText,
    highlighted: Boolean = false
) {
    val palette = LocalOmniMarketPalette.current
    Surface(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(44.dp),
        shape = CircleShape,
        color = if (highlighted) {
            palette.primaryAccent.copy(alpha = 0.16f)
        } else if (palette.isDark) {
            Color(0xFF151C23)
        } else {
            palette.glassSurface
        },
        border = BorderStroke(
            width = 0.9.dp,
            color = if (highlighted) palette.primaryAccent.copy(alpha = 0.55f) else palette.subtleBorder
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun OmniPrimaryGradientButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true
) {
    val palette = LocalOmniMarketPalette.current
    val gradientBrush = remember(palette.primaryAccent, palette.secondaryAccent) {
        Brush.horizontalGradient(
            colors = listOf(palette.primaryAccent, palette.secondaryAccent)
        )
    }
    val onAccentColor = if (palette.isDark) Color(0xFF0A0E12) else Color.White
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                brush = gradientBrush,
                alpha = if (enabled) 1f else 0.45f
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = onAccentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = onAccentColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun SkeletonMarketCard(modifier: Modifier = Modifier) {
    val palette = LocalOmniMarketPalette.current
    val alpha = 0.28f
    val shimmerColor = palette.secondaryText.copy(alpha = alpha)

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(shimmerColor)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerColor)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.38f)
                        .height(11.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerColor.copy(alpha = alpha * 0.7f))
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(50))
                    .background(shimmerColor)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .width(74.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerColor)
                )
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(shimmerColor)
                )
            }
        }
    }
}

@Composable
fun SkeletonOverviewRow(modifier: Modifier = Modifier) {
    val palette = LocalOmniMarketPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        repeat(2) {
            GlassCard(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(70.dp)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.secondaryText.copy(alpha = 0.22f))
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .width(100.dp)
                        .height(20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.secondaryText.copy(alpha = 0.30f))
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .width(58.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.secondaryText.copy(alpha = 0.22f))
                )
            }
        }
    }
}

@Composable
fun DataStatusBadge(
    status: MarketDataStatus,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current
    val badgeColor = when (status) {
        MarketDataStatus.LIVE -> palette.positive
        MarketDataStatus.DELAYED -> palette.primaryAccent
        MarketDataStatus.CACHED -> palette.warning
        MarketDataStatus.DEMO -> palette.negative
        MarketDataStatus.UNAVAILABLE -> palette.secondaryText
    }
    Surface(
        modifier = modifier,
        color = badgeColor.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.75.dp, badgeColor.copy(alpha = 0.38f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(badgeColor)
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                color = badgeColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
fun MarketSessionBadge(
    sessionStatus: MarketSessionStatus,
    delayMinutes: Int? = null,
    modifier: Modifier = Modifier
) {
    if (sessionStatus == MarketSessionStatus.UNKNOWN) return
    val palette = LocalOmniMarketPalette.current
    val badgeColor = when (sessionStatus) {
        MarketSessionStatus.OPEN, MarketSessionStatus.LIVE_24_7 -> palette.positive
        MarketSessionStatus.PRE_MARKET, MarketSessionStatus.AFTER_HOURS -> palette.violetAccent
        MarketSessionStatus.CLOSED -> palette.secondaryText
        MarketSessionStatus.UNKNOWN -> palette.secondaryText
    }
    val labelText = buildString {
        append(sessionStatus.label)
        if (delayMinutes != null && delayMinutes > 0 && sessionStatus == MarketSessionStatus.OPEN) {
            append(" · ${delayMinutes}m")
        }
    }
    Surface(
        modifier = modifier,
        color = badgeColor.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.75.dp, badgeColor.copy(alpha = 0.36f))
    ) {
        Text(
            text = labelText,
            style = MaterialTheme.typography.labelSmall,
            color = badgeColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun PercentageChangeIndicator(
    changePercent: Double?,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current
    val isPositive = (changePercent ?: 0.0) > 0.004
    val isNegative = (changePercent ?: 0.0) < -0.004
    val tint = when {
        changePercent == null -> palette.secondaryText
        isPositive -> palette.positive
        isNegative -> palette.negative
        else -> palette.secondaryText
    }
    val icon = when {
        changePercent == null -> Icons.AutoMirrored.Filled.TrendingFlat
        isPositive -> Icons.AutoMirrored.Filled.TrendingUp
        isNegative -> Icons.AutoMirrored.Filled.TrendingDown
        else -> Icons.AutoMirrored.Filled.TrendingFlat
    }

    Surface(
        modifier = modifier,
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.75.dp, tint.copy(alpha = 0.32f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = MarketFormatters.formatPercentChange(changePercent),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = tint,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
fun AssetSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String = "asset_search_input",
    onSubmit: (() -> Unit)? = null
) {
    val palette = LocalOmniMarketPalette.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        placeholder = {
            Text(
                text = placeholder,
                color = palette.secondaryText,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = OmniIcons.search(),
                contentDescription = stringResource(R.string.cd_search),
                tint = palette.primaryAccent,
                modifier = Modifier.size(20.dp)
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear search",
                        tint = palette.secondaryText
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmit?.invoke() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = if (palette.isDark) Color(0xFF141B22) else palette.glassSurface,
            unfocusedContainerColor = if (palette.isDark) Color(0xFF11171D) else palette.glassSurface,
            focusedBorderColor = palette.primaryAccent.copy(alpha = 0.85f),
            unfocusedBorderColor = palette.subtleBorder,
            focusedTextColor = palette.primaryText,
            unfocusedTextColor = palette.primaryText,
            cursorColor = palette.primaryAccent
        )
    )
}

@Composable
fun CategorySelector(
    selectedCategory: MarketCategory?,
    onSelectCategory: (MarketCategory) -> Unit,
    modifier: Modifier = Modifier,
    includeAllOption: Boolean = false,
    onSelectAll: (() -> Unit)? = null
) {
    val palette = LocalOmniMarketPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (includeAllOption && onSelectAll != null) {
            GlassFilterChip(
                label = "All",
                selected = selectedCategory == null,
                accentColor = palette.violetAccent,
                onClick = onSelectAll,
                solidSelectedFill = true,
                testTag = "category_chip_all"
            )
        }
        MarketCategory.entries.forEach { category ->
            GlassFilterChip(
                label = category.shortLabel,
                selected = selectedCategory == category,
                accentColor = palette.violetAccent,
                onClick = { onSelectCategory(category) },
                solidSelectedFill = true,
                testTag = "category_chip_${category.name.lowercase()}"
            )
        }
    }
}

@Composable
fun GlassFilterChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "",
    solidSelectedFill: Boolean = false,
    leadingContent: (@Composable () -> Unit)? = null
) {
    val palette = LocalOmniMarketPalette.current
    val bgColor = when {
        selected && solidSelectedFill -> accentColor
        selected -> accentColor.copy(alpha = 0.22f)
        palette.isDark -> Color(0xFF0E1422)
        else -> palette.glassSurface
    }
    val borderColor = if (selected) accentColor.copy(alpha = 0.92f) else palette.subtleBorder
    val isDarkAccent = accentColor == palette.violetAccent || accentColor == AccentStocks
    val textColor = when {
        selected && solidSelectedFill -> if (isDarkAccent) Color.White else Color(0xFF05070A)
        selected -> palette.primaryText
        else -> palette.secondaryText
    }

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .let { if (testTag.isNotEmpty()) it.testTag(testTag) else it },
        color = bgColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.9.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingContent != null) {
                leadingContent()
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = textColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun LoadingState(
    message: String = "Fetching market telemetry...",
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    color = palette.primaryAccent,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText
                )
            }
        }
        SkeletonMarketCard()
        SkeletonMarketCard()
    }
}

@Composable
fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    isOffline: Boolean = false
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isOffline) Icons.Filled.CloudOff else Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = if (isOffline) palette.warning else palette.negative,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.primaryText
            )
            OutlinedButton(
                onClick = onRetry,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, palette.primaryAccent)
            ) {
                Icon(
                    imageVector = OmniIcons.refresh(),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Retry")
            }
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(palette.primaryAccent.copy(alpha = 0.14f))
                    .border(1.dp, palette.primaryAccent.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.primaryAccent,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.primaryText
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryText
            )
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = if (palette.isDark) Color(0xFF0A0E12) else Color.White
                    )
                ) {
                    Text(actionLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

fun categoryAccentColor(category: MarketCategory): Color = when (category) {
    MarketCategory.STOCKS -> AccentStocks
    MarketCategory.FOREX -> AccentForex
    MarketCategory.CRYPTO -> AccentCrypto
    MarketCategory.GOLD -> AccentGold
    MarketCategory.SILVER -> AccentSilver
}

fun categoryVectorIcon(category: MarketCategory, selected: Boolean = false): ImageVector = when (category) {
    MarketCategory.STOCKS -> OmniIcons.stocks(selected)
    MarketCategory.FOREX -> OmniIcons.forex(selected)
    MarketCategory.CRYPTO -> OmniIcons.crypto(selected)
    MarketCategory.GOLD -> OmniIcons.gold(selected)
    MarketCategory.SILVER -> OmniIcons.silver(selected)
}
