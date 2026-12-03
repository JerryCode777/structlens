package io.github.jerrycode777.structlens.features.building.scene3d

import kotlin.math.hypot

/** What a layer of the model is. Layers are stacked and never share a height, which is what orders them. */
internal enum class LayerKind {
    /** A floor: the pad under the ground storey, a slab between storeys, or the lid on the top storey. */
    FLOOR,

    /** The walls, columns and openings of one storey. */
    WALLS,

    /** A roof that rises above the lid. */
    ROOF,
}

/**
 * One layer of the model, ready to be painted: its polygons in flat arrays and the tree that orders
 * them. Built once; nothing in it changes while the model is turned, lifted apart or built up.
 */
internal class LayerMesh(
    val kind: LayerKind,
    /** The storey the layer belongs to and is lifted with, counted from 0. The roof belongs to the top one. */
    val storey: Int,
    /** The height the layer stands on, which is also where it grows from while it is built. */
    val yBase: Float,
    val yTop: Float,
    root: BspNode?,
) {
    val polyCount: Int

    /** Where the corners of polygon i start in [xyz], in points; polygon i has start[i + 1] - start[i] corners. */
    val start: IntArray
    val xyz: FloatArray
    val edges: IntArray
    val surface: Array<Surface>
    val shade: FloatArray

    /** The unit normal of each polygon, three numbers each. */
    val normal: FloatArray

    /** Where the lines of polygon i start in [lines], in lines. */
    val lineStart: IntArray
    val lines: FloatArray
    private val nodePlane: FloatArray
    private val nodeFirst: IntArray
    private val nodeCount: IntArray
    private val nodeFront: IntArray
    private val nodeBack: IntArray
    private val stack: IntArray

    init {
        val nodes = ArrayList<BspNode>()
        val index = HashMap<BspNode, Int>()
        val pending = ArrayDeque<BspNode>()
        root?.let(pending::add)
        while (pending.isNotEmpty()) {
            val node = pending.removeLast()
            index[node] = nodes.size
            nodes += node
            node.front?.let(pending::add)
            node.back?.let(pending::add)
        }
        val polys = nodes.flatMap { it.polys }
        polyCount = polys.size
        start = IntArray(polyCount + 1)
        lineStart = IntArray(polyCount + 1)
        edges = IntArray(polyCount)
        shade = FloatArray(polyCount)
        normal = FloatArray(polyCount * 3)
        surface = Array(polyCount) { polys[it].surface }
        var corners = 0
        var lineCount = 0
        polys.forEachIndexed { at, poly ->
            start[at] = corners
            lineStart[at] = lineCount
            corners += poly.size
            lineCount += (poly.lines?.size ?: 0) / LINE_FLOATS
            edges[at] = poly.edges
            shade[at] = poly.shade
            normal[3 * at] = poly.nx
            normal[3 * at + 1] = poly.ny
            normal[3 * at + 2] = poly.nz
        }
        start[polyCount] = corners
        lineStart[polyCount] = lineCount
        xyz = FloatArray(corners * 3)
        lines = FloatArray(lineCount * LINE_FLOATS)
        polys.forEachIndexed { at, poly ->
            poly.xyz.copyInto(xyz, start[at] * 3)
            poly.lines?.copyInto(lines, lineStart[at] * LINE_FLOATS)
        }
        nodePlane = FloatArray(nodes.size * 4)
        nodeFirst = IntArray(nodes.size)
        nodeCount = IntArray(nodes.size)
        nodeFront = IntArray(nodes.size)
        nodeBack = IntArray(nodes.size)
        var first = 0
        nodes.forEachIndexed { at, node ->
            nodePlane[4 * at] = node.nx
            nodePlane[4 * at + 1] = node.ny
            nodePlane[4 * at + 2] = node.nz
            nodePlane[4 * at + 3] = node.d
            nodeFirst[at] = first
            nodeCount[at] = node.polys.size
            first += node.polys.size
            nodeFront[at] = node.front?.let(index::getValue) ?: -1
            nodeBack[at] = node.back?.let(index::getValue) ?: -1
        }
        stack = IntArray(2 * nodes.size + 2)
    }

    val cornerCount: Int get() = start[polyCount]
    val lineCount: Int get() = lineStart[polyCount]

    /**
     * Writes the polygons of this layer into [out], from the farthest to the nearest as seen from
     * the eye at ([ex], [ey], [ez]) in the layer's own coordinates, and returns how many there are.
     * Allocates nothing.
     */
    fun order(
        ex: Float,
        ey: Float,
        ez: Float,
        out: IntArray,
    ): Int {
        if (nodeFirst.isEmpty()) return 0
        var written = 0
        var top = 0
        stack[top++] = 0
        stack[top++] = 0
        while (top > 0) {
            val visited = stack[--top]
            val node = stack[--top]
            val inFront =
                nodePlane[4 * node] * ex + nodePlane[4 * node + 1] * ey + nodePlane[4 * node + 2] * ez -
                    nodePlane[4 * node + 3] > 0f
            if (visited == 0) {
                // What is on the far side of the plane first, then the plane, then the near side.
                stack[top++] = node
                stack[top++] = 1
                val far = if (inFront) nodeBack[node] else nodeFront[node]
                if (far >= 0) {
                    stack[top++] = far
                    stack[top++] = 0
                }
            } else {
                for (poly in nodeFirst[node] until nodeFirst[node] + nodeCount[node]) out[written++] = poly
                val near = if (inFront) nodeFront[node] else nodeBack[node]
                if (near >= 0) {
                    stack[top++] = near
                    stack[top++] = 0
                }
            }
        }
        return written
    }
}

/**
 * The whole model as geometry. Layers go from the ground up: the floor of a storey, then its walls,
 * and so on, then the lid and what rises above it. Built once for a [BuildingModelSpec].
 */
internal class ModelMesh(
    val spec: BuildingModelSpec,
    val layers: List<LayerMesh>,
    /** The outline the floors are cut to: the plan's outline grown by half a wall. */
    val floorOutline: List<P2>,
    /** The height of the top of the highest layer, with the storeys stacked. */
    val height: Float,
) {
    val minX: Float = floorOutline.minOf { it.x }
    val maxX: Float = floorOutline.maxOf { it.x }
    val minZ: Float = floorOutline.minOf { it.z }
    val maxZ: Float = floorOutline.maxOf { it.z }

    /** The radius of an upright cylinder around the building, about the origin. */
    val horizontalRadius: Float = floorOutline.maxOf { hypot(it.x, it.z) }

    val polyCount: Int = layers.sumOf { it.polyCount }
    val maxLayerPolys: Int = layers.maxOfOrNull { it.polyCount } ?: 0
    val maxLayerCorners: Int = layers.maxOfOrNull { it.cornerCount } ?: 0
    val maxLayerLines: Int = layers.maxOfOrNull { it.lineCount } ?: 0

    /** The height of the floor of [storey], counted from 0, with the storeys stacked. */
    fun floorHeight(storey: Int): Float = BASE_HEIGHT + storey * STOREY_HEIGHT

    companion object {
        /** The height of a storey from floor to floor. A drawing convention: no answer declares a height. */
        const val STOREY_HEIGHT = 2.8f
        const val SLAB_THICKNESS = 0.22f

        /** The height of the pad the building stands on. */
        const val BASE_HEIGHT = 0.2f
        const val EXTERIOR_HALF = 0.13f
        const val INTERIOR_HALF = 0.075f
        const val COLUMN_HALF = 0.2f

        /** The height of a window's sill and of the top of every opening above the floor. A drawing convention. */
        const val SILL = 0.95f
        const val LINTEL = 2.1f
    }
}
