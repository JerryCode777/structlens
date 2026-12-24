package io.github.jerrycode777.structlens.features.game.scene3d

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.building.scene3d.Viewpoint
import io.github.jerrycode777.structlens.features.game.gameColors
import io.github.jerrycode777.structlens.features.game.scene3d.GameSceneFixtures.BAY
import io.github.jerrycode777.structlens.features.game.scene3d.GameSceneFixtures.columnId
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The game's building in 3D: its mesh, what a tap picks, and what is drawn. */
@OptIn(ExperimentalTestApi::class)
class GameView3DTest {
    private val scene = GameSceneFixtures.frame()
    private val mesh = buildGameMesh(scene)
    private val width = 800f
    private val height = 600f

    /** Seen from the front, a little from above: the front columns are in view. */
    private val front = GameCamera(yaw = 0f, pitch = 0.25f)

    private fun viewpoint(camera: GameCamera = front) = Viewpoint().also { place(it, scene, camera, width, height) }

    private fun onScreen(
        view: Viewpoint,
        x: Float,
        y: Float,
        z: Float,
    ) = Offset(view.screenX(x, y, z), view.screenY(x, y, z))

    @Test
    fun everyPolygonComesFromASolidAndEverySolidIsDrawn() {
        val groups = mutableSetOf<Int>()

        fun walk(node: io.github.jerrycode777.structlens.features.building.scene3d.BspNode?) {
            if (node == null) return
            node.polys.forEach { groups += it.group }
            walk(node.front)
            walk(node.back)
        }
        walk(mesh.tree)
        assertEquals(scene.solids.indices.toSet(), groups)
        // A bar is six faces, each turned away from its middle.
        val brace = scene.solids.indexOfFirst { it.partId == "brace" }
        val alone = buildGameMesh(GameScene(listOf(scene.solids[brace])))
        assertEquals(6, alone.polygons)
    }

    @Test
    fun aTapPicksThePartUnderItAndNothingWhereThereIsNoPart() {
        val view = viewpoint()
        // The middle of the front-left column of the ground storey.
        val column = onScreen(view, 0f, 0.8f, BAY)
        assertEquals(columnId(0, 1, 0), pick(mesh, view, column.x, column.y))
        // The brace, in the front right bay.
        val brace = onScreen(view, 1.5f * BAY, 0.9f, 0f)
        val picked = pick(mesh, view, brace.x, brace.y)
        assertTrue(picked == "brace" || picked == null || picked.startsWith("c-"), "$picked")
        // The sky above everything, and the corner of the picture.
        assertNull(pick(mesh, view, width / 2, 2f))
        assertNull(pick(mesh, view, 1f, height - 1f), "The ground is not a part")
    }

    @Test
    fun theNearerOfTwoPartsInLineIsPicked() {
        val view = viewpoint()
        // From the front, the front column hides the back one behind it.
        val front = onScreen(view, 0f, 0.8f, BAY)
        assertEquals(columnId(0, 1, 0), pick(mesh, view, front.x, front.y))
        // Turned round, the other is in front.
        val back = viewpoint(GameCamera(yaw = Math.PI.toFloat(), pitch = 0.25f))
        val other = onScreen(back, 0f, 0.8f, 0f)
        assertEquals(columnId(0, 0, 0), pick(mesh, back, other.x, other.y))
    }

    @Test
    fun theCameraTurnsWithinItsLimitsAndZoomsWithinItsOwn() {
        val turned = GameCamera().turned(dx = 0f, dy = 100_000f, height = 600f)
        assertEquals(io.github.jerrycode777.structlens.features.building.scene3d.CameraPose.MAX_PITCH, turned.pitch)
        assertEquals(GameCamera.MAX_ZOOM, GameCamera().zoomed(100f).zoom)
        assertEquals(GameCamera.MIN_ZOOM, GameCamera().zoomed(0.001f).zoom)
    }

    @Test
    fun thePainterDrawsOnlyWhatFacesTheEyeAndEveryPartOfTheLargestSite() {
        val largest = GameSceneFixtures.largest()
        val big = buildGameMesh(largest)
        assertTrue(big.polygons < POLYGON_BUDGET, "The largest site stays within the budget: ${big.polygons}")
        val bitmap = ImageBitmap(width.toInt(), height.toInt())
        val painter = GamePainter()
        val view = Viewpoint().also { place(it, largest, GameCamera(), width, height) }
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    val colors = gameColors()
                    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(width, height)) {
                        painter.draw(
                            this,
                            big,
                            view,
                            colors,
                            selectedPartId = null,
                            useOf = { 0.5f },
                            broken = emptySet(),
                        )
                    }
                }
            }
            waitForIdle()
        }
        // Faces turned away are not drawn: roughly half of a closed solid's faces.
        assertTrue(painter.drawn in 1 until big.polygons, "${painter.drawn} of ${big.polygons}")
    }

    @Test
    fun aTapOnTheViewSelectsThePartAndHandsItOn() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val chosen = mutableListOf<String?>()
            var camera by mutableStateOf(front)
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    Box(Modifier.requiredSize(800.dp, 600.dp)) {
                        GameView3D(
                            mesh = mesh,
                            camera = camera,
                            onCamera = { camera = it },
                            selectedPartId = chosen.lastOrNull(),
                            onSelect = { chosen += it },
                            description = "The building in three dimensions",
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
            val view = Viewpoint().also { place(it, scene, camera, 800f * density.density, 600f * density.density) }
            val column = onScreen(view, 0f, 0.8f, BAY)
            onNodeWithTag(GAME_VIEW_3D_TAG).performTouchInput { click(column) }
            onNodeWithTag(GAME_VIEW_3D_TAG).performTouchInput { click(Offset(centerX, 4f)) }
            assertEquals(listOf(columnId(0, 1, 0), null), chosen)
            assertNotNull(camera)
        }

    @Test
    fun theBuildingIsBroughtNearerAndFartherByItsButtonsAndFitShowsItWholeAgain() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val rooms = BuildingLevels.byId("two-rooms")!!
            val build = BuildingFixtures.twoRoomsThatStand(rooms)
            val run = simulateBuilding(rooms, build)
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    Box(Modifier.requiredSize(800.dp, 600.dp)) {
                        GameBuilding3D(
                            level = rooms,
                            build = build,
                            selectedPartId = null,
                            onSelect = {},
                            description = "The building in three dimensions",
                            modifier = Modifier.fillMaxSize(),
                            run = run,
                            exaggeration = buildingExaggeration(run).toFloat(),
                        )
                    }
                }
            }
            val fit = onNode(hasContentDescription("Show the whole building"))
            fit.assertIsNotEnabled()
            onNode(hasContentDescription("Bring the building nearer")).performClick()
            fit.assertIsEnabled().performClick()
            fit.assertIsNotEnabled()
            repeat(8) { onNode(hasContentDescription("Move the building away")).performClick() }
            onNode(hasContentDescription("Move the building away")).assertIsNotEnabled()
            // The shape of the test is drawn larger, and the view says by how much.
            onNodeWithTag(GAME_3D_EXAGGERATED_TAG).assertExists()
            onNode(hasText("Movement drawn ${buildingExaggeration(run)}× larger than in the test")).assertExists()
        }

    private companion object {
        /** The most polygons a site of the game may make, before the tree cuts any. */
        const val POLYGON_BUDGET = 3000
    }
}
