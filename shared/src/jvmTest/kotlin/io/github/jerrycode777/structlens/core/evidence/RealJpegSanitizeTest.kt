package io.github.jerrycode777.structlens.core.evidence

import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Uses the JDK encoder to check the stripper against a real, decodable JPEG. */
class RealJpegSanitizeTest {
    @Test
    fun realJpegStillDecodesToTheSamePixelsAfterMetadataRemoval() {
        val image = BufferedImage(64, 48, BufferedImage.TYPE_INT_RGB)
        for (x in 0 until 64) for (y in 0 until 48) image.setRGB(x, y, (x * 4 shl 16) or (y * 5 shl 8) or 0x40)
        val encoded = ByteArrayOutputStream().also { ImageIO.write(image, "jpg", it) }.toByteArray()
        // Insert an EXIF block with a GPS directory right after the start-of-image marker.
        val original =
            encoded.copyOfRange(0, 2) + TestImages.exifWithGps(orientation = 6) + encoded.copyOfRange(2, encoded.size)
        assertTrue(original.containsAscii("GPS-MARKER"))

        val result = assertNotNull(ImageMetadataStripper.sanitize(original))

        assertTrue(result.metadataRemoved)
        assertFalse(result.bytes.containsAscii("GPS-MARKER"))
        val before = ImageIO.read(ByteArrayInputStream(original))
        val after = assertNotNull(ImageIO.read(ByteArrayInputStream(result.bytes)))
        assertEquals(before.width, after.width)
        assertEquals(before.height, after.height)
        for (x in 0 until 64) for (y in 0 until 48) assertEquals(before.getRGB(x, y), after.getRGB(x, y))
    }
}
