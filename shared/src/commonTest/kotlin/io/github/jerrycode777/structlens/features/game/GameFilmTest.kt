package io.github.jerrycode777.structlens.features.game

import io.github.jerrycode777.structlens.core.game.CollapseKind
import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GameLevels
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GameRun
import io.github.jerrycode777.structlens.core.game.GameSolutions
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartKind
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

    // The game's own stored builds for its first level: a first try that must not pass, and one that stands.
    private val played = GameSolutions.byLevel.getValue(level.id)
    private val weak = played.naive
    private val sound = played.solution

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
    }

    /** The first level whose stored first try ends in a collapse of [kind], with that try and its run. */
    private fun fallen(kind: CollapseKind): Triple<GameLevel, GameBuild, GameRun>? =
        GameLevels.all.firstNotNullOfOrNull { level ->
            val build = GameSolutions.byLevel.getValue(level.id).naive
            val run = simulate(level, build)
            Triple(level, build, run).takeIf { run.collapse == kind }
        }

    private fun fallOf(case: Triple<GameLevel, GameBuild, GameRun>): FallSimulation {
        val (level, build, run) = case
        val broken = run.breaks.mapTo(HashSet()) { it.partId }
        return fallOf(level, level.given + build.parts, run.steps.lastOrNull(), broken, run.collapse)
    }

    private fun FallSimulation.runToItsEnd() {
        var guard = 0
        while (!finished && guard++ < 1_000) step()
    }

    @Test
    fun whateverTheCollapseTheFallEndsOnTheGroundWithNothingThroughItAndNothingStretched() {
        val cases = CollapseKind.entries.mapNotNull { fallen(it) }
        assertTrue(cases.isNotEmpty())
        for (case in cases) {
            val fall = fallOf(case)
            fall.runToItsEnd()
            val kind = case.third.collapse
            assertTrue(fall.finished, "$kind comes to an end")
            assertTrue(fall.steps <= 360, "$kind ends within six seconds of film")
            assertTrue(fall.y.all { it >= -1e-3f }, "$kind: nothing goes through the ground")
            for (body in fall.bodies.filter { it.active && it.from != it.to }) {
                val length = hypot(fall.x[body.to] - fall.x[body.from], fall.y[body.to] - fall.y[body.from])
                assertEquals(body.length, length, 0.2f, "$kind: a ${body.kind} keeps its length")
            }
        }
    }

    @Test
    fun aStructureThatCouldNotStandComesDownWholeAndItsFloorsLandWithIt() {
        val case = assertNotNull(fallen(CollapseKind.CANNOT_STAND) ?: fallen(CollapseKind.OVERWHELMED))
        val level = case.first
        val fall = fallOf(case)
        fall.runToItsEnd()
        // Nothing is left standing at the height it was built: every joint above the ground has come down.
        for ((joint, point) in fall.pointOf) {
            if (joint.y >
                0
            ) {
                assertTrue(fall.y[point] < joint.y - 0.5f, "The joint at $joint came down: ${fall.y[point]}")
            }
        }
        val slabs = fall.bodies.filter { it.kind == FallBodyKind.SLAB }
        assertEquals(level.floors.sumOf { it.toX - it.fromX }, slabs.size, "One slab for every cell of floor")
        // The slabs lie on the ground or on what landed before them, never back up where they were.
        val lowestFloor = level.floors.minOf { it.y }
        assertTrue(slabs.all { fall.y[it.from] < lowestFloor - 0.5f && fall.y[it.to] < lowestFloor - 0.5f })
        // And what landed raised the ground, so that not everything lies in one line.
        assertTrue((0..level.width).any { fall.groundAt(it.toFloat()) > 0f }, "Something lies on something")
    }

    @Test
    fun whenOnlyAFloorFellTheRestOfTheStructureIsLeftStanding() {
        // A floor that went through its beam, with nothing but beams broken.
        val case =
            GameLevels.all.firstNotNullOfOrNull { level ->
                val build = GameSolutions.byLevel.getValue(level.id).naive
                val run = simulate(level, build)
                val kinds = (level.given + build.parts).filter { part -> run.breaks.any { it.partId == part.id } }
                Triple(level, build, run).takeIf {
                    run.collapse == CollapseKind.FLOOR_FELL && kinds.all { it.type.kind == PartKind.BEAM }
                }
            } ?: return
        val (level, build, run) = case
        val broken = run.breaks.mapTo(HashSet()) { it.partId }
        val fall = fallOf(case)
        val before = fall.pointOf.mapValues { (_, point) -> fall.x[point] to fall.y[point] }
        fall.runToItsEnd()
        // Every joint is where the test left it: the frame stood.
        for ((joint, point) in fall.pointOf) {
            assertEquals(before.getValue(joint).first, fall.x[point], 1e-4f)
            assertEquals(before.getValue(joint).second, fall.y[point], 1e-4f)
        }
        // What the broken beams carried came down.
        val slabs = fall.bodies.filter { it.kind == FallBodyKind.SLAB }
        assertTrue(slabs.any { fall.y[it.from] < level.floors.minOf { floor -> floor.y } - 0.5f }, "A slab fell")
        assertTrue(broken.isNotEmpty() && (level.given + build.parts).any { it.id in broken })
    }

    @Test
    fun aWallThatComesDownWithItsFrameBreaksIntoLumpsWhereItLands() {
        // A structure with walls the test did not break, which comes down whole.
        val case =
            assertNotNull(
                GameLevels.all.firstNotNullOfOrNull { level ->
                    val build = GameSolutions.byLevel.getValue(level.id).naive
                    val run = simulate(level, build)
                    val broken = run.breaks.mapTo(HashSet()) { it.partId }
                    val wholeWalls =
                        (level.given + build.parts).any {
                            it.type.kind == PartKind.WALL && it.id !in broken
                        }
                    Triple(level, build, run).takeIf { run.collapse == CollapseKind.OVERWHELMED && wholeWalls }
                },
            )
        val (level, build, run) = case
        val broken = run.breaks.mapTo(HashSet()) { it.partId }
        val walls = (level.given + build.parts).filter { it.type.kind == PartKind.WALL && it.id !in broken }
        val fall = fallOf(case)
        assertTrue(walls.none { fall.isShattered(it.id) }, "Whole until it lands")
        assertTrue(fall.bodies.filter { it.kind == FallBodyKind.BRICK }.none { it.active })

        fall.runToItsEnd()

        assertTrue(walls.all { fall.isShattered(it.id) }, "Once one wall broke up on landing, the others followed")
        val lumps = fall.bodies.filter { it.kind == FallBodyKind.BRICK && it.active }
        assertTrue(lumps.isNotEmpty())
        assertTrue(lumps.all { fall.y[it.from] >= -1e-3f && fall.y[it.to] >= -1e-3f }, "Its lumps lie on the ground")
    }

    @Test
    fun aLongBarThatLandsHardSnapsOnceAndItsHalvesKeepTheirLength() {
        val case = assertNotNull(fallen(CollapseKind.OVERWHELMED))
        val fall = fallOf(case)
        // The whole bars of columns and beams: a wall's edges are bars too, and break up another way.
        val partsOf = fall.bodies.filter { it.kind == FallBodyKind.PART }.groupBy { it.partId }
        val whole =
            fall.bodies.filter {
                it.kind == FallBodyKind.PART && it.active && it.length >= 1.6f && partsOf.getValue(it.partId).size == 3
            }
        assertTrue(whole.isNotEmpty())
        fall.runToItsEnd()
        // Some long bar came down hard enough to snap; its place is taken by two shorter bars of the same part.
        val snapped = whole.filter { !it.active }
        assertTrue(snapped.isNotEmpty(), "A long bar snapped on landing")
        for (bar in snapped) {
            val halves = fall.bodies.filter { it.partId == bar.partId && it.active && it.kind == FallBodyKind.PART }
            assertTrue(halves.size >= 2, "It lies in two halves")
            assertTrue(halves.all { it.length < bar.length })
        }
    }

    @Test
    fun aPartThatBrokeFallsAsSeveralPieces() {
        val case =
            assertNotNull(
                CollapseKind.entries.firstNotNullOfOrNull {
                    fallen(it)?.takeIf { c ->
                        c.third.breaks.isNotEmpty()
                    }
                },
            )
        val (level, build, run) = case
        val fall = fallOf(case)
        val lines = (level.given + build.parts).filter { it.type.kind != PartKind.WALL }.associateBy { it.id }
        for (broke in run.breaks) {
            if (broke.partId !in lines) continue
            assertTrue(fall.bodies.count { it.partId == broke.partId && it.kind == FallBodyKind.PIECE } >= 3)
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
    fun peopleComeInAsTheTestLetsThemAndLeaveBeforeABuildingFalls() {
        // A level whose floors carry people, and a first try that falls.
        val (level, build, run) =
            assertNotNull(
                GameLevels.all.firstNotNullOfOrNull { level ->
                    val build = GameSolutions.byLevel.getValue(level.id).naive
                    val run = simulate(level, build)
                    val carries = level.floors.any { it.peoplePerCell > 0.0 }
                    Triple(level, build, run).takeIf {
                        carries && run.outcome == RunOutcome.COLLAPSES &&
                            run.steps.any { it.live > 0.0 }
                    }
                },
            )
        val film = GamePlayback(level, level.given + build.parts, run)
        val cells = level.floors.filter { it.peoplePerCell > 0.0 }.sumOf { it.toX - it.fromX }
        assertEquals(cells * 2, film.people.size, "Two people for every cell of a floor that carries people")
        assertTrue(film.cameIn.all { it < 0f }, "Nobody is in before the test")

        val firstLive = run.steps.indexOfFirst { it.live > 0.0 }
        film.play((firstLive + 1) * GameRun.STEP_MILLIS)
        val inside = film.cameIn.count { it >= 0f }
        assertTrue(inside in 1..film.people.size, "Some came in with the first people: $inside")

        // To the end of the test, then: everybody leaves before anything falls.
        film.play(run.steps.size * GameRun.STEP_MILLIS - (firstLive + 1) * GameRun.STEP_MILLIS + 32)
        assertNull(film.fall)
        film.play(1_000)
        assertEquals(1f, film.fled)
        assertNotNull(film.fall)
    }

    @Test
    fun theWindAndThePeopleFollowTheTestsShares() {
        val level = GameLevels.all.first { it.wind > 0.0 }
        val build = GameSolutions.byLevel.getValue(level.id).solution
        val run = simulate(level, build)
        val film = GamePlayback(level, level.given + build.parts, run)
        film.play(run.steps.size * GameRun.STEP_MILLIS)
        assertEquals(
            run.steps
                .last()
                .wind
                .toFloat(),
            film.wind,
            1e-3f,
        )
        assertEquals(
            run.steps
                .last()
                .live
                .toFloat(),
            film.live,
            1e-3f,
        )
    }

    @Test
    fun skippingRunsTheFilmToItsEnd() {
        val film = film(weak)
        assertFalse(film.finished)
        film.skipToEnd()
        assertTrue(film.finished)
    }

    private companion object {
        const val FRAME = 16
    }
}
