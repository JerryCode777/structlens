package io.github.jerrycode777.structlens.core.agent.settings

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermission

actual fun createSecretStore(directory: String): SecretStore = UserFileSecretStore(File(directory))

/**
 * Desktop storage: one file per secret, readable and writable only by the current user. The
 * content is not encrypted; it is protected by the operating system's file permissions, the same
 * way command-line tools keep their credentials.
 */
internal class UserFileSecretStore(
    private val directory: File,
) : SecretStore {
    override suspend fun read(name: String): String? =
        withContext(Dispatchers.IO) {
            try {
                fileFor(name).takeIf { it.exists() }?.readText()?.takeIf { it.isNotEmpty() }
            } catch (_: IOException) {
                null
            }
        }

    override suspend fun write(
        name: String,
        value: String?,
    ) {
        withContext(Dispatchers.IO) {
            val file = fileFor(name)
            if (value == null) {
                file.delete()
                return@withContext
            }
            directory.mkdirs()
            restrictToOwner(directory, OWNER_DIRECTORY)
            // Write beside the target and move it into place, so an interrupted save keeps the old
            // secret. The file is created empty and restricted before the secret goes into it.
            val temporary = File(directory, "${file.name}.tmp")
            temporary.writeText("")
            restrictToOwner(temporary, OWNER_FILE)
            temporary.writeText(value)
            try {
                Files.move(
                    temporary.toPath(),
                    file.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }

    private fun restrictToOwner(
        file: File,
        permissions: Set<PosixFilePermission>,
    ) {
        try {
            Files.setPosixFilePermissions(file.toPath(), permissions)
        } catch (_: UnsupportedOperationException) {
            // Windows: files in the user profile are already private to the user by default.
            file.setReadable(false, false)
            file.setReadable(true, true)
            file.setWritable(false, false)
            file.setWritable(true, true)
        }
    }

    private fun fileFor(name: String): File {
        require(name.isNotEmpty() && name.all { it.isLetterOrDigit() || it == '-' }) { "Invalid secret name" }
        return File(directory, name)
    }

    private companion object {
        val OWNER_FILE = setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)
        val OWNER_DIRECTORY = OWNER_FILE + PosixFilePermission.OWNER_EXECUTE
    }
}
