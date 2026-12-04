package io.github.jerrycode777.structlens.core.game

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/*
 * A whole building of the game, seen in plan, in elevation and in 3D, all three drawn from this one
 * model. Its structure stands on a grid: lines along X and lines along Y in plan, and storeys one
 * above the other. Columns stand where two lines cross; beams, walls and braces lie on one line;
 * slabs cover the bay between four lines.
 *
 * It is tested as a set of flat frames, one for each line, with the frame solver of the elevation
 * levels, and every number in it is a GAME VALUE, as in the rest of this package (see GameModel.kt).
 * How the frames are drawn out of the building and how the loads reach them is written where it
 * is done and in docs/METHODOLOGY_AND_SAFETY.md.
 */

/** A direction in plan: along the X lines (left to right) or along the Y lines (front to back). */
@Serializable
enum class Axis { X, Y }

/**
 * A line of the grid in plan, and the flat frame drawn on it. A line along [Axis.X] runs left to
 * right at `ys[index]`; a line along [Axis.Y] runs front to back at `xs[index]`. Its [id], such as
 * "X0" or "Y2", is how every view names it.
 */
@Serializable
data class FrameLine(
    val axis: Axis,
    val index: Int,
) {
    val id: String get() = "${axis.name}$index"
}

/** Where two lines of the grid cross in plan: X line [j] and Y line [i], at `(xs[i], ys[j])`. */
@Serializable
data class PlanNode(
    val i: Int,
    val j: Int,
)

/** A node of the grid at a height: [i], [j] as in [PlanNode], and [k] the level, 0 for the ground. The id of a joint. */
@Serializable
data class GridNode(
    val i: Int,
    val j: Int,
    val k: Int,
) {
    val plan: PlanNode get() = PlanNode(i, j)
}

/** The bay of the plan between Y lines [i] and i+1 and X lines [j] and j+1. */
@Serializable
data class PlanBay(
    val i: Int,
    val j: Int,
)

/**
 * The grid of a building: where its lines are and how tall its storeys are, all in cells. [xs] and
 * [ys] start at 0 and grow; [storeys] are the heights of the storeys from the ground up.
 */
@Serializable
data class BuildingGrid(
    val xs: List<Int>,
    val ys: List<Int>,
    val storeys: List<Int>,
) {
    /** The number of levels above the ground, which is also the number of storeys. */
    val levels: Int get() = storeys.size

    /** The height of level [k] above the ground, in cells. */
    fun heightOf(k: Int): Int = storeys.take(k).sum()

    /** Every line of the grid: the X lines front to back, then the Y lines left to right. */
    val lines: List<FrameLine>
        get() = ys.indices.map { FrameLine(Axis.X, it) } + xs.indices.map { FrameLine(Axis.Y, it) }

    /** The positions along [line] of the lines that cross it: the xs for an X line, the ys for a Y line. */
    fun along(line: FrameLine): List<Int> = if (line.axis == Axis.X) xs else ys

    /** The number of bays along [line]. */
    fun baysOn(line: FrameLine): Int = along(line).size - 1

    /** The length of bay [bay] of [line], in cells. */
    fun bayLength(
        line: FrameLine,
        bay: Int,
    ): Int = along(line)[bay + 1] - along(line)[bay]

    /** The plan node at position [at] along [line]. */
    fun nodeOn(
        line: FrameLine,
        at: Int,
    ): PlanNode = if (line.axis == Axis.X) PlanNode(at, line.index) else PlanNode(line.index, at)

    /** True when [line] is a line of this grid. */
    fun has(line: FrameLine): Boolean = line.index in (if (line.axis == Axis.X) ys.indices else xs.indices)

    fun has(node: PlanNode): Boolean = node.i in xs.indices && node.j in ys.indices

    fun has(bay: PlanBay): Boolean = bay.i in 0 until xs.size - 1 && bay.j in 0 until ys.size - 1

    /** The sides of [bay] in cells: along X, then along Y. */
    fun sidesOf(bay: PlanBay): Pair<Int, Int> = (xs[bay.i + 1] - xs[bay.i]) to (ys[bay.j + 1] - ys[bay.j])

    /** True when the lines grow from 0 and every storey has a height, within the limits of [BuildingLevel]. */
    val isWellFormed: Boolean
        get() =
            listOf(xs, ys).all { lines ->
                lines.size in 1..BuildingLevel.MAX_LINES &&
                    lines.first() == 0 &&
                    lines.zipWithNext().all { (a, b) -> b > a } &&
                    lines.last() <= GameLevel.MAX_SIDE
            } &&
                storeys.size in 1..BuildingLevel.MAX_STOREYS &&
                storeys.all { it > 0 } &&
                storeys.sum() <= GameLevel.MAX_SIDE
}

