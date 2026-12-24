package io.github.jerrycode777.structlens.features.plan.freehand

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.agent.AgentReply
import io.github.jerrycode777.structlens.core.agent.FindingExplanationRequest
import io.github.jerrycode777.structlens.core.agent.InspectionToolbox
import io.github.jerrycode777.structlens.core.agent.InterviewRequest
import io.github.jerrycode777.structlens.core.agent.PhotoAnalysisRequest
import io.github.jerrycode777.structlens.core.agent.PlanInterpretationRequest
import io.github.jerrycode777.structlens.core.agent.ScriptedVisionAgent
import io.github.jerrycode777.structlens.core.agent.ToolCall
import io.github.jerrycode777.structlens.core.agent.ToolOutcome
import io.github.jerrycode777.structlens.core.agent.ToolRejection
import io.github.jerrycode777.structlens.core.agent.TurnEnd
import io.github.jerrycode777.structlens.core.agent.VisionAgent
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.drawing
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.proposal
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Every way a reading of the drawing can come to nothing ends in plain words on the board that say
 * what happened and what to do, with a short technical record to copy. Driven by a fake provider.
 */
@OptIn(ExperimentalTestApi::class)
class PlanReadProblemTest {
    private var stored by mutableStateOf(BuildingAssessment(id = "a", title = "Home", planDrawing = drawing))
    private var copied: String? = null
    private var settingsOpened = 0

    /** A live provider double: one reply per step of a turn, and nothing after the last. */
    private class Provider(
        private vararg val replies: (PlanInterpretationRequest) -> AgentReply,
    ) : VisionAgent {
        val requests = mutableListOf<PlanInterpretationRequest>()
        override val isSynthetic = false

        override suspend fun analysePhoto(request: PhotoAnalysisRequest) = AgentReply.Proposal()

        override suspend fun continueInterview(request: InterviewRequest) = AgentReply.Proposal()

        override suspend fun explainFinding(request: FindingExplanationRequest) = AgentReply.Proposal()

        override suspend fun interpretPlan(request: PlanInterpretationRequest): AgentReply {
            requests += request
            return (replies.getOrNull(request.steps.size) ?: replies.last())(request)
        }
    }

    private fun failing(
        kind: AgentFailure,
        detail: String? = null,
    ) = Provider({ AgentReply.Failure(kind, detail) })

    private fun call(
        name: String,
        arguments: JsonObject,
    ) = AgentReply.Proposal(toolCalls = listOf(ToolCall("call", name, arguments)))

    private val statedLength =
        JsonObject(
            mapOf(
                "questions" to
                    JsonArray(
                        listOf(ScriptedVisionAgent.planQuestion("Is this wall 4 m long?", PlanQuestionKind.YES_NO)),
                    ),
            ),
        )

    private fun interpreter(agent: VisionAgent) =
        PlanInterpreter(
            agent = agent,
            update = { _, change -> change(stored).also { stored = it } },
            picture = { byteArrayOf(1, 2, 3) },
            modelName = { "some-lab/some-model" },
        )

    private fun ComposeUiTest.read(agent: VisionAgent): PlanInterpreter {
        val interpreter = interpreter(agent)
        setContentIn(AppLanguage.ENGLISH) {
            StructLensTheme {
                Box(Modifier.requiredSize(720.dp, 720.dp)) {
                    FreehandPlan(
                        drawing = stored.planDrawing,
                        confirmed = stored.confirmedPlan,
                        stale = false,
                        onDrawingChange = {},
                        interpret = suspend { interpreter.interpretStored("a", ownerAgreedToShare = true) },
                        onConfirm = { _, _, _, _ -> },
                        animated = false,
                        sendsToProvider = true,
                        interview = stored.planInterview,
                        onAnswer = { id, raw -> interpreter.answer("a", id, raw) },
                        onOpenSettings = { settingsOpened++ },
                        onCopyDetails = { copied = it },
                        askSizes = false,
                    )
                }
            }
        }
        onNode(hasText("Interpret my drawing") and hasClickAction()).performClick()
        waitForIdle()
        return interpreter
    }

