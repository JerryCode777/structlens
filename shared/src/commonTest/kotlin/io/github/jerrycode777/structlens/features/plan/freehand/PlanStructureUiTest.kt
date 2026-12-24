package io.github.jerrycode777.structlens.features.plan.freehand

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.agent.ScriptedVisionAgent
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.MemberKind
import io.github.jerrycode777.structlens.core.domain.MemberSizes
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.ProposedBeam
import io.github.jerrycode777.structlens.core.domain.SectionCm
import io.github.jerrycode777.structlens.core.domain.confirmedPlanOf
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.INSIDE_WALL
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.drawing
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.p
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.proposal
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The app's own questions about the sizes of columns, beams and walls, between the model's proposal
 * and its review, and beams in the review.
 */
@OptIn(ExperimentalTestApi::class)
class PlanStructureUiTest {
    private var stored by mutableStateOf(BuildingAssessment(id = "a", title = "Home", planDrawing = drawing))

    /** The fixture with a beam along its inside wall and one by itself across the lower room. */
    private val framed =
        proposal.copy(
            beams =
                listOf(
                    ProposedBeam(proposal.walls[INSIDE_WALL].a, proposal.walls[INSIDE_WALL].b),
                    ProposedBeam(p(0.0, 0.75), p(0.5, 0.75)),
                ),
        )

