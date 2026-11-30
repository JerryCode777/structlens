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
    fun loadLanguage(): AppLanguage? {
        if (!fileSystem.exists(file)) return null
        val stored =
            try {
                json.decodeFromString<StoredSettings>(fileSystem.source(file).buffered().use { it.readString() })
            } catch (_: Exception) {
                // A damaged preferences file must never stop the app from starting.
                return null
            }
        return AppLanguage.entries.firstOrNull { it.tag == stored.language }
    }

    /** Writes [language] to the preferences file, creating the folder if needed. */
    fun saveLanguage(language: AppLanguage) {
        fileSystem.createDirectories(directory)
        fileSystem.sink(file).buffered().use { it.writeString(json.encodeToString(StoredSettings(language.tag))) }
    }

    @Serializable
    private data class StoredSettings(
        val language: String? = null,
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
