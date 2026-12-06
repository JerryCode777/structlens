package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.features.game.TUTORIAL_LINE_TAG
import io.github.jerrycode777.structlens.features.game.TUTORIAL_SKIP_TAG
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class BuildingTutorialUiTest {
    private var done = 0
    private var skipped = 0
    private val guide = BuildingGuide.fromCore(Language.ENGLISH, "")

    private fun ComposeUiTest.show() {
        setContentIn(AppLanguage.ENGLISH) {
            Box(Modifier.requiredSize(1000.dp, 720.dp)) {
                BuildingTutorialScreen(
                    onDone = { done++ },
                    onSkip = { skipped++ },
                    reducedMotion = true,
                    playerName = "Ana",
                )
            }
        }
        waitForIdle()
        // The firm greets the player by name before the first step.
        onNode(hasTestTag(BUILDING_WELCOME_TAG) and hasAnyDescendant(hasText("Ana", substring = true))).assertExists()
        onNode(hasText("Start")).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.says(text: String) =
        onNode(hasTestTag(TUTORIAL_LINE_TAG) and hasText(text.take(30), substring = true)).assertExists()

    @Test
    fun coresFirstDayIsPlayedThroughByTapsToAStandingBuildingSeenIn3d() =
        runComposeUiTest {
            show()
            playTheTutorial(
                guide,
                eachStep = { step -> if (step !is BuildingGuideStep.Look3d && step.line.isNotEmpty()) says(step.line) },
                finish = { onNode(hasText("Next level")).performClick() },
            )
            assertEquals(1, done)
            assertEquals(0, skipped)
        }

    @Test
    fun theTutorialCanBeLeftAtAnyStep() =
        runComposeUiTest {
            show()
            onNode(hasTestTag(TUTORIAL_SKIP_TAG)).performClick()
            waitForIdle()
            assertEquals(1, skipped)
        }
}
