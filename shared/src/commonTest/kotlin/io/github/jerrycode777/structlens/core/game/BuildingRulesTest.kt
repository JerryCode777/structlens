package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BuildingRulesTest {
    // Two bays along X (3 and 3 cells), one along Y (3 cells), two storeys of 3.
    private val grid = BuildingGrid(xs = listOf(0, 3, 6), ys = listOf(0, 3), storeys = listOf(3, 3))
    private val x0 = FrameLine(Axis.X, 0)
    private val x1 = FrameLine(Axis.X, 1)
    private val y0 = FrameLine(Axis.Y, 0)
    private val y1 = FrameLine(Axis.Y, 1)
    private val level =
        BuildingLevel(
            id = "test-building",
            number = 13,
            grid = grid,
            foundations = grid.xs.indices.flatMap { i -> grid.ys.indices.map { j -> PlanNode(i, j) } },
            loads = listOf(StoreyLoad(level = 1, dead = 4.0, people = 2.0)),
            keepOpen = listOf(OpenBay(x0, 0, 0)),
            allowed = setOf(PartType.LIGHT_COLUMN, PartType.LIGHT_BEAM, PartType.WALL, PartType.BRACE),
            budget = 2_000,
            stars = StarRule(thriftyCost = 1_000, calmUse = 0.6),
        )

    private fun column(
        i: Int,
        j: Int,
        storey: Int = 0,
    ) = BuildingPart.Column("c$i$j$storey", PlanNode(i, j), storey, PartType.LIGHT_COLUMN)

    private fun beam(
        line: FrameLine,
        bay: Int,
        level: Int = 1,
    ) = BuildingPart.Beam("b${line.id}-$bay-$level", line, bay, level, PartType.LIGHT_BEAM)

    private fun slab(i: Int) = BuildingPart.Slab("s$i", PlanBay(i, 0), 1, SlabType.THIN_SLAB)

    /** Six columns on the ground storey, every beam of the first floor, and both slabs: nothing missing. */
    private val complete =
        BuildingBuild(
            grid.xs.indices.flatMap { i -> grid.ys.indices.map { j -> column(i, j) } } +
                listOf(beam(x0, 0), beam(x0, 1), beam(x1, 0), beam(x1, 1)) +
                grid.xs.indices.map { beam(FrameLine(Axis.Y, it), 0) } +
                listOf(slab(0), slab(1)),
        )

    @Test
    fun aSlabSpansTheShortWayOfALongBayAndBothWaysOfANearSquareOne() {
        assertEquals(SlabSpan.ALONG_X, slabSpanOf(alongX = 3, alongY = 6))
        assertEquals(SlabSpan.ALONG_Y, slabSpanOf(alongX = 6, alongY = 3))
        assertEquals(SlabSpan.BOTH_WAYS, slabSpanOf(alongX = 4, alongY = 5))
        assertEquals(SlabSpan.BOTH_WAYS, slabSpanOf(alongX = 3, alongY = 3))
    }

    @Test
    fun theEdgesOfABayShareItsSlabByThe45DegreeLinesAndAddUpToTheWholeBay() {
        val square = BuildingGrid(listOf(0, 3), listOf(0, 3), listOf(3)).edgeSharesOf(PlanBay(0, 0))
        assertEquals(listOf(0.25, 0.25, 0.25, 0.25), listOf(square.front, square.back, square.left, square.right))
        // 4 along X by 6 along Y: the front and back sides are short and take triangles of 4 × 2 / 2 = 4 of 24.
        val oblong = BuildingGrid(listOf(0, 4), listOf(0, 6), listOf(3)).edgeSharesOf(PlanBay(0, 0))
        assertTrue(near(oblong.front, 1.0 / 6) && near(oblong.back, 1.0 / 6))
        assertTrue(near(oblong.left, 1.0 / 3) && near(oblong.right, 1.0 / 3))
        val oneWay = BuildingGrid(listOf(0, 2), listOf(0, 5), listOf(3)).edgeSharesOf(PlanBay(0, 0))
        assertEquals(listOf(0.0, 0.0, 0.5, 0.5), listOf(oneWay.front, oneWay.back, oneWay.left, oneWay.right))
    }

    @Test
    fun aCompleteBuildHasNoGapsAndTheStubNeverSaysItStands() {
        assertEquals(emptyList(), buildingGapsOf(level, complete))
        val run = simulateBuilding(level, complete)
        assertEquals(RunOutcome.NOT_READY, run.outcome)
        assertTrue(run.steps.isEmpty())
    }

    @Test
    fun eachMissingSupportIsAGapNamingThePart() {
        fun kinds(build: BuildingBuild) = buildingGapsOf(level, build).map { it.kind to it.partId }

        val upper = column(0, 0, storey = 1).copy(at = PlanNode(0, 0))
        val withoutC10 = BuildingBuild(complete.parts.filterNot { it.id == "c100" })
        assertTrue(
            (BuildingGapKind.BEAM_HANGS to "bX0-0-1") in kinds(withoutC10),
            "a beam with no column under an end",
        )
        assertTrue(
            (BuildingGapKind.COLUMN_HANGS to upper.id) in
                kinds(BuildingBuild(complete.parts.filterNot { it.id == "c000" } + upper)),
        )
        val withoutFrontBeam = BuildingBuild(complete.parts.filterNot { it.id == "bX0-0-1" })
        val hanging = buildingGapsOf(level, withoutFrontBeam).single()
        assertEquals(BuildingGapKind.SLAB_HANGS, hanging.kind)
        assertEquals("s0" to x0, hanging.partId to hanging.edge)
        val missing = buildingGapsOf(level, BuildingBuild(complete.parts.filterNot { it.id == "s1" })).single()
        assertEquals(
            Triple(BuildingGapKind.FLOOR_MISSING, PlanBay(1, 0), 1),
            Triple(missing.kind, missing.bay, missing.level),
        )
        val wall = BuildingPart.Wall("w", x1, 1, storey = 1)
        assertTrue((BuildingGapKind.BAY_NOT_FRAMED to "w") in kinds(BuildingBuild(complete.parts + wall)))
    }

    @Test
    fun aPartThatBreaksARuleIsRefusedWithTheRefusalsOfTheElevationLevels() {
        fun refusal(part: BuildingPart) = checkBuildingPart(level, complete, part)

        assertEquals(EditRefusal.OUTSIDE_THE_GRID, refusal(beam(FrameLine(Axis.X, 2), 0)))
        assertEquals(EditRefusal.OUTSIDE_THE_GRID, refusal(column(0, 0, storey = 2)))
        assertEquals(EditRefusal.TYPE_NOT_ALLOWED, refusal(column(0, 0, 1).copy(type = PartType.HEAVY_COLUMN)))
        assertEquals(EditRefusal.WRONG_SHAPE, refusal(column(0, 0, 1).copy(type = PartType.LIGHT_BEAM)))
        assertEquals(EditRefusal.OVERLAPS_ANOTHER, refusal(column(1, 1).copy(id = "again")))
        assertEquals(EditRefusal.IN_AN_OPEN_AREA, refusal(BuildingPart.Brace("br", x0, 0, 0)))
        assertEquals(EditRefusal.ID_TAKEN, refusal(column(0, 0, 1).copy(id = "c000")))
        assertNull(refusal(BuildingPart.Wall("w", x1, 0, 0)))
        val withWall = BuildingBuild(complete.parts + BuildingPart.Wall("w", x1, 0, 0))
        assertEquals(
            EditRefusal.OVERLAPS_ANOTHER,
            checkBuildingPart(level, withWall, BuildingPart.Brace("br", x1, 0, 0)),
            "one wall or one brace to a bay",
        )
        val tall = level.copy(grid = grid.copy(storeys = listOf(5, 3)))
        assertEquals(EditRefusal.TOO_LONG, checkBuildingPart(tall, BuildingBuild(), column(0, 0)))
        val noFoundation = level.copy(foundations = listOf(PlanNode(0, 0)))
        assertEquals(EditRefusal.NO_FOUNDATION, checkBuildingPart(noFoundation, BuildingBuild(), column(1, 0)))
        val tight = level.copy(budget = complete.costIn(grid))
        assertEquals(EditRefusal.OVER_BUDGET, checkBuildingPart(tight, complete, column(0, 0, 1)))
    }

    @Test
    fun anEditIsCheckedAndAppliedAsInTheElevationLevels() {
        val given = level.copy(given = listOf(column(0, 0)))
        assertEquals(
            EditRefusal.GIVEN_BY_THE_LEVEL,
            checkBuildingEdit(given, BuildingBuild(), BuildingEdit.Remove("c000")),
        )
        assertEquals(EditRefusal.NOT_FOUND, checkBuildingEdit(level, BuildingBuild(), BuildingEdit.Remove("none")))
        val added = BuildingBuild().applying(BuildingEdit.Add(column(1, 0)))
        assertEquals(listOf("c100"), added.parts.map { it.id })
        assertEquals(emptyList(), added.applying(BuildingEdit.Remove("c100")).parts)
    }

    @Test
    fun costsFollowTheSizeOfEachPartInTheGrid() {
        assertEquals(10 * 3, column(0, 0).costIn(grid))
        assertEquals(10 * 3, beam(x0, 0).costIn(grid))
        assertEquals(7 * 3 * 3, BuildingPart.Wall("w", x0, 0, 0).costIn(grid))
        assertEquals(26, BuildingPart.Brace("br", x0, 0, 0).costIn(grid), "6 × √18 = 25.46, rounded up")
        assertEquals(3 * 9, slab(0).costIn(grid))
    }

    @Test
    fun everyViewFindsAPartByTheSameNodesAndLines() {
        val c = column(1, 1)
        assertEquals(listOf(x1, y1), c.linesIn(grid))
        assertEquals(listOf(GridNode(1, 1, 0), GridNode(1, 1, 1)), c.nodesIn(grid))
        assertEquals(listOf(GridNode(1, 0, 1), GridNode(2, 0, 1)), beam(x0, 1).nodesIn(grid))
        assertEquals(
            listOf(GridNode(0, 1, 1), GridNode(0, 0, 2)),
            BuildingPart.Brace("br", y0, 0, 1, rising = false).nodesIn(grid),
        )
        assertEquals(
            listOf(GridNode(0, 0, 1), GridNode(1, 0, 1), GridNode(1, 1, 1), GridNode(0, 1, 1)),
            slab(0).nodesIn(grid),
        )
        assertEquals(listOf(x0, x1, y0, y1), slab(0).linesIn(grid), "a square bay is carried on all four sides")
        assertEquals(Point3(6.0, 3.0, 6.0), grid.positionOf(GridNode(2, 1, 2)))
        val onY1 =
            complete.parts
                .partsOn(y1, grid)
                .map { it.id }
                .toSet()
        assertEquals(setOf("c100", "c110", "bY1-0-1", "s0", "s1"), onY1)
        assertEquals(setOf(BuildingView.ELEVATION), BuildingPart.Brace("br", y0, 0, 1).editableIn)
        assertEquals(setOf(BuildingView.PLAN), slab(0).editableIn)
        assertEquals(setOf(BuildingView.PLAN, BuildingView.ELEVATION), c.editableIn)
    }

    @Test
    fun theGridKnowsItsLinesAndRefusesAShapeBeyondItsLimits() {
        assertEquals(listOf("X0", "X1", "Y0", "Y1", "Y2"), grid.lines.map { it.id })
        assertTrue(grid.isWellFormed)
        assertTrue(!grid.copy(xs = listOf(1, 3)).isWellFormed, "lines start at 0")
        assertTrue(!grid.copy(xs = listOf(0, 3, 3)).isWellFormed, "lines grow")
        assertTrue(!grid.copy(storeys = listOf(3, 3, 3, 3, 3)).isWellFormed, "at most four storeys")
        assertEquals(listOf(PlanBay(0, 0), PlanBay(1, 0)), grid.allBays())
    }

    @Test
    fun aBuildSurvivesBeingStoredWithEveryKindOfPart() {
        val build =
            BuildingBuild(
                complete.parts + BuildingPart.Wall("w", x1, 0, 0) + BuildingPart.Brace("br", y0, 0, 1, rising = false),
            )
        val json = Json.encodeToString(BuildingBuild.serializer(), build)
        assertEquals(build, Json.decodeFromString(BuildingBuild.serializer(), json))
        assertTrue("\"part\":\"brace\"" in json)
    }

    @Test
    fun theTwistNoteSaysTheGameDoesNotSimulateTwisting() {
        val note = TwistNote(storey = 0, along = Axis.Y, share = 0.234)
        val english = twistSentence(note, Language.ENGLISH)
        val spanish = twistSentence(note, Language.SPANISH)
        assertTrue("storey 1" in english && "23%" in english && "does not simulate twisting" in english)
        assertTrue("piso 1" in spanish && "23%" in spanish && "no simula la torsión" in spanish)
    }
}
