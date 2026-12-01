package io.github.jerrycode777.structlens.core.evidence

import io.github.jerrycode777.structlens.core.domain.PhotoRegion
import kotlinx.coroutines.CancellationException

/**
 * Encoded image bytes together with the frame they are in. [orientation] is the EXIF orientation
 * (1..8) that would still have to be applied to make the image upright; 1 means it already is.
 * The bytes carry no orientation tag, so every decoder shows the same pixels the same way.
 */
class FramedPhoto(
    val bytes: ByteArray,
    val orientation: Int = UPRIGHT,
) {
    companion object {
        const val UPRIGHT = 1
    }
}

/**
 * Moves a region measured on an image that still needs [orientation] into the upright frame, the
 * one [PhotoRegion] is stored in.
 */
fun PhotoRegion.toUpright(orientation: Int): PhotoRegion =
    mapped { x, y ->
        when (orientation) {
            2 -> 1 - x to y
            3 -> 1 - x to 1 - y
            4 -> x to 1 - y
            5 -> y to x
            6 -> 1 - y to x
            7 -> 1 - y to 1 - x
            8 -> y to 1 - x
            else -> x to y
        }
    }

/**
 * The opposite of [toUpright]: moves a stored, upright region onto an image that is displayed
 * without [orientation] applied. Use it with [FramedPhoto.orientation] of the image being drawn.
 */
fun PhotoRegion.fromUpright(orientation: Int): PhotoRegion =
    when (orientation) {
        6 -> toUpright(8)
        8 -> toUpright(6)
        else -> toUpright(orientation)
    }

private fun PhotoRegion.mapped(transform: (Double, Double) -> Pair<Double, Double>): PhotoRegion {
    val (x1, y1) = transform(left, top)
    val (x2, y2) = transform(right, bottom)
    return PhotoRegion(minOf(x1, x2), minOf(y1, y2), maxOf(x1, x2), maxOf(y1, y2))
}

/** Where a region falls on screen, in the same units as the container it was placed in. */
data class PlacedRegion(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val centerX: Float get() = (left + right) / 2
    val centerY: Float get() = (top + bottom) / 2
}

/**
 * Places this region over an image of [imageWidth] x [imageHeight] that is shown whole and centred
 * inside a container (Compose `ContentScale.Fit`), leaving bars on two sides when the shapes differ.
 * The region must already be in the frame of the image being drawn: see [fromUpright].
 */
fun PhotoRegion.placedIn(
    containerWidth: Float,
    containerHeight: Float,
    imageWidth: Int,
    imageHeight: Int,
): PlacedRegion {
    if (imageWidth <= 0 || imageHeight <= 0) return PlacedRegion(0f, 0f, 0f, 0f)
    val scale = minOf(containerWidth / imageWidth, containerHeight / imageHeight)
    val shownWidth = imageWidth * scale
    val shownHeight = imageHeight * scale
    val offsetX = (containerWidth - shownWidth) / 2
    val offsetY = (containerHeight - shownHeight) / 2
    return PlacedRegion(
        left = offsetX + left.toFloat() * shownWidth,
        top = offsetY + top.toFloat() * shownHeight,
        right = offsetX + right.toFloat() * shownWidth,
        bottom = offsetY + bottom.toFloat() * shownHeight,
    )
}

/** Width and height in pixels of a JPEG as stored, ignoring any orientation tag, or null when unreadable. */
internal fun jpegSize(bytes: ByteArray): Pair<Int, Int>? {
    fun at(index: Int) = bytes[index].toInt() and 0xFF
    if (bytes.size < 4 || at(0) != 0xFF || at(1) != 0xD8) return null
    var position = 2
    while (position + 9 < bytes.size) {
        if (at(position) != 0xFF) return null
        val marker = at(position + 1)
        if (marker == 0xFF) {
            position++
            continue
        }
        val length = (at(position + 2) shl 8) or at(position + 3)
        val isFrameHeader = marker in 0xC0..0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC
        if (isFrameHeader) {
            val height = (at(position + 5) shl 8) or at(position + 6)
            val width = (at(position + 7) shl 8) or at(position + 8)
            return width to height
        }
        if (length < 2) return null
        position += 2 + length
    }
    return null
}

/**
 * Whether this platform's image scaler turns a photo upright while scaling it. Platforms differ
 * (Android does, the JVM does not), so it is measured once instead of assumed: a tiny wide image
 * tagged "rotate a quarter turn" is scaled, and the answer is whether it came back tall.
 */
internal object ScalerOrientation {
    private var applied: Boolean? = null

    suspend fun isApplied(): Boolean = applied ?: probe().also { applied = it }

    private suspend fun probe(): Boolean =
        try {
            val tagged = ImageMetadataStripper.withJpegOrientation(PROBE, QUARTER_TURN)
            val (width, height) = jpegSize(scaleToJpeg(tagged, PROBE_MAX_SIDE, PROBE_QUALITY)) ?: (1 to 0)
            height > width
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            false
        }

    private const val QUARTER_TURN = 6
    private const val PROBE_MAX_SIDE = 64
    private const val PROBE_QUALITY = 90

    /** A grey JPEG, 16 pixels wide and 8 high. */
    private val PROBE: ByteArray =
        (
            "ffd8ffe000104a46494600010100000100010000ffdb004300100b0c0e0c0a100e0d0e1211101318281a181616183123251d" +
                "283a333d3c3933383740485c4e404457453738506d51575f626768673e4d71797064785c656763ffc0000b0800080010" +
                "01011100ffc40014000100000000000000000000000000000000ffc40014100100000000000000000000000000000000" +
                "ffda0008010100003f000fffd9"
        ).chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}

/**
 * Scales [bytes] with [shrink] and reports the frame of the result. The orientation tag is taken off
 * the result so that no decoder turns it again; what the scaler itself did is known from
 * [scalerAppliesOrientation].
 */
internal suspend fun framed(
    bytes: ByteArray,
    shrink: suspend (ByteArray) -> ByteArray,
    scalerAppliesOrientation: suspend () -> Boolean,
): FramedPhoto {
    val tag = ImageMetadataStripper.jpegOrientation(bytes) ?: FramedPhoto.UPRIGHT
    val scaled = ImageMetadataStripper.withoutJpegOrientation(shrink(bytes))
    val left = if (tag == FramedPhoto.UPRIGHT || scalerAppliesOrientation()) FramedPhoto.UPRIGHT else tag
    return FramedPhoto(scaled, left)
}

/** [bytes] as stored, without scaling: its orientation tag is taken off and reported instead. */
internal fun framedAsStored(bytes: ByteArray): FramedPhoto =
    FramedPhoto(
        ImageMetadataStripper.withoutJpegOrientation(bytes),
        ImageMetadataStripper.jpegOrientation(bytes) ?: FramedPhoto.UPRIGHT,
    )
