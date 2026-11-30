package io.github.jerrycode777.structlens.core.evidence

import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EvidencePhotoStoreTest {
    private val directory = Path(SystemTemporaryDirectory, "structlens-photos-${Random.nextLong().toULong()}")
    private val store = EvidencePhotoStore(directory)
    private val photo = PickedPhoto(TestImages.jpeg(TestImages.JFIF, TestImages.exifWithGps(orientation = 6)))

    @AfterTest
    fun cleanUp() =
        runTest {
            store.deleteAll(ASSESSMENT_ID)
            SystemFileSystem.delete(directory, mustExist = false)
        }

    @Test
    fun importedPhotoIsStoredNextToTheAssessmentWithARelativeUri() =
        runTest {
            val imported =
                assertIs<PhotoImportResult.Imported>(
                    store.import(ASSESSMENT_ID, ElementType.COLUMN, photo, caption = "Corner column"),
                )

            val evidence = imported.evidence
            assertEquals("$ASSESSMENT_ID/${evidence.id}.jpg", evidence.uri)
            assertEquals(ElementType.COLUMN, evidence.subject)
            assertEquals(EvidenceQuality.NOT_REVIEWED, evidence.quality)
            assertEquals("Corner column", evidence.caption)
            assertEquals(ImageFormat.JPEG, store.formatOf(evidence))
            assertTrue(SystemFileSystem.exists(Path(directory, ASSESSMENT_ID, "${evidence.id}.jpg")))
        }

    @Test
    fun storedCopyHasNoLocationMetadata() =
        runTest {
            val imported = assertIs<PhotoImportResult.Imported>(store.import(ASSESSMENT_ID, ElementType.FACADE, photo))

            assertTrue(imported.metadataRemoved)
            val stored = assertNotNull(store.read(imported.evidence))
            assertFalse(stored.containsAscii("GPS-MARKER"))
            assertContentEquals(TestImages.jpeg(TestImages.JFIF, TestImages.exifOrientationOnly(6)), stored)
        }

    @Test
    fun filesThatAreNotImagesAreRejectedAndNothingIsWritten() =
        runTest {
            val result = store.import(ASSESSMENT_ID, ElementType.WALL, PickedPhoto("not an image".encodeToByteArray()))

            assertEquals(PhotoImportResult.UnsupportedImage, result)
            assertFalse(SystemFileSystem.exists(Path(directory, ASSESSMENT_ID)))
        }

    @Test
    fun uriOutsideTheStoreIsNeverResolved() =
        runTest {
            for (uri in listOf(
                "demo://facade",
                "../secrets/key.jpg",
                "$ASSESSMENT_ID/../../x.jpg",
                "/etc/passwd",
                "a/b/c.jpg",
                "",
            )) {
                val evidence = Evidence(id = "e", subject = ElementType.WALL, uri = uri)
                assertNull(store.pathOf(evidence), uri)
                assertNull(store.read(evidence), uri)
            }
            assertFailsWith<IllegalArgumentException> { store.import("../other", ElementType.WALL, photo) }
        }

    @Test
    fun withAnOwnerGivenARecordCannotReachIntoAnotherAssessment() =
        runTest {
            val evidence =
                assertIs<PhotoImportResult.Imported>(
                    store.import(ASSESSMENT_ID, ElementType.WALL, photo),
                ).evidence

            assertNotNull(store.read(evidence, ASSESSMENT_ID))
            assertNull(store.pathOf(evidence, "another-assessment"))
            assertNull(store.read(evidence, "another-assessment"))
            assertNull(ThumbnailLoader(store, shrink = { it }).load(evidence, "another-assessment"))
            store.delete(evidence, "another-assessment")
            assertNotNull(store.read(evidence), "a foreign delete removes nothing")
        }

    @Test
    fun deletingRemovesThePhotosOfOneAssessment() =
        runTest {
            val first =
                assertIs<PhotoImportResult.Imported>(
                    store.import(ASSESSMENT_ID, ElementType.WALL, photo),
                ).evidence
            val second =
                assertIs<PhotoImportResult.Imported>(
                    store.import(ASSESSMENT_ID, ElementType.BEAM, photo),
                ).evidence

            store.delete(first)
            assertNull(store.read(first))
            assertNotNull(store.read(second))

            store.deleteAll(ASSESSMENT_ID)
            assertNull(store.read(second))
            assertFalse(SystemFileSystem.exists(Path(directory, ASSESSMENT_ID)))
        }

    private companion object {
        const val ASSESSMENT_ID = "assessment-1"
    }
}