/**
 * The slabs a player can lay. A slab is not analysed as a plate: it is a weight carried to the
 * beams at its edges (see [SlabSpan]), and it makes its level move sideways as one piece. Every
 * number is a game value.
 */
@Serializable
enum class SlabType(
    /** Its own weight for each square cell, added to what the level puts on it. */
    val weightPerCell: Double,
    /** Its price for each square cell. */
    val costPerCell: Int,
    /** The longest it can span, in cells: the shorter side of its bay may be no longer than this. */
    val maxSpan: Int,
) {
    THIN_SLAB(6.0, 3, 4),
    THICK_SLAB(10.0, 5, 6),
}

/**
 * How a slab carries its weight to the beams at its edges. It is decided by the shape of its bay,
 * not chosen: a game rule, simpler than a real slab.
 */
@Serializable
enum class SlabSpan {
    /**
     * Spans along X, the short way of a bay at least twice as deep as it is wide: the two beams on
     * the Y lines at its sides each carry half of it.
     */
    ALONG_X,

    /** Spans along Y, the short way of a bay at least twice as wide as it is deep: the beams on its front and back X lines each carry half. */
    ALONG_Y,

    /**
     * Spans both ways in a bay closer to square: the 45° lines from its corners share it out, so the
     * beams on its long sides carry trapezoids and the beams on its short sides triangles.
     */
    BOTH_WAYS,
}

/** How a slab spans in a bay of sides [alongX] by [alongY] cells (see [SlabSpan]). */
fun slabSpanOf(
    alongX: Int,
    alongY: Int,
): SlabSpan =
    when {
        alongY >= ONE_WAY_RATIO * alongX -> SlabSpan.ALONG_X
        alongX >= ONE_WAY_RATIO * alongY -> SlabSpan.ALONG_Y
        else -> SlabSpan.BOTH_WAYS
    }

/** A bay this many times longer one way than the other is carried the short way only. */
const val ONE_WAY_RATIO = 2

/**
 * One part of a building's structure. Its [id] is given by whoever adds it, never changes, and is
 * how the plan, the elevations, the 3D view and a test's timeline all refer to it.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@JsonClassDiscriminator("part")
sealed interface BuildingPart {
    val id: String

    /** What it costs in [grid], at the price of its type, rounded up. */
    fun costIn(grid: BuildingGrid): Int

    /** An upright part at [at], from level [storey] to level storey+1. It is in the frames of both lines through [at]. */
    @Serializable
    @SerialName("column")
    data class Column(
        override val id: String,
        val at: PlanNode,
        val storey: Int,
        val type: PartType,
    ) : BuildingPart {
        override fun costIn(grid: BuildingGrid): Int = type.costPerUnit * grid.storeys[storey]
    }

    /** A level part on [line], over bay [bay] of it, at level [level] (1 for the first floor up). */
    @Serializable
    @SerialName("beam")
    data class Beam(
        override val id: String,
        val line: FrameLine,
        val bay: Int,
        val level: Int,
        val type: PartType,
    ) : BuildingPart {
        override fun costIn(grid: BuildingGrid): Int = type.costPerUnit * grid.bayLength(line, bay)
    }

    /** A wall on [line], filling bay [bay] of it through storey [storey]. */
    @Serializable
    @SerialName("wall")
    data class Wall(
        override val id: String,
        val line: FrameLine,
        val bay: Int,
        val storey: Int,
        val type: PartType = PartType.WALL,
    ) : BuildingPart {
        override fun costIn(grid: BuildingGrid): Int =
            type.costPerUnit * grid.bayLength(line, bay) * grid.storeys[storey]
    }

    /**
     * A brace on [line], across bay [bay] of it through storey [storey]. With [rising] it goes from
     * the lower end of the bay's start to the upper end of its far side; otherwise the other way.
     */
    @Serializable
    @SerialName("brace")
    data class Brace(
        override val id: String,
        val line: FrameLine,
        val bay: Int,
        val storey: Int,
        val rising: Boolean = true,
        val type: PartType = PartType.BRACE,
    ) : BuildingPart {
        override fun costIn(grid: BuildingGrid): Int =
            ceil(
                type.costPerUnit * hypot(grid.bayLength(line, bay).toDouble(), grid.storeys[storey].toDouble()) -
                    COST_SLACK,
            ).toInt()
    }

    /** A slab over [bay] of the plan at level [level] (1 for the first floor up). */
    @Serializable
    @SerialName("slab")
    data class Slab(
        override val id: String,
        val bay: PlanBay,
        val level: Int,
        val type: SlabType,
    ) : BuildingPart {
        override fun costIn(grid: BuildingGrid): Int = grid.sidesOf(bay).let { (x, y) -> type.costPerCell * x * y }

        /** How it spans in [grid] (see [SlabSpan]). */
        fun spanIn(grid: BuildingGrid): SlabSpan = grid.sidesOf(bay).let { (x, y) -> slabSpanOf(x, y) }
    }
}

