package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import kotlin.test.Test
import kotlin.test.assertEquals

class BuildingWordsTest {
    private val grid = BuildingGrid(xs = listOf(0, 3, 6), ys = listOf(0, 3), storeys = listOf(3, 3))

    @Test
    fun linesAreLabelledAsOnAStructuralDrawing() {
        assertEquals("A", lineLabel(FrameLine(Axis.Y, 0)))
        assertEquals("C", lineLabel(FrameLine(Axis.Y, 2)))
        assertEquals("2", lineLabel(FrameLine(Axis.X, 1)))
        assertEquals("B-2", nodeLabel(PlanNode(1, 1)))
    }

    @Test
    fun everyPartIsNamedByWhereItStandsInBothLanguages() {
        val en = Language.ENGLISH
        val es = Language.SPANISH
        val column = BuildingPart.Column("c", PlanNode(1, 0), 1, PartType.LIGHT_COLUMN)
        assertEquals("the column at B-1 of the second storey", buildingPartName(column, grid, en))
        assertEquals("la columna en B-1 del segundo nivel", buildingPartName(column, grid, es))
        val beam = BuildingPart.Beam("b", FrameLine(Axis.X, 1), 1, 2, PartType.LIGHT_BEAM)
        assertEquals("the beam on axis 2 between B and C, of the second floor", buildingPartName(beam, grid, en))
        assertEquals("la viga del eje 2 entre B y C, del segundo piso", buildingPartName(beam, grid, es))
        val side = BuildingPart.Wall("w", FrameLine(Axis.Y, 2), 0, 0)
        assertEquals("the wall on axis C between 1 and 2, of the first storey", buildingPartName(side, grid, en))
        val slab = BuildingPart.Slab("s", PlanBay(0, 0), 1, SlabType.THIN_SLAB)
        assertEquals("la losa entre A–B y 1–2, del primer piso", buildingPartName(slab, grid, es))
    }

    @Test
    fun aGapAndABreakAreToldWithTheirPlaceAndDirection() {
        val level =
            BuildingLevel(
                id = "words",
                number = 13,
                grid = grid,
                foundations = listOf(PlanNode(0, 0)),
                loads = listOf(StoreyLoad(1, 1.0)),
                allowed = PartType.entries.toSet(),
                budget = 1_000,
                stars = StarRule(1_000, 0.5),
            )
        val missing = BuildingGap(BuildingGapKind.FLOOR_MISSING, bay = PlanBay(1, 0), level = 1)
        assertEquals(
            "Not tested yet: the first floor between B–C and 1–2 has no slab.",
            buildingGapSentence(missing, level, BuildingBuild(), Language.ENGLISH),
        )
        val column = BuildingPart.Column("c", PlanNode(0, 0), 0, PartType.LIGHT_COLUMN)
        val broke = PartBreak("c", BreakMode.BENDING, 5, RunPhase.QUAKE, 2, Axis.Y)
        assertEquals(
            "La columna en A-1 del primer nivel, se rompió primero: se dobló más de lo que resiste, " +
                "en el paso 2 de 5 del temblor en Y.",
            buildingBreakSentence(level, BuildingBuild(listOf(column)), broke, Language.SPANISH, first = true),
        )
    }
}
