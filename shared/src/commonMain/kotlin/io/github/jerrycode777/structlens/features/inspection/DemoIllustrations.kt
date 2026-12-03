package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.designsystem.StructLensTheme

/**
 * Drawings that stand in for the photographs of the synthetic demo case. They are drawn on screen
 * in the app's drawing language (solid ink for what is there, dashed amber for the added storey,
 * accent color for the sign a finding is about) and are never files: nothing here can be stored,
 * exported or sent to an AI provider, and they are always captioned as illustrations, not photos.
 */
internal enum class DemoIllustration {
    /** Front of a two-storey house whose upper floor was added later. */
    FACADE,

    /** A wall with a diagonal crack running from a window corner towards the floor. */
    WALL_CRACK,

    /** The base of a column with reinforcing bars exposed. */
    COLUMN_BASE,

    // Neutral drawings for the other demo cases: what the photograph is of, with no sign drawn on it.
    // A marker on the photograph says where a finding points; the drawing does not repeat it.
    SKETCH_FACADE_ONE,
    SKETCH_FACADE_TWO,
    SKETCH_FACADE_THREE,
    SKETCH_FACADE_FOUR,
    SKETCH_FACADE_FIVE,
    SKETCH_WALL,
    SKETCH_COLUMN,
    SKETCH_BEAM,
    SKETCH_JOINT,
    SKETCH_EXPANSION,
    SKETCH_NEIGHBOUR,
    SKETCH_TIMBER_HOUSE,
    SKETCH_TIMBER_POST,
    SKETCH_TIMBER_WALL,
    ;

    companion object {
        private const val DEMO_SCHEME = "demo://"

        /** The illustration for a piece of demo evidence, or null for anything that is a real photo. */
        fun of(evidence: Evidence): DemoIllustration? =
            when (evidence.uri.removePrefix(DEMO_SCHEME).takeIf { evidence.uri.startsWith(DEMO_SCHEME) }) {
                "facade" -> FACADE
                "wall" -> WALL_CRACK
                "column" -> COLUMN_BASE
                "sketch/facade-one" -> SKETCH_FACADE_ONE
                "sketch/facade-two" -> SKETCH_FACADE_TWO
                "sketch/facade-three" -> SKETCH_FACADE_THREE
                "sketch/facade-four" -> SKETCH_FACADE_FOUR
                "sketch/facade-five" -> SKETCH_FACADE_FIVE
                "sketch/wall" -> SKETCH_WALL
                "sketch/column" -> SKETCH_COLUMN
                "sketch/beam" -> SKETCH_BEAM
                "sketch/joint" -> SKETCH_JOINT
                "sketch/expansion" -> SKETCH_EXPANSION
                "sketch/neighbour" -> SKETCH_NEIGHBOUR
                "sketch/timber-house" -> SKETCH_TIMBER_HOUSE
                "sketch/timber-post" -> SKETCH_TIMBER_POST
                "sketch/timber-wall" -> SKETCH_TIMBER_WALL
                else -> null
            }
    }
}

@Immutable
internal class IllustrationColors(
    val paper: Color,
    val grid: Color,
    val ink: Color,
    val unknown: Color,
    val fill: Color,
    val glass: Color,
    val added: Color,
    val addedFill: Color,
    val crack: Color,
)

