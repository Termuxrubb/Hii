package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MetroDriveDarkScheme = darkColorScheme(
    primary = NitroCyan,
    onPrimary = ObsidianBg,
    primaryContainer = NitroCyanDim,
    onPrimaryContainer = TextPrimary,
    secondary = SignalAmber,
    onSecondary = ObsidianBg,
    secondaryContainer = CarbonSurfaceElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = TurboOrange,
    onTertiary = ObsidianBg,
    error = BrakeCrimson,
    onError = TextPrimary,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = CarbonSurface,
    onSurface = TextPrimary,
    surfaceVariant = CarbonSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = AsphaltStroke,
)

private val MetroDriveShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = MetroDriveDarkScheme,
        typography = Typography,
        shapes = MetroDriveShapes,
        content = content,
    )
}
