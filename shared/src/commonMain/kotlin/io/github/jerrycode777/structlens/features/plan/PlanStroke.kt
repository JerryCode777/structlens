package io.github.jerrycode777.structlens.features.plan

import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.PlanWall
import io.github.jerrycode777.structlens.core.domain.WallDirection
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * One finger stroke on the grid, from down to up, and the sketch it leaves. A stroke either draws
 * or erases, decided by what it starts on.
 *
 * Squares are painted along the path of the finger, with the gaps of a fast movement filled in.
 *
 * Walls are made for a finger rather than a pen. A drag does not have to follow a grid line: once
 * the finger has moved a little, the stroke settles on the nearest line running the way the finger
 * goes, and from then on only the distance along that line matters. Wobble across it is ignored,
 * and dragging back shortens the wall. A tap without a drag sets one square of wall on the nearest
 * edge. A wall belongs to the building: edges away from it are skipped.
 */
internal class PlanStroke(
    private val geometry: PlanGridGeometry,
    private val tool: PlanTool,
    private val start: PlanSketch,
) {
    /** The sketch as this stroke leaves it so far. */
    var sketch: PlanSketch = start
        private set

    private var drawing: Boolean? = null
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var line: WallLine? = null

    private class WallLine(
        val direction: WallDirection,
        /** Number of the grid line the wall runs on. */
        val index: Int,
    )

    fun down(
        x: Float,
        y: Float,
    ) {
        downX = x
        downY = y
        lastX = x
        lastY = y
        if (tool == PlanTool.ROOMS) paint(x, y)
    }

    fun move(
        x: Float,
        y: Float,
    ) {
        when (tool) {
            PlanTool.ROOMS -> {
                // A fast finger skips squares between two events: walk the gap in half-square steps.
                val steps = max(1, ceil(hypot(x - lastX, y - lastY) / (geometry.cell / 2)).toInt())
                for (step in 1..steps) {
                    paint(lastX + (x - lastX) * step / steps, lastY + (y - lastY) * step / steps)
                }
            }

            PlanTool.WALLS -> {
                val settled = line ?: settle(x, y)?.also { line = it } ?: return
                stretch(settled, x, y)
            }
        }
        lastX = x
        lastY = y
    }

    fun up() {
        if (tool != PlanTool.WALLS || line != null) return
        val wall = geometry.edgeAt(downX, downY) ?: return
        if (wall.neighbours.none { it in start.cells }) return
        sketch = start.copy(walls = if (wall in start.walls) start.walls - wall else start.walls + wall).normalized()
    }

    private fun paint(
        x: Float,
        y: Float,
    ) {
        val cell = geometry.cellAt(x, y) ?: return
        val draw = drawing ?: (cell !in sketch.cells).also { drawing = it }
        sketch = sketch.copy(cells = if (draw) sketch.cells + cell else sketch.cells - cell).normalized()
    }

    /** Chooses the line once the finger has clearly set off in one direction. */
    private fun settle(
        x: Float,
        y: Float,
    ): WallLine? {
        val dx = x - downX
        val dy = y - downY
        if (hypot(dx, dy) < geometry.cell * SETTLE_AFTER) return null
        // A stroke that starts well outside the grid is not aimed at any line.
        if (geometry.edgeAt(downX, downY) == null) return null
        val window = geometry.window
        return if (abs(dx) >= abs(dy)) {
            val row = geometry.gridY(downY).roundToInt().coerceIn(window.firstRow, window.rows.last + 1)
            WallLine(WallDirection.HORIZONTAL, row)
        } else {
            val column = geometry.gridX(downX).roundToInt().coerceIn(window.firstColumn, window.columns.last + 1)
            WallLine(WallDirection.VERTICAL, column)
        }
    }

    /** The wall from where the finger went down to where it is now, along the settled line. */
    private fun stretch(
        line: WallLine,
        x: Float,
        y: Float,
    ) {
        val horizontal = line.direction == WallDirection.HORIZONTAL
        val from = if (horizontal) geometry.gridX(downX) else geometry.gridY(downY)
        val to = if (horizontal) geometry.gridX(x) else geometry.gridY(y)
        val visible = if (horizontal) geometry.window.columns else geometry.window.rows
        val first = floor(minOf(from, to)).toInt().coerceIn(visible)
        val last = floor(maxOf(from, to)).toInt().coerceIn(visible)
        val segments =
            (first..last)
                .map {
                    if (horizontal) {
                        PlanWall(
                            it,
                            line.index,
                            line.direction,
                        )
                    } else {
                        PlanWall(line.index, it, line.direction)
                    }
                }.filter { wall -> wall.neighbours.any { it in start.cells } }
        if (segments.isEmpty()) {
            sketch = start
            return
        }
        // Drawing or erasing is decided by the end of the wall where the finger went down.
        val origin = if (from <= to) segments.first() else segments.last()
        val draw = drawing ?: (origin !in start.walls).also { drawing = it }
        sketch = start.copy(walls = if (draw) start.walls + segments else start.walls - segments.toSet()).normalized()
    }

    private companion object {
        /** Share of a square the finger has to travel before a wall stroke settles on a line. */
        const val SETTLE_AFTER = 0.4f
    }
}
