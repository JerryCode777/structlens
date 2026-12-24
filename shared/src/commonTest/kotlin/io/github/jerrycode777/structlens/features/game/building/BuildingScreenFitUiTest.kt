package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.buildingLevelText
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertTrue

/** Nothing of the building screen's header sits past the window's edge, at any width from a small desktop to a large one. */
@OptIn(ExperimentalTestApi::class)
class BuildingScreenFitUiTest {
    private fun ComposeUiTest.showAt(
        width: Int,
        height: Int,
        language: AppLanguage,
    ) {
        val level = BuildingLevels.all.first()
        // The test window is about a thousand pixels wide: the screen is laid out at [width] dp and drawn smaller.
        val scale = minOf(1000f / width, 700f / height)
        setContentIn(language) {
            CompositionLocalProvider(LocalDensity provides Density(scale)) {
                Box(Modifier.requiredSize(width.dp, height.dp).testTag("root")) {
                    BuildingPlanScreen(
                        level,
                        buildingLevelText(level, language.content).title,
                        onBack = {},
                        initialBuild = BuildingFixtures.frame(level),
                        reducedMotion = true,
                    )
                }
            }
        }
        waitForIdle()
        if (language ==
            AppLanguage.SPANISH
        ) {
            onNode(hasText("Aceptar el encargo")).performClick()
        } else {
            onNode(hasText("Take the job")).performClick()
        }
        waitForIdle()
    }

    private fun ComposeUiTest.assertInside(tag: String) {
        val root = onNode(hasTestTag("root")).fetchSemanticsNode().boundsInRoot
        val node = onNode(hasTestTag(tag)).fetchSemanticsNode().boundsInRoot
        assertTrue(
            node.left >= root.left && node.right <= root.right && node.top >= root.top,
            "$tag $node lies outside $root",
        )
    }

    private fun check(
        width: Int,
        height: Int,
        language: AppLanguage,
    ) = runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
        showAt(width, height, language)
        assertInside(BUILDING_BUDGET_TAG)
        assertInside(BUILDING_HISTORY_TAG)
    }

    @Test
    fun theHeaderFitsAThousandWide() = check(1000, 700, AppLanguage.SPANISH)

    @Test
    fun theHeaderFitsTwelveEightyWide() = check(1280, 800, AppLanguage.SPANISH)

    @Test
    fun theHeaderFitsSixteenHundredWide() = check(1600, 900, AppLanguage.ENGLISH)

    @Test
    fun theHeaderFitsAPhone() = check(400, 740, AppLanguage.SPANISH)
}
