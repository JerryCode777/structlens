package io.github.jerrycode777.structlens.features.transfer

import io.github.jerrycode777.structlens.core.bundle.AssessmentBundleCodec
import io.github.jerrycode777.structlens.core.bundle.AssessmentTransfer
import io.github.jerrycode777.structlens.core.bundle.BundleExportResult
import io.github.jerrycode777.structlens.core.bundle.BundleFailure
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.evidence.PhotoImportResult
import io.github.jerrycode777.structlens.core.evidence.PickedPhoto
import io.github.jerrycode777.structlens.core.evidence.TestImages
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AssessmentFileTransferTest {
    private val directory = Path(SystemTemporaryDirectory, "structlens-transfer-${Random.nextLong().toString(16)}")
    private val photoStore = EvidencePhotoStore(Path(directory, "assessments"))
    private val transfer = AssessmentTransfer(photoStore)

    /** A bundle of an assessment with one photo, as another device would have exported it. */
    private suspend fun bundleWithOnePhoto(): String {
        val imported = photoStore.import("source", ElementType.FACADE, PickedPhoto(TestImages.jpeg(TestImages.JFIF)))
        val evidence = assertIs<PhotoImportResult.Imported>(imported).evidence
        val source = BuildingAssessment(id = "source", title = "Carried home", evidence = listOf(evidence))
        return assertIs<BundleExportResult.Exported>(transfer.export(source)).text
    }

    private fun photoFolders(): List<String> =
        SystemFileSystem.list(Path(directory, "assessments")).map { it.name }.filter { it != "source" }

    @Test
    fun anImportedAssessmentIsSavedWithItsPhotos() =
        runTest {
            val saved = mutableListOf<BuildingAssessment>()

            val notice = importBundle(bundleWithOnePhoto(), transfer, save = { saved += it }, discardPhotos = {})

            // The notice knows which assessment it is about, so it can lead to it.
            assertEquals(TransferNotice.Imported("Carried home", photosNotRestored = 0, saved.single().id), notice)
            assertEquals(listOf(saved.single().id), photoFolders())
        }

    @Test
    fun aFailedSaveAfterRestoringPhotosLeavesNothingBehind() =
        runTest {
            val notice =
                importBundle(
                    text = bundleWithOnePhoto(),
                    transfer = transfer,
                    save = { throw IOException("disk full") },
                    discardPhotos = photoStore::deleteAll,
                )

            assertEquals(TransferNotice.Failed(BundleFailure.STORAGE), notice)
            assertTrue(photoFolders().isEmpty())
        }

    @Test
    fun aFileThatIsNotABundleIsRejectedWithoutSavingAnything() =
        runTest {
            val notice =
                importBundle("not a bundle", transfer, save = { error("must not be saved") }, discardPhotos = {})

            assertEquals(TransferNotice.Failed(BundleFailure.UNREADABLE), notice)
        }

    @Test
    fun aFileFarBeyondTheBundleLimitIsNotEvenRead() {
        assertFalse(isTooLargeToImport(20_000))
        assertFalse(isTooLargeToImport(AssessmentBundleCodec.MAX_BUNDLE_CHARS.toLong()))
        assertTrue(isTooLargeToImport(AssessmentBundleCodec.MAX_BUNDLE_CHARS * 2L))
    }

    @Test
    fun aStagedExportSurvivesANewStagingInstanceAndIsClearedAfterwards() =
        runTest {
            val file = Path(directory, ExportStaging.FILE_NAME)

            ExportStaging(file).write("<html>report \"with\" quotes</html>")
            // A recreated activity builds a new instance over the same file.
            val afterRecreation = ExportStaging(file)

            assertEquals("<html>report \"with\" quotes</html>", afterRecreation.read())
            afterRecreation.clear()
            assertNull(afterRecreation.read())
            assertFalse(SystemFileSystem.exists(file))
        }

    @Test
    fun theOutcomeToReportIsRebuiltFromItsSavedKind() {
        assertEquals(TransferNotice.ReportSaved, noticeOf("report"))
        assertEquals(TransferNotice.Exported(photosMissing = 2), noticeOf("bundle:2"))
        // What is saved while the dialog is open comes back unchanged, including "photos were reduced".
        listOf(TransferNotice.Exported(0), TransferNotice.Exported(3, photosScaledDown = true)).forEach { exported ->
            assertEquals(exported, noticeOf(kindOf(exported)))
        }
    }
}
