package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.SlabType
import io.github.jerrycode777.structlens.features.game.GAME_TEST_TAG
import io.github.jerrycode777.structlens.features.game.TUTORIAL_LINE_TAG
import io.github.jerrycode777.structlens.features.game.TUTORIAL_SKIP_TAG
import io.github.jerrycode777.structlens.features.game.cell
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class BuildingTutorialUiTest {
    private var done = 0
    private var skipped = 0
    private val guide = BuildingGuide.fromCore(Language.ENGLISH, "")
    private val grid = guide.level.grid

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

    private fun ComposeUiTest.tapOn(
        tag: String,
        point: Offset,
    ) {
        onNode(hasTestTag(tag)).performTouchInput { click(point) }
        waitForIdle()
    }

    private fun ComposeUiTest.plan(
        x: Float,
        y: Float,
    ) = tapOn(PLAN_STAGE_TAG, onNode(hasTestTag(PLAN_STAGE_TAG)).fetchSemanticsNode().config[PlanViewKey].cell(x, y))

    private fun ComposeUiTest.frame(
        x: Float,
        y: Float,
    ) = tapOn(
        ELEVATION_STAGE_TAG,
        onNode(hasTestTag(ELEVATION_STAGE_TAG)).fetchSemanticsNode().config[ElevationViewKey].cell(x, y),
    )

    private fun nameOf(tool: BuildingTool): String =
        when (tool) {
            is BuildingTool.Column -> if (tool.type == PartType.LIGHT_COLUMN) "Light column" else "Heavy column"
            is BuildingTool.Beam -> if (tool.type == PartType.LIGHT_BEAM) "Light beam" else "Heavy beam"
            is BuildingTool.Slab -> if (tool.type == SlabType.THIN_SLAB) "Thin slab" else "Thick slab"
            else -> error("Not in the tutorial: $tool")
        }

    @Test
    fun coresFirstDayIsPlayedThroughByTapsToAStandingBuildingSeenIn3d() =
        runComposeUiTest {
            show()
            for (step in guide.steps) {
                if (step !is BuildingGuideStep.Look3d && step.line.isNotEmpty()) says(step.line)
                when (step) {
                    is BuildingGuideStep.Pick -> {
                        onNode(
                            hasContentDescription("Build with: ${nameOf(step.tool)}", substring = true),
                        ).performClick()
                    }

                    is BuildingGuideStep.OpenFrame -> {
                        onNode(hasTestTag(BUILDING_LINE_TAG + step.frame.id)).performClick()
                    }

                    is BuildingGuideStep.Place -> {
                        val part = step.part
                        if (part is BuildingPart.Beam && step.inFrame) {
                            val along = grid.along(part.line)
                            frame((along[part.bay] + along[part.bay + 1]) / 2f, grid.heightOf(part.level).toFloat())
                        } else {
                            val at = grid.pointOf(part)
                            plan(at.x, at.y)
                        }
                    }

                    is BuildingGuideStep.Test -> {
                        onNode(hasTestTag(GAME_TEST_TAG)).performClick()
                    }

                    is BuildingGuideStep.KeepBuilding -> {
                        onNode(hasText("Keep building")).performClick()
                    }

                    is BuildingGuideStep.Look3d -> {
                        onNode(hasTestTag(BUILDING_TAB_3D_TAG)).performClick()
                    }

                    is BuildingGuideStep.Finish -> {
                        onNode(hasText("Next level")).performClick()
                    }

                    is BuildingGuideStep.Take -> {
                        error("Core's tutorial swaps, it does not take")
                    }
                }
                waitForIdle()
            }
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
