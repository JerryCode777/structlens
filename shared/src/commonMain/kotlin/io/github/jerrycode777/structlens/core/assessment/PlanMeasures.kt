package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanSide
import io.github.jerrycode777.structlens.core.domain.ProposedWall
import io.github.jerrycode777.structlens.core.domain.WallKind
import io.github.jerrycode777.structlens.core.domain.cross
import io.github.jerrycode777.structlens.core.domain.distance
import io.github.jerrycode777.structlens.core.domain.signedArea
import kotlin.math.abs
import kotlin.math.ceil

/** A side of the building as its plan was drawn, named from the side that faces the street. */
enum class PlanFacing { FRONT, BACK, LEFT, RIGHT }

/** A part of the plan's bounding box that is not building, as shares of the plan's width and depth. */
data class MissingPart(
    /** Its size along the front, divided by the width of the plan. */
    val widthShare: Double,
    /** Its size from front to back, divided by the depth of the plan. */
    val depthShare: Double,
)

/**
 * What the plan rule looks at, whatever the plan was drawn with. Every value is a count or a share,
 * so it does not depend on how large the plan was drawn, on the size of a grid square or on where
 * on the canvas it sits: the same shape gives the same measures from a grid sketch and from a
 * confirmed freehand plan.
 *
 * Pure geometry. It holds no judgement; [PlanSketchRule] decides what is worth a professional's look.
 */
data class PlanMeasures(
    /** Corners of the outline that point inwards. A rectangle has none. */
    val inwardCorners: Int,
    /** The parts of the bounding box that are not building, largest first. */
    val missingParts: List<MissingPart>,
    /**
     * The shorter of the two totals of wall length divided by the longer: 1 when both directions
     * have the same length of wall, 0 when one has none. Null when no wall is drawn.
     */
    val wallBalance: Double?,
    /** True when the direction with less wall is the one along the front. Null with [wallBalance]. */
    val lessWallAlongFront: Boolean?,
    /**
     * How far the walls parallel to the front sit from the middle of the plan, measured from front
     * to back as a share of the depth. The middle is the centre of the plan's area and wall counts
     * by its length. Null when there is no wall in that direction.
     */
    val offsetOfWallsAlongFront: Double?,
    /** The same for the walls that run front to back, as a share of the width. */
    val offsetOfWallsFrontToBack: Double?,
    /**
     * For each side of the outline, the share of its length that has no wall: 0 for a side walled
     * all along, 1 for one with none. Empty when the plan says nothing about walls on its outline.
     */
    val openShare: Map<PlanFacing, Double>,
)

/** The measures of a grid sketch, from its reading. Null when nothing was drawn or it is in several pieces. */
fun PlanReading.measures(): PlanMeasures? {
    if (shape == PlanShape.EMPTY || shape == PlanShape.IN_SEVERAL_PARTS) return null
    return PlanMeasures(
        inwardCorners = inwardCorners,
        missingParts = notches.map { MissingPart(it.widthShare, it.heightShare) },
        wallBalance = wallBalance,
        lessWallAlongFront = wallBalance?.let { wallsAlongFront.cells < wallsFrontToBack.cells },
        offsetOfWallsAlongFront = offsetOfWallsAlongFront,
        offsetOfWallsFrontToBack = offsetOfWallsFrontToBack,
        openShare = openShare,
    )
}

/** What a confirmed plan says and what it leaves unsaid. */
data class ConfirmedPlanReading(
    val measures: PlanMeasures,
    /** False when the owner put no street-side mark: the bottom of the drawing is then taken as the front. */
    val frontMarked: Boolean,
    /** False when the plan has an outline and no wall at all. */
    val hasWalls: Boolean,
    /** False when no wall of the plan is on its outline, so nothing is known about open sides. */
    val hasExteriorWalls: Boolean,
)

/**
 * Reads a confirmed plan. Null when it is not a readable, valid plan. Deterministic: the same plan
 * always gives the same reading.
 *
 * Only what the plan states is counted. An outline is a shape, not a wall: walls are the ones the
 * plan lists, an opening is taken out of the wall it is in, and a side of the outline is open
 * where no exterior wall lies on it.
 */
