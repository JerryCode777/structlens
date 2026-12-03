package io.github.jerrycode777.structlens.core.storage

import io.github.jerrycode777.structlens.core.domain.AppearanceColour
import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanLabel
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.confirmedPlanOf
import io.github.jerrycode777.structlens.core.domain.isConfirmedPlanStale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A writer that started before something else was stored: what it may carry onto the plan and the
 * appearance, and what it must leave alone because it was about a state that is gone.
 */
class LateWriterTest {
    private fun p(
        x: Double,
        y: Double,
    ) = PlanPoint(x, y)

    private val drawing = PlanDrawing(listOf(PlanStroke(listOf(p(0.0, 0.0), p(4.0, 0.0), p(4.0, 2.0), p(0.0, 2.0)))))
    private val redrawn = drawing.copy(strokes = drawing.strokes + PlanStroke(listOf(p(2.0, 0.0), p(2.0, 2.0))))
    private val question = PlanQuestion("columns", "How many columns are there?", PlanQuestionKind.COUNT)
    private val asked = assertNotNull(PlanInterview().asking(question))
    private val before = BuildingAssessment(id = "a", title = "Drawn", planDrawing = drawing)

    @Test
    fun questionsAskedAboutADrawingAreNotCarriedOntoAnotherDrawing() {
        // A model read the drawing and asked; the owner redrew while it was thinking.
        val turn = before.copy(planInterview = asked)
        val latest = before.copy(planDrawing = redrawn)

        val merged = applyChanges(before, turn, latest)

        assertEquals(redrawn, merged.planDrawing)
        assertNull(merged.planInterview, "the questions were about ink that is gone")

        // Words written on the drawing are not a change of the drawing: the questions still hold.
        val labelled = before.copy(planDrawing = drawing.copy(labels = listOf(PlanLabel("kitchen", p(1.0, 1.0)))))
        assertEquals(asked, applyChanges(before, turn, labelled).planInterview)
    }

    @Test
    fun aWriterThatChangesTheDrawingDropsTheQuestionsStoredForTheOldOne() {
        // The writer replaced the drawing; meanwhile questions about the old one were stored.
        val turn = before.copy(planDrawing = redrawn)
        val latest = before.copy(planInterview = asked)

        val merged = applyChanges(before, turn, latest)

        assertEquals(redrawn, merged.planDrawing)
        assertNull(merged.planInterview)

        // A writer that brings both, the new drawing and questions about it, keeps both.
        val both = applyChanges(before, turn.copy(planInterview = asked), latest)
        assertEquals(redrawn, both.planDrawing)
        assertEquals(asked, both.planInterview)
    }

    @Test
    fun aPlanConfirmedFromADrawingThatChangedMeanwhileIsCarriedAndShowsAsStale() {
        val outline = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 0.5), p(0.0, 0.5))
        val plan = assertNotNull(confirmedPlanOf(drawing, PlanProposal(outline = outline), PlanProposer.AI_INFERENCE))
        val latest = before.copy(planDrawing = redrawn)

        val merged = applyChanges(before, before.copy(confirmedPlan = plan), latest)

        // The owner's confirmation is not thrown away, and it is never passed off as a reading of the new ink.
        assertEquals(plan, merged.confirmedPlan)
        assertEquals(redrawn, merged.planDrawing)
        assertTrue(isConfirmedPlanStale(merged))
    }

    @Test
    fun aLateRemovalOfAPhotosColourDoesNotRemoveAColourThatReplacedIt() {
        fun photo(id: String) = Evidence(id = id, uri = "a/$id.jpg", subject = ElementType.FACADE)

        val fromFirst = AppearanceColour.seenInPhoto(0xB5533C, "first")
        val fromSecond = AppearanceColour.seenInPhoto(0xC9B79C, "second")
        val start =
            before.copy(
                evidence = listOf(photo("first"), photo("second")),
                appearance = BuildingAppearance(wallColour = fromFirst, roofColour = fromFirst),
            )
        // A turn takes back what it saw in the first photo; meanwhile the wall got a colour from the second.
        val turn = start.copy(appearance = null)
        val latest = start.copy(appearance = BuildingAppearance(wallColour = fromSecond, roofColour = fromFirst))

        val merged = assertNotNull(applyChanges(start, turn, latest).appearance)

        assertEquals(fromSecond, merged.wallColour, "this is not the value the turn took back")
        assertNull(merged.roofColour, "this one is")
    }
}