/** Draws [illustration] in a 4:3 frame that crops to fill or fits whole, like a photo would. */
@Composable
internal fun DemoIllustrationImage(
    illustration: DemoIllustration,
    contentScale: ContentScale,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = StructLensTheme.palette
    val colors =
        IllustrationColors(
            paper = scheme.surface,
            grid = scheme.surfaceVariant,
            ink = palette.drawingLine,
            unknown = palette.drawingUnknownLine,
            fill = scheme.surfaceVariant,
            glass = scheme.primaryContainer,
            added = palette.caution.accent,
            addedFill = palette.caution.container,
            crack = palette.investigate.accent,
        )
    Canvas(modifier.clipToBounds()) {
        drawRect(colors.paper)
        val horizontal = size.width / FRAME_WIDTH
        val vertical = size.height / FRAME_HEIGHT
        val scale = if (contentScale == ContentScale.Crop) maxOf(horizontal, vertical) else minOf(horizontal, vertical)
        val origin = Offset((size.width - FRAME_WIDTH * scale) / 2, (size.height - FRAME_HEIGHT * scale) / 2)
        val pen = Pen(this, origin, scale, colors)
        pen.grid()
        when (illustration) {
            DemoIllustration.FACADE -> pen.facade()
            DemoIllustration.WALL_CRACK -> pen.wallCrack()
            DemoIllustration.COLUMN_BASE -> pen.columnBase()
            DemoIllustration.SKETCH_FACADE_ONE -> pen.plainFacade(storeys = 1)
            DemoIllustration.SKETCH_FACADE_TWO -> pen.plainFacade(storeys = 2)
            DemoIllustration.SKETCH_FACADE_THREE -> pen.plainFacade(storeys = 3)
            DemoIllustration.SKETCH_FACADE_FOUR -> pen.plainFacade(storeys = 4)
            DemoIllustration.SKETCH_FACADE_FIVE -> pen.plainFacade(storeys = 5)
            DemoIllustration.SKETCH_WALL -> pen.plainWall()
            DemoIllustration.SKETCH_COLUMN -> pen.plainColumn()
            DemoIllustration.SKETCH_BEAM -> pen.plainBeam()
            DemoIllustration.SKETCH_JOINT -> pen.plainJoint()
            DemoIllustration.SKETCH_EXPANSION -> pen.plainExpansion()
            DemoIllustration.SKETCH_NEIGHBOUR -> pen.plainNeighbour()
            DemoIllustration.SKETCH_TIMBER_HOUSE -> pen.timberHouse()
            DemoIllustration.SKETCH_TIMBER_POST -> pen.timberPost()
            DemoIllustration.SKETCH_TIMBER_WALL -> pen.timberWall()
        }
    }
}

internal const val FRAME_WIDTH = 400f
internal const val FRAME_HEIGHT = 300f
private const val GRID_STEP = 20f
private const val LINE = 2f
internal const val HEAVY = 7f

