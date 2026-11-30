package io.github.jerrycode777.structlens.core.evidence

import kotlinx.coroutines.test.runTest
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** A photo exported at a reduced size must still be shown the right way up on the other device. */
class ScaleKeepingOrientationTest {
    private fun jpeg(orientation: Int?): ByteArray {
        val image = BufferedImage(400, 200, BufferedImage.TYPE_INT_RGB)
        val encoded = ByteArrayOutputStream().also { ImageIO.write(image, "jpg", it) }.toByteArray()
        if (orientation == null) return encoded
        val exif = TestImages.exifWithGps(orientation)
        return assertNotNull(
            ImageMetadataStripper.sanitize(encoded.copyOfRange(0, 2) + exif + encoded.copyOfRange(2, encoded.size)),
        ).bytes
    }

    @Test
    fun theOrientationTagSurvivesScaling() =
        runTest {
            val stored = jpeg(orientation = 6)
            assertEquals(6, ImageMetadataStripper.jpegOrientation(stored))

            val scaled = scaleToJpegKeepingOrientation(stored, maxSide = 100, quality = 80)

            assertEquals(6, ImageMetadataStripper.jpegOrientation(scaled))
            val decoded = ImageIO.read(ByteArrayInputStream(scaled))
            // The pixels were scaled, not rotated: still wider than tall.
            assertEquals(100, decoded.width)
            assertEquals(50, decoded.height)
        }

    @Test
    fun anUprightPhotoGetsNoOrientationTag() =
        runTest {
            val scaled = scaleToJpegKeepingOrientation(jpeg(orientation = null), maxSide = 100, quality = 80)

            assertNull(ImageMetadataStripper.jpegOrientation(scaled))
            assertEquals(100, ImageIO.read(ByteArrayInputStream(scaled)).width)
        }
}
