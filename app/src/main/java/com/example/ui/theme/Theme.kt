package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private fun neonDarkColorScheme(pureOled: Boolean) = darkColorScheme(
    primary = NeonCyan,
    onPrimary = ObsidianBlack,
    primaryContainer = NeonElectricBlue.copy(alpha = 0.24f),
    onPrimaryContainer = TextPrimary,
    secondary = NeonPurple,
    onSecondary = TextPrimary,
    secondaryContainer = NeonPurple.copy(alpha = 0.22f),
    onSecondaryContainer = TextPrimary,
    tertiary = NeonMagenta,
    onTertiary = TextPrimary,
    tertiaryContainer = NeonMagenta.copy(alpha = 0.20f),
    onTertiaryContainer = TextPrimary,
    background = if (pureOled) PureOledBlack else ObsidianBlack,
    onBackground = TextPrimary,
    surface = if (pureOled) PureOledBlack else CarbonSurface,
    onSurface = TextPrimary,
    surfaceVariant = GlassSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = if (pureOled) PureOledBlack else ObsidianBlack,
    surfaceContainerLow = if (pureOled) ColorDefaults.OledLow else CarbonSurface,
    surfaceContainer = GlassSurface,
    surfaceContainerHigh = GlassSurfaceElevated,
    surfaceContainerHighest = GlassBorder,
    outline = GlassBorder,
    outlineVariant = GlassBorder.copy(alpha = 0.55f),
    error = NeonCoral,
    onError = TextPrimary,
    errorContainer = NeonCoral.copy(alpha = 0.20f),
    onErrorContainer = NeonCoral,
)

private object ColorDefaults {
    val OledLow = androidx.compose.ui.graphics.Color(0xFF07080D)
}

val NeonShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun NeonRgbTheme(
    pureOled: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = neonDarkColorScheme(pureOled),
        typography = Typography,
        shapes = NeonShapes,
        content = content,
    )
}
