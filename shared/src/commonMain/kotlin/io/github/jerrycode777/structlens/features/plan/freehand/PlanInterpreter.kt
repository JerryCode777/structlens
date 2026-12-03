package io.github.jerrycode777.structlens.features.plan.freehand

import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.agent.AgentPhoto
import io.github.jerrycode777.structlens.core.agent.InspectionAssistant
import io.github.jerrycode777.structlens.core.agent.InspectionToolbox
import io.github.jerrycode777.structlens.core.agent.TurnEnd
import io.github.jerrycode777.structlens.core.agent.VisionAgent
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.confirmedPlanOf
import io.github.jerrycode777.structlens.core.domain.withPlanAnswers

/** What came of asking what a drawing shows. */
sealed interface PlanReadOutcome {
    /**
     * A plan to look at, and who proposed it. Nothing is stored yet. [interview] is what was asked
     * and answered on the way, each question tied to the wall of [proposal] it was about.
     */
    data class Proposed(
        val proposal: PlanProposal,
        val by: PlanProposer,
        val interview: PlanInterview? = null,
        /**
         * The fingerprint of the drawing this proposal was read from. Confirming hands it back, so
         * a plan is never confirmed for a drawing that changed after it was read.
         */
        val readFrom: Long? = null,
    ) : PlanReadOutcome

    /**
     * The drawing changed while it was being read: what came back is about ink that is no longer
     * there, so it was dropped and nothing was stored. The drawing has to be read again.
     */
    data object DrawingChanged : PlanReadOutcome

    /** The model needs the owner's answers first. The questions are stored and wait in [interview]. */
    data class Asking(
        val interview: PlanInterview,
    ) : PlanReadOutcome

    /** The drawing could not be read as a floor plan. */
    data object Unreadable : PlanReadOutcome

    /** There is no ink to read. */
    data object NothingDrawn : PlanReadOutcome

    /**
     * The model could not be asked, or answered with nothing usable. [problem] is what the board
     * tells the owner, in plain words, with what to do about it; [details] is a short technical
     * record they can copy, without the key, the picture or the drawing, or null when there is none.
     */
    data class Failed(
        val kind: AgentFailure,
        val problem: PlanReadProblem = planReadProblemOf(TurnEnd.Failed(kind)),
        val details: String? = null,
    ) : PlanReadOutcome
}

/**
 * The use cases of the freehand plan: save the drawing, ask what it shows, and store the plan the
 * owner confirms. Only a model reads a drawing; without one the drawing is kept and nothing is
 * proposed. The answer is only a proposal: nothing reaches the rule engine until [confirm] is called
 * on the owner's say-so.
 *
 * @param agent the AI model port, or null when none is set up.
 * @param update applies a change to the stored assessment with that id and returns the result, or
 *   null when the assessment no longer exists.
 * @param picture draws the drawing as a PNG for the model; null where that is not possible.
 * @param modelName the id of the model that is asked, for the details of a reading that failed.
 */
