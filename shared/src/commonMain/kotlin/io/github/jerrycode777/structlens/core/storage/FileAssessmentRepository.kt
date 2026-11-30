package io.github.jerrycode777.structlens.core.storage

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.FileSystem
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString

/** Stores one JSON file per assessment in [directory]. Fully shared; platforms only supply the path. */
class FileAssessmentRepository(
    private val directory: Path,
    private val fileSystem: FileSystem = SystemFileSystem,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : AssessmentRepository {
    override suspend fun loadAll(): List<BuildingAssessment> =
        withContext(dispatcher) {
            if (!fileSystem.exists(directory)) return@withContext emptyList()
            fileSystem
                .list(directory)
                .filter { it.name.endsWith(AssessmentCodec.FILE_EXTENSION) }
                .mapNotNull { path ->
                    val text = fileSystem.source(path).buffered().use { it.readString() }
                    AssessmentCodec.decodeOrNull(text)
                }.sortedBy { it.title.lowercase() }
        }

    override suspend fun save(assessment: BuildingAssessment) {
        withContext(dispatcher) {
            fileSystem.createDirectories(directory)
            fileSystem.sink(pathFor(assessment.id)).buffered().use {
                it.writeString(AssessmentCodec.encode(assessment))
            }
        }
    }

    override suspend fun delete(id: String) {
        withContext(dispatcher) {
            fileSystem.delete(pathFor(id), mustExist = false)
        }
    }

    private fun pathFor(id: String): Path {
        require(id.isNotEmpty() && id.all { it.isLetterOrDigit() || it == '-' }) { "Invalid assessment id" }
        return Path(directory, id + AssessmentCodec.FILE_EXTENSION)
    }
}
