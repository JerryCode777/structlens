package io.github.jerrycode777.structlens.core.bundle

import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.AppearanceColour
import io.github.jerrycode777.structlens.core.domain.AppearanceFinish
import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.PlanDimension
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanExchange
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanLabel
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.PlanSymbol
import io.github.jerrycode777.structlens.core.domain.PlanSymbolKind
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import io.github.jerrycode777.structlens.core.domain.WallFinish
import io.github.jerrycode777.structlens.core.domain.confirmedPlanOf
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.evidence.PhotoImportResult
import io.github.jerrycode777.structlens.core.evidence.PickedPhoto
import io.github.jerrycode777.structlens.core.evidence.TestImages
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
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

class AssessmentTransferTest {
    private val root = Path(SystemTemporaryDirectory, "structlens-bundle-${Random.nextLong().toULong()}")
    private val phone = EvidencePhotoStore(Path(root, "phone"))
    private val desktop = EvidencePhotoStore(Path(root, "desktop"))
    private val usedIds = mutableListOf<String>()
    private var counter = 0
    private val newId = { "imported-${++counter}".also(usedIds::add) }
    private val jpeg = TestImages.jpeg(TestImages.JFIF)
    private val png =
        TestImages.PNG_SIGNATURE + TestImages.pngChunk("IHDR", ByteArray(13)) +
            TestImages.pngChunk("IEND", ByteArray(0))

    @AfterTest
    fun cleanUp() =
        runTest {
            (usedIds + "original").forEach {
                phone.deleteAll(it)
                desktop.deleteAll(it)
            }
            listOf("phone", "desktop").forEach { SystemFileSystem.delete(Path(root, it), mustExist = false) }
            SystemFileSystem.delete(root, mustExist = false)
        }

    /** An assessment on the "phone" with two stored photos and an observation that points to one. */
    private suspend fun assessmentOnPhone(): BuildingAssessment {
        val wall =
            assertIs<PhotoImportResult.Imported>(
                phone.import("original", ElementType.WALL, PickedPhoto(jpeg), "Front room"),
            ).evidence
        val column =
            assertIs<PhotoImportResult.Imported>(
                phone.import("original", ElementType.COLUMN, PickedPhoto(png)),
            ).evidence
        return BuildingAssessment(
            id = "original",
            title = "Casa de la Av. Ejército #12",
            profile = BuildingProfile(storeys = 2),
            evidence = listOf(wall.copy(quality = EvidenceQuality.SUFFICIENT), column),
            observations =
                listOf(
                    StructuralObservation(
                        id = "obs-1",
                        indicator = StructuralIndicator.DIAGONAL_CRACK,
                        element = ElementType.WALL,
                        description = "A diagonal crack starts at the window corner.",
                        source = InformationSource.AI_VISUAL_ANALYSIS,
                        confidence = EvidenceConfidence.MEDIUM,
                        evidenceIds = listOf(wall.id),
                    ),
                ),
        )
    }

    private suspend fun exported(assessment: BuildingAssessment): BundleExportResult.Exported =
        assertIs<BundleExportResult.Exported>(AssessmentTransfer(phone).export(assessment))

    @Test
    fun anAssessmentTravelsWithItsPhotosAndKeepsItsContent() =
        runTest {
            val original = assessmentOnPhone()

            val bundle = exported(original)
            val result = assertIs<BundleImportResult.Imported>(AssessmentTransfer(desktop, newId).import(bundle.text))

            assertEquals("casa-de-la-av-ej-rcito-12.structlens-bundle.json", bundle.suggestedFileName)
            assertEquals(0, bundle.photosMissing)
            assertEquals(0, result.photosNotRestored)
            val imported = result.assessment
            assertEquals(original.title, imported.title)
            assertEquals(original.profile, imported.profile)
            assertEquals(
                original.evidence.map { it.subject to it.quality },
                imported.evidence.map {
                    it.subject to
                        it.quality
                },
            )
            assertEquals("Front room", imported.evidence.first().caption)
            // The photos exist on the desktop, byte for byte, under the new assessment.
            original.evidence.zip(imported.evidence).forEach { (before, after) ->
                assertContentEquals(assertNotNull(phone.read(before)), assertNotNull(desktop.read(after)))
                assertTrue(after.uri.startsWith("${imported.id}/"))
            }
            // The observation still points to the wall photo, under its new id.
            assertEquals(listOf(imported.evidence.first().id), imported.observations.single().evidenceIds)
        }

