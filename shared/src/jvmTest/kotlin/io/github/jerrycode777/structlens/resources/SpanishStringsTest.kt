package io.github.jerrycode777.structlens.resources

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Keeps the Spanish strings complete: every English entry has a Spanish one, with the same
 * placeholders, and no entry is left in English.
 *
 * It reads the resource files themselves, so it runs on the JVM only.
 */
class SpanishStringsTest {
    private val english = entriesOf("values")
    private val spanish = entriesOf("values-es")

    @Test
    fun `the resource files were found and parsed`() {
        assertTrue(english.size > MIN_EXPECTED_ENTRIES, "Only ${english.size} English entries were read")
    }

    @Test
    fun `every English entry has a Spanish entry and nothing else is defined`() {
        assertEquals(emptySet(), english.keys - spanish.keys, "Missing from values-es")
        assertEquals(emptySet(), spanish.keys - english.keys, "Defined only in values-es")
    }

    @Test
    fun `a Spanish entry is never empty`() {
        assertEquals(emptyList(), spanish.filterValues { it.isBlank() }.keys.toList())
    }

    @Test
    fun `a Spanish entry differs from the English one unless it is listed as the same in both languages`() {
        val untranslated = english.filter { (key, value) -> spanish[key] == value }.keys
        assertEquals(emptySet(), untranslated - SAME_IN_BOTH_LANGUAGES, "Left in English in values-es")
        assertEquals(emptySet(), SAME_IN_BOTH_LANGUAGES - untranslated, "Listed as identical but is not")
    }

    @Test
    fun `an English entry has no Spanish letters or honorifics in it`() {
        assertEquals(emptySet(), english.filterValues { SPANISH_MARKS.containsMatchIn(it) }.keys, "Spanish in values")
    }

    @Test
    fun `a Spanish entry says IA, never AI`() {
        assertEquals(emptySet(), spanish.filterValues { ENGLISH_AI.containsMatchIn(it) }.keys, "AI in values-es")
    }

    @Test
    fun `a Spanish entry takes the same arguments as the English one`() {
        val different =
            english.keys.filter { key ->
                val translated = spanish[key] ?: return@filter false
                placeholdersOf(english.getValue(key)) != placeholdersOf(translated)
            }
        assertEquals(emptyList(), different)
    }

    private fun placeholdersOf(text: String): List<String> =
        PLACEHOLDER
            .findAll(text)
            .map { it.value }
            .sorted()
            .toList()

    /** Strings by name, and each plural form as "name#quantity". */
    private fun entriesOf(folder: String): Map<String, String> {
        val xml = resourceFile(folder).readText()
        val strings = STRING.findAll(xml).associate { it.groupValues[1] to it.groupValues[2] }
        val plurals =
            PLURALS.findAll(xml).flatMap { plural ->
                ITEM.findAll(plural.groupValues[2]).map { item ->
                    "${plural.groupValues[1]}#${item.groupValues[1]}" to item.groupValues[2]
                }
            }
        return strings + plurals
    }

    /** Gradle runs the tests from the module folder; an IDE may run them from the project root. */
    private fun resourceFile(folder: String): File {
        val path = "src/commonMain/composeResources/$folder/strings.xml"
        return listOf(File(path), File("shared/$path")).firstOrNull { it.isFile }
            ?: error("$path was not found from ${File("").absolutePath}")
    }

    private companion object {
        /** Entries that are legitimately spelled the same in English and Spanish. */
        val SAME_IN_BOTH_LANGUAGES =
            setOf(
                // The product name.
                "app_name",
                "inspection_asked_by_app",
                // "No" is the same word in both languages.
                "ask_no",
                "free_off",
                // Codes and counters made only of arguments and symbols.
                "assessment_code",
                "step_label",
                "inspection_photos_progress",
                // The same word in both languages.
                "answer_no",
                "material_adobe",
                "board_room_patio",
                "board_measure_unknown",
                "board_measure_value",
                // "3D" reads the same in both languages.
                "game_building_view_3d",
                // "XP", the game's short word for experience, reads the same in both languages.
                "game_xp",
            )

        const val MIN_EXPECTED_ENTRIES = 200
        val STRING = Regex("""<string name="([^"]+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
        val PLURALS = Regex("""<plurals name="([^"]+)">(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL)
        val ITEM = Regex("""<item quantity="(\w+)">(.*?)</item>""", RegexOption.DOT_MATCHES_ALL)
        val PLACEHOLDER = Regex("""%\d+\$[sd]""")

        /** Spanish letters, marks and honorifics, which never belong in the English interface. */
        val SPANISH_MARKS = Regex("""[áéíóúñÁÉÍÓÚÑ¿¡]|\b(Doña|Señora|Señorita|Señor)\b|\bDon [A-Z]""")

        /** "AI" as a word: in Spanish it is "IA". */
        val ENGLISH_AI = Regex("""\bAI\b""")
    }
}
