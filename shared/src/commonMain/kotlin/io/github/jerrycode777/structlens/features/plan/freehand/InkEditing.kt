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
