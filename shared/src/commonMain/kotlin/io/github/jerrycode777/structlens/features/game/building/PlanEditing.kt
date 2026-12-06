package io.github.jerrycode777.structlens.features.game.building

import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingEdit
import io.github.jerrycode777.structlens.core.game.BuildingGrid
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.BuildingView
import io.github.jerrycode777.structlens.core.game.EditRefusal
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.PartKind
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.PlanBay
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.SlabType
import io.github.jerrycode777.structlens.core.game.applying
import io.github.jerrycode777.structlens.core.game.checkBuildingEdit
import io.github.jerrycode777.structlens.core.game.costIn
import io.github.jerrycode777.structlens.core.game.editableIn
import kotlin.math.abs
import kotlin.math.min

/*
 * Building in plan, as pure functions a screen calls and a test checks: what a tap or a drag on the
 * plan of one storey means, which parts it adds, and which places a part could go next. Every rule
 * of what may be built is core's (checkBuildingEdit); nothing here decides it.
 */

/**
 * What the player has in hand, in the plan and in an elevation alike. Core says which view each part
 * is placed in: a slab only in plan, a brace only in an elevation.
 */
internal sealed interface BuildingTool {
    data class Column(
        val type: PartType,
    ) : BuildingTool

    data class Beam(
        val type: PartType,
    ) : BuildingTool

    data object Wall : BuildingTool

    data object Brace : BuildingTool

    data class Slab(
        val type: SlabType,
    ) : BuildingTool

    data object Remove : BuildingTool
}

/** A place on the plan a tap can mean: a crossing of two lines, one side of a bay on a line, or a bay. */
internal sealed interface PlanTarget {
    data class Node(
        val at: PlanNode,
    ) : PlanTarget

    data class Edge(
        val line: FrameLine,
        val bay: Int,
    ) : PlanTarget

    data class Bay(
        val bay: PlanBay,
    ) : PlanTarget
}

/*
 * The id of a part says where it is, so the same place has the same id in every view, and putting a
 * part back where it was gives it its old id again. Core refuses two parts in one place, so two parts
 * never share one.
 */
internal fun columnId(
    at: PlanNode,
    storey: Int,
) = "c-${at.i}-${at.j}-$storey"

internal fun beamId(
    line: FrameLine,
    bay: Int,
    level: Int,
) = "b-${line.id}-$bay-$level"

internal fun wallId(
    line: FrameLine,
    bay: Int,
    storey: Int,
) = "w-${line.id}-$bay-$storey"

internal fun slabId(
    bay: PlanBay,
    level: Int,
) = "s-${bay.i}-${bay.j}-$level"

/** The level of the floor over [storey]: where its beams and its slabs are. */
internal fun ceilingOf(storey: Int) = storey + 1

/** True when the plan of [storey] shows this part as its own: in that storey, or in the floor over it. */
internal fun BuildingPart.isOnStorey(storey: Int): Boolean =
    when (this) {
        is BuildingPart.Column -> this.storey == storey
        is BuildingPart.Beam -> level == ceilingOf(storey)
        is BuildingPart.Wall -> this.storey == storey
        is BuildingPart.Brace -> this.storey == storey
        is BuildingPart.Slab -> level == ceilingOf(storey)
    }

/**
 * The place on the plan nearest to [x], [y] (in cells, y growing towards the back) that [tool] works
 * on, or null when the point is too far from any. A column goes on a node; a wall on an edge; a slab
 * in a bay; taking away finds the nearest of all three.
 */
internal fun BuildingGrid.targetAt(
    x: Float,
    y: Float,
    tool: BuildingTool,
    reach: Float = NODE_REACH,
): PlanTarget? =
    when (tool) {
        is BuildingTool.Column, is BuildingTool.Beam -> {
            nodeAt(x, y, reach)?.let { PlanTarget.Node(it) }
        }

        BuildingTool.Wall -> {
            edgeAt(x, y, reach)
        }

        // A brace is placed in an elevation only.
        BuildingTool.Brace -> {
            null
        }

        is BuildingTool.Slab -> {
            bayAt(x, y)?.let { PlanTarget.Bay(it) }
        }

        BuildingTool.Remove -> {
            nodeAt(x, y, reach)?.let { PlanTarget.Node(it) } ?: edgeAt(x, y, reach)
                ?: bayAt(x, y)?.let { PlanTarget.Bay(it) }
        }
    }

