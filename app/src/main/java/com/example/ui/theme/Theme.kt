package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class TradingColors(
    val gain: Color,
    val gainContainer: Color,
    val loss: Color,
    val lossContainer: Color,
    val accent: Color,
    val accentContainer: Color,
    val simBadge: Color,
    val simBadgeContainer: Color,
    val cardBorder: Color,
    val chartGrid: Color,
    val textTertiary: Color,
    val surfaceHigh: Color,
    val isDark: Boolean
)

private val DarkTradingColors = TradingColors(
    gain = EmeraldGain,
    gainContainer = EmeraldContainerDark,
    loss = CrimsonLoss,
    lossContainer = CrimsonContainerDark,
    accent = CobaltAccent,
    accentContainer = CobaltContainerDark,
    simBadge = AmberSim,
    simBadgeContainer = AmberContainerDark,
    cardBorder = DarkOutline,
    chartGrid = Color(0xFF1D2638),
    textTertiary = DarkTextTertiary,
    surfaceHigh = SlateSurfaceHigh,
    isDark = true
)

private val LightTradingColors = TradingColors(
    gain = EmeraldGainDark,
    gainContainer = EmeraldContainerLight,
    loss = CrimsonLossDark,
    lossContainer = CrimsonContainerLight,
    accent = CobaltAccentDark,
    accentContainer = CobaltContainerLight,
    simBadge = AmberSimDark,
    simBadgeContainer = AmberContainerLight,
    cardBorder = LightOutline,
    chartGrid = Color(0xFFE1E7F0),
    textTertiary = LightTextTertiary,
    surfaceHigh = PaperSurfaceHigh,
    isDark = false
)

val LocalTradingColors = staticCompositionLocalOf { DarkTradingColors }

private val TradeLabDarkScheme = darkColorScheme(
    primary = EmeraldGain,
    onPrimary = Color(0xFF03211A),
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = EmeraldGain,
    secondary = CobaltAccent,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = CobaltContainerDark,
    onSecondaryContainer = CobaltAccent,
    tertiary = AmberSim,
    onTertiary = Color(0xFF281900),
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = AmberSim,
    error = CrimsonLoss,
    onError = Color(0xFF2D060E),
    errorContainer = CrimsonContainerDark,
    onErrorContainer = CrimsonLoss,
    background = ObsidianBg,
    onBackground = DarkTextPrimary,
    surface = SlateSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = SlateSurfaceHigh,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurfaceHigh,
    surfaceContainerHigh = SlateSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineSubtle
)

private val TradeLabLightScheme = lightColorScheme(
    primary = EmeraldGainDark,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = EmeraldGainDark,
    secondary = CobaltAccentDark,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = CobaltContainerLight,
    onSecondaryContainer = CobaltAccentDark,
    tertiary = AmberSimDark,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = AmberSimDark,
    error = CrimsonLossDark,
    onError = Color(0xFFFFFFFF),
    errorContainer = CrimsonContainerLight,
    onErrorContainer = CrimsonLossDark,
    background = PaperBg,
    onBackground = LightTextPrimary,
    surface = PaperSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = PaperSurfaceHigh,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = PaperBg,
    surfaceContainer = PaperSurfaceHigh,
    surfaceContainerHigh = PaperSurfaceHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineSubtle
)

private val TradeLabShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

object TradeLabThemeTokens {
    val tradingColors: TradingColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTradingColors.current
}

@Composable
fun TradeLabTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) TradeLabDarkScheme else TradeLabLightScheme
    val tradingColors = if (darkTheme) DarkTradingColors else LightTradingColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalTradingColors provides tradingColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TradeLabTypography,
            shapes = TradeLabShapes,
            content = content
        )
    }
}
