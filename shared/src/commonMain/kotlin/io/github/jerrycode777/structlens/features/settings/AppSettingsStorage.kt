package io.github.jerrycode777.structlens.features.settings

import kotlinx.io.buffered
import kotlinx.io.files.FileSystem
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Keeps user preferences in one small JSON file next to the assessments, so they survive a restart.
 * Fully shared: platforms only supply the directory.
 */
class AppSettingsStorage(
    private val directory: Path,
    private val fileSystem: FileSystem = SystemFileSystem,
) {
    private val file = Path(directory, FILE_NAME)

    /** The saved language, or null when nothing was saved yet or the file cannot be read. */
    fun loadLanguage(): AppLanguage? =
        stored()?.language?.let { tag ->
            AppLanguage.entries.firstOrNull { it.tag == tag }
        }

    /** Whether the game's sounds were left on; null when nothing was saved yet. */
    fun loadSounds(): Boolean? = stored()?.sounds

    /** Writes [language] to the preferences file, keeping what else is there, creating the folder if needed. */
    fun saveLanguage(language: AppLanguage) = save((stored() ?: StoredSettings()).copy(language = language.tag))

    /** Writes whether the game's sounds are on, keeping what else is there. */
    fun saveSounds(on: Boolean) = save((stored() ?: StoredSettings()).copy(sounds = on))

    private fun stored(): StoredSettings? {
        if (!fileSystem.exists(file)) return null
        return try {
            json.decodeFromString<StoredSettings>(fileSystem.source(file).buffered().use { it.readString() })
        } catch (_: Exception) {
            // A damaged preferences file must never stop the app from starting.
            null
        }
    }

    private fun save(settings: StoredSettings) {
        fileSystem.createDirectories(directory)
        fileSystem.sink(file).buffered().use { it.writeString(json.encodeToString(settings)) }
    }

    @Serializable
    private data class StoredSettings(
        val language: String? = null,
        val sounds: Boolean? = null,
    )

    companion object {
        const val FILE_NAME = "settings.json"

        private val json = Json { ignoreUnknownKeys = true }

        /** Preferences live beside the assessments folder, not inside it. */
        fun besideAssessments(dataDirectory: String): AppSettingsStorage {
            val assessments = Path(dataDirectory)
            return AppSettingsStorage(assessments.parent ?: assessments)
        }
    }
}
