package io.github.jerrycode777.structlens.features.inspection

import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.agent.AgentPhoto
import io.github.jerrycode777.structlens.core.agent.AgentPhotoLoader
import io.github.jerrycode777.structlens.core.agent.AgentTurn
import io.github.jerrycode777.structlens.core.agent.InspectionAssistant
import io.github.jerrycode777.structlens.core.agent.InspectionToolbox
import io.github.jerrycode777.structlens.core.agent.PhotoConsent
import io.github.jerrycode777.structlens.core.agent.TurnEnd
import io.github.jerrycode777.structlens.core.agent.VisionAgent
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.PhotoScopeIssue
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.evidence.PhotoImportResult
import io.github.jerrycode777.structlens.core.evidence.PickedPhoto
import io.github.jerrycode777.structlens.core.storage.applyChanges
import io.github.jerrycode777.structlens.core.storage.withoutEvidence
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Something the owner should be told after an action. The screen turns it into text. */
sealed interface InspectionNotice {
    data object UnsupportedImage : InspectionNotice

    data object PhotoTooLarge : InspectionNotice

    /** The photo picker or camera could not deliver a photo. */
    data object PickerFailed : InspectionNotice

    /** The photo was stored, but no AI agent is set up to look at it. */
    data object NoAssistant : InspectionNotice

    /** The device storage could not be read or written; nothing was changed. */
    data object StorageFailed : InspectionNotice

    /** Something unexpected went wrong; nothing was changed. */
    data object UnexpectedFailure : InspectionNotice

    /** The assessment was deleted while the action was running; its result was discarded. */
    data object AssessmentGone : InspectionNotice

    /** The assistant's reply read as a conclusion about the building and was not shown or logged. */
    data object ReplyWithheld : InspectionNotice

    /** The photo does not show a home, for the reason in [issue]; it was marked and not described. */
    data class PhotoOutOfScope(
        val issue: PhotoScopeIssue,
    ) : InspectionNotice

    /** The agent turn did not run or did not finish. Whatever was accepted before it failed is kept. */
    data class AssistantFailed(
        val failure: AgentFailure,
    ) : InspectionNotice
}

/** Where the work on a photo stands, so the screen can say what is happening instead of only "busy". */
enum class InspectionStage {
    /** The picked photo is being cleaned of metadata and stored on the device. */
    STORING_PHOTO,

    /** The photo is with the assistant, which is describing what is visible. */
    READING_PHOTO,

    /** What the assistant recorded is being saved, and the rule engine works from it. */
    APPLYING_RULES,
}

/** What the assistant said about a photo. Shown for this session only; it is not an interview question. */
data class AssistantNote(
    val text: String,
    /** True when a scripted agent wrote it: it must be shown as demo output, not as AI analysis. */
    val isSynthetic: Boolean,
)

/** Result of one inspection action. [assessment] has already been saved. */
data class InspectionOutcome(
    val assessment: BuildingAssessment,
    val notice: InspectionNotice? = null,
    val note: AssistantNote? = null,
)

/**
 * The inspection use cases on top of the core APIs: photos go through [EvidencePhotoStore] (metadata
 * stripped), every model turn goes through [InspectionAssistant] and its toolbox, and the interview
 * log is kept by the assistant. This class only adds evidence, saves what a turn returned and
 * reports what happened; findings stay with the rule engine.
 *
 * Nothing is sent to a live provider unless the owner agreed in the call that sends it.
 *
 * A turn can take a while, and other things may be saved meanwhile. So a turn's result is never
 * written as a whole: only what the turn changed is applied, through [update], to the assessment
 * as stored at that moment, and an assessment deleted in the meantime is not brought back.
 *
 * @param agent the AI model port, or null when none is set up: photos are then stored unreviewed.
 * @param update applies a change to the stored assessment with that id and returns the result, or
 *   null when the assessment no longer exists.
 */
