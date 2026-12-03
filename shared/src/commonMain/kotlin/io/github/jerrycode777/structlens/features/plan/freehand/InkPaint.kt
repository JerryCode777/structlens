package io.github.jerrycode777.structlens.features.plan.freehand

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin

/** The colours of the whiteboard. Ink is the drawing line of the rest of the app; nothing is colour-coded. */
internal class InkColors(
    val paper: Color,
    val dot: Color,
    val ink: Color,
    val faint: Color,
    val accent: Color,
    val label: Color,
)

/**
 * Dots every [BOARD_DOT_SPACING] canvas units, as far as the view shows. Zoomed out, every second
 * dot is left out, and then every fourth, so the paper never turns grey.
 */
internal fun DrawScope.drawDotGrid(
    view: CanvasView,
    color: Color,
    radius: Float,
    minimumGap: Float,
) {
    var spacing = BOARD_DOT_SPACING
    while (spacing * view.scale < minimumGap) spacing *= 2
    val topLeft = view.toCanvas(0f, 0f)
    val bottomRight = view.toCanvas(size.width, size.height)
    val firstColumn = floor(topLeft.x / spacing).toInt()
    val lastColumn = ceil(bottomRight.x / spacing).toInt()
    val firstRow = floor(topLeft.y / spacing).toInt()
    val lastRow = ceil(bottomRight.y / spacing).toInt()
    for (column in firstColumn..lastColumn) {
        for (row in firstRow..lastRow) {
            val at = view.toScreen(InkPoint(column * spacing, row * spacing))
            drawCircle(color, radius, Offset(at.x, at.y))
        }
    }
}

/**
 * Draws one stroke. A pen stroke is a curve through the points the hand left. A line, a rectangle
 * and a tidied shape are drawn the way a careful hand would: each side twice, slightly bowed and
 * not quite ending in the same place, so that exact shapes sit well beside freehand ones. The bow
 * depends only on the stroke, so it never flickers from frame to frame.
 */
internal fun DrawScope.drawInkStroke(
    stroke: InkStroke,
    view: CanvasView,
    color: Color,
    width: Float,
    alpha: Float = 1f,
) {
    val points = stroke.outline
    if (points.isEmpty()) return
    val style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val exact = stroke.tool != InkTool.PEN || (stroke.isClosed && points.size <= MAX_SKETCHED_CORNERS)
    if (!exact) {
        drawPath(curveThrough(points.map(view::toScreen)), color, alpha, style)
        return
    }
    points.zipWithNext().forEachIndexed { index, (from, to) ->
        for (pass in 0 until SKETCH_PASSES) {
            val seed = from.x * 0.37f + from.y * 0.73f + to.x * 0.19f + to.y * 0.53f + index + pass * 7.1f
            drawPath(
                sketchedSide(from, to, view, seed),
                color,
                alpha * (
                    if (pass ==
                        0
                    ) {
                        1f
                    } else {
                        SECOND_PASS_ALPHA
                    }
                ),
                style,
            )
        }
    }
}

/** A smooth curve through [points]: quadratic curves that meet at the middle of each pair. */
private fun curveThrough(points: List<InkPoint>): Path =
    Path().apply {
        val first = points.first()
        moveTo(first.x, first.y)
        if (points.size == 1) {
            lineTo(first.x + 0.01f, first.y)
            return@apply
        }
        for (index in 1 until points.lastIndex) {
            val current = points[index]
            val next = points[index + 1]
            quadraticTo(current.x, current.y, (current.x + next.x) / 2, (current.y + next.y) / 2)
        }
        val last = points.last()
        lineTo(last.x, last.y)
    }

/** One side from [from] to [to], bowed a little to one side and with its ends nudged, by [seed]. */
private fun sketchedSide(
    from: InkPoint,
    to: InkPoint,
    view: CanvasView,
    seed: Float,
): Path {
    val length = from.distanceTo(to).coerceAtLeast(1f)
    // The wobble is in canvas units, so it grows with the drawing when zoomed in, like a real line.
    val wobble = (length * SKETCH_BOW_SHARE).coerceAtMost(SKETCH_MAX_BOW)
    val normal = InkPoint(-(to.y - from.y) / length, (to.x - from.x) / length)
    val start = view.toScreen(from + normal * (sin(seed) * SKETCH_END_NUDGE))
    val end = view.toScreen(to + normal * (sin(seed * 1.9f) * SKETCH_END_NUDGE))
    val middle = view.toScreen((from + to) * 0.5f + normal * (sin(seed * 3.1f) * wobble))
    return Path().apply {
        moveTo(start.x, start.y)
        quadraticTo(middle.x, middle.y, end.x, end.y)
    }
}

internal const val BOARD_DOT_SPACING = 24f
private const val MAX_SKETCHED_CORNERS = 24
private const val SKETCH_PASSES = 2
private const val SECOND_PASS_ALPHA = 0.55f
private const val SKETCH_BOW_SHARE = 0.012f
private const val SKETCH_MAX_BOW = 2.4f
private const val SKETCH_END_NUDGE = 1.1f
