package io.github.jerrycode777.structlens.features.game.scene3d

import androidx.compose.ui.graphics.drawscope.DrawScope

/*
 * The 3D view's faces and outlines drawn as one list of triangles, in one call, instead of a path for
 * each: on a tablet the work of a frame is then a loop over arrays the painter keeps, and not a few
 * thousand paths handed to the canvas one by one.
 */

/**
 * Triangles to draw at once: two numbers for each corner in [positions], its colour as ARGB in
 * [colors], three corners to a triangle. The arrays grow as they must and are kept from frame to frame.
 */
internal class TriangleBatch {
    var positions = FloatArray(INITIAL * 2)
        private set
    var colors = IntArray(INITIAL)
        private set

    /** How many corners are in it. */
    var count = 0
        private set

    fun clear() {
        count = 0
    }

    /** One triangle, all one [argb] colour. */
    fun triangle(
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
        cx: Float,
        cy: Float,
        argb: Int,
    ) {
        if (count + 3 > colors.size) grow()
        val p = count * 2
        positions[p] = ax
        positions[p + 1] = ay
        positions[p + 2] = bx
        positions[p + 3] = by
        positions[p + 4] = cx
        positions[p + 5] = cy
        colors[count] = argb
        colors[count + 1] = argb
        colors[count + 2] = argb
        count += 3
    }

    /** A convex polygon of [corners] points, two numbers each in [points], as a fan from its first corner. */
    fun polygon(
        points: FloatArray,
        corners: Int,
        argb: Int,
    ) {
        for (index in 1 until corners - 1) {
            triangle(
                points[0],
                points[1],
                points[2 * index],
                points[2 * index + 1],
                points[2 * index + 2],
                points[2 * index + 3],
                argb,
            )
        }
    }

    /** A line from ([ax], [ay]) to ([bx], [by]), [width] wide, as a thin quad running a half width past each end. */
    fun line(
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
        width: Float,
        argb: Int,
    ) {
        val dx = bx - ax
        val dy = by - ay
        val length = kotlin.math.sqrt(dx * dx + dy * dy)
        if (length <= 0f) return
        val half = width / 2
        val ux = dx / length * half
        val uy = dy / length * half
        // Across the line, and along it past each end, so the lines of a face meet at its corners.
        val nx = -uy
        val ny = ux
        val x0 = ax - ux
        val y0 = ay - uy
        val x1 = bx + ux
        val y1 = by + uy
        triangle(x0 + nx, y0 + ny, x1 + nx, y1 + ny, x1 - nx, y1 - ny, argb)
        triangle(x0 + nx, y0 + ny, x1 - nx, y1 - ny, x0 - nx, y0 - ny, argb)
    }

    private fun grow() {
        val size = colors.size * 2
        positions = positions.copyOf(size * 2)
        colors = colors.copyOf(size)
    }

    private companion object {
        const val INITIAL = 4_096
    }
}

/** True where this platform's canvas draws a list of triangles in one call; elsewhere every face is a path. */
internal expect val canDrawTriangles: Boolean

/** Draws the triangles of [batch] in one call, each corner in its own colour, blended over what is there. */
internal expect fun DrawScope.drawTriangles(batch: TriangleBatch)
