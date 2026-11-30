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
 * Small previews of evidence photos for lists and grids. Decoding a full-size phone photo for every
 * cell is slow and memory-hungry, so each photo is scaled down once and the result is kept in memory.
 */
class ThumbnailLoader(
    private val store: EvidencePhotoStore,
    private val maxSide: Int = DEFAULT_MAX_SIDE,
    private val shrink: suspend (ByteArray) -> ByteArray = { scaleToJpeg(it, maxSide, JPEG_QUALITY) },
) {
    private val mutex = Mutex()
    private val cache = LinkedHashMap<String, ByteArray>()

    /**
     * Encoded image bytes of a preview of [evidence], or null when the photo is missing. When the
     * platform cannot scale the format, the stored photo itself is returned if it is small.
     */
    suspend fun load(evidence: Evidence): ByteArray? {
        mutex.withLock { cache[evidence.uri] }?.let { return it }
        val original = store.read(evidence) ?: return null
        val thumbnail =
            try {
                shrink(original)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                original.takeIf { it.size <= MAX_UNSCALED_BYTES }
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
