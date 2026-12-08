package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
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

enum class AppThemeMode(val wireValue: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Daylight"),
    DARK("dark", "Stadium Dark");

    fun next(): AppThemeMode = when (this) {
        SYSTEM -> LIGHT
        LIGHT -> DARK
        DARK -> SYSTEM
    }

    companion object {
        fun fromWire(value: String): AppThemeMode =
            entries.firstOrNull { it.wireValue == value } ?: SYSTEM
    }
}

@Immutable
data class CricketSemanticColors(
    val boundaryFour: Color = BoundaryCyan,
    val maximumSix: Color = MaximumGold,
    val wicket: Color = WicketCrimson,
    val extras: Color = ExtrasViolet,
    val liveEmerald: Color = TurfEmerald,
    val cardBorder: Color = PitchBorder,
    val elevatedCard: Color = ElevatedDugout,
    val orangeCap: Color = OrangeCapAmber,
    val purpleCap: Color = PurpleCapViolet,
    val onAccentChip: Color = PitchNight,
    val isDark: Boolean = true
)

private val DarkCricketColors = CricketSemanticColors(
    boundaryFour = BoundaryCyan,
    maximumSix = MaximumGold,
    wicket = WicketCrimson,
    extras = ExtrasViolet,
    liveEmerald = TurfEmerald,
    cardBorder = PitchBorder,
    elevatedCard = ElevatedDugout,
    orangeCap = OrangeCapAmber,
    purpleCap = PurpleCapViolet,
    onAccentChip = PitchNight,
    isDark = true
)

private val LightCricketColors = CricketSemanticColors(
    boundaryFour = BoundaryCobaltLight,
    maximumSix = MaximumAmberLight,
    wicket = WicketCrimsonLight,
    extras = ExtrasVioletLight,
    liveEmerald = TurfEmeraldLight,
    cardBorder = DaylightBorder,
    elevatedCard = DaylightElevated,
    orangeCap = OrangeCapLight,
    purpleCap = PurpleCapLight,
    onAccentChip = DaylightWhite,
    isDark = false
)

val LocalCricketColors = staticCompositionLocalOf { DarkCricketColors }

private val CreasePulseDarkColorScheme = darkColorScheme(
    primary = TurfEmerald,
    onPrimary = PitchNight,
    primaryContainer = TurfEmeraldDark,
    onPrimaryContainer = TurfEmerald,
    secondary = BoundaryCyan,
    onSecondary = PitchNight,
    secondaryContainer = ElevatedDugout,
    onSecondaryContainer = IvoryText,
    tertiary = MaximumGold,
    onTertiary = PitchNight,
    background = PitchNight,
    onBackground = IvoryText,
    surface = StadiumSlate,
    onSurface = IvoryText,
    surfaceVariant = TurfCard,
    onSurfaceVariant = MutedTurfText,
    outline = PitchBorder,
    outlineVariant = ElevatedDugout,
    error = WicketCrimson,
    onError = IvoryText
)

private val CreasePulseLightColorScheme = lightColorScheme(
    primary = TurfEmeraldLight,
    onPrimary = DaylightWhite,
    primaryContainer = TurfEmeraldContainerLight,
    onPrimaryContainer = TurfEmeraldOnContainerLight,
    secondary = BoundaryCobaltLight,
    onSecondary = DaylightWhite,
    secondaryContainer = DaylightElevated,
    onSecondaryContainer = DaylightInk,
    tertiary = MaximumAmberLight,
    onTertiary = DaylightWhite,
    background = DaylightIvory,
    onBackground = DaylightInk,
    surface = DaylightWhite,
    onSurface = DaylightInk,
    surfaceVariant = DaylightMintCard,
    onSurfaceVariant = DaylightMutedInk,
    outline = DaylightBorder,
    outlineVariant = DaylightElevated,
    error = WicketCrimsonLight,
    onError = DaylightWhite
)

private val CreasePulseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun CreasePulseTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val colorScheme = if (useDark) CreasePulseDarkColorScheme else CreasePulseLightColorScheme
    val semanticColors = if (useDark) DarkCricketColors else LightCricketColors

    CompositionLocalProvider(LocalCricketColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CreasePulseTypography,
            shapes = CreasePulseShapes,
            content = content
        )
    }
}
