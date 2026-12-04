package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.agent.openrouter.planRoundNote
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.DoubleLineMeaning
import io.github.jerrycode777.structlens.core.domain.MemberKind
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanQuestionSubject
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.PlanStrokeTool
import io.github.jerrycode777.structlens.core.domain.ProposedBeam
import io.github.jerrycode777.structlens.core.domain.ProposedWall
import io.github.jerrycode777.structlens.core.domain.StructuralSystem
import io.github.jerrycode777.structlens.core.domain.WallKind
import io.github.jerrycode777.structlens.core.domain.withPlanAnswers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * What a model reading a sketch does about the structure: it asks what pairs of lines drawn side by
 * side are and what holds the building up, proposes beams, and never asks or states a size.
 */
class PlanStructureAgentTest {
    private fun p(
        x: Double,
        y: Double,
    ) = PlanPoint(x, y)

    private val square = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 1.0), p(0.0, 1.0))
    private val walls = (square + square.first()).zipWithNext { a, b -> ProposedWall(a, b, WallKind.EXTERIOR) }
    private val corners = square
    private val frame =
        PlanProposal(
            outline = square,
            walls = walls.take(2),
            columns = corners,
            beams = listOf(ProposedBeam(p(0.0, 1.0), p(1.0, 1.0)), ProposedBeam(p(0.0, 0.0), p(1.0, 0.0))),
        )

    /**
     * The owner's way of drawing: a square house whose every side is two lines side by side, with a
     * small box at each corner for a column.
     */
    private val sketch =
        PlanDrawing(
            strokes =
                listOf(
                    PlanStroke(listOf(p(100.0, 100.0), p(500.0, 100.0)), PlanStrokeTool.LINE),
                    PlanStroke(listOf(p(100.0, 112.0), p(500.0, 112.0)), PlanStrokeTool.LINE),
                    PlanStroke(listOf(p(500.0, 100.0), p(500.0, 500.0)), PlanStrokeTool.LINE),
                    PlanStroke(listOf(p(488.0, 100.0), p(488.0, 500.0)), PlanStrokeTool.LINE),
                    PlanStroke(listOf(p(500.0, 500.0), p(100.0, 500.0)), PlanStrokeTool.LINE),
                    PlanStroke(listOf(p(100.0, 500.0), p(100.0, 100.0)), PlanStrokeTool.LINE),
                    PlanStroke(listOf(p(92.0, 92.0), p(112.0, 112.0)), PlanStrokeTool.RECT),
                ),
        )
    private val assessment = BuildingAssessment(id = "a", title = "Home", planDrawing = sketch)
    private val toolbox = InspectionToolbox()

    private fun assistant(agent: VisionAgent) = InspectionAssistant(agent, toolbox, loadPhoto = { null })

    private fun question(
        text: String,
        subject: String,
        choices: List<String> = emptyList(),
    ) = JsonObject(
        ScriptedVisionAgent.planQuestion(text, PlanQuestionKind.CHOICE, choices = choices) +
            ("answers" to JsonPrimitive(subject)),
    )

    private val whatAreTheDoubleLines = question("What are the double lines between the boxes?", "DOUBLE_LINES")
    private val whatHoldsItUp = question("What holds the house up?", "STRUCTURAL_SYSTEM")

    private fun ask(vararg questions: JsonObject) =
        ToolCall(
            "ask",
            InspectionToolbox.ASK_ABOUT_PLAN,
            JsonObject(mapOf("questions" to JsonArray(questions.toList()))),
        )

    @Test
    fun pairsOfLinesSideBySideAreFoundAndTheBoxOfAColumnOrARoomIsNot() {
        fun line(
            x1: Double,
            y1: Double,
            x2: Double,
            y2: Double,
        ) = listOf(p(x1, y1), p(x2, y2))
        // Two lines a little apart along most of their length, drawn in opposite directions.
        val pair = doubleLinesOf(listOf(line(0.1, 0.2, 0.9, 0.2), line(0.88, 0.23, 0.12, 0.23)))
        val middle = pair.single()
        assertEquals(0.215, middle.a.y, 0.001)
        assertEquals(0.215, middle.b.y, 0.001)
        assertTrue(minOf(middle.a.x, middle.b.x) in 0.11..0.13 && maxOf(middle.a.x, middle.b.x) in 0.87..0.89)

        // The two walls of a room, a line gone over twice, two lines that cross, and the small box
        // of a column are not pairs.
        assertTrue(doubleLinesOf(listOf(line(0.1, 0.2, 0.9, 0.2), line(0.1, 0.5, 0.9, 0.5))).isEmpty())
        assertTrue(doubleLinesOf(listOf(line(0.1, 0.2, 0.9, 0.2), line(0.1, 0.201, 0.9, 0.201))).isEmpty())
        assertTrue(doubleLinesOf(listOf(line(0.1, 0.2, 0.9, 0.2), line(0.5, 0.0, 0.52, 0.9))).isEmpty())
        val box = listOf(p(0.1, 0.1), p(0.14, 0.1), p(0.14, 0.14), p(0.1, 0.14), p(0.1, 0.1))
        assertTrue(doubleLinesOf(listOf(box)).isEmpty())
        // Each line belongs to one pair at most: three in a row are one pair and a line.
        val three = listOf(line(0.1, 0.2, 0.9, 0.2), line(0.1, 0.23, 0.9, 0.23), line(0.1, 0.26, 0.9, 0.26))
        assertEquals(1, doubleLinesOf(three).size)
    }

    @Test
    fun theBriefPointsOutThePairsAsAHintAndSaysNothingWhenThereAreNone() {
        val brief = assertNotNull(sketch.briefForModel())
        val hint = brief.getValue("double_lines").jsonObject
        assertEquals(2, hint.getValue("pairs").jsonArray.size, "The top and the right side are drawn double")
        val note = hint.getValue("note").toString()
        assertTrue("may miss some or be wrong" in note && "DOUBLE_LINES" in note, note)

        val single = PlanDrawing(strokes = sketch.strokes.filterIndexed { index, _ -> index !in setOf(1, 3) })
        assertFalse("double_lines" in assertNotNull(single.briefForModel()))
    }

    @Test
    fun theInstructionsMakeTheModelAskAboutRepeatedMarksAndNeverAboutSizes() {
        val plan = AgentInstructions.PLAN_INTERPRETATION
        assertTrue("A mark that repeats across the drawing" in plan)
        assertTrue("answers DOUBLE_LINES" in plan && "answers STRUCTURAL_SYSTEM" in plan)
        assertTrue("Ask first what changes the shape of the plan" in plan)
        assertTrue("Never ask how big or how thick a column, a beam or a wall is" in plan)
        assertTrue("A pair is never two walls" in plan)
        val described =
            toolbox.planDefinitions
                .single { it.name == InspectionToolbox.ASK_ABOUT_PLAN }
                .parameters
                .toString()
        assertTrue("STRUCTURAL_SYSTEM (kind CHOICE" in described && "DOUBLE_LINES (kind CHOICE" in described)
    }

    @Test
    fun theTwoQuestionsAreAskedWithTheAppsChoicesWhateverTheModelLists() {
        val listed = question("¿Qué son las líneas dobles?", "DOUBLE_LINES", listOf("Muros", "Vigas"))
        val execution = toolbox.execute(ask(listed, whatHoldsItUp), assessment, TurnScope.PlanInterpretation)

        assertIs<ToolOutcome.Accepted>(execution.outcome)
        val (lines, system) = assertNotNull(execution.assessment.planInterview).pending
        assertEquals(PlanQuestionSubject.DOUBLE_LINE_CHOICES, lines.choices)
        assertEquals(PlanQuestionSubject.STRUCTURAL_SYSTEM_CHOICES, system.choices)
        assertEquals("¿Qué son las líneas dobles?", lines.text)

        // Neither is asked twice, and what holds the building up is not asked once it is declared.
        val again = toolbox.execute(ask(whatAreTheDoubleLines), execution.assessment, TurnScope.PlanInterpretation)
        assertIs<ToolOutcome.Rejected>(again.outcome)
        val declared =
            assessment.copy(profile = assessment.profile.copy(structuralSystem = StructuralSystem.BEARING_WALLS))
        val known =
            assertIs<ToolOutcome.Rejected>(
                toolbox.execute(ask(whatHoldsItUp), declared, TurnScope.PlanInterpretation).outcome,
            )
        assertTrue("already declared (BEARING_WALLS)" in known.detail, known.detail)
        // The wrong kind for either is refused.
        val asCount = JsonObject(whatAreTheDoubleLines + ("kind" to JsonPrimitive("COUNT")))
        assertIs<ToolOutcome.Rejected>(toolbox.execute(ask(asCount), assessment, TurnScope.PlanInterpretation).outcome)
    }

    @Test
    fun eachRoundIsToldWhatTheOwnerSaidTheDoubleLinesAreAndWhatThatMeansForThePlan() {
        fun note(
            interview: PlanInterview = PlanInterview(),
            questionsLeft: Int = 4,
        ) = planRoundNote(
            PlanInterpretationRequest(
                JsonObject(emptyMap()),
                null,
                emptyList(),
                interview = interview,
                questionsLeft = questionsLeft,
            ),
        )
        val asked =
            assertNotNull(
                toolbox
                    .execute(ask(whatAreTheDoubleLines, whatHoldsItUp), assessment, TurnScope.PlanInterpretation)
                    .assessment.planInterview,
            )
        val (lines, system) = asked.pending

        assertTrue("DOUBLE_LINES: not asked. Ask it once with \"answers\" if the drawing has pairs" in note())
        assertTrue("DOUBLE_LINES: not asked. A pair is the wall it looks like" in note(questionsLeft = 0))
        assertTrue("STRUCTURAL_SYSTEM: not known, worth asking" in note())

        val beams = assertNotNull(asked.answering(lines.id, DoubleLineMeaning.BEAM.name)?.answering(system.id, null))
        assertEquals(DoubleLineMeaning.BEAM, beams.doubleLines)
        assertTrue(
            "are BEAM. Each pair is one item of beams along the line between the two, and no wall" in note(beams),
        )
        // Asked and not known is not asked again: it is no longer "worth asking".
        assertTrue("STRUCTURAL_SYSTEM: already asked, see the answer above, do not ask again" in note(beams))

        val both = assertNotNull(asked.answering(lines.id, DoubleLineMeaning.WALL_WITH_BEAM.name))
        assertTrue("one wall and one item of beams with the same ends" in note(both))
        val wallsOnly = assertNotNull(asked.answering(lines.id, DoubleLineMeaning.WALL.name))
        assertTrue("are WALL. Each pair is one wall along the line between the two, and no beam" in note(wallsOnly))
        // "I don't know" stays unknown: no beam is made up from it.
        val unknown = assertNotNull(asked.answering(lines.id, null))
        assertNull(unknown.doubleLines)
        assertTrue("the owner does not know. A pair is the wall it looks like; propose no beam" in note(unknown))
    }

    @Test
    fun beamsAreProposedAsStretchesAndACallWithoutThemProposesNone() {
        fun propose(arguments: JsonObject) =
            toolbox.execute(
                ToolCall("propose", InspectionToolbox.PROPOSE_PLAN_FROM_DRAWING, arguments),
                assessment,
                TurnScope.PlanInterpretation,
            )
        val arguments = ScriptedVisionAgent.planArguments(frame)
        assertEquals(2, arguments.getValue("beams").jsonArray.size)

        val taken = propose(arguments)
        assertIs<ToolOutcome.Accepted>(taken.outcome)
        assertEquals(frame.beams, taken.planProposal?.beams)
        assertEquals(setOf(MemberKind.COLUMN, MemberKind.BEAM, MemberKind.WALL), taken.planProposal?.memberKinds)

        // Older calls carry no beams: that is a plan without any, not a refusal.
        val without = propose(JsonObject(arguments - "beams"))
        assertEquals(emptyList(), assertNotNull(without.planProposal).beams)

        // A beam is a stretch between two points and nothing else: no size, no material.
        fun beam(vararg extra: Pair<String, JsonPrimitive>): JsonObject {
            val first =
                arguments
                    .getValue("beams")
                    .jsonArray
                    .first()
                    .jsonObject
            return JsonObject(arguments + ("beams" to JsonArray(listOf(JsonObject(first + extra)))))
        }
        val sized = assertIs<ToolOutcome.Rejected>(propose(beam("size_cm" to JsonPrimitive("25x40"))).outcome)
        assertEquals(ToolRejection.UNKNOWN_ARGUMENT, sized.reason)
        val notAList =
            assertIs<ToolOutcome.Rejected>(propose(JsonObject(arguments + ("beams" to JsonPrimitive(2)))).outcome)
        assertEquals(ToolRejection.INVALID_VALUE, notAList.reason)
        // One with no length, or leaving the building, is refused with the reason.
        val point = frame.copy(beams = listOf(ProposedBeam(p(0.5, 0.5), p(0.5, 0.5))))
        val noLength = assertIs<ToolOutcome.Rejected>(propose(ScriptedVisionAgent.planArguments(point)).outcome)
        assertTrue("BEAM_WITHOUT_LENGTH" in noLength.detail, noLength.detail)
    }

    @Test
    fun theOwnerSaysTheDoubleLinesAreBeamsAndThePlanThenHasBeamsAndTheDetailsTheSystem() =
        runTest {
            val agent =
                ScriptedVisionAgent.interviewingAboutPlan(
                    listOf(listOf(whatAreTheDoubleLines, whatHoldsItUp)),
                    frame,
                )

            val first = assistant(agent).interpretPlan(assessment)
            val asked = assertNotNull(first.planInterview)
            assertNull(first.planProposal, "Nothing is proposed while a question waits")
            assertTrue("double_lines" in agent.planRequests.first().brief, "The model was shown the pairs")
            val (lines, system) = asked.pending

            val answered =
                assertNotNull(
                    asked
                        .answering(lines.id, DoubleLineMeaning.BEAM.name)
                        ?.answering(system.id, StructuralSystem.COLUMNS_AND_BEAMS.name),
                )
            val second = assistant(agent).interpretPlan(assessment.copy(planInterview = answered))

            val told = planRoundNote(agent.planRequests.last())
            assertTrue("the owner said the pairs of lines side by side are BEAM" in told, told)
            val plan = assertNotNull(second.planProposal)
            assertEquals(2, plan.beams.size)
            // What holds the building up fills the details on confirming; the double lines are no fact of them.
            val settled = assessment.profile.withPlanAnswers(second.planInterview)
            assertEquals(StructuralSystem.COLUMNS_AND_BEAMS, settled.profile.structuralSystem)
            assertEquals(setOf(PlanQuestionSubject.STRUCTURAL_SYSTEM), settled.applied)
        }
}