/** The crossing of lines within [reach] cells of [x], [y], or null. */
internal fun BuildingGrid.nodeAt(
    x: Float,
    y: Float,
    reach: Float = NODE_REACH,
): PlanNode? {
    val i = xs.indices.minByOrNull { abs(xs[it] - x) } ?: return null
    val j = ys.indices.minByOrNull { abs(ys[it] - y) } ?: return null
    return PlanNode(i, j).takeIf { abs(xs[i] - x) <= reach && abs(ys[j] - y) <= reach }
}

/** The bay [x], [y] lies in, or null outside the grid. */
internal fun BuildingGrid.bayAt(
    x: Float,
    y: Float,
): PlanBay? {
    val i = (0 until xs.size - 1).firstOrNull { x >= xs[it] && x <= xs[it + 1] } ?: return null
    val j = (0 until ys.size - 1).firstOrNull { y >= ys[it] && y <= ys[it + 1] } ?: return null
    return PlanBay(i, j)
}

/** The side of a bay on a line within [reach] cells of [x], [y], away from the crossings, or null. */
internal fun BuildingGrid.edgeAt(
    x: Float,
    y: Float,
    reach: Float = NODE_REACH,
): PlanTarget.Edge? {
    val alongX =
        ys.indices
            .filter { abs(ys[it] - y) <= reach }
            .minByOrNull { abs(ys[it] - y) }
            ?.let { j ->
                (0 until xs.size - 1).firstOrNull { x > xs[it] && x < xs[it + 1] }?.let {
                    PlanTarget.Edge(
                        FrameLine(Axis.X, j),
                        it,
                    )
                }
            }
    val alongY =
        xs.indices
            .filter { abs(xs[it] - x) <= reach }
            .minByOrNull { abs(xs[it] - x) }
            ?.let { i ->
                (0 until ys.size - 1).firstOrNull { y > ys[it] && y < ys[it + 1] }?.let {
                    PlanTarget.Edge(
                        FrameLine(Axis.Y, i),
                        it,
                    )
                }
            }
    return when {
        alongX == null -> alongY

        alongY == null -> alongX

        // Near both, the nearer line wins.
        abs(ys[alongX.line.index] - y) <= abs(xs[alongY.line.index] - x) -> alongX

        else -> alongY
    }
}

/** The part of [parts] at [target] on the plan of [storey], or null. A node finds its column, an edge its beam or wall, a bay its slab. */
internal fun partAt(
    parts: List<BuildingPart>,
    target: PlanTarget,
    storey: Int,
): BuildingPart? =
    parts.firstOrNull { part ->
        part.isOnStorey(storey) &&
            when (target) {
                is PlanTarget.Node -> part is BuildingPart.Column && part.at == target.at
                is PlanTarget.Edge -> (part is BuildingPart.Wall && part.line == target.line && part.bay == target.bay)
                is PlanTarget.Bay -> part is BuildingPart.Slab && part.bay == target.bay
            }
    } ?: (target as? PlanTarget.Edge)?.let { edge ->
        parts.firstOrNull {
            it is BuildingPart.Beam && it.isOnStorey(storey) && it.line == edge.line &&
                it.bay == edge.bay
        }
    }

/** The line both [a] and [b] lie on, or null when they share none or are the same node. */
internal fun lineThrough(
    a: PlanNode,
    b: PlanNode,
): FrameLine? =
    when {
        a == b -> null
        a.j == b.j -> FrameLine(Axis.X, a.j)
        a.i == b.i -> FrameLine(Axis.Y, a.i)
        else -> null
    }

/** The beams of [type] at [level] from [a] to [b] along their line, one for each bay between, or empty when they share no line. */
internal fun beamsBetween(
    a: PlanNode,
    b: PlanNode,
    level: Int,
    type: PartType,
): List<BuildingPart.Beam> {
    val line = lineThrough(a, b) ?: return emptyList()
    val (from, to) = if (line.axis == Axis.X) a.i to b.i else a.j to b.j
    return (min(from, to) until maxOf(from, to)).map { bay ->
        BuildingPart.Beam(beamId(line, bay, level), line, bay, level, type)
    }
}