class InspectionController(
    agent: VisionAgent?,
    private val photoStore: EvidencePhotoStore,
    private val update: suspend (id: String, change: (BuildingAssessment) -> BuildingAssessment) -> BuildingAssessment?,
    loadPhoto: suspend (Evidence) -> AgentPhoto? = AgentPhotoLoader(photoStore)::load,
) {
    private val assistant = agent?.let { InspectionAssistant(it, InspectionToolbox(), loadPhoto) }

    val hasAssistant: Boolean = assistant != null

    /** True when the configured agent is scripted, so everything it produces is demo output. */
    val isSynthetic: Boolean = agent?.isSynthetic == true

    /** True when a live provider would receive data, so the owner has to agree before each kind of sending. */
    val requiresConsent: Boolean = hasAssistant && !isSynthetic

    /**
     * Stores [photo] as evidence of [subject]. A scripted agent then describes it right away, because
     * nothing leaves the device; a live agent waits for [analysePhoto] with the owner's agreement.
     */
    suspend fun addPhoto(
        assessment: BuildingAssessment,
        subject: ElementType,
        photo: PickedPhoto,
        onStage: (InspectionStage) -> Unit = {},
    ): InspectionOutcome {
        onStage(InspectionStage.STORING_PHOTO)
        // Storing the file and recording it in the assessment are one step for the owner: it is not
        // interrupted half-way, and a photo that cannot be recorded is removed again.
        val (notice, recorded, evidence) =
            withContext(NonCancellable) {
                val evidence =
                    when (val imported = photoStore.import(assessment.id, subject, photo)) {
                        is PhotoImportResult.Imported -> imported.evidence

                        PhotoImportResult.UnsupportedImage -> return@withContext Stored(
                            InspectionNotice.UnsupportedImage,
                        )

                        PhotoImportResult.TooLarge -> return@withContext Stored(InspectionNotice.PhotoTooLarge)
                    }
                val recorded =
                    try {
                        update(assessment.id) { latest -> latest.copy(evidence = latest.evidence + evidence) }
                    } catch (failure: Exception) {
                        photoStore.delete(evidence, assessment.id)
                        throw failure
                    }
                if (recorded == null) {
                    photoStore.delete(evidence, assessment.id)
                    Stored(InspectionNotice.AssessmentGone)
                } else {
                    Stored(null, recorded, evidence)
                }
            }
        if (recorded == null || evidence == null) return InspectionOutcome(assessment, notice)
        return when {
            !hasAssistant -> InspectionOutcome(recorded, InspectionNotice.NoAssistant)
            requiresConsent -> InspectionOutcome(recorded)
            else -> analysePhoto(recorded, evidence.id, ownerAgreedToSend = false, onStage)
        }
    }

    /**
     * Removes the photo [evidenceId] and the observations that rested on it alone, then its file.
     * The record goes first: a file without a record is only wasted space, while a record without
     * its file would show a photograph that cannot be opened.
     */
    suspend fun removePhoto(
        assessment: BuildingAssessment,
        evidenceId: String,
    ): InspectionOutcome =
        withContext(NonCancellable) {
            var removed: Evidence? = null
            val recorded =
                update(assessment.id) { latest ->
                    removed = latest.evidence.firstOrNull { it.id == evidenceId }
                    latest.withoutEvidence(evidenceId)
                } ?: return@withContext InspectionOutcome(assessment, InspectionNotice.AssessmentGone)
            removed?.let { photoStore.delete(it, assessment.id) }
            InspectionOutcome(recorded)
        }

    /**
     * Stores [photo] as a new photograph of the subject of [replacedId] and, only when that worked,
     * removes the photograph it replaces. A picture that could not be stored never costs the old one.
     */
    suspend fun replacePhoto(
        assessment: BuildingAssessment,
        replacedId: String,
        photo: PickedPhoto,
        onStage: (InspectionStage) -> Unit = {},
    ): InspectionOutcome {
        val replaced = assessment.evidence.firstOrNull { it.id == replacedId } ?: return InspectionOutcome(assessment)
        val added = addPhoto(assessment, replaced.subject, photo, onStage)
        val wasStored = added.assessment.evidence.any { new -> assessment.evidence.none { it.id == new.id } }
        if (!wasStored) return added
        val afterRemoval = removePhoto(added.assessment, replacedId)
        return added.copy(assessment = afterRemoval.assessment, notice = added.notice ?: afterRemoval.notice)
    }

    /** Result of storing a photo: the notice when it was not stored, else the new state and the evidence. */
    private data class Stored(
        val notice: InspectionNotice?,
        val recorded: BuildingAssessment? = null,
        val evidence: Evidence? = null,
    )

    /**
     * Has the agent describe one stored photo. [ownerAgreedToSend] must come from an explicit action
     * of the owner for this very photo; without it a live agent is not called.
     */
    suspend fun analysePhoto(
        assessment: BuildingAssessment,
        evidenceId: String,
        ownerAgreedToSend: Boolean,
        onStage: (InspectionStage) -> Unit = {},
    ): InspectionOutcome {
        val assistant = assistant ?: return InspectionOutcome(assessment, InspectionNotice.NoAssistant)
        val consent = if (ownerAgreedToSend) PhotoConsent.givenByOwnerFor(evidenceId) else null
        onStage(InspectionStage.READING_PHOTO)
        val turn = assistant.analysePhoto(assessment, evidenceId, consent)
        onStage(InspectionStage.APPLYING_RULES)
        val stored = applied(assessment, turn) ?: return InspectionOutcome(assessment, InspectionNotice.AssessmentGone)
        // Both are announced in the owner's language; the core's English placeholder is not shown.
        turn.photoOutOfScope?.let { return InspectionOutcome(stored, InspectionNotice.PhotoOutOfScope(it)) }
        if (turn.messageWithheld) return InspectionOutcome(stored, InspectionNotice.ReplyWithheld)
        return InspectionOutcome(stored, turn.notice(), turn.message?.let { AssistantNote(it, turn.isSynthetic) })
    }

    /** Lets the assistant open the interview or ask its next question. */
    suspend fun askNextQuestion(
        assessment: BuildingAssessment,
        ownerAgreedToShare: Boolean,
    ): InspectionOutcome = interviewTurn(assessment, ownerMessage = null, ownerAgreedToShare)

    /** Sends the owner's [text]; the assistant records it on the open question with what it changed. */
    suspend fun answer(
        assessment: BuildingAssessment,
        text: String,
        ownerAgreedToShare: Boolean,
    ): InspectionOutcome {
        if (text.isBlank()) return InspectionOutcome(assessment)
        return interviewTurn(assessment, text, ownerAgreedToShare)
    }

    /**
     * Has the assistant explain one [finding] in plain words, optionally answering [ownerQuestion].
     * The turn is read-only: the only change is the logged question and explanation. The same
     * agreement as for the interview is needed before a live provider is called.
     *
     * @param replyLanguage English name of the language to answer in, or null to follow the question.
     */
    suspend fun explainFinding(
        assessment: BuildingAssessment,
        finding: AssessmentFinding,
        ownerQuestion: String?,
        ownerAgreedToShare: Boolean,
        replyLanguage: String?,
    ): InspectionOutcome {
        val assistant = assistant ?: return InspectionOutcome(assessment, InspectionNotice.NoAssistant)
        val turn = assistant.explainFinding(assessment, finding, ownerQuestion, ownerAgreedToShare, replyLanguage)
        val stored = applied(assessment, turn) ?: return InspectionOutcome(assessment, InspectionNotice.AssessmentGone)
        val notice = if (turn.messageWithheld) InspectionNotice.ReplyWithheld else turn.notice()
        return InspectionOutcome(stored, notice)
    }

    private suspend fun interviewTurn(
        assessment: BuildingAssessment,
        ownerMessage: String?,
        ownerAgreedToShare: Boolean,
    ): InspectionOutcome {
        val assistant = assistant ?: return InspectionOutcome(assessment, InspectionNotice.NoAssistant)
        val turn = assistant.continueInterview(assessment, ownerMessage, ownerAgreedToShare)
        val stored = applied(assessment, turn) ?: return InspectionOutcome(assessment, InspectionNotice.AssessmentGone)
        val notice = if (turn.messageWithheld) InspectionNotice.ReplyWithheld else turn.notice()
        return InspectionOutcome(stored, notice)
    }

    /**
     * Applies what [turn] changed since [before] to the assessment as it is stored now. Returns the
     * stored result, or null when the assessment was deleted meanwhile and the turn is discarded.
     * A turn that changed nothing writes nothing.
     */
    private suspend fun applied(
        before: BuildingAssessment,
        turn: AgentTurn,
    ): BuildingAssessment? {
        if (turn.assessment == before) return before
        return update(before.id) { latest -> applyChanges(before, turn.assessment, latest) }
    }

    private fun AgentTurn.notice(): InspectionNotice? =
        when (val end = end) {
            is TurnEnd.Failed -> {
                InspectionNotice.AssistantFailed(end.kind)
            }

            TurnEnd.Completed,
            TurnEnd.StepLimitReached,
            -> {
                null
            }
        }
}
