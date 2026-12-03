package io.github.jerrycode777.structlens.core.location

import kotlin.math.max
import kotlin.math.min

/** A box on the drawing, in the units of the drawing area. */
data class MapRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2
    val centerY: Float get() = (top + bottom) / 2
}

/**
 * How the map is looked at: magnified [scale] times and moved by ([offsetX], [offsetY]). A place the
 * projection draws at (x, y) is shown at (x * scale + offsetX, y * scale + offsetY). A scale of 1
 * with no offset is the whole country as [PeruMapProjection] fits it.
 *
 * Pure numbers, so zooming, panning and finding what is under a finger are tested without a screen.
 */
data class MapViewport(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
) {
    val isZoomed: Boolean get() = scale > 1f + ZOOM_EPSILON

    fun screenX(x: Float): Float = x * scale + offsetX

    fun screenY(y: Float): Float = y * scale + offsetY

    /** The opposite of [screenX]: where on the unzoomed drawing a screen position is. */
    fun baseX(screenX: Float): Float = (screenX - offsetX) / scale

    fun baseY(screenY: Float): Float = (screenY - offsetY) / scale

    /**
     * Magnified by [factor] around the screen point ([focusX], [focusY]), which stays under the
     * finger, and kept inside a drawing area of [width] by [height].
     */
    fun zoomedBy(
        factor: Float,
        focusX: Float,
        focusY: Float,
        width: Float,
        height: Float,
    ): MapViewport {
        val next = (scale * factor).coerceIn(MIN_SCALE, MAX_SCALE)
        val applied = next / scale
        return MapViewport(next, focusX - (focusX - offsetX) * applied, focusY - (focusY - offsetY) * applied)
            .clampedTo(width, height)
    }

    /** Moved by ([dx], [dy]) on screen, and kept inside the drawing area. */
    fun pannedBy(
        dx: Float,
        dy: Float,
        width: Float,
        height: Float,
    ): MapViewport = copy(offsetX = offsetX + dx, offsetY = offsetY + dy).clampedTo(width, height)

    /**
     * Never shows beyond the edge of the drawing: the magnified drawing always covers the whole
     * area, so panning stops at its borders and a scale of 1 has nowhere to go.
     */
    fun clampedTo(
        width: Float,
        height: Float,
    ): MapViewport {
        val bounded = scale.coerceIn(MIN_SCALE, MAX_SCALE)
        return MapViewport(
            scale = bounded,
            offsetX = offsetX.coerceIn(min(0f, width - width * bounded), 0f),
            offsetY = offsetY.coerceIn(min(0f, height - height * bounded), 0f),
        )
    }

    companion object {
        const val MIN_SCALE = 1f
        const val MAX_SCALE = 6f
        private const val ZOOM_EPSILON = 0.01f

        /** The whole country. */
        val WHOLE = MapViewport()

        /**
         * The view that shows [target], a box on the unzoomed drawing, as large as it fits in the
         * area with [margin] around it, centred, and never magnified more than [maxScale].
         */
        fun fitting(
            target: MapRect,
            width: Float,
            height: Float,
            margin: Float,
            maxScale: Float = MAX_SCALE,
        ): MapViewport {
            val roomX = max(1f, width - 2 * margin)
            val roomY = max(1f, height - 2 * margin)
            val scale =
                min(roomX / max(target.width, 1f), roomY / max(target.height, 1f)).coerceIn(MIN_SCALE, maxScale)
            return MapViewport(scale, width / 2 - target.centerX * scale, height / 2 - target.centerY * scale)
                .clampedTo(width, height)
        }
    }
}

/**
 * The department a touch at ([screenX], [screenY]) means while the map is looked at through
 * [viewport]. The touch is taken back to the unzoomed drawing and from there to a place; the
 * tolerance for a touch just off the coast is given on screen, so it is the same finger-width at
 * any magnification.
 */
fun PeruMapProjection.departmentAtScreen(
    screenX: Float,
    screenY: Float,
    viewport: MapViewport,
    toleranceOnScreen: Float,
): PeruDepartment? {
    val place = pointAt(viewport.baseX(screenX), viewport.baseY(screenY))
    val toleranceDegrees = toleranceOnScreen / (unitsPerDegree * viewport.scale)
    return PeruMap.departmentNear(place, toleranceDegrees.toDouble())
}

/** The box that holds [outline] on the unzoomed drawing. */
fun PeruMapProjection.boundsOf(outline: DepartmentOutline): MapRect =
    MapRect(
        left = outline.ring.minOf { x(it) },
        top = outline.ring.minOf { y(it) },
        right = outline.ring.maxOf { x(it) },
        bottom = outline.ring.maxOf { y(it) },
    )
