package io.github.jerrycode777.structlens.features.profile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals

/** The board screen with and without its own top row. */
@OptIn(ExperimentalTestApi::class)
class PlanBoardScreenTest {
    private fun ComposeUiTest.show(showBar: Boolean) {
        setContentIn(AppLanguage.ENGLISH) {
            StructLensTheme {
                Box(Modifier.requiredSize(720.dp, 720.dp)) {
                    PlanBoardScreen(
                        drawing = PlanFixtures.drawing,
                        onDrawingChange = {},
                        onBack = {},
                        showBar = showBar,
                    )
                }
            }
        }
    }

    private fun ComposeUiTest.count(text: String) =
        onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().size

    @Test
    fun byItselfTheBoardHasItsWayBackItsNameAndHowTheDrawingIsKept() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(showBar = true)

            onNode(hasContentDescription("Back")).assertExists()
            assertEquals(1, count("Saved as you draw."))
        }

    @Test
    fun underAnotherBarOnlyTheLineAboutHowTheDrawingIsKeptStays() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(showBar = false)

            assertEquals(0, onAllNodes(hasContentDescription("Back")).fetchSemanticsNodes().size)
            assertEquals(1, count("Saved as you draw."))
        }
}