class PlanInterpreter(
    agent: VisionAgent?,
    private val update: suspend (id: String, change: (BuildingAssessment) -> BuildingAssessment) -> BuildingAssessment?,
    private val picture: suspend (PlanDrawing) -> ByteArray? = { it.renderPng() },
    private val modelName: suspend () -> String? = { null },
) {
    private val assistant = agent?.let { InspectionAssistant(it, InspectionToolbox(), loadPhoto = { null }) }

    val hasAssistant: Boolean = assistant != null

    /** True when a live provider would receive the drawing, so the owner has to agree first. */
    val requiresConsent: Boolean = hasAssistant && agent?.isSynthetic != true

    /**
     * Stores [drawing] as the assessment's freehand plan; null removes it. Questions asked about a
     * drawing that has since changed are dropped with it: see [withPlanDrawing].
     */
    suspend fun saveDrawing(
        assessmentId: String,
        drawing: PlanDrawing?,
    ) {
        update(assessmentId) { it.withPlanDrawing(drawing) }
    }

    /**
     * Stores the owner's reply to one question about the drawing. A null [raw] is "I don't know",
     * kept as unknown. Returns the interview as it is now, or null when the question is not there
     * or the reply is not one it takes; nothing is stored then.
     */
    suspend fun answer(
        assessmentId: String,
        questionId: String,
        raw: String?,
    ): PlanInterview? {
        var answered: PlanInterview? = null
        update(assessmentId) { latest ->
            answered = latest.planInterview?.answering(questionId, raw)
            answered?.let { latest.copy(planInterview = it) } ?: latest
        }
        return answered
    }

    /**
     * [interpret] for the assessment as it is stored now, so a reply stored a moment ago is part of
     * what the model is told. Fails with nothing sent when the assessment is gone.
     */
    suspend fun interpretStored(
        assessmentId: String,
        ownerAgreedToShare: Boolean,
    ): PlanReadOutcome {
        val latest = update(assessmentId) { it } ?: return PlanReadOutcome.Failed(AgentFailure.PHOTO_UNAVAILABLE)
        return interpret(latest, ownerAgreedToShare)
    }

    /**
     * Asks the model what the drawing of [assessment] shows. [ownerAgreedToShare] must come from an
     * explicit action of the owner; without it a live agent is not called.
     *
     * The model may first ask the owner about the drawing: the questions are stored on the
     * assessment and come back as [PlanReadOutcome.Asking]. While any of them waits for a reply
     * nothing is sent anywhere, so leaving and coming back costs nothing; once all are answered, call
     * this again for more questions or the plan.
     */
    suspend fun interpret(
        assessment: BuildingAssessment,
        ownerAgreedToShare: Boolean,
    ): PlanReadOutcome {
        val drawing =
            assessment.planDrawing?.takeIf { it.normalisedBox() != null } ?: return PlanReadOutcome.NothingDrawn
        assessment.planInterview?.takeIf { !it.isComplete }?.let { return PlanReadOutcome.Asking(it) }
        val assistant = assistant ?: return PlanReadOutcome.Failed(AgentFailure.NOT_CONFIGURED)
        // The picture is made only once it is known that it may be sent.
        val image =
            if (requiresConsent && !ownerAgreedToShare) {
                null
            } else {
                picture(drawing)?.let { AgentPhoto(PICTURE_ID, ElementType.WHOLE_BUILDING, PNG, it) }
            }
        val turn = assistant.interpretPlan(assessment, image, ownerAgreedToShare)
        val proposal = turn.planProposal
        val interview = turn.planInterview?.takeIf { it.exchanges.isNotEmpty() }
        val readFrom = drawing.fingerprint()
        if (interview != null && !interview.isComplete) {
            // Kept with the assessment, so the questions are still there after leaving the screen:
            // but only on the drawing they are about. A turn can be slow, and the owner may have
            // drawn on; questions about the old ink are then dropped, never moved to the new ink.
            var kept = false
            update(assessment.id) { latest ->
                kept = latest.planDrawing?.fingerprint() == readFrom
                if (kept) latest.copy(planInterview = interview) else latest
            }
            return if (kept) PlanReadOutcome.Asking(interview) else PlanReadOutcome.DrawingChanged
        }
        if (proposal != null && !proposal.unreadable) {
            // The same for a plan: one read from ink that has since changed is not handed over.
            val now = update(assessment.id) { it }?.planDrawing?.fingerprint()
            if (now != readFrom) return PlanReadOutcome.DrawingChanged
        }
        return when {
            proposal != null && proposal.unreadable -> {
                PlanReadOutcome.Unreadable
            }

            proposal != null -> {
                PlanReadOutcome.Proposed(proposal, PlanProposer.AI_INFERENCE, interview, readFrom)
            }

            else -> {
                val problem = planReadProblemOf(turn.end, turn.outcomes)
                val kind = (turn.end as? TurnEnd.Failed)?.kind ?: AgentFailure.INVALID_RESPONSE
                val details = planReadDetails(problem, turn, modelName(), assessment.planInterview, image != null)
                PlanReadOutcome.Failed(kind, problem, details)
            }
        }
    }

    /**
     * Stores [proposal] as the plan the owner confirmed, made from the drawing as it is stored now,
     * together with [interview], what was asked and answered on the way: the lengths the owner gave
     * for a wall become declared lengths of the plan. The interview in progress is then over.
     *
     * [readFrom] is the fingerprint of the drawing the proposal was read from
     * ([PlanReadOutcome.Proposed.readFrom]). When the stored drawing is no longer that one, nothing
     * is stored: a plan read from other ink would otherwise pass as the plan of this ink and never
     * be shown as out of date.
     *
     * An answer that settles a fact of the building (the number of storeys, the shape of the roof)
     * is written to the details in the same update, only where the details did not know it yet.
     *
     * Returns false when the drawing changed since the reading, when there is no drawing any more,
     * or when the proposal is not a plan; nothing is stored then.
     */
    suspend fun confirm(
        assessmentId: String,
        proposal: PlanProposal,
        proposedBy: PlanProposer,
        interview: PlanInterview? = null,
        readFrom: Long? = null,
    ): Boolean {
        var stored = false
        update(assessmentId) { latest ->
            val drawn = latest.planDrawing?.takeIf { readFrom == null || it.fingerprint() == readFrom }
            val plan = drawn?.let { confirmedPlanOf(it, proposal, proposedBy, interview) }
            stored = plan != null
            if (plan == null) {
                latest
            } else {
                // What the owner answered about the storeys or the roof fills the details only where
                // they did not know yet. A declaration made earlier is never replaced from here: a
                // different answer is left for the contradictions to ask about.
                val details = latest.profile.withPlanAnswers(interview).profile
                latest.copy(profile = details, confirmedPlan = plan, planInterview = null)
            }
        }
        return stored
    }

    /** Forgets the questions asked so far, so the drawing is read from the start; the drawing stays. */
    suspend fun startOver(assessmentId: String) {
        update(assessmentId) { it.copy(planInterview = null) }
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

/**
 * This assessment with [drawing] as its freehand plan. Questions are about one drawing: when the
 * ink, a stamp, a measure line or the street mark changed, the interview in progress is dropped, so
 * an answer is never carried over to a drawing it was not given for. Words on the drawing do not count.
 */
fun BuildingAssessment.withPlanDrawing(drawing: PlanDrawing?): BuildingAssessment =
    copy(
        planDrawing = drawing,
        planInterview = planInterview?.takeIf { planDrawing?.fingerprint() == drawing?.fingerprint() },
    )
