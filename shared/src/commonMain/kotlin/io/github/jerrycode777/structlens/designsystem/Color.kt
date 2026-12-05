package io.github.jerrycode777.structlens.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.jerrycode777.structlens.core.domain.InspectionPriority

/**
 * Brand colors. The screening is the serious desk inside the same game, so it is drawn from the
 * game's own palette (features/game/GameKit.kt): its dark ink, its cream signboards, its sky and
 * its blue for what is chosen, and its coral, deepened so white words on it stay readable, for
 * the one thing to press next. Green is absent from the whole
 * palette: no colour says "safe".
 */
object StructLensColors {
    val Ink = Color(0xFF2B2F3A)
    val SignalBlue = Color(0xFF2456D6)
    val SignalBlueDeep = Color(0xFF173C9C)

    /** The page: the pale sky low over the site. */
    val Ground = Color(0xFFEAF5F6)
    val Amber = Color(0xFFD98E04)
    val Red = Color(0xFFB42318)
    val Neutral = Color(0xFF667085)
    val Hairline = Color(0xFFE3D9C4)

    /** The game's cream signboard: cards, bars and fields stand on it. */
    val Sign = Color(0xFFFFF6E3)

    /** The sky at the top of the page, as over the game's site. */
    val Sky = Color(0xFF8FD3F4)

    /** The game's coral, deepened so white words on it stay readable: the one thing to press next. */
    val Coral = Color(0xFFC2452A)

    // Text and lines on the ink surfaces (welcome screen, navigation rail, overall priority card).
    val OnInk = Color.White
    val OnInkMuted = Color(0xFFDDE0E7)
    val OnInkSubtle = Color(0xFFBCC1CC)
    val InkBorder = Color(0xFF5A6072)
    val InkRaised = Color(0xFF3A4050)
    val InkAccent = Sky
    val InkGridLine = Color(0x1AFFFFFF)
    val AmberOnInk = Color(0xFFF5B301)
    val InkAlert = Color(0xFFFF6B5E)

    /** The dusk the dark theme is drawn in: the game's evening sky, darkened behind the words. */
    val Dusk = Color(0xFF1E2236)
    val DuskRaised = Color(0xFF2A2F48)
    val DuskSky = Color(0xFF3B4A86)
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
    /** The outline of cards and buttons: the game's ink by day, a lighter line at dusk. */
    val edge: Color,
    /** The hard shadow under a card or the side of a button, as under the game's signboards. */
    val shadow: Color,
    /** The top of the sky band behind the headers. */
    val sky: Color,
    /**
     * The game's coral, kept as in the game for the one thing to press next: the main button of a
     * screen, and nothing else, so it is never read as the red of a finding.
     */
    val action: Color,
    val onAction: Color,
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
        controlBorder = Color(0xFF9A9384),
        divider = Color(0xFFE9DECA),
        drawingLine = StructLensColors.Ink,
        drawingUnknownLine = Color(0xFF8A8577),
        edge = StructLensColors.Ink,
        shadow = StructLensColors.Ink.copy(alpha = 0.3f),
        sky = StructLensColors.Sky,
        action = StructLensColors.Coral,
        onAction = Color.White,
    )

internal val DarkPalette =
    StructLensPalette(
        attention = StatusTone(Color(0xFFFF6B5E), Color(0xFF3D1B1E), Color(0xFFFFD3CE)),
        caution = StatusTone(Color(0xFFF2B544), Color(0xFF3A2C0E), Color(0xFFFFE2A8)),
        investigate = StatusTone(Color(0xFF8FB0FF), Color(0xFF1A2F5C), Color(0xFFD6E2FF)),
        unknown = StatusTone(Color(0xFF98A2B3), Color(0xFF343A56), Color(0xFFD0D5DD)),
        controlBorder = Color(0xFF7A80A0),
        divider = Color(0xFF3A4060),
        drawingLine = Color(0xFFF2F4F7),
        drawingUnknownLine = Color(0xFF8A90AA),
        edge = Color(0xFF8A90B0),
        shadow = Color.Black.copy(alpha = 0.45f),
        sky = StructLensColors.DuskSky,
        action = Color(0xFFFF8A6E),
        onAction = Color(0xFF1C2033),
    )

internal val LocalStructLensPalette = staticCompositionLocalOf { LightPalette }

internal val LightColors: ColorScheme =
    lightColorScheme(
        primary = StructLensColors.SignalBlue,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE3ECFD),
        onPrimaryContainer = StructLensColors.SignalBlueDeep,
        secondary = StructLensColors.Ink,
        onSecondary = Color.White,
        background = StructLensColors.Ground,
        onBackground = StructLensColors.Ink,
        surface = StructLensColors.Sign,
        onSurface = StructLensColors.Ink,
        surfaceVariant = Color(0xFFF6ECD6),
        onSurfaceVariant = Color(0xFF6B6558),
        outline = Color(0xFF9A9384),
        outlineVariant = StructLensColors.Hairline,
        error = StructLensColors.Red,
    )

internal val DarkColors: ColorScheme =
    darkColorScheme(
        primary = Color(0xFF8FB0FF),
        onPrimary = Color(0xFF1C2033),
        primaryContainer = Color(0xFF2B3A6E),
        onPrimaryContainer = Color(0xFFD6E2FF),
        secondary = Color(0xFFF6ECD6),
        onSecondary = Color(0xFF1C2033),
        background = StructLensColors.Dusk,
        onBackground = Color(0xFFF2F4F7),
        surface = StructLensColors.DuskRaised,
        onSurface = Color(0xFFF2F4F7),
        surfaceVariant = Color(0xFF343A56),
        onSurfaceVariant = Color(0xFFB4B8CC),
        outline = Color(0xFF7A80A0),
        outlineVariant = Color(0xFF474D6E),
        error = Color(0xFFFF6B5E),
    )
