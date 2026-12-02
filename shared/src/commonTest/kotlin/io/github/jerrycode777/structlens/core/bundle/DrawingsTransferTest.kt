package io.github.jerrycode777.structlens.core.bundle

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.DrawingContent
import io.github.jerrycode777.structlens.core.domain.DrawingKind
import io.github.jerrycode777.structlens.core.domain.DrawingReading
import io.github.jerrycode777.structlens.core.domain.DrawingSheet
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.ObservationLocation
import io.github.jerrycode777.structlens.core.domain.PhotoRegion
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import io.github.jerrycode777.structlens.core.evidence.DrawingImportResult
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.evidence.PhotoImportResult
import io.github.jerrycode777.structlens.core.evidence.PickedPhoto
import io.github.jerrycode777.structlens.core.evidence.TestImages
import io.github.jerrycode777.structlens.core.evidence.containsAscii
import io.github.jerrycode777.structlens.core.evidence.importDrawing
import io.github.jerrycode777.structlens.core.evidence.storedImage
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Sheets of drawings are stored, saved and moved between devices like photos, without being photos. */
class DrawingsTransferTest {
    private val root = Path(SystemTemporaryDirectory, "structlens-drawings-${Random.nextLong().toULong()}")
    private val phone = EvidencePhotoStore(Path(root, "phone"))
    private val desktop = EvidencePhotoStore(Path(root, "desktop"))
    private var counter = 0
    private val newId = { "imported-${++counter}" }
    private val plainJpeg = TestImages.jpeg(TestImages.JFIF)
    private val jpegWithLocation = TestImages.jpeg(TestImages.JFIF, TestImages.exifWithGps(orientation = 1))

    @AfterTest
    fun cleanUp() =
        runTest {
            (listOf("original") + (1..20).map { "imported-$it" }).forEach {
                phone.deleteAll(it)
                desktop.deleteAll(it)
            }
            listOf("phone", "desktop").forEach { SystemFileSystem.delete(Path(root, it), mustExist = false) }
            SystemFileSystem.delete(root, mustExist = false)
        }

    private suspend fun sheetOnPhone(bytes: ByteArray = plainJpeg): DrawingSheet =
        assertIs<DrawingImportResult.Imported>(phone.importDrawing("original", PickedPhoto(bytes))).sheet

    private val reading =
        DrawingReading(DrawingKind.STRUCTURAL, isLegible = true, shows = setOf(DrawingContent.COLUMN_LAYOUT))

    @Test
    fun aSheetIsStoredWithItsMetadataRemovedAndIsNotEvidence() =
        runTest {
            val sheet = sheetOnPhone(jpegWithLocation)

            val stored = assertNotNull(phone.read(sheet.storedImage(), "original"))
            assertFalse(stored.containsAscii("Exif"), "The location recorded by the camera is gone")
            assertTrue(sheet.uri.startsWith("original/"))
            assertEquals(DrawingKind.UNKNOWN, sheet.kind)
            assertNull(sheet.reading)

            assertEquals(
                DrawingImportResult.UnsupportedImage,
                phone.importDrawing("original", PickedPhoto("%PDF-1.7".encodeToByteArray())),
            )
            val assessment = BuildingAssessment(id = "original", title = "Home", drawings = listOf(sheet))
            assertTrue(assessment.evidence.isEmpty())
        }

    @Test
    fun theOwnersWordWinsOverTheReadingAndEachIsAttributed() {
        val unread = DrawingSheet("s", "a/s.jpg")
        assertEquals(DrawingKind.UNKNOWN, unread.effectiveKind)
        assertNull(unread.kindSource)
        assertTrue(unread.isReadable)

        val readOnly = unread.copy(reading = reading)
        assertEquals(DrawingKind.STRUCTURAL, readOnly.effectiveKind)
        assertEquals(InformationSource.AI_VISUAL_ANALYSIS, readOnly.kindSource)

        val declared = readOnly.copy(kind = DrawingKind.ARCHITECTURAL)
        assertEquals(DrawingKind.ARCHITECTURAL, declared.effectiveKind)
        assertEquals(InformationSource.OWNER_DECLARED, declared.kindSource)

        assertFalse(unread.copy(reading = reading.copy(isLegible = false)).isReadable)
        assertEquals("Ground floor, sheet 2", DrawingSheet.noteOf("  Ground floor,\n sheet 2 "))
        assertNull(DrawingSheet.noteOf("   "))
        assertEquals(DrawingSheet.MAX_NOTE_LENGTH, assertNotNull(DrawingSheet.noteOf("x".repeat(500))).length)
    }

