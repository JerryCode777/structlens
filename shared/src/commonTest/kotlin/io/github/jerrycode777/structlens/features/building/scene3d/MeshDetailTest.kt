package io.github.jerrycode777.structlens.features.building.scene3d

import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.features.building.ModelFixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The detail drawn round what the plan and the owner already say: frames, sills, lintels, a step at a
 * street door, a parapet round a flat roof, and a band under the building that stays unknown.
 */
class MeshDetailTest {
    /** A room 6 by 4 with the front along z = 2, which is outside towards +z. */
    private val room = listOf(P2(-3f, -2f), P2(3f, -2f), P2(3f, 2f), P2(-3f, 2f))

    private fun spec(
        front: List<WallGap> = emptyList(),
        inside: List<WallLine> = emptyList(),
        roof: RoofKind = RoofKind.UNDECLARED,
        foundationKnown: Boolean = true,
        planStorey: Int = 0,
        storeys: Int = 1,
    ) = BuildingModelSpec(
        outline = room,
        outlineSource = OutlineSource.CONFIRMED_PLAN,
        walls =
            listOf(
                WallLine(room[0], room[1], true),
                WallLine(room[1], room[2], true),
                WallLine(room[3], room[2], true, front),
                WallLine(room[3], room[0], true),
            ) + inside,
        columns = emptyList(),
        storeys = storeys,
        storeysDeclared = true,
        planStorey = planStorey,
        material = ConstructionMaterial.REINFORCED_CONCRETE,
        wallBearing = false,
        roof = roof,
        frontMarked = true,
        toScale = false,
        foundationKnown = foundationKnown,
    )

    private fun walls(spec: BuildingModelSpec) =
        modelLayers(spec).single {
            it.kind == LayerKind.WALLS &&
                it.storey == spec.planStorey
        }

    private fun count(
        layer: LayerDraft,
        surface: Surface,
    ) = layer.polys.count { it.surface == surface }

    private fun MeshPoly.zs() = (0 until size).map { xyz[3 * it + 2] }

    private fun MeshPoly.xs() = (0 until size).map { xyz[3 * it] }

    private fun MeshPoly.ys() = (0 until size).map { xyz[3 * it + 1] }

    @Test
    fun aWindowHasAFrameItsGlassSitsInsideItAndASillStandsOutOfAnOutsideWall() {
        val plain = walls(spec())
        val window = walls(spec(front = listOf(WallGap(2f, 3f, OpeningStyle.WINDOW))))

        // Two uprights, a head and a bottom bar, each with two faces along the wall and one into the opening.
        assertEquals(12, count(window, Surface.FRAME))
        assertEquals(0, count(plain, Surface.FRAME))
        val glass = window.polys.single { it.surface == Surface.GLASS }
        // The window runs from x = -1 to x = 0; the glass keeps clear of the bars on every side.
        assertTrue(glass.xs().min() > -1f + FRAME_BAR / 2 && glass.xs().max() < 0f - FRAME_BAR / 2)
        assertTrue(
            glass.ys().min() > window.yBase + ModelMesh.SILL && glass.ys().max() < window.yBase + ModelMesh.LINTEL,
        )

        // The sill: the only slab-coloured faces in the walls, standing out beyond the outside face, never inside.
        val sill = window.polys.filter { it.surface == Surface.SLAB }
        assertEquals(6, sill.size)
        assertTrue(sill.maxOf { it.zs().max() } > 2f + ModelMesh.EXTERIOR_HALF + 0.05f)
        assertTrue(sill.minOf { it.zs().min() } > 2f)
        assertTrue(sill.maxOf { it.ys().max() } <= window.yBase + ModelMesh.SILL + 1e-4f)
    }

    @Test
    fun aWideWindowHasABarBetweenItsPanesAndAnInsideWindowHasNoSill() {
        val wide = walls(spec(front = listOf(WallGap(1f, 4f, OpeningStyle.WINDOW))))
        val panes = count(wide, Surface.GLASS)
        assertTrue(panes >= 2)
        assertEquals(12 + 2 * (panes - 1), count(wide, Surface.FRAME))

        val partition = WallLine(P2(0f, -2f), P2(0f, 2f), false, listOf(WallGap(1f, 2f, OpeningStyle.WINDOW)))
        val inside = walls(spec(inside = listOf(partition)))
        assertEquals(12, count(inside, Surface.FRAME))
        assertEquals(0, count(inside, Surface.SLAB))
    }

