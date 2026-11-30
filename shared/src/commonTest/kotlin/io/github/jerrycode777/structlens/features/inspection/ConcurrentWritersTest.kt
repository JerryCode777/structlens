package io.github.jerrycode777.structlens.features.inspection

import io.github.jerrycode777.structlens.core.agent.AgentPhoto
import io.github.jerrycode777.structlens.core.agent.AgentReply
import io.github.jerrycode777.structlens.core.agent.ScriptedVisionAgent
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.evidence.PickedPhoto
import io.github.jerrycode777.structlens.core.evidence.TestImages
import io.github.jerrycode777.structlens.core.storage.AssessmentStore
import io.github.jerrycode777.structlens.core.storage.FileAssessmentRepository
import io.github.jerrycode777.structlens.core.storage.applyChanges
import io.github.jerrycode777.structlens.features.profile.saveProfileForm
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Two writers of the same assessment: a model turn that started earlier and something the owner
 * saved meanwhile. Neither may erase the other's work, and a deleted assessment stays deleted.
 */
class ConcurrentWritersTest {
    private val directory = Path(SystemTemporaryDirectory, "structlens-writers-${Random.nextLong().toString(16)}")
    private val photoStore = EvidencePhotoStore(directory)
    private val store = AssessmentStore(FileAssessmentRepository(directory), attachments = photoStore::deleteAll)
    private val validPhoto = PickedPhoto(TestImages.jpeg(TestImages.JFIF))
    private val original =
        BuildingAssessment(id = "a-1", title = "Home", profile = BuildingProfile(storeys = 2, country = "Peru"))

    private fun controller(vararg replies: AgentReply) =
        InspectionController(
            agent = ScriptedVisionAgent.replaying(*replies),
            photoStore = photoStore,
            update = store::update,
            loadPhoto = { evidence ->
                photoStore.read(evidence)?.let { AgentPhoto(evidence.id, evidence.subject, "image/jpeg", it) }
            },
        )

    private fun stored(): BuildingAssessment = assertNotNull(store.find(original.id))

    private fun photoFiles(): Int {
        val folder = Path(directory, original.id)
        return if (SystemFileSystem.exists(folder)) SystemFileSystem.list(folder).size else 0
    }

    @Test
    fun aTurnThatEndsAfterAProfileSaveKeepsTheProfileEdit() =
        runTest {
            store.save(original)
            // The turn starts from this copy...
            val whenTheTurnStarted = stored()
            // ...the owner saves the profile while it works...
            val form = whenTheTurnStarted.copy(profile = whenTheTurnStarted.profile.copy(storeys = 3))
            saveProfileForm(store, whenTheTurnStarted, form)

            // ...and then the turn ends.
            controller(AgentReply.Proposal(message = "Were floors added later?"))
                .askNextQuestion(whenTheTurnStarted, ownerAgreedToShare = false)

            assertEquals(3, stored().profile.storeys)
            assertEquals("Were floors added later?", stored().interview.single().question)
        }

    @Test
    fun aProfileSaveAfterATurnKeepsThePhotoTheObservationsAndTheInterview() =
        runTest {
            store.save(original)
            // The form was opened with this copy and edited.
            val opened = stored()
            val form = opened.copy(title = "Home, renamed", profile = opened.profile.copy(storeys = 4))
            // Meanwhile a photo is recorded and the assistant asks a question.
            val controller = controller(AgentReply.Proposal(), AgentReply.Proposal(message = "How old is it?"))
            controller.addPhoto(stored(), ElementType.FACADE, validPhoto)
            controller.askNextQuestion(stored(), ownerAgreedToShare = false)

            saveProfileForm(store, opened, form)

            assertEquals("Home, renamed", stored().title)
            assertEquals(4, stored().profile.storeys)
            assertEquals(1, stored().evidence.size)
            assertEquals(1, photoFiles())
            assertEquals("How old is it?", stored().interview.single().question)
            // Fields the form does not ask about are left as stored.
            assertEquals("Peru", stored().profile.country)
        }

