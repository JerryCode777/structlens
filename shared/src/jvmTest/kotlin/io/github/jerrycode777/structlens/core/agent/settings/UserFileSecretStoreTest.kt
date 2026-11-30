package io.github.jerrycode777.structlens.core.agent.settings

import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermission
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

class UserFileSecretStoreTest {
    private val directory = Files.createTempDirectory("structlens-secrets").toFile()
    private val store = createSecretStore(File(directory, "settings").path)

    @AfterTest
    fun cleanUp() {
        directory.deleteRecursively()
    }

    @Test
    fun aSecretIsStoredInAFileOnlyTheUserCanRead() =
        runTest {
            store.write("openrouter-key", "sk-or-v1-example")

            assertEquals("sk-or-v1-example", store.read("openrouter-key"))
            val file = File(directory, "settings/openrouter-key").toPath()
            if (Files.getFileStore(file).supportsFileAttributeView("posix")) {
                val ownerOnly = setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)
                assertEquals(ownerOnly, Files.getPosixFilePermissions(file))
            }
        }

    @Test
    fun aSecretCanBeReplacedAndRemoved() =
        runTest {
            assertNull(store.read("openrouter-key"))
            store.write("openrouter-key", "first")
            store.write("openrouter-key", "second")
            assertEquals("second", store.read("openrouter-key"))

            store.write("openrouter-key", null)

            assertNull(store.read("openrouter-key"))
            assertFalse(File(directory, "settings/openrouter-key").exists())
        }

    @Test
    fun aSaveReplacesTheFileInOneStepAndLeavesNoTemporaryFile() =
        runTest {
            store.write("openrouter-key", "first")
            // What an interrupted earlier save would leave behind: a partial temporary file.
            File(directory, "settings/openrouter-key.tmp").writeText("par")

            assertEquals("first", store.read("openrouter-key"), "the old key survives an interrupted save")
            store.write("openrouter-key", "second")

            assertEquals("second", store.read("openrouter-key"))
            assertEquals(listOf("openrouter-key"), File(directory, "settings").list()?.toList())
            val file = File(directory, "settings/openrouter-key").toPath()
            if (Files.getFileStore(file).supportsFileAttributeView("posix")) {
                val ownerOnly = setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)
                assertEquals(ownerOnly, Files.getPosixFilePermissions(file))
            }
        }

    @Test
    fun namesCannotPointOutsideTheDirectory() =
        runTest {
            assertFailsWith<IllegalArgumentException> { store.write("../escape", "x") }
            assertFailsWith<IllegalArgumentException> { store.read("a/b") }
        }
}