/** The part [tool] puts at [target] on the plan of [storey], or null when it puts nothing there. */
internal fun partFor(
    tool: BuildingTool,
    target: PlanTarget,
    storey: Int,
): BuildingPart? =
    when {
        tool is BuildingTool.Column && target is PlanTarget.Node -> {
            BuildingPart.Column(columnId(target.at, storey), target.at, storey, tool.type)
        }

        tool is BuildingTool.Wall && target is PlanTarget.Edge -> {
            BuildingPart.Wall(wallId(target.line, target.bay, storey), target.line, target.bay, storey)
        }

        tool is BuildingTool.Slab && target is PlanTarget.Bay -> {
            val level = ceilingOf(storey)
            BuildingPart.Slab(slabId(target.bay, level), target.bay, level, tool.type)
        }

        else -> {
            null
        }
    }

/**
 * [edits] made one after the other to [build], each checked by core against the build as the ones
 * before it left it. The build after all of them, or the first refusal: a drag that adds three beams
 * adds all three or none.
 */
internal fun applyAll(
    level: BuildingLevel,
    build: BuildingBuild,
    edits: List<BuildingEdit>,
): Pair<BuildingBuild?, EditRefusal?> {
    if (edits.isEmpty()) return null to null
    var now = build
    for (edit in edits) {
        val refusal = checkBuildingEdit(level, now, edit)
        if (refusal != null) return null to refusal
        now = now.applying(edit)
    }
    return now to null
}

/**
 * What a change would cost, [price], against the coins [left] before it: the two numbers a player
 * compares, the second the one the coin counter shows. [short] is how many more it needs.
 */
internal data class CoinCheck(
    val price: Int,
    val left: Int,
) {
    val short: Int get() = (price - left).coerceAtLeast(0)
}

/**
 * What [edits] would cost if they were all made on [build], and the coins of [level]'s budget left
 * before them. A part that takes another's place costs only the difference.
 */
internal fun coinCheck(
    level: BuildingLevel,
    build: BuildingBuild,
    edits: List<BuildingEdit>,
): CoinCheck {
    val now = build.costIn(level.grid)
    val after = edits.fold(build) { built, edit -> built.applying(edit) }.costIn(level.grid)
    return CoinCheck(price = after - now, left = level.budget - now)
}

/**
 * The nodes a beam of [type] started at [start] could reach on the plan of [storey]: along both
 * lines through it, every node to which all the beams on the way could be built. These are the ends
 * the plan lights up after a first tap.
 */
internal fun beamEndsFrom(
    level: BuildingLevel,
    build: BuildingBuild,
    start: PlanNode,
    storey: Int,
    type: PartType,
): List<PlanNode> {
    val grid = level.grid
    val candidates =
        grid.xs.indices.map { PlanNode(it, start.j) } + grid.ys.indices.map { PlanNode(start.i, it) }
    return candidates.filter { end ->
        end != start &&
            applyAll(
                level,
                build,
                beamsBetween(start, end, ceilingOf(storey), type).map { BuildingEdit.Add(it) },
            ).first !=
            null
    }
}

/** Every place [tool] could put a part on the plan of [storey] now, for the plan to light up. */
internal fun placesFor(
    level: BuildingLevel,
    build: BuildingBuild,
    tool: BuildingTool,
    storey: Int,
): List<PlanTarget> {
    val grid = level.grid
    val targets: List<PlanTarget> =
        when (tool) {
            is BuildingTool.Column -> {
                grid.xs.indices.flatMap { i ->
                    grid.ys.indices.map { j -> PlanTarget.Node(PlanNode(i, j)) }
                }
            }

            BuildingTool.Wall -> {
                grid.lines.flatMap { line ->
                    (0 until grid.baysOn(line)).map { PlanTarget.Edge(line, it) }
                }
            }

            is BuildingTool.Slab -> {
                grid.allBaysOf().map { PlanTarget.Bay(it) }
            }

            is BuildingTool.Beam, BuildingTool.Brace, BuildingTool.Remove -> {
                emptyList()
            }
        }
    return targets.filter { target ->
        val part = partFor(tool, target, storey) ?: return@filter false
        BuildingView.PLAN in part.editableIn && applyAll(level, build, listOf(BuildingEdit.Add(part))).first != null
    }
}

private fun BuildingGrid.allBaysOf(): List<PlanBay> =
    (0 until ys.size - 1).flatMap { j -> (0 until xs.size - 1).map { i -> PlanBay(i, j) } }

/** The types of [kind] a level offers, in the order of [PartType]. */
internal fun BuildingLevel.typesOf(kind: PartKind): List<PartType> =
    PartType.entries.filter {
        it.kind == kind &&
            it in allowed
    }

/** How near a tap must be to a crossing or a line, in cells, to mean it. */
internal const val NODE_REACH = 0.6f
