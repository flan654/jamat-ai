package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val JamatDarkColorScheme = darkColorScheme(
    primary = JamatNightEmerald,
    onPrimary = JamatNightBg,
    primaryContainer = JamatNightEmeraldDim,
    onPrimaryContainer = JamatNightEmerald,
    secondary = JamatNightSaffron,
    onSecondary = JamatNightBg,
    secondaryContainer = JamatNightSaffronDim,
    onSecondaryContainer = JamatNightSaffron,
    tertiary = JamatNightCobalt,
    onTertiary = JamatNightBg,
    tertiaryContainer = JamatNightCobaltDim,
    onTertiaryContainer = JamatNightCobalt,
    error = JamatNightCoral,
    onError = JamatNightBg,
    errorContainer = JamatNightCoralDim,
    onErrorContainer = JamatNightCoral,
    background = JamatNightBg,
    onBackground = JamatNightText,
    surface = JamatNightSurface,
    onSurface = JamatNightText,
    surfaceVariant = JamatNightSurfaceElevated,
    onSurfaceVariant = JamatNightMuted,
    surfaceContainerLow = JamatNightSurface,
    surfaceContainer = JamatNightSurfaceElevated,
    surfaceContainerHigh = JamatNightSurfaceHighest,
    outline = JamatNightOutline
)

private val JamatLightColorScheme = lightColorScheme(
    primary = JamatLightCedar,
    onPrimary = Color.White,
    primaryContainer = JamatLightCedarContainer,
    onPrimaryContainer = JamatLightCedar,
    secondary = JamatLightTerracotta,
    onSecondary = Color.White,
    secondaryContainer = JamatLightTerracottaContainer,
    onSecondaryContainer = JamatLightTerracotta,
    tertiary = JamatLightZellige,
    onTertiary = Color.White,
    tertiaryContainer = JamatLightZelligeContainer,
    onTertiaryContainer = JamatLightZellige,
    error = JamatLightRose,
    onError = Color.White,
    errorContainer = JamatLightRoseContainer,
    onErrorContainer = JamatLightRose,
    background = JamatLightBg,
    onBackground = JamatLightText,
    surface = JamatLightSurface,
    onSurface = JamatLightText,
    surfaceVariant = JamatLightSurfaceVariant,
    onSurfaceVariant = JamatLightMuted,
    surfaceContainerLow = JamatLightSurface,
    surfaceContainer = JamatLightSurfaceVariant,
    surfaceContainerHigh = Color(0xFFE7DFD3),
    outline = JamatLightOutline
)

val JamatShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JamatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) JamatDarkColorScheme else JamatLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NeuroTypography,
        shapes = JamatShapes,
        content = content
    )
}

@Composable
fun NeuroLoopTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    JamatTheme(darkTheme = darkTheme, content = content)
}
