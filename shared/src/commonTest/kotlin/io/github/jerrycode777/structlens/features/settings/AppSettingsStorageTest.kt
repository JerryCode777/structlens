package io.github.jerrycode777.structlens.features.settings

import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.writeString
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppSettingsStorageTest {
    private fun temporaryDirectory() =
        Path(SystemTemporaryDirectory, "structlens-settings-${Random.nextLong().toString(16)}")

    @Test
    fun nothingIsLoadedBeforeTheFirstSave() {
        assertNull(AppSettingsStorage(temporaryDirectory()).loadLanguage())
    }

    @Test
    fun theChosenLanguageSurvivesANewStorageInstance() {
        val directory = temporaryDirectory()

        AppSettingsStorage(directory).saveLanguage(AppLanguage.SPANISH)

        assertEquals(AppLanguage.SPANISH, AppSettingsStorage(directory).loadLanguage())
    }

    @Test
    fun theGameSoundsChoiceIsKeptBesideTheLanguageWithoutLosingIt() {
        val directory = temporaryDirectory()
        assertNull(AppSettingsStorage(directory).loadSounds(), "nothing saved: the app's default, on, applies")

        AppSettingsStorage(directory).saveLanguage(AppLanguage.SPANISH)
        AppSettingsStorage(directory).saveSounds(false)

        assertEquals(false, AppSettingsStorage(directory).loadSounds())
        assertEquals(AppLanguage.SPANISH, AppSettingsStorage(directory).loadLanguage())
        // And the other way round: a new language keeps the sounds as they were.
        AppSettingsStorage(directory).saveLanguage(AppLanguage.ENGLISH)
        assertEquals(false, AppSettingsStorage(directory).loadSounds())
    }

    @Test
    fun aDamagedFileIsIgnoredInsteadOfFailing() {
        val directory = temporaryDirectory()
        SystemFileSystem.createDirectories(directory)
        SystemFileSystem
            .sink(
                Path(directory, AppSettingsStorage.FILE_NAME),
            ).buffered()
            .use { it.writeString("{ not json") }

        assertNull(AppSettingsStorage(directory).loadLanguage())
    }

    @Test
    fun anUnsupportedLanguageTagIsIgnored() {
        val directory = temporaryDirectory()
        SystemFileSystem.createDirectories(directory)
        SystemFileSystem
            .sink(Path(directory, AppSettingsStorage.FILE_NAME))
            .buffered()
            .use { it.writeString("""{"language":"xx"}""") }

        assertNull(AppSettingsStorage(directory).loadLanguage())
    }

    @Test
    fun settingsAreKeptBesideTheAssessmentsFolderNotInsideIt() {
        val root = temporaryDirectory()
        val assessments = Path(root, "assessments")

        AppSettingsStorage.besideAssessments(assessments.toString()).saveLanguage(AppLanguage.SPANISH)

        assertEquals(true, SystemFileSystem.exists(Path(root, AppSettingsStorage.FILE_NAME)))
        assertEquals(false, SystemFileSystem.exists(assessments))
    }

    @Test
    fun deviceLanguageTagsMapToSupportedLanguages() {
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromTag("es-PE"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en-US"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("fr-FR"))
    }
}
