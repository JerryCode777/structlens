package io.github.jerrycode777.structlens.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.jerrycode777.structlens.core.domain.InspectionPriority

/** Brand colors of the approved design. Green is intentionally absent from the whole palette. */
object StructLensColors {
    val Ink = Color(0xFF0B1B33)
    val SignalBlue = Color(0xFF2456D6)
    val SignalBlueDeep = Color(0xFF173C9C)
    val Ground = Color(0xFFF4F6F9)
    val Amber = Color(0xFFD98E04)
    val Red = Color(0xFFB42318)
    val Neutral = Color(0xFF667085)
    val Hairline = Color(0xFFD9DFE8)

    // Text and lines on the ink surfaces (welcome screen, navigation rail, overall priority card).
    val OnInk = Color.White
    val OnInkMuted = Color(0xFFD5DEEC)
    val OnInkSubtle = Color(0xFFB8C7E0)
    val InkBorder = Color(0xFF3A5078)
    val InkRaised = Color(0xFF1D3357)
    val InkAccent = Color(0xFF8FB0FF)
    val InkGridLine = Color(0x1A8FA3C4)
    val AmberOnInk = Color(0xFFF5B301)
    val InkAlert = Color(0xFFFF6B5E)
}

/** The three colors of a status chip or marker: the dot, the tinted container and the text on it. */
@Immutable
data class StatusTone(
    val accent: Color,
    val container: Color,
    val content: Color,
)

/** Text color that stays readable on top of the accent: dark on amber, white on blue, red and gray. */
val StatusTone.onAccent: Color
    get() = if (accent.luminance() > BRIGHT_ACCENT_LUMINANCE) Color(0xFF1F1400) else Color.White

private const val BRIGHT_ACCENT_LUMINANCE = 0.3f

/** Colors the Material scheme has no slot for. Read them through [StructLensTheme.palette]. */
@Immutable
data class StructLensPalette(
    val attention: StatusTone,
    val caution: StatusTone,
    val investigate: StatusTone,
    val unknown: StatusTone,
    /** Border of interactive controls, slightly stronger than a card hairline. */
    val controlBorder: Color,
    /** Separator inside a card. */
    val divider: Color,
    /** Solid drawing line: something seen in photos. */
    val drawingLine: Color,
    /** Dashed drawing line: not seen, assumed or unknown. */
    val drawingUnknownLine: Color,
) {
    /** A favourable result shares the gray tone with missing information: it is never a certificate. */
    fun toneOf(priority: InspectionPriority): StatusTone =
        when (priority) {
            InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION -> attention

            InspectionPriority.HIGH_INSPECTION_PRIORITY -> caution

            InspectionPriority.FURTHER_INVESTIGATION_REQUIRED -> investigate

            InspectionPriority.INSUFFICIENT_INFORMATION,
            InspectionPriority.NO_CONCERNING_INDICATORS,
            -> unknown
        }
}

internal val LightPalette =
    StructLensPalette(
        attention = StatusTone(StructLensColors.Red, Color(0xFFFDECEA), Color(0xFF7A1810)),
        caution = StatusTone(StructLensColors.Amber, Color(0xFFFDF3DC), Color(0xFF5F3D00)),
        investigate = StatusTone(StructLensColors.SignalBlue, Color(0xFFEAF0FE), StructLensColors.SignalBlueDeep),
        unknown = StatusTone(StructLensColors.Neutral, Color(0xFFEEF1F5), Color(0xFF344054)),
        controlBorder = Color(0xFFC5CEDB),
        divider = Color(0xFFE7EBF1),
        drawingLine = StructLensColors.Ink,
        drawingUnknownLine = Color(0xFF8A96A8),
    )

internal val DarkPalette =
    StructLensPalette(
        attention = StatusTone(Color(0xFFFF6B5E), Color(0xFF3D1B1E), Color(0xFFFFD3CE)),
        caution = StatusTone(Color(0xFFF2B544), Color(0xFF3A2C0E), Color(0xFFFFE2A8)),
        investigate = StatusTone(Color(0xFF8FB0FF), Color(0xFF1A2F5C), Color(0xFFD6E2FF)),
        unknown = StatusTone(Color(0xFF98A2B3), Color(0xFF16294A), Color(0xFFD0D5DD)),
        controlBorder = Color(0xFF4A6088),
        divider = Color(0xFF263A5E),
        drawingLine = Color(0xFFF2F4F7),
        drawingUnknownLine = Color(0xFF7D8BA3),
    )

internal val LocalStructLensPalette = staticCompositionLocalOf { LightPalette }

internal val LightColors: ColorScheme =
    lightColorScheme(
        primary = StructLensColors.SignalBlue,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFEAF0FE),
        onPrimaryContainer = StructLensColors.SignalBlueDeep,
        secondary = StructLensColors.Ink,
        onSecondary = Color.White,
        background = StructLensColors.Ground,
        onBackground = StructLensColors.Ink,
        surface = Color.White,
        onSurface = StructLensColors.Ink,
        surfaceVariant = Color(0xFFEEF1F5),
        onSurfaceVariant = Color(0xFF475467),
        outline = Color(0xFFC5CEDB),
        outlineVariant = StructLensColors.Hairline,
        error = StructLensColors.Red,
    )

internal val DarkColors: ColorScheme =
    darkColorScheme(
        primary = Color(0xFF8FB0FF),
        onPrimary = StructLensColors.Ink,
        primaryContainer = Color(0xFF1A2F5C),
        onPrimaryContainer = Color(0xFFD6E2FF),
        secondary = Color(0xFFE4EAF5),
        onSecondary = StructLensColors.Ink,
        background = StructLensColors.Ink,
        onBackground = Color(0xFFF2F4F7),
        surface = Color(0xFF10203C),
        onSurface = Color(0xFFF2F4F7),
        surfaceVariant = Color(0xFF16294A),
        onSurfaceVariant = Color(0xFF98A2B3),
        outline = Color(0xFF4A6088),
        outlineVariant = Color(0xFF3A5078),
        error = Color(0xFFFF6B5E),
    )
