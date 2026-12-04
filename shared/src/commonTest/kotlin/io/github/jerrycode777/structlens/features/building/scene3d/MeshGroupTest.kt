package io.github.jerrycode777.structlens.features.building.scene3d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The group a mesh's maker gives its polygons stays on every piece the BSP cuts them into, and a
 * polygon made without one has none: the building model, which gives none, is drawn as before.
 */
class MeshGroupTest {
    private val square = listOf(P2(0f, 0f), P2(1f, 0f), P2(1f, 1f), P2(0f, 1f))

    @Test
    fun aBoxBuiltIntoAListCarriesItsGroupOnEveryFace() {
        val polys = ArrayList<MeshPoly>()
        box(polys, square, 0f, 2f, Surface.COLUMN, storey = 0, withUnderside = true, group = 7)

        assertEquals(6, polys.size)
        assertTrue(polys.all { it.group == 7 })
        // Without a group nothing changes from before: -1.
        val plain = ArrayList<MeshPoly>()
        box(plain, square, 0f, 2f, Surface.COLUMN, storey = 0)
        assertEquals(5, plain.size)
        assertTrue(plain.all { it.group == -1 })
    }

    @Test
    fun aPolygonCutInTwoKeepsItsGroupOnBothHalves() {
        val face = vertical(P2(0f, 0f), P2(2f, 0f), 0f, 1f, ALL_EDGES, Surface.WALL, 0, group = 3)
        // A plane across the middle of the face: x = 1.
        val (front, back) = split(face, 1f, 0f, 0f, 1f)

        assertEquals(3, assertNotNull(front).group)
        assertEquals(3, assertNotNull(back).group)
    }

    @Test
    fun theTreeKeepsEveryGroupItWasGiven() {
        val polys = ArrayList<MeshPoly>()
        box(polys, square, 0f, 1f, Surface.COLUMN, 0, group = 1)
        box(polys, square.map { P2(it.x + 0.5f, it.z + 0.5f) }, 0.5f, 1.5f, Surface.SLAB, 0, group = 2)
        val tree = assertNotNull(buildBsp(polys))

        val seen = mutableSetOf<Int>()

        fun walk(node: BspNode?) {
            if (node == null) return
            node.polys.forEach { seen += it.group }
            walk(node.front)
            walk(node.back)
        }
        walk(tree)
        assertEquals(setOf(1, 2), seen)
    }
}