/** Drawing helpers in frame units (400 x 300), scaled and placed for the current canvas. */
internal class Pen(
    val scope: DrawScope,
    private val origin: Offset,
    private val scale: Float,
    val colors: IllustrationColors,
) {
    private fun at(
        x: Float,
        y: Float,
    ) = Offset(origin.x + x * scale, origin.y + y * scale)

    private fun stroke(
        width: Float = LINE,
        dash: Float? = null,
    ) = Stroke(
        width = width * scale,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
        pathEffect = dash?.let { PathEffect.dashPathEffect(floatArrayOf(it * scale, it * scale)) },
    )

    fun line(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        color: Color = colors.ink,
        width: Float = LINE,
        dash: Float? = null,
    ) = scope.drawLine(
        color = color,
        start = at(x1, y1),
        end = at(x2, y2),
        strokeWidth = width * scale,
        cap = StrokeCap.Round,
        pathEffect = dash?.let { PathEffect.dashPathEffect(floatArrayOf(it * scale, it * scale)) },
    )

    fun box(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        fill: Color?,
        outline: Color = colors.ink,
        dash: Float? = null,
    ) {
        val size = Size(width * scale, height * scale)
        if (fill != null) scope.drawRect(fill, at(x, y), size)
        scope.drawRect(outline, at(x, y), size, style = stroke(dash = dash))
    }

    fun path(
        vararg points: Pair<Float, Float>,
        closed: Boolean = false,
    ) = Path().apply {
        points.forEachIndexed { index, (x, y) ->
            val point = at(x, y)
            if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
        }
        if (closed) close()
    }

    /** Drafting-paper grid behind every illustration. */
    fun grid() {
        var x = 0f
        while (x <= FRAME_WIDTH) {
            scope.drawLine(colors.grid, at(x, 0f), at(x, FRAME_HEIGHT), scale)
            x += GRID_STEP
        }
        var y = 0f
        while (y <= FRAME_HEIGHT) {
            scope.drawLine(colors.grid, at(0f, y), at(FRAME_WIDTH, y), scale)
            y += GRID_STEP
        }
    }

    /** Front elevation: a solid ground floor with columns, and a dashed amber upper floor added later. */
    fun facade() {
        // Upper storey: added later, so dashed amber like on the building sketch.
        box(70f, 50f, 260f, 90f, fill = colors.addedFill, outline = colors.added, dash = 7f)
        box(105f, 78f, 44f, 38f, fill = null, outline = colors.added, dash = 5f)
        box(251f, 78f, 44f, 38f, fill = null, outline = colors.added, dash = 5f)
        // Ground storey: original construction.
        box(70f, 140f, 260f, 100f, fill = colors.fill)
        line(70f, 140f, 330f, 140f, width = HEAVY)
        listOf(74f, 158f, 242f, 326f).forEach { x -> line(x, 144f, x, 240f, width = HEAVY) }
        box(92f, 168f, 48f, 40f, fill = colors.glass)
        box(180f, 176f, 40f, 64f, fill = colors.paper)
        box(260f, 168f, 48f, 40f, fill = colors.glass)
        // Ground line and the unknown foundation under it.
        line(30f, 240f, 370f, 240f, width = 3f)
        box(70f, 248f, 260f, 22f, fill = null, outline = colors.unknown, dash = 6f)
    }

    /** A wall with a window and a diagonal crack from its lower corner towards the floor. */
    fun wallCrack() {
        box(40f, 40f, 320f, 210f, fill = colors.fill)
        line(20f, 250f, 380f, 250f, width = 3f)
        box(190f, 80f, 96f, 76f, fill = colors.glass)
        line(238f, 80f, 238f, 156f)
        line(190f, 118f, 286f, 118f)
        // The crack: an irregular line, in the color of "investigate further".
        scope.drawPath(
            path(
                190f to 156f,
                176f to 166f,
                168f to 180f,
                150f to 190f,
                142f to 206f,
                122f to 216f,
                112f to 234f,
                96f to 250f,
            ),
            colors.crack,
            style = stroke(width = 3.5f),
        )
        scope.drawPath(path(150f to 190f, 136f to 188f, 128f to 194f), colors.crack, style = stroke(width = 2f))
    }

    /** A column on its footing, with the concrete cover lost at the base and bars showing. */
    fun columnBase() {
        box(20f, 30f, 110f, 210f, fill = colors.fill)
        box(270f, 30f, 110f, 210f, fill = colors.fill)
        // The column itself.
        box(160f, 20f, 80f, 220f, fill = colors.paper)
        line(160f, 20f, 160f, 240f, width = 3f)
        line(240f, 20f, 240f, 240f, width = 3f)
        // Lost cover: an irregular opening near the base.
        val opening =
            path(
                166f to 178f,
                182f to 166f,
                204f to 172f,
                222f to 162f,
                236f to 176f,
                236f to 236f,
                166f to 236f,
                closed = true,
            )
        scope.drawPath(opening, colors.addedFill)
        scope.drawPath(opening, colors.added, style = stroke(width = 2f))
        // Exposed reinforcement: vertical bars and two ties.
        listOf(178f, 200f, 222f).forEach { x -> line(x, 176f, x, 236f, color = colors.added, width = 4f) }
        line(172f, 196f, 230f, 196f, color = colors.added, width = 2.5f)
        line(172f, 220f, 230f, 220f, color = colors.added, width = 2.5f)
        // Floor line and the unknown footing below.
        line(10f, 240f, 390f, 240f, width = 3f)
        box(130f, 248f, 140f, 26f, fill = null, outline = colors.unknown, dash = 6f)
    }
}
