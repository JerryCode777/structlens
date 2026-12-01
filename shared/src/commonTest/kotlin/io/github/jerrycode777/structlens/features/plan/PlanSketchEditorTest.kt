package io.github.jerrycode777.structlens.features.plan

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.PlanShape
import io.github.jerrycode777.structlens.core.assessment.PlanSketches.block
import io.github.jerrycode777.structlens.core.assessment.PlanSketches.wallAcross
import io.github.jerrycode777.structlens.core.assessment.readPlan
import io.github.jerrycode777.structlens.core.domain.PlanCell
import io.github.jerrycode777.structlens.core.domain.PlanSide
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.PlanWall
import io.github.jerrycode777.structlens.core.domain.WallDirection
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The editor driven the way an owner would: with touches on the grid and taps on its controls. */
@OptIn(ExperimentalTestApi::class)
class PlanSketchEditorTest {
    private var sketch by mutableStateOf(PlanSketch())

    private fun ComposeUiTest.showEditor(width: Int = 360) {
        setContentIn {
            StructLensTheme {
                // The test plays the caller that keeps the sketch.
                Box(Modifier.width(width.dp).verticalScroll(rememberScrollState())) {
                    PlanSketchEditor(sketch, onSketchChange = { sketch = it })
                }
            }
        }
    }

    private fun ComposeUiTest.geometry(): PlanGridGeometry =
        PlanGridGeometry(
            onNode(hasTestTag(PLAN_GRID_TAG))
                .fetchSemanticsNode()
                .size.width
                .toFloat(),
        )

    /** One finger stroke through the given points of the grid. */
    private fun ComposeUiTest.stroke(points: List<Pair<Float, Float>>) {
        onNode(hasTestTag(PLAN_GRID_TAG)).performScrollTo().performTouchInput {
            down(Offset(points.first().first, points.first().second))
            points.drop(1).forEach { (x, y) -> moveTo(Offset(x, y)) }
            up()
        }
        waitForIdle()
    }

    private fun ComposeUiTest.strokeOverCells(cells: List<PlanCell>) = stroke(cells.map { geometry().centreOf(it) })

    private fun ComposeUiTest.strokeAlongWalls(walls: List<PlanWall>) = stroke(walls.map { geometry().middleOf(it) })

