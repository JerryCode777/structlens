package io.github.jerrycode777.structlens.core.storage

import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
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

            assertTrue(
                store.assessments.value
                    .first()
                    .isDemo,
            )
            assertEquals(listOf(sample), FileAssessmentRepository(directory).loadAll())
        }
}
