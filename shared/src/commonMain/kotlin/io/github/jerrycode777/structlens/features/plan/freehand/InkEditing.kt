package io.github.jerrycode777.structlens.features.plan.freehand

/**
 * [drawing] without what the eraser touches at [point]: every stroke that passes within [radius],
 * every word placed there, and the street marker if it is there. The eraser removes whole strokes,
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
    )

private fun InkStroke.passesWithin(
    point: InkPoint,
    radius: Float,
): Boolean {
    val path = outline
    if (path.size == 1) return path.single().distanceTo(point) <= radius
    return path.zipWithNext().any { (a, b) -> distanceToSegment(point, a, b) <= radius }
}

/** One thing on the drawing that can be picked up: a stroke or a word, by its place in its list. */
sealed interface InkTarget {
    data class Stroke(
        val index: Int,
    ) : InkTarget

    data class Word(
        val index: Int,
    ) : InkTarget
}

/**
 * What a tap at [point] picks up, reaching [radius] around it: a word before a stroke, and of two
 * that overlap the one drawn last, which is the one on top. Null on empty paper.
 */
fun InkDrawing.targetAt(
    point: InkPoint,
    radius: Float,
): InkTarget? {
    labels.indices
        .reversed()
        .firstOrNull { labels[it].at.distanceTo(point) <= radius + LABEL_REACH }
        ?.let { return InkTarget.Word(it) }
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
    }
}

/** This drawing without [target]. */
fun InkDrawing.without(target: InkTarget): InkDrawing =
    when (target) {
        is InkTarget.Stroke -> copy(strokes = strokes.filterIndexed { index, _ -> index != target.index })
        is InkTarget.Word -> copy(labels = labels.filterIndexed { index, _ -> index != target.index })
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
    }
}
