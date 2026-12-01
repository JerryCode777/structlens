package io.github.jerrycode777.structlens.features.building

import io.github.jerrycode777.structlens.core.domain.ElementType
import kotlin.math.cos
import kotlin.math.sin

/** What a face of the mesh belongs to, which decides how it is drawn. */
internal enum class Surface {
    /** An outside wall of one storey. */
    WALL,

    /** The top of one storey: the roof, or a floor that shows when the storeys are lifted apart. */
    TOP,

    /** A side of the block below the ground. It is never drawn as seen. */
    FOUNDATION,

    /** A side or the top of the neighbouring building. */
    NEIGHBOUR,

    /** A side or the top of the load declared on the roof. */
    LOAD,
}

/** The side of the building a wall face is on, named as someone in the street sees it. */
internal enum class Side(
    val normal: Vec3,
) {
    FRONT(Vec3.FRONT),
    BACK(Vec3.BACK),
    RIGHT(Vec3.RIGHT),
    LEFT(Vec3.LEFT),
}

/**
 * One flat four-sided piece of the sketch. [corners] go bottom-left, bottom-right, top-right,
 * top-left as seen from outside, so textures and openings can be placed across it.
 */
internal data class Face(
    val corners: List<Vec3>,
    val normal: Vec3,
    val surface: Surface,
    /** The storey this face belongs to and is lifted with, or -1 for what stays on the ground. */
    val storey: Int = -1,
    val side: Side? = null,
    /** True for the storey the owner declared as added later. */
    val added: Boolean = false,
    /** True for the one wall face that carries the opening where a support was declared removed. */
    val hasOpening: Boolean = false,
    /** True for a wall face that shows a window once the walls were photographed. */
    val hasWindow: Boolean = false,
    /** True for a front wall face of a ground floor declared open: it is drawn as a bay, not as a wall. */
    val isOpenBay: Boolean = false,
    /**
     * Which of the four edges are outlines of the building, in the order bottom, right, top, left.
     * An edge shared with the next cell of the same wall or roof is not one: the grid of the
     * footprint is a way to build the shape, not something the building has.
     */
    val outline: List<Boolean> = ALL_EDGES,
) {
    /** The point of the face at [u] across and [v] up, both from 0 to 1. */
    fun at(
        u: Float,
        v: Float,
    ): Vec3 {
        val bottom = corners[0] + (corners[1] - corners[0]) * u
        val top = corners[3] + (corners[2] - corners[3]) * u
        return bottom + (top - bottom) * v
    }

    val center: Vec3
        get() = at(0.5f, 0.5f)

    companion object {
        val ALL_EDGES = listOf(true, true, true, true)
    }
}

/** Where a finding is pinned in the world, and which way the surface under it faces. */
internal data class PinAnchor(
    val position: Vec3,
    val normal: Vec3,
    /** The storey the anchor is lifted with, or -1 when it stays on the ground. */
    val storey: Int,
)

/**
 * The scene as geometry: every face, where each finding is pinned, and how large it all is. Built
 * once per scene; the camera and the animations are applied later, to a mesh that does not change.
 */
