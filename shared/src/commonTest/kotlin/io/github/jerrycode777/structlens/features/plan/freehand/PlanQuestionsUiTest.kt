package io.github.jerrycode777.structlens.features.plan.freehand

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.agent.ScriptedVisionAgent
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.DeclaredLengthSource
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanSegment
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.confirmedPlanOf
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.drawing
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.p
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.proposal
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The AI asks the owner about the drawing, one question at a time, before the plan is proposed. */
@OptIn(ExperimentalTestApi::class)
class PlanQuestionsUiTest {
    private var stored by mutableStateOf(BuildingAssessment(id = "a", title = "Home", planDrawing = drawing))

    /** The left side of the L, the last of its outside walls in [proposal]. */
    private val leftSide = PlanSegment(p(0.0, 0.0), p(0.0, 1.0))
    private val firstRound =
        listOf(
            ScriptedVisionAgent.planQuestion("How many columns are there?", PlanQuestionKind.COUNT),
            ScriptedVisionAgent.planQuestion("How long is this wall?", PlanQuestionKind.LENGTH_METRES, wall = leftSide),
            ScriptedVisionAgent.planQuestion("Is the front open to the street?", PlanQuestionKind.YES_NO),
        )
    private val secondRound =
        listOf(
            ScriptedVisionAgent.planQuestion("What is the roof?", PlanQuestionKind.CHOICE, listOf("Slab", "Sheets")),
            ScriptedVisionAgent.planQuestion("Anything else about the plan?", PlanQuestionKind.FREE_TEXT),
        )
    private val agent = ScriptedVisionAgent.interviewingAboutPlan(listOf(firstRound, secondRound), proposal)
    private val interpreter =
        PlanInterpreter(agent, update = { _, change -> change(stored).also { stored = it } }, picture = { null })

    /** How many times the model was actually asked: one request per turn has no earlier steps. */
    private val turns: Int get() = agent.planRequests.count { it.steps.isEmpty() }

