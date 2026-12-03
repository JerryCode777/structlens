package io.github.jerrycode777.structlens.features.path

import kotlinx.io.buffered
import kotlinx.io.files.FileSystem
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlinx.serialization.json.Json

/**
 * Remembers which steps of which assessment were opened, in one small JSON file next to the
 * assessments, so a restart does not make findings and reports look unread again. It is a record
 * of what was looked at on this device, not part of an assessment: it is not exported with one.
 */
class VisitedStepsStorage(
    private val directory: Path,
    private val fileSystem: FileSystem = SystemFileSystem,
) {
    private val file = Path(directory, FILE_NAME)

    /** What was saved, or nothing when there is no file or it cannot be read. */
    fun load(): Map<String, Set<PathStepId>> {
        if (!fileSystem.exists(file)) return emptyMap()
        val stored =
            try {
                json.decodeFromString<Map<String, List<String>>>(
                    fileSystem.source(file).buffered().use { it.readString() },
                )
            } catch (_: Exception) {
                // A damaged file only means the steps look unopened again.
                return emptyMap()
            }
        return stored.mapValues { (_, names) -> PathStepId.entries.filterTo(mutableSetOf()) { it.name in names } }
    }

    fun save(visited: Map<String, Set<PathStepId>>) {
        fileSystem.createDirectories(directory)
        val stored = visited.mapValues { (_, steps) -> steps.map { it.name } }
        fileSystem.sink(file).buffered().use { it.writeString(json.encodeToString(stored)) }
    }

    companion object {
        const val FILE_NAME = "visited-steps.json"
        private val json = Json { ignoreUnknownKeys = true }

        /** The record lives beside the assessments folder, not inside it. */
        fun besideAssessments(dataDirectory: String): VisitedStepsStorage {
            val assessments = Path(dataDirectory)
            return VisitedStepsStorage(assessments.parent ?: assessments)
        }
    }
}
