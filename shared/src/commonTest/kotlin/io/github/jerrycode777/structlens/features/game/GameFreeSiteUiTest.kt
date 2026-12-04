package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals

/** The free site: the level screen with the player's own test. */
@OptIn(ExperimentalTestApi::class)
class GameFreeSiteUiTest {
    private fun ComposeUiTest.show() {
        setContentIn(AppLanguage.ENGLISH) {
            StructLensTheme {
                Box(Modifier.requiredSize(1000.dp, 760.dp)) { GameFreeSiteScreen(onBack = {}, reducedMotion = true) }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.tap(
        x: Int,
        y: Int,
    ) {
        val at =
            onNode(
                hasTestTag(GAME_STAGE_TAG),
            ).fetchSemanticsNode().config[StageViewKey].cell(x.toFloat(), y.toFloat())
        onNode(hasTestTag(GAME_STAGE_TAG)).performTouchInput { click(at) }
        waitForIdle()
    }

    @Test
    fun aFreeSiteOpensOnItsSettingsAndItsSiteWithoutAClientOrAGoalCard() =
        runComposeUiTest {
            show()
            onNode(hasTestTag(FREE_SITE_SETTINGS_TAG)).assertExists()
            onNode(hasTestTag(CLIENT_DIALOGUE_TAG)).assertDoesNotExist()
            onNode(hasTestTag(GAME_TEST_TAG)).assertExists()
            onNode(hasContentDescription("Quake: 50% of the weight")).assertExists()
        }

    @Test
    fun aChangeOfTheTestKeepsTheBuildAndAChangeOfSizeStartsAnEmptySite() =
        runComposeUiTest {
            show()
            tap(0, 0)
            tap(0, 2)
            onNode(hasContentDescription("The site of the level, with 1 parts built")).assertExists()

            // People off: the same site, tested differently, and the column is still there.
            onNode(isToggleable()).assertIsOn().performClick()
            waitForIdle()
            onNode(isToggleable()).assertIsOff()
            onNode(hasContentDescription("The site of the level, with 1 parts built")).assertExists()

            onNode(hasText("Small") and hasClickAction()).performClick()
            waitForIdle()
            onNode(hasContentDescription("The site of the level, with 0 parts built")).assertExists()
            assertEquals(1, onAllNodes(hasText("Small")).fetchSemanticsNodes().size)
        }
}
