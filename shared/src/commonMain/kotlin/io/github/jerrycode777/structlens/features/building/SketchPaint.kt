package io.github.jerrycode777.structlens.features.building

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.designsystem.StructLensPalette
import io.github.jerrycode777.structlens.designsystem.StructLensTheme

/**
 * The colours of the sketch for one theme. Light and dark are two designs, not one inverted: in
 * the light theme the building is white paper with blue-grey shade, in the dark theme it is a lit
 * volume on a dark ground.
 */
@Immutable
internal data class SketchPaint(
    val wallLit: Color,
    val wallShade: Color,
    val roofLit: Color,
    /** Crisp edge of something seen. */
    val edge: Color,
    /** Dashed edge of something unknown. */
    val ghostEdge: Color,
    val ground: Color,
    val grid: Color,
    val shadow: Color,
    val amber: Color,
    val amberLit: Color,
    val amberShade: Color,
    val glass: Color,
    /** What shows through an opening: the dark inside. */
    val hollow: Color,
    val label: Color,
    val palette: StructLensPalette,
) {
    /** The wall colour for a face that receives [light], tinted by the [material] where one is known. */
    fun wall(
        light: Float,
        material: ConstructionMaterial?,
    ): Color {
        val base = lerp(wallShade, wallLit, light)
        return when (material) {
            ConstructionMaterial.CONFINED_MASONRY, ConstructionMaterial.UNREINFORCED_MASONRY -> {
                lerp(
                    base,
                    BRICK,
                    BRICK_TINT,
                )
            }

            ConstructionMaterial.ADOBE -> {
                lerp(base, ADOBE, ADOBE_TINT)
            }

            ConstructionMaterial.TIMBER -> {
                lerp(base, TIMBER, TIMBER_TINT)
            }

            else -> {
                base
            }
        }
    }

    private companion object {
        val BRICK = Color(0xFFC0623E)
        val ADOBE = Color(0xFFC79A5B)
        val TIMBER = Color(0xFF8A5A2B)
        const val BRICK_TINT = 0.16f
        const val ADOBE_TINT = 0.24f
        const val TIMBER_TINT = 0.22f
    }
}

@Composable
internal fun sketchPaint(): SketchPaint {
    val palette = StructLensTheme.palette
    val scheme = MaterialTheme.colorScheme
    val amber = palette.caution.accent
    return if (StructLensTheme.isDark) {
        SketchPaint(
            wallLit = Color(0xFF41567F),
            wallShade = Color(0xFF18243F),
            roofLit = Color(0xFF4B6190),
            edge = palette.drawingLine,
            ghostEdge = palette.drawingUnknownLine,
            ground = Color(0xFF14213B),
            grid = Color(0xFF2B3C60),
            shadow = Color(0xFF000000).copy(alpha = 0.38f),
            amber = amber,
            amberLit = Color(0xFF6B5216),
            amberShade = Color(0xFF3A2C0E),
            glass = Color(0xFF8FB2FF),
            hollow = Color(0xFF060C18),
            label = scheme.onSurfaceVariant,
            palette = palette,
        )
    } else {
        SketchPaint(
            wallLit = Color(0xFFFFFFFF),
            wallShade = Color(0xFFC3CEE0),
            roofLit = Color(0xFFF1F4F9),
            edge = palette.drawingLine,
            ghostEdge = palette.drawingUnknownLine,
            ground = Color(0xFFE7ECF4),
            grid = Color(0xFFC7D1E1),
            shadow = Color(0xFF0B1B33).copy(alpha = 0.13f),
            amber = amber,
            amberLit = Color(0xFFFFF1CF),
            amberShade = Color(0xFFF2D38A),
            glass = Color(0xFFCFE0FF),
            hollow = Color(0xFF3B4558),
            label = scheme.onSurfaceVariant,
            palette = palette,
        )
    }
}
