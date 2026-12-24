package io.github.jerrycode777.structlens.features.plan.freehand

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ScrollWheel
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanStrokeTool
import io.github.jerrycode777.structlens.core.domain.PlanSymbolKind
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The whiteboard driven the way an owner would: with strokes of a finger and taps on its tools. */
@OptIn(ExperimentalTestApi::class)
class PlanWhiteboardTest {
    private var drawing by mutableStateOf(InkDrawing())
    private var changes = 0

    private fun ComposeUiTest.showBoard(
        language: AppLanguage = AppLanguage.ENGLISH,
        enabled: Boolean = true,
        pencilOnly: Boolean = false,
    ) {
        setContentIn(language) {
            StructLensTheme {
                // The test plays the caller that keeps the drawing.
                Box(Modifier.requiredSize(700.dp, 700.dp)) {
                    PlanWhiteboard(
                        drawing = drawing,
                        onDrawingChange = {
                            changes++
                            drawing = it
                        },
                        enabled = enabled,
                        startPencilOnly = pencilOnly,
                    )
                }
            }
        }
    }

    /** A point of the board given in canvas units, which are dp while nothing is magnified. */
    private fun ComposeUiTest.at(
        x: Int,
        y: Int,
    ) = Offset(x * density.density, y * density.density)

    /** One finger stroke through the given points, a few milliseconds apart. */
    private fun ComposeUiTest.stroke(
        points: List<Offset>,
        holdAtEndMillis: Long = 0,
    ) {
        onNode(hasTestTag(BOARD_TAG)).performTouchInput {
            down(points.first())
            points.drop(1).forEach {
                advanceEventTime(16)
                moveTo(it)
            }
        }
        if (holdAtEndMillis > 0) mainClock.advanceTimeBy(holdAtEndMillis)
        onNode(hasTestTag(BOARD_TAG)).performTouchInput { up() }
        waitForIdle()
    }

    /** A straight run from [from] to [to] in [steps] moves, the way a finger produces it. */
    private fun run(
        from: Offset,
        to: Offset,
        steps: Int = 12,
    ): List<Offset> = List(steps + 1) { from + (to - from) * (it / steps.toFloat()) }

    private fun ComposeUiTest.pick(description: String) {
        onNode(hasContentDescription(description, substring = true) and hasClickAction()).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.press(label: String) {
        onNode(hasText(label) and hasClickAction()).performClick()
        waitForIdle()
    }

    @Test
    fun aFingerStrokeBecomesOnePenStrokeFromWhereItStartedToWhereItEnded() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard()
            onNode(hasText("Draw the outline of your home", substring = true)).assertExists()

            stroke(run(at(100, 300), at(300, 320)) + run(at(300, 320), at(320, 480)))

            val drawn = drawing.strokes.single()
            assertEquals(InkTool.PEN, drawn.tool)
            assertTrue(drawn.points.first().distanceTo(InkPoint(100f, 300f)) < 1f, drawn.points.first().toString())
            assertTrue(drawn.points.last().distanceTo(InkPoint(320f, 480f)) < 1f, drawn.points.last().toString())
            assertEquals(1, changes, "A stroke is handed over once, when it is finished")
            onNode(hasText("Draw the outline of your home", substring = true)).assertDoesNotExist()
            onNode(hasContentDescription("1 strokes and 0 words", substring = true)).assertExists()
        }

    @Test
    fun aTapWithThePenLeavesNoDot() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard()

            onNode(hasTestTag(BOARD_TAG)).performTouchInput { click(at(200, 300)) }
            waitForIdle()

