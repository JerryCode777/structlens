package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingGrid
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.partsOn
import io.github.jerrycode777.structlens.features.game.GameColors
import io.github.jerrycode777.structlens.features.game.cell
import io.github.jerrycode777.structlens.features.plan.freehand.CanvasView
import kotlin.math.max

/*
 * The studio's solution drawn as a ghost over the player's own build: dashed outlines in the blue of
 * a drawing, light enough that the player's parts show through, heavy parts drawn wider than light
 * ones, so what differs from the player's build can be read. And the line the senior's second hint
 * points at, marked as with a highlighter under the parts.
 */

/** The parts of [ghost] that the plan of [storey] shows, drawn as dashed outlines. */
internal fun DrawScope.drawGhostPlan(
    grid: BuildingGrid,
    ghost: List<BuildingPart>,
    storey: Int,
    view: CanvasView,
    colors: GameColors,
) {
    val cell = view.scale
    val color = colors.steel.copy(alpha = GHOST_ALPHA)
    val dash = PathEffect.dashPathEffect(floatArrayOf(cell * GHOST_DASH, cell * GHOST_DASH / 2))

    fun nodeAt(node: PlanNode) = view.cell(grid.xs[node.i].toFloat(), grid.ys[node.j].toFloat())

    fun edge(
        line: FrameLine,
        bay: Int,
    ) = nodeAt(grid.nodeOn(line, bay)) to nodeAt(grid.nodeOn(line, bay + 1))

    for (part in ghost) {
        when (part) {
            is BuildingPart.Slab -> {
                if (part.level != ceilingOf(storey)) continue
                val a = view.cell(grid.xs[part.bay.i].toFloat(), grid.ys[part.bay.j + 1].toFloat())
                val b = view.cell(grid.xs[part.bay.i + 1].toFloat(), grid.ys[part.bay.j].toFloat())
                val inset = cell * GHOST_SLAB_INSET
                drawRect(
                    color,
                    a + Offset(inset, inset),
                    Size(b.x - a.x - inset * 2, b.y - a.y - inset * 2),
                    style = Stroke(max(1.5f, cell * GHOST_LINE), pathEffect = dash),
                )
            }

            is BuildingPart.Beam -> {
                if (part.level != ceilingOf(storey)) continue
                val (a, b) = edge(part.line, part.bay)
                drawLine(color, a, b, cell * ghostWidth(part.type), StrokeCap.Butt, dash)
            }

            is BuildingPart.Wall -> {
                if (part.storey != storey) continue
                // A wall: a pale blue strip, dashed down its middle, wider than any beam.
                val (a, b) = edge(part.line, part.bay)
                drawLine(colors.steel.copy(alpha = GHOST_FILL), a, b, cell * GHOST_WALL, StrokeCap.Butt)
                drawLine(color, a, b, cell * GHOST_LINE * 2, StrokeCap.Butt, dash)
            }

            is BuildingPart.Brace -> {
                if (part.storey != storey) continue
                // A brace has no shape in plan: a slanted tick across the middle of its bay says one is there.
                val (a, b) = edge(part.line, part.bay)
                val middle = (a + b) / 2f
                val tick = cell * GHOST_TICK
                drawLine(color, middle + Offset(-tick, tick), middle + Offset(tick, -tick), cell * GHOST_LINE * 2)
                drawLine(color, a, b, cell * GHOST_LINE, StrokeCap.Butt, dash)
            }

            is BuildingPart.Column -> {
                if (part.storey != storey) continue
                val c = nodeAt(part.at)
                val half = cell * ghostWidth(part.type) * GHOST_COLUMN
                drawRect(
                    color,
                    Offset(c.x - half, c.y - half),
                    Size(half * 2, half * 2),
                    style = Stroke(max(1.5f, cell * GHOST_LINE * 2)),
                )
            }
        }
    }
}

