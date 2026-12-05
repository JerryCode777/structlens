package io.github.jerrycode777.structlens.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Corner radii of the design, the game's: 14 on cards and buttons, 12 on controls, pills for chips and round buttons. */
object StructLensShapes {
    val Card: Shape = RoundedCornerShape(14.dp)
    val Control: Shape = RoundedCornerShape(12.dp)
    val Inset: Shape = RoundedCornerShape(10.dp)
    val Pill: Shape = CircleShape
}

/** Spacing scale. Screens use these instead of ad-hoc numbers so rhythm stays consistent. */
object Spacing {
    val Xxs = 4.dp
    val Xs = 6.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Lg = 16.dp
    val Xl = 20.dp
    val Xxl = 24.dp
    val Section = 32.dp
}

/** Sizes that are part of the design contract rather than of one screen. */
object Dimens {
    /** Minimum touch target, the 48 dp both Android and iOS guidelines ask for. */
    val TouchTarget = 48.dp
    val PrimaryButtonHeight = 52.dp
    val SecondaryButtonHeight = 48.dp
    val SegmentedHeight = 48.dp
    val Hairline = 1.dp

    /** The ink outline of cards and buttons, as on the game's signboards; a selected card's is thicker. */
    val Edge = 2.dp
    val SelectedEdge = 3.dp

    /** The outline of a field or a row of choices: lighter than a card's, so a form does not shout. */
    val ControlEdge = 1.5.dp

    /** The hard shadow under a card. */
    val CardDepth = 4.dp
}

private val LocalDarkTheme = staticCompositionLocalOf { false }

/**
 * Applies the StructLens colors, type scale and palette to [content]. Pass [darkTheme] explicitly
 * for surfaces that are ink in every system theme, such as the welcome screen.
 */
@Composable
fun StructLensTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalStructLensPalette provides if (darkTheme) DarkPalette else LightPalette,
        LocalDarkTheme provides darkTheme,
    ) {
        val colors = if (darkTheme) DarkColors else LightColors
        MaterialTheme(colorScheme = colors, typography = structLensTypography()) {
            // Text that names no color takes the page's own. Without this it stays black, which
            // cannot be read on the dark theme.
            CompositionLocalProvider(LocalContentColor provides colors.onBackground, content = content)
        }
    }
}

/** Accessor in the style of [MaterialTheme] for the colors Material has no slot for. */
object StructLensTheme {
    val palette: StructLensPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalStructLensPalette.current

    /** True inside a dark [StructLensTheme], whatever the system setting is. */
    val isDark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalDarkTheme.current

    /**
     * Fill of the ink panels that sit on a page: the overall priority card and the dashboard banner.
     * On the dark theme the page itself is ink, so the panel is raised one step to stay visible.
     */
    val inkPanel: Color
        @Composable
        @ReadOnlyComposable
        get() = if (LocalDarkTheme.current) StructLensColors.InkRaised else StructLensColors.Ink
}
