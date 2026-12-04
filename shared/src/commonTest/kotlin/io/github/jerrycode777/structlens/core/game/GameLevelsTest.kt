package io.github.jerrycode777.structlens.core.game

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Every level can be lost by the obvious first try and won by a stored build, within its budget. */
class GameLevelsTest {
    private fun describe(run: GameRun) =
        "${run.outcome} ${run.collapse ?: ""} stars=${run.stars} cost=${run.cost} " +
            "hardest=${run.hardestPartId}:${run.hardestUse} sway=${run.widestSway} breaks=${run.breaks} gaps=${run.gaps}"

    @Test
    fun theLevelsAreNumberedInOrderAndEachHasItsStoredBuilds() {
        assertEquals((1..GameLevels.all.size).toList(), GameLevels.all.map { it.number })
        assertEquals(
            GameLevels.all.size,
            GameLevels.all
                .map { it.id }
                .toSet()
                .size,
        )
        assertEquals(GameLevels.all.map { it.id }.toSet(), GameSolutions.byLevel.keys)
        for (level in GameLevels.all) {
            assertEquals(level, GameLevels.byId(level.id))
            assertTrue(level.width <= GameLevel.MAX_SIDE && level.height <= GameLevel.MAX_SIDE, level.id)
            assertTrue(level.shakeSteps in 1..GameLevel.MAX_SHAKE_STEPS, level.id)
            assertTrue(level.stars.thriftyCost <= level.budget, level.id)
        }
    }

    @Test
    fun theObviousFirstTryOfEveryLevelDoesNotPass() {
        val wrong = mutableListOf<String>()
        for (level in GameLevels.all) {
            val run = simulate(level, GameSolutions.byLevel.getValue(level.id).naive)
            val fails = run.outcome == RunOutcome.COLLAPSES || run.outcome == RunOutcome.SWAYS_TOO_FAR
            if (!fails || run.gaps.isNotEmpty() || run.stars != 0) wrong += "${level.id}: ${describe(run)}"
        }
        assertTrue(wrong.isEmpty(), wrong.joinToString("\n"))
    }

    @Test
    fun everyLevelHasAStoredBuildThatStandsWithinItsBudget() {
        val wrong = mutableListOf<String>()
        for (level in GameLevels.all) {
            val played = GameSolutions.byLevel.getValue(level.id)
            val run = simulate(level, played.solution)
            val stands = run.outcome == RunOutcome.STANDS && run.breaks.isEmpty()
            if (!stands || run.cost > level.budget || run.stars < 1) wrong += "${level.id}: ${describe(run)}"
            // Not on a knife's edge: the build still stands when the ground shakes a little harder.
            val harder = simulate(level.copy(shake = level.shake * 1.03), played.solution)
            if (harder.outcome != RunOutcome.STANDS) wrong += "${level.id} shaken a little harder: ${describe(harder)}"
            played.best?.let { best ->
                val top = simulate(level, best)
                if (top.stars != 3) wrong += "${level.id} best: ${describe(top)}"
            }
        }
        assertTrue(wrong.isEmpty(), wrong.joinToString("\n"))
    }

    @Test
    fun aLevelIsNeverWonByBuildingNothing() {
        for (level in GameLevels.all) {
            val run = simulate(level, GameBuild())
            assertEquals(RunOutcome.NOT_READY, run.outcome, level.id)
            assertNotNull(run.gaps.firstOrNull { it.kind == BuildGapKind.FLOOR_NOT_CARRIED }, level.id)
        }
    }
}
