package io.github.jerrycode777.structlens.features.game.scene3d

import androidx.compose.ui.graphics.Color
import io.github.jerrycode777.structlens.features.building.scene3d.BspNode
import io.github.jerrycode777.structlens.features.building.scene3d.MeshPoly
import io.github.jerrycode777.structlens.features.building.scene3d.P2
import io.github.jerrycode777.structlens.features.building.scene3d.Surface
import io.github.jerrycode777.structlens.features.building.scene3d.box
import io.github.jerrycode777.structlens.features.building.scene3d.buildBsp
import kotlin.math.abs
import kotlin.math.sqrt

/*
 * The game's building in three dimensions, as solids the view can draw: a box for what stands
 * upright or lies level, a bar for what runs on a slant. It is the game's own, made from the
 * game's parts; it shares the polygons and the drawing order of the building model and nothing
 * else of it.
 *
 * Coordinates are world units: x to the right, y up, z towards the viewer at the start. One cell of
 * the game is one unit.
 */

/** What a solid of the game's building is, which decides how it is drawn. */
internal enum class SolidKind {
    COLUMN,
    BEAM,
    BRACE,
    WALL,
    SLAB,

    /** The weight a floor carries, drawn as blocks of furniture on it. */
    FURNITURE,

    /** The ground the building stands on. */
    GROUND,

    /** A shop front the client keeps open: glass in a bay where no wall may stand. It carries nothing. */
    GLASS,

    /** A footing in the ground under a column, where the level lets one stand. */
    FOOTING,

    /** The trunk of the tree beside the site, and the pole of the flag. */
    TRUNK,

    /** The crown of the tree beside the site. */
    CROWN,

    /** The flag that shows a level has wind. */
    FLAG,

    /** What finishes a building that passed: furniture, books, a garden; drawn in its own [GameSolid.tint]. */
    FINISH,

    /** The walls and the roof of a finished room, in its own tint; drawn faint where they stand between the eye and the room. */
    ENCLOSURE,

    /** The client, in the finished room: their skin, hair and clothes, each in its own tint. */
    FIGURE,
}

/** A point in the world. */
internal data class P3(
    val x: Float,
    val y: Float,
    val z: Float,
)

/** One solid of the scene. [partId] is the game part it stands for, or null for what is not a part (ground, furniture). */
internal sealed interface GameSolid {
    val partId: String?
    val kind: SolidKind

    /** True for a part the level gives, drawn weathered. */
    val given: Boolean

    /** The colour it is drawn in, for what finishes a building; null for the colour of its kind. */
    val tint: Color?

    /** For an [SolidKind.ENCLOSURE] of the room the camera looks into: the middle of that room. */
    val room: P3?

    /** An upright box on the level rectangle [corners], from [y0] to [y1]. */
    data class Block(
        override val partId: String?,
        override val kind: SolidKind,
        val corners: List<P2>,
        val y0: Float,
        val y1: Float,
        override val given: Boolean = false,
        override val tint: Color? = null,
        override val room: P3? = null,
    ) : GameSolid

    /**
     * A flat panel on the four [corners] around it, [thickness] thick across its face: a wall, or a
     * slab. The corners may have been moved by a test; the panel follows them.
     */
    data class Panel(
        override val partId: String?,
        override val kind: SolidKind,
        val corners: List<P3>,
        val thickness: Float,
        override val given: Boolean = false,
        override val tint: Color? = null,
        override val room: P3? = null,
    ) : GameSolid

    /** A bar of square section [width] from [a] to [b], at any slant: a brace, or a beam or column moved by a test. */
    data class Bar(
        override val partId: String?,
        override val kind: SolidKind,
        val a: P3,
        val b: P3,
        val width: Float,
        override val given: Boolean = false,
        override val tint: Color? = null,
        override val room: P3? = null,
    ) : GameSolid
}

/**
 * The solids to draw. [focus], when given, is what the camera frames and turns around: the building,
 * not the ground and the tree around it. Without it, everything is.
 */