    @Test
    fun theDrawnPlanAndItsConfirmedPlanTravelAndAreHeldToTheirLimitsOnTheWayIn() =
        runTest {
            val ink =
                PlanStroke(
                    listOf(PlanPoint(0.0, 0.0), PlanPoint(40.0, 0.0), PlanPoint(40.0, 20.0), PlanPoint(0.0, 20.0)),
                )
            val drawing =
                PlanDrawing(strokes = listOf(ink), labels = listOf(PlanLabel("street", PlanPoint(20.0, 30.0))))
            val outline = listOf(PlanPoint(0.0, 0.0), PlanPoint(1.0, 0.0), PlanPoint(1.0, 0.5), PlanPoint(0.0, 0.5))
            val plan = assertNotNull(confirmedPlanOf(drawing, PlanProposal(outline = outline), PlanProposer.LOCAL_TIDY))
            val original = assessmentOnPhone().copy(planDrawing = drawing, confirmedPlan = plan)

            val imported =
                assertIs<BundleImportResult.Imported>(
                    AssessmentTransfer(desktop, newId).import(exported(original).text),
                ).assessment

            assertEquals(drawing, imported.planDrawing)
            assertEquals(plan, imported.confirmedPlan)

            // A file made elsewhere: ink that cannot be drawn and a plan that is not one are not taken in.
            val broken =
                original.copy(
                    planDrawing =
                        drawing.copy(
                            strokes = listOf(ink, PlanStroke(listOf(PlanPoint(Double.MAX_VALUE, 0.0)))),
                        ),
                    confirmedPlan = plan.copy(proposal = PlanProposal(outline = outline.take(2))),
                )
            val cleaned =
                assertIs<BundleImportResult.Imported>(
                    AssessmentTransfer(
                        desktop,
                        newId,
                    ).import(AssessmentCodec.encode(broken.copy(evidence = emptyList()))),
                ).assessment
            assertEquals(drawing, cleaned.planDrawing)
            assertNull(cleaned.confirmedPlan)
        }

    @Test
    fun stampsMeasureLinesAndThePlanInterviewTravelAndAreHeldToTheirLimitsOnTheWayIn() =
        runTest {
            val ink =
                PlanStroke(
                    listOf(PlanPoint(0.0, 0.0), PlanPoint(40.0, 0.0), PlanPoint(40.0, 20.0), PlanPoint(0.0, 20.0)),
                )
            val drawing =
                PlanDrawing(
                    strokes = listOf(ink),
                    symbols = listOf(PlanSymbol(PlanSymbolKind.COLUMN, PlanPoint(0.0, 20.0))),
                    dimensions = listOf(PlanDimension(PlanPoint(0.0, 24.0), PlanPoint(40.0, 24.0), metres = 8.0)),
                )
            val outline = listOf(PlanPoint(0.0, 0.0), PlanPoint(1.0, 0.0), PlanPoint(1.0, 0.5), PlanPoint(0.0, 0.5))
            val columns = PlanQuestion("columns", "How many columns are there?", PlanQuestionKind.COUNT)
            val answered = assertNotNull(PlanInterview().asking(columns)?.answering("columns", null))
            val plan =
                assertNotNull(
                    confirmedPlanOf(drawing, PlanProposal(outline = outline), PlanProposer.AI_INFERENCE, answered),
                )
            val waiting = assertNotNull(PlanInterview().asking(columns.copy(id = "more")))
            val original =
                assessmentOnPhone().copy(
                    planDrawing = drawing,
                    confirmedPlan = plan,
                    planInterview = waiting,
                )

            val imported =
                assertIs<BundleImportResult.Imported>(
                    AssessmentTransfer(desktop, newId).import(exported(original).text),
                ).assessment

            assertEquals(drawing, imported.planDrawing)
            assertEquals(plan, imported.confirmedPlan)
            assertEquals(
                8.0,
                imported.confirmedPlan
                    ?.declaredLengths
                    ?.single()
                    ?.metres,
            )
            assertEquals(
                true,
                imported.confirmedPlan
                    ?.interview
                    ?.exchanges
                    ?.single()
                    ?.answer
                    ?.isUnknown,
            )
            assertEquals(waiting, imported.planInterview)

            // A file made elsewhere: a length that is not one, a question that cannot be asked.
            val broken =
                original.copy(
                    evidence = emptyList(),
                    planDrawing = drawing.copy(dimensions = drawing.dimensions.map { it.copy(metres = -8.0) }),
                    confirmedPlan =
                        plan.copy(
                            declaredLengths = plan.declaredLengths.map { it.copy(metres = 1e9) },
                            interview = PlanInterview(listOf(PlanExchange(columns.copy(text = "a\nb")))),
                        ),
                    planInterview = PlanInterview(listOf(PlanExchange(columns.copy(id = "")))),
                )
            val cleaned =
                assertIs<BundleImportResult.Imported>(
                    AssessmentTransfer(desktop, newId).import(AssessmentCodec.encode(broken)),
                ).assessment
            // The line stays drawn, without its number.
            assertEquals(listOf(null), cleaned.planDrawing?.dimensions?.map { it.metres })
            assertEquals(emptyList(), cleaned.confirmedPlan?.declaredLengths.orEmpty())
            assertNotNull(cleaned.confirmedPlan)
            assertNull(cleaned.confirmedPlan?.interview)
            assertNull(cleaned.planInterview)
        }

