package io.github.jerrycode777.structlens.features.game

import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GameLevels
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GameRun
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.simulate
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The film of a test and the fall that follows a structure that could not stand. */
class GameFilmTest {
    private val level = GameLevels.all.first()

    private fun part(
        id: String,
        ax: Int,
        ay: Int,
        bx: Int,
        by: Int,
        type: PartType,
    ) = GamePart(id, GridPoint(ax, ay), GridPoint(bx, by), type)

    /** One light beam across the whole first level: it is asked too much. */
    private val weak =
        GameBuild(
            listOf(
                part("a", 0, 0, 0, 2, PartType.LIGHT_COLUMN),
                part("b", 4, 0, 4, 2, PartType.LIGHT_COLUMN),
                part("c", 0, 2, 4, 2, PartType.LIGHT_BEAM),
            ),
        )

    /** The same with a column in the middle. */
    private val sound =
        GameBuild(
            listOf(
                part("a", 0, 0, 0, 2, PartType.LIGHT_COLUMN),
                part("m", 2, 0, 2, 2, PartType.LIGHT_COLUMN),
                part("b", 4, 0, 4, 2, PartType.LIGHT_COLUMN),
                part("c", 0, 2, 2, 2, PartType.LIGHT_BEAM),
                part("d", 2, 2, 4, 2, PartType.LIGHT_BEAM),
            ),
        )

    private fun film(
        build: GameBuild,
        calm: Boolean = false,
    ): GamePlayback = GamePlayback(level, level.given + build.parts, simulate(level, build), calm)

    private fun GamePlayback.play(millis: Int) {
        repeat(millis / FRAME) { advance(FRAME.toFloat()) }
    }

    @Test
    fun theFixturesAreWhatTheGameSaysTheyAre() {
        assertEquals(RunOutcome.COLLAPSES, simulate(level, weak).outcome)
        assertEquals(RunOutcome.STANDS, simulate(level, sound).outcome)
    }

    @Test
    fun aPartIsShownBrokenOnlyOnceTheStepItBrokeInHasBeenPlayed() {
        val film = film(weak)
        val broke = assertNotNull(film.run.firstBreak)
        val index = film.parts.indexOfFirst { it.id == broke.partId }
        val step =
            film.run.steps
                .first { it.broke?.partId == broke.partId }
                .index

        film.play(step * GameRun.STEP_MILLIS + GameRun.STEP_MILLIS / 2)
        assertTrue(film.brokenFor[index] < 0f, "Still whole while its step is being reached")

        film.play(GameRun.STEP_MILLIS)
        assertTrue(film.brokenFor[index] >= 0f, "Broken once the step has been played")
    }

    @Test
    fun movementsAreDrawnLargerByAWholeNumberThatIsTold() {
        val film = film(sound)
        assertTrue(film.exaggeration >= 1)
        film.play(GameRun.STEP_MILLIS)
        val solved =
            film.run.steps
                .first()
                .shifts
        val widest = solved.maxOf { maxOf(abs(it.dx), abs(it.dy)) }
        val shown = maxOf(film.dx.maxOf { abs(it) }, film.dy.maxOf { abs(it) })
        assertEquals((widest * film.exaggeration).toFloat(), shown, 1e-4f)
    }

    @Test
    fun aStructureThatHoldsIsLookedAtAndThenTheFilmEndsWithoutAFall() {
        val film = film(sound)
        film.play(film.run.steps.size * GameRun.STEP_MILLIS + 2_000)
        assertTrue(film.finished)
        assertNull(film.fall)
        assertTrue(film.brokenFor.all { it < 0f })
    }

    @Test
    fun aStructureThatCouldNotStandFallsToTheGroundAndComesToRest() {
        val film = film(weak)
        film.play(film.run.steps.size * GameRun.STEP_MILLIS + 6_000)
        assertTrue(film.finished)
        val fall = assertNotNull(film.fall)
        assertTrue(fall.y.all { it >= 0f }, "Nothing goes through the ground")
        // The feet on their foundations have not moved.
        for (foot in level.foundations) {
            val point = fall.pointOf[foot] ?: continue
            assertEquals(foot.x.toFloat(), fall.x[point], 1e-3f)
            assertEquals(0f, fall.y[point], 1e-3f)
        }
        // Whole parts kept their length, near enough: they fell, they did not stretch.
        for (stick in fall.sticks.filterNot { it.broken }) {
            val length = hypot(fall.x[stick.to] - fall.x[stick.from], fall.y[stick.to] - fall.y[stick.from])
            assertEquals(stick.length, length, 0.15f)
        }
    }

    @Test
    fun theSameTestAlwaysFallsTheSameWay() {
        val one = film(weak)
        val other = film(weak)
        val length = one.run.steps.size * GameRun.STEP_MILLIS + 3_000
        one.play(length)
        other.play(length)
        val first = assertNotNull(one.fall)
        val second = assertNotNull(other.fall)
        assertContentEquals(first.x, second.x)
        assertContentEquals(first.y, second.y)
        assertContentEquals(one.dust.x, other.dust.x)
    }

    @Test
    fun withLessMotionThereIsNoFallNoJoltAndNoDustButTheBreakIsStillShown() {
        val film = film(weak, calm = true)
        film.play(film.run.steps.size * GameRun.STEP_MILLIS + 2_000)
        assertTrue(film.finished)
        assertNull(film.fall)
        assertEquals(0f, film.joltX)
        assertTrue(film.dust.life.all { it <= 0f })
        assertTrue(film.brokenFor.any { it >= 0f })
    }

    @Test
    fun skippingRunsTheFilmToItsEnd() {
        val film = film(weak)
        assertFalse(film.finished)
        film.skipToEnd()
        assertTrue(film.finished)
    }

    @Test
    fun aBrokenPartFallsAsTwoPiecesThatNoLongerMeet() {
        val run = simulate(level, weak)
        val broken = run.breaks.mapTo(HashSet()) { it.partId }
        val fall = fallOf(level, level.given + weak.parts, run.steps.last(), broken)
        for (id in broken) assertEquals(2, fall.sticks.count { it.partId == id && it.broken })
        repeat(240) { fall.step() }
        assertTrue(fall.unrest < 0.05f, "It comes to rest: ${fall.unrest}")
    }

    private companion object {
        const val FRAME = 16
    }
}
