package com.magi.testapp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

private val MagiColors = darkColorScheme(
    primary = Color(0xFF4FC3F7),       // Light blue
    onPrimary = Color.Black,
    secondary = Color(0xFF81C784),      // Green
    onSecondary = Color.Black,
    tertiary = Color(0xFFFFB74D),       // Amber
    onTertiary = Color.Black,
    background = Color.Black,           // Pure black for XR OLED
    onBackground = Color.White,
    surface = Color(0xFF121212),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1E1E1E),
    onSurfaceVariant = Color(0xFFB0B0B0),
    error = Color(0xFFEF5350),
    onError = Color.Black,
)

private val MagiTypography = Typography(
    // Use system monospace for test readability
    bodyLarge = Typography().bodyLarge.copy(fontFamily = FontFamily.Monospace),
    bodyMedium = Typography().bodyMedium.copy(fontFamily = FontFamily.Monospace),
    bodySmall = Typography().bodySmall.copy(fontFamily = FontFamily.Monospace),
    labelLarge = Typography().labelLarge.copy(fontFamily = FontFamily.Monospace),
    labelMedium = Typography().labelMedium.copy(fontFamily = FontFamily.Monospace),
)

@Composable
fun MagiTestTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MagiColors,
        typography = MagiTypography,
        content = content
    )
}