    @Test
    fun aTurnThatEndsAfterTheAssessmentWasDeletedDoesNotBringItBack() =
        runTest {
            store.save(original)
            val whenTheTurnStarted = stored()
            store.delete(original.id)

            val outcome =
                controller(AgentReply.Proposal(message = "Were floors added later?"))
                    .askNextQuestion(whenTheTurnStarted, ownerAgreedToShare = false)

            assertEquals(InspectionNotice.AssessmentGone, outcome.notice)
            assertNull(store.find(original.id))
        }

    @Test
    fun aPhotoForADeletedAssessmentIsNotRecordedAndItsFileIsRemoved() =
        runTest {
            store.save(original)
            val whenThePickerOpened = stored()
            store.delete(original.id)

            val outcome = controller().addPhoto(whenThePickerOpened, ElementType.WALL, validPhoto)

            assertEquals(InspectionNotice.AssessmentGone, outcome.notice)
            assertNull(store.find(original.id))
            assertEquals(0, photoFiles())
        }

    @Test
    fun aProfileSaveForADeletedAssessmentDoesNotBringItBackButANewOneIsCreated() =
        runTest {
            store.save(original)
            val opened = stored()
            val form = opened.copy(title = "Edited")
            store.delete(original.id)

            assertNull(saveProfileForm(store, opened, form))
            assertNull(store.find(original.id))

            val created =
                saveProfileForm(store, opened = null, form = BuildingAssessment(id = "a-2", title = "New home"))
            assertEquals("New home", created?.title)
            assertNotNull(store.find("a-2"))
        }

    @Test
    fun anAnswerTheInterviewRecordedWhileTheFormWasOpenIsNotPutBackByTheForm() =
        runTest {
            store.save(original)
            // The form opens showing two storeys...
            val opened = stored()
            // ...the interview then records "it actually has three floors"...
            store.update(original.id) { it.copy(profile = it.profile.copy(storeys = 3)) }
            // ...and the owner changes only the foundation answer in the form, which still shows two.
            val form = opened.copy(profile = opened.profile.copy(hasFoundationInformation = Answer.NO))

            saveProfileForm(store, opened, form)

            assertEquals(3, stored().profile.storeys)
            assertEquals(Answer.NO, stored().profile.hasFoundationInformation)
        }

    @Test
    fun whatTheOwnerChangedInTheFormWinsOverAnEarlierStoredValue() =
        runTest {
            store.save(original)
            val opened = stored()
            store.update(original.id) { it.copy(profile = it.profile.copy(storeys = 3)) }
            // Here the owner did change the storeys in the form: that is their explicit answer.
            val form = opened.copy(profile = opened.profile.copy(storeys = 4))

            saveProfileForm(store, opened, form)

            assertEquals(4, stored().profile.storeys)
        }

    @Test
    fun onlyWhatAWriterChangedIsCarriedOver() {
        val photo = Evidence("p1", ElementType.WALL, "a-1/p1.jpg")
        val before = original.copy(evidence = listOf(photo))
        // The turn reviewed the photo and recorded an answer about the expansion.
        val after =
            before.copy(
                evidence = listOf(photo.copy(quality = EvidenceQuality.UNCLEAR)),
                profile = before.profile.copy(hasVerticalExpansion = Answer.YES),
            )
        // Meanwhile the owner changed the storeys and removed nothing.
        val latest = before.copy(profile = before.profile.copy(storeys = 5))

        val merged = applyChanges(before, after, latest)

        assertEquals(5, merged.profile.storeys)
        assertEquals(Answer.YES, merged.profile.hasVerticalExpansion)
        assertEquals(EvidenceQuality.UNCLEAR, merged.evidence.single().quality)

        // Evidence removed meanwhile is not brought back by a late turn.
        assertTrue(applyChanges(before, after, latest.copy(evidence = emptyList())).evidence.isEmpty())
    }
}
