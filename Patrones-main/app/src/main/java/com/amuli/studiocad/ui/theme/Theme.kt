package com.amuli.studiocad.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Acentos cálidos: terracota, dorado y verde petróleo
val Terracota = Color(0xFFD9774A)
val Dorado = Color(0xFFE0B64A)
val Petroleo = Color(0xFF2A8C8C)

private val DarkScheme = darkColorScheme(
    primary = Terracota,
    onPrimary = Color(0xFF1B1008),
    secondary = Dorado,
    onSecondary = Color(0xFF241A00),
    tertiary = Petroleo,
    onTertiary = Color.White,
    background = Color(0xFF14181C),
    onBackground = Color(0xFFE8ECEF),
    surface = Color(0xFF1D2329),
    onSurface = Color(0xFFE8ECEF),
    surfaceVariant = Color(0xFF2A323A),
    onSurfaceVariant = Color(0xFFB9C2CB),
    outline = Color(0xFF55616C)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFFC2603A),
    onPrimary = Color.White,
    secondary = Color(0xFFB88A1E),
    onSecondary = Color.White,
    tertiary = Color(0xFF1F7A7A),
    onTertiary = Color.White,
    background = Color(0xFFFBF5EC),
    onBackground = Color(0xFF2A2118),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF2A2118),
    surfaceVariant = Color(0xFFF3E7D6),
    onSurfaceVariant = Color(0xFF5E5040),
    outline = Color(0xFFC9B79B)
)

@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) DarkScheme else LightScheme,
        content = content
    )
}
