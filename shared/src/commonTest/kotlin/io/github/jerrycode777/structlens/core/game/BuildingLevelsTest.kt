package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.game.BuildingFixtures.beamId
import io.github.jerrycode777.structlens.core.game.BuildingFixtures.frame
import io.github.jerrycode777.structlens.core.game.BuildingFixtures.wall
import io.github.jerrycode777.structlens.core.game.BuildingFixtures.with
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Every level of the campaign shows its lesson: the plain frame fails, each tempting half-answer
 * fails, and a fair answer stands with room to spare and can earn every star. The answers here are
 * the tests' own, never shown to a player.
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

    /** [build] with a brace in each bay and storeys given, slanting one way and the other in turn. */
    private fun BuildingBuild.braces(vararg braces: Triple<FrameLine, Int, IntRange>) =
        braces.fold(this) { build, (line, bay, storeys) ->
            storeys.fold(build) { b, s ->
                b.with(BuildingPart.Brace("x-${lineLabel(line)}-$bay-$s", line, bay, s, rising = (s + bay) % 2 == 0))
            }
        }

    private fun BuildingBuild.columnsOf(storey: Int) =
        parts.filter { it is BuildingPart.Column && it.storey == storey }.map { it.id }

    private fun fails(
        level: BuildingLevel,
        build: BuildingBuild,
        why: String,
    ): BuildingRun {
        val run = simulateBuilding(level, build)
        assertTrue(run.gaps.isEmpty(), "${level.id}, $why: ${run.gaps}")
        assertTrue(run.outcome != RunOutcome.STANDS, "${level.id}, $why: it stood")
        return run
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
    fun theCampaignIsNumberedFromOneAndKeepsTheIdsOfTheElevationLevels() {
        assertEquals((1..BuildingLevels.all.size).toList(), BuildingLevels.all.map { it.number })
        assertTrue(BuildingLevels.all.size in 12..15, "${BuildingLevels.all.size} levels")
        val ids = BuildingLevels.all.map { it.id }
        assertEquals(ids.distinct(), ids)
        // Every elevation level carries over by its id, but the one whose stepped ground the building model has not.
        assertEquals(GameLevels.all.map { it.id } - "short-column", GameLevels.all.map { it.id }.filter { it in ids })
        for (level in BuildingLevels.all + BuildingLevels.training) {
            assertTrue(level.grid.isWellFormed, level.id)
            assertTrue(level.foundations.all { level.grid.has(it) }, level.id)
            assertTrue(level.loads.all { it.level in 1..level.grid.levels }, level.id)
            assertEquals(emptyList(), buildingGapsOf(level, frame(level)), "${level.id}: the plain frame can be built")
        }
        // The first levels are one bay deep: a beginner meets the plan, the frames and the 3D view nearly empty.
        for (level in BuildingLevels.all.take(5)) assertEquals(2, level.grid.ys.size, level.id)
    }

    @Test
    fun aLongRoomTeachesThatTheBeamsAlongItsLongSidesCarryTheSlab() {
        val level = level("first-beam")
        val plain = frame(level)
        val run = fails(level, plain, "the plain frame")
        assertTrue(run.firstBreak!!.partId.startsWith("b-A-") || run.firstBreak!!.partId.startsWith("b-B-"))
        fails(level, plain.heavy(listOf(beamId(x1, 0, 1), beamId(x2, 0, 1))), "heavy beams front and back")
        fails(level, plain.heavy(listOf(beamId(lineA, 0, 1))), "one heavy side beam")
        standsWell(level, plain.heavy(listOf(beamId(lineA, 0, 1), beamId(lineB, 0, 1))))
    }

    @Test
    fun floorsOnFloorsTeachThatTheColumnsBelowCarryEveryFloor() {
        val level = level("two-storeys")
        val plain = frame(level)
        val run = fails(level, plain, "the plain frame")
        assertTrue(run.firstBreak!!.partId.endsWith("-0"), "a ground column goes first: ${run.firstBreak}")
        fails(level, plain.heavy(plain.columnsOf(2)), "heavy columns at the top")
        standsWell(level, plain.heavy(plain.columnsOf(0)))
    }

    @Test
    fun twoRoomsTeachThatTheLineBetweenThemCarriesBoth() {
        val level = level("two-rooms")
        val plain = frame(level)
        val run = fails(level, plain, "the plain frame")
        assertTrue(run.firstBreak!!.partId.startsWith("c-B-"), "a column on line B goes first: ${run.firstBreak}")
        standsWell(level, plain.heavy(listOf("c-B-1-0", "c-B-2-0", "b-B-0-1")))
        assertTrue(
            frame(level, PartType.HEAVY_COLUMN, PartType.HEAVY_BEAM).costIn(level.grid) > level.budget,
            "not all heavy",
        )
    }

    @Test
    fun theWindTeachesABraceInEachFrameAlongIt() {
        val level = level("first-shake")
        val plain = frame(level)
        fails(level, plain, "the plain frame")
        fails(level, plain.braces(Triple(x1, 0, 0..0)), "one brace, at the front only")
        standsWell(level, plain.braces(Triple(x1, 0, 0..0), Triple(x2, 0, 0..0)))
    }

    @Test
    fun tooMuchSwayTeachesThatStrongIsNotStiff() {
        val level = level("too-much-sway")
        val plain = frame(level)
        val run = fails(level, plain, "the plain frame")
        assertEquals(RunOutcome.SWAYS_TOO_FAR, run.outcome)
        assertNull(run.firstBreak, "nothing breaks: it only sways")
        fails(level, plain.braces(Triple(x1, 0, 0..1), Triple(x2, 0, 0..1)), "one braced bay in each frame")
        standsWell(
            level,
            plain.braces(Triple(x1, 0, 0..1), Triple(x1, 1, 0..1), Triple(x2, 0, 0..1), Triple(x2, 1, 0..1)),
        )
    }

    @Test
    fun theOpenGroundFloorIsBracedWhereItIsFree() {
        val level = level("soft-storey")
        val plain = frame(level)
        val run = fails(level, plain, "the plain frame")
        assertTrue(run.firstBreak!!.partId.endsWith("-0"), "the open storey goes first: ${run.firstBreak}")
        assertEquals(
            EditRefusal.IN_AN_OPEN_AREA,
            checkBuildingPart(level, plain, BuildingPart.Brace("front", x1, 0, 0)),
            "the shop front stays open",
        )
        standsWell(level, plain.braces(Triple(x1, 1, 0..0), Triple(x2, 0, 0..0), Triple(x2, 1, 0..0)))
    }

    @Test
    fun aTankOnTheRoofNeedsBothStoreysBraced() {
        val level = level("heavy-top")
        val plain = frame(level)
        fails(level, plain, "the plain frame")
        fails(
            level,
            plain.braces(Triple(x1, 1, 0..0), Triple(x2, 1, 0..0)),
            "braces under the tank, ground storey only",
        )
        fails(level, plain.braces(Triple(x1, 1, 0..1), Triple(x2, 1, 0..1)), "braces under the tank only")
        val ground = plain.braces(Triple(x1, 0, 0..0), Triple(x1, 1, 0..0), Triple(x2, 0, 0..0), Triple(x2, 1, 0..0))
        assertTrue(simulateBuilding(level, ground).stars < 3, "bracing the ground storey alone is not calm")
        standsWell(
            level,
            plain.braces(Triple(x1, 0, 0..1), Triple(x1, 1, 0..1), Triple(x2, 0, 0..1), Triple(x2, 1, 0..1)),
        )
    }

    @Test
    fun aTallFirstStoreyIsWhereTheBracesGo() {
        val level = level("tall-first-storey")
        val plain = frame(level)
        fails(level, plain, "the plain frame")
        fails(level, plain.heavy(plain.columnsOf(0)), "heavy ground columns alone")
        fails(level, plain.braces(Triple(x1, 1, 1..1), Triple(x2, 1, 1..1)), "braces on the upper storey only")
        val braced = plain.braces(Triple(x1, 1, 0..0), Triple(x2, 0, 0..0), Triple(x2, 1, 0..0))
        standsWell(level, braced.heavy(plain.columnsOf(0)))
    }

    @Test
    fun theFirstWallTakesThePush() {
        val level = level("first-wall")
        val plain = frame(level)
        fails(level, plain, "the plain frame")
        fails(level, plain.walls(Triple(x1, 0, 1..1), Triple(x2, 1, 1..1)), "walls on the upper storey only")
        standsWell(level, plain.walls(Triple(x1, 0, 0..1), Triple(x2, 1, 0..1)))
    }

    @Test
    fun wallsMustReachTheGround() {
        val level = level("walls-to-the-ground")
        val plain = frame(level)
        fails(level, plain, "the plain frame")
        fails(
            level,
            plain.walls(Triple(x1, 0, 1..1), Triple(x1, 1, 1..1), Triple(x2, 0, 1..1), Triple(x2, 1, 1..1)),
            "walls above the shop fronts only",
        )
        standsWell(level, plain.walls(Triple(x1, 2, 0..1), Triple(x2, 2, 0..1)))
    }

    @Test
    fun wallsTakeThePushAndTheFrameCarriesTheTank() {
        val level = level("walls-and-frame")
        val plain = frame(level)
        val walls = plain.walls(Triple(x1, 0, 0..2), Triple(x1, 2, 0..2), Triple(x2, 0, 0..2), Triple(x2, 2, 0..2))
        val middle =
            plain.parts
                .filter {
                    (it is BuildingPart.Beam && it.line.axis == Axis.X && it.bay == 1) ||
                        (it is BuildingPart.Column && it.at.i in 1..2)
                }.map { it.id }
        fails(level, plain, "the plain frame")
        fails(level, walls, "walls at both ends and a light frame")
        fails(level, plain.heavy(middle), "a heavy frame and no wall")
        standsWell(level, walls.heavy(middle))
    }

    @Test
    fun windFromTwoSidesTeachesAWallForEachDirection() {
        val level = level("wind-from-two-sides")
        val plain = frame(level)
        val allColumns = plain.parts.filterIsInstance<BuildingPart.Column>().map { it.id }
        fails(level, plain, "the plain frame")
        fails(level, plain.heavy(allColumns), "heavy columns and no wall")
        val alongX = plain.heavy(allColumns).walls(Triple(x1, 0, 0..2), Triple(x2, 0, 0..2))
        fails(level, alongX, "walls along X only")
        val oneEach = plain.heavy(allColumns).walls(Triple(x1, 0, 0..2), Triple(lineA, 0, 0..2))
        fails(level, oneEach, "one wall each way")
        assertTrue(simulateBuilding(level, oneEach).twist.isNotEmpty(), "one wall each way is told it would twist")
        val lightBeside =
            plain.walls(Triple(x1, 0, 0..2), Triple(x2, 0, 0..2), Triple(lineA, 0, 0..2), Triple(lineB, 0, 0..2))
        fails(level, lightBeside, "walls each way with light columns beside them")
        val run = standsWell(level, lightBeside.heavy(plain.columnsOf(0)))
        assertEquals(emptyList(), run.twist, "walls on both sides of each direction do not twist")
    }

    @Test
    fun theCornerShopStandsOnWallsAtTheBackAndSidesAndIsToldItWouldTwist() {
        val level = level("corner-shop")
        val plain = frame(level)
        fails(level, plain, "the plain frame")
        val heavyB = plain.heavy(listOf("c-B-1-0", "c-B-2-0", "c-B-1-1", "c-B-2-1", "b-B-0-1", "b-B-0-2"))
        fails(level, heavyB, "a heavy line B and no wall")
        fails(level, heavyB.walls(Triple(lineA, 0, 0..1), Triple(lineC, 0, 0..1)), "walls at the sides only")
        assertEquals(
            EditRefusal.IN_AN_OPEN_AREA,
            checkBuildingPart(level, heavyB, wall(x1, 0, 0)),
            "the shop front stays open",
        )
        val answer =
            heavyB.walls(Triple(x2, 0, 0..1), Triple(x2, 1, 0..1), Triple(lineA, 0, 0..1), Triple(lineC, 0, 0..1))
        val run = standsWell(level, answer)
        assertTrue(
            run.twist.any { it.along == Axis.X && it.storey == 0 },
            "the back walls pull the stiffness off the middle",
        )
    }

    @Test
    fun fourStoreysNeedWallsBothWaysAndStrengthAtTheBottom() {
        val level = level("four-storeys")
        val plain = frame(level)
        val all = 0..3
        val alongX = plain.walls(Triple(x1, 1, all), Triple(x2, 0, all), Triple(x2, 1, all))
        val bothWays = alongX.walls(Triple(lineA, 0, all), Triple(lineC, 0, all))
        fails(level, plain, "the plain frame")
        fails(level, alongX, "walls along X only")
        fails(level, bothWays, "walls both ways on light columns")
        standsWell(level, bothWays.heavy(plain.columnsOf(0)))
        assertTrue(heaviestFrameCostOf(level) > level.budget, "the heaviest frame is out of reach")
    }

    @Test
    fun theTrainingBuildingFallsAsTheTutorialSaysAndStandsAfterItsFix() {
        val level = BuildingLevels.training
        assertNull(BuildingLevels.byId(level.id), "the training building is not on the map")
        val plain = frame(level)
        fails(level, plain, "the plain frame")
        fails(level, plain.heavy(listOf(beamId(x1, 0, 1))), "one heavy beam")
        assertEquals(
            RunOutcome.STANDS,
            simulateBuilding(level, plain.heavy(listOf(beamId(x1, 0, 1), beamId(x2, 0, 1)))).outcome,
        )
    }
}

