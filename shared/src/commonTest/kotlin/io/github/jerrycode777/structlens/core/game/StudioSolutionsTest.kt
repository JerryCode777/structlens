package io.github.jerrycode777.structlens.core.game

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The studio has a solution for every level of the campaign, and each one is a real 3-star build. */
class StudioSolutionsTest {
    @Test
    fun everyLevelOfTheCampaignHasASolutionThatPassesCoreChecksFitsTheBudgetAndStandsWithThreeStars() {
        assertEquals(BuildingLevels.all.map { it.id }.toSet(), StudioSolutions.levelIds)
        for (level in BuildingLevels.all) {
            val build = assertNotNull(StudioSolutions.of(level.id), level.id)
            // Every part is one core accepts, taken in order, and nothing is left hanging.
            assertEquals(build, build.keptFor(level), "${level.id}: a part core refuses")
            assertEquals(emptyList(), buildingGapsOf(level, build), level.id)
            assertTrue(build.costIn(level.grid) <= level.budget, "${level.id}: over the budget")
            val run = simulateBuilding(level, build)
            assertEquals(RunOutcome.STANDS, run.outcome, "${level.id}: ${run.firstBreak}")
            assertEquals(3, run.stars, "${level.id}: cost ${run.cost}, hardest ${run.hardestUse}")
        }
    }

    @Test
    fun itsPartsCarryTheIdsTheBuildingScreenGivesAPartInTheSamePlace() {
        val build = assertNotNull(StudioSolutions.of("first-wall"))
        val ids = build.parts.map { it.id }
        assertEquals(ids.distinct(), ids)
        assertTrue("c-0-0-0" in ids && "b-X0-0-1" in ids && "s-0-0-1" in ids && "w-X0-0-0" in ids, "$ids")
        assertTrue(StudioSolutions.of("first-shake")!!.parts.any { it.id == "r-X0-0-0" })
    }

    @Test
    fun theTrainingBuildingTheFreeSiteAndAnUnknownLevelHaveNone() {
        assertNull(StudioSolutions.of(BuildingLevels.TRAINING_ID))
        assertNull(StudioSolutions.of(BuildingLevels.FREE_SITE_ID))
        assertNull(StudioSolutions.of("no-such-level"))
    }
}
