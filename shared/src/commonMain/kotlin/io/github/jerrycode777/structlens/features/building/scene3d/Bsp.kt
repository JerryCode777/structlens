package io.github.jerrycode777.structlens.features.building.scene3d

import kotlin.math.abs
import kotlin.math.sqrt

/*
 * Flat polygons and the tree that says in which order to paint them. A canvas has no depth buffer:
 * what is farther must be painted first. A binary space partition gives that order exactly, from
 * any viewpoint, and cuts polygons that pass through each other so that the order always exists.
 */

/** What a polygon of the model is a part of, which decides its colour and how certain it is drawn. */
internal enum class Surface {
    /** The pad the building stands on. */
    BASE,

    /** An outside wall the plan shows. */
    WALL,

    /** An inside wall the plan shows. */
    PARTITION,
    COLUMN,

    /** The edge and the underside of a floor. */
    SLAB,

    /** The top of a floor, which is walked on. */
    FLOOR,
    ROOF,
    GLASS,
    DOOR,

    /** The frame of a window or a door: the bars round the opening and between the panes. */
    FRAME,

    /** An opening the plan shows without saying what it is. */
    UNKNOWN_OPENING,

    /** A wall that nothing declares: the outline repeated on a storey the plan does not show. */
    GHOST_WALL,

    /** A floor of a building whose outline or number of storeys is not known. */
    GHOST_SLAB,

    /** The roof, while nothing declares what kind it is. */
    GHOST_ROOF,
    ;

    /** True for what is drawn as not known: translucent, with dashed edges. */
    val isGhost: Boolean get() =
        this == GHOST_WALL || this == GHOST_SLAB || this == GHOST_ROOF ||
            this == UNKNOWN_OPENING

    /** True for what is seen from both sides and is never dropped for facing away. */
    val isTwoSided: Boolean get() = this == GLASS || this == DOOR || this == UNKNOWN_OPENING || this == GHOST_WALL
}

/**
 * One flat convex polygon. [xyz] holds its corners, three numbers each, in the order that makes
 * its normal point out of the solid it bounds. Bit i of [edges] says the edge from corner i to
 * corner i + 1 is an edge of the building and gets a line; edges made by cutting do not.
 */
internal class MeshPoly(
    val xyz: FloatArray,
    val edges: Int,
    val surface: Surface,
    /** The storey it belongs to, counted from 0, or -1 for the base and the roof. */
    val storey: Int = -1,
    /** Darkening where a surface meets the floor: 1 is none. */
    val shade: Float = 1f,
    /** Lines drawn on the polygon, such as courses of brick: six numbers for each. */
    val lines: FloatArray? = null,
    /**
     * Which piece of the model the polygon belongs to, for whoever draws it: a number the maker of
     * the mesh gives and the BSP keeps on every piece a polygon is cut into. -1 when there is none.
     */
    val group: Int = -1,
) {
    val size: Int get() = xyz.size / 3
    val nx: Float
    val ny: Float
    val nz: Float

    /** The plane is all points p with n·p = [d]. */
    val d: Float

    /** Twice the polygon's area: 0 for a polygon that has collapsed to a line. */
    val weight: Float

    init {
        // Newell's method: exact for a flat polygon and steady for one that is almost flat.
        var x = 0f
        var y = 0f
        var z = 0f
        val count = size
        for (index in 0 until count) {
            val next = (index + 1) % count
            val ax = xyz[3 * index]
            val ay = xyz[3 * index + 1]
            val az = xyz[3 * index + 2]
            val bx = xyz[3 * next]
            val by = xyz[3 * next + 1]
            val bz = xyz[3 * next + 2]
            x += (ay - by) * (az + bz)
            y += (az - bz) * (ax + bx)
            z += (ax - bx) * (ay + by)
        }
        weight = sqrt(x * x + y * y + z * z)
        if (weight > 0f) {
            nx = x / weight
            ny = y / weight
            nz = z / weight
        } else {
            nx = 0f
            ny = 1f
            nz = 0f
        }
        d = nx * xyz[0] + ny * xyz[1] + nz * xyz[2]
    }

    fun withCorners(
        corners: FloatArray,
        edgeBits: Int,
        keptLines: FloatArray?,
    ) = MeshPoly(corners, edgeBits, surface, storey, shade, keptLines, group)
}

