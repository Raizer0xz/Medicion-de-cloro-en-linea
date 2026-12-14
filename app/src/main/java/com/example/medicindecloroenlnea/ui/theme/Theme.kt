package com.example.medicindecloroenlnea.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

private val DarkColorScheme = darkColorScheme(
    primary = AquaMint,
    onPrimary = AquaNavy,
    secondary = AquaCyan,
    onSecondary = AquaNavy,
    tertiary = Color(0xFF73D7B0),
    background = AquaDarkCanvas,
    onBackground = AquaDarkInk,
    surface = AquaDarkSurface,
    onSurface = AquaDarkInk,
    surfaceVariant = AquaDarkElevated,
    onSurfaceVariant = AquaDarkMuted,
    outline = Color(0xFF4B687A),
    error = Color(0xFFFFB4AB)
)

private val LightColorScheme = lightColorScheme(
    primary = AquaBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9F0F8),
    onPrimaryContainer = AquaNavy,
    secondary = AquaTeal,
    onSecondary = Color.White,
    tertiary = Color(0xFF23865D),
    background = AquaCanvas,
    onBackground = AquaInk,
    surface = AquaSurface,
    onSurface = AquaInk,
    surfaceVariant = Color(0xFFE5F0F4),
    onSurfaceVariant = AquaMuted,
    outline = AquaBorder,
    error = EstadoCritico
)

@Immutable
data class ThemeModeState(val isDark: Boolean, val onChange: (Boolean) -> Unit)

val LocalThemeMode = compositionLocalOf { ThemeModeState(false) {} }

@Composable
fun MediciónDeCloroEnLíneaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
