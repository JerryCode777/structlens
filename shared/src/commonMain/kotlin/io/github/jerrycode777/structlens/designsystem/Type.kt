package io.github.jerrycode777.structlens.designsystem

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.inter_medium
import io.github.jerrycode777.structlens.resources.inter_regular
import io.github.jerrycode777.structlens.resources.inter_semibold
import io.github.jerrycode777.structlens.resources.jetbrains_mono_medium
import io.github.jerrycode777.structlens.resources.space_grotesk_medium
import io.github.jerrycode777.structlens.resources.space_grotesk_semibold
import org.jetbrains.compose.resources.Font

/** Space Grotesk: headings and numbers. */
@Composable
private fun headingFontFamily(): FontFamily =
    FontFamily(
        Font(Res.font.space_grotesk_medium, FontWeight.Medium),
        Font(Res.font.space_grotesk_semibold, FontWeight.SemiBold),
    )

/** Inter: everything people read. */
@Composable
private fun bodyFontFamily(): FontFamily =
    FontFamily(
        Font(Res.font.inter_regular, FontWeight.Normal),
        Font(Res.font.inter_medium, FontWeight.Medium),
        Font(Res.font.inter_semibold, FontWeight.SemiBold),
    )

/** JetBrains Mono: ids, sources and drawing labels. */
@Composable
private fun monoFontFamily(): FontFamily = FontFamily(Font(Res.font.jetbrains_mono_medium, FontWeight.Medium))

/**
 * Maps the type scale of the design onto Material slots, so plain Material components pick up the
 * right fonts too. Sizes are "font size / line height" in sp.
 */
@Composable
internal fun structLensTypography(): Typography {
    val heading = headingFontFamily()
    val body = bodyFontFamily()
    val mono = monoFontFamily()

    fun heading(
        size: Int,
        lineHeight: Int,
        tracking: Double,
    ) = TextStyle(
        fontFamily = heading,
        fontWeight = FontWeight.SemiBold,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        letterSpacing = tracking.sp,
    )

    fun body(
        weight: FontWeight,
        size: Int,
        lineHeight: Int,
    ) = TextStyle(fontFamily = body, fontWeight = weight, fontSize = size.sp, lineHeight = lineHeight.sp)

    return Typography(
        displaySmall = heading(34, 40, -0.8),
        headlineMedium = heading(30, 36, -0.6),
        headlineSmall = heading(28, 34, -0.5),
        titleLarge = heading(20, 26, -0.2),
        titleMedium = body(FontWeight.SemiBold, 17, 22),
        titleSmall = body(FontWeight.Medium, 15, 21),
        bodyLarge = body(FontWeight.Normal, 15, 22),
        bodyMedium = body(FontWeight.Normal, 14, 20),
        bodySmall = body(FontWeight.Normal, 13, 19),
        labelLarge = body(FontWeight.SemiBold, 16, 20),
        labelMedium = body(FontWeight.Medium, 13, 18),
        labelSmall =
            TextStyle(
                fontFamily = mono,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                letterSpacing = 0.6.sp,
            ),
    )
}

/**
 * Styles of the design that Material has no slot for, derived from the nearest slot so they keep
 * the same font family.
 */
object StructLensType {
    /** Screen titles one step below a headline: "Settings", the report title on phones. 26 / 32. */
    val Typography.screenTitle: TextStyle
        get() = headlineSmall.copy(fontSize = 26.sp, lineHeight = 32.sp)

    /** Heading of a section inside a card: "Why it matters". Inter 600, 13. */
    val Typography.sectionTitle: TextStyle
        get() = labelMedium.copy(fontWeight = FontWeight.SemiBold)

    /** Disclaimers and footnotes. 12 / 18. */
    val Typography.footnote: TextStyle
        get() = bodySmall.copy(fontSize = 12.sp, lineHeight = 18.sp)

    /** Lead paragraph under a headline on the safety screen. 16 / 24. */
    val Typography.lead: TextStyle
        get() = bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp)

    /** The overall priority on its ink card. Space Grotesk 600, 22. */
    val Typography.priorityHeadline: TextStyle
        get() = titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.3).sp)
}
