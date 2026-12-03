package io.github.jerrycode777.structlens.features.drawings

import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.agent.AgentPhoto
import io.github.jerrycode777.structlens.core.agent.AgentPhotoLoader
import io.github.jerrycode777.structlens.core.agent.InspectionAssistant
import io.github.jerrycode777.structlens.core.agent.InspectionToolbox
import io.github.jerrycode777.structlens.core.agent.PhotoConsent
import io.github.jerrycode777.structlens.core.agent.TurnEnd
import io.github.jerrycode777.structlens.core.agent.VisionAgent
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.DrawingKind
import io.github.jerrycode777.structlens.core.domain.DrawingSheet
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.evidence.DrawingImportResult
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.evidence.PickedPhoto
import io.github.jerrycode777.structlens.core.evidence.importDrawing
import io.github.jerrycode777.structlens.core.evidence.storedImage
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Something the owner has to be told after an action on the drawings. */
sealed interface DrawingsNotice {
    /** The picked file is not a JPEG, PNG or WebP image; a PDF ends here. */
    data object UnsupportedImage : DrawingsNotice

    data object TooLarge : DrawingsNotice

    /** The assessment already holds [DrawingSheet.MAX_SHEETS] sheets. */
    data object TooManySheets : DrawingsNotice

    /** The assessment was deleted meanwhile; nothing was kept. */
    data object AssessmentGone : DrawingsNotice

    /** The model finished without describing the sheet. */
    data object NothingRecorded : DrawingsNotice

    /** The model could not be asked, or the request failed. */
    data class AssistantFailed(
        val kind: AgentFailure,
    ) : DrawingsNotice
}

/**
 * The use cases of the drawings screen. Sheets are stored through [EvidencePhotoStore], so their
 * metadata is stripped like a photo's; every change is applied through [update] to the assessment
 * as it is stored at that moment, one field of one sheet at a time, so nothing else recorded
 * meanwhile is overwritten.
 *
 * @param agent the AI model port, or null when none is set up: sheets are then kept without a reading.
 * @param update applies a change to the stored assessment with that id and returns the result, or
 *   null when the assessment no longer exists.
 */
class DrawingsController(
    agent: VisionAgent?,
    private val photoStore: EvidencePhotoStore,
    private val update: suspend (id: String, change: (BuildingAssessment) -> BuildingAssessment) -> BuildingAssessment?,
    loadPhoto: suspend (Evidence) -> AgentPhoto? = AgentPhotoLoader(photoStore)::load,
) {
    private val assistant = agent?.let { InspectionAssistant(it, InspectionToolbox(), loadPhoto) }

    val hasAssistant: Boolean = assistant != null

    /** True when a live provider would receive the image, so the owner has to agree for each sheet. */
    val requiresConsent: Boolean = hasAssistant && agent?.isSynthetic != true

    /** Stores [photo] as a new sheet of [assessment]. Returns what went wrong, or null. */
    suspend fun add(
        assessment: BuildingAssessment,
        photo: PickedPhoto,
    ): DrawingsNotice? {
        if (assessment.drawings.size >= DrawingSheet.MAX_SHEETS) return DrawingsNotice.TooManySheets
        // Storing the file and recording it are one step: not interrupted half-way, and a sheet
        // that cannot be recorded is removed again.
        return withContext(NonCancellable) {
            val sheet =
                when (val imported = photoStore.importDrawing(assessment.id, photo)) {
                    is DrawingImportResult.Imported -> imported.sheet
                    DrawingImportResult.UnsupportedImage -> return@withContext DrawingsNotice.UnsupportedImage
                    DrawingImportResult.TooLarge -> return@withContext DrawingsNotice.TooLarge
                }
            val recorded =
                try {
                    update(assessment.id) { latest ->
                        if (latest.drawings.size >=
                            DrawingSheet.MAX_SHEETS
                        ) {
                            latest
                        } else {
                            latest.copy(drawings = latest.drawings + sheet)
                        }
                    }
                } catch (failure: Exception) {
                    photoStore.delete(sheet.storedImage(), assessment.id)
                    throw failure
                }
            when {
                recorded == null -> {
                    photoStore.delete(sheet.storedImage(), assessment.id)
                    DrawingsNotice.AssessmentGone
                }

                recorded.drawings.none { it.id == sheet.id } -> {
                    photoStore.delete(sheet.storedImage(), assessment.id)
                    DrawingsNotice.TooManySheets
                }

                else -> {
                    null
                }
            }
        }
    }

    /** Takes the sheet off the assessment and deletes its image. */
    suspend fun remove(
        assessmentId: String,
        sheet: DrawingSheet,
    ) {
        withContext(NonCancellable) {
            update(assessmentId) { latest -> latest.copy(drawings = latest.drawings.filter { it.id != sheet.id }) }
            photoStore.delete(sheet.storedImage(), assessmentId)
        }
    }

    /** Records what the owner says the sheet is. */
    suspend fun setKind(
        assessmentId: String,
        sheetId: String,
        kind: DrawingKind,
    ) {
        change(assessmentId, sheetId) { it.copy(kind = kind) }
    }

    /** Records the owner's note about the sheet; blank clears it. */
    suspend fun setNote(
        assessmentId: String,
        sheetId: String,
        note: String,
    ) {
        change(assessmentId, sheetId) { it.copy(note = DrawingSheet.noteOf(note)) }
    }

    /**
     * Has the model look at one sheet. [ownerAgreedToSend] must come from an explicit action of the
     * owner for this very sheet; without it a live agent is not called. Only the sheet's reading is
     * saved. Returns what went wrong, or null.
     */
    suspend fun read(
        assessment: BuildingAssessment,
        sheetId: String,
        ownerAgreedToSend: Boolean,
    ): DrawingsNotice? {
        val assistant = assistant ?: return DrawingsNotice.AssistantFailed(AgentFailure.NOT_CONFIGURED)
        val consent = if (ownerAgreedToSend) PhotoConsent.givenByOwnerFor(sheetId) else null
        val turn = assistant.readDrawing(assessment, sheetId, consent)
        val reading =
            turn.assessment.drawings
                .firstOrNull { it.id == sheetId }
                ?.reading
        val before = assessment.drawings.firstOrNull { it.id == sheetId }?.reading
        if (reading != null && reading != before) {
            change(assessment.id, sheetId) { it.copy(reading = reading) } ?: return DrawingsNotice.AssessmentGone
        }
        return when (val end = turn.end) {
            is TurnEnd.Failed -> DrawingsNotice.AssistantFailed(end.kind)
            else -> if (reading == null) DrawingsNotice.NothingRecorded else null
        }
    }

    private suspend fun change(
        assessmentId: String,
        sheetId: String,
        change: (DrawingSheet) -> DrawingSheet,
    ): BuildingAssessment? =
        update(assessmentId) { latest ->
            latest.copy(drawings = latest.drawings.map { if (it.id == sheetId) change(it) else it })
        }
}