fun readConfirmedPlan(plan: ConfirmedPlan): ConfirmedPlanReading? {
    if (!plan.isUsable) return null
    val proposal = plan.proposal
    val turn = turnToFront(plan)
    val outline = proposal.outline.map(turn)
    val extent = Extent.of(outline)
    val solid =
        proposal.walls.flatMapIndexed { index, wall ->
            val gaps = proposal.openings.filter { it.wallIndex == index }.map { it.from to it.to }
            solidParts(turn(wall.a), turn(wall.b), gaps).map { (a, b) -> ProposedWall(a, b, wall.kind) }
        }
    val along = solid.sumOf { abs(it.b.x - it.a.x) }
    val across = solid.sumOf { abs(it.b.y - it.a.y) }
    val centre = centroid(outline)
    val longer = maxOf(along, across)
    val exterior = solid.filter { it.kind == WallKind.EXTERIOR }
    return ConfirmedPlanReading(
        measures =
            PlanMeasures(
                inwardCorners = inwardCorners(outline),
                missingParts = missingParts(outline, extent),
                wallBalance = if (longer <= 0.0) null else minOf(along, across) / longer,
                lessWallAlongFront = if (longer <= 0.0) null else along < across,
                offsetOfWallsAlongFront =
                    if (along <= 0.0) {
                        null
                    } else {
                        abs(solid.sumOf { abs(it.b.x - it.a.x) * (it.a.y + it.b.y) / 2 } / along - centre.y) /
                            extent.height
                    },
                offsetOfWallsFrontToBack =
                    if (across <= 0.0) {
                        null
                    } else {
                        abs(solid.sumOf { abs(it.b.y - it.a.y) * (it.a.x + it.b.x) / 2 } / across - centre.x) /
                            extent.width
                    },
                openShare = if (exterior.isEmpty()) emptyMap() else openShare(outline, exterior),
            ),
        frontMarked = plan.front != null,
        hasWalls = proposal.walls.isNotEmpty(),
        hasExteriorWalls = exterior.isNotEmpty(),
    )
}

/**
 * How to turn the points of [plan] so that its front is at the bottom, where y is largest. The
 * front is the side of the outline nearest the owner's street-side mark, or the bottom of the
 * drawing when there is no mark. Turned, never mirrored, so the building keeps its handedness.
 */
private fun turnToFront(plan: ConfirmedPlan): (PlanPoint) -> PlanPoint {
    val front = plan.front?.let(Extent.of(plan.proposal.outline)::nearestSide) ?: PlanSide.BOTTOM
    return { point ->
        when (front) {
            PlanSide.BOTTOM -> point
            PlanSide.TOP -> PlanPoint(-point.x, -point.y)
            PlanSide.RIGHT -> PlanPoint(-point.y, point.x)
            PlanSide.LEFT -> PlanPoint(point.y, -point.x)
        }
    }
}

/**
 * The outline of a confirmed plan as squares of a grid at most [span] squares wide or deep, for
 * drawing the building's base: each pair is a column, counted along the front, and a row, counted
 * from the back to the front. A square belongs to the building when at least half of it does, so an
 * L or a U keeps its shape and a detail narrower than a square may be lost. Null when the plan is
 * not a readable, valid one.
 */
fun ConfirmedPlan.footprintSquares(span: Int): Set<Pair<Int, Int>>? {
    if (!isUsable || span < 1) return null
    val outline = proposal.outline.map(turnToFront(this))
    val extent = Extent.of(outline)
    val square = maxOf(extent.width, extent.height) / span
    val columns = maxOf(1, ceil(extent.width / square - SAME_LINE).toInt())
    val rows = maxOf(1, ceil(extent.height / square - SAME_LINE).toInt())
    val squares = mutableSetOf<Pair<Int, Int>>()
    for (column in 0 until columns) {
        for (row in 0 until rows) {
            val inside =
                (0 until FOOTPRINT_SAMPLES).sumOf { i ->
                    (0 until FOOTPRINT_SAMPLES).count { j ->
                        val x = extent.minX + (column + (i + 0.5) / FOOTPRINT_SAMPLES) * square
                        val y = extent.minY + (row + (j + 0.5) / FOOTPRINT_SAMPLES) * square
                        strictlyInside(PlanPoint(x, y), outline)
                    }
                }
            if (inside * 2 >= FOOTPRINT_SAMPLES * FOOTPRINT_SAMPLES) squares += column to row
        }
    }
    return squares.takeIf { it.isNotEmpty() }
}

