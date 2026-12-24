package io.github.jerrycode777.structlens.features.game.scene3d

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.building.scene3d.Viewpoint
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The site around the building in 3D, and how the building is framed in it. */
@OptIn(ExperimentalTestApi::class)
class GameWorldTest {
    private val width = 800f
    private val height = 500f

    @Test
    fun theSiteHasAFootingWhereverAColumnMayStandATreeAndAFlagOnlyInWindAndStaysCheap() {
        for (level in BuildingLevels.all) {
            val world = worldOf(level)
            assertEquals(level.foundations.size, world.count { it.kind == SolidKind.FOOTING }, level.id)
            assertEquals(1, world.count { it.kind == SolidKind.GROUND }, level.id)
            assertTrue(world.any { it.kind == SolidKind.CROWN }, level.id)
            assertEquals(level.wind > 0.0, world.any { it.kind == SolidKind.FLAG }, level.id)
            // None of it is a part: nothing there can be chosen.
            assertTrue(world.all { it.partId == null }, level.id)
            // Its faces beyond the footings, which stand in for the columns' feet: a few dozen.
            val beyond = buildGameMesh(GameScene(world.filter { it.kind != SolidKind.FOOTING })).polygons
            assertTrue(beyond <= WORLD_BUDGET, "${level.id}: $beyond faces")
        }
    }

    @Test
    fun theCameraTurnsAroundTheBuildingNotTheGroundAndTheTreeAroundIt() {
        val level = BuildingLevels.byId("two-rooms")!!
        val scene = buildingScene(level, BuildingBuild())
        val grid = level.grid
        assertEquals(grid.xs.last() / 2f, scene.centre.x, 1e-3f)
        assertEquals(-grid.ys.last() / 2f, scene.centre.z, 1e-3f)
        assertTrue(scene.centre.y > 0f, "Half way up the building, not on the ground")
    }

    @Test
    fun everyLevelFillsThePictureEmptyOrBuiltFromAnySideAndNothingOfItIsCutOff() {
        val view = Viewpoint()
        for (level in BuildingLevels.all) {
            for (build in listOf(BuildingBuild(), BuildingFixtures.frame(level))) {
                val scene = buildingScene(level, build)
                for (camera in listOf(GameCamera(), GameCamera(yaw = 2.3f), GameCamera(yaw = -1.2f, pitch = 0.6f))) {
                    place(view, scene, camera, width, height)
                    val xs = scene.framed.map { view.screenX(it.x, it.y, it.z) }
                    val ys = scene.framed.map { view.screenY(it.x, it.y, it.z) }
                    val what = "${level.id} ${build.parts.size} parts, $camera"
                    assertTrue(xs.min() >= 0f && xs.max() <= width && ys.min() >= 0f && ys.max() <= height, what)
                    val fills = maxOf((xs.max() - xs.min()) / width, (ys.max() - ys.min()) / height)
                    assertTrue(fills > 0.6f, "$what fills $fills")
                    // Centred: as much room above as below.
                    assertEquals(height / 2, (ys.min() + ys.max()) / 2, height * 0.05f, what)
                }
            }
        }
    }

    @Test
    fun theViewIsNeverTheAppsFlatColourSkyAboveAndGroundBelow() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            var background = Color.Unspecified
            val level = BuildingLevels.byId("first-beam")!!
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme(darkTheme = true) {
                    background = MaterialTheme.colorScheme.background
                    Box(Modifier.requiredSize(400.dp, 300.dp)) {
                        GameBuilding3D(
                            level = level,
                            build = BuildingBuild(),
                            selectedPartId = null,
                            onSelect = {},
                            description = "The building in three dimensions",
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
            val pixels = onNodeWithTag(GAME_VIEW_3D_TAG).captureToImage().toPixelMap()
            val top = pixels[pixels.width / 2, 2]
            val bottom = pixels[2, pixels.height - 3]
            assertNotEquals(background, top, "the sky is drawn")
            assertNotEquals(background, bottom, "the ground is drawn")
            assertNotEquals(top, bottom, "sky above, ground below")
        }

    @Test
    fun aSlabLiesOnItsBeamsAndFurnitureStandsOnlyOnASlab() {
        val level = BuildingLevels.byId("first-beam")!!
        val built = BuildingFixtures.frame(level)
        val scene = buildingScene(level, built)
        val slab =
            scene.solids
                .filter { it.kind == SolidKind.SLAB }
                .map { it as GameSolid.Panel }
                .single()
        val beams = scene.solids.filter { it.kind == SolidKind.BEAM }.map { it as GameSolid.Bar }
        assertTrue(beams.isNotEmpty())
        // Its underside is at or above the top of every beam under it, so the beams in front cannot hide it.
        val underside = slab.corners.minOf { it.y } - slab.thickness / 2
        for (beam in beams) assertTrue(underside >= maxOf(beam.a.y, beam.b.y) + beam.width / 2 - 1e-3f, "$beam")
        // The crates stand on its top.
        val crates = scene.solids.filter { it.kind == SolidKind.FURNITURE }.map { it as GameSolid.Block }
        assertTrue(crates.isNotEmpty())
        assertTrue(crates.all { it.y0 >= slab.corners.maxOf { c -> c.y } + slab.thickness / 2 - 1e-3f })
        // A loaded floor with no slab built carries no crates: furniture stands only on a slab.
        val bare = BuildingBuild(built.parts.filter { it !is BuildingPart.Slab })
        assertTrue(buildingScene(level, bare).solids.none { it.kind == SolidKind.FURNITURE })
    }

    @Test
    fun theTreesCrownIsRoundNotACube() {
        val crown =
            worldOf(
                BuildingLevels.all.first(),
            ).filter { it.kind == SolidKind.CROWN }.map { it as GameSolid.Block }
        assertTrue(crown.size >= 2)
        assertTrue(crown.all { it.corners.size == 8 })
    }

    @Test
    fun theTreeAndTheFlagFadeWhenTheyComeBetweenTheCameraAndTheBuilding() {
        val windy = BuildingLevels.all.first { it.wind > 0.0 }
        val scene = buildingScene(windy, BuildingFixtures.frame(windy))
        val mesh = buildGameMesh(scene)
        val polys = mutableListOf<io.github.jerrycode777.structlens.features.building.scene3d.MeshPoly>()

        fun walk(node: io.github.jerrycode777.structlens.features.building.scene3d.BspNode?) {
            if (node == null) return
            polys += node.polys
            walk(node.front)
            walk(node.back)
        }
        walk(mesh.tree)
        val scenery = polys.filter { isScenery(scene.solids[it.group].kind) }
        assertTrue(scenery.isNotEmpty())
        val view = Viewpoint()
        // From the front, at the start, they stand beyond the building: drawn whole.
        place(view, scene, GameCamera(), width, height)
        assertTrue(scenery.none { nearerThanBuilding(it, scene, view) })
        // Come round to their side and they are nearer than the building: drawn faint.
        place(view, scene, GameCamera(yaw = 2.3f), width, height)
        assertTrue(scenery.any { nearerThanBuilding(it, scene, view) })
    }

    private companion object {
        const val WORLD_BUDGET = 60
    }
}
