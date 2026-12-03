package io.github.jerrycode777.structlens.features.building

import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.AppearanceColour
import io.github.jerrycode777.structlens.core.domain.AppearanceFinish
import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.WallFinish
import io.github.jerrycode777.structlens.features.building.scene3d.ModelMesh
import io.github.jerrycode777.structlens.features.building.scene3d.Surface
import io.github.jerrycode777.structlens.features.building.scene3d.buildModelMesh
import io.github.jerrycode777.structlens.features.building.scene3d.modelSpecOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The colours of the 3D model: the declared material, the owner's own colours, and what stays a ghost whatever its colour. */
class ModelColorsTest {
    private val day = ModelScenery(dark = false)

    private fun meshOf(assessment: BuildingAssessment) = buildModelMesh(modelSpecOf(assessment))

    /** The fills of every polygon of [surface], with the layer each is in. */
    private fun fills(
        mesh: ModelMesh,
        colors: ModelColors,
        surface: Surface,
        storey: Int? = null,
    ): List<Int> =
        mesh.layers.flatMapIndexed { index, layer ->
            (0 until layer.polyCount)
                .filter { layer.surface[it] == surface && (storey == null || layer.storey == storey) }
                .map { colors.fill[index][it] }
        }

    private fun alphaOf(argb: Int) = argb ushr 24

    @Test
    fun withoutAnAppearanceWallsHaveTheColourOfTheDeclaredMaterial() {
        val brick = ModelColors(meshOf(ModelFixtures.familyHome), day, null)
        val adobe = ModelColors(meshOf(ModelFixtures.adobeHouse), day, null)
        val unknown = ModelColors(meshOf(ModelFixtures.undeclared), day, null)

        assertEquals(wallColour(ConstructionMaterial.CONFINED_MASONRY, null), brick.walls)
        assertEquals(wallColour(ConstructionMaterial.ADOBE, null), adobe.walls)
        assertEquals(wallColour(ConstructionMaterial.UNKNOWN, null), unknown.walls)
        assertEquals(3, setOf(brick.walls, adobe.walls, unknown.walls).size)
    }

    @Test
    fun theOwnersColoursReplaceTheModelsOwn() {
        val home = ModelFixtures.familyHome
        val mesh = meshOf(home)
        val plain = ModelColors(mesh, day, null)
        val painted =
            ModelColors(
                mesh,
                day,
                BuildingAppearance(
                    wallColour = AppearanceColour.chosenByOwner(0x3355AA),
                    doorColour = AppearanceColour.chosenByOwner(0xAA2222),
                ),
            )

        assertEquals(0x3355AA, painted.walls)
        assertNotEquals(fills(mesh, plain, Surface.WALL), fills(mesh, painted, Surface.WALL))
        assertNotEquals(fills(mesh, plain, Surface.DOOR), fills(mesh, painted, Surface.DOOR))
        // What has no colour of its own in the appearance keeps the model's.
        assertEquals(fills(mesh, plain, Surface.COLUMN), fills(mesh, painted, Surface.COLUMN))
        assertEquals(fills(mesh, plain, Surface.FLOOR), fills(mesh, painted, Surface.FLOOR))
    }

    @Test
    fun aRoofWithoutAColourIsNeutralAndNeverLooksLikeTiles() {
        // A flat roof and a sloped one, both declared, neither given a colour.
        for (id in listOf("demo-grown-in-stages", "demo-removed-wall")) {
            val home = DemoAssessments.all.first { it.id == id }
            val mesh = meshOf(home)
            val asDeclared = home.appearance?.copy(roofColour = null)
            val plain = fills(mesh, ModelColors(mesh, day, asDeclared), Surface.ROOF)
            val neutral =
                fills(
                    mesh,
                    ModelColors(
                        mesh,
                        day,
                        (asDeclared ?: BuildingAppearance()).copy(
                            roofColour = AppearanceColour.chosenByOwner(NEUTRAL_ROOF_COLOUR),
                        ),
                    ),
                    Surface.ROOF,
                )
            val tiles =
                fills(
                    mesh,
                    ModelColors(
                        mesh,
                        day,
                        (asDeclared ?: BuildingAppearance()).copy(
                            roofColour = AppearanceColour.chosenByOwner(0xB4583F),
                        ),
                    ),
                    Surface.ROOF,
                )

            assertTrue(plain.isNotEmpty(), id)
            assertEquals(neutral, plain, id)
            assertNotEquals(tiles, plain, id)
        }
    }

