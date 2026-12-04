package io.github.jerrycode777.structlens.features.game

import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GameLevels
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GameSolutions
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.simulate
import kotlin.test.Test
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.measureTime

/**
 * What a test of the game costs. The level screen works a test out on the main thread when "Test
 * it" is pressed, so it has to stay well inside the time of a frame or two; this fails if it stops
 * doing so. Measured on the machine that runs the tests, which is not a phone.
 */
class GameSimulationCostTest {
    /** The middle one of [RUNS] timings, after a few runs that are thrown away while the code warms up. */
    private fun typicalCost(
        level: GameLevel,
        build: GameBuild,
    ): Duration {
        repeat(WARM_UP) { simulate(level, build) }
        return List(RUNS) { measureTime { simulate(level, build) } }.sorted()[RUNS / 2]
    }

    @Test
    fun theLargestLevelIsTestedWithinAFrame() {
        // The level whose stored solution has the most parts: the longest test the game's levels ask for.
        val level =
            GameLevels.all.maxBy {
                it.given.size +
                    GameSolutions.byLevel
                        .getValue(it.id)
                        .solution.parts.size
            }
        val build = GameSolutions.byLevel.getValue(level.id).solution
        val cost = typicalCost(level, build)
        println("COST of ${level.id} with ${level.given.size + build.parts.size} parts: $cost")
        assertTrue(cost.inWholeMilliseconds < MOST_MILLIS, "A test of ${level.id} took $cost")
    }

    @Test
    fun aFullFreeBuildSiteIsTestedWithinAFrameOrTwo() {
        // Every other bay of the free-build site framed, floor by floor: far more than a level asks for.
        val level = GameLevels.sandbox()
        val heights = listOf(0) + level.floors.map { it.y }.sorted()
        val parts = ArrayList<GamePart>()
        for (x in 0..level.width step 2) {
            for (i in 0 until heights.size - 1) {
                parts +=
                    GamePart("c$x-$i", GridPoint(x, heights[i]), GridPoint(x, heights[i + 1]), PartType.HEAVY_COLUMN)
            }
        }
        for (y in heights.drop(1)) {
            for (x in 0 until level.width step 2) {
                parts += GamePart("b$x-$y", GridPoint(x, y), GridPoint(x + 2, y), PartType.HEAVY_BEAM)
            }
        }
        val build = GameBuild(parts)
        assertNotEquals(RunOutcome.NOT_READY, simulate(level, build).outcome, "The site is fully framed")
        val cost = typicalCost(level, build)
        println("COST of the free-build site with ${parts.size} parts: $cost")
        assertTrue(cost.inWholeMilliseconds < MOST_MILLIS, "A test of the free-build site took $cost")
    }

    private companion object {
        const val WARM_UP = 5
        const val RUNS = 15

        /** Two frames at sixty a second, and room for a slower machine than the one this was written on. */
        const val MOST_MILLIS = 33
    }
}
