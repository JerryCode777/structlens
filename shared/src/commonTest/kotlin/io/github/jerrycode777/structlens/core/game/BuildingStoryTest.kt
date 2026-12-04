package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildingFixtures.frame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BuildingStoryTest {
    @Test
    fun everyBuildingLevelHasACommissionInTheWholeBuildingsChapterThatSaysWhatTheLevelIs() {
        assertEquals(BuildingLevels.all.map { it.id }, GameStory.buildingCommissions.map { it.levelId })
        for (level in BuildingLevels.all) {
            val commission = assertNotNull(GameStory.commission(level.id), level.id)
            assertEquals(Chapter.WHOLE_BUILDINGS, commission.chapter)
            assertTrue(level.number in commission.chapter.levels, level.id)
            for (demand in commission.demands) assertTrue(demand.holdsFor(level), "${level.id}: $demand")
            if (level.keepOpen.isNotEmpty()) assertTrue(ClientDemand.KEEP_OPEN in commission.demands, level.id)
            if (level.swayLimit != null) assertTrue(ClientDemand.LITTLE_SWAY in commission.demands, level.id)
            if (level.shake > 0.0) assertTrue(ClientDemand.SHAKING in commission.demands, level.id)
            if (level.wind > 0.0 && level.shake == 0.0) assertTrue(ClientDemand.WINDY in commission.demands, level.id)
        }
    }

    @Test
    fun theirWordsNameThePlayerAndNeverSpeakOfSafetyOrOfAStandard() {
        val banned =
            Regex(
                "\\b(safe|safety|seguro|segura|seguridad|code|norma|reglamento|certif\\w*|E\\.0\\d0|your home|tu casa)\\b",
                RegexOption.IGNORE_CASE,
            )
        for (language in Language.entries) {
            for (commission in GameStory.buildingCommissions) {
                val text = commission.text(language, "Ada")
                val all =
                    listOf(text.client, text.clientNote, text.request, text.demand, text.afterWin, text.afterCollapse)
                assertTrue(all.any { "Ada" in it }, "${commission.levelId} names the player")
                for (line in all) assertFalse(banned.containsMatchIn(line), line)
            }
            for (level in BuildingLevels.all) {
                val words = buildingLevelText(level, language)
                for (line in listOf(words.title, words.goal, words.lesson, words.hint)) {
                    assertTrue(line.isNotBlank(), level.id)
                    assertFalse(banned.containsMatchIn(line), line)
                }
            }
            val card = GameStory.chapterCard(Chapter.WHOLE_BUILDINGS, language)
            assertTrue(card.title.isNotBlank() && card.line.isNotBlank())
        }
        assertEquals("Two rooms", buildingLevelText(BuildingLevels.all.first(), Language.ENGLISH).title)
        assertEquals(
            "Tienda de esquina",
            buildingLevelText(BuildingLevels.byId("corner-shop")!!, Language.SPANISH).title,
        )
    }

    @Test
    fun aBuildingLevelOpensAfterTheOneBeforeItAndItsStarsAreKept() {
        val first = BuildingLevels.all.first()
        val second = BuildingLevels.all[1]
        val start = GameProgress()
        assertFalse(start.isUnlocked(first), "the first building level waits for the last elevation level")
        val passedLast = start.copy(levels = mapOf(GameLevels.all.last().id to LevelRecord(1, 100)))
        assertTrue(passedLast.isUnlocked(first))
        assertFalse(passedLast.isUnlocked(second))
        val run = BuildingRun(first.id, RunOutcome.STANDS, cost = 650, stars = 2)
        val after = passedLast.after(run)
        assertEquals(LevelRecord(2, 650), after.levels[first.id])
        assertTrue(after.isUnlocked(second))
        assertEquals(after, after.after(BuildingRun(first.id, RunOutcome.COLLAPSES)), "a fall changes nothing")
        assertEquals(after, after.normalized(), "a building level's record survives being read back")
        assertEquals(after, after.after(BuildingRun("no-such-building", RunOutcome.STANDS, stars = 3)))
    }

    @Test
    fun aRealRunOfTheFirstBuildingLevelIsToldInWords() {
        val level = BuildingLevels.all.first()
        val build = frame(level)
        val run = simulateBuilding(level, build)
        val sentence = buildingRunSentence(level, build, run, Language.ENGLISH)
        assertTrue(sentence.startsWith("The column at B-"), sentence)
        assertTrue("once the people came in" in sentence, sentence)
    }
}