    @Test
    fun aStoreyCanHaveItsOwnWallColour() {
        val home = ModelFixtures.familyHome
        val mesh = meshOf(home)
        val upper = BuildingAppearance(storeyWallColours = mapOf(2 to AppearanceColour.chosenByOwner(0x3355AA)))

        val plain = ModelColors(mesh, day, null)
        val painted = ModelColors(mesh, day, upper)

        // Storeys of an appearance count from 1: the second one is the model's storey 1.
        assertEquals(fills(mesh, plain, Surface.WALL, storey = 0), fills(mesh, painted, Surface.WALL, storey = 0))
        assertNotEquals(
            fills(mesh, plain, Surface.GHOST_WALL, storey = 1),
            fills(mesh, painted, Surface.GHOST_WALL, storey = 1),
        )
    }

    @Test
    fun whatIsNotKnownStaysTranslucentWhateverColourItIsGiven() {
        val home = ModelFixtures.paintedHome
        val mesh = meshOf(home)

        val colors = ModelColors(mesh, day, home.appearance)

        for (surface in Surface.entries.filter { it.isGhost }) {
            assertTrue(fills(mesh, colors, surface).all { alphaOf(it) < MOSTLY_CLEAR }, "$surface is drawn solid")
        }
        // And what was drawn is solid.
        assertTrue(fills(mesh, colors, Surface.WALL).all { alphaOf(it) == OPAQUE })
    }

    @Test
    fun wallsThatArePlasteredOrPaintedShowNoCoursesOfBrick() {
        val mesh = meshOf(ModelFixtures.familyHome)
        val walls = mesh.layers.indexOfFirst { layer -> layer.surface.any { it == Surface.WALL } }

        fun courses(finish: WallFinish?) =
            ModelColors(
                mesh,
                day,
                finish?.let {
                    BuildingAppearance(wallFinish = AppearanceFinish.chosenByOwner(it))
                },
            ).courses[walls]

        assertTrue(courses(null))
        assertTrue(courses(WallFinish.EXPOSED_BRICK))
        assertTrue(!courses(WallFinish.PLASTERED))
        assertTrue(!courses(WallFinish.PAINTED))
    }

    @Test
    fun withOnlyTheStructureShownColumnsAreSolidAndTheRestStepsBack() {
        val mesh = meshOf(ModelFixtures.overAShop)
        val colors = ModelColors(mesh, day, null)

        fun structure(surface: Surface) =
            mesh.layers.flatMapIndexed { index, layer ->
                (0 until layer.polyCount)
                    .filter {
                        layer.surface[it] == surface
                    }.map { colors.structureFill[index][it] }
            }

        assertTrue(structure(Surface.COLUMN).all { alphaOf(it) == OPAQUE })
        // Concrete walls are not declared to carry the building: they are not drawn as if they did.
        assertTrue(structure(Surface.WALL).all { alphaOf(it) < MOSTLY_CLEAR })
        assertTrue(structure(Surface.GLASS).all { alphaOf(it) == 0 })
    }

    @Test
    fun wallsOfAMaterialDeclaredToCarryTheBuildingAreDrawnAsStructure() {
        val mesh = meshOf(ModelFixtures.adobeHouse)
        val colors = ModelColors(mesh, day, null)
        val walls = mesh.layers.indexOfFirst { layer -> layer.surface.any { it == Surface.WALL } }
        val layer = mesh.layers[walls]

        val solid =
            (0 until layer.polyCount)
                .filter {
                    layer.surface[it] == Surface.WALL
                }.map { colors.structureFill[walls][it] }

        assertTrue(solid.isNotEmpty() && solid.all { alphaOf(it) == OPAQUE })
    }

    @Test
    fun aFaceTurnedToTheSunIsLighterThanOneTurnedAway() {
        val top = lightOn(0f, 1f, 0f)
        val towardsTheSun = lightOn(0f, 0f, 1f)
        val away = lightOn(0f, 0f, -1f)

        assertTrue(top > towardsTheSun && towardsTheSun > away, "top $top, lit $towardsTheSun, shaded $away")
    }

    private companion object {
        const val OPAQUE = 255
        const val MOSTLY_CLEAR = 80
    }
}
