package io.github.jerrycode777.structlens.core.bundle

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.DrawingSheet
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.evidence.restoreDrawing
import io.github.jerrycode777.structlens.core.evidence.scaleToJpegKeepingOrientation
import io.github.jerrycode777.structlens.core.evidence.storedImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Result of [AssessmentTransfer.export]. */
sealed interface BundleExportResult {
    /** [text] is the complete bundle file; [suggestedFileName] is a safe name for it. */
    data class Exported(
        val text: String,
        val suggestedFileName: String,
        /** Photos listed in the assessment whose file was missing on this device. */
        val photosMissing: Int,
        /** True when the photos did not fit at full size and were exported at a reduced resolution. */
        val photosScaledDown: Boolean = false,
    ) : BundleExportResult

    /** Nothing was produced; [failure] says why. */
    data class Failed(
        val failure: BundleFailure,
    ) : BundleExportResult
}

/** Result of [AssessmentTransfer.import]. */
sealed interface BundleImportResult {
    /**
     * The photos are stored and [assessment] is ready to be saved. It has a new id, so saving it
     * never replaces an assessment that is already on this device.
     */
    data class Imported(
        val assessment: BuildingAssessment,
        /** Photos listed in the assessment that were absent from the file or were not valid images. */
        val photosNotRestored: Int,
    ) : BundleImportResult

    /** Nothing was stored; [failure] says why. */
    data class Failed(
        val failure: BundleFailure,
    ) : BundleImportResult
}

/**
 * Moves a whole assessment between devices as one bundle file. This class turns an assessment and
 * its stored photos into text and back; choosing where the file goes is the caller's job.
 */
