package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

/** One square of the plan grid. Columns count from the left, rows from the top, both from 0. */
@Serializable
data class PlanCell(
    val column: Int,
    val row: Int,
)

/** Which way a wall segment runs on the drawing. */
@Serializable
enum class WallDirection {
    /** Side to side: the segment is the top edge of its cell. */
    HORIZONTAL,

    /** Top to bottom: the segment is the left edge of its cell. */
    VERTICAL,
}

/**
 * One wall segment, one square long, lying on an edge of the grid. A [HORIZONTAL][WallDirection.HORIZONTAL]
 * segment is the top edge of the cell at ([column], [row]); a [VERTICAL][WallDirection.VERTICAL] one
 * is its left edge. The far edges of the grid use a column or row one past the last cell, so every
 * edge has exactly one name.
 */
@Serializable
data class PlanWall(
    val column: Int,
    val row: Int,
    val direction: WallDirection,
) {
    /** The cells on both sides of this segment; one of them is outside the grid on its border. */
    val neighbours: List<PlanCell>
        get() =
            when (direction) {
                WallDirection.HORIZONTAL -> listOf(PlanCell(column, row - 1), PlanCell(column, row))
                WallDirection.VERTICAL -> listOf(PlanCell(column - 1, row), PlanCell(column, row))
            }
}

/** A side of the drawing, used to say which one faces the street. */
@Serializable
enum class PlanSide { TOP, RIGHT, BOTTOM, LEFT }

/**
 * The plan of the home as its owner drew it on a square grid: which squares are inside the
 * building, where there are walls, how big one square is and which side of the drawing is the
 * front.
 *
 * It is a drawing from memory, not a survey: positions are rounded to whole squares, walls have no
 * thickness, material or openings, and it shows one storey only, the typical floor. The size of a
 * square is unknown until the owner chooses it; lengths and areas are then known in squares only.
 * Files written before the sketch existed load without one.
 */
@Serializable
data class PlanSketch(
    val cells: Set<PlanCell> = emptySet(),
    val walls: Set<PlanWall> = emptySet(),
    /** Side of one square in metres, one of [CELL_SIZES_METRES], or null while the owner has not said. */
    val cellSizeMetres: Double? = null,
    /** The side of the drawing that faces the street. The editor draws the grid with the front below. */
    val front: PlanSide = PlanSide.BOTTOM,
) {
    /** True when nothing was drawn. An empty sketch says nothing and asks for nothing. */
    val isEmpty: Boolean get() = cells.isEmpty()

    /**
     * This sketch with nothing that cannot be drawn: squares outside the grid, walls that do not
     * touch a square of the building, and a square size that is not one of the offered ones.
     */
    fun normalized(): PlanSketch {
        val inside = cells.filterTo(mutableSetOf()) { it.column in 0 until GRID_SIZE && it.row in 0 until GRID_SIZE }
        return copy(
            cells = inside,
            walls = walls.filterTo(mutableSetOf()) { wall -> wall.neighbours.any { it in inside } },
            cellSizeMetres = cellSizeMetres?.takeIf { it in CELL_SIZES_METRES },
        )
    }

    companion object {
        /** The grid is [GRID_SIZE] squares wide and high. */
        const val GRID_SIZE = 12

        /** The sizes of one square the owner can choose from, in metres. */
        val CELL_SIZES_METRES: List<Double> = listOf(0.5, 1.0, 1.5, 2.0)
    }
}
