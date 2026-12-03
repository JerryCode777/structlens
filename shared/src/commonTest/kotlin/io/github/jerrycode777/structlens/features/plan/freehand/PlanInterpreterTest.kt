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
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanLabel
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanQuestionSubject
import io.github.jerrycode777.structlens.core.domain.PlanSegment
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.PlanSymbol
import io.github.jerrycode777.structlens.core.domain.PlanSymbolKind
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.core.domain.isConfirmedPlanStale
import io.github.jerrycode777.structlens.core.domain.planAnswerConflicts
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
    fun withoutAKeyNothingIsProposedAndTheDrawingIsKept() =
        runTest {
            val interpreter = interpreter(agent = null)
            assertFalse(interpreter.hasAssistant)
            interpreter.saveDrawing("a", drawing)

            assertEquals(PlanReadOutcome.Failed(AgentFailure.NOT_CONFIGURED), interpreter.interpret(current, true))

            assertEquals(0, pictures, "Nothing is drawn for a model that is not there")
            assertEquals(drawing, current.planDrawing)
            assertNull(current.confirmedPlan)
        }

    @Test
    fun scribblesAndAnEmptyPageAreSaidToBeSo() =
        runTest {
            val scribble =
                PlanDrawing(listOf(PlanStroke(listOf(p(0.0, 0.0), p(80.0, 30.0), p(20.0, 90.0), p(140.0, 10.0)))))
            val interpreter = interpreter(ScriptedVisionAgent.proposingPlan(PlanProposal(unreadable = true)))

            interpreter.saveDrawing("a", scribble)
            assertEquals(PlanReadOutcome.Unreadable, interpreter.interpret(current, false))
            interpreter.saveDrawing("a", null)
            assertEquals(PlanReadOutcome.NothingDrawn, interpreter.interpret(current, false))
            // Neither can be confirmed into a plan.
            assertFalse(interpreter.confirm("a", proposal, PlanProposer.AI_INFERENCE), "No drawing, no plan")
            assertNull(current.confirmedPlan)
        }

    @Test
    fun aLiveModelGetsNeitherNumbersNorPictureWithoutTheOwnersAgreement() =
        runTest {
            val live = Live(AgentReply.Proposal(toolCalls = emptyList()))
            val interpreter = interpreter(live)
            assertTrue(interpreter.requiresConsent)
            interpreter.saveDrawing("a", drawing)

            val refused = assertIs<PlanReadOutcome.Failed>(interpreter.interpret(current, ownerAgreedToShare = false))
            assertEquals(AgentFailure.CONSENT_REQUIRED, refused.kind)
            assertEquals(PlanReadProblem.AGREEMENT_NEEDED, refused.problem)
            assertTrue("picture sent: no" in refused.details.orEmpty(), "The record says nothing was sent")
            assertTrue(live.requests.isEmpty())
            assertEquals(0, pictures, "The picture is not even made")

            // With agreement both go; a model that then answers nothing usable is reported as such.
            val useless = assertIs<PlanReadOutcome.Failed>(interpreter.interpret(current, ownerAgreedToShare = true))
            assertEquals(PlanReadProblem.ANSWERED_IN_WORDS, useless.problem)
            // Asked, and asked once more because it called no tool; the picture is made once.
            assertEquals(2, live.requests.size)
            val request = live.requests.first()
            assertEquals("image/png", request.picture?.mimeType)
            assertEquals(1, pictures)

            val failing = interpreter(Live(AgentReply.Failure(AgentFailure.NETWORK)))
            val unreachable = assertIs<PlanReadOutcome.Failed>(failing.interpret(current, ownerAgreedToShare = true))
            assertEquals(AgentFailure.NETWORK, unreachable.kind)
            assertEquals(PlanReadProblem.NO_CONNECTION, unreachable.problem)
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

    @Test
    fun theQuestionsAreKeptWithTheAssessmentAnsweredThereAndEndInTheConfirmedPlan() =
        runTest {
            val leftSide = PlanSegment(p(0.0, 0.0), p(0.0, 1.0))
            val agent =
                ScriptedVisionAgent.interviewingAboutPlan(
                    rounds =
                        listOf(
                            listOf(
                                ScriptedVisionAgent.planQuestion("How many columns?", PlanQuestionKind.COUNT),
                                ScriptedVisionAgent.planQuestion(
                                    "How long is it?",
                                    PlanQuestionKind.LENGTH_METRES,
                                    wall = leftSide,
                                ),
                            ),
                        ),
                    proposal = proposal,
                )
            val interpreter = interpreter(agent)
            interpreter.saveDrawing("a", drawing)

            val asking = assertIs<PlanReadOutcome.Asking>(interpreter.interpretStored("a", true))
            assertEquals(asking.interview, current.planInterview, "The questions wait with the assessment")
            val sent = agent.planRequests.size
            // Asked again before the owner replied: the same questions, and nothing is sent.
            assertEquals(asking, interpreter.interpretStored("a", true))
            assertEquals(sent, agent.planRequests.size)

            // A reply the question does not take is not stored; "I don't know" is.
            assertNull(interpreter.answer("a", "r1-q2", "very long"))
            assertNull(interpreter.answer("a", "no-such-question", "1"))
            assertNotNull(interpreter.answer("a", "r1-q1", null))
            assertNotNull(interpreter.answer("a", "r1-q2", "7.2"))
            assertTrue(current.planInterview?.isComplete == true)
            assertNull(current.confirmedPlan)

            val proposed = assertIs<PlanReadOutcome.Proposed>(interpreter.interpretStored("a", true))
            assertEquals(PlanProposer.AI_INFERENCE, proposed.by)
            assertTrue(interpreter.confirm("a", proposed.proposal, proposed.by, proposed.interview))

            val plan = assertNotNull(current.confirmedPlan)
            assertNull(current.planInterview, "Nothing is in progress any more")
            assertEquals(2, plan.interview?.exchanges?.size)
            assertTrue(
                plan.interview
                    ?.exchanges
                    ?.first()
                    ?.answer
                    ?.isUnknown == true,
            )
            assertEquals(7.2, plan.declaredLengths.single().metres)
            assertEquals(
                setOf(leftSide.a, leftSide.b),
                setOf(plan.declaredLengths.single().a, plan.declaredLengths.single().b),
            )
        }

    @Test
    fun questionsAboutADrawingThatChangedAreDroppedAndWordsAloneDoNotCount() =
        runTest {
            val agent =
                ScriptedVisionAgent.interviewingAboutPlan(
                    listOf(listOf(ScriptedVisionAgent.planQuestion("How many columns?", PlanQuestionKind.COUNT))),
                    proposal,
                )
            val interpreter = interpreter(agent)
            interpreter.saveDrawing("a", drawing)
            assertIs<PlanReadOutcome.Asking>(interpreter.interpretStored("a", true))

            // A word written on the drawing is not a change of the drawing.
            interpreter.saveDrawing("a", drawing.copy(labels = listOf(PlanLabel("kitchen", p(200.0, 200.0)))))
            assertNotNull(current.planInterview)

            // More ink is: the questions were about another drawing.
            val more = drawing.copy(strokes = drawing.strokes + PlanStroke(listOf(p(120.0, 120.0), p(180.0, 180.0))))
            interpreter.saveDrawing("a", more)
            assertNull(current.planInterview)

            // And the owner can drop them on purpose.
            assertIs<PlanReadOutcome.Asking>(interpreter.interpretStored("a", true))
            interpreter.startOver("a")
            assertNull(current.planInterview)
        }

    /** A scripted agent during whose turn something else happens, as when the owner keeps drawing. */
    private class SlowAgent(
        private val inner: VisionAgent,
        private val meanwhile: () -> Unit,
    ) : VisionAgent by inner {
        override suspend fun interpretPlan(request: PlanInterpretationRequest): AgentReply {
            if (request.steps.isEmpty()) meanwhile()
            return inner.interpretPlan(request)
        }
    }

    private val moreInk = drawing.copy(strokes = drawing.strokes + PlanStroke(listOf(p(120.0, 120.0), p(180.0, 180.0))))

    @Test
    fun questionsThatComeBackForADrawingThatChangedMeanwhileAreNotStored() =
        runTest {
            val asking =
                ScriptedVisionAgent.interviewingAboutPlan(
                    listOf(listOf(ScriptedVisionAgent.planQuestion("How many columns?", PlanQuestionKind.COUNT))),
                    proposal,
                )
            // While the model is reading, the owner draws another wall.
            val interpreter = interpreter(SlowAgent(asking) { stored = current.copy(planDrawing = moreInk) })
            interpreter.saveDrawing("a", drawing)

            val outcome = interpreter.interpretStored("a", true)

            assertEquals(PlanReadOutcome.DrawingChanged, outcome)
            assertNull(current.planInterview, "Questions about the old ink must not land on the new ink")
            assertEquals(moreInk, current.planDrawing)

            // A word written meanwhile is not a change of the drawing: the questions are kept.
            stored = current.copy(planDrawing = drawing, planInterview = null)
            val worded = drawing.copy(labels = listOf(PlanLabel("kitchen", p(200.0, 200.0))))
            val calm = interpreter(SlowAgent(asking) { stored = current.copy(planDrawing = worded) })
            assertIs<PlanReadOutcome.Asking>(calm.interpretStored("a", true))
            assertNotNull(current.planInterview)
        }

    @Test
    fun aProposalIsConfirmedOnlyForTheDrawingItWasReadFrom() =
        runTest {
            val interpreter = interpreter(ScriptedVisionAgent.proposingPlan(proposal))
            interpreter.saveDrawing("a", drawing)
            val proposed = assertIs<PlanReadOutcome.Proposed>(interpreter.interpretStored("a", true))
            assertEquals(drawing.fingerprint(), proposed.readFrom)

            // The ink changes between the reading and the confirmation.
            interpreter.saveDrawing("a", moreInk)
            assertFalse(interpreter.confirm("a", proposed.proposal, proposed.by, proposed.interview, proposed.readFrom))
            assertNull(current.confirmedPlan, "A plan read from other ink must not pass as the plan of this ink")

            // Back on the drawing that was read, it is confirmed, and remembers that drawing.
            interpreter.saveDrawing("a", drawing)
            assertTrue(interpreter.confirm("a", proposed.proposal, proposed.by, proposed.interview, proposed.readFrom))
            assertEquals(drawing.fingerprint(), current.confirmedPlan?.drawingFingerprint)
            assertFalse(isConfirmedPlanStale(current))
        }

    @Test
    fun aPlanProposedForADrawingThatChangedMeanwhileIsNotHandedOver() =
        runTest {
            val interpreter =
                interpreter(
                    SlowAgent(ScriptedVisionAgent.proposingPlan(proposal)) {
                        stored =
                            current.copy(planDrawing = moreInk)
                    },
                )
            interpreter.saveDrawing("a", drawing)

            assertEquals(PlanReadOutcome.DrawingChanged, interpreter.interpretStored("a", true))
            assertNull(current.confirmedPlan)
        }

    private fun asked(
        storeysAnswer: String?,
        roofAnswer: String?,
    ): PlanInterview {
        val storeys =
            PlanQuestion("r1-q1", "How many storeys?", PlanQuestionKind.COUNT, answers = PlanQuestionSubject.STOREYS)
        val roof =
            PlanQuestion(
                "r1-q2",
                "Flat or sloped roof?",
                PlanQuestionKind.CHOICE,
                choices = PlanQuestionSubject.ROOF_SHAPE_CHOICES,
                answers = PlanQuestionSubject.ROOF_SHAPE,
            )
        return assertNotNull(
            PlanInterview()
                .asking(
                    storeys,
                )?.asking(roof)
                ?.answering("r1-q1", storeysAnswer)
                ?.answering("r1-q2", roofAnswer),
        )
    }

    @Test
    fun confirmingWritesTheStoreysAndTheRoofTheOwnerAnsweredWhereTheDetailsDidNotKnowThem() =
        runTest {
            val interpreter = interpreter(ScriptedVisionAgent.proposingPlan(proposal))
            interpreter.saveDrawing("a", drawing)
            assertNull(current.profile.storeys)

            assertTrue(interpreter.confirm("a", proposal, PlanProposer.AI_INFERENCE, asked("2", "SLOPED")))

            assertEquals(2, current.profile.storeys)
            assertEquals(RoofShape.SLOPED, current.profile.roofShape)
            assertNotNull(current.confirmedPlan, "In the same update as the plan")
        }

    @Test
    fun whatTheOwnerAlreadyDeclaredIsNeverOverwrittenByAnAnswerAboutTheDrawing() =
        runTest {
            val interpreter = interpreter(ScriptedVisionAgent.proposingPlan(proposal))
            interpreter.saveDrawing("a", drawing)
            stored = current.copy(profile = current.profile.copy(storeys = 2, roofShape = RoofShape.FLAT))
            val disagreeing = asked("3", "SLOPED")

            assertTrue(interpreter.confirm("a", proposal, PlanProposer.AI_INFERENCE, disagreeing))

            // The storeys feed rules: the earlier declaration stays, and the difference is there to be asked about.
            assertEquals(2, current.profile.storeys)
            assertEquals(RoofShape.FLAT, current.profile.roofShape)
            assertEquals(
                setOf(PlanQuestionSubject.STOREYS, PlanQuestionSubject.ROOF_SHAPE),
                current.profile
                    .planAnswerConflicts(current.confirmedPlan?.interview)
                    .map { it.subject }
                    .toSet(),
            )
        }

    @Test
    fun notKnowingOrNotConfirmingLeavesTheDetailsAsTheyWere() =
        runTest {
            val interpreter = interpreter(ScriptedVisionAgent.proposingPlan(proposal))
            interpreter.saveDrawing("a", drawing)
            val before = current.profile

            // "I don't know" settles nothing.
            assertTrue(interpreter.confirm("a", proposal, PlanProposer.AI_INFERENCE, asked(null, null)))
            assertEquals(before, current.profile)

            // A confirmation that is refused writes nothing either, not even the answers.
            interpreter.discardPlan("a")
            assertFalse(
                interpreter.confirm("a", proposal, PlanProposer.AI_INFERENCE, asked("4", "FLAT"), readFrom = 1L),
            )
            assertEquals(before, current.profile)
            assertNull(current.confirmedPlan)
        }

    @Test
    fun whetherTheOtherStoreysAreAlikeFillsTheDetailsOnConfirmingAndNeverReplacesADeclaration() =
        runTest {
            val question =
                PlanQuestion(
                    "r1-q1",
                    "Same walls on the other floors?",
                    PlanQuestionKind.YES_NO,
                    answers = PlanQuestionSubject.STOREYS_ALIKE,
                )
            val yes = assertNotNull(PlanInterview().asking(question)?.answering("r1-q1", "yes"))
            val interpreter = interpreter(ScriptedVisionAgent.proposingPlan(proposal))
            interpreter.saveDrawing("a", drawing)

            assertTrue(interpreter.confirm("a", proposal, PlanProposer.AI_INFERENCE, yes))
            assertEquals(Answer.YES, current.profile.storeysAlike)

            // Declared as not alike, then answered yes about another reading: the declaration stays.
            interpreter.discardPlan("a")
            stored = current.copy(profile = current.profile.copy(storeysAlike = Answer.NO))
            assertTrue(interpreter.confirm("a", proposal, PlanProposer.AI_INFERENCE, yes))
            assertEquals(Answer.NO, current.profile.storeysAlike)
            assertEquals(
                listOf(PlanQuestionSubject.STOREYS_ALIKE),
                current.profile.planAnswerConflicts(current.confirmedPlan?.interview).map { it.subject },
            )
        }

    @Test
    fun stampsThePlanDoesNotShowArePointedOutAndAddedOnlyWhenAsked() {
        // The owner stamped stairs in the lower left room and a column in the upper left one.
        val stairsStamp = PlanSymbol(PlanSymbolKind.STAIRS, p(200.0, 400.0))
        val columnStamp = PlanSymbol(PlanSymbolKind.COLUMN, p(205.0, 195.0))
        val doorStamp = PlanSymbol(PlanSymbolKind.DOOR, p(200.0, 500.0))
        val stamped = drawing.copy(symbols = listOf(stairsStamp, columnStamp, doorStamp))

        // The proposal has a column at (0.25, 0.25), right where the column stamp is, and no stairs.
        val missing = proposal.stampsNotShown(stamped)
        assertEquals(
            listOf(PlanSymbolKind.STAIRS),
            missing.map {
                it.kind
            },
            "Doors and windows are openings, not stamps to copy",
        )
        assertEquals(0.25, missing.single().at.x, 1e-9)
        assertEquals(0.75, missing.single().at.y, 1e-9)

        // Nothing is copied by looking: the proposal is as it was until the owner asks.
        assertTrue(proposal.stairs.isEmpty())
        val added = assertNotNull(proposal.withStamps(missing))
        assertEquals(listOf(missing.single().at), added.stairs)
        assertTrue(added.stampsNotShown(stamped).isEmpty())
        assertEquals(proposal.columns, added.columns, "Only what was asked for is added")

        // A stamp outside the building cannot become part of the plan.
        val outside = drawing.copy(symbols = listOf(PlanSymbol(PlanSymbolKind.STAIRS, p(420.0, 420.0))))
        assertNull(proposal.withStamps(proposal.stampsNotShown(outside)))
        // Without ink there is nothing to compare against.
        assertTrue(proposal.stampsNotShown(PlanDrawing(symbols = listOf(stairsStamp))).isEmpty())
    }
}
