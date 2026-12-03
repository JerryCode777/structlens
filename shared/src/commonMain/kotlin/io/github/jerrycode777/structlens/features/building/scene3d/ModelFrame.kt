package io.github.jerrycode777.structlens.features.building.scene3d

/**
 * One projected view of a [ModelMesh]: every polygon that faces the eye, from the farthest to the
 * nearest, with where its corners land on the picture. The arrays are made once and filled again
 * for each frame, so drawing a frame allocates nothing.
 *
 * Each layer can be moved before it is projected: lifted ([lift]), grown from its base ([rise],
 * from 0 to 1) and faded ([alpha]). That is all the animations of the model need.
 */
internal class ModelFrame(
    val mesh: ModelMesh,
) {
    private val layerCount = mesh.layers.size

    /** How far each layer is lifted above its place, in world units. */
    val lift = FloatArray(layerCount)

    /** How much of its height each layer has, from its base: 0 is flat, 1 is whole. */
    val rise = FloatArray(layerCount) { 1f }

    /** How solid each layer is drawn: 0 leaves it out. */
    val alpha = FloatArray(layerCount) { 1f }

    /** Polygons to draw, in drawing order. */
    var count = 0
        private set

    /** The layer and the polygon in that layer of each drawn polygon. */
    val drawLayer = IntArray(mesh.polyCount)
    val drawPoly = IntArray(mesh.polyCount)

    /** Where the corners of drawn polygon i start in [points], in points. */
    val pointStart = IntArray(mesh.polyCount + 1)
    val points = FloatArray(2 * mesh.layers.sumOf { it.cornerCount })

    /** Where the lines of drawn polygon i start in [linePoints], in lines; four numbers for each line. */
    val lineStart = IntArray(mesh.polyCount + 1)
    val linePoints = FloatArray(4 * mesh.layers.sumOf { it.lineCount })

    private val layerOrder = IntArray(layerCount)
    private val polyOrder = IntArray(mesh.maxLayerPolys)

    /** The height the top of the model has right now, with every lift and rise applied. */
    fun top(): Float {
        var top = 0f
        for (index in 0 until layerCount) {
            if (alpha[index] <= HIDDEN) continue
            val layer = mesh.layers[index]
            top = maxOf(top, layer.yBase + (layer.yTop - layer.yBase) * rise[index] + lift[index])
        }
        return top
    }

    /** Where a point at height [y] of layer [index] is right now. */
    fun placed(
        index: Int,
        y: Float,
    ): Float {
        val layer = mesh.layers[index]
        return layer.yBase + (y - layer.yBase) * rise[index] + lift[index]
    }

    /** Projects the mesh as [view] sees it. */
    fun update(view: Viewpoint) {
        var drawn = 0
        var point = 0
        var line = 0
        val layers = orderLayers(view.eyeY)
        for (position in 0 until layers) {
            val index = layerOrder[position]
            val layer = mesh.layers[index]
            val grown = rise[index]
            val lifted = lift[index]
            val base = layer.yBase
            // The eye as the layer sees it before it was lifted and grown: the order is the same there.
            val eyeY = base + (view.eyeY - lifted - base) / grown
            val polys = layer.order(view.eyeX, eyeY, view.eyeZ, polyOrder)
            for (at in 0 until polys) {
                val poly = polyOrder[at]
                val first = layer.start[poly]
                val end = layer.start[poly + 1]
                if (!layer.surface[poly].isTwoSided) {
                    val facing =
                        layer.normal[3 * poly] * (view.eyeX - layer.xyz[3 * first]) +
                            layer.normal[3 * poly + 1] * (eyeY - layer.xyz[3 * first + 1]) +
                            layer.normal[3 * poly + 2] * (view.eyeZ - layer.xyz[3 * first + 2])
                    if (facing <= 0f) continue
                }
                val startPoint = point
                var visible = true
                for (corner in first until end) {
                    val x = layer.xyz[3 * corner]
                    val y = base + (layer.xyz[3 * corner + 1] - base) * grown + lifted
                    val z = layer.xyz[3 * corner + 2]
                    if (view.depth(x, y, z) < Viewpoint.NEAR) {
                        visible = false
                        break
                    }
                    points[2 * point] = view.screenX(x, y, z)
                    points[2 * point + 1] = view.screenY(x, y, z)
                    point++
                }
                if (!visible) {
                    point = startPoint
                    continue
                }
                drawLayer[drawn] = index
                drawPoly[drawn] = poly
                pointStart[drawn] = startPoint
                lineStart[drawn] = line
                for (drawnLine in layer.lineStart[poly] until layer.lineStart[poly + 1]) {
                    val from = drawnLine * LINE_FLOATS
                    for (end2 in 0..1) {
                        val x = layer.lines[from + 3 * end2]
                        val y = base + (layer.lines[from + 3 * end2 + 1] - base) * grown + lifted
                        val z = layer.lines[from + 3 * end2 + 2]
                        linePoints[4 * line + 2 * end2] = view.screenX(x, y, z)
                        linePoints[4 * line + 2 * end2 + 1] = view.screenY(x, y, z)
                    }
                    line++
                }
                drawn++
            }
        }
        pointStart[drawn] = point
        lineStart[drawn] = line
        count = drawn
    }

    /**
     * Writes the layers to draw into [layerOrder], farthest first, and returns how many. Layers
     * never share a height, so the eye's own height orders them: what is below the eye from the
     * ground up, then what is above it from the top down, then the layer the eye is level with.
     */
    private fun orderLayers(eyeY: Float): Int {
        var level = -1
        for (index in 0 until layerCount) {
            if (alpha[index] <= HIDDEN || rise[index] <= FLAT) continue
            val layer = mesh.layers[index]
            if (layer.yBase + (layer.yTop - layer.yBase) * rise[index] + lift[index] >= eyeY) {
                level = index
                break
            }
        }
        var written = 0
        for (index in 0 until layerCount) {
            if (alpha[index] <= HIDDEN || rise[index] <= FLAT) continue
            if (level < 0 || index < level) layerOrder[written++] = index
        }
        if (level >= 0) {
            for (index in layerCount - 1 downTo level + 1) {
                if (alpha[index] <= HIDDEN || rise[index] <= FLAT) continue
                layerOrder[written++] = index
            }
            layerOrder[written++] = level
        }
        return written
    }

    /**
     * The drawn polygon under the point ([x], [y]) of the picture that is nearest to the eye, as an
     * index into the drawing order, or -1 when the point is on none.
     */
    fun pick(
        x: Float,
        y: Float,
    ): Int {
        for (drawn in count - 1 downTo 0) {
            val first = pointStart[drawn]
            val end = pointStart[drawn + 1]
            var inside = false
            var previous = end - 1
            for (corner in first until end) {
                val ax = points[2 * corner]
                val ay = points[2 * corner + 1]
                val bx = points[2 * previous]
                val by = points[2 * previous + 1]
                if ((ay > y) != (by > y) && x < ax + (y - ay) / (by - ay) * (bx - ax)) inside = !inside
                previous = corner
            }
            if (inside) return drawn
        }
        return -1
    }

    fun surfaceAt(drawn: Int): Surface = mesh.layers[drawLayer[drawn]].surface[drawPoly[drawn]]

    private companion object {
        const val HIDDEN = 0.01f
        const val FLAT = 0.002f
    }
}
