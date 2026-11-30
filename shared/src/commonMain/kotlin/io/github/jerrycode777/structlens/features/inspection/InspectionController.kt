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
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.evidence.PhotoImportResult
import io.github.jerrycode777.structlens.core.evidence.PickedPhoto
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

    /** The assistant's reply read as a conclusion about the building and was not shown or logged. */
    data object ReplyWithheld : InspectionNotice

    /** The agent turn did not run or did not finish. Whatever was accepted before it failed is kept. */
    data class AssistantFailed(
        val failure: AgentFailure,
    ) : InspectionNotice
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
 * @param agent the AI model port, or null when none is set up: photos are then stored unreviewed.
 */
class InspectionController(
    agent: VisionAgent?,
    private val photoStore: EvidencePhotoStore,
    private val save: suspend (BuildingAssessment) -> Unit,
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
    ): InspectionOutcome {
        // Storing the file and recording it in the assessment are one step for the owner: it is not
        // interrupted half-way, and a photo that cannot be recorded is removed again.
        val withPhoto =
            withContext(NonCancellable) {
                val evidence =
                    when (val imported = photoStore.import(assessment.id, subject, photo)) {
                        is PhotoImportResult.Imported -> {
                            imported.evidence
                        }

                        PhotoImportResult.UnsupportedImage -> {
                            return@withContext null to
                                InspectionNotice.UnsupportedImage
                        }

                        PhotoImportResult.TooLarge -> {
                            return@withContext null to InspectionNotice.PhotoTooLarge
                        }
                    }
                val recorded = assessment.copy(evidence = assessment.evidence + evidence)
                try {
                    save(recorded)
                } catch (failure: Exception) {
                    photoStore.delete(evidence, assessment.id)
                    throw failure
                }
                recorded to null
            }.let { (recorded, notice) -> recorded ?: return InspectionOutcome(assessment, notice) }
        val evidence = withPhoto.evidence.last()
        return when {
            !hasAssistant -> InspectionOutcome(withPhoto, InspectionNotice.NoAssistant)
            requiresConsent -> InspectionOutcome(withPhoto)
            else -> analysePhoto(withPhoto, evidence.id, ownerAgreedToSend = false)
        }
    }

    /**
     * Has the agent describe one stored photo. [ownerAgreedToSend] must come from an explicit action
     * of the owner for this very photo; without it a live agent is not called.
     */
    suspend fun analysePhoto(
        assessment: BuildingAssessment,
        evidenceId: String,
        ownerAgreedToSend: Boolean,
    ): InspectionOutcome {
        val assistant = assistant ?: return InspectionOutcome(assessment, InspectionNotice.NoAssistant)
        val consent = if (ownerAgreedToSend) PhotoConsent.givenByOwnerFor(evidenceId) else null
        val turn = assistant.analysePhoto(assessment, evidenceId, consent)
        save(turn.assessment)
        // A withheld reply is announced in the owner's language; the core's English placeholder is not shown.
        if (turn.messageWithheld) return InspectionOutcome(turn.assessment, InspectionNotice.ReplyWithheld)
        return InspectionOutcome(
            turn.assessment,
            turn.notice(),
            turn.message?.let { AssistantNote(it, turn.isSynthetic) },
        )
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
        if (turn.assessment != assessment) save(turn.assessment)
        val notice = if (turn.messageWithheld) InspectionNotice.ReplyWithheld else turn.notice()
        return InspectionOutcome(turn.assessment, notice)
    }

    private suspend fun interviewTurn(
        assessment: BuildingAssessment,
        ownerMessage: String?,
        ownerAgreedToShare: Boolean,
    ): InspectionOutcome {
        val assistant = assistant ?: return InspectionOutcome(assessment, InspectionNotice.NoAssistant)
        val turn = assistant.continueInterview(assessment, ownerMessage, ownerAgreedToShare)
        save(turn.assessment)
        val notice = if (turn.messageWithheld) InspectionNotice.ReplyWithheld else turn.notice()
        return InspectionOutcome(turn.assessment, notice)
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
