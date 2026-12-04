package io.github.jerrycode777.structlens.features.game.building

import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingEdit
import io.github.jerrycode777.structlens.core.game.BuildingGrid
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.BuildingView
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.editableIn
import io.github.jerrycode777.structlens.core.game.linesIn
import io.github.jerrycode777.structlens.core.game.onLine
import kotlin.math.abs

/*
 * Building in an elevation: the flat frame of one line, its nodes along the line and its levels up.
 * The same parts as the plan, with the same ids, so a column set in one view is that column in the
 * other. Core says what may be built; these only say what a tap on the frame means.
 */

/** A place on the frame of a line a tap can mean, with positions counted along the line. */
internal sealed interface FrameTarget {
    /** The column at node [at] along the line, through [storey]. */
    data class Column(
        val at: Int,
        val storey: Int,
    ) : FrameTarget

    /** The beam over bay [bay] of the line at level [level] (1 for the first floor up). */
    data class Beam(
        val bay: Int,
        val level: Int,
    ) : FrameTarget

    /** The panel of bay [bay] through [storey], for a wall or a brace; [rising] is the diagonal nearer the tap. */
    data class Panel(
        val bay: Int,
        val storey: Int,
        val rising: Boolean = true,
    ) : FrameTarget
}

internal fun braceId(
    line: FrameLine,
    bay: Int,
    storey: Int,
) = "r-${line.id}-$bay-$storey"

/** The storey whose height holds [y] (in cells from the ground), or null above the roof or under the ground. */
internal fun BuildingGrid.storeyAt(y: Float): Int? =
    storeys.indices.firstOrNull {
        y >= heightOf(it) &&
            y <= heightOf(it + 1)
    }

/**
 * The place on the frame of [line] nearest to [x] along it and [y] up, in cells, that [tool] works on,
 * or null. A column is a node's upright through a storey; a beam a bay at a floor; a wall or a brace a
 * panel. Taking away finds a column first, then a beam, then a panel.
 */
internal fun BuildingGrid.frameTargetAt(
    line: FrameLine,
    x: Float,
    y: Float,
    tool: BuildingTool,
    reach: Float = NODE_REACH,
): FrameTarget? {
    val along = along(line)
    val column =
        along.indices
            .filter { abs(along[it] - x) <= reach }
            .minByOrNull { abs(along[it] - x) }
            ?.let { at -> storeyAt(y)?.let { FrameTarget.Column(at, it) } }
    val bay = (0 until along.size - 1).firstOrNull { x > along[it] && x < along[it + 1] }
    val beam =
        bay?.let { b ->
            (1..levels)
                .filter { abs(heightOf(it) - y) <= reach }
                .minByOrNull { abs(heightOf(it) - y) }
                ?.let { FrameTarget.Beam(b, it) }
        }
    val panel =
        bay?.let { b ->
            storeyAt(y)?.let { s ->
                // The diagonal nearer the tap: rising goes from the lower start to the upper far end.
                val u = (x - along[b]) / (along[b + 1] - along[b])
                val v = (y - heightOf(s)) / storeys[s]
                FrameTarget.Panel(b, s, rising = abs(u - v) <= abs(u - (1 - v)))
            }
        }
    return when (tool) {
        is BuildingTool.Column -> column
        is BuildingTool.Beam -> beam
        BuildingTool.Wall, BuildingTool.Brace -> panel
        is BuildingTool.Slab -> null
        BuildingTool.Remove -> column ?: beam ?: panel
    }
}