            assertTrue(drawing.isEmpty)
            assertEquals(0, changes)
        }

    @Test
    fun holdingStillAtTheEndStraightensAStrokeAndNotHoldingLeavesItFreehand() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard()
            // A wobbly, nearly level stroke.
            val wobbly = List(21) { step -> at(100 + step * 15, 300 + if (step % 2 == 0) 4 else -4) }

            stroke(wobbly)
            assertEquals(InkTool.PEN, drawing.strokes.last().tool)

            stroke(wobbly.map { it + at(0, 100) }, holdAtEndMillis = 700)

            val line = drawing.strokes.last()
            assertEquals(InkTool.LINE, line.tool)
            assertEquals(line.points.first().y, line.points.last().y, "Nearly level became exactly level")
            assertTrue(abs(line.points.last().x - 400f) < 2f)
        }

    @Test
    fun aHeldClosedStrokeBecomesARectangle() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard()
            val box =
                run(at(150, 250), at(450, 255)) + run(at(450, 255), at(455, 450)) +
                    run(at(455, 450), at(155, 455)) + run(at(155, 455), at(152, 256))

            stroke(box, holdAtEndMillis = 700)

            val rectangle = drawing.strokes.single()
            assertEquals(InkTool.RECT, rectangle.tool)
            assertTrue(rectangle.points[0].distanceTo(InkPoint(150f, 250f)) < 8f)
            assertTrue(rectangle.points[2].distanceTo(InkPoint(455f, 455f)) < 8f)
        }

    @Test
    fun theLineAndRectangleToolsDrawExactShapes() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard()

            pick("Straight line")
            stroke(run(at(100, 300), at(400, 310)))
            pick("Rectangle")
            stroke(run(at(450, 500), at(200, 350)))

            val (line, rectangle) = drawing.strokes
            assertEquals(listOf(InkPoint(100f, 300f), InkPoint(400f, 300f)), line.points.map { it.rounded() })
            assertEquals(InkTool.RECT, rectangle.tool)
            assertEquals(InkPoint(200f, 350f), rectangle.points[0].rounded())
            assertEquals(InkPoint(450f, 500f), rectangle.points[2].rounded())
            // What is stored keeps a rectangle as its two opposite corners.
            val stored = drawing.toPlanDrawing()
            assertEquals(listOf(PlanStrokeTool.LINE, PlanStrokeTool.RECT), stored.strokes.map { it.tool })
            assertEquals(2, stored.strokes[1].points.size)
            assertEquals(
                drawing.strokes.map { s ->
                    s.points.map { it.rounded() }
                },
                stored.toInkDrawing().strokes.map { s ->
                    s.points.map { it.rounded() }
                },
            )
        }

    private fun InkPoint.rounded() = InkPoint(kotlin.math.round(x), kotlin.math.round(y))

    @Test
    fun theEraserRemovesTheStrokesItPassesOverAsOneStep() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard()
            pick("Straight line")
            stroke(run(at(100, 200), at(500, 200)))
            stroke(run(at(100, 300), at(500, 300)))
            stroke(run(at(100, 400), at(500, 400)))

            pick("Eraser")
            stroke(run(at(300, 180), at(300, 320)))

            assertEquals(1, drawing.strokes.size)
            assertEquals(
                400f,
                drawing.strokes
                    .single()
                    .points
                    .first()
                    .y,
                1f,
            )

            press("Undo")
            assertEquals(3, drawing.strokes.size, "One undo brings back everything that pass erased")
        }

    @Test
    fun undoRedoAndClearWalkTheHistory() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard()
            onNode(hasText("Undo")).assertIsNotEnabled()
            onNode(hasText("Redo")).assertIsNotEnabled()
            pick("Straight line")
            stroke(run(at(100, 200), at(500, 200)))
            stroke(run(at(100, 300), at(500, 300)))

            press("Undo")
            assertEquals(1, drawing.strokes.size)
            press("Redo")
            assertEquals(2, drawing.strokes.size)
            onNode(hasText("Redo")).assertIsNotEnabled()

            // Clearing asks once more, and keeping the drawing changes nothing.
            press("Clear")
            assertEquals(2, drawing.strokes.size)
            press("Keep it")
            assertEquals(2, drawing.strokes.size)
            press("Clear")
            press("Erase everything")
            assertTrue(drawing.isEmpty)
            press("Undo")
            assertEquals(2, drawing.strokes.size)

            // Something new after going back drops what was ahead.
            press("Undo")
            stroke(run(at(100, 500), at(500, 500)))
            onNode(hasText("Redo")).assertIsNotEnabled()
            assertEquals(2, drawing.strokes.size)
        }

    @Test
    fun aWordIsWrittenWhereTheBoardIsTappedAndTheStreetIsMarkedWithATap() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard()

            pick("Write a word")
            onNode(hasTestTag(BOARD_TAG)).performTouchInput { click(at(300, 300)) }
            waitForIdle()
            onNode(hasTestTag(BOARD_LABEL_FIELD_TAG)).performTextInput("  kitchen ")
            press("Add")

            val word = drawing.labels.single()
            assertEquals("kitchen", word.text)
            assertTrue(word.at.distanceTo(InkPoint(300f, 300f)) < 1f)
            onNode(hasTestTag(BOARD_LABEL_FIELD_TAG)).assertDoesNotExist()

            pick("Mark the side that faces the street")
            onNode(hasTestTag(BOARD_TAG)).performTouchInput { click(at(320, 600)) }
            waitForIdle()

            assertTrue(assertNotNull(drawing.front).distanceTo(InkPoint(320f, 600f)) < 1f)
            assertEquals(drawing.front?.toPlanPoint(), drawing.toPlanDrawing().frontMarker)

            // A word that is cancelled, or left blank, writes nothing.
            pick("Write a word")
            onNode(hasTestTag(BOARD_TAG)).performTouchInput { click(at(100, 100)) }
            waitForIdle()
            press("Cancel")
            assertEquals(1, drawing.labels.size)
        }

    @Test
    fun aRoomNameIsWrittenWithOneTapAndNoTyping() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard()

            pick("Write a word")
            onNode(hasTestTag(BOARD_TAG)).performTouchInput { click(at(300, 300)) }
            waitForIdle()
            press("Kitchen")

            assertEquals("Kitchen", drawing.labels.single().text)
            onNode(hasTestTag(BOARD_LABEL_FIELD_TAG)).assertDoesNotExist()
        }

    @Test
    fun theMoveToolPicksUpAStrokeToMoveCopyOrDeleteIt() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard()
            pick("Straight line")
            stroke(run(at(100, 200), at(300, 200)))
            stroke(run(at(100, 400), at(300, 400)))
            val untouched = drawing.strokes[1]
            changes = 0

            pick("Select")
            // Nothing is held yet, so there is nothing to copy or delete.
            onNode(hasText("Duplicate")).assertDoesNotExist()
            stroke(run(at(200, 200), at(260, 290)))

            // The whole stroke moved by as much as the finger did, as one step, and kept its shape.
            assertEquals(1, changes)
            assertEquals(
                listOf(InkPoint(160f, 290f), InkPoint(360f, 290f)),
                drawing.strokes[0].points.map { it.rounded() },
            )
            assertEquals(untouched, drawing.strokes[1])

            press("Duplicate")
            assertEquals(3, drawing.strokes.size)
            assertEquals(
                listOf(InkPoint(184f, 314f), InkPoint(384f, 314f)),
                drawing.strokes[2].points.map { it.rounded() },
            )

            // The copy is what is held now: deleting removes it and leaves the original.
            press("Delete")
            assertEquals(2, drawing.strokes.size)
            assertEquals(
                InkPoint(160f, 290f),
                drawing.strokes[0]
                    .points
                    .first()
                    .rounded(),
            )
            onNode(hasText("Delete")).assertDoesNotExist()

            // A tap on empty paper holds nothing; undo walks the three steps back.
            onNode(hasTestTag(BOARD_TAG)).performTouchInput { click(at(600, 600)) }
            waitForIdle()
            onNode(hasText("Duplicate")).assertDoesNotExist()
            press("Undo")
            press("Undo")
            press("Undo")
            assertEquals(
                InkPoint(100f, 200f),
                drawing.strokes[0]
                    .points
                    .first()
                    .rounded(),
            )
        }

    @Test
    fun theMoveToolAlsoMovesAWord() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            drawing = InkDrawing(labels = listOf(InkLabel("kitchen", InkPoint(300f, 300f))))
            showBoard()

            pick("Select")
            stroke(run(at(300, 300), at(400, 350)))

            assertEquals(
                InkPoint(400f, 350f),
                drawing.labels
                    .single()
                    .at
                    .rounded(),
            )
        }

    @Test
    fun theEmptyBoardCanDrawAnExampleThatIsNeverInkAndSaysItsOwnInvitation() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    Box(Modifier.requiredSize(700.dp, 700.dp)) {
                        PlanWhiteboard(
                            drawing = drawing,
                            onDrawingChange = { drawing = it },
                            hint = "Draw your house",
                            ghost = true,
                        )
                    }
                }
            }
            waitForIdle()

            onNode(hasText("Draw your house")).assertExists()
            assertTrue(drawing.isEmpty, "The example is a picture on the page, never part of the drawing")
            stroke(run(at(100, 300), at(300, 320)))
            assertEquals(1, drawing.strokes.size)
            onNode(hasText("Draw your house")).assertDoesNotExist()
        }

    @Test
    fun aStampIsPlacedWithATapAndStoredAsWhatItStandsFor() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard()

            pick("Stamp")
            onNode(hasTestTag(BOARD_TAG)).performTouchInput { click(at(300, 300)) }
            waitForIdle()
            press("Column")
            onNode(hasTestTag(BOARD_TAG)).performTouchInput { click(at(400, 320)) }
            waitForIdle()

            assertEquals(listOf(PlanSymbolKind.DOOR, PlanSymbolKind.COLUMN), drawing.symbols.map { it.kind })
            assertTrue(drawing.symbols[1].at.distanceTo(InkPoint(400f, 320f)) < 1f)
            // What is stored is the domain's stamp, and it comes back the same.
            val stored = drawing.toPlanDrawing()
            assertEquals(PlanSymbolKind.COLUMN, stored.symbols[1].kind)
            assertEquals(drawing, stored.toInkDrawing())

            // The eraser takes a stamp like anything else, and undo brings it back.
            pick("Eraser")
            onNode(hasTestTag(BOARD_TAG)).performTouchInput { click(at(300, 300)) }
            waitForIdle()
            assertEquals(listOf(PlanSymbolKind.COLUMN), drawing.symbols.map { it.kind })
            press("Undo")
            assertEquals(2, drawing.symbols.size)
        }

    @Test
    fun aMeasureLineAsksForItsLengthAndTakesOnlyOneThatCanBeRead() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard()

            pick("Measure")
            stroke(run(at(100, 300), at(400, 300)))

            // The line is on the page at once, with no length yet.
            val line = drawing.measures.single()
            assertNull(line.metres)
            assertTrue(line.a.distanceTo(InkPoint(100f, 300f)) < 1f && line.b.distanceTo(InkPoint(400f, 300f)) < 1f)

            onNode(hasTestTag(BOARD_MEASURE_FIELD_TAG)).performTextInput("long")
            onNode(hasText("Set")).assertIsNotEnabled()
            onNode(hasTestTag(BOARD_MEASURE_FIELD_TAG)).performTextClearance()
            onNode(hasTestTag(BOARD_MEASURE_FIELD_TAG)).performTextInput("4,5 m")
            press("Set")

            assertEquals(4.5, drawing.measures.single().metres)
            assertEquals(
                4.5,
                drawing
                    .toPlanDrawing()
                    .dimensions
                    .single()
                    .metres,
            )
            onNode(hasTestTag(BOARD_MEASURE_FIELD_TAG)).assertDoesNotExist()

            // A line left without a length stays, unmeasured.
            stroke(run(at(100, 500), at(100, 600)))
            press("Not now")
            assertEquals(listOf(4.5, null), drawing.measures.map { it.metres })

            // Picking a measure line up offers its length again.
            pick("Select")
            onNode(hasTestTag(BOARD_TAG)).performTouchInput { click(at(100, 550)) }
            waitForIdle()
            onNode(hasTestTag(BOARD_MEASURE_FIELD_TAG)).performTextInput("2")
            press("Set")
            assertEquals(listOf(4.5, 2.0), drawing.measures.map { it.metres })
        }

    @Test
    fun aSecondFingerMovesThePageAndDrawsNothing() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard()
            pick("Straight line")
            stroke(run(at(200, 300), at(400, 300)))
            val before = drawing

            // The first finger starts a stroke; a second one lands, and both drag to the right.
            onNode(hasTestTag(BOARD_TAG)).performTouchInput {
                down(0, at(200, 400))
                moveTo(0, at(220, 400))
                down(1, at(400, 400))
                repeat(10) { step ->
                    advanceEventTime(16)
                    moveTo(0, at(220 + step * 10, 400))
                    moveTo(1, at(400 + step * 10, 400))
                }
                up(0)
                up(1)
            }
            waitForIdle()

            assertEquals(before, drawing, "A two-finger drag is not ink")

            // The page moved: the same place on the glass is now a different place on the drawing.
            stroke(run(at(200, 500), at(400, 500)))
            val moved =
                drawing.strokes
                    .last()
                    .points
                    .first()
            assertTrue(moved.x < 150f, "The page did not move under the fingers: $moved")
            assertEquals(500f, moved.y, 2f)
        }

    @Test
    fun aDisabledBoardTakesNoInk() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard(enabled = false)

            stroke(run(at(100, 300), at(400, 300)))

            assertTrue(drawing.isEmpty)
            assertEquals(0, changes)
        }

    @Test
    fun aDrawingPastWhatCanBeStoredIsRefusedAloud() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            // Already at the limit of strokes.
            val line = straightLine(InkPoint(0f, 0f), InkPoint(10f, 0f))
            drawing = InkDrawing(List(PlanDrawing.MAX_STROKES) { line })
            assertTrue(drawing.fitsThePage())
            showBoard()
            pick("Straight line")

            stroke(run(at(100, 300), at(400, 300)))

            assertEquals(PlanDrawing.MAX_STROKES, drawing.strokes.size)
            onNode(hasText("The page is full", substring = true)).assertExists()
            assertFalse(drawing.copy(strokes = drawing.strokes + line).fitsThePage())

            // Erasing is still possible, and makes room again.
            press("Clear")
            press("Erase everything")
            assertTrue(drawing.isEmpty)
            onNode(hasText("The page is full", substring = true)).assertDoesNotExist()
        }

    @Test
    fun theBoardSpeaksSpanishAndItsToolsSayWhatTheyAre() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard(AppLanguage.SPANISH)

            onNode(hasText("Dibuja el contorno de tu casa y luego sus muros", substring = true)).assertExists()
            onNode(hasContentDescription("Lápiz: dibuja a mano alzada", substring = true)).assertIsSelected()
            pick("Goma")
            onNode(hasContentDescription("Goma", substring = true)).assertIsSelected()
            onNode(hasText("Deshacer")).assertIsNotEnabled()
            onNode(hasContentDescription("Pizarra para dibujar la planta", substring = true)).assertExists()
            assertNull(drawing.front)
        }

    @Test
    fun withPencilOnlyAFingerMovesThePageInsteadOfDrawing() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard(pencilOnly = true)
            onNode(hasText("Pencil only: fingers move the page") and hasClickAction()).assertIsSelected()

            // A finger, or a resting palm, drags across the board: no ink.
            stroke(run(at(200, 300), at(400, 300)))
            assertTrue(drawing.isEmpty)
            assertEquals(0, changes)

            // Switched off, a finger draws again, and the page has moved under it by that first drag.
            press("Pencil only: fingers move the page")
            stroke(run(at(200, 600), at(400, 600)))

            val drawn =
                drawing.strokes
                    .single()
                    .points
                    .first()
            assertEquals(0f, drawn.x, 4f)
            assertEquals(600f, drawn.y, 4f)
        }

    @Test
    fun theSwitchIsNotOfferedUntilAStylusHasBeenSeen() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard()

            onNode(hasText("Pencil only: fingers move the page")).assertDoesNotExist()
            stroke(run(at(200, 300), at(400, 300)))
            assertEquals(1, drawing.strokes.size)
        }

    private fun ComposeUiTest.zoomShown(): String =
        onNode(hasTestTag(BOARD_ZOOM_LEVEL_TAG))
            .fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .single()
            .text

    @Test
    fun theZoomButtonsMagnifyAboutTheMiddleOfTheBoardAndSayByHowMuch() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard()
            assertEquals("100%", zoomShown())

            pick("Zoom in")

            assertEquals("126%", zoomShown())
            // The middle of the board stayed where it was, and a line across the screen is now shorter on paper.
            stroke(run(at(350, 350), at(476, 350)))
            val drawn = drawing.strokes.single().points
            assertEquals(350f, drawn.first().x, 1f)
            assertEquals(350f, drawn.first().y, 1f)
            assertEquals(450f, drawn.last().x, 1.5f)

            pick("Zoom out")
            pick("Zoom out")
            assertEquals("79%", zoomShown())

            // The figure itself brings the natural size back.
            onNode(hasTestTag(BOARD_ZOOM_LEVEL_TAG)).performClick()
            assertEquals("100%", zoomShown())
            assertEquals(1, changes, "Zooming changes the view, never the drawing")
        }

    @Test
    fun aZoomButtonIsOffAtItsEndOfTheRange() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard()

            repeat(12) { onNode(hasTestTag(BOARD_ZOOM_IN_TAG)).performClick() }
            assertEquals("600%", zoomShown())
            onNode(hasTestTag(BOARD_ZOOM_IN_TAG)).assertIsNotEnabled()

            repeat(20) { onNode(hasTestTag(BOARD_ZOOM_OUT_TAG)).performClick() }
            assertEquals("25%", zoomShown())
            onNode(hasTestTag(BOARD_ZOOM_OUT_TAG)).assertIsNotEnabled()
            onNode(hasTestTag(BOARD_ZOOM_IN_TAG)).assertIsEnabled()
        }

    @Test
    fun theWheelOfAMouseZoomsAndASidewaysSlideDoesNot() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard()

            onNode(hasTestTag(BOARD_TAG)).performMouseInput { scroll(-1f) }
            assertEquals("112%", zoomShown())
            onNode(hasTestTag(BOARD_TAG)).performMouseInput { scroll(1f) }
            assertEquals("100%", zoomShown())

            // Two fingers slid sideways on a trackpad used to zoom in at full step with every event.
            repeat(5) { onNode(hasTestTag(BOARD_TAG)).performMouseInput { scroll(1f, ScrollWheel.Horizontal) } }
            assertEquals("100%", zoomShown())
            // And their small vertical slides add up gently.
            repeat(5) { onNode(hasTestTag(BOARD_TAG)).performMouseInput { scroll(-0.1f) } }
            assertEquals("106%", zoomShown())
        }

    @Test
    fun theZoomButtonsAreNamedInSpanish() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBoard(AppLanguage.SPANISH)

            pick("Acercar")
            assertEquals("126%", zoomShown())
            pick("Alejar")
            assertEquals("100%", zoomShown())
        }
}
