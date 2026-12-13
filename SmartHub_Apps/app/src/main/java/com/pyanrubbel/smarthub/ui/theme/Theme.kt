package com.pyanrubbel.smarthub.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal val SmartHubSuccess = Color(0xFF4ADE80)
internal val SmartHubSuccessContainer = Color(0xFF1C2A22)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFF7A5A5),
    onPrimary = Color(0xFF1A1A1A),
    primaryContainer = Color(0xFF3A2529),
    onPrimaryContainer = Color(0xFFF7A5A5),
    secondary = Color(0xFF8E99F3),
    onSecondary = Color(0xFF1A1A1A),
    secondaryContainer = Color(0xFF292A3B),
    onSecondaryContainer = Color(0xFFFAFAFA),
    tertiary = Color(0xFFFCE570),
    onTertiary = Color(0xFF1A1A1A),
    tertiaryContainer = Color(0xFF38351F),
    onTertiaryContainer = Color(0xFFFCE570),
    background = Color(0xFF0F0F11),
    onBackground = Color(0xFFFAFAFA),
    surface = Color(0xFF1A1A1C),
    onSurface = Color(0xFFFAFAFA),
    surfaceVariant = Color(0xFF27272A),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF8E99F3),
    outlineVariant = Color(0xFF3F3F46),
    error = Color(0xFFEF4444),
    onError = Color(0xFF1A1A1A)
)

private val SmartHubShapes = Shapes(
    small = CircleShape,
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun SmartHubTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        shapes = SmartHubShapes,
        content = content
    )
}