    @Test
    fun theAppearanceTravelsAndItsColoursFollowTheirPhotosToTheNewIds() =
        runTest {
            val phoneCopy = assessmentOnPhone()
            val wall = phoneCopy.evidence.first()
            val original =
                phoneCopy.copy(
                    appearance =
                        BuildingAppearance(
                            wallColour = AppearanceColour.seenInPhoto(0xB5533C, wall.id),
                            roofColour = AppearanceColour.chosenByOwner(0x8A8F94),
                            // Not a photo of this assessment, and not a colour.
                            doorColour = AppearanceColour.seenInPhoto(0x5B3A1E, "someone-else"),
                            windowFrameColour = AppearanceColour.chosenByOwner(-5),
                            wallFinish = AppearanceFinish.seenInPhoto(WallFinish.PLASTERED, wall.id),
                        ),
                )

            val imported =
                assertIs<BundleImportResult.Imported>(
                    AssessmentTransfer(desktop, newId).import(exported(original).text),
                ).assessment

            val appearance = assertNotNull(imported.appearance)
            val newWallId = imported.evidence.first().id
            assertTrue(newWallId != wall.id)
            assertEquals(AppearanceColour.seenInPhoto(0xB5533C, newWallId), appearance.wallColour)
            assertEquals(AppearanceFinish.seenInPhoto(WallFinish.PLASTERED, newWallId), appearance.wallFinish)
            assertEquals(AppearanceColour.chosenByOwner(0x8A8F94), appearance.roofColour)
            assertNull(appearance.doorColour)
            assertNull(appearance.windowFrameColour)
        }

    @Test
    fun anImportNeverReusesAnIdSoNothingIsOverwritten() =
        runTest {
            val original = assessmentOnPhone()
            val text = exported(original).text

            // Import twice on the device that already holds the original.
            val transfer = AssessmentTransfer(phone, newId)
            val first = assertIs<BundleImportResult.Imported>(transfer.import(text)).assessment
            val second = assertIs<BundleImportResult.Imported>(transfer.import(text)).assessment

            assertEquals(3, setOf(original.id, first.id, second.id).size)
            val evidenceIds = (original.evidence + first.evidence + second.evidence).map { it.id }
            assertEquals(evidenceIds.size, evidenceIds.toSet().size)
            original.evidence.forEach { assertNotNull(phone.read(it), "the original photos are untouched") }
            phone.deleteAll(first.id)
            assertNotNull(phone.read(second.evidence.first()))
            assertNotNull(phone.read(original.evidence.first()))
        }

    @Test
    fun idsAndPathsInsideAFileCannotChooseWhereThingsAreStored() =
        runTest {
            val hostile =
                BuildingAssessment(
                    id = "../../outside",
                    title = "x",
                    evidence = listOf(Evidence("../../../escape", ElementType.WALL, "/etc/passwd")),
                )
            val text = assertNotNull(AssessmentBundleCodec.encode(hostile, mapOf("../../../escape" to jpeg)))

            val imported =
                assertIs<BundleImportResult.Imported>(
                    AssessmentTransfer(desktop, newId).import(text),
                ).assessment

            assertEquals("imported-1", imported.id)
            val evidence = imported.evidence.single()
            assertTrue(evidence.uri.startsWith("imported-1/"))
            assertFalse(".." in evidence.uri)
            assertNotNull(desktop.read(evidence))
        }

    @Test
    fun photosThatAreMissingOrNotImagesAreReportedAndTheRestIsKept() =
        runTest {
            val original = assessmentOnPhone()
            phone.delete(original.evidence[1])
            val bundle = exported(original)
            assertEquals(1, bundle.photosMissing)

            val wallId = original.evidence[0].id
            val tampered =
                assertNotNull(
                    AssessmentBundleCodec.encode(
                        original,
                        mapOf(wallId to "not an image".encodeToByteArray()),
                    ),
                )
            val result = assertIs<BundleImportResult.Imported>(AssessmentTransfer(desktop, newId).import(tampered))

            assertEquals(2, result.photosNotRestored)
            assertEquals(2, result.assessment.evidence.size)
            result.assessment.evidence.forEach { assertNull(desktop.read(it)) }
            assertEquals(
                1,
                result.assessment.observations
                    .single()
                    .evidenceIds.size,
            )
        }