    private fun ComposeUiTest.show(
        proposed: PlanProposal = proposal,
        language: AppLanguage = AppLanguage.ENGLISH,
        askSizes: Boolean = true,
    ) {
        val agent = ScriptedVisionAgent.proposingPlan(proposed)
        val interpreter =
            PlanInterpreter(agent, update = { _, change -> change(stored).also { stored = it } }, picture = { null })
        setContentIn(language) {
            val scope = rememberCoroutineScope()
            StructLensTheme {
                Box(Modifier.requiredSize(BOARD.dp, BOARD.dp)) {
                    FreehandPlan(
                        drawing = stored.planDrawing,
                        confirmed = stored.confirmedPlan,
                        stale = false,
                        onDrawingChange = {},
                        interpret = suspend { interpreter.interpretStored("a", ownerAgreedToShare = true) },
                        onConfirm = { plan, by, interview, readFrom ->
                            scope.launch { interpreter.confirm("a", plan, by, interview, readFrom) }
                        },
                        animated = false,
                        interview = stored.planInterview,
                        onAnswer = { id, raw -> interpreter.answer("a", id, raw) },
                        profile = stored.profile,
                        askSizes = askSizes,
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

    private fun ComposeUiTest.type(
        text: String,
        field: Int = 0,
    ) {
        onAllNodes(hasSetTextAction())[field].performTextInput(text)
        waitForIdle()
    }

    private fun ComposeUiTest.onReview(point: PlanPoint): Offset {
        val unit = density.density
        val size = onNode(hasTestTag(FREE_REVIEW_TAG)).fetchSemanticsNode().size
        val bounds = assertNotNull(drawing.toInkDrawing().bounds())
        val view = CanvasView.fitting(bounds, size.width.toFloat(), size.height * 0.62f, 56 * unit, unit)
        val box = assertNotNull(drawing.normalisedBox())
        val at = view.toScreen(box.toCanvas(point).toInkPoint())
        return Offset(at.x, at.y)
    }

    private fun ComposeUiTest.tapPlan(point: PlanPoint) {
        val at = onReview(point)
        onNode(hasTestTag(FREE_REVIEW_TAG)).performTouchInput { click(at) }
        waitForIdle()
    }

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
    fun afterTheProposalTheAppAsksOneSizeForEachKindOfMemberThePlanShowsAndKeepsWhatTheOwnerSays() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(framed)
            press("Interpret my drawing")

            // Columns first, said to be the app's question and not the AI's.
            assertTrue(shown("Size 1 of 3"))
            assertTrue(shown("The app asks, to draw your home closer to the real one:"))
            assertFalse(shown("The AI asks"))
            assertTrue(shown("About how big are the columns?"))
            assertTrue(shown("It is kept as what you say, not as a measurement."))
            onNode(hasText("Confirm") and hasClickAction()).assertIsNotEnabled()
            onNode(hasText("I don't know") and hasClickAction()).assertIsEnabled()
            // Something that is not a size is said to be so, and cannot be confirmed.
            type("25")
            type("900", field = 1)
            assertTrue(shown("That is not a size the app can keep. Type whole centimetres from 5 to 200"))
            onNode(hasText("Confirm") and hasClickAction()).assertIsNotEnabled()
            press("I don't know")

            assertTrue(shown("Size 2 of 3"))
            assertTrue(shown("About how big are the beams? Give the width and the height of a typical one."))
            // Letters and signs do not get in: only whole centimetres.
            type("2 5cm")
            type("40", field = 1)
            press("Confirm")

            assertTrue(shown("Size 3 of 3"))
            assertTrue(shown("About how thick are the walls?"))
            // One step back asks the beams again, and the new reply replaces the old one.
            press("Back")
            assertTrue(shown("Size 2 of 3"))
            type("30")
            type("50", field = 1)
            press("Confirm")
            type("15")
            press("Confirm")

            // Only now the proposal is looked at, with its beams counted.
            assertTrue(shown("Proposed by the AI from your drawing. Check it before it counts."))
            assertTrue(shown("2 beams"))
            assertNull(stored.confirmedPlan, "Nothing is stored before the owner confirms")
            press("This is my plan")
            waitUntil { stored.confirmedPlan != null }

            val sizes = assertNotNull(stored.confirmedPlan?.interview?.sizes)
            assertEquals(
                listOf(MemberKind.COLUMN to null, MemberKind.BEAM to "30x50", MemberKind.WALL to "15"),
                sizes.map {
                    it.member to
                        it.value
                },
            )
            // "I don't know" stays unknown; the rest are written to the details as declared.
            assertEquals(
                MemberSizes(column = null, beam = SectionCm(30, 50), wallThicknessCm = 15),
                stored.profile.memberSizes,
            )
            assertEquals(PlanProposer.AI_INFERENCE, stored.confirmedPlan?.proposedBy, "Answering sizes is not an edit")
        }

    @Test
    fun aSizeTheDetailsAlreadyHoldIsNotAskedAndAPlanWithoutBeamsIsNotAskedAboutBeams() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            stored = stored.copy(profile = stored.profile.copy(memberSizes = MemberSizes(column = SectionCm(25, 25))))
            show(proposal, AppLanguage.SPANISH)
            press("Interpretar mi dibujo")

            // No beams in this plan and the columns already declared: only the walls are left.
            assertTrue(shown("Medida 1 de 1"))
            assertTrue(shown("La aplicación pregunta, para dibujar tu casa más parecida a la real:"))
            assertTrue(shown("¿De qué espesor son los muros, más o menos?"))
            type("3")
            assertTrue(shown("Eso no es una medida que la aplicación pueda guardar."))
            // From the first size, back is back to the drawing.
            press("Atrás")
            assertTrue(shown("Interpretar mi dibujo"))
            press("Interpretar mi dibujo")
            press("No lo sé")

            assertTrue(shown("Propuesto por la IA a partir de tu dibujo"))
            press("Esta es mi planta")
            waitUntil { stored.confirmedPlan != null }
            assertEquals(MemberSizes(column = SectionCm(25, 25)), stored.profile.memberSizes, "Nothing was overwritten")
        }

    @Test
    fun aSizeThatDiffersFromTheDetailsIsSaidInTheReviewAndTheDetailsStay() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(proposal)
            press("Interpret my drawing")
            type("25")
            type("25", field = 1)
            press("Confirm")
            press("I don't know")
            assertTrue(shown("Proposed by the AI"))
            // Meanwhile the details were filled in with another size.
            stored = stored.copy(profile = stored.profile.copy(memberSizes = MemberSizes(column = SectionCm(30, 30))))
            waitForIdle()

            assertTrue(
                shown(
                    "Here you said the columns are 25 × 25 cm, but your details say 30 × 30 cm. Your details were not changed",
                ),
            )
            press("This is my plan")
            waitUntil { stored.confirmedPlan != null }
            assertEquals(SectionCm(30, 30), stored.profile.memberSizes.column)
        }

    @Test
    fun beamsAreShownCountedSelectedApartFromTheWallUnderThemAddedByDraggingAndRemoved() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(framed, askSizes = false)
            press("Interpret my drawing")

            assertTrue(shown("2 beams"))
            onNode(hasContentDescription("2 beams", substring = true)).assertExists()
            // On the inside wall there is a wall and a beam: the first tap takes the wall, the second the beam.
            tapPlan(p(0.5, 0.3))
            assertTrue(shown("Inside wall"))
            tapPlan(p(0.5, 0.3))
            assertTrue(shown("Beam"))
            assertFalse(shown("Inside wall"))
            press("Remove it")
            assertTrue(shown("1 beam"))
            assertFalse(shown("2 beams"))

            // A beam is added by dragging from one end to the other; its ends land on what is near.
            press("Add a beam")
            assertTrue(shown("Drag from one end of the beam to the other. It may run along a wall."))
            dragPlan(p(0.1, 0.4), p(0.4, 0.4))
            assertTrue(shown("2 beams"))
            assertTrue(shown("Beam"), "The new beam is selected")
            // One drawn where there is no building is refused and the plan stays as it was.
            press("Add a beam")
            dragPlan(p(0.9, 0.9), p(0.7, 0.7))
            assertTrue(shown("That change would leave the plan broken, so it was not made."))
            assertTrue(shown("2 beams"))

            press("This is my plan")
            waitUntil { stored.confirmedPlan != null }
            assertEquals(
                2,
                stored.confirmedPlan
                    ?.proposal
                    ?.beams
                    ?.size,
            )
            assertEquals(PlanProposer.OWNER_EDIT, stored.confirmedPlan?.proposedBy)
            assertEquals(proposal.walls, stored.confirmedPlan?.proposal?.walls, "The walls were not touched")
        }

    @Test
    fun theReplayOfAConfirmedPlanShowsTheSizesTheAppAskedAfterTheModelsQuestions() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val asked =
                assertNotNull(
                    PlanInterview()
                        .asking(PlanQuestion("r1-q1", "How many columns are there?", PlanQuestionKind.COUNT))
                        ?.answering("r1-q1", "1")
                        ?.answeringSize(MemberKind.COLUMN, "25x30")
                        ?.answeringSize(MemberKind.WALL, null),
                )
            val plan = assertNotNull(confirmedPlanOf(drawing, proposal, PlanProposer.AI_INFERENCE, asked))
            stored = stored.copy(confirmedPlan = plan)
            show(proposal)

            press("See how this plan was read")
            assertTrue(shown("Question 1 of 1"))
            assertTrue(shown("The answer given: 1"))
            press("Next")
            // Then the app's own questions, said to be the app's, with what was replied and nothing to type.
            assertTrue(shown("Size 1 of 2"))
            assertTrue(shown("The app asks, to draw your home closer to the real one:"))
            assertTrue(shown("The answer given: 25 × 30 cm"))
            assertEquals(0, onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size)
            press("Next")
            assertTrue(shown("Size 2 of 2"))
            assertTrue(shown("The answer given: I don't know. It stayed unknown."))
            press("Back")
            assertTrue(shown("Size 1 of 2"))
            press("Next")
            press("Next")
            // The replay is over and nothing changed.
            assertTrue(shown("Plan confirmed. The findings use it now."))
            assertEquals(plan, stored.confirmedPlan)
        }
}

private const val BOARD = 720
