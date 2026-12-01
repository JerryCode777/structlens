package io.github.jerrycode777.structlens.core.evidence

import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.ImageFormat
import io.github.vinceglb.filekit.compressImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Re-encodes an image as a JPEG whose longest side is at most [maxSide] pixels. Throws when it cannot be decoded. */
internal suspend fun scaleToJpeg(
    bytes: ByteArray,
    maxSide: Int,
    quality: Int,
): ByteArray =
    FileKit.compressImage(
        bytes = bytes,
        imageFormat = ImageFormat.JPEG,
        quality = quality,
        maxWidth = maxSide,
        maxHeight = maxSide,
    )

/**
 * Like [scaleToJpeg], but the result is equivalent to the input on every platform: the JPEG
 * orientation is taken off before scaling, so no platform rotates the pixels, and put back after.
 * Used where the scaled photo replaces the stored one, as in an exported bundle.
 */
internal suspend fun scaleToJpegKeepingOrientation(
    bytes: ByteArray,
    maxSide: Int,
    quality: Int,
    scale: suspend (ByteArray, Int, Int) -> ByteArray = ::scaleToJpeg,
): ByteArray {
    val orientation = ImageMetadataStripper.jpegOrientation(bytes) ?: return scale(bytes, maxSide, quality)
    val scaled = scale(ImageMetadataStripper.withoutJpegOrientation(bytes), maxSide, quality)
    return ImageMetadataStripper.withJpegOrientation(scaled, orientation)
}

/**
 * Small previews of evidence photos for lists and grids. Decoding a full-size phone photo for every
 * cell is slow and memory-hungry, so each photo is scaled down once and the result is kept in memory.
 */
class ThumbnailLoader(
    private val store: EvidencePhotoStore,
    private val maxSide: Int = DEFAULT_MAX_SIDE,
    private val shrink: suspend (ByteArray) -> ByteArray = { scaleToJpeg(it, maxSide, JPEG_QUALITY) },
    private val scalerAppliesOrientation: suspend () -> Boolean = { ScalerOrientation.isApplied() },
) {
    private val mutex = Mutex()
    private val cache = LinkedHashMap<String, FramedPhoto>()

    /**
     * Encoded image bytes of a preview of [evidence], or null when the photo is missing. When the
     * platform cannot scale the format, the stored photo itself is returned if it is small.
     * Pass [assessmentId] to refuse a record that points into another assessment's folder.
     */
    suspend fun load(
        evidence: Evidence,
        assessmentId: String? = null,
    ): ByteArray? = loadFramed(evidence, assessmentId)?.bytes

    /**
     * Like [load], with the frame of the preview. To draw a stored [PhotoRegion][io.github.jerrycode777.structlens.core.domain.PhotoRegion]
     * over this image, first move it with `fromUpright(orientation)`: on a platform whose scaler
     * does not turn photos upright the preview is shown as stored, and the region has to follow it.
     */
    suspend fun loadFramed(
        evidence: Evidence,
        assessmentId: String? = null,
    ): FramedPhoto? {
        if (store.pathOf(evidence, assessmentId) == null) return null
        mutex.withLock { cache[evidence.uri] }?.let { return it }
        val original = store.read(evidence, assessmentId) ?: return null
        val thumbnail =
            try {
                framed(original, shrink, scalerAppliesOrientation)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                original.takeIf { it.size <= MAX_UNSCALED_BYTES }?.let(::framedAsStored)
            } ?: return null
        mutex.withLock {
            cache[evidence.uri] = thumbnail
            if (cache.size > MAX_CACHED) cache.remove(cache.keys.first())
        }
        return thumbnail
    }

    companion object {
        /** Longest side of a preview, in pixels. */
        const val DEFAULT_MAX_SIDE = 320
        const val MAX_CACHED = 64
        private const val JPEG_QUALITY = 80
        private const val MAX_UNSCALED_BYTES = 2 * 1024 * 1024
    }
}