internal data class GameScene(
    val solids: List<GameSolid>,
    val focus: List<P3>? = null,
) {
    /** The middle of what is framed, which the camera turns around, and how far it reaches from there. */
    val centre: P3
    val radius: Float

    /** The points the camera fits into the picture. */
    val framed: List<P3> = focus ?: solids.flatMap { it.points() }

    init {
        val points = framed
        if (points.isEmpty()) {
            centre = P3(0f, 0f, 0f)
            radius = 1f
        } else {
            val minX = points.minOf { it.x }
            val maxX = points.maxOf { it.x }
            val minY = points.minOf { it.y }
            val maxY = points.maxOf { it.y }
            val minZ = points.minOf { it.z }
            val maxZ = points.maxOf { it.z }
            centre = P3((minX + maxX) / 2, (minY + maxY) / 2, (minZ + maxZ) / 2)
            val dx = maxX - minX
            val dy = maxY - minY
            val dz = maxZ - minZ
            radius = (sqrt(dx * dx + dy * dy + dz * dz) / 2).coerceAtLeast(1f)
        }
    }
}

private fun GameSolid.points(): List<P3> =
    when (this) {
        is GameSolid.Block -> corners.flatMap { listOf(P3(it.x, y0, it.z), P3(it.x, y1, it.z)) }
        is GameSolid.Bar -> listOf(a, b)
        is GameSolid.Panel -> corners
    }

/** The polygons of [scene] in drawing order, and which solid each polygon came from. */
internal class GameMesh(
    val scene: GameScene,
    /** The BSP of every polygon; [MeshPoly.group] is the index of its solid in [GameScene.solids]. */
    val tree: BspNode?,
    val polygons: Int,
)

/** Builds the mesh of [scene]: pure and deterministic. Grounds and furniture are drawn without an underside. */
internal fun buildGameMesh(scene: GameScene): GameMesh {
    val polys = ArrayList<MeshPoly>()
    scene.solids.forEachIndexed { index, solid ->
        when (solid) {
            is GameSolid.Block -> {
                // An underside is seen only on what stands above the ground with air below it.
                val under = solid.kind == SolidKind.SLAB || solid.kind == SolidKind.BEAM
                box(
                    polys,
                    solid.corners,
                    solid.y0,
                    solid.y1,
                    Surface.SLAB,
                    storey = 0,
                    withUnderside = under,
                    group = index,
                )
            }

            is GameSolid.Bar -> {
                bar(polys, solid.a, solid.b, solid.width, index)
            }

            is GameSolid.Panel -> {
                panel(polys, solid.corners, solid.thickness, index)
            }
        }
    }
    return GameMesh(scene, buildBsp(polys), polys.size)
}

/**
 * A bar of square section [width] from [a] to [b], as its six faces, each looking out of it. The
 * section is turned so that one pair of its faces stays level where the bar is not upright.
 */
private fun bar(
    polys: MutableList<MeshPoly>,
    a: P3,
    b: P3,
    width: Float,
    group: Int,
) {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val dz = b.z - a.z
    val length = sqrt(dx * dx + dy * dy + dz * dz)
    if (length <= 0f) return
    val ux = dx / length
    val uy = dy / length
    val uz = dz / length
    // A side direction: level and across the bar, unless the bar stands upright.
    var sx: Float
    var sy: Float
    var sz: Float
    if (abs(uy) > UPRIGHT) {
        sx = 1f
        sy = 0f
        sz = 0f
    } else {
        sx = -uz
        sy = 0f
        sz = ux
    }
    val sLength = sqrt(sx * sx + sy * sy + sz * sz)
    sx /= sLength
    sy /= sLength
    sz /= sLength
    // The other direction across the bar: u × s.
    val tx = uy * sz - uz * sy
    val ty = uz * sx - ux * sz
    val tz = ux * sy - uy * sx
    val h = width / 2

    fun corner(
        end: P3,
        across: Float,
        along: Float,
    ) = floatArrayOf(
        end.x + (sx * across + tx * along) * h,
        end.y + (sy * across + ty * along) * h,
        end.z + (sz * across + tz * along) * h,
    )
    val ring = listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f)
    val atA = ring.map { (s, t) -> corner(a, s, t) }
    val atB = ring.map { (s, t) -> corner(b, s, t) }
    // The four long faces, and the two ends.
    for (index in ring.indices) {
        val next = (index + 1) % ring.size
        polys += outward(listOf(atA[index], atA[next], atB[next], atB[index]), a, b, group)
    }
    polys += outward(atA.reversed(), a, b, group)
    polys += outward(atB, a, b, group)
}

