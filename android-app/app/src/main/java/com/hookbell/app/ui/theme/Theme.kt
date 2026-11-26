package com.hookbell.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Authentic Apple iOS System Colors
val IosBlueLight = Color(0xFF007AFF)
val IosBlueDark = Color(0xFF0A84FF)
val IosGreenLight = Color(0xFF34C759)
val IosGreenDark = Color(0xFF30D158)
val IosRedLight = Color(0xFFFF3B30)
val IosRedDark = Color(0xFFFF453A)
val IosOrangeLight = Color(0xFFFF9500)
val IosOrangeDark = Color(0xFFFF9F0A)
val IosIndigo = Color(0xFF5856D6)
val IosTeal = Color(0xFF30B0C7)
val IosPurple = Color(0xFFAF52DE)
val IosPink = Color(0xFFFF2D55)
val IosGray = Color(0xFF8E8E93)

// Semantic aliases kept for compatibility
val UrgentColor = IosRedLight
val HighColor = IosOrangeLight
val NormalColor = IosBlueLight
val LowColor = IosGray
val OnlineGreen = IosGreenLight

@Immutable
data class IosPalette(
    val isDark: Boolean,
    val groupedBackground: Color,
    val cardBackground: Color,
    val barBackground: Color,
    val fillBackground: Color,
    val segmentThumb: Color,
    val separator: Color,
    val label: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
    val blue: Color,
    val green: Color,
    val red: Color,
    val orange: Color,
    val gray: Color
)

private val LightIosPalette = IosPalette(
    isDark = false,
    groupedBackground = Color(0xFFF2F2F7),
    cardBackground = Color(0xFFFFFFFF),
    barBackground = Color(0xFFF9F9FB),
    fillBackground = Color(0xFFE5E5EA),
    segmentThumb = Color(0xFFFFFFFF),
    separator = Color(0xFFC6C6C8).copy(alpha = 0.55f),
    label = Color(0xFF000000),
    secondaryLabel = Color(0xFF3C3C43).copy(alpha = 0.60f),
    tertiaryLabel = Color(0xFF3C3C43).copy(alpha = 0.30f),
    blue = IosBlueLight,
    green = IosGreenLight,
    red = IosRedLight,
    orange = IosOrangeLight,
    gray = IosGray
)

private val DarkIosPalette = IosPalette(
    isDark = true,
    groupedBackground = Color(0xFF000000),
    cardBackground = Color(0xFF1C1C1E),
    barBackground = Color(0xFF161618),
    fillBackground = Color(0xFF2C2C2E),
    segmentThumb = Color(0xFF636366),
    separator = Color(0xFF38383A),
    label = Color(0xFFFFFFFF),
    secondaryLabel = Color(0xFFEBEBF5).copy(alpha = 0.60f),
    tertiaryLabel = Color(0xFFEBEBF5).copy(alpha = 0.30f),
    blue = IosBlueDark,
    green = IosGreenDark,
    red = IosRedDark,
    orange = IosOrangeDark,
    gray = Color(0xFF8E8E93)
)

val LocalIosColors = staticCompositionLocalOf { LightIosPalette }

val IosColors: IosPalette
    @Composable get() = LocalIosColors.current

private val DarkMaterialColors = darkColorScheme(
    primary = IosBlueDark,
    onPrimary = Color.White,
    secondary = Color(0xFF8E8E93),
    background = Color(0xFF000000),
    surface = Color(0xFF1C1C1E),
    surfaceVariant = Color(0xFF2C2C2E),
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFFAEAEB2),
    outlineVariant = Color(0xFF38383A),
    error = IosRedDark
)

private val LightMaterialColors = lightColorScheme(
    primary = IosBlueLight,
    onPrimary = Color.White,
    secondary = Color(0xFF8E8E93),
    background = Color(0xFFF2F2F7),
    surface = Color.White,
    surfaceVariant = Color(0xFFE5E5EA),
    onBackground = Color.Black,
    onSurface = Color.Black,
    onSurfaceVariant = Color(0xFF6C6C70),
    outlineVariant = Color(0xFFD1D1D6),
    error = IosRedLight
)

@Composable
fun HookBellTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkIosPalette else LightIosPalette
    CompositionLocalProvider(LocalIosColors provides palette) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkMaterialColors else LightMaterialColors,
            content = content
        )
    }
}
