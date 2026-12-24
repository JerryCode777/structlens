package io.github.jerrycode777.structlens.features.game.scene3d

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.InspectableValue
import androidx.compose.ui.platform.isDebugInspectorInfoEnabled
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The 3D view is drawn in a layer of its own, clipped to its bounds: a building brought near never
 * covers what stands next to the view (on Android it once covered the tray and the game's notice), and
 * a frame of a drag redraws the view alone, not the screen around it. The desktop clips a canvas by
 * itself and could not show the first; the layer is what both rest on, so it is what is checked.
 */
@OptIn(ExperimentalTestApi::class)
class GameView3DClipTest {
    @BeforeTest
    fun inspect() {
        isDebugInspectorInfoEnabled = true
    }

    @AfterTest
    fun stopInspecting() {
        isDebugInspectorInfoEnabled = false
    }

    @Test
    fun theViewIsALayerOfItsOwnClippedToItsBounds() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val level = BuildingLevels.byId("four-storeys")!!
            val mesh = buildGameMesh(buildingScene(level, BuildingFixtures.frame(level)))
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    GameView3D(
                        mesh = mesh,
                        camera = GameCamera(zoom = GameCamera.MAX_ZOOM),
                        onCamera = {},
                        selectedPartId = null,
                        onSelect = {},
                        description = "",
                        modifier = Modifier.requiredSize(300.dp, 200.dp),
                    )
                }
            }
            val modifiers =
                onNodeWithTag(GAME_VIEW_3D_TAG)
                    .fetchSemanticsNode()
                    .layoutInfo
                    .getModifierInfo()
                    .map { it.modifier }
            val clipped =
                modifiers.any { modifier ->
                    val value = modifier as? InspectableValue ?: return@any false
                    value.nameFallback == "clipToBounds" ||
                        value.inspectableElements.any { it.name == "clip" && it.value == true }
                }
            assertTrue(
                clipped,
                "a clipping layer among ${modifiers.map { (it as? InspectableValue)?.nameFallback ?: it }}",
            )
        }
}
