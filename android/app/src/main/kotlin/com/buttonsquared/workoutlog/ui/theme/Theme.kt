package com.buttonsquared.workoutlog.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class WorkoutSemanticColors(
    val green: Color,
    val orange: Color,
    val red: Color,
    val groupedBackground: Color,
    val cardSurface: Color,
    val tertiaryFill: Color,
)

val LocalWorkoutColors = staticCompositionLocalOf {
    WorkoutSemanticColors(
        green = StatusGreen,
        orange = StatusOrange,
        red = StatusRed,
        groupedBackground = LightGroupedBackground,
        cardSurface = LightCardSurface,
        tertiaryFill = LightTertiaryFill,
    )
}

private val LightColorScheme = lightColorScheme(
    primary = AccentBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E9FF),
    onPrimaryContainer = Color(0xFF003258),
    background = LightGroupedBackground,
    onBackground = Color(0xFF1C1C1E),
    surface = LightCardSurface,
    onSurface = Color(0xFF1C1C1E),
    surfaceVariant = LightTertiaryFill,
    onSurfaceVariant = Color(0xFF6C6C70),
    outlineVariant = Color(0xFFE5E5EA),
)

private val DarkColorScheme = darkColorScheme(
    primary = AccentBlueDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF00497D),
    onPrimaryContainer = Color(0xFFD1E4FF),
    background = DarkGroupedBackground,
    onBackground = Color(0xFFF2F2F7),
    surface = DarkCardSurface,
    onSurface = Color(0xFFF2F2F7),
    surfaceVariant = DarkTertiaryFill,
    onSurfaceVariant = Color(0xFFAEAEB2),
    outlineVariant = Color(0xFF38383A),
)

@Composable
fun WorkoutLogTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) {
        WorkoutSemanticColors(
            green = StatusGreenDark,
            orange = StatusOrangeDark,
            red = StatusRedDark,
            groupedBackground = DarkGroupedBackground,
            cardSurface = DarkCardSurface,
            tertiaryFill = DarkTertiaryFill,
        )
    } else {
        WorkoutSemanticColors(
            green = StatusGreen,
            orange = StatusOrange,
            red = StatusRed,
            groupedBackground = LightGroupedBackground,
            cardSurface = LightCardSurface,
            tertiaryFill = LightTertiaryFill,
        )
    }

    CompositionLocalProvider(LocalWorkoutColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}
