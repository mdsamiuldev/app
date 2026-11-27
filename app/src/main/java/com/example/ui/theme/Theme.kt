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

private val DarkColorScheme = darkColorScheme(
    primary = DarkTeal,
    onPrimary = Color(0xFF003733),
    primaryContainer = DarkTealContainer,
    onPrimaryContainer = OnDarkTealContainer,
    secondary = DarkAmber,
    onSecondary = Color(0xFF451A03),
    secondaryContainer = DarkAmberContainer,
    onSecondaryContainer = OnDarkAmberContainer,
    tertiary = DarkIndigo,
    onTertiary = Color(0xFF0A1E5C),
    tertiaryContainer = DarkIndigoContainer,
    onTertiaryContainer = OnDarkIndigoContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceMuted,
    outline = DarkOutline,
    error = ErrorRedDark
)

private val LightColorScheme = lightColorScheme(
    primary = StudioTeal,
    onPrimary = Color.White,
    primaryContainer = StudioTealContainer,
    onPrimaryContainer = OnStudioTealContainer,
    secondary = StudioAmber,
    onSecondary = Color.White,
    secondaryContainer = StudioAmberContainer,
    onSecondaryContainer = OnStudioAmberContainer,
    tertiary = StudioIndigo,
    onTertiary = Color.White,
    tertiaryContainer = StudioIndigoContainer,
    onTertiaryContainer = OnStudioIndigoContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceMuted,
    outline = LightOutline,
    error = ErrorRed
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun StudioSyncTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