    /** Three photo records; the middle one has no photo in the file, so the import asks for a new id there. */
    private fun bundleWithAGapInTheMiddle(): String {
        val records = listOf("first", "gap", "third").map { Evidence(it, ElementType.WALL, "x/$it.jpg") }
        val assessment = BuildingAssessment(id = "source", title = "Three photos", evidence = records)
        return assertNotNull(AssessmentBundleCodec.encode(assessment, mapOf("first" to jpeg, "third" to jpeg)))
    }

    @Test
    fun aCancelledImportLeavesNoHalfImportedFolderBehind() =
        runTest {
            lateinit var job: Job
            var calls = 0
            // The first id is the assessment's; the second is asked for at the gap, after one photo was stored.
            val cancelling = {
                if (++calls == 2) job.cancel()
                "cancelled-$calls".also(usedIds::add)
            }
            val text = bundleWithAGapInTheMiddle()

            job = launch { AssessmentTransfer(desktop, cancelling).import(text) }
            job.join()

            assertTrue(job.isCancelled)
            assertFalse(SystemFileSystem.exists(Path(root, "desktop", "cancelled-1")))
        }

    @Test
    fun anUnexpectedFailureDuringImportIsTypedAndCleansUp() =
        runTest {
            var calls = 0
            val failing = {
                if (++calls == 2) error("id source broke")
                "failing-$calls".also(usedIds::add)
            }

            val result = AssessmentTransfer(desktop, failing).import(bundleWithAGapInTheMiddle())

            assertEquals(BundleImportResult.Failed(BundleFailure.STORAGE), result)
            assertFalse(SystemFileSystem.exists(Path(root, "desktop", "failing-1")))
        }

    @Test
    fun manyRecordsPointingAtOnePhotoStoreItOnce() =
        runTest {
            val repeated = List(300) { Evidence("same", ElementType.WALL, "x/same.jpg") }
            val assessment = BuildingAssessment(id = "source", title = "Repeated", evidence = repeated)
            val text = assertNotNull(AssessmentBundleCodec.encode(assessment, mapOf("same" to jpeg)))

            val imported =
                assertIs<BundleImportResult.Imported>(
                    AssessmentTransfer(desktop, newId).import(text),
                ).assessment

            assertEquals(1, imported.evidence.size)
            assertEquals(1, SystemFileSystem.list(Path(root, "desktop", imported.id)).size)
        }

    @Test
    fun aBundleWithAnAbsurdNumberOfPhotoRecordsIsRefused() =
        runTest {
            val many =
                List(
                    AssessmentBundleCodec.MAX_EVIDENCE_RECORDS + 1,
                ) { Evidence("e$it", ElementType.WALL, "x/e$it.jpg") }
            val text =
                assertNotNull(
                    AssessmentBundleCodec.encode(BuildingAssessment("source", "Many", evidence = many), emptyMap()),
                )

            assertEquals(
                BundleImportResult.Failed(BundleFailure.TOO_LARGE),
                AssessmentTransfer(desktop, newId).import(text),
            )
            assertTrue(usedIds.isEmpty())
        }

    @Test
    fun photosThatDoNotFitAtFullSizeAreExportedSmallerInsteadOfFailing() =
        runTest {
            val original = assessmentOnPhone()
            val fullSize = exported(original).text.length
            val small = TestImages.jpeg()
            var shrunk = 0
            val shrink: suspend (ByteArray) -> ByteArray = {
                shrunk++
                small
            }

            val tight = AssessmentTransfer(phone, maxBundleChars = fullSize - 1, shrink = shrink).export(original)
            val roomy = AssessmentTransfer(phone, maxBundleChars = fullSize, shrink = shrink).export(original)

            val reduced = assertIs<BundleExportResult.Exported>(tight)
            assertTrue(reduced.photosScaledDown)
            assertTrue(reduced.text.length < fullSize)
            assertEquals(2, shrunk)
            assertFalse(assertIs<BundleExportResult.Exported>(roomy).photosScaledDown)
            // The smaller copies import like any other photo.
            val imported =
                assertIs<BundleImportResult.Imported>(AssessmentTransfer(desktop, newId).import(reduced.text))
            assertEquals(0, imported.photosNotRestored)
            assertContentEquals(small, desktop.read(imported.assessment.evidence.first()))
        }

