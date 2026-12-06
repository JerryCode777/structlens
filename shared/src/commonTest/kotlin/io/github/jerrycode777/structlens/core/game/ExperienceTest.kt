package io.github.jerrycode777.structlens.core.game

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Experience: earned with stars, asked for by every project before it opens. */
class ExperienceTest {
    private fun stars(vararg byNumber: Pair<Int, Int>): GameProgress =
        GameProgress(
            levels =
                byNumber.associate { (number, stars) ->
                    BuildingLevels.all.first { it.number == number }.id to LevelRecord(stars, bestCost = 100)
                },
        )

    private fun level(number: Int) = BuildingLevels.all.first { it.number == number }

    @Test
    fun experienceIsTenAStarOfTheCampaignAndNeverStoredOnItsOwn() {
        assertEquals(0, xpOf(GameProgress()))
        assertEquals(0, xpOfStars(-2))
        val progress = stars(1 to 3, 2 to 1)
        assertEquals(40, xpOf(progress))
        assertEquals(40, progress.experience)
        // A record of a level that is not in the campaign earns nothing, as for the stars.
        val gone = GameLevels.all.first { BuildingLevels.byId(it.id) == null }
        val old = progress.copy(levels = progress.levels + (gone.id to LevelRecord(3, 100)))
        assertEquals(40, xpOf(old))
    }

    @Test
    fun eachLevelNeedsAsMuchAsOneStarInEachLevelBeforeIt() {
        assertEquals(0, requiredXp(level(1)))
        assertEquals(10, requiredXp(level(2)))
        assertEquals(20, requiredXp(level(3)))
        assertEquals(10 * (BuildingLevels.all.size - 1), requiredXp(BuildingLevels.all.last()))
        assertEquals(0, requiredXp(0), "nothing below the first")
    }

    @Test
    fun aPlayerIsNeverStuckOneStarInEachEarlierLevelOpensTheNext() {
        for (target in BuildingLevels.all) {
            val earlier = (1 until target.number).map { it to 1 }.toTypedArray()
            val progress = stars(*earlier)
            assertTrue(progress.isUnlocked(target), "level ${target.number} opens with one star in each before it")
        }
        // A player who skips ahead with three stars and then passes each newest open level with one star
        // always finds the next one open.
        var progress = stars(1 to 3)
        for (played in BuildingLevels.all.drop(3).dropLast(1)) {
            assertTrue(progress.isUnlocked(played), "level ${played.number}")
            progress = progress.after(BuildingRun(played.id, RunOutcome.STANDS, cost = 100, stars = 1))
            assertTrue(progress.isUnlocked(level(played.number + 1)), "after level ${played.number}")
        }
    }

    @Test
    fun betterBuildingOpensLaterProjectsSoonerAndAPassedLevelStaysOpen() {
        val start = GameProgress()
        assertTrue(start.isUnlocked(level(1)), "the first level is always open")
        assertFalse(start.isUnlocked(level(2)))
        // Three stars in the first level are thirty experience: the levels up to the fourth open.
        val best = stars(1 to 3)
        assertTrue(best.isUnlocked(level(4)))
        assertFalse(best.isUnlocked(level(5)))
        // One star opens only the second.
        val one = stars(1 to 1)
        assertTrue(one.isUnlocked(level(2)))
        assertFalse(one.isUnlocked(level(3)))
        // A level passed in an older file stays open, however little experience there is.
        val passed = stars(9 to 1)
        assertTrue(passed.isUnlocked(level(9)))
        assertFalse(passed.isUnlocked(level(8)))
    }

    @Test
    fun theFreeSiteOpensWithThirtyExperience() {
        assertEquals(30, FREE_SITE_XP)
        assertFalse(opensFreeSite(GameProgress()))
        assertFalse(opensFreeSite(stars(1 to 2)))
        assertTrue(opensFreeSite(stars(1 to 3)))
        assertTrue(opensFreeSite(stars(1 to 1, 2 to 1, 3 to 1)))
    }
}
