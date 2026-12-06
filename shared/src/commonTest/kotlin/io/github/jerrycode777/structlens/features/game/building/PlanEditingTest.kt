package io.github.jerrycode777.structlens.features.game.building

import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingEdit
import io.github.jerrycode777.structlens.core.game.BuildingGrid
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.EditRefusal
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.PlanBay
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.SlabType
import io.github.jerrycode777.structlens.core.game.StarRule
import io.github.jerrycode777.structlens.core.game.buildingGapsOf
import io.github.jerrycode777.structlens.core.game.costIn
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlanEditingTest {
    // Three lines across (0, 3, 6), two deep (0, 3), two storeys; foundations only along the front.
    private val grid = BuildingGrid(xs = listOf(0, 3, 6), ys = listOf(0, 3), storeys = listOf(3, 3))
    private val level =
        BuildingLevel(
            id = "plan-test",
            number = 0,
            grid = grid,
            foundations = grid.xs.indices.flatMap { i -> grid.ys.indices.map { j -> PlanNode(i, j) } },
            allowed = setOf(PartType.LIGHT_COLUMN, PartType.LIGHT_BEAM, PartType.WALL),
            budget = 2_000,
            stars = StarRule(thriftyCost = 1_000, calmUse = 0.6),
        )
    private val beam = BuildingTool.Beam(PartType.LIGHT_BEAM)

    private fun columns(storey: Int = 0) =
        grid.xs.indices.flatMap { i ->
            grid.ys.indices.map { j ->
                BuildingPart.Column(columnId(PlanNode(i, j), storey), PlanNode(i, j), storey, PartType.LIGHT_COLUMN)
            }
        }

    @Test
    fun aTapMeansTheNodeTheEdgeOrTheBayNearestToItForThePartInHand() {
        val column = BuildingTool.Column(PartType.LIGHT_COLUMN)
        assertEquals(PlanTarget.Node(PlanNode(1, 0)), grid.targetAt(3.2f, 0.3f, column))
        assertNull(grid.targetAt(1.5f, 1.5f, column), "The middle of a bay is no crossing")
        assertEquals(PlanTarget.Edge(FrameLine(Axis.X, 1), 0), grid.targetAt(1.5f, 2.8f, BuildingTool.Wall))
        assertEquals(PlanTarget.Edge(FrameLine(Axis.Y, 2), 0), grid.targetAt(5.9f, 1.4f, BuildingTool.Wall))
        assertEquals(PlanTarget.Bay(PlanBay(1, 0)), grid.targetAt(4.5f, 1.5f, BuildingTool.Slab(SlabType.THIN_SLAB)))
        assertNull(grid.targetAt(7.5f, 1.5f, BuildingTool.Slab(SlabType.THIN_SLAB)), "Outside the grid there is no bay")
    }

    @Test
    fun aPartsIdSaysWhereItIsSoEveryViewNamesItTheSame() {
        val wall = partFor(BuildingTool.Wall, PlanTarget.Edge(FrameLine(Axis.Y, 1), 0), storey = 1)
        assertEquals("w-Y1-0-1", wall?.id)
        val slab = partFor(BuildingTool.Slab(SlabType.THICK_SLAB), PlanTarget.Bay(PlanBay(1, 0)), storey = 0)
        // The slab over the ground storey lies at level 1.
        assertEquals(BuildingPart.Slab("s-1-0-1", PlanBay(1, 0), 1, SlabType.THICK_SLAB), slab)
        assertNull(partFor(BuildingTool.Wall, PlanTarget.Node(PlanNode(0, 0)), 0), "A wall is not built on a crossing")
    }

    @Test
    fun aDragAlongALineGivesABeamForEachBayAndNoneAcross() {
        val beams = beamsBetween(PlanNode(2, 0), PlanNode(0, 0), level = 1, type = PartType.LIGHT_BEAM)
        assertEquals(listOf("b-X0-0-1", "b-X0-1-1"), beams.map { it.id })
        assertEquals(
            listOf("b-Y1-0-1"),
            beamsBetween(PlanNode(1, 0), PlanNode(1, 1), 1, PartType.LIGHT_BEAM).map { it.id },
        )
        assertTrue(
            beamsBetween(PlanNode(0, 0), PlanNode(1, 1), 1, PartType.LIGHT_BEAM).isEmpty(),
            "Two nodes on no common line",
        )
    }

    @Test
    fun severalEditsAreMadeAllOrNone() {
        val build = BuildingBuild(columns())
        val twoBeams = beamsBetween(PlanNode(0, 0), PlanNode(2, 0), 1, PartType.LIGHT_BEAM).map { BuildingEdit.Add(it) }
        val (after, why) = applyAll(level, build, twoBeams)
        assertNull(why)
        assertEquals(2, assertNotNull(after).parts.size - build.parts.size)
        // The second beam is already there: the first is not added on its own either.
        val again = applyAll(level, after, twoBeams)
        assertNull(again.first)
        assertEquals(EditRefusal.OVERLAPS_ANOTHER, again.second)
    }

    @Test
    fun theEndsLitAfterAFirstTapLieOnTheTwoLinesThroughItAndCanBeBuilt() {
        val build = BuildingBuild(columns())
        val ends = beamEndsFrom(level, build, PlanNode(0, 0), storey = 0, type = PartType.LIGHT_BEAM)
        assertEquals(setOf(PlanNode(1, 0), PlanNode(2, 0), PlanNode(0, 1)), ends.toSet())
        // With the first bay already built, a beam along it cannot be built again, nor one through it.
        val withFirst =
            build.copy(
                parts =
                    build.parts + beamsBetween(PlanNode(0, 0), PlanNode(1, 0), 1, PartType.LIGHT_BEAM),
            )
        assertEquals(
            setOf(PlanNode(0, 1)),
            beamEndsFrom(level, withFirst, PlanNode(0, 0), 0, PartType.LIGHT_BEAM).toSet(),
        )
    }

    @Test
    fun thePlacesLitForAToolAreTheOnesCoreLetsItBuild() {
        val all = placesFor(level, BuildingBuild(), BuildingTool.Column(PartType.LIGHT_COLUMN), storey = 0)
        assertEquals(6, all.size)
        val oneTaken = placesFor(level, BuildingBuild(columns().take(1)), BuildingTool.Column(PartType.LIGHT_COLUMN), 0)
        assertEquals(5, oneTaken.size)
        // A wall can go on each of the seven sides of the two bays.
        assertEquals(7, placesFor(level, BuildingBuild(), BuildingTool.Wall, 0).size)
        assertTrue(placesFor(level, BuildingBuild(), beam, 0).isEmpty(), "Beams light their ends, not places")
    }

    @Test
    fun theRightPartIsFoundAtATapAndOnlyOnItsStorey() {
        val parts =
            columns() +
                BuildingPart.Slab(slabId(PlanBay(0, 0), 1), PlanBay(0, 0), 1, SlabType.THIN_SLAB) +
                beamsBetween(PlanNode(0, 0), PlanNode(1, 0), 1, PartType.LIGHT_BEAM)
        assertEquals("c-1-1-0", partAt(parts, PlanTarget.Node(PlanNode(1, 1)), 0)?.id)
        assertEquals("s-0-0-1", partAt(parts, PlanTarget.Bay(PlanBay(0, 0)), 0)?.id)
        assertEquals("b-X0-0-1", partAt(parts, PlanTarget.Edge(FrameLine(Axis.X, 0), 0), 0)?.id)
        assertNull(
            partAt(parts, PlanTarget.Node(PlanNode(1, 1)), 1),
            "The ground storey's column is not on the first storey",
        )
    }

    @Test
    fun aBuildMadeOnlyThroughThePlanHasNoGapsOnceItsFloorIsLaid() {
        // Every column, every beam of the first floor and both slabs, all built the way the plan builds them.
        var build = BuildingBuild()
        val edits =
            columns().map { BuildingEdit.Add(it) } +
                listOf(
                    PlanNode(0, 0) to PlanNode(2, 0),
                    PlanNode(0, 1) to PlanNode(2, 1),
                    PlanNode(0, 0) to PlanNode(0, 1),
                    PlanNode(1, 0) to PlanNode(1, 1),
                    PlanNode(2, 0) to PlanNode(2, 1),
                ).flatMap { (a, b) -> beamsBetween(a, b, 1, PartType.LIGHT_BEAM).map { BuildingEdit.Add(it) } } +
                listOf(PlanBay(0, 0), PlanBay(1, 0)).mapNotNull { bay ->
                    partFor(BuildingTool.Slab(SlabType.THIN_SLAB), PlanTarget.Bay(bay), 0)?.let { BuildingEdit.Add(it) }
                }
        build = assertNotNull(applyAll(level, build, edits).first)
        assertEquals(emptyList(), buildingGapsOf(level, build))
    }

    @Test
    fun whatTheCoinsDoNotReachIsCountedAndASwapCountsOnlyTheDifference() {
        val placed = BuildingBuild(columns())
        val light = placed.parts.first()
        val heavy = (light as BuildingPart.Column).copy(type = PartType.HEAVY_COLUMN)
        val swap = listOf(BuildingEdit.Remove(light.id), BuildingEdit.Add(heavy))
        val after = BuildingBuild(placed.parts - light + heavy).costIn(grid)
        assertTrue(after > placed.costIn(grid), "A heavy column costs more than a light one")
        // With coins to spare, nothing is short.
        val heavier = level.copy(allowed = level.allowed + PartType.HEAVY_COLUMN)
        assertEquals(0, coinCheck(heavier.copy(budget = after), placed, swap).short)
        // With exactly what is built now, the swap costs the difference only, and nothing is left.
        val tight = heavier.copy(budget = placed.costIn(grid))
        assertEquals(CoinCheck(price = after - placed.costIn(grid), left = 0), coinCheck(tight, placed, swap))
        assertEquals(after - tight.budget, coinCheck(tight, placed, swap).short)
        assertEquals(EditRefusal.OVER_BUDGET, applyAll(tight, placed, swap).second)
    }

    /** "Floors on floors" built through the plan as a player would: every column, every beam dragged, the slabs of [slabLevels]. */
    private fun floorsOnFloors(
        heavyColumnStoreys: Set<Int>,
        slabLevels: List<Int>,
    ): Pair<BuildingLevel, BuildingBuild> {
        val level = assertNotNull(BuildingLevels.byId("two-storeys"))
        val g = level.grid
        val columns =
            g.storeys.indices.flatMap { storey ->
                val type = if (storey in heavyColumnStoreys) PartType.HEAVY_COLUMN else PartType.LIGHT_COLUMN
                g.xs.indices.flatMap { i ->
                    g.ys.indices.map { j ->
                        partFor(BuildingTool.Column(type), PlanTarget.Node(PlanNode(i, j)), storey)!!
                    }
                }
            }
        val corners = listOf(PlanNode(0, 0), PlanNode(1, 0), PlanNode(1, 1), PlanNode(0, 1), PlanNode(0, 0))
        val beams =
            g.storeys.indices.flatMap { storey ->
                corners.zipWithNext().flatMap { (a, b) -> beamsBetween(a, b, ceilingOf(storey), PartType.LIGHT_BEAM) }
            }
        val slabs =
            slabLevels.map {
                partFor(BuildingTool.Slab(SlabType.THIN_SLAB), PlanTarget.Bay(PlanBay(0, 0)), it - 1)!!
            }
        val (build, refusal) = applyAll(level, BuildingBuild(), (columns + beams + slabs).map { BuildingEdit.Add(it) })
        return level to assertNotNull(build, "refused: $refusal")
    }

    @Test
    fun aSlabTheCoinsDoNotReachOnFloorsOnFloorsSaysItsPriceAndTheCoinsLeftAsTheCounterDoes() {
        // As the owner saw it: 1224 coins of 1250 spent, every frame up, the first floor still without its slab.
        val (level, build) = floorsOnFloors(heavyColumnStoreys = setOf(0, 1), slabLevels = listOf(2, 3))
        assertEquals(1_224, build.costIn(level.grid))
        val slab = partFor(BuildingTool.Slab(SlabType.THIN_SLAB), PlanTarget.Bay(PlanBay(0, 0)), 0)!!
        val edits = listOf(BuildingEdit.Add(slab))
        assertEquals(EditRefusal.OVER_BUDGET, applyAll(level, build, edits).second)
        // The 4 by 4 slab is 16 cells at 3 coins: 48. 26 are left, so it is 22 short.
        val check = coinCheck(level, build, edits)
        assertEquals(CoinCheck(price = 48, left = 26), check)
        assertEquals(22, check.short)
        assertEquals(
            level.budget - build.costIn(level.grid),
            check.left,
            "The coins left are the ones the counter shows",
        )
    }

    @Test
    fun floorsOnFloorsCanBeWonThroughThePlanWithinItsBudget() {
        // The lesson's answer: the plain frame with heavy columns in the ground storey, every floor laid.
        val (level, build) = floorsOnFloors(heavyColumnStoreys = setOf(0), slabLevels = listOf(1, 2, 3))
        assertEquals(emptyList(), buildingGapsOf(level, build))
        assertTrue(build.costIn(level.grid) <= level.stars.thriftyCost, "cost ${build.costIn(level.grid)}")
        assertEquals(RunOutcome.STANDS, simulateBuilding(level, build).outcome)
    }
}
