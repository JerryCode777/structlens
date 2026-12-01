package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.PlanCell
import io.github.jerrycode777.structlens.core.domain.PlanWall
import io.github.jerrycode777.structlens.core.domain.WallDirection

/** Small builders for plan sketches in tests. Columns and rows are given as ranges of squares. */
internal object PlanSketches {
    fun block(
        columns: IntRange,
        rows: IntRange,
    ): Set<PlanCell> = columns.flatMapTo(mutableSetOf()) { column -> rows.map { row -> PlanCell(column, row) } }

    /** A horizontal wall on the grid line [row], over the squares in [columns]. */
    fun wallAcross(
        row: Int,
        columns: IntRange,
    ): Set<PlanWall> = columns.mapTo(mutableSetOf()) { PlanWall(it, row, WallDirection.HORIZONTAL) }

    /** A vertical wall on the grid line [column], beside the squares in [rows]. */
    fun wallDown(
        column: Int,
        rows: IntRange,
    ): Set<PlanWall> = rows.mapTo(mutableSetOf()) { PlanWall(column, it, WallDirection.VERTICAL) }

    /** Walls all around the rectangle of squares [columns] x [rows]. */
    fun wallsAround(
        columns: IntRange,
        rows: IntRange,
    ): Set<PlanWall> =
        wallAcross(rows.first, columns) + wallAcross(rows.last + 1, columns) +
            wallDown(columns.first, rows) + wallDown(columns.last + 1, rows)
}
