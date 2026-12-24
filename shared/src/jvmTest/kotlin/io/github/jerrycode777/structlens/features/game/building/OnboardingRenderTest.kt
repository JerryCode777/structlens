package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.LocalSystemTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.SystemTheme
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.BuildingTutorial
import io.github.jerrycode777.structlens.core.game.buildingLevelText
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.game.GameMapScreen
import io.github.jerrycode777.structlens.features.game.MapBuilding
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Writes pictures of a new player's first day, to be looked at: the town with the senior's question and
 * the training site, and the tutorial at its wind and earthquake steps. It runs only when
 * STRUCTLENS_RENDER_DIR names a folder; otherwise it does nothing.
 */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class OnboardingRenderTest {
    private val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File)

    private fun shoot(
        width: Int,
        height: Int,
        language: AppLanguage,
        script: ComposeUiTest.() -> Unit,
        content: @Composable () -> Unit,
    ) = runDesktopComposeUiTest(width, height, testTimeout = UI_TEST_TIMEOUT) {
        setContentIn(language) {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalSystemTheme provides SystemTheme.Light) {
                StructLensTheme { Box(Modifier.requiredSize(width.dp, height.dp).testTag(SHOT)) { content() } }
            }
        }
        waitForIdle()
        script()
    }

    private fun ComposeUiTest.snap(name: String) {
        val out = checkNotNull(folder).also { it.mkdirs() }
        waitForIdle()
        ImageIO.write(onNode(hasTestTag(SHOT)).captureToImage().toAwtImage(), "png", File(out, "$name.png"))
    }

    @Test
    fun theTownAsksANewPlayerAboutTheTrainingSite() {
        if (folder == null) return
        for (language in AppLanguage.entries) {
            for ((name, size) in listOf("wide" to (1280 to 800), "phone" to (360 to 760))) {
                shoot(
                    size.first,
                    size.second,
                    language,
                    { snap("town-ask-training-$name-${language.name.lowercase()}") },
                ) {
                    GameMapScreen(
                        onBack = {},
                        wide = size.first >= 800,
                        buildings =
                            BuildingLevels.all.mapIndexed { index, level ->
                                MapBuilding(
                                    level = level,
                                    title = buildingLevelText(level, language.content).title,
                                    stars = 0,
                                    open = index == 0,
                                    xpNeeded = 10 * index,
                                    onOpen = {},
                                )
                            },
                        animated = false,
                        onTrainingSite = {},
                        onOwnHome = {},
                        onFreeSite = {},
                        freeSiteXpNeeded = 30,
                        askTraining = true,
                    )
                }
            }
        }
    }

    @Test
    fun theTutorialAtItsWindAndEarthquakeSteps() {
        if (folder == null) return
        // The helper that plays it taps by the English names of the tools.
        val guide = BuildingGuide.fromCore(Language.ENGLISH, "")

        fun shows(id: String) =
            BuildingTutorial.text(BuildingTutorial.steps.single { it.id == id }, Language.ENGLISH).shows
        val windResult: (BuildingGuideStep) -> Boolean = {
            it is BuildingGuideStep.KeepBuilding &&
                it.line == shows("wind-test")
        }
        val quakeResult: (BuildingGuideStep) -> Boolean = {
            it is BuildingGuideStep.KeepBuilding &&
                it.line == shows("quake-test")
        }
        val firstBrace: (BuildingGuideStep) -> Boolean = {
            it is BuildingGuideStep.Place &&
                it.part is BuildingPart.Brace
        }
        val firstWall: (
            BuildingGuideStep,
        ) -> Boolean = { it is BuildingGuideStep.Place && it.part is BuildingPart.Wall }
        shoot(1280, 800, AppLanguage.ENGLISH, {
            onNode(hasText("Start")).performClick()
            waitForIdle()
            // The wind test's result, the hand on the first brace, the earthquake's result, the hand on the
            // first wall, and the last test standing.
            playTheTutorial(guide, stopAt = windResult)
            snap("tutorial-wind-result")
            playTheTutorial(guide, stopAt = firstBrace, skipUntil = windResult)
            snap("tutorial-brace-step")
            playTheTutorial(guide, stopAt = quakeResult, skipUntil = firstBrace)
            snap("tutorial-quake-result")
            playTheTutorial(guide, stopAt = firstWall, skipUntil = quakeResult)
            snap("tutorial-wall-step")
            playTheTutorial(guide, stopAt = { it is BuildingGuideStep.Look3d }, skipUntil = firstWall)
            snap("tutorial-stands")
        }) {
            BuildingTutorialScreen(onDone = {}, onSkip = {}, reducedMotion = true, playerName = "Ana")
        }
    }

    private companion object {
        const val SHOT = "onboarding-shot"
    }
}
