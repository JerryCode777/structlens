package io.github.jerrycode777.structlens.core.storage

import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InterviewEntry
import io.github.jerrycode777.structlens.core.domain.Interviewer
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import kotlinx.coroutines.test.runTest
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.writeString
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AssessmentStorageTest {
    private val sample =
        BuildingAssessment(
            id = "test-1",
            title = "Sample",
            profile = BuildingProfile(storeys = 2, hasVerticalExpansion = Answer.YES),
        )

    private fun temporaryDirectory() =
        Path(SystemTemporaryDirectory, "structlens-test-${Random.nextLong().toString(16)}")

    @Test
    fun codecRoundTripKeepsEveryField() {
        val original = DemoAssessments.unverifiedExpansion

        assertEquals(original, AssessmentCodec.decodeOrNull(AssessmentCodec.encode(original)))
    }

    @Test
    fun unreadableFilesDecodeToNullInsteadOfFailing() {
        assertNull(AssessmentCodec.decodeOrNull("not json"))
        assertNull(AssessmentCodec.decodeOrNull("{\"unexpected\": true}"))
    }

    @Test
    fun filesFromANewerFormatAreRejected() {
        val newer = AssessmentCodec.encode(sample).replace("\"formatVersion\": 1", "\"formatVersion\": 99")

        assertNull(AssessmentCodec.decodeOrNull(newer))
    }

    @Test
    fun savedAssessmentsSurviveANewRepositoryInstance() =
        runTest {
            val directory = temporaryDirectory()
            FileAssessmentRepository(directory).save(sample)

            assertEquals(listOf(sample), FileAssessmentRepository(directory).loadAll())
        }

    @Test
    fun deletedAssessmentsAreGoneAndCorruptFilesAreSkipped() =
        runTest {
            val directory = temporaryDirectory()
            val repository = FileAssessmentRepository(directory)
            repository.save(sample)
            repository.save(sample.copy(id = "test-2", title = "Other"))
            SystemFileSystem.sink(Path(directory, "broken" + AssessmentCodec.FILE_EXTENSION)).close()

            repository.delete("test-1")

            assertEquals(listOf("test-2"), repository.loadAll().map { it.id })
        }

    @Test
    fun storeAlwaysListsTheDemoCaseAndNeverPersistsIt() =
        runTest {
            val directory = temporaryDirectory()
            val store = AssessmentStore(FileAssessmentRepository(directory))

            store.save(DemoAssessments.unverifiedExpansion)
            store.save(sample)

            // The owner's own assessment comes first, then every demo case, each of them once.
            val listed = store.assessments.value
            assertEquals(listOf(sample) + DemoAssessments.all, listed)
            assertEquals(DemoAssessments.all.size, listed.count { it.isDemo })
            assertEquals(listOf(sample), FileAssessmentRepository(directory).loadAll())
            for (demo in DemoAssessments.all) {
                assertEquals(demo, store.find(demo.id))
                assertNull(store.update(demo.id) { it.copy(title = "Edited demo") })
            }
        }

    @Test
    fun fileWrittenBeforeTheInterviewLogExistedStillLoads() {
        val legacy =
            """
            {
                "formatVersion": 1,
                "assessment": {
                    "id": "legacy-1",
                    "title": "Old file",
                    "profile": { "storeys": 2, "hasVerticalExpansion": "YES" },
                    "evidence": [
                        { "id": "p1", "subject": "FACADE", "uri": "file://p1.jpg", "quality": "SUFFICIENT" }
                    ],
                    "observations": [],
                    "isDemo": false
                }
            }
            """.trimIndent()

        val loaded = AssessmentCodec.decodeOrNull(legacy)

        assertEquals(sample.copy(id = "legacy-1", title = "Old file").profile, loaded?.profile)
        assertEquals("p1", loaded?.evidence?.single()?.id)
        assertEquals(emptyList(), loaded?.interview)
    }

    @Test
    fun interviewLogRoundTripsIncludingUnansweredQuestions() {
        val entries =
            listOf(
                InterviewEntry(
                    id = "q1",
                    askedBy = Interviewer.AI_AGENT,
                    question = "Were storeys added later?",
                    answer = "Yes.",
                    answerSource = InformationSource.OWNER_DECLARED,
                    changedProfileFields = setOf(ProfileField.HAS_VERTICAL_EXPANSION),
                    changedObservationIds = listOf("o1"),
                ),
                InterviewEntry(id = "q2", askedBy = Interviewer.APP, question = "How old is the building?"),
            )
        val original = sample.copy(interview = entries)

        val loaded = AssessmentCodec.decodeOrNull(AssessmentCodec.encode(original))

        assertEquals(original, loaded)
        assertEquals(listOf(true, false), loaded?.interview?.map { it.isAnswered })
    }

    @Test
    fun storeCreatesAssessmentsWithTheInjectedIdSource() {
        var next = 0
        val store = AssessmentStore(FileAssessmentRepository(temporaryDirectory()), newId = { "id-${++next}" })

        assertEquals(listOf("id-1", "id-2"), listOf(store.newAssessment().id, store.newAssessment().id))
    }

    @Test
    fun deletingAnAssessmentAlsoDeletesItsAttachments() =
        runTest {
            val directory = temporaryDirectory()
            val photos = EvidencePhotoStore(directory)
            val store = AssessmentStore(FileAssessmentRepository(directory), attachments = photos::deleteAll)
            val photoFolder = Path(directory, sample.id)
            store.save(sample)
            SystemFileSystem.createDirectories(photoFolder)
            SystemFileSystem.sink(Path(photoFolder, "photo.jpg")).close()

            store.delete(sample.id)

            assertFalse(SystemFileSystem.exists(photoFolder))
            assertEquals(emptyList(), FileAssessmentRepository(directory).loadAll())
            assertFalse(store.assessments.value.any { it.id == sample.id })
        }

    @Test
    fun deletingOnlyRemovesTheAttachmentsOfThatAssessment() =
        runTest {
            val deleted = mutableListOf<String>()
            val store = AssessmentStore(FileAssessmentRepository(temporaryDirectory()), attachments = { deleted += it })
            store.save(sample)
            store.save(sample.copy(id = "test-2"))

            store.delete("test-2")

            assertEquals(listOf("test-2"), deleted)
            assertTrue(store.assessments.value.any { it.id == sample.id })
        }

    @Test
    fun savingReplacesTheFileAndLeavesNoTemporaryFileBehind() =
        runTest {
            val directory = temporaryDirectory()
            val repository = FileAssessmentRepository(directory)
            repository.save(sample)

            repository.save(sample.copy(title = "Renamed"))

            assertEquals(listOf("Renamed"), repository.loadAll().map { it.title })
            assertEquals(
                listOf(sample.id + AssessmentCodec.FILE_EXTENSION),
                SystemFileSystem.list(directory).map { it.name },
            )
        }

    @Test
    fun leftoverOfAnInterruptedSaveIsNotLoadedAndDoesNotHideTheLastGoodFile() =
        runTest {
            val directory = temporaryDirectory()
            val repository = FileAssessmentRepository(directory)
            repository.save(sample)
            val leftover = Path(directory, sample.id + AssessmentCodec.FILE_EXTENSION + ".saving")
            SystemFileSystem.sink(leftover).buffered().use { it.writeString("{\"formatVersion\": 1, \"assess") }

            assertEquals(listOf(sample), repository.loadAll())

            repository.save(sample.copy(title = "After the interruption"))
            assertEquals(listOf("After the interruption"), repository.loadAll().map { it.title })
        }

    @Test
    fun fileWhoseContentNamesAnotherAssessmentIsNotLoaded() =
        runTest {
            val directory = temporaryDirectory()
            val repository = FileAssessmentRepository(directory)
            repository.save(sample)
            val impostor = Path(directory, "impostor" + AssessmentCodec.FILE_EXTENSION)
            SystemFileSystem.sink(impostor).buffered().use {
                it.writeString(AssessmentCodec.encode(sample.copy(title = "Impostor")))
            }

            assertEquals(listOf("Sample"), repository.loadAll().map { it.title })
        }

    @Test
    fun entryThatCannotBeReadDoesNotHideTheOtherAssessments() =
        runTest {
            val directory = temporaryDirectory()
            val repository = FileAssessmentRepository(directory)
            repository.save(sample)
            SystemFileSystem.createDirectories(Path(directory, "folder" + AssessmentCodec.FILE_EXTENSION))

            assertEquals(listOf(sample), repository.loadAll())
        }

    @Test
    fun updateAppliesAChangeToTheLatestStoredStateSoALateWriterDoesNotOverwriteAnother() =
        runTest {
            val directory = temporaryDirectory()
            val store = AssessmentStore(FileAssessmentRepository(directory))
            store.save(sample)
            // Two writers both started from `sample`: one renames it, the other changes the profile.
            store.update(sample.id) { it.copy(title = "Renamed") }

            val result = store.update(sample.id) { it.copy(profile = it.profile.copy(storeys = 3)) }

            assertEquals("Renamed", result?.title)
            assertEquals(3, result?.profile?.storeys)
            assertEquals(listOf(result), FileAssessmentRepository(directory).loadAll())
        }

    @Test
    fun updateDoesNotBringBackAnAssessmentDeletedInTheMeantime() =
        runTest {
            val directory = temporaryDirectory()
            val store = AssessmentStore(FileAssessmentRepository(directory))
            store.save(sample)
            store.delete(sample.id)

            val result = store.update(sample.id) { it.copy(title = "Late writer") }

            assertNull(result)
            assertEquals(emptyList(), FileAssessmentRepository(directory).loadAll())
            assertFalse(store.assessments.value.any { it.id == sample.id })
        }

    @Test
    fun updateCannotChangeTheIdentityOrTouchTheDemoCase() =
        runTest {
            val directory = temporaryDirectory()
            val store = AssessmentStore(FileAssessmentRepository(directory))
            store.save(sample)

            val result = store.update(sample.id) { it.copy(id = "other", isDemo = true) }

            assertEquals(sample.id, result?.id)
            assertEquals(false, result?.isDemo)
            assertNull(store.update(DemoAssessments.unverifiedExpansion.id) { it.copy(title = "Edited demo") })
            assertEquals(listOf(sample.id), FileAssessmentRepository(directory).loadAll().map { it.id })
        }

    @Test
    fun anAssessmentLeavesTheListEvenWhenItsAttachmentsCannotBeRemoved() =
        runTest {
            val directory = temporaryDirectory()
            val store =
                AssessmentStore(
                    FileAssessmentRepository(directory),
                    attachments = { throw kotlinx.io.IOException("locked") },
                )
            store.save(sample)

            assertTrue(runCatching { store.delete(sample.id) }.isFailure)

            assertFalse(store.assessments.value.any { it.id == sample.id })
            assertEquals(emptyList(), FileAssessmentRepository(directory).loadAll())
        }
}
