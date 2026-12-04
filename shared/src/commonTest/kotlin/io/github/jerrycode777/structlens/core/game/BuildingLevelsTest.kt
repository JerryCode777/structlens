package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.game.BuildingFixtures.frame
import io.github.jerrycode777.structlens.core.game.BuildingFixtures.wall
import io.github.jerrycode777.structlens.core.game.BuildingFixtures.with
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every building level shows its lesson: the plain frame fails, each tempting half-answer fails, and
 * a fair answer stands with room to spare and can earn every star. The answers here are the tests'
 * own, never shown to a player.
 */
class BuildingLevelsTest {
    private val x1 = FrameLine(Axis.X, 0)
    private val x2 = FrameLine(Axis.X, 1)
    private val lineA = FrameLine(Axis.Y, 0)
    private val lineB = FrameLine(Axis.Y, 1)
    private val lineC = FrameLine(Axis.Y, 2)

    private fun level(id: String) = BuildingLevels.byId(id)!!

    /** [build] with the parts [ids] made heavy. */
    private fun BuildingBuild.heavy(ids: Collection<String>) =
        copy(
            parts =
                parts.map { part ->
                    when {
                        part.id !in ids -> part
                        part is BuildingPart.Column -> part.copy(type = PartType.HEAVY_COLUMN)
                        part is BuildingPart.Beam -> part.copy(type = PartType.HEAVY_BEAM)
                        else -> part
                    }
                },
        )

    private fun BuildingBuild.walls(vararg walls: Triple<FrameLine, Int, IntRange>) =
        walls.fold(this) { build, (line, bay, storeys) -> storeys.fold(build) { b, s -> b.with(wall(line, bay, s)) } }

    private fun fails(
        level: BuildingLevel,
        build: BuildingBuild,
        why: String,
    ) {
        val run = simulateBuilding(level, build)
        assertTrue(run.gaps.isEmpty(), "${level.id}, $why: ${run.gaps}")
        assertTrue(run.outcome != RunOutcome.STANDS, "${level.id}, $why: it stood")
    }

    /** It stands with every part below [margin] of its strength and the sway below 90% of any limit, and earns 3 stars. */
    private fun standsWell(
        level: BuildingLevel,
        build: BuildingBuild,
        margin: Double = 0.9,
    ): BuildingRun {
        val run = simulateBuilding(level, build)
        assertEquals(RunOutcome.STANDS, run.outcome, "${level.id}: ${run.gaps} ${run.firstBreak}")
        assertTrue(run.hardestUse < margin, "${level.id}: ${run.hardestPartId} at ${run.hardestUse}")
        level.swayLimit?.let { assertTrue(run.widestSway < 0.9 * it, "${level.id}: sway ${run.widestSway}") }
        assertEquals(3, run.stars, "${level.id}: cost ${run.cost}, hardest ${run.hardestUse}")
        return run
    }

    @Test
    fun theLevelsAreNumberedOnFromTheElevationLevelsAndWellFormed() {
        assertEquals(
            (GameLevels.all.size + 1..GameLevels.all.size + BuildingLevels.all.size).toList(),
            BuildingLevels.all.map { it.number },
        )
        val ids = GameLevels.all.map { it.id } + BuildingLevels.all.map { it.id }
        assertEquals(ids.distinct(), ids)
        for (level in BuildingLevels.all) {
            assertTrue(level.grid.isWellFormed, level.id)
            assertTrue(level.foundations.all { level.grid.has(it) }, level.id)
            assertTrue(level.loads.all { it.level in 1..level.grid.levels }, level.id)
            assertEquals(emptyList(), buildingGapsOf(level, frame(level)), "${level.id}: the plain frame can be built")
        }
    }

    @Test
    fun twoRoomsTeachThatTheLineBetweenThemCarriesBoth() {
        val level = level("two-rooms")
        val plain = frame(level)
        fails(level, plain, "the plain frame")
        val run = simulateBuilding(level, plain)
        assertTrue(run.firstBreak!!.partId.startsWith("c-B-"), "a column on line B goes first: ${run.firstBreak}")
        val lineB = listOf("c-B-1-0", "c-B-2-0", "b-B-0-1")
        standsWell(level, plain.heavy(lineB))
        assertTrue(
            frame(level, PartType.HEAVY_COLUMN, PartType.HEAVY_BEAM).costIn(level.grid) > level.budget,
            "not all heavy",
        )
    }

