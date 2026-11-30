package io.github.jerrycode777.structlens.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object StructLensColors {
    val DeepBlue = Color(0xFF0B2545)
    val TechBlue = Color(0xFF2F6FED)
    val Amber = Color(0xFFB7791F)
    val Red = Color(0xFFD92D20)
    val Neutral = Color(0xFF667085)
    val Green = Color(0xFF1E8E5A)
}

private val LightColors =
    lightColorScheme(
        primary = StructLensColors.TechBlue,
        onPrimary = Color.White,
        secondary = StructLensColors.DeepBlue,
        background = Color(0xFFF7F8FA),
        surface = Color.White,
        surfaceVariant = Color(0xFFEEF1F6),
        onSurface = Color(0xFF101828),
        onSurfaceVariant = Color(0xFF475467),
        outlineVariant = Color(0xFFE4E7EC),
        error = StructLensColors.Red,
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFF7AA7FF),
        onPrimary = StructLensColors.DeepBlue,
        secondary = Color(0xFFB8C7E0),
        background = Color(0xFF0A0F1A),
        surface = Color(0xFF111827),
        surfaceVariant = Color(0xFF1B2433),
        onSurface = Color(0xFFF2F4F7),
        onSurfaceVariant = Color(0xFF98A2B3),
        outlineVariant = Color(0xFF263042),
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
