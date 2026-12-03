package io.github.jerrycode777.structlens.features.plan.freehand

import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.agent.AgentReply
import io.github.jerrycode777.structlens.core.agent.FindingExplanationRequest
import io.github.jerrycode777.structlens.core.agent.InterviewRequest
import io.github.jerrycode777.structlens.core.agent.PhotoAnalysisRequest
import io.github.jerrycode777.structlens.core.agent.PlanInterpretationRequest
import io.github.jerrycode777.structlens.core.agent.ScriptedVisionAgent
import io.github.jerrycode777.structlens.core.agent.VisionAgent
import io.github.jerrycode777.structlens.core.assessment.PlanSketchRule
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.isConfirmedPlanStale
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.INSIDE_WALL
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.drawing
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.p
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.proposal
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** From ink to confirmed plan: with a model, without one, and what the rule engine sees at each point. */
class PlanInterpreterTest {
    private var stored: BuildingAssessment? = BuildingAssessment(id = "a", title = "Home")
    private var pictures = 0
    private val engine = StructuralRuleEngine()

    private fun interpreter(agent: VisionAgent? = null) =
        PlanInterpreter(
            agent = agent,
            update = { _, change -> stored?.let(change)?.also { stored = it } },
            picture = {
                pictures++
                byteArrayOf(1, 2, 3)
            },
        )

    private val current: BuildingAssessment get() = assertNotNull(stored)

    private fun planFindings() = engine.evaluate(current).findings.filter { it.ruleId == PlanSketchRule.id }

    /** A live agent double: not synthetic, so the owner's agreement is needed before it is called. */
    private class Live(
        private val reply: AgentReply,
    ) : VisionAgent {
        val requests = mutableListOf<PlanInterpretationRequest>()
        override val isSynthetic = false

        override suspend fun analysePhoto(request: PhotoAnalysisRequest) = AgentReply.Proposal()

        override suspend fun continueInterview(request: InterviewRequest) = AgentReply.Proposal()

        override suspend fun explainFinding(request: FindingExplanationRequest) = AgentReply.Proposal()

        override suspend fun interpretPlan(request: PlanInterpretationRequest): AgentReply {
            requests += request
            return if (request.steps.isEmpty()) reply else AgentReply.Proposal()
        }
    }

    @Test
    fun theWholeWayFromInkToAPlanTheEngineReads() =
        runTest {
            val interpreter = interpreter(ScriptedVisionAgent.proposingPlan(proposal))

            // Draw: the ink alone tells the engine nothing.
            interpreter.saveDrawing("a", drawing)
            assertEquals(drawing, current.planDrawing)
            assertTrue(planFindings().isEmpty())

            // Interpret: a proposal comes back and still nothing is stored.
            val proposed =
                assertIs<PlanReadOutcome.Proposed>(interpreter.interpret(current, ownerAgreedToShare = false))
            assertEquals(proposal, proposed.proposal)
            assertEquals(PlanProposer.AI_INFERENCE, proposed.by)
            assertNull(current.confirmedPlan)
            assertTrue(planFindings().isEmpty(), "An unconfirmed proposal is not a plan")

            // Fix: the owner removes the inside wall.
            val fixed = assertNotNull(proposed.proposal.withoutWall(INSIDE_WALL))

            // Confirm: now it is the plan, recorded as the owner's edit of what the model proposed.
            assertTrue(interpreter.confirm("a", fixed, PlanProposer.OWNER_EDIT))
            val plan = assertNotNull(current.confirmedPlan)
            assertEquals(fixed, plan.proposal)
            assertEquals(PlanProposer.OWNER_EDIT, plan.proposedBy)
            assertEquals(drawing.fingerprint(), plan.drawingFingerprint)
            assertFalse(isConfirmedPlanStale(current))
            // The drawing is kept beside it: both records exist.
            assertEquals(drawing, current.planDrawing)

            // The engine reads the confirmed L and says so.
            val findings = planFindings()
            assertTrue(findings.any { it.id == PlanSketchRule.INWARD_CORNERS_ID }, findings.map { it.id }.toString())
            assertEquals(
                current,
                AssessmentCodec.decodeOrNull(AssessmentCodec.encode(current)),
                "Drawing and plan survive storage",
            )

            // Drawing again afterwards is noticed; discarding the plan takes the findings away.
            interpreter.saveDrawing(
                "a",
                drawing.copy(
                    strokes =
                        drawing.strokes + PlanStroke(listOf(p(120.0, 120.0), p(180.0, 180.0))),
                ),
            )
            assertTrue(isConfirmedPlanStale(current))
            interpreter.discardPlan("a")
            assertNull(current.confirmedPlan)
            assertTrue(planFindings().isEmpty())
        }