/** A node of the tree: a plane, the polygons that lie in it, and what is in front of it and behind it. */
internal class BspNode(
    val nx: Float,
    val ny: Float,
    val nz: Float,
    val d: Float,
    val polys: List<MeshPoly>,
    val front: BspNode?,
    val back: BspNode?,
)

/** How far from a plane a point may be and still count as on it, in world units. */
internal const val PLANE_EPSILON = 2e-3f

/** The tree of [polys], or null when there is nothing to draw. Polygons that have no area are dropped. */
internal fun buildBsp(polys: List<MeshPoly>): BspNode? {
    val real = polys.filter { it.weight > MIN_WEIGHT && it.size >= 3 }
    return if (real.isEmpty()) null else node(real)
}

private fun node(polys: List<MeshPoly>): BspNode {
    val splitter = pickSplitter(polys)
    val on = ArrayList<MeshPoly>()
    val front = ArrayList<MeshPoly>()
    val back = ArrayList<MeshPoly>()
    for (poly in polys) {
        when (sideOf(poly, splitter)) {
            Side.ON -> {
                on += poly
            }

            Side.FRONT -> {
                front += poly
            }

            Side.BACK -> {
                back += poly
            }

            Side.SPANNING -> {
                val (inFront, behind) = split(poly, splitter.nx, splitter.ny, splitter.nz, splitter.d)
                if (inFront != null) front += inFront
                if (behind != null) back += behind
            }
        }
    }
    return BspNode(
        splitter.nx,
        splitter.ny,
        splitter.nz,
        splitter.d,
        on,
        if (front.isEmpty()) null else node(front),
        if (back.isEmpty()) null else node(back),
    )
}

private enum class Side { ON, FRONT, BACK, SPANNING }

private fun sideOf(
    poly: MeshPoly,
    plane: MeshPoly,
): Side {
    var front = false
    var back = false
    for (index in 0 until poly.size) {
        val distance =
            plane.nx * poly.xyz[3 * index] + plane.ny * poly.xyz[3 * index + 1] + plane.nz * poly.xyz[3 * index + 2] -
                plane.d
        if (distance > PLANE_EPSILON) {
            front = true
        } else if (distance < -PLANE_EPSILON) {
            back = true
        }
    }
    return when {
        front && back -> Side.SPANNING
        front -> Side.FRONT
        back -> Side.BACK
        else -> Side.ON
    }
}

/** The polygon whose plane cuts the fewest others and leaves the two sides most even, among a sample. */
private fun pickSplitter(polys: List<MeshPoly>): MeshPoly {
    if (polys.size <= 2) return polys.first()
    val step = maxOf(1, polys.size / SPLITTER_CANDIDATES)
    var best = polys.first()
    var bestScore = Int.MAX_VALUE
    var index = 0
    while (index < polys.size) {
        val candidate = polys[index]
        var front = 0
        var back = 0
        var spanning = 0
        for (other in polys) {
            when (sideOf(other, candidate)) {
                Side.FRONT -> front++
                Side.BACK -> back++
                Side.SPANNING -> spanning++
                Side.ON -> Unit
            }
        }
        val score = spanning * SPLIT_COST + abs(front - back)
        if (score < bestScore) {
            bestScore = score
            best = candidate
        }
        index += step
    }
    return best
}

/**
 * Cuts [poly] by the plane n·p = d into the part in front of it and the part behind it. The edge
 * the cut makes is not an edge of the building, and lines drawn on the polygon are cut with it.
 */
