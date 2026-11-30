package io.github.jerrycode777.structlens.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object StructLensColors {
    val Ink = Color(0xFF0B1B33)
    val SignalBlue = Color(0xFF2456D6)
    val Amber = Color(0xFFD98E04)
    val Red = Color(0xFFB42318)
    val Neutral = Color(0xFF667085)
}

private val LightColors =
    lightColorScheme(
        primary = StructLensColors.SignalBlue,
        onPrimary = Color.White,
        secondary = StructLensColors.Ink,
        background = Color(0xFFF4F6F9),
        surface = Color.White,
        surfaceVariant = Color(0xFFEEF1F5),
        onSurface = Color(0xFF0B1B33),
        onSurfaceVariant = Color(0xFF475467),
        outlineVariant = Color(0xFFD9DFE8),
        error = StructLensColors.Red,
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFF8FB0FF),
        onPrimary = StructLensColors.Ink,
        secondary = Color(0xFFB8C7E0),
        background = Color(0xFF0B1B33),
        surface = Color(0xFF10203C),
        surfaceVariant = Color(0xFF16294A),
        onSurface = Color(0xFFF2F4F7),
        onSurfaceVariant = Color(0xFF98A2B3),
        outlineVariant = Color(0xFF3A5078),
        error = Color(0xFFFF6B5E),
    )

@Composable
fun StructLensTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
