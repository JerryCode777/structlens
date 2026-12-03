package io.github.jerrycode777.structlens.features.plan.freehand

import io.github.jerrycode777.structlens.core.domain.PlanSymbolKind
import kotlin.math.hypot

/** A point of the whiteboard, in canvas units: device-independent pixels at zoom 1, y downwards. */
data class InkPoint(
    val x: Float,
    val y: Float,
) {
    fun distanceTo(other: InkPoint): Float = hypot(x - other.x, y - other.y)

    operator fun plus(other: InkPoint) = InkPoint(x + other.x, y + other.y)

    operator fun minus(other: InkPoint) = InkPoint(x - other.x, y - other.y)

    operator fun times(factor: Float) = InkPoint(x * factor, y * factor)
}

/** How a stroke was made. A pen stroke is the path of the hand; a line and a rectangle are exact. */
enum class InkTool { PEN, LINE, RECT }

/**
 * One stroke. A pen stroke is the smoothed path of the hand; a line is its two ends; a rectangle is
 * its four corners in order. A pen stroke whose last point equals its first is a closed shape.
 */
data class InkStroke(
    val points: List<InkPoint>,
    val tool: InkTool = InkTool.PEN,
) {
    /** True when the stroke comes back to where it started. A rectangle always does. */
    val isClosed: Boolean
        get() = tool == InkTool.RECT || (points.size > 2 && points.first() == points.last())

    /** The points to draw through, with a rectangle's first corner repeated at the end. */
    val outline: List<InkPoint>
        get() = if (tool == InkTool.RECT && points.isNotEmpty()) points + points.first() else points
}

/** A short word written on the drawing, such as "kitchen". */
data class InkLabel(
    val text: String,
    val at: InkPoint,
) {
    companion object {
        const val MAX_LENGTH = 40

        /** [text] as a label: one line, trimmed and capped, or null when nothing is left. */
        fun textOf(text: String): String? =
            text
                .replace(Regex("[\\s\\p{Cntrl}]+"), " ")
                .trim()
                .take(MAX_LENGTH)
                .ifEmpty { null }
    }
}

/** A stamp put on the drawing: what it stands for and where. It has no size and no direction. */
data class InkSymbol(
    val kind: PlanSymbolKind,
    val at: InkPoint,
)

/**
 * A measure line from [a] to [b] and the length its owner typed on it, or null while it has none.
 * The number is the owner's word: nothing is measured from the drawing.
 */
data class InkMeasure(
    val a: InkPoint,
    val b: InkPoint,
    val metres: Double? = null,
) {
    val middle: InkPoint get() = (a + b) * 0.5f

    /** Where the length is written: beside the middle of the line, [away] from it, above or to the left. */
    fun labelPlace(away: Float): InkPoint {
        val length = a.distanceTo(b)
        if (length == 0f) return middle
        var across = InkPoint(-(b.y - a.y) / length, (b.x - a.x) / length)
        if (across.y > 0f || (across.y == 0f && across.x > 0f)) across *= -1f
        return middle + across * away
    }
}

/** Everything drawn on the whiteboard: the strokes, the words, the stamps, the measure lines, and where the street is. */
data class InkDrawing(
    val strokes: List<InkStroke> = emptyList(),
    val labels: List<InkLabel> = emptyList(),
    /** The side of the drawing that faces the street, marked by the owner, or null. */
    val front: InkPoint? = null,
    val symbols: List<InkSymbol> = emptyList(),
    val measures: List<InkMeasure> = emptyList(),
) {
    val isEmpty: Boolean
        get() = strokes.isEmpty() && labels.isEmpty() && front == null && symbols.isEmpty() && measures.isEmpty()

    /** How many things are on the page, of every kind. */
    val pieces: Int get() = strokes.size + labels.size + symbols.size + measures.size

    /** The box around everything drawn, or null when nothing is. */
    fun bounds(): InkBounds? {
        val points =
            strokes.flatMap { it.points } + labels.map { it.at } + listOfNotNull(front) +
                symbols.map { it.at } + measures.flatMap { listOf(it.a, it.b) }
        if (points.isEmpty()) return null
        return InkBounds(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })
    }
}

data class InkBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centre: InkPoint get() = InkPoint((left + right) / 2, (top + bottom) / 2)
}

/** Total length of the path through [points]. */
internal fun pathLength(points: List<InkPoint>): Float = points.zipWithNext { a, b -> a.distanceTo(b) }.sum()

/** Distance from [point] to the segment from [start] to [end]. */
internal fun distanceToSegment(
    point: InkPoint,
    start: InkPoint,
    end: InkPoint,
): Float {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val lengthSquared = dx * dx + dy * dy
    val along =
        if (lengthSquared ==
            0f
        ) {
            0f
        } else {
            (((point.x - start.x) * dx + (point.y - start.y) * dy) / lengthSquared).coerceIn(0f, 1f)
        }
    return hypot(point.x - (start.x + along * dx), point.y - (start.y + along * dy))
}
