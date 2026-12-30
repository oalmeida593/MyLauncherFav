package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AmoledDarkColorScheme = darkColorScheme(
    primary = LauncherOrange,
    onPrimary = OnLauncherOrange,
    primaryContainer = LauncherOrangeContainer,
    onPrimaryContainer = LauncherOrangeSoft,
    secondary = LauncherOrangeBright,
    onSecondary = OnLauncherOrange,
    secondaryContainer = SurfaceGraphite,
    onSecondaryContainer = InkPrimary,
    tertiary = WeatherRainCyan,
    onTertiary = AmoledBlack,
    background = AmoledBlack,
    onBackground = InkPrimary,
    surface = SurfaceObsidian,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceCarbon,
    onSurfaceVariant = InkSecondary,
    outline = HairlineStrong,
    outlineVariant = HairlineSubtle,
    error = StatusDangerRed,
    onError = AmoledBlack,
)

val LauncherShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun LauncherLiteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AmoledDarkColorScheme,
        typography = LauncherTypography,
        shapes = LauncherShapes,
        content = content,
    )
}
