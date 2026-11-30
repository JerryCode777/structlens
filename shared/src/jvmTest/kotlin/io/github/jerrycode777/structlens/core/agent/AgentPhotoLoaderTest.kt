package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.evidence.PhotoImportResult
import io.github.jerrycode777.structlens.core.evidence.PickedPhoto
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentPhotoLoaderTest {
    private val directory = Files.createTempDirectory("structlens-loader").toFile()
    private val store = EvidencePhotoStore(Path(directory.path))

    @AfterTest
    fun cleanUp() {
        directory.deleteRecursively()
    }

    private fun image(
        width: Int,
        height: Int,
        format: String,
    ): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        for (x in 0 until width step 7) {
            for (y in 0 until height step 5) {
                image.setRGB(
                    x,
                    y,
                    (x * 31 + y * 17) and 0xFFFFFF,
                )
            }
        }
        return ByteArrayOutputStream().also { ImageIO.write(image, format, it) }.toByteArray()
    }

    private suspend fun imported(bytes: ByteArray): Evidence =
        assertIs<PhotoImportResult.Imported>(
            store.import("assessment-1", ElementType.WALL, PickedPhoto(bytes)),
        ).evidence

    @Test
    fun aLargePhotoIsScaledDownToAJpegBeforeItIsSent() =
        runTest {
            val evidence = imported(image(3200, 2400, "jpg"))

            val photo = assertNotNull(AgentPhotoLoader(store).load(evidence))

            assertEquals("image/jpeg", photo.mimeType)
            assertEquals(evidence.id, photo.evidenceId)
            assertEquals(ElementType.WALL, photo.subject)
            val decoded = ImageIO.read(ByteArrayInputStream(photo.bytes))
            assertEquals(AgentPhotoLoader.MAX_SIDE, decoded.width)
            assertEquals(1176, decoded.height)
            assertTrue(photo.bytes.size < assertNotNull(store.read(evidence)).size)
        }

    @Test
    fun aPngIsSentAsJpegToo() =
        runTest {
            val photo = assertNotNull(AgentPhotoLoader(store).load(imported(image(400, 300, "png"))))

            assertEquals("image/jpeg", photo.mimeType)
            assertEquals(400, ImageIO.read(ByteArrayInputStream(photo.bytes)).width)
        }

    @Test
    fun aPhotoThePlatformCannotScaleIsSentAsStoredOnlyWhenSmall() =
        runTest {
            val evidence = imported(image(400, 300, "png"))
            val stored = assertNotNull(store.read(evidence))
            val failing = AgentPhotoLoader(store, shrink = { error("unsupported format") })

            val photo = assertNotNull(failing.load(evidence))

            assertEquals("image/png", photo.mimeType)
            assertContentEquals(stored, photo.bytes)
        }

    @Test
    fun aMissingPhotoCannotBeLoaded() =
        runTest {
            val evidence = imported(image(40, 30, "jpg"))
            store.delete(evidence)

            assertNull(AgentPhotoLoader(store).load(evidence))
            assertNull(AgentPhotoLoader(store).load(Evidence("demo", ElementType.FACADE, "demo://facade")))
        }
}