internal class SceneMesh(
    val faces: List<Face>,
    val anchors: List<PinAnchor>,
    /** Half the width (x) and half the depth (z) of the footprint, in world units. */
    val halfWidth: Float,
    val halfDepth: Float,
    val storeys: Int,
    /** Half the side of the ground plane. */
    val groundHalf: Float,
    /**
     * Radius of an upright cylinder around the building and a little ground: however the sketch is
     * turned, the building stays inside it, so the fit does not change while it turns.
     */
    val horizontalRadius: Float,
    /** Height above the roof taken by what stands on it, such as a declared load. */
    val extraTop: Float,
) {
    /** The lowest and the highest point that can be drawn when the storeys are lifted apart by [explode]. */
    fun verticalRange(explode: Float): ClosedFloatingPointRange<Float> =
        -FOUNDATION_DEPTH..(storeys + (storeys - 1) * EXPLODE_GAP * explode + extraTop)

    /** Half the height the building takes on the view plane at [pitch], in world units. */
    fun viewHalfHeight(
        pitch: Float,
        explode: Float,
    ): Float {
        val range = verticalRange(explode)
        return (range.endInclusive - range.start) / 2f * cos(pitch) + horizontalRadius * sin(pitch)
    }

    /**
     * Width over height of the picture that fits this building from the default view: wide for a
     * low building, so a one-storey home does not sit under empty space, and never narrower or
     * wider than a card can use.
     */
    val aspect: Float
        get() =
            (
                horizontalRadius /
                    viewHalfHeight(
                        SketchCamera.DEFAULT_PITCH,
                        explode = 0f,
                    )
            ).coerceIn(MIN_ASPECT, MAX_ASPECT)

    companion object {
        /** Side of a footprint cell in world units; a storey is one unit high. */
        const val CELL = 0.8f
        const val FOUNDATION_DEPTH = 0.42f
        const val GROUND_MARGIN = 1.1f

        /** Ground kept in view around the building, for its shadow and what stands beside it. */
        const val VIEW_MARGIN = 0.3f
        const val MIN_ASPECT = 1.1f
        const val MAX_ASPECT = 1.7f

        /** How far apart the storeys are lifted when the sketch is fully exploded. */
        const val EXPLODE_GAP = 0.55f
        const val NEIGHBOUR_GAP = 0.1f
        const val NEIGHBOUR_WIDTH = 1.5f
        const val NEIGHBOUR_HEIGHT_RATIO = 0.9f
        const val LOAD_SIZE = 0.44f
        const val LOAD_HEIGHT = 0.36f

        fun of(scene: BuildingScene): SceneMesh {
            val footprint = scene.footprint
            val storeys = scene.drawnStoreys
            val halfWidth = (footprint.maxX - footprint.minX + 1) * CELL / 2f
            val halfDepth = (footprint.maxZ - footprint.minZ + 1) * CELL / 2f

            fun x(cellX: Int) = (cellX - footprint.minX) * CELL - halfWidth

            fun z(cellZ: Int) = (cellZ - footprint.minZ) * CELL - halfDepth

            val faces = mutableListOf<Face>()
            // The opening goes on the right-most cell of the front row, on the ground storey.
            val openingCell = footprint.cells.filter { it.z == footprint.maxZ }.maxByOrNull { it.x }
            val withOpening = SceneFeature.OPENING_WHERE_SUPPORT_WAS_REMOVED in scene.features
            val openGround = SceneFeature.OPEN_GROUND_FLOOR in scene.features
            for (storey in 0 until storeys) {
                val added = scene.topStoreyAdded && storey == storeys - 1
                val y0 = storey.toFloat()
                val y1 = y0 + 1f
                for (cell in footprint.cells.sortedWith(compareBy({ it.z }, { it.x }))) {
                    val x0 = x(cell.x)
                    val x1 = x0 + CELL
                    val z0 = z(cell.z)
                    val z1 = z0 + CELL

                    /** True when the wall on [side] carries on into the cell [dx], [dz] away. */
                    fun continues(
                        outward: FootprintCell,
                        dx: Int,
                        dz: Int,
                    ) = FootprintCell(cell.x + dx, cell.z + dz) in footprint &&
                        FootprintCell(outward.x + dx, outward.z + dz) !in footprint

                    fun wall(
                        side: Side,
                        neighbour: FootprintCell,
                        a: Vec3,
                        b: Vec3,
                        towardsA: Pair<Int, Int>,
                    ) {
                        if (neighbour in footprint) return
                        val (dx, dz) = towardsA
                        // A ground floor declared open is open along its whole front; one more opening adds nothing.
                        val bay = openGround && storey == 0 && side == Side.FRONT
                        val opening = !bay && withOpening && storey == 0 && side == Side.FRONT && cell == openingCell
                        faces +=
                            Face(
                                corners = listOf(a, b, b.copy(y = y1), a.copy(y = y1)),
                                normal = side.normal,
                                surface = Surface.WALL,
                                storey = storey,
                                side = side,
                                added = added,
                                hasOpening = opening,
                                // Every other cell, so the windows read as openings and not as a pattern.
                                hasWindow = !opening && !bay && !added && (cell.x + cell.z + storey) % 2 == 0,
                                isOpenBay = bay,
                                outline =
                                    listOf(true, !continues(neighbour, -dx, -dz), true, !continues(neighbour, dx, dz)),
                            )
                    }
                    wall(Side.FRONT, FootprintCell(cell.x, cell.z + 1), Vec3(x0, y0, z1), Vec3(x1, y0, z1), -1 to 0)
                    wall(Side.BACK, FootprintCell(cell.x, cell.z - 1), Vec3(x1, y0, z0), Vec3(x0, y0, z0), 1 to 0)
                    wall(Side.RIGHT, FootprintCell(cell.x + 1, cell.z), Vec3(x1, y0, z1), Vec3(x1, y0, z0), 0 to 1)
                    wall(Side.LEFT, FootprintCell(cell.x - 1, cell.z), Vec3(x0, y0, z0), Vec3(x0, y0, z1), 0 to -1)
                    faces +=
                        Face(
                            corners = listOf(Vec3(x0, y1, z1), Vec3(x1, y1, z1), Vec3(x1, y1, z0), Vec3(x0, y1, z0)),
                            normal = Vec3.UP,
                            surface = Surface.TOP,
                            storey = storey,
                            added = added,
                            outline =
                                listOf(
                                    FootprintCell(cell.x, cell.z + 1) !in footprint,
                                    FootprintCell(cell.x + 1, cell.z) !in footprint,
                                    FootprintCell(cell.x, cell.z - 1) !in footprint,
                                    FootprintCell(cell.x - 1, cell.z) !in footprint,
                                ),
                        )
                }
            }
            faces +=
                box(
                    Surface.FOUNDATION,
                    -halfWidth,
                    halfWidth,
                    -FOUNDATION_DEPTH,
                    0f,
                    -halfDepth,
                    halfDepth,
                    top = false,
                )
            val height = storeys.toFloat()
            if (SceneFeature.NEIGHBOUR_CLOSE_BY in scene.features) {
                val from = halfWidth + NEIGHBOUR_GAP
                faces +=
                    box(
                        Surface.NEIGHBOUR,
                        from,
                        from + NEIGHBOUR_WIDTH,
                        0f,
                        height * NEIGHBOUR_HEIGHT_RATIO,
                        -halfDepth,
                        halfDepth,
                    )
            }
            if (SceneFeature.ADDED_LOAD_ON_TOP in scene.features) {
                // Towards the back-left corner of the roof, clear of the pins that sit on its middle.
                val cx = -halfWidth + CELL / 2f
                val cz = -halfDepth + CELL / 2f
                faces +=
                    box(
                        Surface.LOAD,
                        cx - LOAD_SIZE / 2f,
                        cx + LOAD_SIZE / 2f,
                        height,
                        height + LOAD_HEIGHT,
                        cz - LOAD_SIZE / 2f,
                        cz + LOAD_SIZE / 2f,
                        storey = storeys - 1,
                    )
            }
            val groundHalf = maxOf(halfWidth, halfDepth) + GROUND_MARGIN
            return SceneMesh(
                faces = faces,
                anchors = scene.pins.map { anchorOf(it.element, halfWidth, halfDepth, storeys) },
                halfWidth = halfWidth,
                halfDepth = halfDepth,
                storeys = storeys,
                groundHalf = groundHalf,
                horizontalRadius = Vec3(halfWidth, 0f, halfDepth).length + VIEW_MARGIN,
                extraTop = if (SceneFeature.ADDED_LOAD_ON_TOP in scene.features) LOAD_HEIGHT else 0f,
            )
        }

        /** The faces of a box seen from outside; [top] is left out for a block that has nothing above ground. */
        private fun box(
            surface: Surface,
            x0: Float,
            x1: Float,
            y0: Float,
            y1: Float,
            z0: Float,
            z1: Float,
            top: Boolean = true,
            storey: Int = -1,
        ): List<Face> =
            listOfNotNull(
                Face(
                    listOf(Vec3(x0, y0, z1), Vec3(x1, y0, z1), Vec3(x1, y1, z1), Vec3(x0, y1, z1)),
                    Vec3.FRONT,
                    surface,
                    storey,
                    Side.FRONT,
                ),
                Face(
                    listOf(Vec3(x1, y0, z0), Vec3(x0, y0, z0), Vec3(x0, y1, z0), Vec3(x1, y1, z0)),
                    Vec3.BACK,
                    surface,
                    storey,
                    Side.BACK,
                ),
                Face(
                    listOf(Vec3(x1, y0, z1), Vec3(x1, y0, z0), Vec3(x1, y1, z0), Vec3(x1, y1, z1)),
                    Vec3.RIGHT,
                    surface,
                    storey,
                    Side.RIGHT,
                ),
                Face(
                    listOf(Vec3(x0, y0, z0), Vec3(x0, y0, z1), Vec3(x0, y1, z1), Vec3(x0, y1, z0)),
                    Vec3.LEFT,
                    surface,
                    storey,
                    Side.LEFT,
                ),
                Face(
                    listOf(Vec3(x0, y1, z1), Vec3(x1, y1, z1), Vec3(x1, y1, z0), Vec3(x0, y1, z0)),
                    Vec3.UP,
                    surface,
                    storey,
                ).takeIf {
                    top
                },
            )

        /**
         * Where a finding about [element] is pinned. Each element has its own place, so a pin says
         * roughly which part the finding is about; it does not say where on that part.
         */
        private fun anchorOf(
            element: ElementType,
            halfWidth: Float,
            halfDepth: Float,
            storeys: Int,
        ): PinAnchor {
            val top = storeys - 1
            val corner = Vec3(1f, 0f, 1f).normalized()
            return when (element) {
                ElementType.FACADE -> {
                    PinAnchor(Vec3(-halfWidth * 0.35f, 0.55f, halfDepth), Vec3.FRONT, 0)
                }

                ElementType.WALL -> {
                    PinAnchor(Vec3(halfWidth, 0.5f, -halfDepth * 0.2f), Vec3.RIGHT, 0)
                }

                ElementType.COLUMN -> {
                    PinAnchor(Vec3(halfWidth, 0.3f, halfDepth), corner, 0)
                }

                ElementType.BEAM -> {
                    PinAnchor(Vec3(halfWidth * 0.35f, 1f, halfDepth), Vec3.FRONT, 0)
                }

                ElementType.JOINT -> {
                    PinAnchor(Vec3(-halfWidth, 1f, halfDepth), Vec3(-1f, 0f, 1f).normalized(), 0)
                }

                ElementType.EXPANSION -> {
                    PinAnchor(Vec3(halfWidth * 0.1f, top + 0.55f, halfDepth), Vec3.FRONT, top)
                }

                ElementType.ADJACENT_BUILDING -> {
                    PinAnchor(
                        Vec3(halfWidth, top + 0.7f, halfDepth * 0.4f),
                        Vec3.RIGHT,
                        top,
                    )
                }

                ElementType.FOUNDATION -> {
                    PinAnchor(Vec3(0f, -FOUNDATION_DEPTH / 2f, halfDepth), Vec3.FRONT, -1)
                }

                ElementType.SLAB -> {
                    PinAnchor(Vec3(-halfWidth * 0.3f, storeys.toFloat(), 0f), Vec3.UP, top)
                }

                ElementType.NON_STRUCTURAL -> {
                    PinAnchor(
                        Vec3(halfWidth * 0.5f, storeys.toFloat(), -halfDepth * 0.4f),
                        Vec3.UP,
                        top,
                    )
                }

                ElementType.WHOLE_BUILDING -> {
                    PinAnchor(
                        Vec3(halfWidth * 0.2f, storeys.toFloat(), halfDepth * 0.3f),
                        Vec3.UP,
                        top,
                    )
                }
            }
        }
    }
}
