package io.github.jerrycode777.structlens.core.evidence

/** Image formats StructLens stores as evidence. Detected from the file content, never from its name. */
enum class ImageFormat(
    val extension: String,
    val mimeType: String,
) {
    JPEG("jpg", "image/jpeg"),
    PNG("png", "image/png"),
    WEBP("webp", "image/webp"),
}

/** An image whose embedded metadata has been removed. */
class SanitizedImage(
    val format: ImageFormat,
    val bytes: ByteArray,
    /** True when at least one metadata block was found and dropped. */
    val metadataRemoved: Boolean,
)

/**
 * Removes embedded metadata from a photo without decoding the pixels, so it runs identically on
 * every platform. It works as an allowlist: only the blocks a decoder needs to show the picture are
 * kept, so EXIF (with the GPS position), XMP, IPTC, comments, provenance records and any vendor
 * block this code has never heard of are all dropped.
 *
 * A home photo can carry the exact coordinates of the building. Evidence is later sent to an AI
 * provider and exported with the assessment, so the position is dropped at import time. Only the
 * JPEG orientation is kept, because without it the photo would be shown and analysed rotated.
 * PNG and WebP files that rely on an EXIF orientation lose it and are stored as their pixels are;
 * cameras write JPEG, so this affects only images converted by other software.
 */
object ImageMetadataStripper {
    /** Returns null when [bytes] is not a well-formed JPEG, PNG or WebP image. */
    fun sanitize(bytes: ByteArray): SanitizedImage? =
        try {
            when {
                bytes.startsWith(JPEG_START) -> sanitizeJpeg(bytes)
                bytes.startsWith(PNG_SIGNATURE) -> sanitizePng(bytes)
                bytes.hasAscii(0, "RIFF") && bytes.hasAscii(8, "WEBP") -> sanitizeWebp(bytes)
                else -> null
            }
        } catch (_: IndexOutOfBoundsException) {
            // A truncated file ends in the middle of a block: treat it as unreadable.
            null
        }

    // region JPEG

    /** The orientation tag (2..8) of a JPEG, or null when it has none, is upright, or is not a JPEG. */
    fun jpegOrientation(bytes: ByteArray): Int? {
        if (!bytes.startsWith(JPEG_START)) return null
        var found: Int? = null
        try {
            sanitizeJpeg(bytes, onOrientation = { found = it })
        } catch (_: IndexOutOfBoundsException) {
            return null
        }
        return found
    }

    /** The same JPEG without its orientation tag (and without any other metadata). Not a JPEG: returned as is. */
    fun withoutJpegOrientation(bytes: ByteArray): ByteArray =
        try {
            bytes.takeIf { it.startsWith(JPEG_START) }?.let { sanitizeJpeg(it, keepOrientation = false)?.bytes }
                ?: bytes
        } catch (_: IndexOutOfBoundsException) {
            bytes
        }

    /** Adds an orientation tag to a JPEG that has none. Anything else is returned as is. */
    fun withJpegOrientation(
        jpeg: ByteArray,
        orientation: Int,
    ): ByteArray {
        if (!jpeg.startsWith(JPEG_START) || orientation !in 2..8) return jpeg
        return jpeg.copyOfRange(0, 2) + orientationSegment(orientation) + jpeg.copyOfRange(2, jpeg.size)
    }

    private fun sanitizeJpeg(
        bytes: ByteArray,
        keepOrientation: Boolean = true,
        onOrientation: (Int) -> Unit = {},
    ): SanitizedImage? {
        val out = ByteSink(bytes.size)
        out.write(bytes, 0, 2)
        var removed = false
        var orientationWritten = false
        var position = 2
        while (true) {
            if (bytes[position].unsigned() != MARKER_PREFIX) return null
            val marker = bytes[position + 1].unsigned()
            when {
                // Fill byte before a marker.
                marker == MARKER_PREFIX -> {
                    position++
                }

                marker == MARKER_END_OF_IMAGE -> {
                    out.write(bytes, position, 2)
                    // Anything after the end marker (embedded secondary images, motion photo
                    // trailers) can carry its own metadata.
                    if (position + 2 < bytes.size) removed = true
                    return SanitizedImage(ImageFormat.JPEG, out.toByteArray(), removed)
                }

                marker in STANDALONE_MARKERS -> {
                    out.write(bytes, position, 2)
                    position += 2
                }

                else -> {
                    val length = bytes.uint16(position + 2, bigEndian = true)
                    if (length < 2) return null
                    val end = position + 2 + length
                    if (end > bytes.size) return null
                    if (isJpegMetadata(bytes, marker, position + 4, end)) {
                        removed = true
                        val orientation = exifOrientation(bytes, position + 4, end)
                        if (orientation != null && !orientationWritten) {
                            onOrientation(orientation)
                            if (keepOrientation) out.write(orientationSegment(orientation))
                            orientationWritten = true
                        }
                    } else {
                        out.write(bytes, position, end - position)
                    }
                    position = end
                    if (marker == MARKER_START_OF_SCAN) {
                        val scanEnd = endOfEntropyData(bytes, position)
                        out.write(bytes, position, scanEnd - position)
                        position = scanEnd
                    }
                }
            }
        }
    }

