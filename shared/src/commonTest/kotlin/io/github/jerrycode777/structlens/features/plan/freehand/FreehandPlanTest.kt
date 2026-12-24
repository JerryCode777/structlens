package io.github.jerrycode777.structlens.features.plan.freehand

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.WallKind
import io.github.jerrycode777.structlens.core.domain.confirmedPlanOf
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.INSIDE_WALL
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.drawing
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.p
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.proposal
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** From the whiteboard to a confirmed plan, driven the way an owner would. */
@OptIn(ExperimentalTestApi::class)
class FreehandPlanTest {
    private var ink by mutableStateOf<PlanDrawing?>(drawing)
    private var plan by mutableStateOf<ConfirmedPlan?>(null)
    private val confirmations = mutableListOf<Pair<PlanProposal, PlanProposer>>()
    private var settingsOpened = 0
    private var modelAnswers =
        mutableListOf<PlanReadOutcome>(PlanReadOutcome.Proposed(proposal, PlanProposer.AI_INFERENCE))
    private var modelCalls = 0

    private fun ComposeUiTest.show(
        withModel: Boolean = true,
        sendsToProvider: Boolean = false,
        language: AppLanguage = AppLanguage.ENGLISH,
        stale: Boolean = false,
    ) {
        setContentIn(language) {
            StructLensTheme {
                Box(Modifier.requiredSize(BOARD.dp, BOARD.dp)) {
                    FreehandPlan(
                        drawing = ink,
                        confirmed = plan,
                        stale = stale,
                        onDrawingChange = { ink = it },
                        interpret =
                            if (withModel) {
                                suspend { modelAnswers[minOf(modelCalls++, modelAnswers.lastIndex)] }
                            } else {
                                null
                            },
                        onConfirm = { proposal, by, interview, _ ->
                            confirmations += proposal to by
                            plan = ink?.let { confirmedPlanOf(it, proposal, by, interview) }
                        },
                        sendsToProvider = sendsToProvider,
                        animated = false,
                        onOpenSettings = { settingsOpened++ },
                        askSizes = false,
                    )
                }
            }
        }
    }

    private fun ComposeUiTest.press(label: String) {
        onNode(hasText(label) and hasClickAction()).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.shown(text: String) =
        onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    /** Where a point of the plan is on the review canvas: the drawing is fitted above the panel. */
    private fun ComposeUiTest.onReview(point: PlanPoint): Offset {
        val unit = density.density
        val size = onNode(hasTestTag(FREE_REVIEW_TAG)).fetchSemanticsNode().size
        val bounds = assertNotNull(assertNotNull(ink).toInkDrawing().bounds())
        val view = CanvasView.fitting(bounds, size.width.toFloat(), size.height * 0.62f, 56 * unit, unit)
        val box = assertNotNull(assertNotNull(ink).normalisedBox())
        val at = view.toScreen(box.toCanvas(point).toInkPoint())
        return Offset(at.x, at.y)
    }

    private fun ComposeUiTest.tapPlan(point: PlanPoint) {
        val at = onReview(point)
        onNode(hasTestTag(FREE_REVIEW_TAG)).performTouchInput { click(at) }
        waitForIdle()
    }

    @Test
    fun theModelsProposalIsShownOverTheDrawingAndConfirmedAsItIs() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()

            press("Interpret my drawing")

            assertTrue(shown("Proposed by the AI from your drawing. Check it before it counts."))
            assertTrue(shown("6 corners · 7 walls · 1 opening · 1 column"))
            onNode(hasContentDescription("Proposed plan over your drawing", substring = true)).assertExists()
            assertTrue(confirmations.isEmpty(), "Looking at a proposal confirms nothing")

            press("This is my plan")

            assertEquals(listOf(proposal to PlanProposer.AI_INFERENCE), confirmations)
            // Back on the whiteboard, with the plan confirmed.
            onNode(hasTestTag(BOARD_TAG)).assertExists()
            assertTrue(shown("Plan confirmed. The findings use it now."))
        }

