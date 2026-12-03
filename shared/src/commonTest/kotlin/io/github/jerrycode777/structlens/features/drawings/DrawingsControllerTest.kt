package io.github.jerrycode777.structlens.features.drawings

import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.agent.AgentPhoto
import io.github.jerrycode777.structlens.core.agent.AgentReply
import io.github.jerrycode777.structlens.core.agent.DrawingReadingRequest
import io.github.jerrycode777.structlens.core.agent.FindingExplanationRequest
import io.github.jerrycode777.structlens.core.agent.InterviewRequest
import io.github.jerrycode777.structlens.core.agent.PhotoAnalysisRequest
import io.github.jerrycode777.structlens.core.agent.ScriptedVisionAgent
import io.github.jerrycode777.structlens.core.agent.VisionAgent
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.DrawingContent
import io.github.jerrycode777.structlens.core.domain.DrawingKind
import io.github.jerrycode777.structlens.core.domain.DrawingReading
import io.github.jerrycode777.structlens.core.domain.DrawingSheet
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.evidence.PickedPhoto
import io.github.jerrycode777.structlens.core.evidence.TestImages
import io.github.jerrycode777.structlens.core.evidence.containsAscii
import io.github.jerrycode777.structlens.core.evidence.storedImage
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DrawingsControllerTest {
    private val store =
        EvidencePhotoStore(Path(SystemTemporaryDirectory, "structlens-drawings-ui-${Random.nextLong().toString(16)}"))
    private var stored: BuildingAssessment? = BuildingAssessment(id = "a", title = "Home")
    private val saved = mutableListOf<BuildingAssessment>()
    private val jpeg = TestImages.jpeg(TestImages.JFIF, TestImages.exifWithGps(orientation = 1))

    @AfterTest
    fun cleanUp() = runTest { store.deleteAll("a") }

    private fun controller(agent: VisionAgent? = null) =
        DrawingsController(
            agent = agent,
            photoStore = store,
            // Plays the store: applies the change to what is stored now and records every write.
            update = { _, change ->
                stored?.let(change)?.also {
                    stored = it
                    saved += it
                }
            },
            // The test images have no decodable pixels, so they are passed on as stored.
            loadPhoto = { image -> store.read(image)?.let { AgentPhoto(image.id, image.subject, "image/jpeg", it) } },
        )

    private val current: BuildingAssessment get() = assertNotNull(stored)

    private suspend fun DrawingsController.addSheet(): DrawingSheet {
        assertNull(add(current, PickedPhoto(jpeg)))
        return current.drawings.last()
    }

    /** A live agent double: it is not synthetic, so consent is required before it is called. */
    private class Live : VisionAgent {
        var drawingCalls = 0
        override val isSynthetic = false

        override suspend fun analysePhoto(request: PhotoAnalysisRequest) = AgentReply.Proposal()

        override suspend fun continueInterview(request: InterviewRequest) = AgentReply.Proposal()

        override suspend fun explainFinding(request: FindingExplanationRequest) = AgentReply.Proposal()

        override suspend fun readDrawing(request: DrawingReadingRequest): AgentReply {
            drawingCalls++
            return AgentReply.Failure(AgentFailure.NETWORK)
        }
    }

    @Test
    fun aPickedImageBecomesASheetWithItsMetadataRemovedAndIsNotEvidence() =
        runTest {
            val sheet = controller().addSheet()

            assertEquals(DrawingKind.UNKNOWN, sheet.kind)
            val bytes = assertNotNull(store.read(sheet.storedImage(), "a"))
            assertFalse(bytes.containsAscii("Exif"))
            assertTrue(current.evidence.isEmpty())
            assertEquals(1, saved.size)
        }

    @Test
    fun aPdfOrAnyOtherFileIsRefusedAndNothingIsKept() =
        runTest {
            val notice = controller().add(current, PickedPhoto("%PDF-1.7 not an image".encodeToByteArray()))

            assertEquals(DrawingsNotice.UnsupportedImage, notice)
            assertTrue(current.drawings.isEmpty())
            assertTrue(saved.isEmpty())
        }

    @Test
    fun noMoreThanTheLimitOfSheetsIsKept() =
        runTest {
            stored = current.copy(drawings = (1..DrawingSheet.MAX_SHEETS).map { DrawingSheet("s$it", "a/s$it.jpg") })

            assertEquals(DrawingsNotice.TooManySheets, controller().add(current, PickedPhoto(jpeg)))
            assertEquals(DrawingSheet.MAX_SHEETS, current.drawings.size)
        }

    @Test
    fun aSheetAddedToAnAssessmentThatWasDeletedMeanwhileLeavesNoFileBehind() =
        runTest {
            val before = current
            stored = null

            assertEquals(DrawingsNotice.AssessmentGone, controller().add(before, PickedPhoto(jpeg)))
            assertTrue(saved.isEmpty())
        }

    @Test
    fun kindAndNoteAreSavedOnTheirSheetOnly() =
        runTest {
            val controller = controller()
            val first = controller.addSheet()
            val second = controller.addSheet()

            controller.setKind("a", first.id, DrawingKind.STRUCTURAL)
            controller.setNote("a", first.id, "  Foundation\nplan  ")

            assertEquals(first.copy(kind = DrawingKind.STRUCTURAL, note = "Foundation plan"), current.drawings[0])
            assertEquals(second, current.drawings[1])
            controller.setNote("a", first.id, "   ")
            assertNull(current.drawings[0].note)
        }

    @Test
    fun removingASheetDeletesItsImageToo() =
        runTest {
            val controller = controller()
            val kept = controller.addSheet()
            val removed = controller.addSheet()

            controller.remove("a", removed)

            assertEquals(listOf(kept), current.drawings)
            assertNull(store.read(removed.storedImage(), "a"))
            assertNotNull(store.read(kept.storedImage(), "a"))
        }

    @Test
    fun aReadingIsSavedOnItsSheetAndChangesNothingElse() =
        runTest {
            val agent =
                ScriptedVisionAgent.describingDrawings(
                    DrawingKind.STRUCTURAL,
                    shows = setOf(DrawingContent.FOUNDATION_PLAN),
                )
            val controller = controller(agent)
            val sheet = controller.addSheet()
            controller.setKind("a", sheet.id, DrawingKind.OTHER)
            val before = current

            assertNull(controller.read(before, sheet.id, ownerAgreedToSend = false))

            val reading = DrawingReading(DrawingKind.STRUCTURAL, true, setOf(DrawingContent.FOUNDATION_PLAN))
            assertEquals(before.copy(drawings = listOf(before.drawings.single().copy(reading = reading))), current)
            // The owner's own word stays; the reading is kept beside it.
            assertEquals(DrawingKind.OTHER, current.drawings.single().effectiveKind)
            assertFalse(controller.requiresConsent)
        }

    @Test
    fun withoutAnAgentThereIsNoReadingAndWithALiveOneNothingIsSentWithoutConsent() =
        runTest {
            val none = controller()
            val sheet = none.addSheet()
            assertFalse(none.hasAssistant)
            assertEquals(
                DrawingsNotice.AssistantFailed(AgentFailure.NOT_CONFIGURED),
                none.read(current, sheet.id, ownerAgreedToSend = true),
            )

            val live = Live()
            val withLive = controller(live)
            assertTrue(withLive.requiresConsent)
            assertEquals(
                DrawingsNotice.AssistantFailed(AgentFailure.CONSENT_REQUIRED),
                withLive.read(current, sheet.id, ownerAgreedToSend = false),
            )
            assertEquals(0, live.drawingCalls)

            val writesBefore = saved.size
            assertEquals(
                DrawingsNotice.AssistantFailed(AgentFailure.NETWORK),
                withLive.read(current, sheet.id, ownerAgreedToSend = true),
            )
            assertEquals(1, live.drawingCalls)
            assertEquals(writesBefore, saved.size, "A failed reading writes nothing")
        }

    @Test
    fun aModelThatDescribesNothingIsReportedAsSuch() =
        runTest {
            val controller = controller(ScriptedVisionAgent())
            val sheet = controller.addSheet()

            assertEquals(DrawingsNotice.NothingRecorded, controller.read(current, sheet.id, ownerAgreedToSend = false))
            assertNull(current.drawings.single().reading)
        }
}