    private fun ComposeUiTest.show(
        language: AppLanguage = AppLanguage.ENGLISH,
        enabled: Boolean = true,
        isExample: Boolean = false,
        startReading: Boolean = false,
    ) {
        setContentIn(language) {
            val scope = rememberCoroutineScope()
            StructLensTheme {
                Box(Modifier.requiredSize(720.dp, 720.dp)) {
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
                        enabled = enabled,
                        isExample = isExample,
                        interview = stored.planInterview,
                        onAnswer = { id, raw -> interpreter.answer("a", id, raw) },
                        onStartOver = { scope.launch { interpreter.startOver("a") } },
                        startReading = startReading,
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

    private fun ComposeUiTest.type(text: String) {
        onNode(hasSetTextAction()).performTextReplacement(text)
        waitForIdle()
    }

    @Test
    fun theOwnerAnswersOneQuestionAtATimeAndThenThePlanIsProposed() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            press("Interpret my drawing")

            // A count, with a stepper.
            assertTrue(shown("Question 1 of 3"))
            assertTrue(shown("The AI asks, to read your drawing better:"))
            assertTrue(shown("How many columns are there?"))
            assertNull(stored.confirmedPlan)
            repeat(2) { onNode(hasContentDescription("One more")).performClick() }
            press("Confirm")

            // A length about one wall, which is marked on the drawing; only a length is taken.
            assertTrue(shown("Question 2 of 3"))
            onNode(hasContentDescription("The stretch of your drawing the question is about is marked.")).assertExists()
            onNode(hasText("Confirm") and hasClickAction()).assertIsNotEnabled()
            type("long")
            onNode(hasText("Confirm") and hasClickAction()).assertIsNotEnabled()
            type("6,5")
            onNode(hasText("Confirm") and hasClickAction()).assertIsEnabled()
            press("Confirm")

            // Not knowing is an answer. It is the last of the round, so the AI is asked again.
            assertTrue(shown("Question 3 of 3"))
            assertEquals(1, turns)
            press("I don't know")
            assertEquals(2, turns)

            // A second, shorter round: a choice and a few words.
            assertTrue(shown("Question 4 of 5"))
            press("Sheets")
            assertTrue(shown("Question 5 of 5"))
            type("Built in two stages")
            press("Confirm")

            // Now the plan, in the review the owner already knows.
            assertEquals(3, turns)
            assertTrue(shown("Proposed by the AI from your drawing. Check it before it counts."))
            val answers = assertNotNull(stored.planInterview).exchanges.map { it.answer?.value }
            assertEquals(listOf("2", "6.5", null, "Sheets", "Built in two stages"), answers)
            assertTrue(
                stored.planInterview
                    ?.exchanges
                    ?.get(2)
                    ?.answer
                    ?.isUnknown == true,
                "Unknown stays unknown",
            )

            press("This is my plan")

            val plan = assertNotNull(stored.confirmedPlan)
            assertEquals(PlanProposer.AI_INFERENCE, plan.proposedBy)
            assertNull(stored.planInterview, "The interview moved into the confirmed plan")
            assertEquals(5, plan.interview?.exchanges?.size)
            // The length the owner gave is declared for the wall the question was about, and no other.
            val declared = plan.declaredLengths.single { it.source == DeclaredLengthSource.INTERVIEW_ANSWER }
            assertEquals(6.5, declared.metres)
            assertEquals(setOf(leftSide.a, leftSide.b), setOf(declared.a, declared.b))
        }

    @Test
    fun leavingTheQuestionsKeepsThemAndComingBackAsksNothingAgain() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            press("Interpret my drawing")
            repeat(3) { onNode(hasContentDescription("One more")).performClick() }
            press("Confirm")
            assertTrue(shown("Question 2 of 3"))

            press("Back to my drawing")

            assertEquals(0, onAllNodes(hasText("Interpret my drawing")).fetchSemanticsNodes().size)
            press("Answer the AI's questions")
            assertTrue(shown("Question 2 of 3"), "The answered question is not asked again")
            assertEquals(1, turns, "Coming back sends nothing")
            assertEquals(
                "3",
                stored.planInterview
                    ?.exchanges
                    ?.first()
                    ?.answer
                    ?.value,
            )

            // The owner can also have the drawing read from the start.
            press("Back to my drawing")
            press("Ask from the start")
            assertNull(stored.planInterview)
            onNode(hasText("Interpret my drawing") and hasClickAction()).assertIsEnabled()
        }

    @Test
    fun theQuestionsOfAnExampleAreReplayedStepByStepAndLabelledAsSynthetic() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val interview =
                assertNotNull(
                    PlanInterview()
                        .asking(PlanQuestion("r1-q1", "How many columns are there?", PlanQuestionKind.COUNT))
                        ?.asking(PlanQuestion("r1-q2", "Is the front open to the street?", PlanQuestionKind.YES_NO))
                        ?.asking(
                            PlanQuestion(
                                "r1-q3",
                                "How long is this wall?",
                                PlanQuestionKind.LENGTH_METRES,
                                wall = leftSide,
                            ),
                        )?.answering("r1-q1", "4")
                        ?.answering("r1-q2", "yes")
                        ?.answering("r1-q3", null),
                )
            stored =
                stored.copy(confirmedPlan = confirmedPlanOf(drawing, proposal, PlanProposer.AI_INFERENCE, interview))
            show(enabled = false, isExample = true)

            press("See how this plan was read")

            assertTrue(shown("EXAMPLE · synthetic questions and answers, not a live AI analysis"))
            assertTrue(shown("In this example the AI asked:"))
            assertTrue(shown("Question 1 of 3"))
            assertTrue(shown("The answer given: 4"))
            assertEquals(0, onAllNodes(hasText("I don't know")).fetchSemanticsNodes().size, "Nothing can be answered")
            press("Next")
            assertTrue(shown("The answer given: Yes"))
            press("Next")
            assertTrue(shown("The answer given: I don't know. It stayed unknown."))
            press("Next")

            // Back on the drawing with its plan; nothing was asked of any model, and nothing changed.
            assertTrue(shown("Plan confirmed."))
            assertEquals(0, turns)
            assertEquals(interview, stored.confirmedPlan?.interview)
        }

    @Test
    fun theQuestionsAreAskedInSpanishToo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(language = AppLanguage.SPANISH)
            press("Interpretar mi dibujo")

            assertTrue(shown("Pregunta 1 de 3"))
            assertTrue(shown("La IA pregunta, para leer mejor tu dibujo:"))
            assertTrue(shown("Solo cuenta tu respuesta. La IA no adivina lo que no sabes."))
            press("No lo sé")
            assertTrue(shown("Pregunta 2 de 3"))
            assertTrue(
                stored.planInterview
                    ?.exchanges
                    ?.first()
                    ?.answer
                    ?.isUnknown == true,
            )
        }

