package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildingFixtures.frame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BuildingStoryTest {
    @Test
    fun theirWordsNameThePlayerAndNeverSpeakOfSafetyOrOfAStandard() {
        val banned =
            Regex(
                "\\b(safe|safety|seguro|segura|seguridad|code|norma|reglamento|certif\\w*|E\\.0\\d0|your home|tu casa)\\b",
                RegexOption.IGNORE_CASE,
            )
        for (language in Language.entries) {
            for (commission in GameStory.commissions) {
                val text = commission.text(language, "Ada")
                val all =
                    listOf(text.client, text.clientNote, text.request, text.demand, text.afterWin, text.afterCollapse)
                assertTrue(all.any { "Ada" in it }, "${commission.levelId} names the player")
                for (line in all) assertFalse(banned.containsMatchIn(line), line)
            }
            for (level in BuildingLevels.all + BuildingLevels.training + BuildingLevels.freeSite(FreeSiteSize.SMALL)) {
                val words = buildingLevelText(level, language)
                for (line in listOf(words.title, words.goal, words.lesson, words.hint)) {
                    assertTrue(line.isNotBlank(), level.id)
                    assertFalse(banned.containsMatchIn(line), line)
                }
            }
            val card = GameStory.chapterCard(Chapter.WHOLE_BUILDINGS, language)
            assertTrue(card.title.isNotBlank() && card.line.isNotBlank())
        }
        assertEquals("A long room", buildingLevelText(BuildingLevels.all.first(), Language.ENGLISH).title)
        assertEquals("Your first day", buildingLevelText(BuildingLevels.training, Language.ENGLISH).title)
        assertEquals(
            "Tienda de esquina",
            buildingLevelText(BuildingLevels.byId("corner-shop")!!, Language.SPANISH).title,
        )
    }

    @Test
    fun theCampaignOpensWithExperienceAndTheStarsOfAnElevationLevelCarryOver() {
        val first = BuildingLevels.all.first()
        val second = BuildingLevels.all[1]
        val start = GameProgress()
        assertTrue(start.isUnlocked(first), "the first level is always open")
        assertFalse(start.isUnlocked(second))
        val run = BuildingRun(first.id, RunOutcome.STANDS, cost = 450, stars = 2)
        val after = start.after(run)
        assertEquals(LevelRecord(2, 450), after.levels[first.id])
        // Two stars are twenty experience: the second and third levels open, not the fourth.
        assertTrue(after.isUnlocked(second))
        assertTrue(after.isUnlocked(BuildingLevels.all[2]))
        assertFalse(after.isUnlocked(BuildingLevels.all[3]))
        assertEquals(after, after.after(BuildingRun(first.id, RunOutcome.COLLAPSES)), "a fall changes nothing")
        assertEquals(after, after.normalized(), "a record survives being read back")
        assertEquals(after, after.after(BuildingRun("no-such-building", RunOutcome.STANDS, stars = 3)))
        // An old file with stars from the elevation levels keeps them: under the same ids they count here,
        // and a level that is not on the map any more keeps its record too.
        val old =
            GameProgress(
                levels =
                    mapOf(
                        "first-beam" to LevelRecord(3, 90),
                        "two-storeys" to LevelRecord(1, 250),
                        "short-column" to LevelRecord(2, 200),
                    ),
            ).normalized()
        assertEquals(3, old.levels.size)
        assertTrue(old.isUnlocked(BuildingLevels.byId("two-rooms")!!))
        assertFalse(old.isUnlocked(BuildingLevels.byId("first-shake")!!))
        assertEquals(
            3,
            old.after(BuildingRun("first-beam", RunOutcome.STANDS, cost = 498, stars = 2)).starsOf("first-beam"),
        )
    }

    @Test
    fun aRealRunOfTheFirstBuildingLevelIsToldInWords() {
        val level = BuildingLevels.byId("two-rooms")!!
        val build = frame(level)
        val run = simulateBuilding(level, build)
        val sentence = buildingRunSentence(level, build, run, Language.ENGLISH)
        assertTrue(sentence.startsWith("The column at B-"), sentence)
        assertTrue("once the people came in" in sentence, sentence)
    }

    @Test
    fun theWordsAgreeWithTheLevelsAndWithEachOther() {
        // Wind along Y and from both sides comes before the last chapter: what is new there is walls both ways.
        val card = GameStory.chapterCard(Chapter.WHOLE_BUILDINGS, Language.ENGLISH)
        assertTrue("walls" in card.line, card.line)
        assertTrue("muros" in GameStory.chapterCard(Chapter.WHOLE_BUILDINGS, Language.SPANISH).line)
        // In English the storey on the ground is the ground storey, as the hints call it, never the "first".
        val english =
            (BuildingLevels.all + BuildingLevels.training).flatMap { level ->
                buildingLevelText(level, Language.ENGLISH).let { listOf(it.title, it.goal, it.lesson, it.hint) }
            } + FreeSiteNeed.entries.map { freeSiteNeedText(it, Language.ENGLISH) }
        for (line in english) {
            assertFalse("first storey" in line.lowercase() || "storey 1 " in line, line)
        }
        // A rank is a person's title, not the name of a group.
        assertEquals("Profesional del estudio", GameStory.rankTitle(Rank.ENGINEER, Language.SPANISH))
    }
}