    @Test
    fun withoutAKeyTheAppTidiesTheDrawingItselfAndTheSameConfirmationFollows() =
        runTest {
            val interpreter = interpreter(agent = null)
            assertFalse(interpreter.hasAssistant)
            interpreter.saveDrawing("a", drawing)

            assertEquals(PlanReadOutcome.Failed(AgentFailure.NOT_CONFIGURED), interpreter.interpret(current, true))
            val tidied = assertIs<PlanReadOutcome.Proposed>(interpreter.tidyLocally(current.planDrawing))

            assertEquals(PlanProposer.LOCAL_TIDY, tidied.by)
            assertEquals(6, tidied.proposal.outline.size, "The L keeps its six corners: ${tidied.proposal.outline}")
            assertTrue(tidied.proposal.walls.isNotEmpty())
            assertEquals(0, pictures, "Nothing is drawn for a model that is not there")

            assertTrue(interpreter.confirm("a", tidied.proposal, tidied.by))
            assertEquals(PlanProposer.LOCAL_TIDY, current.confirmedPlan?.proposedBy)
            assertTrue(planFindings().any { it.id == PlanSketchRule.INWARD_CORNERS_ID })
        }

    @Test
    fun scribblesAndAnEmptyPageAreSaidToBeSoByBothReaders() =
        runTest {
            val scribble =
                PlanDrawing(listOf(PlanStroke(listOf(p(0.0, 0.0), p(80.0, 30.0), p(20.0, 90.0), p(140.0, 10.0)))))
            val interpreter = interpreter(ScriptedVisionAgent.proposingPlan(PlanProposal(unreadable = true)))

            assertEquals(PlanReadOutcome.Unreadable, interpreter.tidyLocally(scribble))
            assertEquals(PlanReadOutcome.NothingDrawn, interpreter.tidyLocally(null))
            assertEquals(PlanReadOutcome.NothingDrawn, interpreter.tidyLocally(PlanDrawing()))

            interpreter.saveDrawing("a", scribble)
            assertEquals(PlanReadOutcome.Unreadable, interpreter.interpret(current, false))
            interpreter.saveDrawing("a", null)
            assertEquals(PlanReadOutcome.NothingDrawn, interpreter.interpret(current, false))
            // Neither can be confirmed into a plan.
            assertFalse(interpreter.confirm("a", proposal, PlanProposer.LOCAL_TIDY), "No drawing, no plan")
            assertNull(current.confirmedPlan)
        }

    @Test
    fun aLiveModelGetsNeitherNumbersNorPictureWithoutTheOwnersAgreement() =
        runTest {
            val live = Live(AgentReply.Proposal(toolCalls = emptyList()))
            val interpreter = interpreter(live)
            assertTrue(interpreter.requiresConsent)
            interpreter.saveDrawing("a", drawing)

            assertEquals(
                PlanReadOutcome.Failed(AgentFailure.CONSENT_REQUIRED),
                interpreter.interpret(current, ownerAgreedToShare = false),
            )
            assertTrue(live.requests.isEmpty())
            assertEquals(0, pictures, "The picture is not even made")

            // With agreement both go; a model that then answers nothing usable is reported as such.
            assertEquals(
                PlanReadOutcome.Failed(AgentFailure.INVALID_RESPONSE),
                interpreter.interpret(current, ownerAgreedToShare = true),
            )
            val request = live.requests.single()
            assertEquals("image/png", request.picture?.mimeType)
            assertEquals(1, pictures)

            val failing = interpreter(Live(AgentReply.Failure(AgentFailure.NETWORK)))
            assertEquals(
                PlanReadOutcome.Failed(AgentFailure.NETWORK),
                failing.interpret(current, ownerAgreedToShare = true),
            )
            assertNull(current.confirmedPlan)
        }

    @Test
    fun whereAPictureCannotBeMadeTheNumbersGoAlone() =
        runTest {
            val agent = ScriptedVisionAgent.proposingPlan(proposal)
            val interpreter =
                PlanInterpreter(agent, update = {
                    _,
                    change,
                    ->
                    stored?.let(change)?.also { stored = it }
                }, picture = { null })
            interpreter.saveDrawing("a", drawing)

            assertIs<PlanReadOutcome.Proposed>(interpreter.interpret(current, false))

            assertNull(agent.planRequests.first().picture)
            assertNotNull(agent.planRequests.first().brief["strokes"])
        }

    @Test
    fun anInvalidPlanIsNeverStoredHoweverItIsOffered() =
        runTest {
            val interpreter = interpreter()
            interpreter.saveDrawing("a", drawing)
            val broken = proposal.copy(columns = listOf(p(0.9, 0.9)))

            assertFalse(interpreter.confirm("a", broken, PlanProposer.OWNER_EDIT))
            assertFalse(interpreter.confirm("a", PlanProposal(unreadable = true), PlanProposer.AI_INFERENCE))

            assertNull(current.confirmedPlan)
        }
}
