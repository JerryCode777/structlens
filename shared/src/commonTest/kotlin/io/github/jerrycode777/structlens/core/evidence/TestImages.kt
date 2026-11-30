package io.github.jerrycode777.structlens.core.evidence

/** Hand-built minimal image containers. They have the real block structure but no decodable pixels. */
internal object TestImages {
    val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

    val JFIF = segment(0xE0, "JFIF\u0000".encodeToByteArray() + byteArrayOf(1, 2, 0, 0, 1, 0, 1, 0, 0))

    /** Scan header, entropy data with a stuffed 0xFF and a restart marker, then the end marker. */
    val SCAN =
        segment(0xDA, byteArrayOf(1, 1, 0, 0, 63, 0)) +
            bytes(0x12, 0xFF, 0x00, 0x34, 0xFF, 0xD0, 0x56, 0xFF, 0xD9)

    fun bytes(vararg values: Int): ByteArray = ByteArray(values.size) { values[it].toByte() }

    fun jpeg(vararg segments: ByteArray): ByteArray =
        segments.fold(bytes(0xFF, 0xD8)) { all, segment -> all + segment } + SCAN

    fun segment(
        marker: Int,
        payload: ByteArray,
    ): ByteArray {
        val length = payload.size + 2
        return bytes(0xFF, marker, length shr 8, length and 0xFF) + payload
    }

    /** EXIF with an orientation tag and a GPS directory pointer followed by recognisable GPS bytes. */
    fun exifWithGps(
        orientation: Int,
        bigEndian: Boolean = true,
    ): ByteArray {
        fun short(value: Int) =
            if (bigEndian) bytes(value shr 8, value and 0xFF) else bytes(value and 0xFF, value shr 8)

        fun long(value: Int) = if (bigEndian) short(0) + short(value) else short(value) + short(0)
        val tiff =
            (if (bigEndian) "MM" else "II").encodeToByteArray() + short(42) + long(8) +
                short(2) +
                short(0x0112) + short(3) + long(1) + short(orientation) + short(0) +
                short(0x8825) + short(4) + long(1) + long(38) +
                long(0) +
                "GPS-MARKER -16.39 -71.53".encodeToByteArray()
        return segment(0xE1, "Exif\u0000\u0000".encodeToByteArray() + tiff)
    }

    fun exifOrientationOnly(orientation: Int): ByteArray =
        segment(
            0xE1,
            "Exif\u0000\u0000".encodeToByteArray() +
                bytes(
                    0x4D,
                    0x4D,
                    0,
                    42,
                    0,
                    0,
                    0,
                    8,
                    0,
                    1,
                    0x01,
                    0x12,
                    0,
                    3,
                    0,
                    0,
                    0,
                    1,
                    0,
                    orientation,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                ),
        )

    /** The CRC is left as zeros: the stripper copies chunks whole and never recomputes it. */
    fun pngChunk(
        type: String,
        data: ByteArray,
    ): ByteArray = bytes(0, 0, data.size shr 8, data.size and 0xFF) + type.encodeToByteArray() + data + ByteArray(4)

    fun webpChunk(
        type: String,
        data: ByteArray,
    ): ByteArray =
        type.encodeToByteArray() + bytes(data.size and 0xFF, data.size shr 8, 0, 0) + data + ByteArray(data.size and 1)

    fun webp(vararg chunks: ByteArray): ByteArray {
        val body = chunks.fold("WEBP".encodeToByteArray()) { all, chunk -> all + chunk }
        return "RIFF".encodeToByteArray() + bytes(body.size and 0xFF, body.size shr 8, 0, 0) + body
    }
}

internal fun ByteArray.containsAscii(text: String): Boolean {
    val needle = text.encodeToByteArray()
    return (0..size - needle.size).any { start -> needle.indices.all { this[start + it] == needle[it] } }
}
