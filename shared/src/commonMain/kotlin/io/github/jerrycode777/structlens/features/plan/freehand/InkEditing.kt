package io.github.jerrycode777.structlens.features.plan.freehand

import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * [drawing] without what the eraser touches at [point]: every stroke and measure line that passes
 * within [radius], every word and stamp placed there, and the street marker if it is there. The eraser removes whole strokes,
 * never a piece of one.
 */
fun erased(
    drawing: InkDrawing,
    point: InkPoint,
    radius: Float,
): InkDrawing =
    drawing.copy(
        strokes = drawing.strokes.filterNot { stroke -> stroke.passesWithin(point, radius) },
        labels = drawing.labels.filterNot { it.at.distanceTo(point) <= radius + LABEL_REACH },
        front = drawing.front?.takeIf { it.distanceTo(point) > radius + LABEL_REACH },
        symbols = drawing.symbols.filterNot { it.at.distanceTo(point) <= radius + LABEL_REACH },
        measures = drawing.measures.filterNot { distanceToSegment(point, it.a, it.b) <= radius },
    )

private fun InkStroke.passesWithin(
    point: InkPoint,
    radius: Float,
): Boolean {
    val path = outline
    if (path.size == 1) return path.single().distanceTo(point) <= radius
    return path.zipWithNext().any { (a, b) -> distanceToSegment(point, a, b) <= radius }
}

/** One thing on the drawing that can be picked up, by its place in its list. */
sealed interface InkTarget {
    data class Stroke(
        val index: Int,
    ) : InkTarget

    data class Word(
        val index: Int,
    ) : InkTarget

    data class Symbol(
        val index: Int,
    ) : InkTarget

    data class Measure(
        val index: Int,
    ) : InkTarget
}

/**
 * What a tap at [point] picks up, reaching [radius] around it: a word, a stamp or a measure line
 * before a stroke, and of two that overlap the one drawn last, which is the one on top. Null on
 * empty paper.
 */
fun InkDrawing.targetAt(
    point: InkPoint,
    radius: Float,
): InkTarget? {
    labels.indices
        .reversed()
        .firstOrNull { labels[it].at.distanceTo(point) <= radius + LABEL_REACH }
        ?.let { return InkTarget.Word(it) }
    symbols.indices
        .reversed()
        .firstOrNull { symbols[it].at.distanceTo(point) <= radius + LABEL_REACH }
        ?.let { return InkTarget.Symbol(it) }
    measures.indices
        .reversed()
        .firstOrNull { distanceToSegment(point, measures[it].a, measures[it].b) <= radius }
        ?.let { return InkTarget.Measure(it) }
    return strokes.indices
        .reversed()
        .firstOrNull { strokes[it].passesWithin(point, radius) }
        ?.let(InkTarget::Stroke)
}

/** True when [target] names something this drawing has. */
fun InkDrawing.has(target: InkTarget): Boolean =
    when (target) {
        is InkTarget.Stroke -> target.index in strokes.indices
        is InkTarget.Word -> target.index in labels.indices
        is InkTarget.Symbol -> target.index in symbols.indices
        is InkTarget.Measure -> target.index in measures.indices
    }

/** This drawing with [target] moved by [by]. Nothing else changes, and nothing changes its shape. */
fun InkDrawing.moved(
    target: InkTarget,
    by: InkPoint,
): InkDrawing {
    if (!has(target)) return this
    return when (target) {
        is InkTarget.Stroke -> {
            copy(
                strokes =
                    strokes.mapIndexed { index, stroke ->
                        if (index == target.index) stroke.copy(points = stroke.points.map { it + by }) else stroke
                    },
            )
        }

        is InkTarget.Word -> {
            copy(
                labels =
                    labels.mapIndexed { index, label ->
                        if (index == target.index) label.copy(at = label.at + by) else label
                    },
            )
        }

        is InkTarget.Symbol -> {
            copy(
                symbols =
                    symbols.mapIndexed { index, it ->
                        if (index ==
                            target.index
                        ) {
                            it.copy(at = it.at + by)
                        } else {
                            it
                        }
                    },
            )
        }

        is InkTarget.Measure -> {
            copy(
                measures =
                    measures.mapIndexed { index, it ->
                        if (index == target.index) it.copy(a = it.a + by, b = it.b + by) else it
                    },
            )
        }
    }
}

/** This drawing without [target]. */
fun InkDrawing.without(target: InkTarget): InkDrawing =
    when (target) {
        is InkTarget.Stroke -> copy(strokes = strokes.filterIndexed { index, _ -> index != target.index })
        is InkTarget.Word -> copy(labels = labels.filterIndexed { index, _ -> index != target.index })
        is InkTarget.Symbol -> copy(symbols = symbols.filterIndexed { index, _ -> index != target.index })
        is InkTarget.Measure -> copy(measures = measures.filterIndexed { index, _ -> index != target.index })
    }

/**
 * This drawing with a copy of [target] set [by] away from it, and the copy as a target: it is the
 * last of its list, so it is on top and is what the hand holds next. Null when there is no such target.
 */
fun InkDrawing.duplicated(
    target: InkTarget,
    by: InkPoint,
): Pair<InkDrawing, InkTarget>? {
    if (!has(target)) return null
    return when (target) {
        is InkTarget.Stroke -> {
            val copyOf = strokes[target.index]
            copy(strokes = strokes + copyOf.copy(points = copyOf.points.map { it + by })) to
                InkTarget.Stroke(strokes.size)
        }

        is InkTarget.Word -> {
            val copyOf = labels[target.index]
            copy(labels = labels + copyOf.copy(at = copyOf.at + by)) to InkTarget.Word(labels.size)
        }

        is InkTarget.Symbol -> {
            val copyOf = symbols[target.index]
            copy(symbols = symbols + copyOf.copy(at = copyOf.at + by)) to InkTarget.Symbol(symbols.size)
        }

        is InkTarget.Measure -> {
            val copyOf = measures[target.index]
            copy(measures = measures + copyOf.copy(a = copyOf.a + by, b = copyOf.b + by)) to
                InkTarget.Measure(measures.size)
        }
    }
}

