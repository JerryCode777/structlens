package io.github.jerrycode777.structlens.features.plan

import io.github.jerrycode777.structlens.core.domain.PlanCell
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.PlanWall
import io.github.jerrycode777.structlens.core.domain.WallDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PlanGridGeometryTest {
    private val geometry = PlanGridGeometry(side = 1000f)
    private val last = PlanSketch.GRID_SIZE - 1

    @Test
    fun aPointInsideASquareFindsThatSquareAndThePointBack() {
        for (cell in listOf(PlanCell(0, 0), PlanCell(5, 7), PlanCell(last, last))) {
            val (x, y) = geometry.centreOf(cell)
            assertEquals(cell, geometry.cellAt(x, y))
        }
        assertNull(geometry.cellAt(geometry.margin - 1, 500f))
        assertNull(geometry.cellAt(500f, geometry.side - geometry.margin + 1))
    }

    @Test
    fun aPointNearALineFindsThatEdge() {
        val edges =
            listOf(
                PlanWall(0, 0, WallDirection.HORIZONTAL),
                PlanWall(3, 4, WallDirection.VERTICAL),
                PlanWall(last, PlanSketch.GRID_SIZE, WallDirection.HORIZONTAL),
                PlanWall(PlanSketch.GRID_SIZE, last, WallDirection.VERTICAL),
            )
        for (edge in edges) {
            val (x, y) = geometry.middleOf(edge)
            assertEquals(edge, geometry.edgeAt(x, y))
            // A finger is not exact: a quarter of a square off the line still means that line.
            val nudge = geometry.cell / 4
            val moved =
                if (edge.direction == WallDirection.HORIZONTAL) {
                    geometry.edgeAt(x, y + nudge)
                } else {
                    geometry.edgeAt(x + nudge, y)
                }
            assertEquals(edge, moved)
        }
    }

    @Test
    fun theOuterEdgesCanBeReachedFromJustOutsideTheGridButNotFromFarAway() {
        val (x, y) = geometry.middleOf(PlanWall(0, 2, WallDirection.VERTICAL))

        assertEquals(PlanWall(0, 2, WallDirection.VERTICAL), geometry.edgeAt(x - geometry.cell * 0.4f, y))
        assertNull(geometry.edgeAt(x - geometry.cell * 0.6f, y))
    }

    @Test
    fun aZoomedViewShowsHalfTheGridWithSquaresTwiceTheSize() {
        val zoomed = PlanGridGeometry(side = 1000f, window = GridWindow(4, 2, GridWindow.ZOOMED_SIZE))

        assertEquals(geometry.cell * 2, zoomed.cell, 0.001f)
        val (x, y) = zoomed.centreOf(PlanCell(4, 2))
        assertEquals(zoomed.margin + zoomed.cell / 2, x, 0.001f)
        assertEquals(PlanCell(4, 2), zoomed.cellAt(x, y))
        assertEquals(PlanCell(9, 7), zoomed.centreOf(PlanCell(9, 7)).let { (cx, cy) -> zoomed.cellAt(cx, cy) })
        // Squares outside the view cannot be touched.
        assertNull(zoomed.cellAt(zoomed.margin - 1, y))
        val edge = PlanWall(10, 5, WallDirection.VERTICAL)
        assertEquals(edge, zoomed.middleOf(edge).let { (ex, ey) -> zoomed.edgeAt(ex, ey) })
    }

    @Test
    fun theZoomedViewOpensOnTheDrawingAndStaysInsideTheGrid() {
        assertEquals(GridWindow(3, 3, 6), GridWindow.zoomedOn(PlanSketch()))
        val corner = PlanSketch(setOf(PlanCell(10, 11), PlanCell(11, 11)))
        assertEquals(GridWindow(6, 6, 6), GridWindow.zoomedOn(corner))
        assertEquals(GridWindow(0, 0, 6), GridWindow.zoomedOn(PlanSketch(setOf(PlanCell(0, 0)))))

        val view = GridWindow(3, 3, 6)
        assertEquals(GridWindow(6, 3, 6), view.movedBy(GridWindow.PAN_STEP, 0))
        assertEquals(GridWindow(6, 3, 6), view.movedBy(GridWindow.PAN_STEP, 0).movedBy(GridWindow.PAN_STEP, 0))
        assertEquals(GridWindow(0, 0, 6), view.movedBy(-9, -9))
        assertEquals(3, GridWindow.PAN_STEP)
    }
}
