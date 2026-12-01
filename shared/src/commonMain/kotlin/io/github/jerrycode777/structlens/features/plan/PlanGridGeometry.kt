package io.github.jerrycode777.structlens.features.plan

import io.github.jerrycode777.structlens.core.domain.PlanCell
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.PlanWall
import io.github.jerrycode777.structlens.core.domain.WallDirection
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * The part of the grid that is on screen: [size] squares each way, starting at [firstColumn] and
 * [firstRow]. The whole grid, or half of it each way when zoomed in so that a square is twice as big.
 */
internal data class GridWindow(
    val firstColumn: Int = 0,
    val firstRow: Int = 0,
    val size: Int = PlanSketch.GRID_SIZE,
) {
    val columns: IntRange get() = firstColumn until firstColumn + size
    val rows: IntRange get() = firstRow until firstRow + size
    val isZoomed: Boolean get() = size < PlanSketch.GRID_SIZE

    /** This window moved by whole squares, kept inside the grid. */
    fun movedBy(
        columns: Int,
        rows: Int,
    ): GridWindow = at(firstColumn + columns, firstRow + rows, size)

    companion object {
        val WHOLE = GridWindow()
        const val ZOOMED_SIZE = PlanSketch.GRID_SIZE / 2

        /** How far one press of a pan button moves the zoomed view. */
        const val PAN_STEP = ZOOMED_SIZE / 2

        private fun at(
            column: Int,
            row: Int,
            size: Int,
        ): GridWindow {
            val last = PlanSketch.GRID_SIZE - size
            return GridWindow(column.coerceIn(0, last), row.coerceIn(0, last), size)
        }

        /** The zoomed view centred on what is drawn, or on the middle of the grid when nothing is. */
        fun zoomedOn(sketch: PlanSketch): GridWindow {
            val cells = sketch.cells
            val middle = PlanSketch.GRID_SIZE / 2
            val column =
                if (cells.isEmpty()) {
                    middle
                } else {
                    (cells.minOf { it.column } + cells.maxOf { it.column } + 1) /
                        2
                }
            val row = if (cells.isEmpty()) middle else (cells.minOf { it.row } + cells.maxOf { it.row } + 1) / 2
            return at(column - ZOOMED_SIZE / 2, row - ZOOMED_SIZE / 2, ZOOMED_SIZE)
        }
    }
}

/**
 * Where the squares and edges of the plan grid are inside a square drawing area of [side] pixels
 * that shows [window]. A margin is left around the grid for the "front" marker, and so that a finger
 * can reach the outer edges. No Compose here: the same numbers serve drawing, touch and tests.
 */
internal class PlanGridGeometry(
    val side: Float,
    val window: GridWindow = GridWindow.WHOLE,
) {
    val margin: Float = side * MARGIN_SHARE
    val cell: Float = (side - 2 * margin) / window.size

    /** A horizontal position in squares from the left of the whole grid; 2.5 is the middle of the third column. */
    fun gridX(x: Float): Float = window.firstColumn + (x - margin) / cell

    /** A vertical position in squares from the top of the whole grid. */
    fun gridY(y: Float): Float = window.firstRow + (y - margin) / cell

    /** The square under a point, or null when the point is outside the part of the grid on screen. */
    fun cellAt(
        x: Float,
        y: Float,
    ): PlanCell? {
        val column = floor(gridX(x)).toInt()
        val row = floor(gridY(y)).toInt()
        return PlanCell(column, row).takeIf { column in window.columns && row in window.rows }
    }

    /** The grid edge nearest to a point, or null when the point is further than half a square outside the grid. */
    fun edgeAt(
        x: Float,
        y: Float,
    ): PlanWall? {
        val gridX = gridX(x)
        val gridY = gridY(y)
        val lastColumnLine = window.columns.last + 1
        val lastRowLine = window.rows.last + 1
        if (gridX !in window.firstColumn - REACH..lastColumnLine + REACH) return null
        if (gridY !in window.firstRow - REACH..lastRowLine + REACH) return null
        val nearestColumnLine = gridX.roundToInt().coerceIn(window.firstColumn, lastColumnLine)
        val nearestRowLine = gridY.roundToInt().coerceIn(window.firstRow, lastRowLine)
        val column = floor(gridX).toInt().coerceIn(window.columns)
        val row = floor(gridY).toInt().coerceIn(window.rows)
        return if (abs(gridY - nearestRowLine) <= abs(gridX - nearestColumnLine)) {
            PlanWall(column, nearestRowLine, WallDirection.HORIZONTAL)
        } else {
            PlanWall(nearestColumnLine, row, WallDirection.VERTICAL)
        }
    }

    /** Left and top of a square, in pixels. */
    fun cornerOf(cell: PlanCell): Pair<Float, Float> = columnLine(cell.column) to rowLine(cell.row)

    /** Middle of a square, in pixels. */
    fun centreOf(cell: PlanCell): Pair<Float, Float> =
        columnLine(cell.column) + this.cell / 2 to rowLine(cell.row) + this.cell / 2

    /** Middle of an edge, in pixels. */
    fun middleOf(wall: PlanWall): Pair<Float, Float> =
        when (wall.direction) {
            WallDirection.HORIZONTAL -> columnLine(wall.column) + cell / 2 to rowLine(wall.row)
            WallDirection.VERTICAL -> columnLine(wall.column) to rowLine(wall.row) + cell / 2
        }

    /** Pixel position of the vertical grid line number [index], counted from the left of the whole grid. */
    fun columnLine(index: Int): Float = margin + (index - window.firstColumn) * cell

    /** Pixel position of the horizontal grid line number [index], counted from the top of the whole grid. */
    fun rowLine(index: Int): Float = margin + (index - window.firstRow) * cell

    private companion object {
        const val MARGIN_SHARE = 0.06f
        const val REACH = 0.5f
    }
}
