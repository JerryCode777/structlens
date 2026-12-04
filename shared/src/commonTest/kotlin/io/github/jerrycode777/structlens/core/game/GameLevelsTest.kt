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
        assertEquals(TUTORIAL_LEVELS, 3)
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
            if (run.stars !in 1..2) add("${level.id}: this stored answer has ${run.stars} stars")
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
            // After the first three levels it costs more than the first passing build: the third star
            // is for doing more, not less.
            if (level.number > TUTORIAL_LEVELS && best.cost <= played(level).solution.cost) {
                add("${level.id}: the best build is no dearer than the first")
            }
        }

    @Test
    fun theFirstThreeLevelsGiveThreeStarsForTheMoveTheyTeach() {
        // Level 1: the column under the middle of the long beam.
        val first = GameFixtures.level
        assertEquals(
            GameProgress.MAX_STARS,
            simulate(first, GameFixtures.failingBuild.applying(GameFixtures.fix)).stars,
        )
        // Level 2: one heavier column under both floors. Level 3: one diagonal, either way.
        for (level in GameLevels.all.subList(1, TUTORIAL_LEVELS)) {
            val winning = GameSearch.oneMoveFrom(level).map { simulate(level, it.build) }.filter { it.passes() }
            assertTrue(winning.isNotEmpty() && winning.all { it.stars == GameProgress.MAX_STARS }, level.id)
        }
        // From level 4 on, no single move takes three stars.
        for (level in GameLevels.all.drop(TUTORIAL_LEVELS)) {
            val stars = GameSearch.oneMoveFrom(level).map { simulate(level, it.build).stars }
            assertTrue(stars.none { it == GameProgress.MAX_STARS }, "${level.id}: one move takes three stars")
        }
    }

    /**
     * A wall carries its push down to the ground, so in every stored answer each wall stands on
     * foundations or on another wall of the same bay. Walls that stop above an open storey are what
     * level 10 shows failing, and only a stored first try may have them.
     */
    @Test
    fun inEveryStoredAnswerTheWallsReachTheGround() =
        check { level ->
            for ((name, build) in listOf("solution" to played(level).solution, "best" to played(level).best)) {
                val walls = build.parts.filter { it.type.kind == PartKind.WALL }
                for (wall in walls) {
                    val low = minOf(wall.a.y, wall.b.y)
                    val left = minOf(wall.a.x, wall.b.x)
                    val right = maxOf(wall.a.x, wall.b.x)
                    val onTheGround =
                        GridPoint(left, low) in level.foundations && GridPoint(right, low) in level.foundations
                    val onAWall =
                        walls.any { below ->
                            maxOf(below.a.y, below.b.y) == low &&
                                minOf(below.a.x, below.b.x) == left && maxOf(below.a.x, below.b.x) == right
                        }
                    if (!onTheGround && !onAWall) add("${level.id} $name: the wall ${wall.id} stands on nothing")
                }
            }
        }

    @Test
    fun wallsAtOneEndOnlyDoNotWinTheLevelAboutWallsAndFrameTogether() {
        val level = GameLevels.byId("walls-and-frame")!!
        val both = played(level).best
        for (end in listOf(0, 6)) {
            val oneEnd =
                GameBuild(both.parts.filterNot { it.type.kind == PartKind.WALL && minOf(it.a.x, it.b.x) == end })
            assertTrue(oneEnd.parts.count { it.type.kind == PartKind.WALL } == 3)
            assertEquals(RunOutcome.COLLAPSES, simulate(level, oneEnd).outcome, "walls missing at x=$end")
        }
        // Nor does it stand on its walls alone: without the heavier column the tank's weight crushes the one under it.
        val lightColumns =
            GameBuild(
                both.parts.map {
                    if (it.type ==
                        PartType.HEAVY_COLUMN
                    ) {
                        it.copy(type = PartType.LIGHT_COLUMN)
                    } else {
                        it
                    }
                },
            )
        assertEquals(RunOutcome.COLLAPSES, simulate(level, lightColumns).outcome)
        // The middle stays open on every storey: no wall may go there.
        val inTheHall = GamePart("hall", GridPoint(2, 2), GridPoint(4, 4), PartType.WALL)
        assertEquals(EditRefusal.IN_AN_OPEN_AREA, checkPart(level, GameBuild(), inTheHall))
    }

    private companion object {
        const val TUTORIAL_LEVELS = 3
        const val MORE = 1.03
    }
}
