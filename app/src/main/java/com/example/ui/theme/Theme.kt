package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = AviationBlueDark,
    onPrimary = AviationBlueOnPrimary,
    primaryContainer = AviationBlueDeep,
    onPrimaryContainer = AviationBlueBright,
    secondary = CalmEmerald,
    onSecondary = Color(0xFF022C22),
    secondaryContainer = CalmEmeraldDeep,
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = InstrumentAmber,
    onTertiary = Color(0xFF291002),
    tertiaryContainer = InstrumentAmberDeep,
    onTertiaryContainer = Color(0xFFFDE68A),
    error = SoftRose,
    onError = Color(0xFF2B030E),
    errorContainer = SoftRoseDeep,
    onErrorContainer = Color(0xFFFECDD3),
    background = MidnightBg,
    onBackground = InkPrimaryDark,
    surface = MidnightSurface,
    onSurface = InkPrimaryDark,
    surfaceVariant = MidnightSurfaceVariant,
    onSurfaceVariant = InkSecondaryDark,
    surfaceContainerLowest = MidnightBg,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = MidnightSurfaceVariant,
    surfaceContainerHigh = MidnightSurfaceHigh,
    surfaceContainerHighest = MidnightSurfaceHighest,
    outline = MidnightBorder,
    outlineVariant = MidnightBorderSubtle
)

private val LightColorScheme = lightColorScheme(
    primary = AviationBlueLight,
    onPrimary = Color.White,
    primaryContainer = AviationBlueContainerLight,
    onPrimaryContainer = AviationBlueOnContainerLight,
    secondary = CalmEmeraldLight,
    onSecondary = Color.White,
    secondaryContainer = CalmEmeraldContainerLight,
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = InstrumentAmberLight,
    onTertiary = Color.White,
    tertiaryContainer = InstrumentAmberContainerLight,
    onTertiaryContainer = Color(0xFF92400E),
    error = SoftRoseLight,
    onError = Color.White,
    errorContainer = SoftRoseContainerLight,
    onErrorContainer = Color(0xFF9F1239),
    background = MistBg,
    onBackground = InkPrimaryLight,
    surface = MistSurface,
    onSurface = InkPrimaryLight,
    surfaceVariant = MistSurfaceVariant,
    onSurfaceVariant = InkSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FBFF),
    surfaceContainer = MistSurfaceVariant,
    surfaceContainerHigh = MistSurfaceHigh,
    surfaceContainerHighest = MistSurfaceHighest,
    outline = MistBorder,
    outlineVariant = MistBorderSubtle
)

@Immutable
data class FlightLogExtendedColors(
    val hairlineBorder: Color,
    val mutedText: Color,
    val glowPrimary: Color,
    val heatmapLevels: List<Color>,
    val isDark: Boolean
)

private val DarkExtendedColors = FlightLogExtendedColors(
    hairlineBorder = MidnightBorder,
    mutedText = InkMutedDark,
    glowPrimary = AviationBlueDark.copy(alpha = 0.24f),
    heatmapLevels = listOf(HeatmapDark0, HeatmapDark1, HeatmapDark2, HeatmapDark3, HeatmapDark4),
    isDark = true
)

private val LightExtendedColors = FlightLogExtendedColors(
    hairlineBorder = MistBorder,
    mutedText = InkMutedLight,
    glowPrimary = AviationBlueLight.copy(alpha = 0.16f),
    heatmapLevels = listOf(HeatmapLight0, HeatmapLight1, HeatmapLight2, HeatmapLight3, HeatmapLight4),
    isDark = false
)

val LocalFlightLogColors = staticCompositionLocalOf { DarkExtendedColors }

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun FlightLogTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val extended = if (useDark) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(
        LocalFlightLogColors provides extended
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes
        ) {
            CompositionLocalProvider(
                LocalContentColor provides colorScheme.onBackground,
                content = content
            )
        }
    }
}