/** A word and the street marker are small targets: the eraser reaches them from a little farther. */
private const val LABEL_REACH = 10f

/**
 * The steps back and forward of a drawing. Every finished action (a stroke, a pass of the eraser,
 * a word, clearing) is one step. Doing something new after going back drops the steps that were
 * ahead, as everywhere else.
 */
class InkHistory(
    private val limit: Int = DEFAULT_LIMIT,
) {
    private val past = ArrayDeque<InkDrawing>()
    private val future = ArrayDeque<InkDrawing>()

    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    /** Records that the drawing went from [before] to something else. Call it once per finished action. */
    fun record(before: InkDrawing) {
        past.addLast(before)
        if (past.size > limit) past.removeFirst()
        future.clear()
    }

    /** The drawing before the last action, given the [current] one, or null when there is nothing to undo. */
    fun undo(current: InkDrawing): InkDrawing? {
        val previous = past.removeLastOrNull() ?: return null
        future.addLast(current)
        return previous
    }

    /** The drawing that was undone last, given the [current] one, or null when there is nothing to redo. */
    fun redo(current: InkDrawing): InkDrawing? {
        val next = future.removeLastOrNull() ?: return null
        past.addLast(current)
        return next
    }

    companion object {
        const val DEFAULT_LIMIT = 100
    }
}

/**
 * How the whiteboard is looked at: magnified [scale] times and moved by ([offsetX], [offsetY]). A
 * point of the drawing at (x, y) is shown at (x * scale + offsetX, y * scale + offsetY). The canvas
 * has no edges, so nothing here stops panning; only the magnification has limits.
 */
data class CanvasView(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
) {
    fun toScreen(point: InkPoint) = InkPoint(point.x * scale + offsetX, point.y * scale + offsetY)

    fun toCanvas(
        screenX: Float,
        screenY: Float,
    ) = InkPoint((screenX - offsetX) / scale, (screenY - offsetY) / scale)

    /**
     * Magnified by [factor] around the screen point ([focusX], [focusY]), which stays where it is.
     * [unit] is the scale at which the drawing is shown at its natural size (the screen's density);
     * the magnification stays between [MIN_ZOOM] and [MAX_ZOOM] times that.
     */
    fun zoomedBy(
        factor: Float,
        focusX: Float,
        focusY: Float,
        unit: Float = 1f,
    ): CanvasView {
        val next = (scale * factor).coerceIn(MIN_ZOOM * unit, MAX_ZOOM * unit)
        val applied = next / scale
        return CanvasView(next, focusX - (focusX - offsetX) * applied, focusY - (focusY - offsetY) * applied)
    }

    /** How much the drawing is magnified, in percent of its natural size at the scale [unit]. */
    fun zoomPercent(unit: Float = 1f): Int = (scale / unit * PERCENT).roundToInt()

    fun pannedBy(
        dx: Float,
        dy: Float,
    ) = copy(offsetX = offsetX + dx, offsetY = offsetY + dy)

    companion object {
        const val MIN_ZOOM = 0.25f
        const val MAX_ZOOM = 6f

        /**
         * The view that shows [bounds] whole and centred in an area of [width] by [height] with
         * [margin] around it, where [unit] is the scale of the natural size.
         */
        fun fitting(
            bounds: InkBounds,
            width: Float,
            height: Float,
            margin: Float,
            unit: Float = 1f,
        ): CanvasView {
            val scale =
                minOf(
                    (width - 2 * margin) / bounds.width.coerceAtLeast(1f),
                    (height - 2 * margin) / bounds.height.coerceAtLeast(1f),
                ).coerceIn(MIN_ZOOM * unit, FIT_MAX_ZOOM * unit)
            return CanvasView(scale, width / 2 - bounds.centre.x * scale, height / 2 - bounds.centre.y * scale)
        }

        /** Fitting a tiny drawing does not blow it up beyond this. */
        private const val FIT_MAX_ZOOM = 2f
        private const val PERCENT = 100
    }
}

/**
 * What a turn of the wheel by [deltaY] does to the magnification, or null when it does nothing.
 * Away from the hand zooms in, as on a map. The step follows the size of the turn: a mouse sends
 * whole notches and a trackpad a stream of small slides, and one fixed step for each of those made
 * two fingers on a trackpad jump from one end of the zoom to the other. A slide that is only
 * sideways has no vertical part and is not a zoom.
 */
fun wheelZoomFactor(deltaY: Float): Float? {
    if (deltaY == 0f || deltaY.isNaN()) return null
    return WHEEL_ZOOM.pow(-deltaY.coerceIn(-WHEEL_MOST, WHEEL_MOST))
}

/** One notch of a mouse wheel. */
private const val WHEEL_ZOOM = 1.12f

/** The most one event of the wheel counts for, in notches, however fast it was spun. */
private const val WHEEL_MOST = 3f

/** A length as it is written on its measure line: "4", "4.5" or "4.25", never more than two decimals. */
fun metresText(metres: Double): String {
    val hundredths = kotlin.math.round(metres * 100).toLong()
    val whole = hundredths / 100
    val rest = (hundredths % 100).toInt()
    return when {
        rest == 0 -> "$whole"
        rest % 10 == 0 -> "$whole.${rest / 10}"
        else -> "$whole.${rest.toString().padStart(2, '0')}"
    }
}
