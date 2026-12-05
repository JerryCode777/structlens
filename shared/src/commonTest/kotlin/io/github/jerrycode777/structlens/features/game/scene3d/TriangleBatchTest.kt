package io.github.jerrycode777.structlens.features.game.scene3d

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The faces and outlines of the 3D view as one list of triangles. */
class TriangleBatchTest {
    @Test
    fun aPolygonIsAFanOfTrianglesAndALineIsAQuadPastItsEnds() {
        val batch = TriangleBatch()
        val square = floatArrayOf(0f, 0f, 10f, 0f, 10f, 10f, 0f, 10f)
        batch.polygon(square, 4, RED)
        assertEquals(6, batch.count, "a square is two triangles")
        assertEquals(100f, area(batch, 0, 2), 1e-3f)
        batch.clear()
        batch.line(0f, 0f, 10f, 0f, 2f, RED)
        assertEquals(6, batch.count)
        // Two wide, and a half width past each end: 12 long.
        assertEquals(24f, area(batch, 0, 2), 1e-3f)
        assertTrue((0 until batch.count).all { batch.colors[it] == RED })
    }

    @Test
    fun itGrowsAsItMustAndKeepsWhatItHolds() {
        val batch = TriangleBatch()
        repeat(5_000) { batch.triangle(it.toFloat(), 0f, 1f, 1f, 2f, 0f, it) }
        assertEquals(15_000, batch.count)
        assertEquals(4_999f, batch.positions[(15_000 - 3) * 2])
        assertEquals(4_999, batch.colors[15_000 - 1])
    }

    /** The area the triangles from [first] take, [triangles] of them. */
    private fun area(
        batch: TriangleBatch,
        first: Int,
        triangles: Int,
    ): Float {
        var sum = 0f
        for (t in first until first + triangles) {
            val p = batch.positions
            val i = t * 6
            sum += abs((p[i + 2] - p[i]) * (p[i + 5] - p[i + 1]) - (p[i + 4] - p[i]) * (p[i + 3] - p[i + 1])) / 2
        }
        return sum
    }

    private companion object {
        const val RED = 0xFFFF0000.toInt()
    }
}
