package io.github.jerrycode777.structlens.core.evidence

import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.FileSystem
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteArray
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** A photo as delivered by the picker or the camera, before it becomes evidence. */
class PickedPhoto(
    val bytes: ByteArray,
)

/** Outcome of importing a picked photo into an assessment. */
sealed interface PhotoImportResult {
    /** The photo was copied into the assessment folder. [evidence] still has to be added to the assessment. */
    data class Imported(
        val evidence: Evidence,
        val format: ImageFormat,
        val metadataRemoved: Boolean,
    ) : PhotoImportResult

    /** The file is not a readable JPEG, PNG or WebP image. Nothing was stored. */
    data object UnsupportedImage : PhotoImportResult

    /** The file is larger than [EvidencePhotoStore.MAX_PHOTO_BYTES]. Nothing was stored. */
    data object TooLarge : PhotoImportResult
}

/**
 * Keeps evidence photos next to the assessment files: `<directory>/<assessmentId>/<evidenceId>.<ext>`.
 * [Evidence.uri] stores that location relative to [directory], so the data folder can be moved.
 * Fully shared; platforms only supply the directory.
 */
class EvidencePhotoStore(
    private val directory: Path,
    private val fileSystem: FileSystem = SystemFileSystem,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    /** Strips metadata from [photo], stores it and returns the [Evidence] that points to the copy. */
    @OptIn(ExperimentalUuidApi::class)
    suspend fun import(
        assessmentId: String,
        subject: ElementType,
        photo: PickedPhoto,
        caption: String? = null,
    ): PhotoImportResult =
        withContext(dispatcher) {
            require(isSafeSegment(assessmentId)) { "Invalid assessment id" }
            if (photo.bytes.size > MAX_PHOTO_BYTES) return@withContext PhotoImportResult.TooLarge
            val image =
                ImageMetadataStripper.sanitize(photo.bytes)
                    ?: return@withContext PhotoImportResult.UnsupportedImage
            val evidenceId = Uuid.random().toString()
            val fileName = "$evidenceId.${image.format.extension}"
            val folder = Path(directory, assessmentId)
            fileSystem.createDirectories(folder)
            fileSystem.sink(Path(folder, fileName)).buffered().use { it.write(image.bytes) }
            PhotoImportResult.Imported(
                evidence =
                    Evidence(
                        id = evidenceId,
                        subject = subject,
                        uri = "$assessmentId/$fileName",
                        caption = caption,
                    ),
                format = image.format,
                metadataRemoved = image.metadataRemoved,
            )
        }

    /**
     * Stores the photo of an [evidence] record that came from another device, for example out of an
     * assessment bundle. The bytes are checked and stripped like a newly picked photo, and the record
     * gets a fresh id so nothing from the source can choose a file name here. Returns null, storing
     * nothing, when the bytes are not an acceptable image.
     */
    suspend fun restore(
        assessmentId: String,
        evidence: Evidence,
        bytes: ByteArray,
    ): Evidence? =
        when (val result = import(assessmentId, evidence.subject, PickedPhoto(bytes), evidence.caption)) {
            is PhotoImportResult.Imported -> result.evidence.copy(quality = evidence.quality)
            PhotoImportResult.UnsupportedImage, PhotoImportResult.TooLarge -> null
        }

    /**
     * The stored file of [evidence], or null when its uri does not point inside this store
     * (demo placeholders, or a hand-edited assessment file trying to reach outside the folder).
     * Pass [assessmentId] to also refuse a record that points into another assessment's folder.
     */
    fun pathOf(
        evidence: Evidence,
        assessmentId: String? = null,
    ): Path? {
        val segments = evidence.uri.split('/')
        if (segments.size != 2 || !segments.all(::isSafeSegment)) return null
        // With an owner given, a record may not reach into another assessment's folder.
        if (assessmentId != null && segments[0] != assessmentId) return null
        return Path(directory, segments[0], segments[1])
    }

    /** The image format of a stored photo, derived from the extension this store wrote. */
    fun formatOf(evidence: Evidence): ImageFormat? {
        val extension = pathOf(evidence)?.name?.substringAfterLast('.', "") ?: return null
        return ImageFormat.entries.firstOrNull { it.extension == extension }
    }

    /** Returns the photo bytes, or null when the file is missing or the uri is not a stored photo. */
    suspend fun read(
        evidence: Evidence,
        assessmentId: String? = null,
    ): ByteArray? =
        withContext(dispatcher) {
            val path = pathOf(evidence, assessmentId) ?: return@withContext null
            if (!fileSystem.exists(path)) return@withContext null
            fileSystem.source(path).buffered().use { it.readByteArray() }
        }

    /** Removes the stored file of one photo. Does nothing when it is already gone. */
    suspend fun delete(
        evidence: Evidence,
        assessmentId: String? = null,
    ) {
        withContext(dispatcher) {
            pathOf(evidence, assessmentId)?.let { fileSystem.delete(it, mustExist = false) }
        }
    }

    /** Removes every photo of an assessment. Call it when the assessment itself is deleted. */
    suspend fun deleteAll(assessmentId: String) {
        withContext(dispatcher) {
            require(isSafeSegment(assessmentId)) { "Invalid assessment id" }
            val folder = Path(directory, assessmentId)
            if (!fileSystem.exists(folder)) return@withContext
            fileSystem.list(folder).forEach { fileSystem.delete(it, mustExist = false) }
            fileSystem.delete(folder, mustExist = false)
        }
    }

    private fun isSafeSegment(segment: String): Boolean =
        segment.isNotEmpty() &&
            segment.all { it.isLetterOrDigit() || it == '-' || it == '.' } &&
            segment.any { it != '.' }

    companion object {
        /** Upper bound for one photo; a phone photo is typically 3 to 12 MB. */
        const val MAX_PHOTO_BYTES = 30 * 1024 * 1024
    }
}
