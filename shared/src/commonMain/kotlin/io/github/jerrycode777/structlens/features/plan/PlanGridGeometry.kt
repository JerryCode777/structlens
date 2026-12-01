package io.github.jerrycode777.structlens.features.plan

import io.github.jerrycode777.structlens.core.domain.PlanCell
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.PlanWall
import io.github.jerrycode777.structlens.core.domain.WallDirection
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Where the squares and edges of the plan grid are inside a square drawing area of [side] pixels.
 * A margin is left around the grid for the "front" marker, and so that a finger can reach the
 * outer edges. No Compose here: the same numbers serve drawing, touch and tests.
 */
internal class PlanGridGeometry(
    val side: Float,
) {
    val margin: Float = side * MARGIN_SHARE
    val cell: Float = (side - 2 * margin) / PlanSketch.GRID_SIZE

    /** The square under a point, or null when the point is outside the grid. */
    fun cellAt(
        x: Float,
        y: Float,
    ): PlanCell? {
        val column = floor((x - margin) / cell).toInt()
        val row = floor((y - margin) / cell).toInt()
        return PlanCell(column, row).takeIf { column in GRID && row in GRID }
    }

    /** The grid edge nearest to a point, or null when the point is further than half a square outside the grid. */
    fun edgeAt(
        x: Float,
        y: Float,
    ): PlanWall? {
        val gridX = (x - margin) / cell
        val gridY = (y - margin) / cell
        val reach = -REACH..PlanSketch.GRID_SIZE + REACH
        if (gridX !in reach || gridY !in reach) return null
        val nearestColumnLine = gridX.roundToInt().coerceIn(0, PlanSketch.GRID_SIZE)
        val nearestRowLine = gridY.roundToInt().coerceIn(0, PlanSketch.GRID_SIZE)
        val column = floor(gridX).toInt().coerceIn(GRID)
        val row = floor(gridY).toInt().coerceIn(GRID)
        return if (abs(gridY - nearestRowLine) <= abs(gridX - nearestColumnLine)) {
            PlanWall(column, nearestRowLine, WallDirection.HORIZONTAL)
        } else {
            PlanWall(nearestColumnLine, row, WallDirection.VERTICAL)
        }
    }

    /** Left and top of a square, in pixels. */
    fun cornerOf(cell: PlanCell): Pair<Float, Float> = lineAt(cell.column) to lineAt(cell.row)

    /** Middle of a square, in pixels. */
    fun centreOf(cell: PlanCell): Pair<Float, Float> =
        lineAt(cell.column) + this.cell / 2 to lineAt(cell.row) + this.cell / 2

    /** Middle of an edge, in pixels. */
    fun middleOf(wall: PlanWall): Pair<Float, Float> =
        when (wall.direction) {
            WallDirection.HORIZONTAL -> lineAt(wall.column) + cell / 2 to lineAt(wall.row)
            WallDirection.VERTICAL -> lineAt(wall.column) to lineAt(wall.row) + cell / 2
        }

    /** Pixel position of grid line number [index], counted from the left or from the top. */
    fun lineAt(index: Int): Float = margin + index * cell

    private companion object {
        const val MARGIN_SHARE = 0.06f
        const val REACH = 0.5f
        val GRID = 0 until PlanSketch.GRID_SIZE
    }
}