    /**
     * True for a segment that is not needed to decode the picture. Application segments (APPn),
     * comments and extension segments are dropped unless they are on the short list of ones a
     * decoder uses: the JFIF header, the colour profile and Adobe's colour transform. Everything
     * that is not an application, comment or extension segment is image structure and is kept.
     */
    private fun isJpegMetadata(
        bytes: ByteArray,
        marker: Int,
        start: Int,
        end: Int,
    ): Boolean {
        fun startsWith(text: String) = end - start >= text.length && bytes.hasAscii(start, text)
        return when (marker) {
            // The JFXX extension of APP0 is a thumbnail, which can show what was cropped away: dropped.
            0xE0 -> !startsWith("JFIF\u0000")

            0xE2 -> !startsWith("ICC_PROFILE\u0000")

            0xEE -> !startsWith("Adobe")

            in APPLICATION_MARKERS, in EXTENSION_MARKERS, MARKER_COMMENT -> true

            else -> false
        }
    }

    /** Entropy-coded data ends at the first marker that is neither a stuffed 0xFF nor a restart. */
    private fun endOfEntropyData(
        bytes: ByteArray,
        start: Int,
    ): Int {
        var position = start
        while (true) {
            if (bytes[position].unsigned() == MARKER_PREFIX) {
                val next = bytes[position + 1].unsigned()
                if (next != 0x00 && next !in RESTART_MARKERS) return position
                position += 2
            } else {
                position++
            }
        }
    }

    /** Reads the orientation (2..8) from an EXIF payload, or null when absent, normal or malformed. */
    private fun exifOrientation(
        bytes: ByteArray,
        start: Int,
        end: Int,
    ): Int? {
        if (end - start < EXIF_HEADER.length + 8 || !bytes.hasAscii(start, EXIF_HEADER)) return null
        val tiff = start + EXIF_HEADER.length
        val bigEndian =
            when {
                bytes.hasAscii(tiff, "MM") -> true
                bytes.hasAscii(tiff, "II") -> false
                else -> return null
            }
        val directory = tiff + bytes.uint32(tiff + 4, bigEndian)
        if (directory < tiff || directory + 2 > end) return null
        val entries = bytes.uint16(directory, bigEndian)
        for (index in 0 until entries) {
            val entry = directory + 2 + index * IFD_ENTRY_SIZE
            if (entry + IFD_ENTRY_SIZE > end) return null
            if (bytes.uint16(entry, bigEndian) == TAG_ORIENTATION) {
                return bytes.uint16(entry + 8, bigEndian).takeIf { it in 2..8 }
            }
        }
        return null
    }

    /** A minimal EXIF segment whose only content is the orientation tag. */
    private fun orientationSegment(orientation: Int): ByteArray {
        val tiff =
            intArrayOf(
                0x4D,
                0x4D,
                0x00,
                0x2A,
                0x00,
                0x00,
                0x00,
                0x08, // big-endian TIFF header, IFD at 8
                0x00,
                0x01, // one entry
                0x01,
                0x12,
                0x00,
                0x03,
                0x00,
                0x00,
                0x00,
                0x01,
                0x00,
                orientation,
                0x00,
                0x00,
                0x00,
                0x00,
                0x00,
                0x00, // no further directory
            )
        val length = 2 + EXIF_HEADER.length + tiff.size
        val segment = ByteSink(2 + length)
        segment.write(byteArrayOf(MARKER_PREFIX.toByte(), 0xE1.toByte(), (length shr 8).toByte(), length.toByte()))
        segment.write(EXIF_HEADER.encodeToByteArray())
        segment.write(ByteArray(tiff.size) { tiff[it].toByte() })
        return segment.toByteArray()
    }

    // endregion

    // region PNG

    private fun sanitizePng(bytes: ByteArray): SanitizedImage? {
        val out = ByteSink(bytes.size)
        out.write(bytes, 0, PNG_SIGNATURE.size)
        var removed = false
        var position = PNG_SIGNATURE.size
        while (true) {
            val length = bytes.uint32(position, bigEndian = true)
            // Length and type, the data, then a CRC that covers only this chunk.
            val end = position + 8 + length + 4
            if (length < 0 || end < position || end > bytes.size) return null
            val type = bytes.decodeToString(position + 4, position + 8)
            if (type in PNG_PICTURE_CHUNKS) {
                out.write(bytes, position, end - position)
            } else {
                removed = true
            }
            position = end
            if (type == "IEND") {
                if (position < bytes.size) removed = true
                return SanitizedImage(ImageFormat.PNG, out.toByteArray(), removed)
            }
        }
    }

    // endregion

    // region WebP