    private fun ComposeUiTest.tap(label: String) {
        onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.assertSummary(text: String) {
        onNode(hasTestTag(PLAN_SUMMARY_TAG)).assertTextEquals(text)
    }

    /** Draws a 4 x 4 block row by row and then rubs out its top-right 2 x 2 corner. */
    private fun ComposeUiTest.drawAnL() {
        for (row in 0..3) strokeOverCells((0..3).map { PlanCell(it, row) })
        for (row in 0..1) strokeOverCells((2..3).map { PlanCell(it, row) })
    }

    @Test
    fun drawingAnLWithAFingerIsUnderstoodAsAnL() =
        runComposeUiTest {
            showEditor()
            assertSummary("Nothing drawn yet. Tap or drag on the grid to mark the squares your home covers.")

            drawAnL()

            assertEquals(block(0..3, 0..3) - block(2..3, 0..1), sketch.cells)
            assertEquals(PlanShape.L_SHAPE, readPlan(sketch).shape)
            assertSummary("L-shaped plan · no walls drawn yet")
            onNode(hasText("4 squares along the front by 4 squares from front to back")).assertExists()
        }

    @Test
    fun wallsAreDrawnAlongTheLinesAndTheReadOutFollowsInMetres() =
        runComposeUiTest {
            showEditor()
            drawAnL()

            tap("Walls")
            strokeAlongWalls((0..3).map { PlanWall(it, 4, WallDirection.HORIZONTAL) })
            strokeAlongWalls((0..3).map { PlanWall(0, it, WallDirection.VERTICAL) })
            strokeAlongWalls(listOf(PlanWall(0, 0, WallDirection.HORIZONTAL)))
            assertSummary("L-shaped plan · 5 squares of wall along the front, 4 squares across")

            tap("1.5 m")

            assertEquals(1.5, sketch.cellSizeMetres)
            assertSummary("L-shaped plan · 7.5 m of wall along the front, 6 m across")
            onNode(hasText("6 m along the front by 6 m from front to back, 27 m²")).assertExists()

            // Turning the front to the left swaps what counts as along the front.
            tap("Left")
            assertEquals(PlanSide.LEFT, sketch.front)
            assertSummary("L-shaped plan · 6 m of wall along the front, 7.5 m across")
        }

    @Test
    fun aWallCannotBeDrawnAwayFromTheBuildingAndGoesWhenItsSquareGoes() =
        runComposeUiTest {
            showEditor()
            strokeOverCells(listOf(PlanCell(0, 0), PlanCell(1, 0)))
            tap("Walls")

            strokeAlongWalls(listOf(PlanWall(6, 6, WallDirection.HORIZONTAL)))
            assertTrue(sketch.walls.isEmpty())

            strokeAlongWalls(listOf(PlanWall(0, 0, WallDirection.HORIZONTAL), PlanWall(1, 0, WallDirection.HORIZONTAL)))
            assertEquals(wallAcross(0, 0..1), sketch.walls)

            tap("Building")
            strokeOverCells(listOf(PlanCell(1, 0)))
            assertEquals(wallAcross(0, 0..0), sketch.walls)
        }

    @Test
    fun undoTakesBackAWholeStrokeAndClearEmptiesTheDrawing() =
        runComposeUiTest {
            showEditor()
            onNode(hasText("Undo")).assertIsNotEnabled()
            strokeOverCells((0..3).map { PlanCell(it, 0) })
            strokeOverCells((0..3).map { PlanCell(it, 1) })
            assertEquals(8, sketch.cells.size)

            tap("Undo")
            assertEquals(block(0..3, 0..0), sketch.cells)

            tap("Clear")
            assertTrue(sketch.isEmpty)
            tap("Undo")
            assertEquals(block(0..3, 0..0), sketch.cells)

            tap("Undo")
            assertTrue(sketch.isEmpty)
            onNode(hasText("Undo")).assertIsNotEnabled()
        }

    @Test
    fun theSameDrawingWorksInTheWideLayoutOfATablet() =
        runComposeUiTest {
            showEditor(width = 900)

            drawAnL()
            tap("Not sure")

            assertSummary("L-shaped plan · no walls drawn yet")
            assertNull(sketch.cellSizeMetres)
        }

    @Test
    fun aSloppyDragNearALineDrawsOneStraightWall() =
        runComposeUiTest {
            showEditor()
            for (row in 0..3) strokeOverCells((0..5).map { PlanCell(it, row) })
            tap("Walls")
            val geometry = geometry()
            val cell = geometry.cell

            // Along the bottom of the building, but a third of a square off the line and wobbling.
            val y = geometry.rowLine(4)
            stroke(
                listOf(
                    geometry.columnLine(0) + cell * 0.3f to y - cell * 0.3f,
                    geometry.columnLine(2) to y + cell * 0.35f,
                    geometry.columnLine(4) to y - cell * 0.4f,
                    geometry.columnLine(6) - cell * 0.3f to y + cell * 0.2f,
                ),
            )

            assertEquals(wallAcross(4, 0..5), sketch.walls)
            assertSummary("Rectangular plan · 6 squares of wall along the front, 0 squares across")
        }

    @Test
    fun theToolsAreRightAboveTheGridAndTheReadOutRightBelowItOnAPhone() =
        runComposeUiTest {
            showEditor(width = 360)

            val grid = onNode(hasTestTag(PLAN_GRID_TAG)).fetchSemanticsNode().boundsInRoot
            val summary = onNode(hasTestTag(PLAN_SUMMARY_TAG)).fetchSemanticsNode().boundsInRoot
            val tools =
                listOf("Building", "Walls", "Undo", "Clear", "Zoom in").map { label ->
                    onNode(hasText(label)).fetchSemanticsNode().boundsInRoot
                }

            assertTrue(tools.all { it.bottom <= grid.top }, "Every tool sits above the grid")
            assertTrue(summary.top >= grid.bottom)
            // Tools, grid and read-out together fit a small phone screen (360 x 640 dp) without scrolling.
            val density =
                onNode(hasTestTag(PLAN_GRID_TAG))
                    .fetchSemanticsNode()
                    .layoutInfo.density.density
            assertTrue(summary.bottom / density <= 640f, "Bottom of the read-out at ${summary.bottom / density} dp")
            assertTrue(grid.top - tools.minOf { it.top } < grid.height / 2, "The tools take little room")
        }

    @Test
    fun zoomingInDoublesTheSquaresAndTheViewCanBeMoved() =
        runComposeUiTest {
            showEditor()
            val whole = geometry().cell
            assertEquals(0, onAllNodes(hasContentDescription("Move the view right")).fetchSemanticsNodes().size)

            tap("Zoom in")

            // Nothing is drawn, so the view opens on the middle of the grid: squares 3 to 8 each way.
            assertEquals(whole * 2, zoomed(3, 3).cell, 0.01f)
            stroke(listOf(zoomed(3, 3).centreOf(PlanCell(3, 3))))
            assertEquals(setOf(PlanCell(3, 3)), sketch.cells)

            onNode(hasContentDescription("Move the view right")).performScrollTo().performClick()
            onNode(hasContentDescription("Move the view down")).performClick()
            waitForIdle()
            stroke(listOf(zoomed(6, 6).centreOf(PlanCell(11, 11))))
            assertTrue(PlanCell(11, 11) in sketch.cells)

            // The view stops at the edge of the grid.
            onNode(hasContentDescription("Move the view right")).performClick()
            waitForIdle()
            stroke(listOf(zoomed(6, 6).centreOf(PlanCell(10, 10))))
            assertTrue(PlanCell(10, 10) in sketch.cells)

            tap("Whole grid")
            assertEquals(whole, geometry().cell, 0.01f)
            stroke(listOf(geometry().centreOf(PlanCell(0, 0))))
            assertTrue(PlanCell(0, 0) in sketch.cells)
        }

    private fun ComposeUiTest.zoomed(
        firstColumn: Int,
        firstRow: Int,
    ) = PlanGridGeometry(geometry().side, GridWindow(firstColumn, firstRow, GridWindow.ZOOMED_SIZE))
}
