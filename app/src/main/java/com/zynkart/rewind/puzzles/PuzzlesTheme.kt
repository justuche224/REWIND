package com.zynkart.rewind.puzzles

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class PuzzlesThemeMode { System, Light, Dark }

private val LightColors = lightColorScheme(
    primary = Color(0xFFE5654F),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFFFAF6F0),
    onBackground = Color(0xFF2B2A33),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF2B2A33),
    surfaceVariant = Color(0xFFEFE8DD),
    onSurfaceVariant = Color(0xFF6B6760),
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF8A73),
    onPrimary = Color(0xFF2B1410),
    background = Color(0xFF1B1F27),
    onBackground = Color(0xFFECE8E1),
    surface = Color(0xFF262B35),
    onSurface = Color(0xFFECE8E1),
    surfaceVariant = Color(0xFF333946),
    onSurfaceVariant = Color(0xFFA9AEB8),
    error = Color(0xFFF2B8B5),
)

private val PuzzlesShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun PuzzlesTheme(mode: PuzzlesThemeMode = PuzzlesThemeMode.System, content: @Composable () -> Unit) {
    val dark = when (mode) {
        PuzzlesThemeMode.System -> isSystemInDarkTheme()
        PuzzlesThemeMode.Light -> false
        PuzzlesThemeMode.Dark -> true
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        shapes = PuzzlesShapes,
        content = content,
    )
}