    private fun sanitizeWebp(bytes: ByteArray): SanitizedImage? {
        val riffEnd = 8 + bytes.uint32(4, bigEndian = false)
        if (riffEnd < WEBP_HEADER_SIZE || riffEnd > bytes.size) return null
        val out = ByteSink(bytes.size)
        out.write(bytes, 0, WEBP_HEADER_SIZE)
        var removed = riffEnd < bytes.size
        var position = WEBP_HEADER_SIZE
        while (position < riffEnd) {
            val type = bytes.decodeToString(position, position + 4)
            val length = bytes.uint32(position + 4, bigEndian = false)
            val dataEnd = position + 8 + length
            if (length < 0 || dataEnd < position || dataEnd > riffEnd) return null
            if (type in WEBP_PICTURE_CHUNKS) {
                val flagsAt = out.size + 8
                out.write(bytes, position, dataEnd - position)
                // Chunk data is padded to an even size. Some encoders leave the pad off the last chunk.
                if (length and 1 == 1) out.write(byteArrayOf(0))
                if (type == "VP8X" && length > 0) {
                    out[flagsAt] = (out[flagsAt].unsigned() and WEBP_METADATA_FLAGS.inv()).toByte()
                }
            } else {
                removed = true
            }
            // Skip the pad byte when the file has one.
            position = minOf(dataEnd + (length and 1), riffEnd)
        }
        val result = out.toByteArray()
        val riffSize = result.size - 8
        for (index in 0 until 4) result[4 + index] = (riffSize shr (8 * index)).toByte()
        return SanitizedImage(ImageFormat.WEBP, result, removed)
    }

    // endregion

    private const val MARKER_PREFIX = 0xFF
    private const val MARKER_END_OF_IMAGE = 0xD9
    private const val MARKER_START_OF_SCAN = 0xDA
    private const val MARKER_COMMENT = 0xFE
    private val APPLICATION_MARKERS = 0xE0..0xEF
    private val EXTENSION_MARKERS = 0xF0..0xFD
    private val RESTART_MARKERS = 0xD0..0xD7

    /** Markers without a length field: TEM, restarts and a repeated start of image. */
    private val STANDALONE_MARKERS = setOf(0x01, 0xD8) + RESTART_MARKERS

    private const val EXIF_HEADER = "Exif\u0000\u0000"
    private const val IFD_ENTRY_SIZE = 12
    private const val TAG_ORIENTATION = 0x0112
    private const val WEBP_HEADER_SIZE = 12

    /** EXIF (0x08) and XMP (0x04) presence bits of the VP8X chunk. */
    private const val WEBP_METADATA_FLAGS = 0x0C

    private val JPEG_START = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
    private val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

    /** Image data, palette, transparency, colour description and animation frames. Nothing else is kept. */
    private val PNG_PICTURE_CHUNKS =
        setOf("IHDR", "PLTE", "IDAT", "IEND", "tRNS", "gAMA", "cHRM", "sRGB", "iCCP", "sBIT", "cICP", "pHYs") +
            setOf("acTL", "fcTL", "fdAT")

    /** Image data, alpha, colour profile and animation frames. Nothing else is kept. */
    private val WEBP_PICTURE_CHUNKS = setOf("VP8 ", "VP8L", "VP8X", "ALPH", "ICCP", "ANIM", "ANMF")
}

/** A growing byte buffer; kotlinx-io's Buffer has no random-access write, which WebP needs. */
private class ByteSink(
    capacity: Int,
) {
    private var buffer = ByteArray(capacity.coerceAtLeast(16))

    var size = 0
        private set

    operator fun get(index: Int): Byte = buffer[index]

    operator fun set(
        index: Int,
        value: Byte,
    ) {
        buffer[index] = value
    }

    fun write(
        source: ByteArray,
        offset: Int = 0,
        length: Int = source.size,
    ) {
        if (size + length > buffer.size) buffer = buffer.copyOf(maxOf(buffer.size * 2, size + length))
        source.copyInto(buffer, size, offset, offset + length)
        size += length
    }

    fun toByteArray(): ByteArray = buffer.copyOf(size)
}

private fun Byte.unsigned(): Int = toInt() and 0xFF

private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
    size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

private fun ByteArray.hasAscii(
    offset: Int,
    text: String,
): Boolean =
    offset >= 0 && offset + text.length <= size && text.indices.all { this[offset + it] == text[it].code.toByte() }

private fun ByteArray.uint16(
    offset: Int,
    bigEndian: Boolean,
): Int {
    val first = this[offset].unsigned()
    val second = this[offset + 1].unsigned()
    return if (bigEndian) (first shl 8) or second else (second shl 8) or first
}

/** Reads 32 bits as an Int; values above Int.MAX_VALUE come out negative and are rejected by callers. */
private fun ByteArray.uint32(
    offset: Int,
    bigEndian: Boolean,
): Int {
    val high = uint16(if (bigEndian) offset else offset + 2, bigEndian)
    val low = uint16(if (bigEndian) offset + 2 else offset, bigEndian)
    return (high shl 16) or low
}
