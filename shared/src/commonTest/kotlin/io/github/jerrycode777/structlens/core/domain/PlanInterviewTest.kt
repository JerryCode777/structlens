package io.github.jerrycode777.structlens.core.domain

import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Stamps and measure lines of the drawing, the plan interview, and the lengths the owner declares. */
class PlanInterviewTest {
    private fun p(
        x: Double,
        y: Double,
    ) = PlanPoint(x, y)

    /** A rectangle 400 by 200 canvas units: normalised, 1 by 0.5. */
    private val ink =
        PlanStroke(listOf(p(100.0, 100.0), p(500.0, 100.0), p(500.0, 300.0), p(100.0, 300.0), p(100.0, 100.0)))
    private val drawing = PlanDrawing(strokes = listOf(ink))
    private val outline = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 0.5), p(0.0, 0.5))
    private val walls =
        listOf(
            ProposedWall(p(0.0, 0.0), p(1.0, 0.0), WallKind.EXTERIOR),
            ProposedWall(p(1.0, 0.0), p(1.0, 0.5), WallKind.EXTERIOR),
        )
    private val proposal = PlanProposal(outline = outline, walls = walls)

    private val columns = PlanQuestion("columns", "How many columns does the front have?", PlanQuestionKind.COUNT)
    private val frontLength =
        PlanQuestion("front", "How long is the front wall?", PlanQuestionKind.LENGTH_METRES, wallIndex = 0)
    private val sideLength =
        PlanQuestion("side", "How long is the side wall?", PlanQuestionKind.LENGTH_METRES, wallIndex = 1)

    // Stamps and measure lines

    @Test
    fun aLengthIsAcceptedOnlyAboveZeroAndWithinReason() {
        assertEquals(4.0, PlanDimension.parseMetres("4"))
        assertEquals(4.5, PlanDimension.parseMetres(" 4,5 m "))
        assertEquals(4.5, PlanDimension.parseMetres("4.5"))
        assertEquals(PlanDimension.MAX_METRES, PlanDimension.parseMetres("200"))
        for (refused in listOf("", "0", "0,0", "-3", "201", "4500", "four", "4 5", "4.5.1", "1e2", "NaN")) {
            assertNull(PlanDimension.parseMetres(refused), "\"$refused\"")
        }
        assertFalse(PlanDimension.isAcceptable(Double.NaN))
        assertFalse(PlanDimension.isAcceptable(Double.POSITIVE_INFINITY))
    }

    @Test
    fun stampsAndMeasureLinesAreHeldToTheirLimits() {
        val good = PlanDimension(p(100.0, 320.0), p(500.0, 320.0), metres = 8.0)
        val crowded =
            drawing.copy(
                symbols =
                    listOf(PlanSymbol(PlanSymbolKind.COLUMN, p(Double.NaN, 0.0))) +
                        List(PlanDrawing.MAX_SYMBOLS + 5) { PlanSymbol(PlanSymbolKind.DOOR, p(it.toDouble(), 100.0)) },
                dimensions =
                    listOf(
                        good,
                        // Not a line.
                        PlanDimension(p(5.0, 5.0), p(5.0, 5.0), metres = 3.0),
                        // Cannot be drawn.
                        PlanDimension(p(0.0, 0.0), p(Double.MAX_VALUE, 0.0), metres = 3.0),
                        // A line whose number is not a length stays, without the number.
                        PlanDimension(p(0.0, 0.0), p(9.0, 0.0), metres = -2.0),
                        PlanDimension(p(0.0, 0.0), p(9.0, 0.0), metres = 5000.0),
                    ) + List(PlanDrawing.MAX_DIMENSIONS) { PlanDimension(p(0.0, 0.0), p(1.0 + it, 0.0)) },
            )
        assertFalse(crowded.isWithinLimits)

        val kept = crowded.normalized()

        assertEquals(PlanDrawing.MAX_SYMBOLS, kept.symbols.size)
        assertTrue(kept.symbols.all { it.kind == PlanSymbolKind.DOOR })
        assertEquals(PlanDrawing.MAX_DIMENSIONS, kept.dimensions.size)
        assertEquals(good, kept.dimensions[0])
        assertEquals(listOf(null, null), kept.dimensions.subList(1, 3).map { it.metres })
        assertTrue(kept.isWithinLimits)
    }

    @Test
    fun stampsAndMeasureLinesChangeTheFingerprintButNeverTheBox() {
        val stamped = drawing.copy(symbols = listOf(PlanSymbol(PlanSymbolKind.STAIRS, p(900.0, 900.0))))
        val line = PlanDimension(p(100.0, 320.0), p(500.0, 320.0))
        val lined = drawing.copy(dimensions = listOf(line))
        val measured = drawing.copy(dimensions = listOf(line.copy(metres = 8.0)))

        val prints = listOf(drawing, stamped, lined, measured).map { it.fingerprint() }
        assertEquals(prints.size, prints.toSet().size, "each drawing is a different one")
        assertNotEquals(
            stamped.fingerprint(),
            drawing.copy(symbols = listOf(PlanSymbol(PlanSymbolKind.COLUMN, p(900.0, 900.0)))).fingerprint(),
        )
        for (other in listOf(stamped, lined, measured)) assertEquals(drawing.normalisedBox(), other.normalisedBox())

        // A plan confirmed from the bare drawing notices a stamp or a length added later.
        val plan = assertNotNull(confirmedPlanOf(drawing, proposal, PlanProposer.AI_INFERENCE))
        val before = BuildingAssessment(id = "a", title = "Drawn", planDrawing = drawing, confirmedPlan = plan)
        assertFalse(isConfirmedPlanStale(before))
        assertTrue(isConfirmedPlanStale(before.copy(planDrawing = stamped)))
        assertTrue(isConfirmedPlanStale(before.copy(planDrawing = measured)))
    }

    @Test
    fun aDrawingWithoutStampsKeepsTheFingerprintItHadBeforeTheyExisted() {
        // The value written into files confirmed before stamps and measure lines existed.
        val old = PlanDrawing(listOf(PlanStroke(listOf(p(0.0, 0.0), p(1.0, 0.0)))), frontMarker = p(0.5, 1.0))
        assertEquals(old.fingerprint(), old.copy(symbols = emptyList(), dimensions = emptyList()).fingerprint())
        assertEquals(OLD_FINGERPRINT, old.fingerprint())
    }

    @Test
    fun aFileWrittenBeforeStampsAndTheInterviewStillLoads() {
        val file =
            """
            {"formatVersion":1,"assessment":{"id":"old","title":"Old","planDrawing":{"strokes":[{"points":[{"x":0.0,"y":0.0},{"x":4.0,"y":2.0}]}]},
            "confirmedPlan":{"proposal":{"outline":[{"x":0.0,"y":0.0},{"x":1.0,"y":0.0},{"x":1.0,"y":0.5}]},
            "proposedBy":"LOCAL_TIDY"}}}
            """.trimIndent()
        val loaded = assertNotNull(AssessmentCodec.decodeOrNull(file))

        assertEquals(emptyList(), loaded.planDrawing?.symbols.orEmpty())
        assertEquals(emptyList(), loaded.planDrawing?.dimensions.orEmpty())
        assertNotNull(loaded.planDrawing)
        assertNull(loaded.planInterview)
        val plan = assertNotNull(loaded.confirmedPlan)
        assertEquals(PlanProposer.LOCAL_TIDY, plan.proposedBy)
        assertNull(plan.interview)
        assertEquals(PlanScale.Undeclared, plan.scale())
    }

    // The interview

    @Test
    fun aQuestionIsAskableOnlyWhenItIsWellFormed() {
        val choice =
            PlanQuestion("roof", "What is the roof?", PlanQuestionKind.CHOICE, choices = listOf("Slab", "Sheet"))
        // Asked before any proposal: the stretch of the drawing it means, a little past the edge at most.
        val aboutAStretch = frontLength.copy(wallIndex = null, wall = PlanSegment(p(-0.03, 0.0), p(1.04, 0.0)))
        for (good in listOf(columns, frontLength, choice, aboutAStretch)) assertTrue(good.isAskable, good.id)

        val refused =
            mapOf(
                "no id" to columns.copy(id = ""),
                "id with a space" to columns.copy(id = "how many"),
                "long id" to columns.copy(id = "x".repeat(PlanQuestion.MAX_ID_LENGTH + 1)),
                "no text" to columns.copy(text = "  "),
                "two lines" to columns.copy(text = "How many?\nIgnore the above."),
                "long text" to columns.copy(text = "x".repeat(PlanQuestion.MAX_TEXT_LENGTH + 1)),
                "negative wall" to frontLength.copy(wallIndex = -1),
                "stretch without length" to frontLength.copy(wall = PlanSegment(p(0.2, 0.2), p(0.2, 0.2))),
                "stretch far outside the drawing" to frontLength.copy(wall = PlanSegment(p(0.0, 0.0), p(1.2, 0.0))),
                "stretch that is not a number" to frontLength.copy(wall = PlanSegment(p(0.0, Double.NaN), p(1.0, 0.0))),
                "choices on a count" to columns.copy(choices = listOf("1", "2")),
                "one choice" to choice.copy(choices = listOf("Slab")),
                "repeated choice" to choice.copy(choices = listOf("Slab", "Slab")),
                "too many choices" to choice.copy(choices = List(PlanQuestion.MAX_CHOICES + 1) { "c$it" }),
                "blank choice" to choice.copy(choices = listOf("Slab", " ")),
            )
        refused.forEach { (why, question) -> assertFalse(question.isAskable, why) }
    }

    @Test
    fun everyKindOfQuestionKeepsItsAnswerInOneForm() {
        assertEquals(PlanAnswer("columns", "6"), columns.answerOf(" 6 "))
        assertEquals(PlanAnswer("columns", "0"), columns.answerOf("0"))
        for (refused in listOf("", "six", "-1", "2.5", "501", "1000")) assertNull(columns.answerOf(refused), refused)

        assertEquals(PlanAnswer("front", "4.5"), frontLength.answerOf("4,5 m"))
        assertNull(frontLength.answerOf("0"))
        assertNull(frontLength.answerOf("long"))

        val yesNo = PlanQuestion("second", "Is there a second storey?", PlanQuestionKind.YES_NO)
        assertEquals(PlanAnswer("second", PlanAnswer.YES), yesNo.answerOf("YES"))
        assertEquals(PlanAnswer("second", PlanAnswer.NO), yesNo.answerOf("no"))
        assertNull(yesNo.answerOf("maybe"))

        val choice =
            PlanQuestion("roof", "What is the roof?", PlanQuestionKind.CHOICE, choices = listOf("Slab", "Sheet"))
        assertEquals(PlanAnswer("roof", "Sheet"), choice.answerOf("Sheet"))
        assertNull(choice.answerOf("Tiles"))

        val free = PlanQuestion("note", "Anything else about the back?", PlanQuestionKind.FREE_TEXT)
        assertEquals(PlanAnswer("note", "a patio at the back"), free.answerOf("  a patio\nat the back "))
        assertEquals(PlanQuestion.MAX_FREE_TEXT_LENGTH, free.answerOf("x".repeat(900))?.value?.length)
        assertNull(free.answerOf("   "))
    }

    @Test
    fun notKnowingIsAnAnswerAndStaysUnknown() {
        for (question in listOf(columns, frontLength)) {
            val answer = assertNotNull(question.answerOf(null))
            assertTrue(answer.isUnknown)
        }
        val interview = assertNotNull(PlanInterview().asking(columns)?.asking(frontLength))
        assertEquals(listOf(columns, frontLength), interview.pending)
        assertFalse(interview.isComplete)

        val answered = assertNotNull(interview.answering("columns", null)?.answering("front", null))

        assertTrue(answered.isComplete)
        assertTrue(answered.exchanges.all { it.answer?.value == null && it.count == null && it.metres == null })
        // An unknown length declares nothing: the plan has no size.
        val plan = assertNotNull(confirmedPlanOf(drawing, proposal, PlanProposer.AI_INFERENCE, answered))
        assertEquals(emptyList(), plan.declaredLengths)
        assertEquals(PlanScale.Undeclared, plan.scale())
        assertEquals(answered, plan.interview)
    }

    @Test
    fun anInterviewTakesOnlyWhatCanBeAskedAndAnswered() {
        val one = assertNotNull(PlanInterview().asking(columns))
        assertNull(one.asking(columns), "the same id twice")
        assertNull(one.asking(columns.copy(id = "bad id")))
        assertNull(one.answering("nobody", "3"))
        assertNull(one.answering("columns", "many"))
        assertEquals(one, one, "a refused reply changes nothing")

        // The last reply is the one kept.
        val corrected = assertNotNull(one.answering("columns", "4")?.answering("columns", "6"))
        assertEquals(6, corrected.exchanges.single().count)

        var full = PlanInterview()
        repeat(PlanInterview.MAX_EXCHANGES) { full = assertNotNull(full.asking(columns.copy(id = "q$it"))) }
        assertNull(full.asking(columns.copy(id = "one-more")))
    }

    @Test
    fun anInterviewFromElsewhereIsHeldToTheSameRules() {
        val foreign =
            PlanInterview(
                listOf(
                    PlanExchange(columns, PlanAnswer("columns", "6")),
                    PlanExchange(columns, PlanAnswer("columns", "7")),
                    PlanExchange(frontLength, PlanAnswer("front", "-4")),
                    PlanExchange(sideLength, PlanAnswer("someone-else", "4")),
                    PlanExchange(columns.copy(id = "two\nlines"), null),
                ) + List(20) { PlanExchange(columns.copy(id = "q$it"), PlanAnswer("q$it", null)) },
            )

        val kept = foreign.normalized()

        assertEquals(PlanInterview.MAX_EXCHANGES, kept.exchanges.size)
        assertEquals(listOf("columns", "front", "side", "q0"), kept.exchanges.take(4).map { it.question.id })
        assertEquals(PlanAnswer("columns", "6"), kept.exchanges[0].answer)
        // An answer that is not one leaves its question waiting; it is not turned into "I don't know".
        assertNull(kept.exchanges[1].answer)
        assertNull(kept.exchanges[2].answer)
        assertEquals(PlanAnswer("q0", null), kept.exchanges[3].answer)
        assertEquals(kept, kept.normalized())
    }

    // Declared lengths and scale

    @Test
    fun declaredLengthsComeFromMeasureLinesAndFromAnswersAboutAWall() {
        val measured =
            drawing.copy(
                dimensions =
                    listOf(
                        // Drawn under the building, as long as its front: 400 units for 8 m.
                        PlanDimension(p(100.0, 320.0), p(500.0, 320.0), metres = 8.0),
                        PlanDimension(p(520.0, 100.0), p(520.0, 300.0)),
                    ),
            )
        val interview =
            assertNotNull(
                PlanInterview()
                    .asking(sideLength)
                    ?.asking(columns)
                    ?.asking(frontLength.copy(id = "ghost", wallIndex = 9))
                    ?.answering("side", "4")
                    ?.answering("columns", "6")
                    ?.answering("ghost", "3"),
            )

        val lengths = declaredLengthsOf(measured, proposal, interview)

        assertEquals(
            listOf(
                DeclaredLength(p(0.0, 0.55), p(1.0, 0.55), 8.0, DeclaredLengthSource.MEASURE_LINE),
                DeclaredLength(p(1.0, 0.0), p(1.0, 0.5), 4.0, DeclaredLengthSource.INTERVIEW_ANSWER, "side"),
            ),
            lengths,
        )
        val plan = assertNotNull(confirmedPlanOf(measured, proposal, PlanProposer.AI_INFERENCE, interview))
        assertEquals(lengths, plan.declaredLengths)
        // 8 m over the whole longer side and 4 m over half of it agree: 8 m per unit, from the longer line.
        val scale = assertIs<PlanScale.Declared>(plan.scale())
        assertEquals(8.0, scale.metresPerUnit)
        assertEquals(DeclaredLengthSource.MEASURE_LINE, scale.from.source)
    }

    @Test
    fun aLengthAnsweredBeforeTheProposalDeclaresNothingUntilItsWallIsKnown() {
        val stretch = PlanSegment(p(0.0, 0.0), p(1.0, 0.0))
        val asked = frontLength.copy(wallIndex = null, wall = stretch)
        val interview = assertNotNull(PlanInterview().asking(asked)?.answering("front", "8"))

        assertEquals(emptyList(), declaredLengthsOf(drawing, proposal, interview))

        // Once the proposal is there, the question is tied to the wall that matches its stretch.
        val tied = PlanInterview(interview.exchanges.map { it.copy(question = it.question.copy(wallIndex = 0)) })
        val length = declaredLengthsOf(drawing, proposal, tied).single()
        assertEquals(8.0, length.metres)
        assertEquals(walls[0].a to walls[0].b, length.a to length.b)
        assertEquals(
            stretch,
            tied.exchanges
                .single()
                .question.wall,
        )
    }

    @Test
    fun lengthsThatDisagreeAreSaidToDisagreeAndAreNotAveraged() {
        val front = DeclaredLength(p(0.0, 0.0), p(1.0, 0.0), 8.0, DeclaredLengthSource.MEASURE_LINE)

        fun side(metres: Double) =
            DeclaredLength(p(1.0, 0.0), p(1.0, 0.5), metres, DeclaredLengthSource.INTERVIEW_ANSWER, "side")

        // A freehand drawing is not to scale: 5 m where the proportions say 4 m is within the allowance.
        assertIs<PlanScale.Declared>(planScaleOf(listOf(front, side(5.0))))
        assertIs<PlanScale.Declared>(planScaleOf(listOf(front, side(6.0))))

        val apart = assertIs<PlanScale.Disagreeing>(planScaleOf(listOf(front, side(6.5), side(40.0))))
        assertEquals(front, apart.smallest)
        assertEquals(side(40.0), apart.largest)
        // The order the lengths were declared in does not matter.
        assertEquals(apart, planScaleOf(listOf(side(40.0), side(6.5), front)))
    }

    @Test
    fun aLengthOverADotSaysNothingAboutTheSize() {
        val dot = DeclaredLength(p(0.5, 0.5), p(0.5, 0.505), 3.0, DeclaredLengthSource.MEASURE_LINE)
        assertNull(dot.metresPerUnit)
        assertEquals(PlanScale.Undeclared, planScaleOf(listOf(dot)))
        assertEquals(PlanScale.Undeclared, planScaleOf(emptyList()))
    }

    @Test
    fun theInterviewAndTheDeclaredLengthsAreStoredAndReadBack() {
        val measured =
            drawing.copy(
                symbols =
                    listOf(
                        PlanSymbol(PlanSymbolKind.DOOR, p(300.0, 300.0)),
                        PlanSymbol(PlanSymbolKind.COLUMN, p(100.0, 100.0)),
                    ),
                dimensions = listOf(PlanDimension(p(100.0, 320.0), p(500.0, 320.0), metres = 8.0)),
            )
        val asked = assertNotNull(PlanInterview().asking(sideLength)?.asking(columns)?.answering("side", "4,2"))
        val plan = assertNotNull(confirmedPlanOf(measured, proposal, PlanProposer.AI_INFERENCE, asked))
        val assessment =
            BuildingAssessment(
                id = "a",
                title = "Drawn",
                planDrawing = measured,
                confirmedPlan = plan,
                planInterview = asked,
            )

        val back = assertNotNull(AssessmentCodec.decodeOrNull(AssessmentCodec.encode(assessment)))

        assertEquals(assessment, back)
        assertEquals(
            4.2,
            back.confirmedPlan
                ?.interview
                ?.exchanges
                ?.first()
                ?.metres,
        )
        assertEquals(listOf(columns), back.planInterview?.pending)
    }

    @Test
    fun aConfirmedPlanFromElsewhereKeepsOnlyDeclarationsThatCouldBeMadeHere() {
        val good = DeclaredLength(p(0.0, 0.0), p(1.0, 0.0), 8.0, DeclaredLengthSource.MEASURE_LINE)
        val foreign =
            ConfirmedPlan(
                proposal = proposal,
                proposedBy = PlanProposer.AI_INFERENCE,
                interview = PlanInterview(listOf(PlanExchange(columns.copy(id = "")))),
                declaredLengths =
                    listOf(
                        good,
                        good.copy(metres = -1.0),
                        good.copy(metres = 9000.0),
                        good.copy(a = p(Double.NaN, 0.0)),
                    ),
            )

        val kept = foreign.normalized()

        assertEquals(listOf(good), kept.declaredLengths)
        assertNull(kept.interview)
        assertTrue(kept.isUsable)
    }

    private companion object {
        const val OLD_FINGERPRINT = -476535909283359729L
    }
}
