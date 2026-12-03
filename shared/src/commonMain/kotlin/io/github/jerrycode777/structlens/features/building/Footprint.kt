package io.github.jerrycode777.structlens.features.building

import io.github.jerrycode777.structlens.core.assessment.footprintSquares
import io.github.jerrycode777.structlens.core.assessment.readPlan
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.PlanSide
import io.github.jerrycode777.structlens.core.domain.PlanSketch

/** One square of the grid a footprint is drawn on. [x] counts along the front, [z] from back to front. */
data class FootprintCell(
    val x: Int,
    val z: Int,
)

/**
 * The outline of the building on the ground, as cells of a square grid. The sketch raises every
 * storey from it. Until a floor plan is known this is [Default], a plain rectangle that claims
 * nothing about the real shape; a plan drawn by the owner can replace it without any other change.
 */
data class Footprint(
    val cells: Set<FootprintCell>,
) {
    init {
        require(cells.isNotEmpty()) { "A footprint has at least one cell" }
        require(cells.size <= MAX_CELLS) { "A footprint has at most $MAX_CELLS cells" }
    }

    operator fun contains(cell: FootprintCell): Boolean = cell in cells

    val minX: Int get() = cells.minOf { it.x }
    val maxX: Int get() = cells.maxOf { it.x }
    val minZ: Int get() = cells.minOf { it.z }
    val maxZ: Int get() = cells.maxOf { it.z }

    companion object {
        /** Keeps the number of faces, and so the cost of a frame, bounded. */
        const val MAX_CELLS = 36

        fun rectangle(
            width: Int,
            depth: Int,
        ): Footprint =
            Footprint(
                (0 until width).flatMapTo(mutableSetOf()) { x -> (0 until depth).map { z -> FootprintCell(x, z) } },
            )

        /** Three cells wide and two deep: a placeholder, not a measurement. */
        val Default: Footprint = rectangle(width = 3, depth = 2)
    }
}

/**
 * The footprint the sketch of [assessment] is raised from: the plan its owner confirmed from a
 * freehand drawing when there is one, else the plan drawn on the grid, else the placeholder. Only
 * the outline is taken: a plan says nothing about storeys or structure, and its openings add nothing
 * to the sketch, which shows an open ground floor only when the owner declared one.
 */
fun footprintFor(assessment: BuildingAssessment): Footprint =
    footprintOfConfirmed(assessment.confirmedPlan) ?: footprintOf(assessment.planSketch) ?: Footprint.Default

/**
 * The outline of a confirmed plan as a footprint, with its marked front as the front of the sketch,
 * or null when there is no usable plan. Like the footprint of a grid plan it is at most
 * [MAX_FOOTPRINT_SPAN] squares wide or deep: a sketch of the plan, not the plan.
 */
fun footprintOfConfirmed(plan: ConfirmedPlan?): Footprint? =
    plan?.footprintSquares(MAX_FOOTPRINT_SPAN)?.let { squares ->
        Footprint(squares.mapTo(mutableSetOf()) { (column, row) -> FootprintCell(column, row) })
    }

/**
 * The outline of a plan the owner drew, as a footprint for the sketch, or null when there is no
 * plan to take it from: nothing was drawn, or it was drawn in several separate pieces, which is not
 * one building's outline.
 *
 * The plan is turned so that the side its owner marked as the front is the front of the sketch. A
 * plan wider or deeper than [MAX_FOOTPRINT_SPAN] squares is drawn coarser: squares are grouped into
 * blocks, and a block belongs to the building when at least half of it does. An L, a U or a
 * courtyard keeps its shape; a notch narrower than a block may be lost. The sketch stays a sketch of
 * the plan, not the plan.
 */
fun footprintOf(sketch: PlanSketch?): Footprint? {
    if (sketch == null) return null
    val plan = sketch.normalized()
    if (plan.isEmpty || readPlan(plan).pieces != 1) return null
    // Turned without mirroring, so the building keeps its handedness.
    val turned =
        plan.cells.map { cell ->
            when (plan.front) {
                PlanSide.BOTTOM -> FootprintCell(cell.column, cell.row)
                PlanSide.TOP -> FootprintCell(-cell.column, -cell.row)
                PlanSide.RIGHT -> FootprintCell(-cell.row, cell.column)
                PlanSide.LEFT -> FootprintCell(cell.row, -cell.column)
            }
        }
    val minX = turned.minOf { it.x }
    val minZ = turned.minOf { it.z }
    val span = maxOf(turned.maxOf { it.x } - minX, turned.maxOf { it.z } - minZ) + 1
    val block = (span + MAX_FOOTPRINT_SPAN - 1) / MAX_FOOTPRINT_SPAN
    val blocks = turned.groupingBy { FootprintCell((it.x - minX) / block, (it.z - minZ) / block) }.eachCount()
    val half = (block * block + 1) / 2
    val kept = blocks.filterValues { it >= half }.keys.ifEmpty { blocks.keys }
    return Footprint(kept)
}

/** Most squares a footprint is wide or deep, which keeps the number of faces, and the cost of a frame, bounded. */
const val MAX_FOOTPRINT_SPAN = 6
