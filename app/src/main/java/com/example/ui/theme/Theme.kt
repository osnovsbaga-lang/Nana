package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val NeonDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = VoidObsidian,
    primaryContainer = NeonCyanContainer,
    onPrimaryContainer = StarlightWhite,
    secondary = ElectricMagenta,
    onSecondary = StarlightWhite,
    secondaryContainer = ElectricMagentaContainer,
    onSecondaryContainer = StarlightWhite,
    tertiary = SolarGold,
    onTertiary = VoidObsidian,
    tertiaryContainer = SolarGoldContainer,
    onTertiaryContainer = SolarGold,
    background = VoidObsidian,
    onBackground = StarlightWhite,
    surface = DeepSpaceSurface,
    onSurface = StarlightWhite,
    surfaceVariant = ElevatedSpaceSurface,
    onSurfaceVariant = NebulaMutedText,
    outline = GlassOutline,
    error = HazardCrimson,
    onError = StarlightWhite
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun NeonOrbitTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NeonDarkColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
