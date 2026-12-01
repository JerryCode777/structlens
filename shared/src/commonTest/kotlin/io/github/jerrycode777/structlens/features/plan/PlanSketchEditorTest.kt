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
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.LocalizedContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The editor driven the way an owner would: with touches on the grid and taps on its controls. */
@OptIn(ExperimentalTestApi::class)
class PlanSketchEditorTest {
    private var sketch by mutableStateOf(PlanSketch())

    private fun ComposeUiTest.showEditor(width: Int = 360) {
        setContent {
            // The language is the process default locale, which an earlier test class may have left in
            // Spanish. These tests read the English copy, so they set it themselves.
            LocalizedContent(AppLanguage.ENGLISH) {
                StructLensTheme {
                    // The test plays the caller that keeps the sketch.
                    Box(Modifier.width(width.dp).verticalScroll(rememberScrollState())) {
                        PlanSketchEditor(sketch, onSketchChange = { sketch = it })
                    }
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

            tap("Draw walls")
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
            tap("Draw walls")

            strokeAlongWalls(listOf(PlanWall(6, 6, WallDirection.HORIZONTAL)))
            assertTrue(sketch.walls.isEmpty())

            strokeAlongWalls(listOf(PlanWall(0, 0, WallDirection.HORIZONTAL), PlanWall(1, 0, WallDirection.HORIZONTAL)))
            assertEquals(wallAcross(0, 0..1), sketch.walls)

            tap("Draw the building")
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

            tap("Clear the drawing")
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
}