    @Test
    fun drawingsSurviveStorageAndFilesWrittenBeforeThemStillLoad() {
        val sheet = DrawingSheet("s", "a/s.jpg", DrawingKind.STRUCTURAL, "Foundation plan", reading)
        val withDrawings =
            BuildingAssessment(id = "a", title = "Home", drawings = listOf(sheet, DrawingSheet("t", "a/t.png")))
        assertEquals(withDrawings, AssessmentCodec.decodeOrNull(AssessmentCodec.encode(withDrawings)))

        val without = BuildingAssessment(id = "a", title = "Home")
        assertEquals(without, AssessmentCodec.decodeOrNull(AssessmentCodec.encode(without)))
        val current = AssessmentCodec.encode(without)
        val older = current.replace(Regex(""",\s*"drawings": \[\s*]"""), "")
        assertTrue("\"drawings\"" in current)
        assertFalse("\"drawings\"" in older)
        assertEquals(without, AssessmentCodec.decodeOrNull(older))
    }

    @Test
    fun sheetsTravelInABundleWithTheirKindNoteAndReadingAndGetNewIds() =
        runTest {
            val first = sheetOnPhone().copy(kind = DrawingKind.STRUCTURAL, note = "Foundation plan", reading = reading)
            val second = sheetOnPhone()
            val original = BuildingAssessment(id = "original", title = "Home", drawings = listOf(first, second))

            val exported = assertIs<BundleExportResult.Exported>(AssessmentTransfer(phone).export(original))
            assertEquals(0, exported.photosMissing)
            val imported =
                assertIs<BundleImportResult.Imported>(AssessmentTransfer(desktop, newId).import(exported.text))

            assertEquals(0, imported.photosNotRestored)
            val arrived = imported.assessment.drawings
            assertEquals(2, arrived.size)
            assertEquals(first.copy(id = arrived[0].id, uri = arrived[0].uri), arrived[0])
            assertNotEquals(first.id, arrived[0].id)
            assertTrue(arrived.all { it.uri.startsWith(imported.assessment.id + "/") })
            assertContentEquals(
                phone.read(first.storedImage(), "original"),
                desktop.read(arrived[0].storedImage(), imported.assessment.id),
            )
            assertTrue(imported.assessment.evidence.isEmpty(), "A sheet never turns into evidence on the way")
        }

    @Test
    fun aSheetWhoseImageIsMissingIsKeptAsARecordAndCounted() =
        runTest {
            val kept = sheetOnPhone()
            val lost = sheetOnPhone().copy(kind = DrawingKind.ARCHITECTURAL)
            phone.delete(lost.storedImage())
            val original = BuildingAssessment(id = "original", title = "Home", drawings = listOf(kept, lost))

            val exported = assertIs<BundleExportResult.Exported>(AssessmentTransfer(phone).export(original))
            val imported =
                assertIs<BundleImportResult.Imported>(AssessmentTransfer(desktop, newId).import(exported.text))

            assertEquals(1, exported.photosMissing)
            assertEquals(1, imported.photosNotRestored)
            val record = imported.assessment.drawings[1]
            assertEquals(DrawingKind.ARCHITECTURAL, record.kind)
            assertNull(desktop.read(record.storedImage(), imported.assessment.id))
        }

    @Test
    fun aBundleWithAnAbsurdNumberOfSheetsIsRefused() =
        runTest {
            val sheets = (0..DrawingSheet.MAX_SHEETS).map { DrawingSheet("s$it", "x/s$it.jpg") }
            val text =
                assertNotNull(
                    AssessmentBundleCodec.encode(BuildingAssessment("x", "Home", drawings = sheets), emptyMap()),
                )

            assertEquals(
                BundleImportResult.Failed(BundleFailure.TOO_LARGE),
                AssessmentTransfer(desktop, newId).import(text),
            )
        }

    @Test
    fun thePlacesMarkedInAPhotoFollowThePhotoToItsNewId() =
        runTest {
            val wall =
                assertIs<PhotoImportResult.Imported>(
                    phone.import("original", ElementType.WALL, PickedPhoto(plainJpeg)),
                ).evidence
            val crack =
                StructuralObservation(
                    id = "o1",
                    indicator = StructuralIndicator.DIAGONAL_CRACK,
                    element = ElementType.WALL,
                    description = "A diagonal crack.",
                    source = InformationSource.AI_VISUAL_ANALYSIS,
                    confidence = EvidenceConfidence.MEDIUM,
                    evidenceIds = listOf(wall.id),
                    locations = listOf(ObservationLocation(wall.id, PhotoRegion.point(0.3, 0.7))),
                )
            val original = BuildingAssessment("original", "Home", evidence = listOf(wall), observations = listOf(crack))

            val exported = assertIs<BundleExportResult.Exported>(AssessmentTransfer(phone).export(original))
            val imported =
                assertIs<BundleImportResult.Imported>(
                    AssessmentTransfer(desktop, newId).import(exported.text),
                ).assessment

            val newPhotoId = imported.evidence.single().id
            assertNotEquals(wall.id, newPhotoId)
            assertEquals(
                listOf(ObservationLocation(newPhotoId, PhotoRegion.point(0.3, 0.7))),
                imported.observations.single().locations,
            )
        }
}
