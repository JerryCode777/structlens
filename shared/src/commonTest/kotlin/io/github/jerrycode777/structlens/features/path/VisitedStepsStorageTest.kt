package io.github.jerrycode777.structlens.features.path

import io.github.jerrycode777.structlens.countryOfLanguageTag
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.writeString
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class VisitedStepsStorageTest {
    private val directory = Path(SystemTemporaryDirectory, "structlens-visited-${Random.nextLong().toString(16)}")

    @Test
    fun whatWasOpenedIsThereAgainAfterARestart() {
        val opened = mapOf("a-1" to setOf(PathStepId.FINDINGS, PathStepId.REPORT), "a-2" to setOf(PathStepId.FINDINGS))

        VisitedStepsStorage(directory).save(opened)

        assertEquals(opened, VisitedStepsStorage(directory).load())
    }

    @Test
    fun aMissingOrDamagedFileOnlyMeansNothingWasOpened() {
        assertEquals(emptyMap(), VisitedStepsStorage(directory).load())

        SystemFileSystem.createDirectories(directory)
        SystemFileSystem
            .sink(
                Path(directory, VisitedStepsStorage.FILE_NAME),
            ).buffered()
            .use { it.writeString("{ not json") }

        assertEquals(emptyMap(), VisitedStepsStorage(directory).load())
    }

    @Test
    fun aStepNameFromANewerVersionIsIgnored() {
        SystemFileSystem.createDirectories(directory)
        val text = """{"a-1":["FINDINGS","SOMETHING_NEW"]}"""
        SystemFileSystem.sink(Path(directory, VisitedStepsStorage.FILE_NAME)).buffered().use { it.writeString(text) }

        assertEquals(mapOf("a-1" to setOf(PathStepId.FINDINGS)), VisitedStepsStorage(directory).load())
    }

    @Test
    fun theSuggestedCountryComesOnlyFromTheRegionOfALanguageTag() {
        assertEquals("PE", countryOfLanguageTag("es-PE")?.code)
        assertEquals("PE", countryOfLanguageTag("es_PE")?.code)
        assertEquals(null, countryOfLanguageTag("es"))
        assertEquals(null, countryOfLanguageTag("es-419"))
    }
}
