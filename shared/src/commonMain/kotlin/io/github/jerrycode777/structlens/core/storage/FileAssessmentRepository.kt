package io.github.jerrycode777.structlens.core.storage

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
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
                .mapNotNull(::readOrNull)
                .sortedBy { it.title.lowercase() }
        }

    /**
     * One unreadable entry must not hide the others, so it is skipped. A file whose content names
     * another assessment is skipped too: saving or deleting it would touch that other assessment.
     */
    private fun readOrNull(path: Path): BuildingAssessment? {
        val text =
            try {
                fileSystem.source(path).buffered().use { it.readString() }
            } catch (_: IOException) {
                return null
            }
        return AssessmentCodec.decodeOrNull(text)?.takeIf { it.id + AssessmentCodec.FILE_EXTENSION == path.name }
    }

    override suspend fun save(assessment: BuildingAssessment) {
        withContext(dispatcher) {
            fileSystem.createDirectories(directory)
            // Written beside the target and moved over it, so an interrupted save never leaves a
            // truncated file in place of the last good one.
            val target = pathFor(assessment.id)
            val pending = Path(directory, target.name + PENDING_SUFFIX)
            fileSystem.sink(pending).buffered().use { it.writeString(AssessmentCodec.encode(assessment)) }
            fileSystem.atomicMove(pending, target)
        }
    }

    override suspend fun delete(id: String) {
        withContext(dispatcher) {
            fileSystem.delete(pathFor(id), mustExist = false)
        }
    }

    private companion object {
        /** Not an assessment extension, so a leftover from an interrupted save is never loaded. */
        const val PENDING_SUFFIX = ".saving"
    }

    private fun pathFor(id: String): Path {
        require(id.isNotEmpty() && id.all { it.isLetterOrDigit() || it == '-' }) { "Invalid assessment id" }
        return Path(directory, id + AssessmentCodec.FILE_EXTENSION)
    }
}
