package io.github.jerrycode777.structlens.core.evidence

import io.github.jerrycode777.structlens.core.domain.DrawingSheet
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence

/** Outcome of adding a picked image as a sheet of drawings. */
sealed interface DrawingImportResult {
    /** The image was stored. [sheet] still has to be added to the assessment. */
    data class Imported(
        val sheet: DrawingSheet,
    ) : DrawingImportResult

    /** The file is not a readable JPEG, PNG or WebP image. Nothing was stored. */
    data object UnsupportedImage : DrawingImportResult

    /** The file is larger than [EvidencePhotoStore.MAX_PHOTO_BYTES]. Nothing was stored. */
    data object TooLarge : DrawingImportResult
}

/**
 * The stored image of a sheet, addressed the way the photo store addresses its files. A sheet shares
 * the store's folder, checks and metadata stripping with evidence photos, but it is not evidence:
 * this record never enters an assessment.
 */
fun DrawingSheet.storedImage(): Evidence = Evidence(id = id, subject = ElementType.WHOLE_BUILDING, uri = uri)

/**
 * Strips metadata from [photo], stores it in the assessment's folder and returns the sheet that
 * points to the copy. It goes through the same import as an evidence photo.
 */
suspend fun EvidencePhotoStore.importDrawing(
    assessmentId: String,
    photo: PickedPhoto,
): DrawingImportResult =
    when (val result = import(assessmentId, ElementType.WHOLE_BUILDING, photo)) {
        is PhotoImportResult.Imported -> {
            DrawingImportResult.Imported(DrawingSheet(id = result.evidence.id, uri = result.evidence.uri))
        }

        PhotoImportResult.UnsupportedImage -> {
            DrawingImportResult.UnsupportedImage
        }

        PhotoImportResult.TooLarge -> {
            DrawingImportResult.TooLarge
        }
    }

/**
 * Stores the image of a [sheet] that came from another device. The bytes are checked and stripped
 * like a newly picked image and the sheet gets a fresh id and location; its kind, note and reading
 * are kept. Returns null, storing nothing, when the bytes are not an acceptable image.
 */
suspend fun EvidencePhotoStore.restoreDrawing(
    assessmentId: String,
    sheet: DrawingSheet,
    bytes: ByteArray,
): DrawingSheet? =
    when (val result = importDrawing(assessmentId, PickedPhoto(bytes))) {
        is DrawingImportResult.Imported -> sheet.copy(id = result.sheet.id, uri = result.sheet.uri)
        DrawingImportResult.UnsupportedImage, DrawingImportResult.TooLarge -> null
    }