    @Test
    fun lengthsThatDoNotFitTheDrawingAreSaidSoInTheReviewAndNotSettled() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            // Two sides drawn equally long, said to be 2 m and 20 m.
            val topSide = PlanSegment(p(0.0, 0.0), p(1.0, 0.0))
            val rounds =
                listOf(
                    listOf(
                        ScriptedVisionAgent.planQuestion(
                            "How long is the top?",
                            PlanQuestionKind.LENGTH_METRES,
                            wall = topSide,
                        ),
                        ScriptedVisionAgent.planQuestion(
                            "How long is the left?",
                            PlanQuestionKind.LENGTH_METRES,
                            wall = leftSide,
                        ),
                    ),
                )
            val asker = ScriptedVisionAgent.interviewingAboutPlan(rounds, proposal)
            val reader =
                PlanInterpreter(asker, update = {
                    _,
                    change,
                    ->
                    change(stored).also { stored = it }
                }, picture = { null })
            setContentIn(AppLanguage.ENGLISH) {
                val scope = rememberCoroutineScope()
                StructLensTheme {
                    Box(Modifier.requiredSize(720.dp, 720.dp)) {
                        FreehandPlan(
                            drawing = stored.planDrawing,
                            confirmed = stored.confirmedPlan,
                            stale = false,
                            onDrawingChange = {},
                            interpret = suspend { reader.interpretStored("a", ownerAgreedToShare = true) },
                            onConfirm = { plan, by, interview, readFrom ->
                                scope.launch { reader.confirm("a", plan, by, interview, readFrom) }
                            },
                            animated = false,
                            interview = stored.planInterview,
                            onAnswer = { id, raw -> reader.answer("a", id, raw) },
                            askSizes = false,
                        )
                    }
                }
            }
            press("Interpret my drawing")
            type("2")
            press("Confirm")
            type("20")
            press("Confirm")

            assertTrue(shown("Two of the lengths you gave do not fit the proportions of this drawing."))
            // Both numbers are kept as the owner gave them: nothing is averaged or dropped.
            press("This is my plan")
            assertEquals(listOf(2.0, 20.0), stored.confirmedPlan?.declaredLengths?.map { it.metres })
        }

    @Test
    fun aReadingAskedForBeforeArrivingStartsByItselfAndOnlyOnce() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(startReading = true)
            waitForIdle()

            // No button was pressed here: the first question is already on screen.
            assertTrue(shown("Question 1 of 3"))
            assertEquals(1, turns)

            // Going back to the drawing does not start another reading.
            press("Back to my drawing")
            assertEquals(1, turns)
            onNode(hasText("Answer the AI's questions") and hasClickAction()).assertIsEnabled()
        }

    @Test
    fun aReadingIsNotStartedOverQuestionsThatWaitOrAPlanAlreadyConfirmed() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            stored = stored.copy(confirmedPlan = confirmedPlanOf(drawing, proposal, PlanProposer.AI_INFERENCE))
            show(startReading = true)
            waitForIdle()

            assertEquals(0, turns, "A confirmed plan is not read over")
            assertTrue(shown("Plan confirmed."))
        }

    @Test
    fun withoutInkNothingIsStarted() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            stored = stored.copy(planDrawing = null)
            show(startReading = true)
            waitForIdle()

            assertEquals(0, turns)
        }

    @Test
    fun aPlanIsNotConfirmedOnceTheDrawingIsNoLongerTheOneThatWasRead() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val quiet = ScriptedVisionAgent.proposingPlan(proposal)
            val reader =
                PlanInterpreter(quiet, update = {
                    _,
                    change,
                    ->
                    change(stored).also { stored = it }
                }, picture = { null })
            setContentIn(AppLanguage.ENGLISH) {
                val scope = rememberCoroutineScope()
                StructLensTheme {
                    Box(Modifier.requiredSize(720.dp, 720.dp)) {
                        FreehandPlan(
                            drawing = stored.planDrawing,
                            confirmed = stored.confirmedPlan,
                            stale = false,
                            onDrawingChange = {},
                            interpret = suspend { reader.interpretStored("a", ownerAgreedToShare = true) },
                            onConfirm = { plan, by, interview, readFrom ->
                                scope.launch { reader.confirm("a", plan, by, interview, readFrom) }
                            },
                            animated = false,
                            askSizes = false,
                        )
                    }
                }
            }
            press("Interpret my drawing")
            assertTrue(shown("Proposed by the AI from your drawing. Check it before it counts."))

            // The stored drawing changes under the review, as from another window or a late write.
            val more = drawing.copy(strokes = drawing.strokes + PlanStroke(listOf(p(120.0, 120.0), p(180.0, 180.0))))
            stored = stored.copy(planDrawing = more)
            waitForIdle()
            press("This is my plan")

            assertNull(stored.confirmedPlan, "Nothing is confirmed for ink the plan was not read from")
            assertTrue(shown("Your drawing changed since it was read, so nothing was confirmed. Have it read again."))
            onNode(hasText("Interpret my drawing") and hasClickAction()).assertIsEnabled()
        }
}