    @Test
    fun aDoorHasAFrameWithoutABottomBarAndAStreetDoorHasAStepOnTheGround() {
        val door = spec(front = listOf(WallGap(2f, 3f, OpeningStyle.DOOR)))
        val layer = walls(door)
        assertEquals(9, count(layer, Surface.FRAME))
        val leaf = layer.polys.single { it.surface == Surface.DOOR }
        assertTrue(leaf.xs().min() > -1f && leaf.xs().max() < 0f)

        fun ground(of: BuildingModelSpec) = modelLayers(of).first { it.kind == LayerKind.FLOOR && it.storey == 0 }
        val added = ground(door).polys.size - ground(spec()).polys.size
        // A box without an underside: its top and four sides.
        assertEquals(5, added)
        val step = ground(door).polys.takeLast(5)
        assertTrue(step.all { it.surface == Surface.SLAB })
        assertTrue(step.minOf { it.zs().min() } > 2f + ModelMesh.EXTERIOR_HALF, "the step is outside the wall")
        assertTrue(step.maxOf { it.ys().max() } < ground(door).yTop, "and lower than the floor")

        // A door between two rooms has its frame and no step; neither has a plan that shows an upper storey.
        val partition = WallLine(P2(0f, -2f), P2(0f, 2f), false, listOf(WallGap(1f, 2f, OpeningStyle.DOOR)))
        assertEquals(ground(spec()).polys.size, ground(spec(inside = listOf(partition))).polys.size)
        val upstairs = door.copy(planStorey = 1, storeys = 2)
        assertEquals(ground(spec(storeys = 2)).polys.size, ground(upstairs).polys.size)
    }

    @Test
    fun aWideOpeningHasALintelAcrossItAndAnOpeningNobodyNamedHasNothingRoundIt() {
        val wide = walls(spec(front = listOf(WallGap(1f, 5f, OpeningStyle.WIDE))))
        val lintel = wide.polys.filter { it.surface == Surface.SLAB }
        assertEquals(6, lintel.size)
        // It rests a little past each side of the opening, which runs from x = -2 to x = 2.
        assertTrue(lintel.minOf { it.xs().min() } < -2f && lintel.maxOf { it.xs().max() } > 2f)
        assertTrue(lintel.minOf { it.ys().min() } > wide.yBase + ModelMesh.LINTEL - 0.1f)
        assertEquals(0, count(wide, Surface.FRAME))

        val unknown = walls(spec(front = listOf(WallGap(2f, 3f, OpeningStyle.UNKNOWN))))
        assertEquals(0, count(unknown, Surface.FRAME))
        assertEquals(0, count(unknown, Surface.SLAB))
    }

    @Test
    fun onlyAFlatRoofHasAParapetAndItIsAWallOfTheBuilding() {
        fun roofLayers(kind: RoofKind) = modelLayers(spec(roof = kind)).filter { it.kind == LayerKind.ROOF }

        val rim = roofLayers(RoofKind.FLAT).single()
        // An outside face, an inside face and a top for each side of the roof.
        assertEquals(3 * room.size, rim.polys.size)
        assertTrue(rim.polys.all { it.surface == Surface.WALL })
        val slabTop = modelLayers(spec(roof = RoofKind.FLAT)).last { it.kind == LayerKind.FLOOR }.yTop
        assertEquals(slabTop, rim.yBase)
        assertTrue(rim.yTop - rim.yBase in 0.2f..0.6f)

        // A roof nobody declared stays a lid with nothing built on it; a sloped one has its slopes and no parapet.
        assertTrue(roofLayers(RoofKind.UNDECLARED).isEmpty())
        assertTrue(roofLayers(RoofKind.GABLE).single().polys.all { it.surface == Surface.ROOF })
    }

    @Test
    fun whatTheBuildingStandsOnIsDrawnAsUnknownUntilTheFoundationIsDeclared() {
        fun ground(known: Boolean) = modelLayers(spec(foundationKnown = known)).first { it.kind == LayerKind.FLOOR }

        assertTrue(ground(true).polys.none { it.surface.isGhost })
        assertTrue(ground(true).polys.any { it.surface == Surface.BASE })
        val unknown = ground(false)
        assertTrue(unknown.polys.none { it.surface == Surface.BASE })
        assertTrue(unknown.polys.any { it.surface == Surface.GHOST_SLAB })
        // The floor that is walked on was drawn by the owner: it stays solid.
        assertTrue(unknown.polys.any { it.surface == Surface.FLOOR })

        // Only a "yes" to knowing the foundation makes it solid.
        val home = DemoAssessments.all.first { it.id == "demo-unverified-expansion" }
        for (answer in Answer.entries) {
            val said = home.copy(profile = home.profile.copy(hasFoundationInformation = answer))
            assertEquals(answer == Answer.YES, modelSpecOf(said).foundationKnown, "$answer")
        }
    }

    @Test
    fun everyModelStaysSmallEnoughToTurnSmoothly() {
        val cases = ModelFixtures.all.map { it.first to it.second } + DemoAssessments.all.map { it.id to it }
        for ((name, assessment) in cases) {
            val mesh = buildModelMesh(modelSpecOf(assessment))
            assertTrue(mesh.polyCount < MAX_POLYGONS, "$name has ${mesh.polyCount} polygons")
        }
        // The detail is there: a home with windows has frames.
        val family = assertNotNull(ModelFixtures.all.firstOrNull { it.first == "family" }).second
        assertTrue(modelLayers(modelSpecOf(family)).flatMap { it.polys }.count { it.surface == Surface.FRAME } > 20)
    }

    private companion object {
        const val MAX_POLYGONS = 2500
    }
}
