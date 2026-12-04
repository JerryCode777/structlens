package io.github.jerrycode777.structlens.core.game

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BuildingRunTest {
    private val x0 = FrameLine(Axis.X, 0)
    private val x1 = FrameLine(Axis.X, 1)

    private fun column(
        i: Int,
        j: Int,
        storey: Int = 0,
        type: PartType = PartType.LIGHT_COLUMN,
    ) = BuildingPart.Column("c$i$j$storey", PlanNode(i, j), storey, type)

    private fun beam(
        line: FrameLine,
        bay: Int = 0,
        level: Int = 1,
        type: PartType = PartType.LIGHT_BEAM,
    ) = BuildingPart.Beam("b${line.id}-$bay-$level", line, bay, level, type)

    private fun levelOn(
        grid: BuildingGrid,
        dead: Double = 1.0,
        people: Double = 0.0,
        wind: Double = 0.0,
        windAlong: List<Axis> = listOf(Axis.X),
        shake: Double = 0.0,
        shakeAlong: List<Axis> = listOf(Axis.X, Axis.Y),
    ) = BuildingLevel(
        id = "test-building",
        number = 13,
        grid = grid,
        foundations = grid.xs.indices.flatMap { i -> grid.ys.indices.map { j -> PlanNode(i, j) } },
        loads = (1..grid.levels).map { StoreyLoad(it, dead, people) },
        allowed = PartType.entries.toSet(),
        budget = 10_000,
        wind = wind,
        windAlong = windAlong,
        shake = shake,
        shakeAlong = shakeAlong,
        stars = StarRule(thriftyCost = 10_000, calmUse = 0.9),
    )

    /** A bay 4 along X by 2 along Y: its slab spans along Y, onto the beams of X0 and X1. */
    private val oneWayGrid = BuildingGrid(listOf(0, 4), listOf(0, 2), listOf(3))

    private fun oneWay(beams: PartType = PartType.HEAVY_BEAM) =
        BuildingBuild(
            listOf(
                column(0, 0),
                column(1, 0),
                column(0, 1),
                column(1, 1),
            ).map { it.copy(type = PartType.HEAVY_COLUMN) } +
                listOf(beam(x0, type = beams), beam(x1, type = beams)) +
                BuildingPart.Slab("s", PlanBay(0, 0), 1, SlabType.THIN_SLAB),
        )

    private val oneWayBuild = oneWay()

    /** The frame of X0 of [oneWayBuild] as an elevation level, carrying the half of the slab that X0 carries. */
    private fun elevationOf(
        building: BuildingLevel,
        wind: Double = 0.0,
    ): Pair<GameLevel, GameBuild> {
        val half = 2.0 / 2
        val level =
            GameLevel(
                id = "same-frame",
                number = 1,
                width = 4,
                height = 3,
                foundations = listOf(GridPoint(0, 0), GridPoint(4, 0)),
                floors =
                    listOf(
                        FloorLoad(
                            3,
                            0,
                            4,
                            (SlabType.THIN_SLAB.weightPerCell + building.loads[0].dead) * half,
                            building.loads[0].people * half,
                        ),
                    ),
                allowed = PartType.entries.toSet(),
                budget = 10_000,
                wind = wind,
                shake = building.shake,
                stars = StarRule(10_000, 0.9),
            )
        val build =
            GameBuild(
                listOf(
                    GamePart("c000", GridPoint(0, 0), GridPoint(0, 3), PartType.HEAVY_COLUMN),
                    GamePart("c100", GridPoint(4, 0), GridPoint(4, 3), PartType.HEAVY_COLUMN),
                    GamePart("bX0-0-1", GridPoint(0, 3), GridPoint(4, 3), PartType.HEAVY_BEAM),
                ),
            )
        return level to build
    }

    private fun assertNear(
        expected: Double,
        actual: Double,
        message: String,
        slack: Double = 1e-9,
    ) = assertTrue(abs(expected - actual) <= slack * maxOf(1.0, abs(expected)), "$message: $expected vs $actual")

    @Test
    fun theEdgesOfASlabCarryItsWeightByTheRuleOfItsSpan() {
        val square = BuildingGrid(listOf(0, 4), listOf(0, 4), listOf(3))
        val parts =
            listOf(
                beam(x0),
                beam(x1),
                beam(FrameLine(Axis.Y, 0)),
                beam(FrameLine(Axis.Y, 1)),
                BuildingPart.Slab("s", PlanBay(0, 0), 1, SlabType.THIN_SLAB),
            )
        // (6 + 4) × 16 = 160 in all, a quarter to each side of 4 cells: 10 for each cell of beam.
        val loads = beamLoadsOf(levelOn(square, dead = 4.0, people = 2.0), parts)
        for (beam in parts.filterIsInstance<BuildingPart.Beam>()) {
            assertNear(10.0, loads.getValue(beam.id).first, beam.id)
            assertNear(2.0, loads.getValue(beam.id).second, beam.id)
        }
        // 4 by 6: 240 in all; the 4-cell sides take a sixth each (10 a cell), the 6-cell sides a third (13.3 a cell).
        val oblong = BuildingGrid(listOf(0, 4), listOf(0, 6), listOf(3))
        val more = beamLoadsOf(levelOn(oblong, dead = 4.0), parts)
        assertNear(10.0, more.getValue("bX0-0-1").first, "front")
        assertNear(240.0 / 3 / 6, more.getValue("bY0-0-1").first, "side")
        val total =
            parts.filterIsInstance<BuildingPart.Beam>().sumOf {
                more.getValue(it.id).first *
                    oblong.bayLength(it.line, 0)
            }
        assertNear(240.0, total, "the beams carry the whole slab")
    }

    @Test
    fun aFrameOfTheBuildingIsSolvedExactlyAsTheSameFrameInAnElevationLevel() {
        val building = levelOn(oneWayGrid, dead = 4.0, people = 3.0, wind = 2.0, windAlong = listOf(Axis.X))
        val run = simulateBuilding(building, oneWayBuild)
        // The wind on the building meets a face 2 cells wide and is shared by two equal frames: 1 cell each.
        val (level, build) = elevationOf(building, wind = 2.0)
        val flat = simulate(level, build)
        assertEquals(flat.outcome, run.outcome)
        assertEquals(flat.steps.map { it.phase to it.phaseStep }, run.steps.map { it.phase to it.phaseStep })
        for ((step, same) in run.steps.zip(flat.steps)) {
            for ((id, use) in same.use) assertNear(use, step.use.getValue(id), "use of $id at step ${step.index}")
            val top = step.shifts.single { it.at == GridNode(0, 0, 1) }
            val flatTop = same.shifts.single { it.at == GridPoint(0, 3) }
            assertNear(flatTop.dx, top.dx, "sway at step ${step.index}")
            assertNear(flatTop.dy, top.dz, "drop at step ${step.index}")
        }
        assertTrue(run.steps.any { it.phase == RunPhase.WIND && it.direction == Axis.X })
    }

    @Test
    fun theShakingOfABuildingPushesEachFloorAsTheElevationLevelDoesInAll() {
        val building = levelOn(oneWayGrid, dead = 4.0, people = 3.0, shake = 0.3, shakeAlong = listOf(Axis.X))
        val run = simulateBuilding(building, oneWayBuild)
        val (level, build) = elevationOf(building)
        val flat = simulate(level, build)
        assertEquals(flat.steps.size, run.steps.size)
        // The same push in all, but the building puts it where the floor meets its first column and
        // the elevation level where the weight is, so the beam is squeezed differently: close, not equal.
        for ((step, same) in run.steps.zip(flat.steps)) {
            for (id in listOf("c000", "c100")) {
                assertNear(
                    same.use.getValue(id),
                    step.use.getValue(id),
                    "use of $id at step ${step.index}",
                    slack = 0.01,
                )
            }
            val sway = step.shifts.single { it.at == GridNode(0, 0, 1) }.dx
            assertNear(
                same.shifts.single { it.at == GridPoint(0, 3) }.dx,
                sway,
                "sway at step ${step.index}",
                slack = 0.01,
            )
        }
    }

    @Test
    fun sidewaysLoadsComeOneAtATimeEachDirectionInTurnAfterTheWeights() {
        val building = levelOn(oneWayGrid, people = 2.0, wind = 1.0, windAlong = listOf(Axis.X, Axis.Y), shake = 0.1)
        val run = simulateBuilding(building, oneWayBuild)
        assertEquals(RunOutcome.STANDS, run.outcome)
        val order = run.steps.map { it.phase to it.direction }.distinct()
        assertEquals(
            listOf(
                RunPhase.DEAD to null,
                RunPhase.LIVE to null,
                RunPhase.WIND to Axis.X,
                RunPhase.WIND to Axis.Y,
                RunPhase.QUAKE to Axis.X,
                RunPhase.QUAKE to Axis.Y,
            ),
            order,
        )
        for (step in run.steps) {
            assertTrue(step.wind == 0.0 || step.shake == 0.0, "never wind and shaking together, step ${step.index}")
        }
    }

    @Test
    fun aPushAlongXMovesOnlyTheFramesAlongX() {
        val building = levelOn(oneWayGrid, people = 2.0, wind = 1.0, windAlong = listOf(Axis.X))
        val run = simulateBuilding(building, oneWayBuild)
        val rest =
            run.steps
                .last { it.phase == RunPhase.LIVE }
                .shifts
                .associate { it.at to it.dy }
        for (step in run.steps.filter { it.phase == RunPhase.WIND }) {
            for (shift in step.shifts) assertNear(rest.getValue(shift.at), shift.dy, "dy of ${shift.at}")
            assertTrue(step.shifts.any { abs(it.dx) > 1e-6 }, "the X frames sway")
        }
    }

    @Test
    fun aFloorMovesAsOnePieceAndTheStifferFrameTakesMoreOfThePush() {
        val bare = levelOn(oneWayGrid, wind = 3.0)
        val walled = BuildingBuild(oneWayBuild.parts + BuildingPart.Wall("w", x1, 0, 0))
        val run = simulateBuilding(bare, walled)
        val windy = run.steps.last { it.phase == RunPhase.WIND }
        val still = run.steps.last { it.phase == RunPhase.DEAD }

        // How far the floor moved under the wind, from where its own weight left it: each frame bulges
        // a little under its weight on its own, and only the sideways push moves the floor as one piece.
        fun pushed(node: GridNode) = windy.shifts.single { it.at == node }.dx - still.shifts.single { it.at == node }.dx
        assertNear(pushed(GridNode(0, 0, 1)), pushed(GridNode(0, 1, 1)), "both frames move the same at the floor", 1e-9)
        val aloneRun = simulateBuilding(bare, oneWayBuild)
        val alone = aloneRun.steps.last { it.phase == RunPhase.WIND }
        val aloneStill = aloneRun.steps.last { it.phase == RunPhase.DEAD }
        val bareSway =
            alone.shifts.single { it.at == GridNode(0, 0, 1) }.dx -
                aloneStill.shifts.single { it.at == GridNode(0, 0, 1) }.dx
        assertTrue(
            pushed(GridNode(0, 0, 1)) < bareSway / 2,
            "the wall on X1 takes most of the push, so the floor moves far less: ${pushed(
                GridNode(0, 0, 1),
            )} vs $bareSway",
        )
        // With equal frames each takes half, so the columns of both lines work the same.
        assertNear(alone.use.getValue("c000"), alone.use.getValue("c010"), "equal frames share equally")
    }

    @Test
    fun aColumnUnderTwoFramesCarriesTheWeightOfBoth() {
        // A square bay sends a quarter of its slab to each side, so each column carries from both frames.
        val square = BuildingGrid(listOf(0, 4), listOf(0, 4), listOf(3))
        val allBeams =
            BuildingBuild(
                listOf(column(0, 0), column(1, 0), column(0, 1), column(1, 1), beam(x0), beam(x1)) +
                    listOf(beam(FrameLine(Axis.Y, 0)), beam(FrameLine(Axis.Y, 1))) +
                    BuildingPart.Slab("s", PlanBay(0, 0), 1, SlabType.THIN_SLAB),
            )
        val dead = simulateBuilding(levelOn(square, dead = 4.0), allBeams).steps.first()
        // Each corner column: half of two beams of 40, so 40 down it, and a drop of 40 × 3 / 4000.
        val drop = dead.shifts.single { it.at == GridNode(0, 0, 1) }.dz
        assertNear(
            -40.0 * 3 / PartType.LIGHT_COLUMN.axialStiffness,
            drop,
            "the column shortens under both frames' weight",
            1e-6,
        )
        val uses = listOf("c000", "c100", "c010", "c110").map { dead.use.getValue(it) }
        for (use in uses) assertNear(uses.first(), use, "a square building is the same at every corner")
    }

    @Test
    fun whenABeamUnderASlabBreaksTheFloorFalls() {
        val heavy = levelOn(oneWayGrid, dead = 30.0)
        val run = simulateBuilding(heavy, oneWay(beams = PartType.LIGHT_BEAM))
        assertEquals(RunOutcome.COLLAPSES, run.outcome)
        assertEquals(CollapseKind.FLOOR_FELL, run.collapse)
        assertTrue(run.firstBreak!!.partId.startsWith("bX"), "a beam broke first: ${run.firstBreak}")
        val hardest = oneWay(beams = PartType.LIGHT_BEAM).parts.single { it.id == run.hardestPartId }
        assertEquals(hardest.linesIn(oneWayGrid), run.hardestLines)
    }

    @Test
    fun aBuildingWhoseStiffPartsAreAllOnOneSideIsToldItWouldTwistAndAnEvenOneIsNot() {
        val grid = BuildingGrid(listOf(0, 4), listOf(0, 3, 6), listOf(3))
        val x2 = FrameLine(Axis.X, 2)
        val frame =
            (0..1).flatMap { i -> (0..2).map { j -> column(i, j) } } +
                listOf(beam(x0), beam(x1), beam(x2)) +
                (0..1).map { BuildingPart.Slab("s$it", PlanBay(0, it), 1, SlabType.THIN_SLAB) }
        // Each bay is 4 by 3, so its slab spans both ways and needs the side beams on Y0 and Y1 too.
        val sides = (0..1).flatMap { i -> (0..1).map { bay -> beam(FrameLine(Axis.Y, i), bay) } }
        val level = levelOn(grid, shake = 0.1, shakeAlong = listOf(Axis.X))
        val even = simulateBuilding(level, BuildingBuild(frame + sides))
        assertEquals(emptyList(), even.twist)
        val lopsided = simulateBuilding(level, BuildingBuild(frame + sides + BuildingPart.Wall("w", x0, 0, 0)))
        val note = lopsided.twist.single()
        assertEquals(0 to Axis.X, note.storey to note.along)
        assertTrue(
            note.share > TWIST_WARNING_SHARE,
            "the wall on the front pulls the stiffness off the middle: ${note.share}",
        )
        assertEquals(even.outcome, lopsided.outcome, "the warning never changes how the test ends")
    }

    @Test
    fun lab() {
        val runs =
            mapOf(
                "order" to
                    simulateBuilding(
                        levelOn(oneWayGrid, people = 2.0, wind = 1.0, windAlong = listOf(Axis.X, Axis.Y), shake = 0.1),
                        oneWayBuild,
                    ),
                "wall" to
                    simulateBuilding(
                        levelOn(oneWayGrid, wind = 3.0),
                        BuildingBuild(oneWayBuild.parts + BuildingPart.Wall("w", x1, 0, 0)),
                    ),
                "same" to
                    simulateBuilding(
                        levelOn(oneWayGrid, dead = 4.0, people = 3.0, wind = 2.0, windAlong = listOf(Axis.X)),
                        oneWayBuild,
                    ),
                "heavy" to simulateBuilding(levelOn(oneWayGrid, dead = 40.0), oneWayBuild),
            )
        for ((name, run) in runs) {
            println("LAB $name ${run.outcome} ${run.collapse} breaks=${run.breaks} gaps=${run.gaps}")
            for (step in run.steps) {
                println(
                    "LAB   ${step.index} ${step.phase} ${step.direction} ${step.phaseStep} use=${step.use.mapValues {
                        (it.value * 100)
                            .toInt()
                    }} sway=${step.shifts.maxOf {
                        maxOf(
                            abs(it.dx),
                            abs(it.dy),
                            abs(it.dz),
                        )
                    }}",
                )
            }
        }
    }

    @Test
    fun aTestIsTheSameEveryTime() {
        val level = levelOn(oneWayGrid, people = 2.0, wind = 1.0, shake = 0.2)
        assertEquals(simulateBuilding(level, oneWayBuild), simulateBuilding(level, oneWayBuild))
    }
}