/** The part [tool] puts at [target] on the frame of [line] in [grid], or null when it puts nothing there. */
internal fun framePartFor(
    grid: BuildingGrid,
    line: FrameLine,
    tool: BuildingTool,
    target: FrameTarget,
): BuildingPart? =
    when {
        tool is BuildingTool.Column && target is FrameTarget.Column -> {
            val node = grid.nodeOn(line, target.at)
            BuildingPart.Column(columnId(node, target.storey), node, target.storey, tool.type)
        }

        tool is BuildingTool.Beam && target is FrameTarget.Beam -> {
            BuildingPart.Beam(beamId(line, target.bay, target.level), line, target.bay, target.level, tool.type)
        }

        tool == BuildingTool.Wall && target is FrameTarget.Panel -> {
            BuildingPart.Wall(wallId(line, target.bay, target.storey), line, target.bay, target.storey)
        }

        tool == BuildingTool.Brace && target is FrameTarget.Panel -> {
            BuildingPart.Brace(braceId(line, target.bay, target.storey), line, target.bay, target.storey, target.rising)
        }

        else -> {
            null
        }
    }

/** The part of [parts] at [target] on the frame of [line], or null. */
internal fun framePartAt(
    grid: BuildingGrid,
    parts: List<BuildingPart>,
    line: FrameLine,
    target: FrameTarget,
): BuildingPart? =
    when (target) {
        is FrameTarget.Column -> {
            val node = grid.nodeOn(line, target.at)
            parts.firstOrNull { it is BuildingPart.Column && it.at == node && it.storey == target.storey }
        }

        is FrameTarget.Beam -> {
            parts.firstOrNull {
                it is BuildingPart.Beam && it.line == line && it.bay == target.bay &&
                    it.level == target.level
            }
        }

        is FrameTarget.Panel -> {
            parts.firstOrNull {
                (it is BuildingPart.Wall && it.line == line && it.bay == target.bay && it.storey == target.storey) ||
                    (it is BuildingPart.Brace && it.line == line && it.bay == target.bay && it.storey == target.storey)
            }
        }
    }

/** Every place [tool] could put a part on the frame of [line] now, for the elevation to light up. */
internal fun framePlacesFor(
    level: BuildingLevel,
    build: BuildingBuild,
    line: FrameLine,
    tool: BuildingTool,
): List<FrameTarget> {
    val grid = level.grid
    val bays = 0 until grid.baysOn(line)
    val targets: List<FrameTarget> =
        when (tool) {
            is BuildingTool.Column -> {
                grid.along(line).indices.flatMap { at ->
                    grid.storeys.indices.map { FrameTarget.Column(at, it) }
                }
            }

            is BuildingTool.Beam -> {
                bays.flatMap { b -> (1..grid.levels).map { FrameTarget.Beam(b, it) } }
            }

            BuildingTool.Wall, BuildingTool.Brace -> {
                bays.flatMap { b ->
                    grid.storeys.indices.map { FrameTarget.Panel(b, it) }
                }
            }

            is BuildingTool.Slab, BuildingTool.Remove -> {
                emptyList()
            }
        }
    return targets.filter { target ->
        val part = framePartFor(grid, line, tool, target) ?: return@filter false
        BuildingView.ELEVATION in part.editableIn &&
            applyAll(level, build, listOf(BuildingEdit.Add(part))).first != null
    }
}

/**
 * The storey the plan should show for [part], and a line whose elevation shows it: where a part chosen
 * in one view is found in the other. [line] stays when it already shows the part.
 */
internal fun whereToShow(
    grid: BuildingGrid,
    part: BuildingPart,
    line: FrameLine,
): Pair<Int, FrameLine> {
    val storey =
        when (part) {
            is BuildingPart.Column -> part.storey
            is BuildingPart.Beam -> part.level - 1
            is BuildingPart.Wall -> part.storey
            is BuildingPart.Brace -> part.storey
            is BuildingPart.Slab -> part.level - 1
        }
    val lines = part.linesIn(grid)
    return storey to (if (line in lines || lines.isEmpty()) line else lines.first())
}

/** True when the node [at] of [grid] lies on [line]: for the cut ends of beams crossing it. */
internal fun BuildingGrid.positionOn(
    line: FrameLine,
    node: PlanNode,
): Int? = if (node.onLine(line)) (if (line.axis == Axis.X) xs[node.i] else ys[node.j]) else null