/**
 * A panel on four [corners] around it, [thickness] thick: its two faces moved apart along the
 * panel's normal, and its four edges between them. Every face looks out of the panel.
 */
private fun panel(
    polys: MutableList<MeshPoly>,
    corners: List<P3>,
    thickness: Float,
    group: Int,
) {
    if (corners.size != PANEL_CORNERS) return
    // The normal of the panel from two of its diagonals, which is steady even when the corners have
    // been moved off one plane.
    val (c0, c1, c2, c3) = corners
    val ax = c2.x - c0.x
    val ay = c2.y - c0.y
    val az = c2.z - c0.z
    val bx = c3.x - c1.x
    val by = c3.y - c1.y
    val bz = c3.z - c1.z
    var nx = ay * bz - az * by
    var ny = az * bx - ax * bz
    var nz = ax * by - ay * bx
    val length = sqrt(nx * nx + ny * ny + nz * nz)
    if (length <= 0f) return
    val middle =
        P3(
            corners.sumOf { it.x.toDouble() }.toFloat() / 4,
            corners.sumOf { it.y.toDouble() }.toFloat() / 4,
            corners.sumOf { it.z.toDouble() }.toFloat() / 4,
        )
    // Corners moved off one plane are set back onto the plane through their middle, square to that
    // normal: every face is then flat, which the depth sort needs to cut by it at all.
    val ux = nx / length
    val uy = ny / length
    val uz = nz / length
    val flat =
        corners.map {
            val off = (it.x - middle.x) * ux + (it.y - middle.y) * uy + (it.z - middle.z) * uz
            P3(it.x - off * ux, it.y - off * uy, it.z - off * uz)
        }
    val h = thickness / 2 / length
    nx *= h
    ny *= h
    nz *= h
    val front = flat.map { floatArrayOf(it.x + nx, it.y + ny, it.z + nz) }
    val back = flat.map { floatArrayOf(it.x - nx, it.y - ny, it.z - nz) }
    polys += outward(front, middle, middle, group)
    polys += outward(back, middle, middle, group)
    for (index in 0 until PANEL_CORNERS) {
        val next = (index + 1) % PANEL_CORNERS
        polys += outward(listOf(front[index], front[next], back[next], back[index]), middle, middle, group)
    }
}

/** A face on [corners], turned so that it looks away from the middle of the bar from [a] to [b]. */
private fun outward(
    corners: List<FloatArray>,
    a: P3,
    b: P3,
    group: Int,
): MeshPoly {
    val xyz = FloatArray(corners.size * 3)
    corners.forEachIndexed { index, point -> point.copyInto(xyz, index * 3) }
    val face = MeshPoly(xyz, ALL, Surface.SLAB, storey = 0, group = group)
    val mx = (a.x + b.x) / 2
    val my = (a.y + b.y) / 2
    val mz = (a.z + b.z) / 2
    val outside = face.nx * mx + face.ny * my + face.nz * mz < face.d
    if (outside) return face
    val flipped = FloatArray(xyz.size)
    for (index in corners.indices) corners[corners.size - 1 - index].copyInto(flipped, index * 3)
    return MeshPoly(flipped, ALL, Surface.SLAB, storey = 0, group = group)
}

private const val UPRIGHT = 0.95f
private const val PANEL_CORNERS = 4
private const val ALL = -1
