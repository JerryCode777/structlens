package io.github.jerrycode777.structlens.features.building.scene3d

import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.features.building.ModelFixtures
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The mesh raised from a description: what is cut out of walls, what is drawn as known and what as unknown. */
class ModelMeshTest {
    private val room = listOf(P2(-3f, -2f), P2(3f, -2f), P2(3f, 2f), P2(-3f, 2f))

    private fun spec(
        walls: List<WallLine> = room.indices.map { WallLine(room[it], room[(it + 1) % room.size], true) },
        columns: List<P2> = emptyList(),
        storeys: Int = 1,
        roof: RoofKind = RoofKind.UNDECLARED,
        source: OutlineSource = OutlineSource.CONFIRMED_PLAN,
        material: ConstructionMaterial = ConstructionMaterial.REINFORCED_CONCRETE,
    ) = BuildingModelSpec(
        outline = room,
        outlineSource = source,
        walls = walls,
        columns = columns,
        storeys = storeys,
        storeysDeclared = true,
        planStorey = 0,
        material = material,
        wallBearing = false,
        roof = roof,
        frontMarked = true,
        toScale = false,
    )

    private fun polysOf(spec: BuildingModelSpec) = modelLayers(spec).flatMap { it.polys }

    /** True when the upright polygon [poly] covers the point at [along] the x axis and height [y]. */
    private fun covers(
        poly: MeshPoly,
        along: Float,
        y: Float,
    ): Boolean {
        val xs = (0 until poly.size).map { poly.xyz[3 * it] }
        val ys = (0 until poly.size).map { poly.xyz[3 * it + 1] }
        return along > xs.min() && along < xs.max() && y > ys.min() && y < ys.max()
    }

    private fun frontWallWith(gap: WallGap) = spec(walls = listOf(WallLine(P2(-3f, 2f), P2(3f, 2f), true, listOf(gap))))

    /** The outside face of the wall along z = 2: the polygons of [surface] that lie in the plane z = 2 + half a wall. */
    private fun outsideFace(
        spec: BuildingModelSpec,
        surface: Surface = Surface.WALL,
    ) = polysOf(spec).filter { poly ->
        poly.surface == surface && abs(abs(poly.nz) - 1f) < 1e-3f &&
            (0 until poly.size).all { abs(abs(poly.xyz[3 * it + 2] - 2f) - ModelMesh.EXTERIOR_HALF) < 1e-3f }
    }

    // Openings

    @Test
    fun aWindowIsCutOutOfItsWallBetweenTheSillAndTheLintel() {
        val face = outsideFace(frontWallWith(WallGap(2f, 4f, OpeningStyle.WINDOW)))
        val floor = ModelMesh.BASE_HEIGHT

        // The window runs from x = -1 to x = 1. Wall under the sill and over the lintel, a hole between them.
        assertTrue(face.any { covers(it, 0f, floor + ModelMesh.SILL / 2f) }, "there is wall under the sill")
        assertFalse(
            face.any { covers(it, 0f, floor + (ModelMesh.SILL + ModelMesh.LINTEL) / 2f) },
            "the window is a hole",
        )
        assertTrue(face.any { covers(it, 0f, floor + ModelMesh.LINTEL + 0.1f) }, "there is wall over the lintel")
        // Beside the window the wall is whole.
        assertTrue(face.any { covers(it, -2f, floor + (ModelMesh.SILL + ModelMesh.LINTEL) / 2f) })
    }

    @Test
    fun aWindowHasGlassASillALintelAndTwoSides() {
        val polys = polysOf(frontWallWith(WallGap(2f, 4f, OpeningStyle.WINDOW)))
        val floor = ModelMesh.BASE_HEIGHT

        assertTrue(polys.any { it.surface == Surface.GLASS })
        // The sill looks up and the lintel looks down, both across the thickness of the wall.
        assertTrue(
            polys.any {
                it.surface == Surface.WALL && it.ny > 0.99f &&
                    abs(it.xyz[1] - (floor + ModelMesh.SILL)) < 1e-3f
            },
        )
        assertTrue(
            polys.any {
                it.surface == Surface.WALL && it.ny < -0.99f &&
                    abs(it.xyz[1] - (floor + ModelMesh.LINTEL)) < 1e-3f
            },
        )
        // Its two sides look at each other across the opening: one towards +x at x = -1, one towards -x at x = 1.
        assertTrue(polys.any { it.surface == Surface.WALL && it.nx > 0.99f && abs(it.xyz[0] + 1f) < 1e-3f })
        assertTrue(polys.any { it.surface == Surface.WALL && it.nx < -0.99f && abs(it.xyz[0] - 1f) < 1e-3f })
    }

    @Test
    fun aDoorIsCutDownToTheFloorAndHoldsALeaf() {
        val spec = frontWallWith(WallGap(2f, 3f, OpeningStyle.DOOR))
        val face = outsideFace(spec)
        val floor = ModelMesh.BASE_HEIGHT

        assertFalse(face.any { covers(it, -0.5f, floor + 0.3f) }, "a door has no wall under it")
        assertTrue(face.any { covers(it, -0.5f, floor + ModelMesh.LINTEL + 0.1f) })
        assertEquals(1, polysOf(spec).count { it.surface == Surface.DOOR })
    }

    @Test
    fun aWideOpeningHoldsNothingAndAnOpeningNobodyNamedIsDrawnAsUnknown() {
        val wide = polysOf(frontWallWith(WallGap(1f, 5f, OpeningStyle.WIDE)))
        val unnamed = polysOf(frontWallWith(WallGap(1f, 5f, OpeningStyle.UNKNOWN)))

        assertTrue(
            wide.none {
                it.surface == Surface.GLASS || it.surface == Surface.DOOR ||
                    it.surface == Surface.UNKNOWN_OPENING
            },
        )
        assertEquals(1, unnamed.count { it.surface == Surface.UNKNOWN_OPENING })
        assertTrue(Surface.UNKNOWN_OPENING.isGhost)
    }

