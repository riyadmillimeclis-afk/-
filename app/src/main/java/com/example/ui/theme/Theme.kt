package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val OrbitaColorScheme = darkColorScheme(
    primary = CyanComet,
    onPrimary = VoidMidnight,
    primaryContainer = CyanCometContainer,
    onPrimaryContainer = StarlightWhite,
    secondary = SolarGold,
    onSecondary = VoidMidnight,
    secondaryContainer = SolarGoldContainer,
    onSecondaryContainer = SolarGold,
    tertiary = MintShield,
    onTertiary = VoidMidnight,
    error = EmberCoral,
    onError = VoidMidnight,
    errorContainer = EmberCoralContainer,
    onErrorContainer = EmberCoral,
    background = VoidMidnight,
    onBackground = StarlightWhite,
    surface = DeepObsidian,
    onSurface = StarlightWhite,
    surfaceVariant = SlateSurface,
    onSurfaceVariant = CoolSlateText,
    surfaceContainerLowest = VoidMidnight,
    surfaceContainerLow = DeepObsidian,
    surfaceContainer = SlateSurface,
    surfaceContainerHigh = SlateSurfaceElevated,
    surfaceContainerHighest = SlateSurfaceElevated,
    outline = SlateOutline,
    outlineVariant = SlateOutline.copy(alpha = 0.5f),
)

val OrbitaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun OrbitaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OrbitaColorScheme,
        typography = OrbitaTypography,
        shapes = OrbitaShapes,
        content = content,
    )
}