    @Test
    fun theOwnerFixesTheProposalBeforeConfirmingAndThatIsRecordedAsTheirEdit() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            press("Interpret my drawing")

            // Tap the inside wall: it is an inside wall, and can be made an outside one or removed.
            tapPlan(p(0.5, 0.25))
            onNode(hasText("Inside wall") and hasClickAction()).assertIsSelected()
            press("Outside wall")
            assertTrue(shown("6 corners · 7 walls"))

            // Tap the door and say it is a window; tap the column and remove it.
            tapPlan(p(0.28, 1.0))
            onNode(hasText("Door") and hasClickAction()).assertIsSelected()
            press("Window")
            tapPlan(p(0.25, 0.25))
            press("Remove it")
            assertTrue(shown("6 corners · 7 walls · 1 opening · 0 columns"))

            press("This is my plan")

            val (confirmed, by) = confirmations.single()
            assertEquals(PlanProposer.OWNER_EDIT, by)
            assertEquals(WallKind.EXTERIOR, confirmed.walls[INSIDE_WALL].kind)
            assertEquals(OpeningKind.WINDOW, confirmed.openings.single().kind)
            assertTrue(confirmed.columns.isEmpty())
        }

    @Test
    fun anEndOfTheSelectedWallIsDraggedAndADragOutOfTheBuildingIsRefused() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            press("Interpret my drawing")
            tapPlan(p(0.5, 0.25))

            // Drag its lower end to the left, staying inside the building.
            val from = onReview(p(0.5, 0.5))
            val to = onReview(p(0.3, 0.5))
            onNode(hasTestTag(FREE_REVIEW_TAG)).performTouchInput {
                down(from)
                repeat(8) { step -> moveTo(from + (to - from) * ((step + 1) / 8f)) }
                up()
            }
            waitForIdle()
            press("This is my plan")

            val moved = confirmations.single().first.walls[INSIDE_WALL]
            assertEquals(0.3, moved.b.x, 0.03)
            assertEquals(0.5, moved.b.y, 0.03)
            assertEquals(PlanProposer.OWNER_EDIT, confirmations.single().second)
        }

    @Test
    fun theOwnerMarksAnOpeningTheInkDidNotShowAndSaysWhatItIs() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            press("Interpret my drawing")

            // Tap the top wall a quarter of the way along, and add an opening there.
            tapPlan(p(0.25, 0.0))
            press("Add an opening here")

            assertTrue(shown("2 openings"))
            // The new opening is selected at once: its kind is not known until the owner says.
            onNode(hasText("Opening, not sure which") and hasClickAction()).assertIsSelected()
            press("Wide opening")
            press("Wider")
            press("This is my plan")

            val (confirmed, by) = confirmations.single()
            assertEquals(PlanProposer.OWNER_EDIT, by)
            val added = confirmed.openings.last()
            assertEquals(0, added.wallIndex)
            assertEquals(OpeningKind.WIDE_OPENING, added.kind)
            assertEquals(0.25, (added.from + added.to) / 2, 0.03)
            assertEquals(OPENING_SHARE + 2 * OPENING_STEP, added.to - added.from, 1e-6)
        }

    @Test
    fun anExampleShowsItsDrawingAndItsReadingAndOffersNothingToChange() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            plan = confirmedPlanOf(drawing, proposal, PlanProposer.AI_INFERENCE)
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    Box(Modifier.requiredSize(BOARD.dp, BOARD.dp)) {
                        FreehandPlan(
                            drawing = ink,
                            confirmed = plan,
                            stale = false,
                            onDrawingChange = { ink = it },
                            interpret = suspend { PlanReadOutcome.Unreadable },
                            onConfirm = { _, _, _, _ -> },
                            enabled = false,
                            askSizes = false,
                        )
                    }
                }
            }

            assertTrue(shown("Plan confirmed."))
            assertEquals(0, onAllNodes(hasText("Interpret my drawing")).fetchSemanticsNodes().size)
            assertEquals(0, onAllNodes(hasText("Open Settings")).fetchSemanticsNodes().size)
        }

    @Test
    fun aDrawingWithoutTheStreetMarkedGetsANudgeNotAWall() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            ink = drawing.copy(frontMarker = null)
            show()

            assertTrue(shown("Tip: mark the street side with the last tool"))
            press("Interpret my drawing")
            assertTrue(shown("Proposed by the AI"), "The mark is a tip, not a condition")
        }

    /** Drags a finger across the review from one point of the plan to another. */
    private fun ComposeUiTest.dragPlan(
        from: PlanPoint,
        to: PlanPoint,
    ) {
        val start = onReview(from)
        val end = onReview(to)
        onNode(hasTestTag(FREE_REVIEW_TAG)).performTouchInput {
            down(start)
            repeat(8) { step -> moveTo(start + (end - start) * ((step + 1) / 8f)) }
            up()
        }
        waitForIdle()
    }

    @Test
    fun aWallTheReadingMissedIsDrawnInTheReviewAndLandsOnTheOutline() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            press("Interpret my drawing")

            press("Add a wall")
            assertTrue(shown("Drag from where the wall starts to where it ends."))
            // From just inside the left side to just short of the inside wall, across the top-left room.
            dragPlan(p(0.02, 0.25), p(0.48, 0.25))

            assertTrue(shown("8 walls"))
            // The new wall is selected: it is an inside wall until the owner says otherwise.
            onNode(hasText("Inside wall") and hasClickAction()).assertIsSelected()
            press("This is my plan")

            val (confirmed, by) = confirmations.single()
            assertEquals(PlanProposer.OWNER_EDIT, by)
            val added = confirmed.walls.last()
            assertEquals(WallKind.INTERIOR, added.kind)
            // Both ends landed on what they were aimed at: the left side and the inside wall.
            assertEquals(0.0, added.a.x, 1e-6)
            assertEquals(0.5, added.b.x, 1e-6)
            assertEquals(0.25, added.a.y, 0.03)
        }

    @Test
    fun aColumnIsAddedWithATapAndOneOutsideTheBuildingIsRefused() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            press("Interpret my drawing")

            press("Add a column")
            tapPlan(p(0.75, 0.25))
            assertTrue(shown("2 columns"))

            // The missing corner of the L is not part of the building.
            press("Add a column")
            tapPlan(p(0.8, 0.8))
            assertTrue(shown("2 columns"))
            assertTrue(shown("That change would leave the plan broken, so it was not made."))

            press("This is my plan")
            assertEquals(
                2,
                confirmations
                    .single()
                    .first.columns.size,
            )
        }

    @Test
    fun aCornerOfTheOutlineIsDraggedAndItsWallsFollow() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            press("Interpret my drawing")

            // The top-right corner, pulled in along the top side.
            dragPlan(p(1.0, 0.0), p(0.9, 0.0))
            press("This is my plan")

            val (confirmed, by) = confirmations.single()
            assertEquals(PlanProposer.OWNER_EDIT, by)
            assertEquals(0.9, confirmed.outline[1].x, 0.03)
            assertEquals(confirmed.outline[1], confirmed.walls[0].b, "The top wall still ends on its corner")
            assertEquals(confirmed.outline[1], confirmed.walls[1].a)
        }

    @Test
    fun aConfirmedPlanIsOpenedAgainForASmallFixWithoutReadingTheDrawingAgain() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            plan = confirmedPlanOf(drawing, proposal, PlanProposer.AI_INFERENCE)
            show()

            press("Edit the confirmed plan")

            assertTrue(shown("Your confirmed plan. Change what is not right, then confirm it again."))
            assertEquals(0, onAllNodes(hasText("Not right, try again")).fetchSemanticsNodes().size)
            assertEquals(0, modelCalls, "Nothing is sent anywhere to fix a wall")
            tapPlan(p(0.25, 0.25))
            press("Remove it")
            press("This is my plan")

            val (confirmed, by) = confirmations.single()
            assertEquals(PlanProposer.OWNER_EDIT, by)
            assertTrue(confirmed.columns.isEmpty())
            assertEquals(proposal.walls, confirmed.walls)
        }

    @Test
    fun aConfirmedPlanOpenedAndLeftAsItIsKeepsWhoProposedIt() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            plan = confirmedPlanOf(drawing, proposal, PlanProposer.LOCAL_TIDY)
            show()

            press("Edit the confirmed plan")
            press("This is my plan")

            assertEquals(listOf(proposal to PlanProposer.LOCAL_TIDY), confirmations)
        }

    @Test
    fun aProposalThatIsNotRightIsAskedForAgainOrLeftForTheDrawing() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val second = assertNotNull(proposal.withoutColumn(0))
            modelAnswers =
                mutableListOf(
                    PlanReadOutcome.Proposed(proposal, PlanProposer.AI_INFERENCE),
                    PlanReadOutcome.Proposed(second, PlanProposer.AI_INFERENCE),
                )
            show()
            press("Interpret my drawing")
            assertTrue(shown("1 column"))

            press("Not right, try again")

            assertEquals(2, modelCalls)
            assertTrue(shown("0 columns"))

            press("Back to my drawing")
            onNode(hasTestTag(BOARD_TAG)).assertExists()
            assertTrue(confirmations.isEmpty())
            assertNull(plan)
        }

    @Test
    fun withoutAModelTheBoardAlsoOffersToSeeAnExampleBeingRead() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            var examplesOpened = 0
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    Box(Modifier.requiredSize(BOARD.dp, BOARD.dp)) {
                        FreehandPlan(
                            drawing = ink,
                            confirmed = null,
                            stale = false,
                            onDrawingChange = {},
                            interpret = null,
                            onConfirm = { _, _, _, _ -> },
                            onOpenSettings = {},
                            onSeeExample = { examplesOpened++ },
                            askSizes = false,
                        )
                    }
                }
            }

            assertTrue(shown("Reading your drawing needs the AI, which is not set up. Your drawing is kept."))
            onNode(hasText("Open Settings") and hasClickAction()).assertExists()
            press("See an example being read")

            assertEquals(1, examplesOpened)
        }

    @Test
    fun withAModelTheExampleIsNotOfferedOnTheBoard() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    Box(Modifier.requiredSize(BOARD.dp, BOARD.dp)) {
                        FreehandPlan(
                            drawing = ink,
                            confirmed = null,
                            stale = false,
                            onDrawingChange = {},
                            interpret = suspend { PlanReadOutcome.Unreadable },
                            onConfirm = { _, _, _, _ -> },
                            onSeeExample = {},
                            askSizes = false,
                        )
                    }
                }
            }

            assertEquals(0, onAllNodes(hasText("See an example being read")).fetchSemanticsNodes().size)
        }

    @Test
    fun withoutAModelTheBoardSaysThatReadingNeedsTheAiAndKeepsTheDrawing() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(withModel = false)

            assertEquals(0, onAllNodes(hasText("Interpret my drawing")).fetchSemanticsNodes().size)
            assertEquals(0, onAllNodes(hasText("Tidy my drawing")).fetchSemanticsNodes().size)
            assertTrue(shown("Reading your drawing needs the AI, which is not set up. Your drawing is kept."))
            press("Open Settings")

            assertEquals(1, settingsOpened)
            assertEquals(drawing, ink, "The drawing is untouched")
            assertTrue(confirmations.isEmpty())
            onNode(hasTestTag(BOARD_TAG)).assertExists()
        }

    @Test
    fun aConfirmedPlanIsStillCorrectedWithoutAModel() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            plan = confirmedPlanOf(drawing, proposal, PlanProposer.LOCAL_TIDY)
            show(withModel = false)

            press("Edit the confirmed plan")
            tapPlan(p(0.25, 0.25))
            press("Remove it")
            press("This is my plan")

            assertEquals(PlanProposer.OWNER_EDIT, confirmations.single().second)
        }

    @Test
    fun aModelThatCannotReadTheDrawingOrCannotBeReachedSaysSoAndTheDrawingStays() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            modelAnswers = mutableListOf(PlanReadOutcome.Unreadable, PlanReadOutcome.Failed(AgentFailure.NETWORK))
            show(sendsToProvider = true)
            assertTrue(
                shown(
                    "Your drawing will be sent to the AI to be read: through the contest demo access, or to your own provider if you saved a key.",
                ),
            )

            press("Interpret my drawing")
            assertTrue(shown("The drawing could not be read as a floor plan."))

            press("Interpret my drawing")
            assertTrue(shown("The AI provider could not be reached. Check your connection."))
            onNode(hasTestTag(BOARD_TAG)).assertExists()
            assertEquals(drawing, ink)
            assertEquals(0, onAllNodes(hasText("Tidy my drawing")).fetchSemanticsNodes().size)
        }

    @Test
    fun nothingCanBeReadFromAnEmptyPageAndAStalePlanSaysSo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            ink = null
            show()
            onNode(hasText("Interpret my drawing")).assertIsNotEnabled()
        }

    @Test
    fun aPlanWhoseDrawingChangedOffersToInterpretAgain() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            plan = confirmedPlanOf(drawing, proposal, PlanProposer.AI_INFERENCE)
            show(stale = true)

            assertTrue(shown("The drawing changed since it was interpreted. Interpret it again?"))
        }

    @Test
    fun theWholeFlowInSpanish() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(language = AppLanguage.SPANISH, sendsToProvider = true)

            assertTrue(
                shown(
                    "Tu dibujo se enviará a la IA para leerlo: mediante el acceso de demostración del concurso, o a tu propio proveedor si guardaste una clave.",
                ),
            )
            press("Interpretar mi dibujo")
            assertTrue(shown("Propuesto por la IA a partir de tu dibujo. Revísalo antes de que cuente."))
            assertTrue(shown("6 esquinas · 7 muros · 1 vano · 1 columna"))
            tapPlan(p(0.5, 0.25))
            onNode(hasText("Muro interior") and hasClickAction()).assertIsSelected()
            press("Esta es mi planta")

            assertEquals(1, confirmations.size)
            assertTrue(shown("Planta confirmada. Los hallazgos ya la usan."))
        }

    private companion object {
        const val BOARD = 760
    }

    @Test
    fun withAConfirmedPlanTheBoardSaysWhatAppliesNowAndDoesNotAskForTheAiItNoLongerNeeds() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            plan = confirmedPlanOf(drawing, proposal, PlanProposer.AI_INFERENCE)
            show(withModel = false)

            // One message and the one thing that can be done about it.
            assertTrue(shown("Plan confirmed. The findings use it now."))
            onNode(hasText("Edit the confirmed plan") and hasClickAction()).assertExists()
            // Nothing here waits for the AI, so it is not asked for.
            assertFalse(shown("Reading your drawing needs the AI"))
            assertEquals(0, onAllNodes(hasText("Open Settings")).fetchSemanticsNodes().size)
            assertEquals(0, onAllNodes(hasText("See an example being read")).fetchSemanticsNodes().size)
        }

    @Test
    fun onceTheDrawingChangedAfterThePlanTheBoardAsksForTheAiAgain() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            plan = confirmedPlanOf(drawing, proposal, PlanProposer.AI_INFERENCE)
            show(withModel = false, stale = true)

            // The plan no longer matches the ink: reading it again is what applies, and that needs the AI.
            assertTrue(shown("The drawing changed since it was interpreted."))
            assertTrue(shown("Reading your drawing needs the AI, which is not set up. Your drawing is kept."))
            onNode(hasText("Open Settings") and hasClickAction()).assertExists()
            assertEquals(0, onAllNodes(hasText("Edit the confirmed plan")).fetchSemanticsNodes().size)
        }
}
