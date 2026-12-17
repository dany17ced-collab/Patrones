package com.amuli.studiocad.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Identidad visual AMULÍ Studio CAD: azul noche, grafito y oro cálido.
val Terracota = Color(0xFFD8A94E)
val Dorado = Color(0xFFFFD477)
val Petroleo = Color(0xFF647FA8)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFE7B95E),
    onPrimary = Color(0xFF17130B),
    secondary = Color(0xFFFFD98A),
    onSecondary = Color(0xFF241A08),
    tertiary = Color(0xFF8CA7D0),
    onTertiary = Color(0xFF101A2A),
    background = Color(0xFF090E19),
    onBackground = Color(0xFFF2F4F8),
    surface = Color(0xFF141C2B),
    onSurface = Color(0xFFF2F4F8),
    surfaceVariant = Color(0xFF202B40),
    onSurfaceVariant = Color(0xFFBBC5D6),
    outline = Color(0xFF53627A)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFFB8872E),
    onPrimary = Color.White,
    secondary = Color(0xFF9C7429),
    onSecondary = Color.White,
    tertiary = Color(0xFF526D98),
    onTertiary = Color.White,
    background = Color(0xFFF4F1EA),
    onBackground = Color(0xFF202638),
    surface = Color(0xFFFFFDF8),
    onSurface = Color(0xFF202638),
    surfaceVariant = Color(0xFFE7E3D9),
    onSurfaceVariant = Color(0xFF555D6C),
    outline = Color(0xFFB7B0A1)
)

@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, content = content)
}
