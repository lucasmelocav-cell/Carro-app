package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val Ex5DarkColorScheme = darkColorScheme(
    primary = EmeraldPulse,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = FuelCyan,
    onSecondary = FuelOnSecondary,
    secondaryContainer = FuelContainer,
    onSecondaryContainer = FuelOnContainer,
    tertiary = WarnAmber,
    onTertiary = WarnOnTertiary,
    tertiaryContainer = WarnContainer,
    onTertiaryContainer = WarnOnContainer,
    error = AlertRed,
    errorContainer = AlertContainer,
    background = CockpitBg,
    onBackground = DarkOnSurface,
    surface = CockpitSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = CockpitSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = CockpitBg,
    surfaceContainerLow = CockpitSurfaceLow,
    surfaceContainer = CockpitSurfaceContainer,
    surfaceContainerHigh = CockpitSurfaceHigh,
    surfaceContainerHighest = CockpitSurfaceHigh,
    outline = CockpitOutline,
    outlineVariant = CockpitOutline.copy(alpha = 0.55f)
)

private val Ex5LightColorScheme = lightColorScheme(
    primary = DayEmerald,
    onPrimary = DaySurface,
    primaryContainer = DayEmeraldContainer,
    onPrimaryContainer = DayEmeraldOnContainer,
    secondary = DayFuelCyan,
    onSecondary = DaySurface,
    secondaryContainer = DayFuelContainer,
    onSecondaryContainer = DayFuelOnContainer,
    tertiary = DayAmber,
    onTertiary = DaySurface,
    tertiaryContainer = DayAmberContainer,
    onTertiaryContainer = DayAmberOnContainer,
    error = DayRed,
    errorContainer = DayRedContainer,
    background = DayBg,
    onBackground = DayOnSurface,
    surface = DaySurface,
    onSurface = DayOnSurface,
    surfaceVariant = DaySurfaceContainer,
    onSurfaceVariant = DayOnSurfaceVariant,
    surfaceContainerLowest = DaySurface,
    surfaceContainerLow = DayBg,
    surfaceContainer = DaySurfaceContainer,
    surfaceContainerHigh = DaySurfaceHigh,
    surfaceContainerHighest = DaySurfaceHigh,
    outline = DayOutline,
    outlineVariant = DayOutline.copy(alpha = 0.6f)
)

val Ex5Shapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun Ex5PulseTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) Ex5DarkColorScheme else Ex5LightColorScheme,
        typography = Ex5Typography,
        shapes = Ex5Shapes,
        content = content
    )
}
