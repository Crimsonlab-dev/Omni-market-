package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.omnimarket.domain.model.AppThemeMode
import com.example.omnimarket.domain.model.ChartColorPreset
import com.example.omnimarket.domain.model.UiFontScale

@Immutable
data class OmniMarketPalette(
    val isDark: Boolean,
    val isAmoled: Boolean = false,
    val background: Color,
    val secondaryBackground: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassBorder: Color,
    val subtleBorder: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val violetAccent: Color,
    val limeAccent: Color,
    val positive: Color,
    val negative: Color,
    val warning: Color,
    val primaryText: Color,
    val secondaryText: Color
)

@Immutable
data class OmniChartColors(
    val bullish: Color,
    val bearish: Color
)

fun resolveChartColors(preset: ChartColorPreset, isDark: Boolean): OmniChartColors = when (preset) {
    ChartColorPreset.EMERALD_CLASSIC -> OmniChartColors(
        bullish = if (isDark) ChartEmeraldUp else OmniLightPositive,
        bearish = if (isDark) ChartEmeraldDown else OmniLightNegative
    )
    ChartColorPreset.PRO_TRADING -> OmniChartColors(
        bullish = if (isDark) ChartProTradingUp else Color(0xFF047857),
        bearish = if (isDark) ChartProTradingDown else Color(0xFFBE123C)
    )
    ChartColorPreset.HIGH_CONTRAST -> OmniChartColors(
        bullish = if (isDark) ChartHighContrastUp else Color(0xFF008A3E),
        bearish = if (isDark) ChartHighContrastDown else Color(0xFFD90429)
    )
}

val LocalOmniChartColors = staticCompositionLocalOf {
    OmniChartColors(ChartEmeraldUp, ChartEmeraldDown)
}

val DarkOmniPalette = OmniMarketPalette(
    isDark = true,
    isAmoled = false,
    background = OmniDarkBackground,
    secondaryBackground = OmniDarkSecondaryBackground,
    glassSurface = OmniDarkGlassSurface,
    glassSurfaceElevated = OmniDarkGlassSurfaceElevated,
    glassBorder = OmniDarkGlassBorder,
    subtleBorder = OmniDarkSubtleBorder,
    primaryAccent = OmniDarkPrimaryAccent,
    secondaryAccent = OmniDarkSecondaryAccent,
    violetAccent = OmniDarkVioletAccent,
    limeAccent = OmniDarkLimeAccent,
    positive = OmniDarkPositive,
    negative = OmniDarkNegative,
    warning = OmniDarkWarning,
    primaryText = OmniDarkPrimaryText,
    secondaryText = OmniDarkSecondaryText
)

val AmoledOmniPalette = DarkOmniPalette.copy(
    isAmoled = true,
    background = OmniAmoledBackground,
    secondaryBackground = OmniAmoledSecondaryBackground,
    glassSurface = OmniAmoledGlassSurface,
    glassSurfaceElevated = OmniAmoledGlassSurfaceElevated,
    subtleBorder = OmniAmoledSubtleBorder
)

val LightOmniPalette = OmniMarketPalette(
    isDark = false,
    isAmoled = false,
    background = OmniLightBackground,
    secondaryBackground = OmniLightSecondaryBackground,
    glassSurface = OmniLightGlassSurface,
    glassSurfaceElevated = Color(0xFAFFFFFF),
    glassBorder = OmniLightGlassBorder,
    subtleBorder = OmniLightSubtleBorder,
    primaryAccent = OmniLightPrimaryAccent,
    secondaryAccent = OmniLightSecondaryAccent,
    violetAccent = OmniLightVioletAccent,
    limeAccent = OmniLightLimeAccent,
    positive = OmniLightPositive,
    negative = OmniLightNegative,
    warning = OmniLightWarning,
    primaryText = OmniLightPrimaryText,
    secondaryText = OmniLightSecondaryText
)

val LocalOmniMarketPalette = staticCompositionLocalOf { DarkOmniPalette }

private val DarkColorScheme = darkColorScheme(
    primary = OmniDarkPrimaryAccent,
    onPrimary = Color(0xFF05070A),
    primaryContainer = Color(0xFF102A1C),
    onPrimaryContainer = OmniDarkPrimaryAccent,
    secondary = OmniDarkVioletAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF21163A),
    onSecondaryContainer = Color(0xFFDCD0FF),
    tertiary = OmniDarkCyanGlow,
    onTertiary = Color(0xFF05070A),
    background = OmniDarkBackground,
    onBackground = OmniDarkPrimaryText,
    surface = OmniDarkSecondaryBackground,
    onSurface = OmniDarkPrimaryText,
    surfaceVariant = Color(0xFF161B24),
    onSurfaceVariant = OmniDarkSecondaryText,
    outline = OmniDarkSubtleBorder,
    error = OmniDarkNegative,
    onError = Color.White
)

private val AmoledColorScheme = DarkColorScheme.copy(
    background = OmniAmoledBackground,
    surface = OmniAmoledSecondaryBackground,
    surfaceVariant = OmniAmoledGlassSurfaceElevated,
    outline = OmniAmoledSubtleBorder
)

private val LightColorScheme = lightColorScheme(
    primary = OmniLightPrimaryAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = OmniLightPrimaryAccent,
    secondary = OmniLightVioletAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = OmniLightVioletAccent,
    tertiary = Color(0xFF2563EB),
    onTertiary = Color.White,
    background = OmniLightBackground,
    onBackground = OmniLightPrimaryText,
    surface = Color.White,
    onSurface = OmniLightPrimaryText,
    surfaceVariant = OmniLightSecondaryBackground,
    onSurfaceVariant = OmniLightSecondaryText,
    outline = OmniLightSubtleBorder,
    error = OmniLightNegative,
    onError = Color.White
)

private val OmniMarketShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun OmniMarketTheme(
    darkTheme: Boolean = true,
    themeMode: AppThemeMode = AppThemeMode.DARK,
    fontScale: UiFontScale = UiFontScale.MEDIUM,
    chartColorPreset: ChartColorPreset = ChartColorPreset.EMERALD_CLASSIC,
    content: @Composable () -> Unit
) {
    val palette = when {
        !darkTheme -> LightOmniPalette
        themeMode == AppThemeMode.AMOLED -> AmoledOmniPalette
        else -> DarkOmniPalette
    }
    val colorScheme = when {
        !darkTheme -> LightColorScheme
        themeMode == AppThemeMode.AMOLED -> AmoledColorScheme
        else -> DarkColorScheme
    }
    val typography = remember(fontScale) { scaledOmniTypography(fontScale.multiplier) }
    val chartColors = remember(chartColorPreset, darkTheme) {
        resolveChartColors(chartColorPreset, darkTheme)
    }

    CompositionLocalProvider(
        LocalOmniMarketPalette provides palette,
        LocalOmniChartColors provides chartColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = OmniMarketShapes,
            content = content
        )
    }
}
