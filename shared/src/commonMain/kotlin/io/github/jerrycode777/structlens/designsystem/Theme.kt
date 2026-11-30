package io.github.jerrycode777.structlens.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Corner radii of the design: 14 on cards and main buttons, 12 on controls, pills for chips. */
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
    /** Minimum touch target. */
    val TouchTarget = 44.dp
    val PrimaryButtonHeight = 52.dp
    val SecondaryButtonHeight = 48.dp
    val SegmentedHeight = 48.dp
    val Hairline = 1.dp
}

/**
 * Applies the StructLens colors, type scale and palette to [content]. Pass [darkTheme] explicitly
 * for surfaces that are ink in every system theme, such as the welcome screen.
 */
@Composable
fun StructLensTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalStructLensPalette provides if (darkTheme) DarkPalette else LightPalette) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = structLensTypography(),
            content = content,
        )
    }
}

/** Accessor in the style of [MaterialTheme] for the colors Material has no slot for. */
object StructLensTheme {
    val palette: StructLensPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalStructLensPalette.current
}
