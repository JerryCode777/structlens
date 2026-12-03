package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.PlanAnswer
import io.github.jerrycode777.structlens.core.domain.PlanDimension
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.ProposedWall
import io.github.jerrycode777.structlens.core.domain.WallKind
import io.github.jerrycode777.structlens.core.domain.confirmedPlanOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a report says about the plan interview and the declared lengths, and when lengths disagree. */
class PlanDeclarationsTest {
    private fun p(
        x: Double,
        y: Double,
    ) = PlanPoint(x, y)

    private val engine = StructuralRuleEngine()

    /** A rectangle 400 by 200 canvas units: normalised, 1 by 0.5. */
    private val ink =
        PlanStroke(listOf(p(100.0, 100.0), p(500.0, 100.0), p(500.0, 300.0), p(100.0, 300.0), p(100.0, 100.0)))
    private val proposal =
        PlanProposal(
            outline = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 0.5), p(0.0, 0.5)),
            walls =
                listOf(
                    ProposedWall(p(0.0, 0.0), p(1.0, 0.0), WallKind.EXTERIOR),
                    ProposedWall(p(1.0, 0.0), p(1.0, 0.5), WallKind.EXTERIOR),
                ),
        )
    private val asked =
        listOf(
            PlanQuestion("side", "How long is the side wall?", PlanQuestionKind.LENGTH_METRES, wallIndex = 1),
            PlanQuestion("columns", "How many columns are there?", PlanQuestionKind.COUNT),
            PlanQuestion("second", "Is there a second storey?", PlanQuestionKind.YES_NO),
            PlanQuestion("back", "How long is the back wall?", PlanQuestionKind.LENGTH_METRES, wallIndex = 0),
            PlanQuestion("note", "Anything else?", PlanQuestionKind.FREE_TEXT),
        )

    private fun assessment(
        sideMetres: String,
        frontMetres: Double? = 8.0,
    ): BuildingAssessment {
        val drawing =
            PlanDrawing(
                strokes = listOf(ink),
                dimensions = listOf(PlanDimension(p(100.0, 320.0), p(500.0, 320.0), frontMetres)),
            )
        var interview = PlanInterview()
        asked.forEach { interview = assertNotNull(interview.asking(it)) }
        interview =
            assertNotNull(
                interview
                    .answering("side", sideMetres)
                    ?.answering("columns", "6")
                    ?.answering("second", PlanAnswer.YES)
                    ?.answering("back", null),
            )
        val plan = assertNotNull(confirmedPlanOf(drawing, proposal, PlanProposer.AI_INFERENCE, interview))
        return BuildingAssessment(id = "a", title = "Asked", planDrawing = drawing, confirmedPlan = plan)
    }

    @Test
    fun theReportShowsWhatWasAskedWhatWasAnsweredAndTheDeclaredLengths() {
        val english = assertNotNull(planDeclarationsFor(assessment("4,25")))

        assertEquals(asked.map { it.text }, english.exchanges.map { it.question })
        assertEquals(listOf("4.25 m", "6", "Yes", "I don't know", "Not answered"), english.exchanges.map { it.answer })
        // Not knowing and not having replied are both unknown; neither is filled in.
        assertEquals(listOf(false, false, false, true, true), english.exchanges.map { it.isUnknown })
        assertEquals(listOf("8 m", "4.25 m"), english.lengths.map { it.length })
        assertEquals(
            listOf("typed on a measure line of the drawing", "answered for a wall of the plan"),
            english.lengths.map { it.origin },
        )
        assertTrue(
            "AI model" in english.note && "owner declared" in english.note && "nothing was measured" in english.note,
        )
        assertNull(english.disagreement)

        val spanish = assertNotNull(planDeclarationsFor(assessment("4,25"), Language.SPANISH))
        assertEquals(listOf("4,25 m", "6", "Sí", "No lo sé", "Sin responder"), spanish.exchanges.map { it.answer })
        assertEquals(listOf("8 m", "4,25 m"), spanish.lengths.map { it.length })
        assertTrue("modelo de IA" in spanish.note)

        val report = buildAssessmentReport(assessment("4,25"), engine.evaluate(assessment("4,25")))
        assertEquals(english, report.planDeclarations)
    }

    @Test
    fun aPlanWithNoQuestionAndNoLengthHasNoBlockAndNeitherHasAnUnconfirmedOne() {
        val bare =
            assessment("4").let {
                it.copy(confirmedPlan = it.confirmedPlan?.copy(interview = null, declaredLengths = emptyList()))
            }
        assertNull(planDeclarationsFor(bare))
        assertNull(planDeclarationsFor(BuildingAssessment(id = "a", title = "Empty")))
        // Questions still being asked are not in a report.
        val asking = BuildingAssessment(id = "a", title = "Asking", planInterview = PlanInterview().asking(asked[0]))
        assertNull(planDeclarationsFor(asking))
        assertNull(buildAssessmentReport(asking, engine.evaluate(asking)).planDeclarations)
    }

    @Test
    fun lengthsThatDoNotFitTheDrawingAreSurfacedAndNoSideIsTaken() {
        // 8 m along the whole front and 40 m along a side half as long.
        val apart = assessment("40")

        val declarations = assertNotNull(planDeclarationsFor(apart))
        val note = assertNotNull(declarations.disagreement)
        assertTrue("8 m" in note && "40 m" in note && "neither was preferred" in note, note)
        // Both lengths are still shown as declared.
        assertEquals(listOf("8 m", "40 m"), declarations.lengths.map { it.length })

        val contradiction = detectContradictions(apart).single { it.id == DECLARED_LENGTHS_DISAGREE_ID }
        assertEquals(ContradictionKind.OWNER_STATEMENTS_DISAGREE, contradiction.kind)
        assertEquals(note, contradiction.description)
        assertTrue(contradiction.suggestedQuestion.endsWith("."))
        val spanish = detectContradictions(apart, Language.SPANISH).single { it.id == DECLARED_LENGTHS_DISAGREE_ID }
        assertTrue("8 m" in spanish.description && "40 m" in spanish.description)

        // Within the allowance, or with a single length, nothing is said.
        for (fine in listOf(assessment("5"), assessment("40", frontMetres = null))) {
            assertNull(planDeclarationsFor(fine)?.disagreement)
            assertTrue(detectContradictions(fine).none { it.id == DECLARED_LENGTHS_DISAGREE_ID })
        }
    }

    @Test
    fun declaredLengthsChangeNoFindingAndNoPriority() {
        val without =
            assessment("4").let {
                it.copy(confirmedPlan = it.confirmedPlan?.copy(interview = null, declaredLengths = emptyList()))
            }
        for (language in Language.entries) {
            val plain = engine.evaluate(without, language)
            for (declared in listOf(assessment("4"), assessment("40"), assessment("0,5", frontMetres = 150.0))) {
                assertEquals(plain, engine.evaluate(declared, language))
                assertEquals(inspectionPlanFor(without, language), inspectionPlanFor(declared, language))
            }
        }
        assertFalse(metresText(4.0, Language.SPANISH).contains(','))
        assertEquals("0.05 m", metresText(0.05, Language.ENGLISH))
        assertEquals("12,3 m", metresText(12.3, Language.SPANISH))
    }
}