    @Test
    fun windFromTwoSidesTeachesAWallForEachDirection() {
        val level = level("wind-from-two-sides")
        val plain = frame(level)
        val groundColumns = plain.parts.filter { it is BuildingPart.Column && it.storey == 0 }.map { it.id }
        val allColumns = plain.parts.filterIsInstance<BuildingPart.Column>().map { it.id }
        fails(level, plain, "the plain frame")
        fails(level, plain.heavy(allColumns), "heavy columns and no wall")
        val alongX = plain.heavy(allColumns).walls(Triple(x1, 0, 0..2), Triple(x2, 0, 0..2))
        fails(level, alongX, "walls along X only")
        val oneEach = plain.heavy(allColumns).walls(Triple(x1, 0, 0..2), Triple(lineA, 0, 0..2))
        fails(level, oneEach, "one wall each way")
        assertTrue(simulateBuilding(level, oneEach).twist.isNotEmpty(), "one wall each way is told it would twist")
        val lightBeside =
            plain.walls(
                Triple(x1, 0, 0..2),
                Triple(x2, 0, 0..2),
                Triple(lineA, 0, 0..2),
                Triple(
                    lineB,
                    0,
                    0..2,
                ),
            )
        fails(level, lightBeside, "walls each way with light columns beside them")
        val answer = lightBeside.heavy(groundColumns)
        val run = standsWell(level, answer)
        assertEquals(emptyList(), run.twist, "walls on both sides of each direction do not twist")
    }

    @Test
    fun theCornerShopStandsOnWallsAtTheBackAndSidesAndIsToldItWouldTwist() {
        val level = level("corner-shop")
        val plain = frame(level)
        fails(level, plain, "the plain frame")
        val lineBParts = listOf("c-B-1-0", "c-B-2-0", "c-B-1-1", "c-B-2-1", "b-B-0-1", "b-B-0-2")
        val heavyB = plain.heavy(lineBParts)
        fails(level, heavyB, "a heavy line B and no wall")
        fails(level, heavyB.walls(Triple(lineA, 0, 0..1), Triple(lineC, 0, 0..1)), "walls at the sides only")
        assertEquals(
            EditRefusal.IN_AN_OPEN_AREA,
            checkBuildingPart(level, heavyB, wall(x1, 0, 0)),
            "the shop front stays open",
        )
        val answer =
            heavyB.walls(
                Triple(x2, 0, 0..1),
                Triple(x2, 1, 0..1),
                Triple(lineA, 0, 0..1),
                Triple(
                    lineC,
                    0,
                    0..1,
                ),
            )
        val run = standsWell(level, answer)
        assertTrue(
            run.twist.any { it.along == Axis.X && it.storey == 0 },
            "the back walls pull the stiffness off the middle",
        )
    }
}

/** The building levels played by a small search: no single move from the plain frame wins, and buying the heaviest frame does not either. */
class BuildingSearchTest {
    @Test
    fun noSingleMoveFromThePlainFrameWinsABuildingLevelExceptTheMoveItTeaches() {
        for (level in BuildingLevels.all) {
            val tries = BuildingSearch.oneMoveFrom(level)
            assertTrue(tries.size >= 10, "${level.id}: only ${tries.size} moves were tried")
            val wins =
                tries.filter { attempt ->
                    val run = simulateBuilding(level, attempt.build)
                    assertTrue(run.gaps.isEmpty(), "${level.id}, ${attempt.name}: ${run.gaps}")
                    run.outcome == RunOutcome.STANDS
                }
            if (level.id == "two-rooms") {
                // Its lesson is one move: the line between the rooms carries both, so a heavier part
                // there may win it, and nothing anywhere else may.
                assertTrue(wins.isNotEmpty(), "two-rooms is won by a heavier part on line B")
                for (win in wins) {
                    assertTrue(
                        win.name.startsWith("heavier ") && "-B-" in win.name,
                        "two-rooms: ${win.name}",
                    )
                }
            } else {
                assertEquals(emptyList(), wins.map { it.name }, "${level.id}: one move wins it")
            }
        }
    }

    @Test
    fun theHeaviestFrameDoesNotWinALevelWhoseLessonIsWhereThingsGo() {
        // Each level costs less than its heaviest frame everywhere, or that frame still falls.
        for (level in BuildingLevels.all) {
            val run = simulateBuilding(level, BuildingSearch.heaviestFrame(level))
            assertTrue(run.outcome != RunOutcome.STANDS, "${level.id}: the heaviest frame stands")
        }
    }
}