    @Test
    fun exportStillFailsWhenEvenSmallerPhotosDoNotFitAndKeepsPhotosThatCannotBeScaled() =
        runTest {
            val original = assessmentOnPhone()
            val unscalable: suspend (ByteArray) -> ByteArray = { error("unsupported format") }

            val result = AssessmentTransfer(phone, maxBundleChars = 200, shrink = unscalable).export(original)

            assertEquals(BundleExportResult.Failed(BundleFailure.TOO_LARGE), result)
        }

    @Test
    fun aRecordPointingIntoAnotherAssessmentsFolderIsNotExported() =
        runTest {
            val original = assessmentOnPhone()
            val foreign = original.evidence.first()
            val other = BuildingAssessment(id = "other", title = "Other", evidence = listOf(foreign))

            val bundle = exported(other)

            assertEquals(1, bundle.photosMissing)
            val decoded = assertIs<BundleDecodeResult.Decoded>(AssessmentBundleCodec.decode(bundle.text)).bundle
            assertTrue(decoded.photos.isEmpty())
        }

    @Test
    fun aPlainAssessmentFileImportsAsABundleWithoutPhotos() =
        runTest {
            val plain = AssessmentCodec.encode(BuildingAssessment(id = "old", title = "From an older export"))

            val result = assertIs<BundleImportResult.Imported>(AssessmentTransfer(desktop, newId).import(plain))

            assertEquals("From an older export", result.assessment.title)
            assertNotEquals("old", result.assessment.id)
        }

    @Test
    fun corruptInputIsATypedFailureNeverAnException() =
        runTest {
            val good = exported(assessmentOnPhone()).text
            val minimal = """{"id":"a","title":"t"}"""
            val corrupt =
                listOf(
                    "",
                    "not json at all",
                    "[1, 2, 3]",
                    """{"assessment":{"id":"a","title":"t"}}""",
                    """{"formatVersion":"one","assessment":{"id":"a","title":"t"}}""",
                    """{"formatVersion":1}""",
                    """{"formatVersion":1,"assessment":{"id":"a","title":"t","profile":{"primaryMaterial":"X"}}}""",
                    """{"formatVersion":1,"assessment":$minimal,"photos":[{"evidenceId":"e","base64":"%%%"}]}""",
                    good.take(good.length / 2),
                )
            for (text in corrupt) {
                val result = AssessmentTransfer(desktop, newId).import(text)
                assertEquals(BundleImportResult.Failed(BundleFailure.UNREADABLE), result, text.take(60))
            }
            assertTrue(usedIds.isEmpty(), "Nothing is stored for an unreadable file")
        }

    @Test
    fun aFileFromANewerVersionIsRefusedEvenIfItsContentIsUnknown() =
        runTest {
            val newer = """{"formatVersion":2,"assessment":{"id":"a","title":"t","somethingNew":{"x":1}}}"""

            assertEquals(
                BundleImportResult.Failed(BundleFailure.NEWER_FORMAT),
                AssessmentTransfer(desktop, newId).import(newer),
            )
            assertEquals(BundleDecodeResult.Failed(BundleFailure.NEWER_FORMAT), AssessmentBundleCodec.decode(newer))
        }

    @Test
    fun oversizedBundlesAreRefusedInBothDirections() =
        runTest {
            val tooManyBytes = ByteArray(AssessmentBundleCodec.MAX_BUNDLE_CHARS / 4 * 3 + 16)

            assertNull(AssessmentBundleCodec.encode(BuildingAssessment("a", "t"), mapOf("e" to tooManyBytes)))
            val oversized = " ".repeat(AssessmentBundleCodec.MAX_BUNDLE_CHARS + 1)
            assertEquals(
                BundleImportResult.Failed(BundleFailure.TOO_LARGE),
                AssessmentTransfer(desktop, newId).import(oversized),
            )
        }

    @Test
    fun theDemoCaseIsNeitherExportedNorImported() =
        runTest {
            val demo = DemoAssessments.unverifiedExpansion
            val demoFile = AssessmentCodec.encode(demo)

            assertEquals(
                BundleExportResult.Failed(BundleFailure.DEMO_ASSESSMENT),
                AssessmentTransfer(phone).export(demo),
            )
            assertEquals(
                BundleImportResult.Failed(BundleFailure.DEMO_ASSESSMENT),
                AssessmentTransfer(desktop, newId).import(demoFile),
            )
        }
}
