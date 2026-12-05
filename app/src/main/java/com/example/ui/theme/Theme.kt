package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PrepPulseDarkColorScheme = darkColorScheme(
    primary = IndigoPrimary,
    onPrimary = AlabasterText,
    primaryContainer = IndigoContainer,
    onPrimaryContainer = IndigoLight,
    secondary = EmeraldAccent,
    onSecondary = ObsidianBg,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = EmeraldAccent,
    tertiary = AmberWarning,
    onTertiary = ObsidianBg,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberWarning,
    background = ObsidianBg,
    onBackground = AlabasterText,
    surface = SlateSurface,
    onSurface = AlabasterText,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = MutedSteelText,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurfaceElevated,
    surfaceContainerHigh = SlateSurfaceHighest,
    surfaceContainerHighest = SlateSurfaceHighest,
    outline = SlateBorder,
    outlineVariant = SlateBorder,
    error = CoralError,
    onError = AlabasterText,
    errorContainer = CoralContainer,
    onErrorContainer = CoralError
)

private val PrepPulseShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PrepPulseTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PrepPulseDarkColorScheme,
        typography = PrepPulseTypography,
        shapes = PrepPulseShapes,
        content = content
    )
}