/** The upright rectangle around some points. */
internal data class Extent(
    val minX: Double,
    val minY: Double,
    val maxX: Double,
    val maxY: Double,
) {
    val width: Double get() = maxX - minX
    val height: Double get() = maxY - minY

    /** The side of this rectangle that [point] is nearest to. */
    fun nearestSide(point: PlanPoint): PlanSide =
        listOf(
            PlanSide.BOTTOM to abs(point.y - maxY),
            PlanSide.TOP to abs(point.y - minY),
            PlanSide.LEFT to abs(point.x - minX),
            PlanSide.RIGHT to abs(point.x - maxX),
        ).minBy { it.second }.first

    companion object {
        fun of(points: List<PlanPoint>) =
            Extent(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })
    }
}

/** The wall from [a] to [b] without the stretches in [gaps], each given as fractions of its length. */
private fun solidParts(
    a: PlanPoint,
    b: PlanPoint,
    gaps: List<Pair<Double, Double>>,
): List<Pair<PlanPoint, PlanPoint>> {
    fun at(fraction: Double) = PlanPoint(a.x + fraction * (b.x - a.x), a.y + fraction * (b.y - a.y))
    val parts = mutableListOf<Pair<PlanPoint, PlanPoint>>()
    var from = 0.0
    for ((start, end) in gaps.sortedBy { it.first }) {
        if (start > from) parts += at(from) to at(start)
        from = maxOf(from, end)
    }
    if (from < 1.0) parts += at(from) to at(1.0)
    return parts
}

/** The centre of the area enclosed by [polygon]. */
private fun centroid(polygon: List<PlanPoint>): PlanPoint {
    val area = signedArea(polygon)
    var x = 0.0
    var y = 0.0
    for (index in polygon.indices) {
        val a = polygon[index]
        val b = polygon[(index + 1) % polygon.size]
        val weight = a.x * b.y - b.x * a.y
        x += (a.x + b.x) * weight
        y += (a.y + b.y) * weight
    }
    return PlanPoint(x / (CENTROID_DIVISOR * area), y / (CENTROID_DIVISOR * area))
}

/** Corners where the outline turns inwards by a clear angle. The wobble of a hand-drawn line is not a corner. */
private fun inwardCorners(polygon: List<PlanPoint>): Int {
    val winding = if (signedArea(polygon) > 0) 1.0 else -1.0
    return polygon.indices.count { index ->
        val before = polygon[(index + polygon.size - 1) % polygon.size]
        val corner = polygon[index]
        val after = polygon[(index + 1) % polygon.size]
        val lengths = distance(before, corner) * distance(corner, after)
        lengths > 0.0 && winding * cross(before, corner, after) / lengths < -CORNER_SINE
    }
}

/**
 * The parts of the bounding box that are not building, largest first. The box is cut along every
 * coordinate a corner of the outline has, which is exact for an outline of straight upright and
 * level sides; an outline with slanted sides is cut finer as well, and read to that fineness.
 */
private fun missingParts(
    polygon: List<PlanPoint>,
    extent: Extent,
): List<MissingPart> {
    val slanted =
        polygon.indices.any { index ->
            val a = polygon[index]
            val b = polygon[(index + 1) % polygon.size]
            abs(a.x - b.x) > SAME_LINE && abs(a.y - b.y) > SAME_LINE
        }

    fun cuts(
        from: Double,
        to: Double,
        corners: List<Double>,
    ): List<Double> {
        val even = if (slanted) (0..SLANTED_CUTS).map { from + (to - from) * it / SLANTED_CUTS } else listOf(from, to)
        val all = (corners + even).sorted()
        return all.fold(mutableListOf()) { kept, value ->
            kept.apply {
                if (isEmpty() ||
                    value - last() > SAME_LINE
                ) {
                    add(value)
                }
            }
        }
    }
    val xs = cuts(extent.minX, extent.maxX, polygon.map { it.x })
    val ys = cuts(extent.minY, extent.maxY, polygon.map { it.y })
    val outside = mutableSetOf<Pair<Int, Int>>()
    for (column in 0 until xs.size - 1) {
        for (row in 0 until ys.size - 1) {
            val middle = PlanPoint((xs[column] + xs[column + 1]) / 2, (ys[row] + ys[row + 1]) / 2)
            if (!strictlyInside(middle, polygon)) outside += column to row
        }
    }
    val parts = mutableListOf<Pair<Double, MissingPart>>()
    while (outside.isNotEmpty()) {
        val group = mutableListOf<Pair<Int, Int>>()
        val queue = ArrayDeque(listOf(outside.first()))
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            if (!outside.remove(cell)) continue
            group += cell
            val (column, row) = cell
            queue +=
                listOf(column - 1 to row, column + 1 to row, column to row - 1, column to row + 1).filter {
                    it in
                        outside
                }
        }
        val width = xs[group.maxOf { it.first } + 1] - xs[group.minOf { it.first }]
        val depth = ys[group.maxOf { it.second } + 1] - ys[group.minOf { it.second }]
        val area = group.sumOf { (column, row) -> (xs[column + 1] - xs[column]) * (ys[row + 1] - ys[row]) }
        parts += area to MissingPart(width / extent.width, depth / extent.height)
    }
    return parts
        .sortedWith(
            compareByDescending<Pair<Double, MissingPart>> {
                it.first
            }.thenByDescending { it.second.widthShare },
        ).map { it.second }
}

