package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.StudioSolutions
import io.github.jerrycode777.structlens.core.game.buildingLevelText
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.game.GAME_TEST_TAG
import io.github.jerrycode777.structlens.features.game.LESSON_GOT_IT_TAG
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Writes pictures of the senior's hints, to be looked at: hint 2 lighting the part that broke first and
 * marking its line on the plan, hint 3 with the studio's solution drawn faint over the plan and a frame,
 * and the studio's solution beside a pass. It runs only when STRUCTLENS_RENDER_DIR names a folder;
 * otherwise it does nothing.
 */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class BuildingHintsRenderTest {
    private val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File)

    private fun render(
        level: BuildingLevel,
        build: BuildingBuild,
        language: AppLanguage = AppLanguage.ENGLISH,
        script: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(WIDE, LOW, testTimeout = UI_TEST_TIMEOUT) {
        val words = buildingLevelText(level, language.content)
        setContentIn(language) {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalSystemTheme provides SystemTheme.Light) {
                StructLensTheme {
                    Box(Modifier.requiredSize(WIDE.dp, LOW.dp).testTag(SHOT)) {
                        BuildingPlanScreen(
                            level = level,
                            title = words.title,
                            onBack = {},
                            brief = words.goal,
                            lesson = words.lesson,
                            hint = words.hint,
                            onNext = {},
                            initialBuild = build,
                            reducedMotion = true,
                        )
                    }
                }
            }
        }
        waitForIdle()
        onNode(hasText(if (language == AppLanguage.SPANISH) "Aceptar el encargo" else "Take the job")).performClick()
        waitForIdle()
        script()
    }

    private fun ComposeUiTest.snap(name: String) {
        val out = checkNotNull(folder).also { it.mkdirs() }
        waitForIdle()
        ImageIO.write(onNode(hasTestTag(SHOT)).captureToImage().toAwtImage(), "png", File(out, "$name.png"))
    }

    private fun ComposeUiTest.press(tag: String) {
        onNode(hasTestTag(tag)).performScrollTo().performClick()
        waitForIdle()
    }

    @Test
    fun hintsOnALongRoomAndOnTheCornerShop() {
        if (folder == null) return
        for ((id, language) in listOf("first-beam" to AppLanguage.ENGLISH, "corner-shop" to AppLanguage.SPANISH)) {
            val level = BuildingLevels.byId(id)!!
            val name = "$id-${language.name.lowercase()}"
            render(level, BuildingFixtures.frame(level), language) {
                onNode(hasTestTag(GAME_TEST_TAG)).performClick()
                press(HINT_OFFER_TAG)
                press(HINT_OFFER_TAG)
                snap("hint-place-$name")
                press(HINT_OFFER_TAG)
                snap("hint-studio-$name")
                // The result put away: the studio's solution stays drawn faint over the plan and the frame.
                onNode(hasText(if (language == AppLanguage.SPANISH) "Seguir construyendo" else "Keep building"))
                    .performScrollTo()
                    .performClick()
                waitForIdle()
                snap("hint-ghost-$name")
            }
        }
    }

    @Test
    fun theStudiosSolutionBesideAPass() {
        if (folder == null) return
        val level = BuildingLevels.byId("corner-shop")!!
        render(level, StudioSolutions.of(level.id)!!) {
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            press(LESSON_GOT_IT_TAG)
            press(STUDIO_SEE_TAG)
            snap("studio-compare-corner-shop")
        }
    }

    private companion object {
        const val SHOT = "hints-shot"
        const val WIDE = 1280
        const val LOW = 800
    }
}
