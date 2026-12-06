package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LessonGistsTest {
    @Test
    fun everyBuildingLevelHasAShortLessonInBothLanguages() {
        for (level in BuildingLevels.all + BuildingLevels.training) {
            val english = assertNotNull(levelLessonShort(level.id, Language.ENGLISH), level.id)
            val spanish = assertNotNull(levelLessonShort(level.id, Language.SPANISH), level.id)
            for (gist in listOf(english, spanish)) {
                val words = gist.split(' ').filter { it.isNotBlank() }.size
                assertTrue(words in 2..5, "${level.id}: \"$gist\" has $words words")
            }
            assertNotEquals(english, spanish, level.id)
        }
    }

    @Test
    fun theShortLessonsAreAllDifferent() {
        for (language in Language.entries) {
            val gists = BuildingLevels.all.map { levelLessonShort(it.id, language) }
            assertEquals(gists.size, gists.toSet().size, "$language")
        }
    }

    @Test
    fun theFreeSiteAndAnUnknownIdHaveNone() {
        assertNull(levelLessonShort(BuildingLevels.FREE_SITE_ID, Language.ENGLISH))
        assertNull(levelLessonShort("no-such-level", Language.SPANISH))
        assertEquals("Beams, braces and walls", levelLessonShort(BuildingLevels.TRAINING_ID, Language.ENGLISH))
        assertEquals("Vigas, diagonales y muros", levelLessonShort(BuildingLevels.TRAINING_ID, Language.SPANISH))
    }
}