private fun strictlyInside(
    point: PlanPoint,
    polygon: List<PlanPoint>,
): Boolean {
    var inside = false
    for (index in polygon.indices) {
        val a = polygon[index]
        val b = polygon[(index + 1) % polygon.size]
        if ((a.y > point.y) != (b.y > point.y) && point.x < a.x + (point.y - a.y) / (b.y - a.y) * (b.x - a.x)) {
            inside = !inside
        }
    }
    return inside
}

/** Which way a line from [a] to [b] faces when the building is on its [inwardSign] side. Front is where y grows. */
private fun facingOf(
    a: PlanPoint,
    b: PlanPoint,
    inwardSign: Double,
): PlanFacing {
    // The normal that points away from the building.
    val outX = (b.y - a.y) * inwardSign
    val outY = -(b.x - a.x) * inwardSign
    return when {
        abs(outY) >= abs(outX) -> if (outY > 0) PlanFacing.FRONT else PlanFacing.BACK
        else -> if (outX > 0) PlanFacing.RIGHT else PlanFacing.LEFT
    }
}

/** For each side of [outline], the share of its length on which none of the [exterior] walls lies. */
private fun openShare(
    outline: List<PlanPoint>,
    exterior: List<ProposedWall>,
): Map<PlanFacing, Double> {
    // With y growing downwards a positive area runs clockwise on screen, and the building is to the right.
    val inwardSign = if (signedArea(outline) > 0) 1.0 else -1.0
    val length = mutableMapOf<PlanFacing, Double>()
    val walled = mutableMapOf<PlanFacing, Double>()
    for (index in outline.indices) {
        val a = outline[index]
        val b = outline[(index + 1) % outline.size]
        val side = distance(a, b)
        if (side <= 0.0) continue
        val facing = facingOf(a, b, inwardSign)
        length[facing] = (length[facing] ?: 0.0) + side
        walled[facing] = (walled[facing] ?: 0.0) + coveredLength(a, b, exterior)
    }
    return length.mapValues { (facing, total) -> (1.0 - (walled[facing] ?: 0.0) / total).coerceIn(0.0, 1.0) }
}

/** How much of the side from [a] to [b] has one of [walls] lying on it. Overlapping walls count once. */
private fun coveredLength(
    a: PlanPoint,
    b: PlanPoint,
    walls: List<ProposedWall>,
): Double {
    val side = distance(a, b)
    val dx = (b.x - a.x) / side
    val dy = (b.y - a.y) / side

    fun along(point: PlanPoint) = (point.x - a.x) * dx + (point.y - a.y) * dy

    fun away(point: PlanPoint) = abs((point.x - a.x) * dy - (point.y - a.y) * dx)
    val spans =
        walls
            .filter { away(it.a) <= ON_THE_SIDE && away(it.b) <= ON_THE_SIDE }
            .map {
                minOf(along(it.a), along(it.b)).coerceIn(0.0, side) to
                    maxOf(along(it.a), along(it.b)).coerceIn(0.0, side)
            }.sortedBy { it.first }
    var covered = 0.0
    var reached = 0.0
    for ((from, to) in spans) {
        if (to > reached) {
            covered += to - maxOf(from, reached)
            reached = to
        }
    }
    return covered
}

/** Points looked at along each side of a square to decide whether half of it is building. */
private const val FOOTPRINT_SAMPLES = 4
private const val CENTROID_DIVISOR = 6.0

/** The sine of the smallest turn that counts as a corner. */
private const val CORNER_SINE = 0.34

/** Two coordinates closer than this are the same line. */
private const val SAME_LINE = 1e-6

/** How many strips the bounding box of an outline with slanted sides is cut into, each way. */
private const val SLANTED_CUTS = 48

/** How far from a side of the outline a wall may be and still lie on it. */
private const val ON_THE_SIDE = 0.03
