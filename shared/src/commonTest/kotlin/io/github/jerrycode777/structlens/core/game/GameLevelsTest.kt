package io.github.jerrycode777.structlens.core.game

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Nobody play-tests the levels, so these tests play them: with the plain light frame a first player
 * builds, with every build one move away from it, with the heaviest parts everywhere, and with the
 * stored builds. They hold every level to being lost clearly by the plain frame, won by the move its
 * lesson is about, and worth three stars only for more than a first passing build.
 */
class GameLevelsTest {
    private fun describe(run: GameRun) =
        "${run.outcome} ${run.collapse ?: ""} stars=${run.stars} cost=${run.cost} " +
            "hardest=${run.hardestPartId}:${run.hardestUse} sway=${run.widestSway} breaks=${run.breaks} gaps=${run.gaps}"

    private fun played(level: GameLevel) = GameSolutions.byLevel.getValue(level.id)

    private fun GameRun.passes() = outcome == RunOutcome.STANDS

    /** The first try of a level: the plain light frame, or for the first level its two columns and one long beam. */
    private fun firstTry(level: GameLevel) =
        if (level.number ==
            1
        ) {
            played(level).naive
        } else {
            GameSearch.plainFrame(level)
        }

    /** The levels whose lesson is where things go, not how heavy they are. */
    private val aboutArrangement = setOf(3, 4, 5, 6, 7, 9, 10, 11, 12)

    private fun check(collect: MutableList<String>.(GameLevel) -> Unit) {
        val wrong = mutableListOf<String>()
        for (level in GameLevels.all) wrong.collect(level)
        assertTrue(wrong.isEmpty(), wrong.joinToString("\n"))
    }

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
    fun aLevelIsNeverWonByBuildingNothing() {
        for (level in GameLevels.all) {
            val run = simulate(level, GameBuild())
            assertEquals(RunOutcome.NOT_READY, run.outcome, level.id)
            assertNotNull(run.gaps.firstOrNull { it.kind == BuildGapKind.FLOOR_NOT_CARRIED }, level.id)
        }
    }

    @Test
    fun thePlainLightFrameFailsEveryLevelAndNotByAHair() =
        check { level ->
            val frame = firstTry(level)
            val run = simulate(level, frame)
            if (run.gaps.isNotEmpty() || run.passes()) add("${level.id} plain frame: ${describe(run)}")
            // Still lost with 15% less shaking, or 10% less weight where nothing shakes.
            val easier = simulate(GameSearch.easier(level), frame)
            if (easier.passes()) add("${level.id} plain frame on an easier level: ${describe(easier)}")
            val stored = simulate(level, played(level).naive)
            if (stored.gaps.isNotEmpty() || stored.passes()) add("${level.id} stored first try: ${describe(stored)}")
        }

    @Test
    fun buyingTheHeaviestPartsEverywhereIsNeverTheAnswerWhereTheLessonIsArrangement() =
        check { level ->
            if (level.number !in aboutArrangement) return@check
            val heaviest = GameSearch.heaviestFrame(level)
            val run = simulate(level.copy(budget = Int.MAX_VALUE), heaviest)
            if (run.passes() && heaviest.cost <= level.budget) add("${level.id} heaviest frame: ${describe(run)}")
            // Nor is making a single part heavier.
            for (attempt in GameSearch.oneMoveFrom(level).filter { it.isUpgrade }) {
                val upgraded = simulate(level, attempt.build)
                if (upgraded.passes()) add("${level.id} ${attempt.move}: ${describe(upgraded)}")
            }
        }

    @Test
    fun theFirstThreeLevelsAreWonWithOneMove() {
        // Level 1: one column under the middle of the long beam.
        assertEquals(
            RunOutcome.STANDS,
            simulate(GameFixtures.level, GameFixtures.failingBuild.applying(GameFixtures.fix)).outcome,
        )
        for (level in GameLevels.all.subList(1, 3)) {
            val winning = GameSearch.oneMoveFrom(level).filter { simulate(level, it.build).passes() }
            assertTrue(winning.isNotEmpty(), "${level.id}: no single move wins it")
        }
        // Level 2 by a heavier column under both floors, level 3 by a diagonal.
        val second = GameLevels.all[1]
        assertEquals(
            listOf("heavier c2-0"),
            GameSearch
                .oneMoveFrom(second)
                .filter {
                    simulate(second, it.build).passes()
                }.map { it.move },
        )
        val third = GameLevels.all[2]
        assertTrue(
            GameSearch
                .oneMoveFrom(third)
                .filter {
                    simulate(third, it.build).passes()
                }.all { it.move.startsWith("brace") },
        )
    }

    @Test
    fun theHarderLevelsAreNotWonWithOneMove() {
        // What one move wins, level by level. A change here means a level became easier or harder: look before accepting it.
        val wins =
            GameLevels.all.associate { level ->
                level.number to
                    GameSearch.oneMoveFrom(level).filter { simulate(level, it.build).passes() }.map { it.move }
            }
        for (number in listOf(4, 6, 7, 11, 12)) assertEquals(emptyList(), wins.getValue(number), "level $number")
        // One wall or one brace in the right place is the first answer of these; the stars ask for more.
        assertEquals(listOf("wall 4,0-6,2"), wins.getValue(5))
        assertEquals(listOf("wall 2,0-4,2"), wins.getValue(9))
        assertEquals(listOf("wall 0,0-2,2"), wins.getValue(10))
        assertEquals(setOf("brace 0,3-3,0", "brace 3,3-6,2", "heavier c6-2"), wins.getValue(8).toSet())
    }

    @Test
    fun everyLevelHasAStoredBuildThatPassesWithoutTakingEveryStar() =
        check { level ->
            val run = simulate(level, played(level).solution)
            if (!run.passes() || run.breaks.isNotEmpty() ||
                run.cost > level.budget
            ) {
                add("${level.id}: ${describe(run)}")
            }
            if (run.stars !in 1..2) add("${level.id}: a first passing build has ${run.stars} stars")
            // Not on a knife's edge: it still stands with 3% more shaking, or 3% more weight where nothing shakes.
            val harder =
                if (level.shake > 0.0) {
                    level.copy(shake = level.shake * MORE)
                } else {
                    level.copy(floors = level.floors.map { it.copy(weightPerCell = it.weightPerCell * MORE) })
                }
            val pushed = simulate(harder, played(level).solution)
            if (!pushed.passes() || pushed.breaks.isNotEmpty()) add("${level.id} made 3% harder: ${describe(pushed)}")
        }

    @Test
    fun everyLevelCanBeWonWithThreeStars() =
        check { level ->
            val best = played(level).best
            val run = simulate(level, best)
            if (run.stars != GameProgress.MAX_STARS || run.gaps.isNotEmpty()) add("${level.id} best: ${describe(run)}")
            // It costs more than the first passing build: the third star is for doing more, not less.
            if (best.cost <= played(level).solution.cost) add("${level.id}: the best build is no dearer than the first")
        }

    private companion object {
        const val MORE = 1.03
    }
}
