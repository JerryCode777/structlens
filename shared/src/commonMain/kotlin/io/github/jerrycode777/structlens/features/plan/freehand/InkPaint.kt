package io.github.jerrycode777.structlens.features.plan.freehand

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import io.github.jerrycode777.structlens.core.domain.PlanSymbolKind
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

/**
 * A stamp, drawn the way plans draw it: a door as its leaf and the arc it swings through, a window
 * as two lines across the wall, a column as a filled square, stairs as a box of treads. [reach] is
 * half its size on screen.
 */
internal fun DrawScope.drawSymbol(
    kind: PlanSymbolKind,
    at: InkPoint,
    view: CanvasView,
    color: Color,
    reach: Float,
    width: Float,
) {
    val on = view.toScreen(at)
    val line = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (kind) {
        PlanSymbolKind.DOOR -> {
            drawLine(
                color,
                Offset(on.x - reach, on.y + reach),
                Offset(on.x - reach, on.y - reach),
                width,
                StrokeCap.Round,
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(on.x - 3 * reach, on.y - reach),
                size = Size(4 * reach, 4 * reach),
                style = line,
            )
        }

        PlanSymbolKind.WINDOW -> {
            val gap = reach * 0.3f
            drawLine(color, Offset(on.x - reach, on.y - gap), Offset(on.x + reach, on.y - gap), width, StrokeCap.Round)
            drawLine(color, Offset(on.x - reach, on.y + gap), Offset(on.x + reach, on.y + gap), width, StrokeCap.Round)
            drawLine(color, Offset(on.x - reach, on.y - gap * 2), Offset(on.x - reach, on.y + gap * 2), width)
            drawLine(color, Offset(on.x + reach, on.y - gap * 2), Offset(on.x + reach, on.y + gap * 2), width)
        }

        PlanSymbolKind.COLUMN -> {
            val half = reach * 0.6f
            drawRect(color, Offset(on.x - half, on.y - half), Size(half * 2, half * 2))
        }

        PlanSymbolKind.STAIRS -> {
            drawRect(color, Offset(on.x - reach, on.y - reach * 0.7f), Size(reach * 2, reach * 1.4f), style = line)
            for (tread in 1..3) {
                val x = on.x - reach + tread * reach / 2
                drawLine(color, Offset(x, on.y - reach * 0.7f), Offset(x, on.y + reach * 0.7f), width)
            }
        }
    }
}

/** A measure line: thin, with a short tick across each end. Its number is written by the caller. */
internal fun DrawScope.drawMeasureLine(
    measure: InkMeasure,
    view: CanvasView,
    color: Color,
    width: Float,
    tick: Float,
) {
    val a = view.toScreen(measure.a)
    val b = view.toScreen(measure.b)
    drawLine(color, Offset(a.x, a.y), Offset(b.x, b.y), width, StrokeCap.Round)
    val length = a.distanceTo(b)
    if (length == 0f) return
    // A unit vector across the line.
    val nx = -(b.y - a.y) / length * tick
    val ny = (b.x - a.x) / length * tick
    for (end in listOf(a, b)) {
        drawLine(color, Offset(end.x - nx, end.y - ny), Offset(end.x + nx, end.y + ny), width, StrokeCap.Round)
    }
}
