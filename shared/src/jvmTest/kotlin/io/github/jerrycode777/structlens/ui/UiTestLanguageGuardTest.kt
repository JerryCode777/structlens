package io.github.jerrycode777.structlens.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Keeps composable tests independent of the order they run in. The interface language is the
 * process default locale, so a test that calls `setContent` directly shows whatever language the
 * previous test class left behind. Tests go through `setContentIn` instead, which states the language.
 *
 * It reads the test sources themselves, so it runs on the JVM only.
 */
class UiTestLanguageGuardTest {
    @Test
    fun noComposableTestSetsItsContentWithoutSayingTheLanguage() {
        val sources = TEST_SOURCE_SETS.flatMap { sourceSet(it).walkTopDown().filter { file -> file.extension == "kt" } }
        assertTrue(sources.size > MANY_FILES, "The test sources were not found")

        val offenders =
            sources
                .filter { it.name !in ALLOWED }
                .filter { file -> file.readLines().any { BARE_SET_CONTENT.containsMatchIn(it.substringBefore("//")) } }
                .map { it.name }

        assertEquals(emptyList(), offenders, "Use setContentIn(...) so the test does not depend on run order")
    }

    private fun sourceSet(name: String): File {
        val path = "src/$name/kotlin"
        return listOf(File(path), File("shared/$path")).firstOrNull { it.isDirectory }
            ?: error("$path was not found from ${File("").absolutePath}")
    }

    private companion object {
        val TEST_SOURCE_SETS = listOf("commonTest", "jvmTest")
        const val MANY_FILES = 20
        val BARE_SET_CONTENT = Regex("""\bsetContent\s*[({]""")

        /**
         * The helper itself, this guard (it names the call in its texts), and the test that runs
         * the whole app: `App` takes its language from the settings the test passes to it.
         */
        val ALLOWED = setOf("LocalizedTestContent.kt", "UiTestLanguageGuardTest.kt", "AppFlowUiTest.kt")
    }
}
