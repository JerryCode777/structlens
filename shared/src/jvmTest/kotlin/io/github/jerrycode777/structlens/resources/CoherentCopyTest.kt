package io.github.jerrycode777.structlens.resources

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Keeps the app's words true now that the contest demo access is on by default: nothing says the player
 * set up a provider, the built-in synthetic cases are called examples and never "demo", which is the
 * access, a way out that points at the player's own key says it is for their own key, and no string is
 * kept that no screen shows.
 *
 * It reads the resource files and the sources themselves, so it runs on the JVM only.
 */
class CoherentCopyTest {
    private val english = entriesOf("values")
    private val spanish = entriesOf("values-es")

    @Test
    fun `nothing that is sent says the player set up a provider`() {
        assertEquals(emptySet(), english.filterValues { "provider you set up" in it || "to your AI" in it }.keys)
        assertEquals(emptySet(), spanish.filterValues { "que configuraste" in it || "a tu IA" in it }.keys)
    }

    @Test
    fun `the built-in synthetic cases are examples, not a demo case`() {
        assertEquals(emptySet(), english.filterValues { "demo case" in it }.keys)
        assertEquals(emptySet(), spanish.filterValues { "caso de demostración" in it }.keys)
    }

    @Test
    fun `a way out through the provider account or the model says what to do with the demo access too`() {
        for (key in listOf("free_problem_credit", "free_problem_refused")) {
            assertTrue("contest demo access" in english.getValue(key), key)
            assertTrue("acceso de demostración" in spanish.getValue(key), key)
        }
    }

    @Test
    fun `every string is shown somewhere`() {
        val used =
            sourcesOf("src")
                .filter { it.path.contains("Main") }
                .flatMap { USE.findAll(it.readText()).map { match -> match.groupValues[1] } }
                .toSet()
        val keys = english.keys.map { it.substringBefore('#') }.toSet()
        assertEquals(emptySet(), keys - used, "Strings no source uses")
    }

    private fun sourcesOf(path: String): Sequence<File> =
        (listOf(File(path), File("shared/$path")).firstOrNull { it.isDirectory } ?: error("$path was not found"))
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }

    /** Strings by name, and each plural form as "name#quantity". */
    private fun entriesOf(folder: String): Map<String, String> {
        val path = "src/commonMain/composeResources/$folder/strings.xml"
        val xml =
            (listOf(File(path), File("shared/$path")).firstOrNull { it.isFile } ?: error("$path was not found"))
                .readText()
        val strings = STRING.findAll(xml).associate { it.groupValues[1] to it.groupValues[2] }
        val plurals =
            PLURALS.findAll(xml).flatMap { plural ->
                ITEM.findAll(plural.groupValues[2]).map { item ->
                    "${plural.groupValues[1]}#${item.groupValues[1]}" to item.groupValues[2]
                }
            }
        return strings + plurals
    }

    private companion object {
        val STRING = Regex("""<string name="([^"]+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
        val PLURALS = Regex("""<plurals name="([^"]+)">(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL)
        val ITEM = Regex("""<item quantity="(\w+)">(.*?)</item>""", RegexOption.DOT_MATCHES_ALL)

        /** A string named in code: `Res.string.name`, `Res.plurals.name`, or its import. */
        val USE = Regex("""(?:string|plurals|resources)\.([a-z0-9_]+)\b""")
    }
}