/** What the player built in a building level: their own parts, without the ones the level gives. */
@Serializable
data class BuildingBuild(
    val parts: List<BuildingPart> = emptyList(),
)

/** What a build costs in [grid]. The parts a level gives cost nothing. */
fun BuildingBuild.costIn(grid: BuildingGrid): Int = parts.sumOf { it.costIn(grid) }

/**
 * What stands on level [level] (1 for the first floor up), for each square cell of floor: [dead]
 * is always there, the furniture and finishes, on top of the slab's own weight; [people] come in
 * during the test. It covers [bays], or every bay of the plan when that is null, and each of those
 * bays must have a slab.
 */
@Serializable
data class StoreyLoad(
    val level: Int,
    val dead: Double,
    val people: Double = 0.0,
    val bays: List<PlanBay>? = null,
)

/** A bay of [line] through storey [storey] where no wall and no brace may go: a shop front, a garage. */
@Serializable
data class OpenBay(
    val line: FrameLine,
    val bay: Int,
    val storey: Int,
)

/**
 * A level that is a whole building. Like [GameLevel], but on a grid in plan with storeys, with
 * sideways loads that come along X, along Y, or both, one direction at a time.
 */
@Serializable
data class BuildingLevel(
    val id: String,
    /** Its place in the game, from 1, after the elevation levels. */
    val number: Int,
    val grid: BuildingGrid,
    /** The nodes of the ground a column may stand on. Every foundation holds a column still and square. */
    val foundations: List<PlanNode>,
    /** Parts that are already there. They cost nothing and cannot be removed, and they can break. */
    val given: List<BuildingPart> = emptyList(),
    val loads: List<StoreyLoad> = emptyList(),
    val keepOpen: List<OpenBay> = emptyList(),
    val allowed: Set<PartType>,
    val slabs: Set<SlabType> = SlabType.entries.toSet(),
    val budget: Int,
    /** How hard the wind blows at the end of its phase: the sideways force for each square cell of the face it meets. */
    val wind: Double = 0.0,
    /** The directions the wind blows along, from the left or from the front, one after the other. */
    val windAlong: List<Axis> = listOf(Axis.X),
    val windSteps: Int = GameLevel.DEFAULT_WIND_STEPS,
    /** How hard the ground shakes at the end of its phase, as in [GameLevel.shake]. */
    val shake: Double = 0.0,
    /** The directions the ground shakes along, one after the other. */
    val shakeAlong: List<Axis> = listOf(Axis.X, Axis.Y),
    val shakeSteps: Int = GameLevel.DEFAULT_SHAKE_STEPS,
    val liveSteps: Int = GameLevel.DEFAULT_LIVE_STEPS,
    /** The most any node may move sideways, in cells, either way, or null when the level sets no such limit. */
    val swayLimit: Double? = null,
    val stars: StarRule,
    /** False for a site to build freely on: a test there gives no stars. */
    val scored: Boolean = true,
) {
    companion object {
        /** Most lines in each direction of the plan. */
        const val MAX_LINES = 5

        /** Most storeys. */
        const val MAX_STOREYS = 4

        /** Most parts a building level and a build may have together. */
        const val MAX_PARTS = 300
    }
}

/**
 * The parts of a building an elevation of [line] shows, in [grid]: the columns at its nodes, its own
 * beams, walls and braces, and the slabs with an edge on it, which it shows cut through.
 */
