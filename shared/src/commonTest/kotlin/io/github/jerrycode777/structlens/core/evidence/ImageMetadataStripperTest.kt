package io.github.jerrycode777.structlens.core.evidence

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ImageMetadataStripperTest {
    @Test
    fun jpegLosesGpsAndCommentsButKeepsOrientationAndPixels() {
        val jpeg =
            TestImages.jpeg(
                TestImages.JFIF,
                TestImages.exifWithGps(orientation = 6),
                TestImages.segment(
                    0xE1,
                    "http://ns.adobe.com/xap/1.0/\u0000<x:gps>-16.39,-71.53</x:gps>".encodeToByteArray(),
                ),
                TestImages.segment(0xFE, "taken at home".encodeToByteArray()),
            )

        val result = assertNotNull(ImageMetadataStripper.sanitize(jpeg))

        assertEquals(ImageFormat.JPEG, result.format)
        assertTrue(result.metadataRemoved)
        assertFalse(result.bytes.containsAscii("GPS-MARKER"))
        assertFalse(result.bytes.containsAscii("x:gps"))
        assertFalse(result.bytes.containsAscii("taken at home"))
        assertTrue(result.bytes.containsAscii("JFIF"))
        assertContentEquals(
            TestImages.SCAN,
            result.bytes.copyOfRange(result.bytes.size - TestImages.SCAN.size, result.bytes.size),
        )
        // Sanitizing again finds the rebuilt orientation-only EXIF and reproduces the same file.
        val again = assertNotNull(ImageMetadataStripper.sanitize(result.bytes))
        assertContentEquals(result.bytes, again.bytes)
        assertContentEquals(
            TestImages.jpeg(TestImages.JFIF, TestImages.exifOrientationOnly(6)),
            result.bytes,
        )
    }

    @Test
    fun littleEndianExifOrientationIsRead() {
        val jpeg = TestImages.jpeg(TestImages.exifWithGps(orientation = 8, bigEndian = false))

        val result = assertNotNull(ImageMetadataStripper.sanitize(jpeg))

        assertContentEquals(TestImages.jpeg(TestImages.exifOrientationOnly(8)), result.bytes)
    }

    @Test
    fun jpegWithoutMetadataIsReturnedUnchanged() {
        val jpeg = TestImages.jpeg(TestImages.JFIF)

        val result = assertNotNull(ImageMetadataStripper.sanitize(jpeg))

        assertFalse(result.metadataRemoved)
        assertContentEquals(jpeg, result.bytes)
    }

    @Test
    fun dataAfterTheEndOfAJpegIsDropped() {
        val clean = TestImages.jpeg(TestImages.JFIF)
        val withTrailer = clean + TestImages.jpeg(TestImages.exifWithGps(orientation = 1))

        val result = assertNotNull(ImageMetadataStripper.sanitize(withTrailer))

        assertTrue(result.metadataRemoved)
        assertContentEquals(clean, result.bytes)
    }

    @Test
    fun pngLosesExifAndTextChunks() {
        val header = TestImages.pngChunk("IHDR", ByteArray(13))
        val data = TestImages.pngChunk("IDAT", byteArrayOf(1, 2, 3))
        val end = TestImages.pngChunk("IEND", ByteArray(0))
        val png =
            TestImages.PNG_SIGNATURE + header +
                TestImages.pngChunk("eXIf", "GPS-MARKER".encodeToByteArray()) +
                TestImages.pngChunk("iTXt", "XML:com.adobe.xmp".encodeToByteArray()) +
                data + end

        val result = assertNotNull(ImageMetadataStripper.sanitize(png))

        assertEquals(ImageFormat.PNG, result.format)
        assertTrue(result.metadataRemoved)
        assertContentEquals(TestImages.PNG_SIGNATURE + header + data + end, result.bytes)
    }

    @Test
    fun webpLosesExifAndXmpAndKeepsAConsistentHeader() {
        val image = TestImages.webpChunk("VP8 ", byteArrayOf(1, 2, 3))
        val webp =
            TestImages.webp(
                TestImages.webpChunk("VP8X", byteArrayOf(0x2C, 0, 0, 0, 0, 0, 0, 0, 0, 0)),
                image,
                TestImages.webpChunk("EXIF", "GPS-MARKER".encodeToByteArray()),
                TestImages.webpChunk("XMP ", "<x:gps/>".encodeToByteArray()),
            )

        val result = assertNotNull(ImageMetadataStripper.sanitize(webp))

        assertEquals(ImageFormat.WEBP, result.format)
        assertTrue(result.metadataRemoved)
        // Only the ICC flag (0x20) survives; the RIFF size matches the shorter file.
        assertContentEquals(
            TestImages.webp(TestImages.webpChunk("VP8X", byteArrayOf(0x20, 0, 0, 0, 0, 0, 0, 0, 0, 0)), image),
            result.bytes,
        )
    }

    @Test
    fun jpegKeepsOnlyTheSegmentsNeededToDecodeIt() {
        val icc = TestImages.segment(0xE2, "ICC_PROFILE\u0000".encodeToByteArray() + byteArrayOf(1, 1, 9, 9))
        val adobe = TestImages.segment(0xEE, "Adobe".encodeToByteArray() + ByteArray(7))
        val quantization = TestImages.segment(0xDB, ByteArray(65))
        val jpeg =
            TestImages.jpeg(
                TestImages.JFIF,
                TestImages.segment(0xE0, "AVI1 private".encodeToByteArray()),
                icc,
                TestImages.segment(0xE2, "FPXR flashpix".encodeToByteArray()),
                TestImages.segment(0xE3, "Meta vendor block".encodeToByteArray()),
                TestImages.segment(0xEB, "JP\u0000\u0001c2pa provenance: taken by Ana in Arequipa".encodeToByteArray()),
                TestImages.segment(0xEC, "Ducky".encodeToByteArray()),
                adobe,
                TestImages.segment(0xEF, "vendor 15".encodeToByteArray()),
                TestImages.segment(0xF5, "extension".encodeToByteArray()),
                quantization,
            )

        val result = assertNotNull(ImageMetadataStripper.sanitize(jpeg))

        assertTrue(result.metadataRemoved)
        assertContentEquals(TestImages.jpeg(TestImages.JFIF, icc, adobe, quantization), result.bytes)
        assertFalse(result.bytes.containsAscii("Arequipa"))
    }

    @Test
    fun theJfifThumbnailExtensionIsDropped() {
        // A JFXX block holds a thumbnail, which can still show what was cropped out of the picture.
        val thumbnail = TestImages.segment(0xE0, "JFXX\u0000".encodeToByteArray() + byteArrayOf(0x10, 9, 9, 9, 9))

        val result = assertNotNull(ImageMetadataStripper.sanitize(TestImages.jpeg(TestImages.JFIF, thumbnail)))

        assertTrue(result.metadataRemoved)
        assertContentEquals(TestImages.jpeg(TestImages.JFIF), result.bytes)
    }

    @Test
    fun pngKeepsOnlyChunksThatAffectThePicture() {
        val header = TestImages.pngChunk("IHDR", ByteArray(13))
        val gamma = TestImages.pngChunk("gAMA", byteArrayOf(0, 0, 1, 2))
        val data = TestImages.pngChunk("IDAT", byteArrayOf(1, 2, 3))
        val end = TestImages.pngChunk("IEND", ByteArray(0))
        val png =
            TestImages.PNG_SIGNATURE + header + gamma +
                TestImages.pngChunk("caBX", "c2pa provenance: Arequipa".encodeToByteArray()) +
                TestImages.pngChunk("zzZz", "private vendor chunk".encodeToByteArray()) +
                TestImages.pngChunk("tIME", ByteArray(7)) +
                data + end

        val result = assertNotNull(ImageMetadataStripper.sanitize(png))

        assertTrue(result.metadataRemoved)
        assertContentEquals(TestImages.PNG_SIGNATURE + header + gamma + data + end, result.bytes)
    }

    @Test
    fun webpKeepsOnlyChunksThatAffectThePicture() {
        val image = TestImages.webpChunk("VP8 ", byteArrayOf(1, 2, 3, 4))
        val alpha = TestImages.webpChunk("ALPH", byteArrayOf(5, 6))
        val webp =
            TestImages.webp(
                TestImages.webpChunk("VP8X", byteArrayOf(0x10, 0, 0, 0, 0, 0, 0, 0, 0, 0)),
                alpha,
                image,
                TestImages.webpChunk("C2PA", "provenance: Arequipa".encodeToByteArray()),
                TestImages.webpChunk("vndr", "private".encodeToByteArray()),
            )

        val result = assertNotNull(ImageMetadataStripper.sanitize(webp))

        assertTrue(result.metadataRemoved)
        val header = TestImages.webpChunk("VP8X", byteArrayOf(0x10, 0, 0, 0, 0, 0, 0, 0, 0, 0))
        assertContentEquals(TestImages.webp(header, alpha, image), result.bytes)
    }

    @Test
    fun webpWhoseLastChunkHasOddLengthAndNoPadByteIsAcceptedAndRepaired() {
        val padded = TestImages.webp(TestImages.webpChunk("VP8 ", byteArrayOf(1, 2, 3)))
        // Same file as some encoders write it: the final pad byte is missing and the size excludes it.
        val unpadded = padded.copyOf(padded.size - 1).also { it[4] = (it[4] - 1).toByte() }

        val result = assertNotNull(ImageMetadataStripper.sanitize(unpadded))

        assertContentEquals(padded, result.bytes)
    }

    @Test
    fun unknownAndTruncatedFilesAreRejected() {
        assertNull(ImageMetadataStripper.sanitize(ByteArray(0)))
        assertNull(ImageMetadataStripper.sanitize("%PDF-1.7 not an image".encodeToByteArray()))
        val jpeg = TestImages.jpeg(TestImages.JFIF, TestImages.exifWithGps(orientation = 3))
        for (length in 3 until jpeg.size) {
            assertNull(ImageMetadataStripper.sanitize(jpeg.copyOf(length)), "truncated at $length")
        }
        val png = TestImages.PNG_SIGNATURE + TestImages.pngChunk("IHDR", ByteArray(13))
        assertNull(ImageMetadataStripper.sanitize(png))
    }
}