/**
 * The campaign played by a small search: no single move from the plain frame wins a level, but the
 * move a level teaches, and buying the heaviest frame wins none.
 */
class BuildingSearchTest {
    /**
     * The levels whose lesson is one move, and what every winning move must be. Each of these is won
     * by the one thing its lesson names, and by nothing anywhere else.
     */
    private val oneMoveLessons: Map<String, (String) -> Boolean> =
        mapOf(
            // The line between the rooms carries both: a heavier part on line B.
            "two-rooms" to { name -> name.startsWith("heavier ") && "-B-" in name },
            // The open storey takes the movement: a brace in the ground storey, where it is free.
            "soft-storey" to { name -> name.startsWith("brace ") && name.endsWith("/0") },
            // A wall is far stiffer than the frame: a wall.
            "first-wall" to { name -> name.startsWith("wall ") },
            // A wall works when it reaches the ground: a wall in the ground storey.
            "walls-to-the-ground" to { name -> name.startsWith("wall ") && name.endsWith("/0") },
        )

    @Test
    fun noSingleMoveFromThePlainFrameWinsALevelExceptTheMoveItTeaches() {
        for (level in BuildingLevels.all) {
            val tries = BuildingSearch.oneMoveFrom(level)
            assertTrue(tries.size >= 4, "${level.id}: only ${tries.size} moves were tried")
            val wins =
                tries.filter { attempt ->
                    val run = simulateBuilding(level, attempt.build)
                    assertTrue(run.gaps.isEmpty(), "${level.id}, ${attempt.name}: ${run.gaps}")
                    run.outcome == RunOutcome.STANDS
                }
            val lesson = oneMoveLessons[level.id]
            if (lesson == null) {
                assertEquals(emptyList(), wins.map { it.name }, "${level.id}: one move wins it")
            } else {
                assertTrue(wins.isNotEmpty(), "${level.id}: the move it teaches wins it")
                for (win in wins) assertTrue(lesson(win.name), "${level.id}: ${win.name}")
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