fun List<BuildingPart>.partsOn(
    line: FrameLine,
    grid: BuildingGrid,
): List<BuildingPart> =
    filter { part ->
        when (part) {
            is BuildingPart.Column -> part.at.onLine(line)
            is BuildingPart.Beam -> part.line == line
            is BuildingPart.Wall -> part.line == line
            is BuildingPart.Brace -> part.line == line
            is BuildingPart.Slab -> part.bay.hasEdgeOn(line) && grid.has(part.bay)
        }
    }

/** True when this node lies on [line]. */
fun PlanNode.onLine(line: FrameLine): Boolean = if (line.axis == Axis.X) j == line.index else i == line.index

/** True when one side of this bay lies on [line]. */
fun PlanBay.hasEdgeOn(line: FrameLine): Boolean =
    if (line.axis == Axis.X) line.index == j || line.index == j + 1 else line.index == i || line.index == i + 1

/** The two plan nodes at the ends of bay [bay] of [line]. */
internal fun BuildingGrid.endsOf(
    line: FrameLine,
    bay: Int,
): Pair<PlanNode, PlanNode> = nodeOn(line, bay) to nodeOn(line, bay + 1)

/** The share of [bay]'s area that each of its four sides carries, by the rule of [SlabSpan]: front, back, left, right. */
internal fun BuildingGrid.edgeSharesOf(bay: PlanBay): SlabEdgeShares {
    val (x, y) = sidesOf(bay)
    val area = (x * y).toDouble()
    return when (slabSpanOf(x, y)) {
        SlabSpan.ALONG_X -> {
            SlabEdgeShares(0.0, 0.0, 0.5, 0.5)
        }

        SlabSpan.ALONG_Y -> {
            SlabEdgeShares(0.5, 0.5, 0.0, 0.0)
        }

        SlabSpan.BOTH_WAYS -> {
            // The 45° lines from the corners: each short side takes a triangle of height half of it,
            // each long side the trapezoid that is left. The four add up to the whole bay.
            val short = min(x, y).toDouble()
            val triangle = short * short / 4 / area
            val trapezoid = (1 - 2 * triangle) / 2
            if (x <= y) {
                SlabEdgeShares(triangle, triangle, trapezoid, trapezoid)
            } else {
                SlabEdgeShares(trapezoid, trapezoid, triangle, triangle)
            }
        }
    }
}

/**
 * The shares of a slab's weight its four edges carry, which add up to 1: [front] is the X line at
 * the bay's lower j, [back] the one above it, [left] and [right] the Y lines at its sides.
 */
internal data class SlabEdgeShares(
    val front: Double,
    val back: Double,
    val left: Double,
    val right: Double,
)

/** The sides of [bay] that carry some of a slab on it, as lines of the grid. */
internal fun BuildingGrid.carryingEdgesOf(bay: PlanBay): List<FrameLine> {
    val shares = edgeSharesOf(bay)
    return listOfNotNull(
        FrameLine(Axis.X, bay.j).takeIf { shares.front > 0.0 },
        FrameLine(Axis.X, bay.j + 1).takeIf { shares.back > 0.0 },
        FrameLine(Axis.Y, bay.i).takeIf { shares.left > 0.0 },
        FrameLine(Axis.Y, bay.i + 1).takeIf { shares.right > 0.0 },
    )
}

/** Which bay of [line] runs along a side of [bay] lying on that line. */
internal fun PlanBay.bayAlong(line: FrameLine): Int = if (line.axis == Axis.X) i else j

/** The longest side of a wall or the length of a brace, in cells, for its length rule. */
internal fun BuildingGrid.longestOf(part: BuildingPart): Double =
    when (part) {
        is BuildingPart.Column -> {
            storeys[part.storey].toDouble()
        }

        is BuildingPart.Beam -> {
            bayLength(part.line, part.bay).toDouble()
        }

        is BuildingPart.Wall -> {
            max(bayLength(part.line, part.bay), storeys[part.storey]).toDouble()
        }

        is BuildingPart.Brace -> {
            hypot(bayLength(part.line, part.bay).toDouble(), storeys[part.storey].toDouble())
        }

        is BuildingPart.Slab -> {
            sidesOf(part.bay).let { (x, y) -> min(x, y).toDouble() }
        }
    }

/** The difference between two lengths too small to count. */
private const val COST_SLACK = 1e-9

/** True when [a] is within [slack] of [b]. */
internal fun near(
    a: Double,
    b: Double,
    slack: Double = 1e-9,
): Boolean = abs(a - b) <= slack