/** The parts of [ghost] in the frame of [line], drawn as dashed outlines over the frame. */
internal fun DrawScope.drawGhostFrame(
    grid: BuildingGrid,
    ghost: List<BuildingPart>,
    line: FrameLine,
    view: CanvasView,
    colors: GameColors,
) {
    val cell = view.scale
    val color = colors.steel.copy(alpha = GHOST_ALPHA)
    val dash = PathEffect.dashPathEffect(floatArrayOf(cell * GHOST_DASH, cell * GHOST_DASH / 2))
    val along = grid.along(line)

    fun p(
        i: Int,
        k: Int,
    ) = view.cell(along[i].toFloat(), grid.heightOf(k).toFloat())

    fun indexOn(node: PlanNode) = if (line.axis == Axis.X) node.i else node.j

    for (part in ghost.partsOn(line, grid)) {
        when (part) {
            is BuildingPart.Column -> {
                val i = indexOn(part.at)
                drawLine(
                    color,
                    p(i, part.storey),
                    p(i, part.storey + 1),
                    cell * ghostWidth(part.type),
                    StrokeCap.Butt,
                    dash,
                )
            }

            is BuildingPart.Beam -> {
                drawLine(
                    color,
                    p(part.bay, part.level),
                    p(part.bay + 1, part.level),
                    cell * ghostWidth(part.type),
                    StrokeCap.Butt,
                    dash,
                )
            }

            is BuildingPart.Wall -> {
                val a = p(part.bay, part.storey + 1)
                val b = p(part.bay + 1, part.storey)
                val inset = cell * GHOST_SLAB_INSET
                val panel = Size(b.x - a.x - inset * 2, b.y - a.y - inset * 2)
                drawRect(colors.steel.copy(alpha = GHOST_FILL), a + Offset(inset, inset), panel)
                drawRect(
                    color,
                    a + Offset(inset, inset),
                    panel,
                    style = Stroke(cell * GHOST_LINE * 2, pathEffect = dash),
                )
                drawLine(
                    color,
                    a + Offset(inset, inset),
                    b - Offset(inset, inset),
                    cell * GHOST_LINE,
                    pathEffect = dash,
                )
                drawLine(
                    color,
                    Offset(a.x + inset, b.y - inset),
                    Offset(b.x - inset, a.y + inset),
                    cell * GHOST_LINE,
                    pathEffect = dash,
                )
            }

            is BuildingPart.Brace -> {
                val low = if (part.rising) part.bay else part.bay + 1
                val high = if (part.rising) part.bay + 1 else part.bay
                drawLine(
                    color,
                    p(low, part.storey),
                    p(high, part.storey + 1),
                    cell * ghostWidth(PartType.BRACE),
                    StrokeCap.Butt,
                    dash,
                )
            }

            is BuildingPart.Slab -> {
                Unit
            }
        }
    }
}

/** The line [line] of the plan marked as with a highlighter, from its first node to its last. */
internal fun DrawScope.drawMarkedLine(
    grid: BuildingGrid,
    line: FrameLine,
    view: CanvasView,
    colors: GameColors,
) {
    if (!grid.has(line)) return
    val last = grid.along(line).lastIndex
    val a = grid.nodeOn(line, 0)
    val b = grid.nodeOn(line, last)
    val from = view.cell(grid.xs[a.i].toFloat(), grid.ys[a.j].toFloat())
    val to = view.cell(grid.xs[b.i].toFloat(), grid.ys[b.j].toFloat())
    drawLine(colors.coin.copy(alpha = MARK_ALPHA), from, to, view.scale * MARK_WIDE, StrokeCap.Round)
    // Its edge dashed in the coin's darker tone, so the band reads on any floor.
    val dash = PathEffect.dashPathEffect(floatArrayOf(view.scale * GHOST_DASH, view.scale * GHOST_DASH / 2))
    val across =
        if (line.axis == Axis.X) Offset(0f, view.scale * MARK_WIDE / 2) else Offset(view.scale * MARK_WIDE / 2, 0f)
    for (side in listOf(across, -across)) {
        drawLine(colors.coinEdge, from + side, to + side, max(1.5f, view.scale * GHOST_LINE), pathEffect = dash)
    }
}

/** How wide a ghost part of [type] is drawn, in cells: a heavy part wider than a light one. */
private fun ghostWidth(type: PartType): Float =
    when (type) {
        PartType.HEAVY_BEAM, PartType.HEAVY_COLUMN -> GHOST_HEAVY
        PartType.LIGHT_BEAM, PartType.LIGHT_COLUMN -> GHOST_LIGHT
        PartType.BRACE -> GHOST_LIGHT
        PartType.WALL -> GHOST_WALL
    }

private const val GHOST_ALPHA = 0.85f
private const val GHOST_FILL = 0.3f
private const val GHOST_DASH = 0.22f
private const val GHOST_LINE = 0.035f
private const val GHOST_LIGHT = 0.09f
private const val GHOST_HEAVY = 0.2f
private const val GHOST_WALL = 0.26f
private const val GHOST_COLUMN = 1.6f
private const val GHOST_TICK = 0.22f
private const val GHOST_SLAB_INSET = 0.18f
private const val MARK_ALPHA = 0.7f
private const val MARK_WIDE = 0.7f