@OptIn(ExperimentalUuidApi::class)
class AssessmentTransfer(
    private val photos: EvidencePhotoStore,
    private val newId: () -> String = { Uuid.random().toString() },
    private val maxBundleChars: Int = AssessmentBundleCodec.MAX_BUNDLE_CHARS,
    private val shrink: suspend (ByteArray) -> ByteArray = {
        scaleToJpegKeepingOrientation(it, REDUCED_MAX_SIDE, REDUCED_JPEG_QUALITY)
    },
) {
    /** Builds the bundle of [assessment] with every photo that exists on this device. */
    suspend fun export(assessment: BuildingAssessment): BundleExportResult {
        if (assessment.isDemo) return BundleExportResult.Failed(BundleFailure.DEMO_ASSESSMENT)
        return try {
            // Only this assessment's own photos travel with it.
            val storedPhotos =
                assessment.evidence
                    .mapNotNull { evidence -> photos.read(evidence, assessment.id)?.let { evidence.id to it } }
                    .toMap()
            // Sheets of drawings travel the same way, under their own ids.
            val storedSheets =
                assessment.drawings
                    .mapNotNull { sheet -> photos.read(sheet.storedImage(), assessment.id)?.let { sheet.id to it } }
                    .toMap()
            val stored = storedPhotos + storedSheets
            val fullSize = AssessmentBundleCodec.encode(assessment, stored, maxBundleChars)
            // Full-size phone photos fill the limit after a handful. Rather than refuse, send smaller copies.
            val text =
                fullSize
                    ?: AssessmentBundleCodec.encode(assessment, stored.mapValues { smaller(it.value) }, maxBundleChars)
                    ?: return BundleExportResult.Failed(BundleFailure.TOO_LARGE)
            BundleExportResult.Exported(
                text = text,
                suggestedFileName = fileNameFor(assessment),
                photosMissing = assessment.evidence.size + assessment.drawings.size - stored.size,
                photosScaledDown = fullSize == null,
            )
        } catch (_: IOException) {
            BundleExportResult.Failed(BundleFailure.STORAGE)
        }
    }

    /** A scaled copy of a photo, or the photo itself when it cannot be scaled or would not get smaller. */
    private suspend fun smaller(photo: ByteArray): ByteArray =
        try {
            shrink(photo).takeIf { it.size < photo.size } ?: photo
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            photo
        }

    /**
     * Reads a bundle and stores its photos under a fresh assessment id. Photos are checked and
     * stripped again like newly picked ones, and every evidence record gets a new id, so nothing in
     * the file can choose a location on this device. Save the returned assessment to finish.
     */
    suspend fun import(text: String): BundleImportResult {
        val bundle =
            when (val decoded = AssessmentBundleCodec.decode(text)) {
                is BundleDecodeResult.Failed -> return BundleImportResult.Failed(decoded.failure)
                is BundleDecodeResult.Decoded -> decoded.bundle
            }
        val source = bundle.assessment
        if (source.isDemo) return BundleImportResult.Failed(BundleFailure.DEMO_ASSESSMENT)
        // Records repeating an id describe the same photo; it is stored once.
        val records = source.evidence.distinctBy { it.id }
        val sheets = source.drawings.distinctBy { it.id }
        if (records.size > AssessmentBundleCodec.MAX_EVIDENCE_RECORDS || sheets.size > DrawingSheet.MAX_SHEETS) {
            return BundleImportResult.Failed(BundleFailure.TOO_LARGE)
        }
        val assessmentId = newId()
        return try {
            var notRestored = 0
            val newEvidenceIds = mutableMapOf<String, String>()
            val evidence =
                records.map { record ->
                    val restored = bundle.photos[record.id]?.let { photos.restore(assessmentId, record, it) }
                    if (restored == null) notRestored++
                    // A record without its photo is kept, with a new id and a location that holds no file.
                    val kept = restored ?: record.copy(id = newId(), uri = "$assessmentId/$MISSING_PHOTO")
                    newEvidenceIds[record.id] = kept.id
                    kept
                }
            val observations =
                source.observations.map { observation ->
                    observation.copy(
                        evidenceIds = observation.evidenceIds.mapNotNull(newEvidenceIds::get),
                        // The places marked in a photo follow the photo to its new id.
                        locations =
                            observation.locations.mapNotNull { location ->
                                newEvidenceIds[location.evidenceId]?.let { location.copy(evidenceId = it) }
                            },
                    )
                }
            val drawings =
                sheets.map { sheet ->
                    val restored = bundle.photos[sheet.id]?.let { photos.restoreDrawing(assessmentId, sheet, it) }
                    if (restored == null) notRestored++
                    // A sheet without its image is kept as a record, with a location that holds no file.
                    restored ?: sheet.copy(id = newId(), uri = "$assessmentId/$MISSING_PHOTO")
                }
            val imported =
                source.copy(
                    id = assessmentId,
                    evidence = evidence,
                    observations = observations,
                    drawings = drawings,
                    // A file from elsewhere is not trusted to respect the limits of a drawing or of a plan.
                    planDrawing = source.planDrawing?.normalized()?.takeUnless { it.isEmpty },
                    confirmedPlan = source.confirmedPlan?.takeIf { it.isUsable }?.normalized(),
                    planInterview = source.planInterview?.normalized()?.takeIf { it.exchanges.isNotEmpty() },
                    // Colours taken from a photo follow the photo to its new id.
                    appearance =
                        source.appearance
                            ?.withEvidenceIds(newEvidenceIds)
                            ?.normalized(evidence.mapTo(mutableSetOf()) { it.id })
                            ?.takeUnless { it.isEmpty },
                )
            BundleImportResult.Imported(imported, notRestored)
        } catch (cancellation: CancellationException) {
            removeHalfImported(assessmentId)
            throw cancellation
        } catch (_: Exception) {
            removeHalfImported(assessmentId)
            BundleImportResult.Failed(BundleFailure.STORAGE)
        }
    }

    /**
     * Never leaves half an assessment behind. Runs even when the import was cancelled: a cancelled
     * coroutine cannot suspend any more, so the cleanup has to opt out of cancellation.
     */
    private suspend fun removeHalfImported(assessmentId: String) {
        withContext(NonCancellable) {
            try {
                photos.deleteAll(assessmentId)
            } catch (_: Exception) {
                // Nothing more can be done here; the original outcome is what gets reported.
            }
        }
    }

    private fun fileNameFor(assessment: BuildingAssessment): String {
        val words =
            assessment.title
                .lowercase()
                .split(Regex("[^a-z0-9]+"))
                .filter { it.isNotEmpty() }
        val name = words.joinToString("-").take(MAX_FILE_NAME).ifEmpty { "assessment" }
        return name + AssessmentBundleCodec.FILE_EXTENSION
    }

    private companion object {
        const val MAX_FILE_NAME = 40
        const val MISSING_PHOTO = "missing"

        /** Longest side and quality of photos exported at a reduced resolution. */
        const val REDUCED_MAX_SIDE = 2048
        const val REDUCED_JPEG_QUALITY = 85
    }
}