internal fun split(
    poly: MeshPoly,
    nx: Float,
    ny: Float,
    nz: Float,
    d: Float,
): Pair<MeshPoly?, MeshPoly?> {
    val count = poly.size
    val xyz = poly.xyz
    val front = FloatList()
    val back = FloatList()
    var frontEdges = 0
    var backEdges = 0
    var frontCount = 0
    var backCount = 0

    fun distance(index: Int) = nx * xyz[3 * index] + ny * xyz[3 * index + 1] + nz * xyz[3 * index + 2] - d

    for (index in 0 until count) {
        val next = (index + 1) % count
        val here = distance(index)
        val there = distance(next)
        val drawn = poly.edges and (1 shl index) != 0
        val hereFront = here >= -PLANE_EPSILON
        val hereBack = here <= PLANE_EPSILON
        if (hereFront) {
            front.add(xyz, index)
            // The edge that leaves this corner keeps its line only when it stays on this side.
            if (drawn && there >= -PLANE_EPSILON) frontEdges = frontEdges or (1 shl frontCount)
            frontCount++
        }
        if (hereBack) {
            back.add(xyz, index)
            if (drawn && there <= PLANE_EPSILON) backEdges = backEdges or (1 shl backCount)
            backCount++
        }
        val crosses =
            (here > PLANE_EPSILON && there < -PLANE_EPSILON) || (here < -PLANE_EPSILON && there > PLANE_EPSILON)
        if (crosses) {
            val along = here / (here - there)
            val x = xyz[3 * index] + along * (xyz[3 * next] - xyz[3 * index])
            val y = xyz[3 * index + 1] + along * (xyz[3 * next + 1] - xyz[3 * index + 1])
            val z = xyz[3 * index + 2] + along * (xyz[3 * next + 2] - xyz[3 * index + 2])
            // On the side the edge comes from, the cut point starts the new edge along the cut;
            // on the side it goes to, it starts the rest of the old edge.
            if (here > 0f) {
                // The rest of this edge up to the cut point was already marked from the corner.
                if (drawn) frontEdges = frontEdges or (1 shl (frontCount - 1))
                front.add(x, y, z)
                frontCount++
                back.add(x, y, z)
                if (drawn) backEdges = backEdges or (1 shl backCount)
                backCount++
            } else {
                if (drawn) backEdges = backEdges or (1 shl (backCount - 1))
                back.add(x, y, z)
                backCount++
                front.add(x, y, z)
                if (drawn) frontEdges = frontEdges or (1 shl frontCount)
                frontCount++
            }
        }
    }
    var frontLines: FloatList? = null
    var backLines: FloatList? = null
    poly.lines?.let { lines ->
        val inFront = FloatList()
        val behind = FloatList()
        for (line in 0 until lines.size / LINE_FLOATS) {
            val at = line * LINE_FLOATS
            val a = nx * lines[at] + ny * lines[at + 1] + nz * lines[at + 2] - d
            val b = nx * lines[at + 3] + ny * lines[at + 4] + nz * lines[at + 5] - d
            if (a >= -PLANE_EPSILON && b >= -PLANE_EPSILON) {
                inFront.add(lines, at / 3)
                inFront.add(lines, at / 3 + 1)
            } else if (a <= PLANE_EPSILON && b <= PLANE_EPSILON) {
                behind.add(lines, at / 3)
                behind.add(lines, at / 3 + 1)
            } else {
                val along = a / (a - b)
                val x = lines[at] + along * (lines[at + 3] - lines[at])
                val y = lines[at + 1] + along * (lines[at + 4] - lines[at + 1])
                val z = lines[at + 2] + along * (lines[at + 5] - lines[at + 2])
                val first = if (a > 0f) inFront else behind
                val second = if (a > 0f) behind else inFront
                first.add(lines, at / 3)
                first.add(x, y, z)
                second.add(x, y, z)
                second.add(lines, at / 3 + 1)
            }
        }
        frontLines = inFront
        backLines = behind
    }
    val inFront =
        if (frontCount >= 3) poly.withCorners(front.toArray(), frontEdges, frontLines?.toArrayOrNull()) else null
    val behind = if (backCount >= 3) poly.withCorners(back.toArray(), backEdges, backLines?.toArrayOrNull()) else null
    return inFront?.takeIf { it.weight > MIN_WEIGHT } to behind?.takeIf { it.weight > MIN_WEIGHT }
}

/** A growing list of numbers that boxes none of them. */
internal class FloatList(
    capacity: Int = 24,
) {
    private var values = FloatArray(capacity)
    var size = 0
        private set

    fun add(value: Float) {
        if (size == values.size) values = values.copyOf(size * 2)
        values[size++] = value
    }

    fun add(
        x: Float,
        y: Float,
        z: Float,
    ) {
        add(x)
        add(y)
        add(z)
    }

    /** Adds the point at [index] of [points], which holds three numbers for each point. */
    fun add(
        points: FloatArray,
        index: Int,
    ) = add(points[3 * index], points[3 * index + 1], points[3 * index + 2])

    fun toArray(): FloatArray = values.copyOf(size)

    fun toArrayOrNull(): FloatArray? = if (size == 0) null else toArray()
}

/** Numbers a line drawn on a polygon takes: two points. */
internal const val LINE_FLOATS = 6
private const val MIN_WEIGHT = 1e-5f
private const val SPLITTER_CANDIDATES = 16
private const val SPLIT_COST = 6
