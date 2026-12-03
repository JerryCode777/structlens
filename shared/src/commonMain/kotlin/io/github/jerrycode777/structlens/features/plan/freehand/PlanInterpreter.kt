package io.github.jerrycode777.structlens.features.plan.freehand

import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.agent.AgentPhoto
import io.github.jerrycode777.structlens.core.agent.InspectionAssistant
import io.github.jerrycode777.structlens.core.agent.InspectionToolbox
import io.github.jerrycode777.structlens.core.agent.TurnEnd
import io.github.jerrycode777.structlens.core.agent.VisionAgent
import io.github.jerrycode777.structlens.core.assessment.tidy
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.confirmedPlanOf

/** What came of asking what a drawing shows. */
sealed interface PlanReadOutcome {
    /** A plan to look at, and who proposed it. Nothing is stored yet. */
    data class Proposed(
        val proposal: PlanProposal,
        val by: PlanProposer,
    ) : PlanReadOutcome

    /** The drawing could not be read as a floor plan. */
    data object Unreadable : PlanReadOutcome

    /** There is no ink to read. */
    data object NothingDrawn : PlanReadOutcome

    /** The model could not be asked, or answered with nothing usable. */
    data class Failed(
        val kind: AgentFailure,
    ) : PlanReadOutcome
}

/**
 * The use cases of the freehand plan: save the drawing, ask what it shows, and store the plan the
 * owner confirms. A drawing is read by a model when one is set up, or by the app's own geometry,
 * which needs no key, so an owner is never stuck without AI. Either way the answer is only a
 * proposal: nothing reaches the rule engine until [confirm] is called on the owner's say-so.
 *
 * @param agent the AI model port, or null when none is set up.
 * @param update applies a change to the stored assessment with that id and returns the result, or
 *   null when the assessment no longer exists.
 * @param picture draws the drawing as a PNG for the model; null where that is not possible.
 */
class PlanInterpreter(
    agent: VisionAgent?,
    private val update: suspend (id: String, change: (BuildingAssessment) -> BuildingAssessment) -> BuildingAssessment?,
    private val picture: suspend (PlanDrawing) -> ByteArray? = { it.renderPng() },
) {
    private val assistant = agent?.let { InspectionAssistant(it, InspectionToolbox(), loadPhoto = { null }) }

    val hasAssistant: Boolean = assistant != null

    /** True when a live provider would receive the drawing, so the owner has to agree first. */
    val requiresConsent: Boolean = hasAssistant && agent?.isSynthetic != true

    /** Stores [drawing] as the assessment's freehand plan; null removes it. */
    suspend fun saveDrawing(
        assessmentId: String,
        drawing: PlanDrawing?,
    ) {
        update(assessmentId) { it.copy(planDrawing = drawing) }
    }

    /**
     * Asks the model what the drawing of [assessment] shows. [ownerAgreedToShare] must come from an
     * explicit action of the owner; without it a live agent is not called.
     */
    suspend fun interpret(
        assessment: BuildingAssessment,
        ownerAgreedToShare: Boolean,
    ): PlanReadOutcome {
        val assistant = assistant ?: return PlanReadOutcome.Failed(AgentFailure.NOT_CONFIGURED)
        val drawing =
            assessment.planDrawing?.takeIf { it.normalisedBox() != null } ?: return PlanReadOutcome.NothingDrawn
        // The picture is made only once it is known that it may be sent.
        val image =
            if (requiresConsent && !ownerAgreedToShare) {
                null
            } else {
                picture(drawing)?.let { AgentPhoto(PICTURE_ID, ElementType.WHOLE_BUILDING, PNG, it) }
            }
        val turn = assistant.interpretPlan(assessment, image, ownerAgreedToShare)
        val proposal = turn.planProposal
        return when {
            proposal != null && proposal.unreadable -> PlanReadOutcome.Unreadable
            proposal != null -> PlanReadOutcome.Proposed(proposal, PlanProposer.AI_INFERENCE)
            turn.end is TurnEnd.Failed -> PlanReadOutcome.Failed((turn.end as TurnEnd.Failed).kind)
            else -> PlanReadOutcome.Failed(AgentFailure.INVALID_RESPONSE)
        }
    }

    /** Reads [drawing] with the app's own geometry: no model, no key, nothing sent anywhere. */
    fun tidyLocally(drawing: PlanDrawing?): PlanReadOutcome {
        if (drawing == null || drawing.normalisedBox() == null) return PlanReadOutcome.NothingDrawn
        val proposal = tidy(drawing)
        return if (proposal.unreadable) {
            PlanReadOutcome.Unreadable
        } else {
            PlanReadOutcome.Proposed(
                proposal,
                PlanProposer.LOCAL_TIDY,
            )
        }
    }

    /**
     * Stores [proposal] as the plan the owner confirmed, made from the drawing as it is stored now.
     * Returns false when there is no drawing any more or the proposal is not a plan; nothing is
     * stored then.
     */
    suspend fun confirm(
        assessmentId: String,
        proposal: PlanProposal,
        proposedBy: PlanProposer,
    ): Boolean {
        var stored = false
        update(assessmentId) { latest ->
            val plan = latest.planDrawing?.let { confirmedPlanOf(it, proposal, proposedBy) }
            stored = plan != null
            if (plan == null) latest else latest.copy(confirmedPlan = plan)
        }
        return stored
    }

    /** Removes the confirmed plan; the drawing stays. */
    suspend fun discardPlan(assessmentId: String) {
        update(assessmentId) { it.copy(confirmedPlan = null) }
    }

    private companion object {
        const val PICTURE_ID = "plan-drawing"
        const val PNG = "image/png"
    }
}