    private fun ComposeUiTest.shown(text: String) =
        onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.offersSettings() =
        onAllNodes(hasText("Open Settings") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()

    /** Presses "Copy details" and hands back what was copied, after the checks every record must pass. */
    private fun ComposeUiTest.details(): String {
        onNode(hasText("Copy details") and hasClickAction()).performClick()
        waitForIdle()
        assertTrue(shown("Details copied"))
        val record = assertNotNull(copied)
        assertTrue("model: some-lab/some-model" in record, record)
        assertTrue("picture sent: yes" in record, record)
        assertTrue(record.endsWith("Not in this record: the key, the picture, the drawing and your answers."), record)
        // Nothing of the drawing or of a key-like secret is in it.
        assertFalse("strokes" in record || "sk-" in record || "base64" in record, record)
        // After a failure the drawing is as it was, nothing is confirmed, and the owner can try again.
        assertEquals(drawing, stored.planDrawing)
        assertNull(stored.confirmedPlan)
        onNode(hasText("Interpret my drawing") and hasClickAction()).assertIsEnabled()
        return record
    }

    @Test
    fun aKeyTheProviderDoesNotAcceptIsSaidSoWithTheWayToSettings() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            read(failing(AgentFailure.UNAUTHORIZED, "No auth credentials found"))

            assertTrue(shown("The AI provider did not accept the key. Check it in Settings."))
            assertTrue(offersSettings())
            val record = details()
            assertTrue("problem: KEY_REFUSED" in record && "provider said: No auth credentials found" in record, record)
            onNode(hasText("Open Settings") and hasClickAction()).performClick()
            assertEquals(1, settingsOpened)
        }

    @Test
    fun anAccountWithoutCreditIsSaidSo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            read(failing(AgentFailure.PAYMENT_REQUIRED))

