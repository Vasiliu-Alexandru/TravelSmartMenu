package com.example.travelsmartmenu.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AppColors = lightColorScheme(
    primary = DarkGreen,
    onPrimary = Color.White,
    primaryContainer = Sage,
    onPrimaryContainer = DarkGreen,
    secondary = TextMuted,
    secondaryContainer = Sage,
    onSecondaryContainer = DarkGreen,
    background = Cream,
    onBackground = TextStrong,
    surface = Cream,
    onSurface = TextStrong,
    surfaceVariant = Sage,
    onSurfaceVariant = TextMuted,
    surfaceContainer = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainerHigh = Color.White,
    outline = BorderLight,
    outlineVariant = SageDivider,
    error = Chili,
)

/** One light theme in the colours of the first page. */
@Composable
fun TravelSmartMenuTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppColors, typography = Typography, content = content)
}
