package io.github.jerrycode777.structlens.features.inspection

import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.agent.AgentPhoto
import io.github.jerrycode777.structlens.core.agent.AgentReply
import io.github.jerrycode777.structlens.core.agent.ScriptedVisionAgent
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.evidence.PickedPhoto
import io.github.jerrycode777.structlens.core.evidence.TestImages
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class InspectionSessionTest {
    private val directory = Path(SystemTemporaryDirectory, "structlens-session-${Random.nextLong().toString(16)}")
    private val memory = InspectionMemory()
    private val validPhoto = PickedPhoto(TestImages.jpeg(TestImages.JFIF))

    /** Stands in for the app: the stored assessment, replaced by every save. */
    private var stored = BuildingAssessment(id = "a-1", title = "Test home")
    private var saveFails = false
    private var beforeSave: suspend () -> Unit = {}

    private fun TestScope.session(
        vararg replies: AgentReply,
        scope: kotlinx.coroutines.CoroutineScope = this,
    ): InspectionSession {
        // File work runs on the test scheduler, so advanceUntilIdle really waits for it.
        val photoStore = EvidencePhotoStore(directory, dispatcher = StandardTestDispatcher(testScheduler))
        val controller =
            InspectionController(
                agent = ScriptedVisionAgent.replaying(*replies),
                photoStore = photoStore,
                update = { _, change ->
                    beforeSave()
                    if (saveFails) throw IOException("disk full")
                    change(stored).also { stored = it }
                },
                loadPhoto = { evidence ->
                    photoStore.read(evidence)?.let { AgentPhoto(evidence.id, evidence.subject, "image/jpeg", it) }
                },
            )
        return InspectionSession(controller, memory, scope, { "English" }) { stored }
    }

    private fun storedPhotoFiles(): Int {
        val folder = Path(directory, stored.id)
        return if (SystemFileSystem.exists(folder)) SystemFileSystem.list(folder).size else 0
    }

    @Test
    fun anAnswerLeavesTheFieldOnlyOnceItIsInTheInterviewLog() =
        runTest {
            val session = session(AgentReply.Proposal(message = "How old is the house?"), AgentReply.Proposal())
            session.askNextQuestion()
            advanceUntilIdle()

            session.updateAnswerDraft("About ten years.")
            session.sendAnswer()
            advanceUntilIdle()

            assertEquals("About ten years.", stored.interview.single().answer)
            assertEquals("", session.answerDraft)
            assertFalse(session.isBusy)
        }

    @Test
    fun aFailedTurnKeepsTheOwnersTextInTheField() =
        runTest {
            val session =
                session(
                    AgentReply.Proposal(message = "How old is the house?"),
                    AgentReply.Failure(AgentFailure.NETWORK),
                )
            session.askNextQuestion()
            advanceUntilIdle()

            session.updateAnswerDraft("About ten years.")
            session.sendAnswer()
            advanceUntilIdle()

            assertEquals(InspectionNotice.AssistantFailed(AgentFailure.NETWORK), session.notice)
            assertEquals("About ten years.", session.answerDraft)
            assertNull(stored.interview.single().answer)
        }

    @Test
    fun aStorageFailureIsReportedAndTheSessionKeepsWorking() =
        runTest {
            val session =
                session(AgentReply.Proposal(message = "First question?"), AgentReply.Proposal(message = "Again?"))
            saveFails = true

            session.askNextQuestion()
            advanceUntilIdle()

            assertEquals(InspectionNotice.StorageFailed, session.notice)
            assertFalse(session.isBusy)
            assertTrue(stored.interview.isEmpty())

            saveFails = false
            session.askNextQuestion()
            advanceUntilIdle()
            assertEquals(1, stored.interview.size)
        }

    @Test
    fun aPhotoThatCannotBeRecordedIsNotLeftOnDisk() =
        runTest {
            val session = session()
            saveFails = true
            memory.pendingSubject = ElementType.FACADE

            session.onPhotoPicked(validPhoto)
            advanceUntilIdle()

            assertEquals(InspectionNotice.StorageFailed, session.notice)
            assertTrue(stored.evidence.isEmpty())
            assertEquals(0, storedPhotoFiles())
        }

    @Test
    fun aPhotoPickedWhileSomethingElseRunsWaitsItsTurn() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            val session = session(AgentReply.Proposal(message = "First question?"), AgentReply.Proposal())
            beforeSave = { gate.await() }
            session.askNextQuestion()
            advanceUntilIdle()
            assertTrue(session.isBusy)

            memory.pendingSubject = ElementType.WALL
            session.onPhotoPicked(validPhoto)
            beforeSave = {}
            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(ElementType.WALL, stored.evidence.single().subject)
            assertEquals(1, stored.interview.size)
            assertFalse(session.isBusy)
        }

    @Test
    fun leavingTheScreenWhileAPhotoIsBeingStoredDoesNotLeaveAnOrphanFile() =
        runTest {
            // The app scope outlives a screen, but if it is cancelled anyway the import still completes as a whole.
            val appScope = TestScope(testScheduler + Job())
            val gate = CompletableDeferred<Unit>()
            beforeSave = { gate.await() }
            val session = session(scope = appScope)
            memory.pendingSubject = ElementType.FACADE

            session.onPhotoPicked(validPhoto)
            advanceUntilIdle()
            appScope.coroutineContext[Job]?.cancel()
            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(1, stored.evidence.size)
            assertEquals(1, storedPhotoFiles())
        }

    @Test
    fun aFailureThatIsNotAboutStorageIsNotBlamedOnFreeSpace() =
        runTest {
            val session = session(AgentReply.Proposal(message = "First question?"))
            beforeSave = { error("a bug, not a full disk") }

            session.askNextQuestion()
            advanceUntilIdle()

            assertEquals(InspectionNotice.UnexpectedFailure, session.notice)
            assertFalse(session.isBusy)
        }
}
