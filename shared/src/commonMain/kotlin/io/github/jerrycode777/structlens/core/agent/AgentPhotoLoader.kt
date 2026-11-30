package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.ImageFormat
import io.github.vinceglb.filekit.compressImage
import kotlinx.coroutines.CancellationException

/**
 * Prepares a stored evidence photo for a model: reads the metadata-free copy and scales it down,
 * because a full-resolution phone photo is slow and costly to send and adds nothing a model uses.
 * Pass [load] as the `loadPhoto` argument of [InspectionAssistant].
 */
class AgentPhotoLoader(
    private val store: EvidencePhotoStore,
    private val shrink: suspend (ByteArray) -> ByteArray = ::shrinkToJpeg,
) {
    /** Returns null when the photo is missing, or cannot be scaled down and is too large to send as it is. */
    suspend fun load(evidence: Evidence): AgentPhoto? {
        val original = store.read(evidence) ?: return null
        val format = store.formatOf(evidence) ?: return null
        val shrunk =
            try {
                shrink(original)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                // The platform could not decode this format: send the stored copy if it is small.
                null
            }
        return when {
            shrunk != null -> AgentPhoto(evidence.id, evidence.subject, JPEG_MIME_TYPE, shrunk)
            original.size <= MAX_UNSCALED_BYTES -> AgentPhoto(evidence.id, evidence.subject, format.mimeType, original)
            else -> null
        }
    }

    companion object {
        /** Longest side sent to a model, in pixels. */
        const val MAX_SIDE = 1568
        const val JPEG_QUALITY = 85
        const val MAX_UNSCALED_BYTES = 4 * 1024 * 1024
        private const val JPEG_MIME_TYPE = "image/jpeg"

        private suspend fun shrinkToJpeg(bytes: ByteArray): ByteArray =
            FileKit.compressImage(
                bytes = bytes,
                imageFormat = ImageFormat.JPEG,
                quality = JPEG_QUALITY,
                maxWidth = MAX_SIDE,
                maxHeight = MAX_SIDE,
            )
    }
}