            assertTrue(shown("The AI account has no credit left, so the drawing was not read."))
            assertFalse(offersSettings(), "Credit is added at the provider, not in the app")
            assertTrue("problem: NO_CREDIT" in details())
        }

    @Test
    fun aProviderThatLimitsRequestsOrIsDownIsSaidSo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            read(failing(AgentFailure.RATE_LIMITED))
            assertTrue(shown("The AI provider is limiting requests right now. Try again in a moment."))
            assertTrue("problem: TOO_MANY_REQUESTS" in details())
        }

    @Test
    fun aProviderThatDoesNotRespondIsSaidSo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            read(failing(AgentFailure.PROVIDER_UNAVAILABLE, "Provider returned error"))

            assertTrue(shown("The AI provider or the chosen model is not responding. Try again later."))
            assertTrue("problem: NOT_RESPONDING" in details())
        }

    @Test
    fun anAnswerThatTakesTooLongIsSaidToHaveTimedOut() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            // What the adapter reports for a request that ran out of time: only the exception's name.
            read(failing(AgentFailure.NETWORK, "HttpRequestTimeoutException"))

            assertTrue(
                shown(
                    "The AI took too long to answer, so nothing was read. Your drawing is kept; try again in a moment.",
                ),
            )
            assertTrue("problem: TIMED_OUT" in details())
        }

    @Test
    fun noConnectionIsSaidSo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            read(failing(AgentFailure.NETWORK, "UnresolvedAddressException"))

            assertTrue(shown("The AI provider could not be reached. Check your connection."))
            assertTrue("problem: NO_CONNECTION" in details())
        }

    @Test
    fun aModelThatCannotLookAtPicturesIsSaidSoWithTheWayToSettings() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            read(failing(AgentFailure.REQUEST_REJECTED, "No endpoints found that support image input"))

            assertTrue(shown("The model set in Settings cannot look at pictures, so it cannot read a drawing."))
            assertTrue(offersSettings())
            assertTrue("problem: MODEL_CANNOT_SEE_IMAGES" in details())
        }

    @Test
    fun aModelThatCannotUseToolsIsSaidSoWithTheWayToSettings() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            read(failing(AgentFailure.REQUEST_REJECTED, "No endpoints found that support tool use."))

            assertTrue(shown("The model set in Settings cannot use tools, which is how the AI gives its answer here."))
            assertTrue(offersSettings())
            assertTrue("problem: MODEL_CANNOT_USE_TOOLS" in details())
        }

    @Test
    fun aRefusalWordedAnyOtherWayPointsAtTheModelNameAndKeepsTheProvidersWords() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            read(failing(AgentFailure.REQUEST_REJECTED, "some-lab/some-model is not a valid model ID"))

            assertTrue(
                shown(
                    "The AI provider refused the request. With your own key, the model name in Settings may be wrong",
                ),
            )
            assertTrue(offersSettings())
            val record = details()
            assertTrue("problem: REQUEST_REFUSED" in record, record)
            assertTrue("provider said: some-lab/some-model is not a valid model ID" in record, record)
        }

    @Test
    fun aReplyThatIsNotAReplyIsSaidSo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            read(failing(AgentFailure.INVALID_RESPONSE, "empty reply (no finish reason)"))

            assertTrue(shown("The AI provider sent a reply that could not be used, so nothing was read."))
            assertTrue("problem: UNUSABLE_REPLY" in details())
        }

    @Test
    fun anAnswerCutOffHalfwayIsSaidSo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            read(failing(AgentFailure.INVALID_RESPONSE, "reply cut off at the output limit"))

            assertTrue(
                shown("The AI's answer was too long and was cut off before it finished, so it could not be used."),
            )
            assertTrue("problem: ANSWER_CUT_OFF" in details())
        }

    @Test
    fun aModelThatAnswersInWordsTwiceIsSaidSoAndItsWordsAreNeverShown() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val provider = Provider({ AgentReply.Proposal(message = "This house looks perfectly safe to me.") })
            read(provider)

            assertTrue(shown("The AI answered in words instead of reading the drawing, twice, so nothing came of it."))
            assertFalse(shown("perfectly safe"), "What a model writes in a plan turn is dropped")
            assertTrue(offersSettings())
            val record = details()
            assertTrue("problem: ANSWERED_IN_WORDS" in record && "tool calls: 0" in record, record)
            assertFalse("perfectly safe" in record, "Nor is it in the record")
            assertEquals(listOf(false, true), provider.requests.map { it.remindToUseTools })
        }

    @Test
    fun aPlanThatDoesNotPassTheChecksIsNotUsedAndTheRecordSaysWhy() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val arguments = ScriptedVisionAgent.planArguments(proposal)
            val twoPoints = JsonArray((arguments.getValue("outline") as JsonArray).take(2))
            val open = JsonObject(arguments + ("outline" to twoPoints))
            // An outline of two points, then the model stops.
            read(Provider({ call(InspectionToolbox.PROPOSE_PLAN_FROM_DRAWING, open) }, { AgentReply.Proposal() }))

            assertTrue(shown("The AI answered, but what it sent did not pass the app's checks, so it was not used."))
            assertFalse(offersSettings())
            val record = details()
            assertTrue("problem: ANSWER_NOT_USABLE" in record, record)
            assertTrue("1. propose_plan_from_drawing: refused, " in record, record)
        }

    @Test
    fun questionsThatKeepBeingRefusedEndTheReadingAndNothingIsAskedOfTheOwner() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            // The same question that states a length, again and again, until the turn is cut off.
            read(Provider({ call(InspectionToolbox.ASK_ABOUT_PLAN, statedLength) }))

            assertTrue(
                shown("The AI kept sending answers that did not pass the app's checks, so the reading was stopped."),
            )
            assertFalse(shown("Is this wall 4 m long?"), "A refused question never reaches the owner")
            assertNull(stored.planInterview)
            val record = details()
            assertTrue(
                "problem: GAVE_UP_AFTER_RETRIES" in record && "turn ended: cut off after too many steps" in record,
                record,
            )
            assertTrue("ask_about_plan: refused, ${ToolRejection.INVALID_VALUE.name}" in record, record)
        }

    @Test
    fun aFailureAfterTheOwnerAnsweredKeepsTheAnswersAndTheNextTryGoesOnFromThere() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val question =
                JsonObject(
                    mapOf(
                        "questions" to
                            JsonArray(
                                listOf(
                                    ScriptedVisionAgent.planQuestion(
                                        "How many columns are there?",
                                        PlanQuestionKind.COUNT,
                                    ),
                                ),
                            ),
                    ),
                )
            var down = true
            val provider =
                Provider(
                    { request ->
                        when {
                            request.interview.exchanges.isEmpty() -> {
                                call(InspectionToolbox.ASK_ABOUT_PLAN, question)
                            }

                            down -> {
                                AgentReply.Failure(AgentFailure.PROVIDER_UNAVAILABLE)
                            }

                            else -> {
                                call(
                                    InspectionToolbox.PROPOSE_PLAN_FROM_DRAWING,
                                    ScriptedVisionAgent.planArguments(proposal),
                                )
                            }
                        }
                    },
                    { AgentReply.Proposal() },
                )
            read(provider)
            assertTrue(shown("Question 1 of 1"))
            onNode(hasContentDescription("One more")).performClick()
            onNode(hasText("Confirm") and hasClickAction()).performClick()
            waitForIdle()

            // The provider went down while the answer was being read.
            assertTrue(shown("The AI provider or the chosen model is not responding. Try again later."))
            assertEquals(
                "1",
                stored.planInterview
                    ?.exchanges
                    ?.single()
                    ?.answer
                    ?.value,
                "The answer is not lost",
            )
            val record = details()
            assertTrue("round: 2 of 4; questions asked: 1; answered: 1" in record, record)

            // Trying again does not ask the question again: it goes on with the answer.
            down = false
            onNode(hasText("Interpret my drawing") and hasClickAction()).performClick()
            waitForIdle()
            assertTrue(shown("Proposed by the AI from your drawing. Check it before it counts."))
        }

    @Test
    fun onANarrowPhoneTheLongestNoticeSitsBelowTheBoardAndCoversNoneOfItsTools() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val refused =
                PlanReadOutcome.Failed(
                    AgentFailure.REQUEST_REJECTED,
                    PlanReadProblem.MODEL_CANNOT_USE_TOOLS,
                    details = "d",
                )
            for (hasModel in listOf(true, false)) {
                setContentIn(AppLanguage.SPANISH) {
                    StructLensTheme {
                        Box(Modifier.requiredSize(400.dp, 720.dp)) {
                            FreehandPlan(
                                drawing = drawing,
                                confirmed = null,
                                stale = false,
                                onDrawingChange = {},
                                interpret = if (hasModel) suspend { PlanReadOutcome.Unreadable } else null,
                                onConfirm = { _, _, _, _ -> },
                                animated = false,
                                sendsToProvider = hasModel,
                                onOpenSettings = {},
                                startNotice = refused.takeIf { hasModel },
                                askSizes = false,
                            )
                        }
                    }
                }
                waitForIdle()
                val board = onNode(hasTestTag(BOARD_TAG)).getBoundsInRoot()
                val strip = onNode(hasTestTag(FREE_ACTIONS_TAG)).getBoundsInRoot()
                assertTrue(strip.top >= board.bottom, "The notice starts below the board: $strip against $board")
                assertTrue(strip.right <= 400.dp && strip.left >= 0.dp, "And wraps inside the screen: $strip")
                assertTrue(board.bottom - board.top > 300.dp, "The board keeps room to draw: $board")
                onNode(hasText("Abrir Ajustes") and hasClickAction()).assertExists()
            }
        }

    @Test
    fun everyWayAReadingEndsHasItsOwnProblem() {
        fun rejected() = ToolOutcome.Rejected("c", "propose_plan_from_drawing", ToolRejection.INVALID_VALUE, "no")
        val accepted = ToolOutcome.Accepted("c", "ask_about_plan")

        assertEquals(PlanReadProblem.ANSWERED_IN_WORDS, planReadProblemOf(TurnEnd.Completed))
        assertEquals(PlanReadProblem.ANSWER_NOT_USABLE, planReadProblemOf(TurnEnd.Completed, listOf(rejected())))
        assertEquals(PlanReadProblem.UNUSABLE_REPLY, planReadProblemOf(TurnEnd.Completed, listOf(accepted)))
        assertEquals(
            PlanReadProblem.GAVE_UP_AFTER_RETRIES,
            planReadProblemOf(TurnEnd.StepLimitReached, listOf(rejected())),
        )
        val byKind = AgentFailure.entries.associateWith { planReadProblemOf(TurnEnd.Failed(it)) }
        assertEquals(PlanReadProblem.NOT_SET_UP, byKind[AgentFailure.NOT_CONFIGURED])
        assertEquals(PlanReadProblem.AGREEMENT_NEEDED, byKind[AgentFailure.CONSENT_REQUIRED])
        assertEquals(PlanReadProblem.DRAWING_UNAVAILABLE, byKind[AgentFailure.PHOTO_UNAVAILABLE])
        assertEquals(PlanReadProblem.REQUEST_REFUSED, byKind[AgentFailure.REQUEST_REJECTED])
        // A timeout reported by the provider itself, not only by the connection.
        assertEquals(
            PlanReadProblem.TIMED_OUT,
            planReadProblemOf(TurnEnd.Failed(AgentFailure.PROVIDER_UNAVAILABLE, "Request timed out")),
        )
        // A failed outcome built without a turn still says what the kind means.
        assertEquals(PlanReadProblem.NO_CONNECTION, PlanReadOutcome.Failed(AgentFailure.NETWORK).problem)
    }
}
