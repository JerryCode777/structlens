package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.evidence.ScalerOrientation
import io.github.jerrycode777.structlens.core.evidence.framed
import io.github.jerrycode777.structlens.core.evidence.framedAsStored
import io.github.jerrycode777.structlens.core.evidence.scaleToJpeg
import kotlinx.coroutines.CancellationException

/**
 * Prepares a stored evidence photo for a model: reads the metadata-free copy and scales it down,
 * because a full-resolution phone photo is slow and costly to send and adds nothing a model uses.
 * Pass [load] as the `loadPhoto` argument of [InspectionAssistant].
 *
 * The photo is sent without an orientation tag, so a provider cannot turn it a second time, and
 * [AgentPhoto.orientation] records the frame the model sees: upright where the platform's scaler
 * turns photos upright, as stored where it does not.
 */
class AgentPhotoLoader(
    private val store: EvidencePhotoStore,
    private val shrink: suspend (ByteArray) -> ByteArray = { scaleToJpeg(it, MAX_SIDE, JPEG_QUALITY) },
    private val scalerAppliesOrientation: suspend () -> Boolean = { ScalerOrientation.isApplied() },
) {
    /** Returns null when the photo is missing, or cannot be scaled down and is too large to send as it is. */
    suspend fun load(evidence: Evidence): AgentPhoto? {
        val original = store.read(evidence) ?: return null
        val format = store.formatOf(evidence) ?: return null
        val shrunk =
            try {
                framed(original, shrink, scalerAppliesOrientation)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                // The platform could not decode this format: send the stored copy if it is small.
                null
            }
        return when {
            shrunk != null -> {
                AgentPhoto(evidence.id, evidence.subject, JPEG_MIME_TYPE, shrunk.bytes, shrunk.orientation)
            }

            original.size <= MAX_UNSCALED_BYTES -> {
                val stored = framedAsStored(original)
                AgentPhoto(evidence.id, evidence.subject, format.mimeType, stored.bytes, stored.orientation)
            }

            else -> {
                null
            }
        }
    }

    companion object {
        /** Longest side sent to a model, in pixels. */
        const val MAX_SIDE = 1568
        const val JPEG_QUALITY = 85
        const val MAX_UNSCALED_BYTES = 4 * 1024 * 1024
        private const val JPEG_MIME_TYPE = "image/jpeg"
    }
}
