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
import com.example.model.UserGender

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
    surfaceContainerLow = Color(0xFFFAFBFD),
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
    val glowSecondary: Color,
    val heatmapLevels: List<Color>,
    val isDark: Boolean,
    val isFemale: Boolean = false
)

private val FemaleDarkColorScheme = darkColorScheme(
    primary = SakuraPinkDark,
    onPrimary = SakuraPinkOnPrimary,
    primaryContainer = SakuraPinkDeep,
    onPrimaryContainer = SakuraPinkBright,
    secondary = CalmEmerald,
    onSecondary = Color(0xFF022C22),
    secondaryContainer = CalmEmeraldDeep,
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = ExcavatorYellow,
    onTertiary = Color(0xFF2B1800),
    tertiaryContainer = InstrumentAmberDeep,
    onTertiaryContainer = ExcavatorSoilGold,
    error = SoftRose,
    onError = Color(0xFF2B030E),
    errorContainer = SoftRoseDeep,
    onErrorContainer = Color(0xFFFECDD3),
    background = MidnightRoseBg,
    onBackground = InkPrimaryDark,
    surface = MidnightRoseSurface,
    onSurface = InkPrimaryDark,
    surfaceVariant = MidnightRoseSurfaceVariant,
    onSurfaceVariant = InkSecondaryDarkPink,
    surfaceContainerLowest = MidnightRoseBg,
    surfaceContainerLow = MidnightRoseSurface,
    surfaceContainer = MidnightRoseSurfaceVariant,
    surfaceContainerHigh = MidnightRoseSurfaceHigh,
    surfaceContainerHighest = MidnightRoseSurfaceHighest,
    outline = MidnightRoseBorder,
    outlineVariant = MidnightRoseBorderSubtle
)

private val FemaleLightColorScheme = lightColorScheme(
    primary = SakuraPinkLight,
    onPrimary = Color.White,
    primaryContainer = SakuraPinkContainerLight,
    onPrimaryContainer = SakuraPinkOnContainerLight,
    secondary = CalmEmeraldLight,
    onSecondary = Color.White,
    secondaryContainer = CalmEmeraldContainerLight,
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = InstrumentAmberLight,
    onTertiary = Color.White,
    tertiaryContainer = InstrumentAmberContainerLight,
    onTertiaryContainer = Color(0xFF78350F),
    error = SoftRoseLight,
    onError = Color.White,
    errorContainer = SoftRoseContainerLight,
    onErrorContainer = Color(0xFF9F1239),
    background = SakuraMistBg,
    onBackground = InkPrimaryLightPink,
    surface = SakuraMistSurface,
    onSurface = InkPrimaryLightPink,
    surfaceVariant = SakuraMistSurfaceVariant,
    onSurfaceVariant = InkSecondaryLightPink,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFFBFD),
    surfaceContainer = SakuraMistSurfaceVariant,
    surfaceContainerHigh = SakuraMistSurfaceHigh,
    surfaceContainerHighest = SakuraMistSurfaceHighest,
    outline = SakuraMistBorder,
    outlineVariant = SakuraMistBorderSubtle
)

private val DarkExtendedColors = FlightLogExtendedColors(
    hairlineBorder = MidnightBorder,
    mutedText = InkMutedDark,
    glowPrimary = AviationBlueDark.copy(alpha = 0.24f),
    glowSecondary = CalmEmerald,
    heatmapLevels = listOf(HeatmapDark0, HeatmapDark1, HeatmapDark2, HeatmapDark3, HeatmapDark4),
    isDark = true
)

private val LightExtendedColors = FlightLogExtendedColors(
    hairlineBorder = MistBorder,
    mutedText = InkMutedLight,
    glowPrimary = AviationBlueLight.copy(alpha = 0.16f),
    glowSecondary = CalmEmeraldLight,
    heatmapLevels = listOf(HeatmapLight0, HeatmapLight1, HeatmapLight2, HeatmapLight3, HeatmapLight4),
    isDark = false
)

private val FemaleDarkExtendedColors = FlightLogExtendedColors(
    hairlineBorder = MidnightRoseBorder,
    mutedText = InkMutedDarkPink,
    glowPrimary = SakuraPinkDark.copy(alpha = 0.26f),
    glowSecondary = BlossomPeachDark,
    heatmapLevels = listOf(HeatmapPinkDark0, HeatmapPinkDark1, HeatmapPinkDark2, HeatmapPinkDark3, HeatmapPinkDark4),
    isDark = true,
    isFemale = true
)

private val FemaleLightExtendedColors = FlightLogExtendedColors(
    hairlineBorder = SakuraMistBorder,
    mutedText = InkMutedLightPink,
    glowPrimary = SakuraPinkLight.copy(alpha = 0.18f),
    glowSecondary = BlossomPeachLight,
    heatmapLevels = listOf(HeatmapPinkLight0, HeatmapPinkLight1, HeatmapPinkLight2, HeatmapPinkLight3, HeatmapPinkLight4),
    isDark = false,
    isFemale = true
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
    gender: UserGender = UserGender.MALE,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val isFemale = gender == UserGender.FEMALE
    val colorScheme = when {
        isFemale && useDark -> FemaleDarkColorScheme
        isFemale -> FemaleLightColorScheme
        useDark -> DarkColorScheme
        else -> LightColorScheme
    }
    val extended = when {
        isFemale && useDark -> FemaleDarkExtendedColors
        isFemale -> FemaleLightExtendedColors
        useDark -> DarkExtendedColors
        else -> LightExtendedColors
    }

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