    // Solids

    @Test
    fun everyFaceOfAWallLooksOutOfIt() {
        val wall = spec(walls = listOf(WallLine(P2(-3f, 0f), P2(3f, 0f), true)))
        val faces = modelLayers(wall).first { it.kind == LayerKind.WALLS }.polys
        val middleY = ModelMesh.BASE_HEIGHT + (ModelMesh.STOREY_HEIGHT - ModelMesh.SLAB_THICKNESS) / 2f

        assertTrue(faces.size >= 5)
        for (face in faces) {
            // From the middle of the wall to the face is the way the face looks.
            val out = face.nx * face.xyz[0] + face.ny * (face.xyz[1] - middleY) + face.nz * face.xyz[2]
            assertTrue(out > 0f, "a face with normal ${face.nx}, ${face.ny}, ${face.nz} looks into the wall")
        }
    }

    @Test
    fun wallsAreDarkerWhereTheyMeetTheFloor() {
        val faces = outsideFace(spec())
        val lowest = faces.minBy { it.xyz[1] + it.xyz[7] }
        val highest = faces.maxBy { it.xyz[1] + it.xyz[7] }

        assertTrue(lowest.shade < highest.shade)
        assertEquals(1f, highest.shade)
    }

    @Test
    fun aColumnStandsAsTallAsTheWalls() {
        val polys = polysOf(spec(columns = listOf(P2(0f, 0f))))
        val top = ModelMesh.BASE_HEIGHT + ModelMesh.STOREY_HEIGHT - ModelMesh.SLAB_THICKNESS

        val column = polys.filter { it.surface == Surface.COLUMN }
        assertTrue(column.isNotEmpty())
        assertEquals(top, column.maxOf { poly -> (0 until poly.size).maxOf { poly.xyz[3 * it + 1] } })
    }

    @Test
    fun brickGetsCoursesAndConcreteGetsNone() {
        val brick = polysOf(spec(material = ConstructionMaterial.CONFINED_MASONRY))
        val concrete = polysOf(spec(material = ConstructionMaterial.REINFORCED_CONCRETE))

        assertTrue(brick.any { it.lines != null })
        assertTrue(concrete.none { it.lines != null })
    }

    // What is not known

    @Test
    fun onlyTheStoreyThePlanShowsHasWalls() {
        val layers = modelLayers(spec(storeys = 3))

        val walls = layers.filter { it.kind == LayerKind.WALLS }
        assertEquals(3, walls.size)
        assertTrue(walls[0].polys.all { it.surface == Surface.WALL })
        // The storeys above repeat the outline as shells: nothing says what their walls are.
        assertTrue(walls.drop(1).all { layer -> layer.polys.all { it.surface == Surface.GHOST_WALL } })
        // Their floors are real: the owner declared three storeys.
        assertTrue(
            layers.filter { it.kind == LayerKind.FLOOR }.take(3).all { layer ->
                layer.polys.none { it.surface.isGhost }
            },
        )
    }

    @Test
    fun aRoofNobodyDeclaredIsNeverDrawnAsARoof() {
        val undeclared = polysOf(spec(roof = RoofKind.UNDECLARED))
        val flat = polysOf(spec(roof = RoofKind.FLAT))

        assertTrue(undeclared.none { it.surface == Surface.ROOF })
        assertTrue(undeclared.any { it.surface == Surface.GHOST_ROOF })
        assertTrue(flat.any { it.surface == Surface.ROOF })
        assertTrue(flat.none { it.surface == Surface.GHOST_ROOF })
    }

    @Test
    fun aGableRoofHasTwoSlopesThatLookUpAndOutAndTwoEnds() {
        val roof = modelLayers(spec(roof = RoofKind.GABLE)).single { it.kind == LayerKind.ROOF }.polys

        val slopes = roof.filter { it.size == 4 && it.ny > 0.1f }
        val ends = roof.filter { it.size == 3 }
        assertEquals(2, slopes.size)
        assertEquals(2, ends.size)
        // The room is longer along x, so the ridge runs along x and the slopes look towards +z and -z.
        assertEquals(setOf(1f, -1f), slopes.map { if (it.nz > 0f) 1f else -1f }.toSet())
        assertEquals(setOf(1f, -1f), ends.map { if (it.nx > 0f) 1f else -1f }.toSet())
    }

    @Test
    fun aBuildingNobodyDrewIsUnknownFromTheGroundToTheRoof() {
        val nothing = BuildingAssessment(id = "a", title = "Home", profile = BuildingProfile(storeys = 2))

        val spec = modelSpecOf(nothing)

        assertEquals(OutlineSource.PLACEHOLDER, spec.outlineSource)
        assertTrue(polysOf(spec).all { it.surface.isGhost }, "something is drawn as known")
    }

    @Test
    fun everyDemoCaseAndEveryMadeUpHomeGivesAMesh() {
        val cases =
            DemoAssessments.all + ModelFixtures.all.map { it.second } + BuildingAssessment(id = "a", title = "Home")

        for (assessment in cases) {
            val mesh = buildModelMesh(modelSpecOf(assessment))

            assertTrue(mesh.polyCount > 0, "${assessment.id} has no mesh")
            assertTrue(mesh.height > 0f)
            // The layers are stacked: none starts below the top of the one under it.
            mesh.layers.zipWithNext().forEach { (below, above) ->
                assertTrue(above.yBase >= below.yTop - 1e-4f, "${assessment.id}: layers share a height")
            }
        }
    }
}
