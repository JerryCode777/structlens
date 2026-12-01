package io.github.jerrycode777.structlens.core.evidence

import io.github.jerrycode777.structlens.core.agent.AgentPhotoLoader
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The frame a model sees and the frame a preview is drawn in are known, not assumed. */
class FramedPhotoTest {
    private val directory = Files.createTempDirectory("structlens-frame").toFile()
    private val store = EvidencePhotoStore(Path(directory.path))

    @AfterTest
    fun cleanUp() {
        directory.deleteRecursively()
    }

    private fun jpeg(orientation: Int?): ByteArray {
        val image = BufferedImage(160, 80, BufferedImage.TYPE_INT_RGB)
        val plain = ByteArrayOutputStream().also { ImageIO.write(image, "jpg", it) }.toByteArray()
        return if (orientation == null) plain else ImageMetadataStripper.withJpegOrientation(plain, orientation)
    }

    private suspend fun imported(bytes: ByteArray): Evidence =
        assertIs<PhotoImportResult.Imported>(
            store.import("assessment-1", ElementType.WALL, PickedPhoto(bytes)),
        ).evidence

    @Test
    fun theScalerOnThisPlatformIsMeasuredAndDoesNotTurnPhotos() =
        runTest {
            // The JVM scaler ignores the orientation tag. If a library update changes that, this
            // fails and the conversion keeps working, because it uses the measured answer.
            assertFalse(ScalerOrientation.isApplied())
        }

    @Test
    fun aSidewaysPhotoIsSentAsStoredAndTheModelIsKnownToSeeItSideways() =
        runTest {
            val evidence = imported(jpeg(orientation = 6))
            assertEquals(6, ImageMetadataStripper.jpegOrientation(assertNotNull(store.read(evidence))))

            val photo = assertNotNull(AgentPhotoLoader(store).load(evidence))

            assertEquals(6, photo.orientation)
            assertNull(ImageMetadataStripper.jpegOrientation(photo.bytes), "No tag is left for a provider to apply")
            assertEquals(160 to 80, jpegSize(photo.bytes))
        }

    @Test
    fun whereTheScalerTurnsPhotosTheModelSeesThemUpright() =
        runTest {
            val evidence = imported(jpeg(orientation = 6))

            val photo = assertNotNull(AgentPhotoLoader(store, scalerAppliesOrientation = { true }).load(evidence))

            assertEquals(1, photo.orientation)
        }

    @Test
    fun anUprightPhotoIsUprightWhateverTheScalerDoes() =
        runTest {
            val evidence = imported(jpeg(orientation = null))

            assertEquals(1, assertNotNull(AgentPhotoLoader(store).load(evidence)).orientation)
            assertEquals(1, assertNotNull(ThumbnailLoader(store).loadFramed(evidence)).orientation)
        }

    @Test
    fun aPhotoSentWithoutScalingLosesItsTagAndReportsIt() =
        runTest {
            val evidence = imported(jpeg(orientation = 8))

            val photo = assertNotNull(AgentPhotoLoader(store, shrink = { error("cannot scale") }).load(evidence))

            assertEquals(8, photo.orientation)
            assertNull(ImageMetadataStripper.jpegOrientation(photo.bytes))
        }

    @Test
    fun aPreviewReportsTheSameFrameAsThePhotoSentToTheModel() =
        runTest {
            val evidence = imported(jpeg(orientation = 6))

            val preview = assertNotNull(ThumbnailLoader(store).loadFramed(evidence))
            val sent = assertNotNull(AgentPhotoLoader(store).load(evidence))

            assertEquals(sent.orientation, preview.orientation)
            assertNull(ImageMetadataStripper.jpegOrientation(preview.bytes))
            assertEquals(preview.bytes.toList(), assertNotNull(ThumbnailLoader(store).load(evidence)).toList())
        }
}
