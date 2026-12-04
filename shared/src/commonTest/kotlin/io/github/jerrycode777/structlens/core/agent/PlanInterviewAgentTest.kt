package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.agent.openrouter.planRoundNote
import io.github.jerrycode777.structlens.core.assessment.planDeclarationsFor
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.DeclaredLengthSource
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.PlanAnswer
import io.github.jerrycode777.structlens.core.domain.PlanDimension
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanQuestionSubject
import io.github.jerrycode777.structlens.core.domain.PlanSegment
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.PlanSymbol
import io.github.jerrycode777.structlens.core.domain.PlanSymbolKind
import io.github.jerrycode777.structlens.core.domain.ProposedWall
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.core.domain.WallKind
import io.github.jerrycode777.structlens.core.domain.confirmedPlanOf
import io.github.jerrycode777.structlens.core.domain.withPlanAnswers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Before it proposes a plan a model may ask the owner about their drawing, through one typed tool,
 * in a few short rounds. Only the owner's answers are information; "I don't know" stays unknown.
 */
class PlanInterviewAgentTest {
    private fun p(
        x: Double,
        y: Double,
    ) = PlanPoint(x, y)

    /** A square house, 400 by 400 on the canvas, with a column stamp and a measured line under it. */
    private val drawing =
        PlanDrawing(
            strokes =
                listOf(
                    PlanStroke(
                        listOf(p(100.0, 100.0), p(500.0, 100.0), p(500.0, 500.0), p(100.0, 500.0), p(100.0, 100.0)),
                    ),
                ),
            symbols = listOf(PlanSymbol(PlanSymbolKind.COLUMN, p(300.0, 300.0))),
            dimensions = listOf(PlanDimension(p(100.0, 540.0), p(500.0, 540.0), metres = 8.0)),
        )
    private val square = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 1.0), p(0.0, 1.0))
    private val top = ProposedWall(p(0.0, 0.0), p(1.0, 0.0), WallKind.EXTERIOR)
    private val right = ProposedWall(p(1.0, 0.0), p(1.0, 1.0), WallKind.EXTERIOR)
    private val left = ProposedWall(p(0.0, 1.0), p(0.0, 0.0), WallKind.EXTERIOR)
    private val proposal =
        PlanProposal(outline = square, walls = listOf(top, right, left), columns = listOf(p(0.5, 0.5)))
    private val assessment = BuildingAssessment(id = "a", title = "Home", planDrawing = drawing)
    private val toolbox = InspectionToolbox()

    private val howManyColumns = ScriptedVisionAgent.planQuestion("How many columns are there?", PlanQuestionKind.COUNT)

    /** Asked the other way round from how the wall will be proposed, and a little off, as a model would. */
    private val howLongIsTheLeftWall =
        ScriptedVisionAgent.planQuestion(
            "How long is this wall?",
            PlanQuestionKind.LENGTH_METRES,
            wall = PlanSegment(p(0.02, 0.01), p(0.0, 0.97)),
        )
    private val isTheFrontOpen =
        ScriptedVisionAgent.planQuestion(
            "Is the bottom side open, with no wall?",
            PlanQuestionKind.YES_NO,
        )
    private val roof =
        ScriptedVisionAgent.planQuestion(
            "What is the roof?",
            PlanQuestionKind.CHOICE,
            choices = listOf("Slab", "Sheets"),
        )

    private fun assistant(agent: VisionAgent) = InspectionAssistant(agent, toolbox, loadPhoto = { null })

    private fun ask(vararg questions: JsonObject) =
        ToolCall(
            "ask-1",
            InspectionToolbox.ASK_ABOUT_PLAN,
            JsonObject(mapOf("questions" to JsonArray(questions.toList()))),
        )

    private fun assertRejected(
        expected: ToolRejection,
        call: ToolCall,
        on: BuildingAssessment = assessment,
        scope: TurnScope = TurnScope.PlanInterpretation,
    ): String {
        val execution = toolbox.execute(call, on, scope)
        val rejected = assertIs<ToolOutcome.Rejected>(execution.outcome, call.arguments.toString())
        assertEquals(expected, rejected.reason, rejected.detail)
        assertEquals(on, execution.assessment, "A refused call changes nothing")
        return rejected.detail
    }

    private fun JsonObject.with(
        name: String,
        value: JsonElement,
    ) = JsonObject(this + (name to value))

    @Test
    fun theModelAsksTheOwnerAnswersAndThePlanComesWithEveryAnswerTiedToItsWall() =
        runTest {
            val agent =
                ScriptedVisionAgent.interviewingAboutPlan(
                    rounds = listOf(listOf(howManyColumns, howLongIsTheLeftWall), listOf(isTheFrontOpen)),
                    proposal = proposal,
                )
            val assistant = assistant(agent)

            // Round one: two questions wait for the owner, and there is no plan yet.
            val first = assistant.interpretPlan(assessment)
            val asked = assertNotNull(first.planInterview)
            assertNull(first.planProposal)
            assertEquals(listOf("r1-q1", "r1-q2"), asked.pending.map { it.id })
            assertEquals(assessment, first.assessment, "The turn stores nothing: the caller keeps the interview")
            assertEquals(PlanQuestionLimits.MAX_PER_ROUND, agent.planRequests.first().questionsLeft)
            assertTrue(
                agent.planRequests
                    .first()
                    .tools
                    .any { it.name == InspectionToolbox.ASK_ABOUT_PLAN },
            )

            // The owner does not know how many columns, and gives the wall's length.
            val answered = assertNotNull(asked.answering("r1-q1", null)?.answering("r1-q2", "6,5 m"))
            val second = assistant.interpretPlan(assessment.copy(planInterview = answered))
            val more = assertNotNull(second.planInterview)
            assertNull(second.planProposal)
            assertEquals(listOf("r2-q1"), more.pending.map { it.id })
            val sent =
                agent.planRequests
                    .last()
                    .interview
                    .briefForModel()
            assertEquals(
                "OWNER_DOES_NOT_KNOW",
                sent[0]
                    .jsonObject
                    .getValue("answer_state")
                    .jsonPrimitive.content,
            )
            assertNull(sent[0].jsonObject["owner_answer"], "Unknown is sent as unknown, not as a value")
            assertEquals(
                "6.5",
                sent[1]
                    .jsonObject
                    .getValue("owner_answer")
                    .jsonPrimitive.content,
            )

            // Everything answered: the plan arrives, and the length question is tied to the left wall.
            val complete = assertNotNull(more.answering("r2-q1", "no"))
            val third = assistant.interpretPlan(assessment.copy(planInterview = complete))
            assertEquals(proposal, third.planProposal)
            val matched = assertNotNull(third.planInterview)
            assertEquals(listOf(null, 2, null), matched.exchanges.map { it.question.wallIndex })
            assertTrue(
                matched.exchanges
                    .first()
                    .answer
                    ?.isUnknown == true,
                "Unknown stayed unknown",
            )

            // Confirmed, the answer is a declared length of exactly that wall, beside the owner's measure line.
            val plan = assertNotNull(confirmedPlanOf(drawing, proposal, PlanProposer.AI_INFERENCE, matched))
            val fromAnswer = plan.declaredLengths.single { it.source == DeclaredLengthSource.INTERVIEW_ANSWER }
            assertEquals(6.5, fromAnswer.metres)
            assertEquals(setOf(left.a, left.b), setOf(fromAnswer.a, fromAnswer.b))
            assertEquals(8.0, plan.declaredLengths.single { it.source == DeclaredLengthSource.MEASURE_LINE }.metres)
        }

    @Test
    fun questionsThatWaitForTheOwnerAreNotAskedAgainAndNothingIsSent() =
        runTest {
            val agent = ScriptedVisionAgent.interviewingAboutPlan(listOf(listOf(howManyColumns)), proposal)
            val assistant = assistant(agent)
            val waiting = assertNotNull(assistant.interpretPlan(assessment).planInterview)

            val sentBefore = agent.planRequests.size
            val again = assistant.interpretPlan(assessment.copy(planInterview = waiting))

            assertEquals(waiting, again.planInterview)
            assertNull(again.planProposal)
            assertEquals(TurnEnd.Completed, again.end)
            assertEquals(sentBefore, agent.planRequests.size, "Coming back costs nothing")
        }

    @Test
    fun afterTheLastRoundTheQuestionToolIsNotOfferedAndAskingIsRefused() =
        runTest {
            val one = listOf(howManyColumns)
            val agent =
                ScriptedVisionAgent.interviewingAboutPlan(
                    rounds = listOf(one, listOf(isTheFrontOpen), listOf(roof), listOf(howLongIsTheLeftWall)),
                    proposal = proposal,
                )
            val assistant = assistant(agent)
            var interview = PlanInterview()
            repeat(PlanQuestionLimits.MAX_ROUNDS) {
                val turn = assistant.interpretPlan(assessment.copy(planInterview = interview))
                val asked = assertNotNull(turn.planInterview)
                interview = assertNotNull(asked.answering(asked.pending.single().id, null))
            }
            assertEquals(PlanQuestionLimits.MAX_ROUNDS, interview.roundsAsked)
            assertFalse(interview.canAskMore)

            val last = assistant.interpretPlan(assessment.copy(planInterview = interview))

            // The fourth round never happens: the script had one, and the model was not offered the tool.
            assertEquals(proposal, last.planProposal)
            assertEquals(0, agent.planRequests.last().questionsLeft)
            assertEquals(
                listOf(InspectionToolbox.PROPOSE_PLAN_FROM_DRAWING),
                agent.planRequests
                    .last()
                    .tools
                    .map { it.name },
            )
            // And a model that calls it anyway is refused by the toolbox.
            assertRejected(
                ToolRejection.LIMIT_REACHED,
                ask(howLongIsTheLeftWall),
                on = assessment.copy(planInterview = interview),
            )
        }

    @Test
    fun aRoundTakesAFewQuestionsAndTheInterviewHasAnEnd() {
        val five = (1..5).map { ScriptedVisionAgent.planQuestion("Question number $it?", PlanQuestionKind.YES_NO) }
        assertRejected(ToolRejection.LIMIT_REACHED, ask(*five.toTypedArray()))
        assertRejected(ToolRejection.MISSING_ARGUMENT, ask())

        val accepted = toolbox.execute(ask(*five.take(4).toTypedArray()), assessment, TurnScope.PlanInterpretation)
        assertIs<ToolOutcome.Accepted>(accepted.outcome)
        assertEquals(
            4,
            accepted.assessment.planInterview
                ?.pending
                ?.size,
        )
        // While they wait, neither more questions (the round is full) nor a plan are taken.
        assertRejected(ToolRejection.LIMIT_REACHED, ask(howManyColumns), on = accepted.assessment)
        val propose =
            ToolCall("p", InspectionToolbox.PROPOSE_PLAN_FROM_DRAWING, ScriptedVisionAgent.planArguments(proposal))
        assertRejected(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, propose, on = accepted.assessment)
    }

    @Test
    fun aQuestionThatStatesALengthOrAConclusionOrCarriesAnythingElseIsRefused() {
        fun question(
            text: String,
            kind: PlanQuestionKind = PlanQuestionKind.YES_NO,
        ) = ScriptedVisionAgent.planQuestion(text, kind)

        // The model never states a length: it asks, and only the owner gives one.
        for (text in listOf("Is this wall 4 m long?", "¿El muro mide 3,5 metros?", "Is the gap about 120 cm?")) {
            assertRejected(ToolRejection.INVALID_VALUE, ask(question(text)))
        }
        // Nor a conclusion about the building.
        assertRejected(ToolRejection.INVALID_VALUE, ask(question("Your house is unsafe, do you agree?")))
        // Nowhere to put anything else.
        assertRejected(ToolRejection.UNKNOWN_ARGUMENT, ask(howManyColumns.with("answer", JsonPrimitive("4"))))
        assertRejected(ToolRejection.UNKNOWN_ARGUMENT, ask(howManyColumns.with("wall_index", JsonPrimitive(0))))
        assertRejected(ToolRejection.UNKNOWN_ARGUMENT, ask(howManyColumns.with("id", JsonPrimitive("mine"))))
        // Kinds are a closed list, choices go with a choice, and a stretch is on the drawing.
        assertRejected(ToolRejection.INVALID_VALUE, ask(howManyColumns.with("kind", JsonPrimitive("AREA"))))
        assertRejected(ToolRejection.INVALID_VALUE, ask(roof.with("kind", JsonPrimitive("COUNT"))))
        assertRejected(ToolRejection.INVALID_VALUE, ask(roof.with("choices", JsonArray(emptyList()))))
        assertRejected(ToolRejection.INVALID_VALUE, ask(roof.with("choices", JsonArray(listOf(JsonPrimitive("Slab"))))))
        val farAway = PlanSegment(p(0.0, 0.0), p(3.0, 0.0))
        assertRejected(
            ToolRejection.OUT_OF_RANGE,
            ask(ScriptedVisionAgent.planQuestion("How long is this?", PlanQuestionKind.LENGTH_METRES, wall = farAway)),
        )
        assertRejected(ToolRejection.OUT_OF_RANGE, ask(question("Is it so? " + "x".repeat(300))))
        assertRejected(ToolRejection.MISSING_ARGUMENT, ask(JsonObject(mapOf("kind" to JsonPrimitive("COUNT")))))
        // The same thing is not asked twice, in one round or in a later one.
        assertRejected(ToolRejection.INVALID_VALUE, ask(howManyColumns, howManyColumns))
    }

    @Test
    fun theQuestionToolBelongsToThePlanTurnOnly() {
        val photo = TurnScope.PhotoAnalysis("e-1")
        assertRejected(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, ask(howManyColumns), scope = photo)
        assertRejected(
            ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
            ask(howManyColumns),
            scope = TurnScope.Interview(hasOwnerAnswer = true),
        )
    }

    @Test
    fun aQuestionAboutAStretchNoWallMatchesIsTiedToNoWall() {
        val interview =
            assertNotNull(
                PlanInterview().asking(
                    JsonObject(
                        mapOf(
                            "questions" to
                                JsonArray(
                                    listOf(
                                        ScriptedVisionAgent.planQuestion(
                                            "How long is the bottom side?",
                                            PlanQuestionKind.LENGTH_METRES,
                                            wall = PlanSegment(p(0.0, 1.0), p(1.0, 1.0)),
                                        ),
                                    ),
                                ),
                        ),
                    ),
                ),
            )
        val answered = assertNotNull(interview.answering("r1-q1", "8"))

        // The proposal has no wall on the bottom side: the answer is kept, and declares no length.
        val matched = answered.matchedTo(proposal)

        assertNull(
            matched.exchanges
                .single()
                .question.wallIndex,
        )
        val plan = assertNotNull(confirmedPlanOf(drawing, proposal, PlanProposer.AI_INFERENCE, matched))
        assertTrue(plan.declaredLengths.none { it.source == DeclaredLengthSource.INTERVIEW_ANSWER })
        assertEquals(
            8.0,
            plan.interview
                ?.exchanges
                ?.single()
                ?.metres,
        )
    }

    @Test
    fun theModelIsShownTheStampsTheMeasureLinesAndAFallibleGuessOfTheOutline() =
        runTest {
            val agent = ScriptedVisionAgent.proposingPlan(proposal)

            assistant(agent).interpretPlan(assessment)

            val brief = agent.planRequests.first().brief
            val stamp =
                brief
                    .getValue("stamps")
                    .jsonArray
                    .single()
                    .jsonObject
            assertEquals("COLUMN", stamp.getValue("kind").jsonPrimitive.content)
            assertEquals(
                0.5,
                stamp
                    .getValue("at")
                    .jsonArray[0]
                    .jsonPrimitive.double,
            )
            val line =
                brief
                    .getValue("measure_lines")
                    .jsonArray
                    .single()
                    .jsonObject
            assertEquals(8.0, line.getValue("metres_typed_by_owner").jsonPrimitive.double)
            // A line beside the building lies outside the ink, so outside 0..1.
            assertEquals(
                1.1,
                line
                    .getValue("from")
                    .jsonArray[1]
                    .jsonPrimitive.double,
            )
            val guess = brief.getValue("outline_guess").jsonObject
            assertTrue("may be wrong" in guess.getValue("note").jsonPrimitive.content)
            assertEquals(4, guess.getValue("points").jsonArray.size)

            // A measure line without a number says nothing, and ink that is no shape gets no guess.
            val scribble =
                PlanDrawing(
                    strokes = listOf(PlanStroke(listOf(p(0.0, 0.0), p(80.0, 30.0), p(20.0, 90.0), p(140.0, 10.0)))),
                    dimensions = listOf(PlanDimension(p(0.0, 100.0), p(140.0, 100.0))),
                )
            val bare = assertNotNull(scribble.briefForModel())
            assertNull(bare["outline_guess"])
            assertNull(
                bare
                    .getValue("measure_lines")
                    .jsonArray
                    .single()
                    .jsonObject["metres_typed_by_owner"],
            )
        }

    // region what a real model is likely to do wrong

    /** A scripted model that plays one reply per step of a turn, and nothing after the last. */
    private fun stepping(vararg replies: (PlanInterpretationRequest) -> AgentReply) =
        ScriptedVisionAgent(planScript = { request ->
            replies.getOrNull(request.steps.size)?.invoke(request) ?: AgentReply.Proposal()
        })

    private fun propose(arguments: JsonObject = ScriptedVisionAgent.planArguments(proposal)) =
        AgentReply.Proposal(
            toolCalls = listOf(ToolCall("propose", InspectionToolbox.PROPOSE_PLAN_FROM_DRAWING, arguments)),
        )

    /** [arguments] with every x and y multiplied by [factor], as a model working in percentages or pixels would send. */
    private fun scaled(
        arguments: JsonElement,
        factor: Double,
    ): JsonElement =
        when (arguments) {
            is JsonObject -> {
                JsonObject(
                    arguments.mapValues { (name, value) ->
                        if ((name == "x" || name == "y") && value is JsonPrimitive) {
                            JsonPrimitive(value.double * factor)
                        } else {
                            scaled(value, factor)
                        }
                    },
                )
            }

            is JsonArray -> {
                JsonArray(arguments.map { scaled(it, factor) })
            }

            else -> {
                arguments
            }
        }

    @Test
    fun questionsSentOneCallAtATimeFillOneRoundBetweenThem() =
        runTest {
            // Three calls in one reply, one question each, as some models do instead of one batch.
            val agent =
                stepping({
                    AgentReply.Proposal(
                        toolCalls =
                            listOf(howManyColumns, howLongIsTheLeftWall, isTheFrontOpen).mapIndexed { index, question ->
                                ToolCall(
                                    "ask-$index",
                                    InspectionToolbox.ASK_ABOUT_PLAN,
                                    JsonObject(mapOf("questions" to JsonArray(listOf(question)))),
                                )
                            },
                    )
                })

            val turn = assistant(agent).interpretPlan(assessment)

            val asked = assertNotNull(turn.planInterview)
            assertEquals(listOf("r1-q1", "r1-q2", "r1-q3"), asked.pending.map { it.id })
            assertEquals(1, asked.roundsAsked, "One round, however many calls it took")
            assertTrue(turn.outcomes.all { it is ToolOutcome.Accepted })
            // The round still has its limit, and a round the owner has started to answer is closed.
            val full = toolbox.execute(ask(roof), assessment.copy(planInterview = asked), TurnScope.PlanInterpretation)
            assertEquals(
                4,
                full.assessment.planInterview
                    ?.pending
                    ?.size,
            )
            assertRejected(
                ToolRejection.LIMIT_REACHED,
                ask(ScriptedVisionAgent.planQuestion("One more?", PlanQuestionKind.YES_NO)),
                on = full.assessment,
            )
            val started = assessment.copy(planInterview = assertNotNull(asked.answering("r1-q1", "2")))
            assertRejected(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, ask(roof), on = started)
        }

    @Test
    fun aPlanProposedStraightAwayWithNoQuestionsIsTaken() =
        runTest {
            val agent = stepping({ propose() })

            val turn = assistant(agent).interpretPlan(assessment)

            assertEquals(proposal, turn.planProposal)
            assertTrue(turn.planInterview?.exchanges.isNullOrEmpty(), "Asking is allowed, not required")
            assertEquals(PlanQuestionLimits.MAX_PER_ROUND, agent.planRequests.first().questionsLeft)
        }

    @Test
    fun aModelThatAnswersInWordsIsRemindedOnceAndThenTheTurnSaysSo() =
        runTest {
            // Words first; reminded, it uses the tool.
            var reminded = 0
            val recovering =
                ScriptedVisionAgent(planScript = { request ->
                    when {
                        request.steps.isNotEmpty() -> {
                            AgentReply.Proposal()
                        }

                        request.remindToUseTools -> {
                            reminded++
                            propose()
                        }

                        else -> {
                            AgentReply.Proposal(message = "The drawing shows a square house with four walls.")
                        }
                    }
                })
            val recovered = assistant(recovering).interpretPlan(assessment)
            assertEquals(proposal, recovered.planProposal)
            assertEquals(1, reminded)
            assertNull(recovered.message, "The words are never shown")

            // Words again after the reminder: nothing came of it, and it is not asked a third time.
            val stubborn = ScriptedVisionAgent(planScript = { AgentReply.Proposal(message = "It is a nice house.") })
            val nothing = assistant(stubborn).interpretPlan(assessment)
            assertNull(nothing.planProposal)
            assertTrue(nothing.planInterview?.exchanges.isNullOrEmpty())
            assertEquals(TurnEnd.Completed, nothing.end)
            assertTrue(nothing.outcomes.isEmpty())
            assertEquals(2, stubborn.planRequests.size)
            assertEquals(listOf(false, true), stubborn.planRequests.map { it.remindToUseTools })
        }

    @Test
    fun coordinatesInPercentagesOrPixelsAreRefusedWithTheExpectedRangeAndTheRetrySucceeds() =
        runTest {
            val arguments = ScriptedVisionAgent.planArguments(proposal)
            val inPercent = scaled(arguments, 100.0) as JsonObject
            val inPixels = scaled(arguments, 1024.0) as JsonObject

            val percent =
                toolbox.execute(
                    propose(inPercent).toolCalls.single(),
                    assessment,
                    TurnScope.PlanInterpretation,
                )
            val told = assertIs<ToolOutcome.Rejected>(percent.outcome)
            assertEquals(ToolRejection.OUT_OF_RANGE, told.reason)
            assertTrue("fraction from 0 to 1" in told.detail, told.detail)
            assertTrue("up to 100" in told.detail && "divide by 100" in told.detail, told.detail)
            val pixels = toolbox.execute(propose(inPixels).toolCalls.single(), assessment, TurnScope.PlanInterpretation)
            val pixelsTold = assertIs<ToolOutcome.Rejected>(pixels.outcome).detail
            assertTrue("up to 1024" in pixelsTold && "pixels" in pixelsTold, pixelsTold)
            // Nothing is scaled down for the model: a guess of the scale would be a guess of the plan.
            assertNull(percent.planProposal)

            // In a turn, the model reads that error and sends fractions.
            val agent = stepping({ propose(inPercent) }, { propose() })
            val turn = assistant(agent).interpretPlan(assessment)
            assertEquals(proposal, turn.planProposal)
            assertEquals(1, turn.outcomes.count { it is ToolOutcome.Rejected })
            assertEquals(2, turn.outcomes.size)

            // The same for the stretch a question is about.
            val offQuestion =
                ScriptedVisionAgent.planQuestion(
                    "How long is this wall?",
                    PlanQuestionKind.LENGTH_METRES,
                    wall = PlanSegment(p(0.0, 0.0), p(0.0, 100.0)),
                )
            val refused = toolbox.execute(ask(offQuestion), assessment, TurnScope.PlanInterpretation)
            assertTrue("fraction from 0 to 1" in assertIs<ToolOutcome.Rejected>(refused.outcome).detail)
        }

    @Test
    fun aStretchSlightlyOffItsWallStillFindsItAndOneFarOffOrOnlyPartOfAWallFindsNone() {
        fun asked(stretch: PlanSegment): PlanInterview {
            val question =
                ScriptedVisionAgent.planQuestion("How long is it?", PlanQuestionKind.LENGTH_METRES, wall = stretch)
            val interview =
                assertNotNull(
                    PlanInterview().asking(
                        JsonObject(
                            mapOf("questions" to JsonArray(listOf(question))),
                        ),
                    ),
                )
            return assertNotNull(interview.answering("r1-q1", "5"))
        }

        fun tiedWall(stretch: PlanSegment) =
            asked(stretch)
                .matchedTo(proposal)
                .exchanges
                .single()
                .question.wallIndex

        // The right wall of the square runs from (1, 0) to (1, 1).
        assertEquals(1, tiedWall(PlanSegment(p(0.96, 0.03), p(1.03, 0.95))), "A little off at both ends")
        assertEquals(1, tiedWall(PlanSegment(p(1.0, 1.0), p(1.0, 0.0))), "The other way round")
        assertNull(tiedWall(PlanSegment(p(0.8, 0.0), p(0.8, 1.0))), "Too far from any wall")
        // Half a wall is not the wall: its length would be wrong for the whole of it.
        assertNull(tiedWall(PlanSegment(p(1.0, 0.0), p(1.0, 0.5))))
    }

    @Test
    fun aModelThatGoesOnAfterAskingIsStoppedAndItsQuestionsStillWait() =
        runTest {
            // Asks, then tries to propose in the same turn, again and again.
            val agent =
                ScriptedVisionAgent(planScript = { request ->
                    if (request.steps.isEmpty()) {
                        AgentReply.Proposal(toolCalls = listOf(ask(howManyColumns)))
                    } else {
                        propose()
                    }
                })

            val turn = assistant(agent).interpretPlan(assessment)

            assertEquals(TurnEnd.StepLimitReached, turn.end)
            assertNull(turn.planProposal, "A plan beside unanswered questions is not looked at")
            assertEquals(listOf("r1-q1"), turn.planInterview?.pending?.map { it.id })
        }

    @Test
    fun aQuestionWithAFieldOfItsOwnIsToldWhichFieldIsNotTaken() {
        val withId = howManyColumns.with("id", JsonPrimitive("q-columns"))
        val execution = toolbox.execute(ask(withId), assessment, TurnScope.PlanInterpretation)
        val detail = assertIs<ToolOutcome.Rejected>(execution.outcome).detail
        assertTrue("'id'" in detail && "text, kind, choices, wall and answers" in detail, detail)
    }

    // endregion

    // region stairs and answers that settle a fact

    @Test
    fun stairsAreProposedAsPointsInsideTheBuildingAndACallWithoutThemProposesNone() =
        runTest {
            val withStairs = proposal.copy(stairs = listOf(p(0.25, 0.75), p(0.8, 0.2)))

            val taken =
                toolbox.execute(
                    propose(ScriptedVisionAgent.planArguments(withStairs)).toolCalls.single(),
                    assessment,
                    TurnScope.PlanInterpretation,
                )
            assertEquals(withStairs, taken.planProposal)
            // A model that does not know about stairs sends none, and that is a plan too.
            assertEquals(
                emptyList(),
                toolbox
                    .execute(
                        propose().toolCalls.single(),
                        assessment,
                        TurnScope.PlanInterpretation,
                    ).planProposal
                    ?.stairs,
            )

            // Outside the outline, or in percentages: refused, with the reason and the expected range.
            val outside =
                ScriptedVisionAgent
                    .planArguments(proposal.copy(stairs = listOf(p(0.5, 0.5))))
                    .with(
                        "outline",
                        ScriptedVisionAgent
                            .planArguments(
                                proposal.copy(
                                    outline = listOf(p(0.0, 0.0), p(0.4, 0.0), p(0.4, 0.4), p(0.0, 0.4)),
                                    walls = emptyList(),
                                    columns = emptyList(),
                                ),
                            ).getValue("outline"),
                    ).with("walls", JsonArray(emptyList()))
                    .with("columns", JsonArray(emptyList()))
            val refused = toolbox.execute(propose(outside).toolCalls.single(), assessment, TurnScope.PlanInterpretation)
            assertTrue("STAIRS_OUTSIDE_OUTLINE" in assertIs<ToolOutcome.Rejected>(refused.outcome).detail)
            val far =
                JsonObject(
                    ScriptedVisionAgent.planArguments(proposal) +
                        (
                            "stairs" to
                                JsonArray(listOf(JsonObject(mapOf("x" to JsonPrimitive(50), "y" to JsonPrimitive(50)))))
                        ),
                )
            val told =
                assertIs<ToolOutcome.Rejected>(
                    toolbox.execute(propose(far).toolCalls.single(), assessment, TurnScope.PlanInterpretation).outcome,
                )
            assertTrue("fraction from 0 to 1" in told.detail && "up to 50" in told.detail, told.detail)
            val notAList = JsonObject(ScriptedVisionAgent.planArguments(proposal) + ("stairs" to JsonPrimitive("two")))
            assertRejected(ToolRejection.INVALID_VALUE, propose(notAList).toolCalls.single())
        }

    private val storeys =
        ScriptedVisionAgent
            .planQuestion(
                "How many storeys does the home have?",
                PlanQuestionKind.COUNT,
            ).with("answers", JsonPrimitive("STOREYS"))
    private val roofShape =
        ScriptedVisionAgent
            .planQuestion(
                "Is the roof flat or sloped?",
                PlanQuestionKind.CHOICE,
                choices = listOf("Gable", "Hip", "Flat slab"),
            ).with("answers", JsonPrimitive("ROOF_SHAPE"))

    @Test
    fun aQuestionCanSettleTheStoreysOrTheRoofAndTheAppNotTheModelGivesTheRoofItsChoices() {
        val execution = toolbox.execute(ask(storeys, roofShape), assessment, TurnScope.PlanInterpretation)

        assertIs<ToolOutcome.Accepted>(execution.outcome)
        val (first, second) = assertNotNull(execution.assessment.planInterview).pending
        assertEquals(PlanQuestionSubject.STOREYS, first.answers)
        assertEquals(PlanQuestionSubject.ROOF_SHAPE, second.answers)
        assertEquals(
            PlanQuestionSubject.ROOF_SHAPE_CHOICES,
            second.choices,
            "Whatever the model listed, the owner is offered flat or sloped",
        )
        // Without choices at all it is the same question.
        val bare = JsonObject(roofShape - "choices")
        val again = toolbox.execute(ask(bare), assessment, TurnScope.PlanInterpretation)
        assertEquals(
            PlanQuestionSubject.ROOF_SHAPE_CHOICES,
            again.assessment.planInterview
                ?.pending
                ?.single()
                ?.choices,
        )
        // The profile is not touched by asking.
        assertEquals(assessment.profile, execution.assessment.profile)
    }

    @Test
    fun aFactIsAskedWithItsOwnKindOnlyOnceAndNeverWhenTheOwnerAlreadyDeclaredIt() {
        // The storeys are a count, the roof a choice, and the subject is from a closed list.
        assertRejected(ToolRejection.INVALID_VALUE, ask(storeys.with("kind", JsonPrimitive("FREE_TEXT"))))
        assertRejected(ToolRejection.INVALID_VALUE, ask(howManyColumns.with("answers", JsonPrimitive("ROOF_SHAPE"))))
        assertRejected(ToolRejection.INVALID_VALUE, ask(howManyColumns.with("answers", JsonPrimitive("FOUNDATION"))))
        assertRejected(
            ToolRejection.INVALID_VALUE,
            ask(storeys, storeys.with("text", JsonPrimitive("And how many floors?"))),
        )

        // Already declared: the model is told what the owner said, and the question never reaches the owner.
        val declared = assessment.copy(profile = assessment.profile.copy(storeys = 2, roofShape = RoofShape.SLOPED))
        val execution = toolbox.execute(ask(storeys), declared, TurnScope.PlanInterpretation)
        val detail = assertIs<ToolOutcome.Rejected>(execution.outcome).detail
        assertTrue("STOREYS" in detail && "already declared (2)" in detail, detail)
        assertEquals(declared, execution.assessment)
        assertRejected(ToolRejection.INVALID_VALUE, ask(roofShape), on = declared)
        // A question that settles nothing is still taken.
        assertIs<ToolOutcome.Accepted>(
            toolbox.execute(ask(howManyColumns), declared, TurnScope.PlanInterpretation).outcome,
        )
    }

    @Test
    fun theModelIsToldWhichFactsAreKnownSoThatItDoesNotAskThemAgain() =
        runTest {
            val agent = ScriptedVisionAgent.proposingPlan(proposal)
            val halfKnown = assessment.copy(profile = assessment.profile.copy(storeys = 3))

            assistant(agent).interpretPlan(halfKnown)

            val request = agent.planRequests.first()
            assertEquals(mapOf(PlanQuestionSubject.STOREYS to "3"), request.profileKnows)
            val note = planRoundNote(request)
            assertTrue("STOREYS: the owner already declared 3, do not ask" in note, note)
            assertTrue("ROOF_SHAPE: not known, worth asking with \"answers\"" in note, note)
            assertTrue("answers STOREYS" in AgentInstructions.PLAN_INTERPRETATION)
        }

    private val alike =
        ScriptedVisionAgent
            .planQuestion("Do the other floors have the same walls as this one?", PlanQuestionKind.YES_NO)
            .with("answers", JsonPrimitive("STOREYS_ALIKE"))

    @Test
    fun whetherTheOtherStoreysAreAlikeIsAYesOrNoAskedOnlyOfABuildingWithMoreThanOne() =
        runTest {
            // Storeys not known, or more than one: it can be asked, and it is a plain yes or no.
            val execution = toolbox.execute(ask(alike), assessment, TurnScope.PlanInterpretation)
            val question = assertNotNull(execution.assessment.planInterview).pending.single()
            assertEquals(PlanQuestionSubject.STOREYS_ALIKE, question.answers)
            assertEquals(PlanQuestionKind.YES_NO, question.kind)
            assertTrue(question.choices.isEmpty())
            val two = assessment.copy(profile = assessment.profile.copy(storeys = 2))
            assertIs<ToolOutcome.Accepted>(toolbox.execute(ask(alike), two, TurnScope.PlanInterpretation).outcome)

            // Wrong kind, one storey, already declared: refused, each with its reason.
            assertRejected(ToolRejection.INVALID_VALUE, ask(alike.with("kind", JsonPrimitive("COUNT"))))
            val single = assessment.copy(profile = assessment.profile.copy(storeys = 1))
            val told =
                assertIs<ToolOutcome.Rejected>(
                    toolbox.execute(ask(alike), single, TurnScope.PlanInterpretation).outcome,
                )
            assertTrue("declared one storey" in told.detail, told.detail)
            val declared = two.copy(profile = two.profile.copy(storeysAlike = Answer.NO))
            val again =
                assertIs<ToolOutcome.Rejected>(
                    toolbox.execute(ask(alike), declared, TurnScope.PlanInterpretation).outcome,
                )
            assertTrue("STOREYS_ALIKE" in again.detail && "already declared (NO)" in again.detail, again.detail)

            // The model is told all of it before it asks.
            val agent = ScriptedVisionAgent.proposingPlan(proposal)
            assistant(agent).interpretPlan(declared)
            assertEquals("NO", agent.planRequests.first().profileKnows[PlanQuestionSubject.STOREYS_ALIKE])
            assertTrue(
                "STOREYS_ALIKE: the owner already declared NO, do not ask" in planRoundNote(agent.planRequests.first()),
            )
            val lone = ScriptedVisionAgent.proposingPlan(proposal)
            assistant(lone).interpretPlan(single)
            val note = planRoundNote(lone.planRequests.first())
            assertTrue("STOREYS_ALIKE: does not apply, the owner declared one storey, do not ask" in note, note)
            assertTrue("answers STOREYS_ALIKE" in AgentInstructions.PLAN_INTERPRETATION)
        }

    // endregion

    @Test
    fun aRoundAskedInSpanishKeepsEveryValueTheAppComparesAndTheOwnersWordsAsTheyWereWritten() {
        fun spanish(
            text: String,
            kind: PlanQuestionKind,
            choices: List<String> = emptyList(),
            answers: String? = null,
        ): JsonObject {
            val question = ScriptedVisionAgent.planQuestion(text, kind, choices = choices)
            return if (answers == null) question else question.with("answers", JsonPrimitive(answers))
        }
        val round =
            ask(
                spanish("¿Cuántos pisos tiene la casa?", PlanQuestionKind.COUNT, answers = "STOREYS"),
                // A model writing in Spanish lists the roof's choices in Spanish too.
                spanish(
                    "¿El techo es plano o inclinado?",
                    PlanQuestionKind.CHOICE,
                    listOf("Plano", "Inclinado"),
                    "ROOF_SHAPE",
                ),
                spanish(
                    "¿Los otros pisos tienen los mismos muros?",
                    PlanQuestionKind.YES_NO,
                    answers = "STOREYS_ALIKE",
                ),
                spanish(
                    "¿Qué son los rectángulos pequeños sobre los muros?",
                    PlanQuestionKind.CHOICE,
                    listOf("Ventanas", "Puertas", "Columnas"),
                ),
            )

        val execution = toolbox.execute(round, assessment, TurnScope.PlanInterpretation)
        assertIs<ToolOutcome.Accepted>(execution.outcome)
        val asked = assertNotNull(execution.assessment.planInterview)
        val (storeysAsked, roofAsked, alikeAsked, marksAsked) = asked.pending

        // The question is the model's Spanish; what the app compares is not in any language.
        assertEquals("¿El techo es plano o inclinado?", roofAsked.text)
        assertEquals(PlanQuestionSubject.ROOF_SHAPE_CHOICES, roofAsked.choices)
        assertEquals(listOf("Ventanas", "Puertas", "Columnas"), marksAsked.choices)
        // A translated name of a kind or of a fact is refused, not guessed at.
        assertRejected(
            ToolRejection.INVALID_VALUE,
            ask(
                JsonObject(round.questionAt(0) + ("kind" to JsonPrimitive("CANTIDAD"))),
            ),
        )
        assertRejected(
            ToolRejection.INVALID_VALUE,
            ask(
                JsonObject(round.questionAt(1) + ("answers" to JsonPrimitive("TECHO"))),
            ),
        )

        val answered =
            assertNotNull(
                asked
                    .answering(storeysAsked.id, "2")
                    ?.answering(roofAsked.id, RoofShape.SLOPED.name)
                    ?.answering(alikeAsked.id, PlanAnswer.YES)
                    ?.answering(marksAsked.id, "Ventanas"),
            )
        // The Spanish label of the roof is not an answer: only the stored name is.
        assertNull(asked.answering(roofAsked.id, "Inclinado"))

        val settled = assessment.profile.withPlanAnswers(answered)
        assertEquals(2, settled.profile.storeys)
        assertEquals(RoofShape.SLOPED, settled.profile.roofShape)
        assertEquals(Answer.YES, settled.profile.storeysAlike)
        assertTrue(settled.conflicts.isEmpty())

        // Later, with the app in English: what the app stored by name is said in English; what the
        // model asked and what the owner chose from its list stay as they were written.
        val plan =
            assertNotNull(confirmedPlanOf(drawing, proposal, PlanProposer.AI_INFERENCE, answered.matchedTo(proposal)))
        val confirmed = assessment.copy(confirmedPlan = plan)
        val english = assertNotNull(planDeclarationsFor(confirmed, Language.ENGLISH))
        assertEquals(listOf("2", "Sloped", "Yes", "Ventanas"), english.exchanges.map { it.answer })
        assertEquals("¿Cuántos pisos tiene la casa?", english.exchanges.first().question)
        val inSpanish = assertNotNull(planDeclarationsFor(confirmed, Language.SPANISH))
        assertEquals(listOf("2", "Inclinado", "Sí", "Ventanas"), inSpanish.exchanges.map { it.answer })
    }

    private fun ToolCall.questionAt(index: Int): JsonObject =
        arguments.getValue("questions").jsonArray[index].jsonObject
}
