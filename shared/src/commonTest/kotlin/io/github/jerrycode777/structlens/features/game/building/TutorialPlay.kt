package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.SlabType
import io.github.jerrycode777.structlens.features.game.GAME_TEST_TAG
import io.github.jerrycode777.structlens.features.game.cell

/**
 * Plays the tutorial of [guide] as a player would, from its first step to its last: taps, and a drag from
 * column to column for a beam on the plan. Before each step [eachStep] checks what it says, and its Finish
 * step is left to [finish], which taps on as the caller needs. It begins at the first step [skipUntil]
 * (for a tutorial already played that far) and stops before the first step after it that is [stopAt].
 */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.playTheTutorial(
    guide: BuildingGuide,
    eachStep: (BuildingGuideStep) -> Unit = {},
    stopAt: (BuildingGuideStep) -> Boolean = { false },
    skipUntil: (BuildingGuideStep) -> Boolean = { true },
    finish: () -> Unit = {},
) {
    val grid = guide.level.grid

    fun tapOn(
        tag: String,
        point: Offset,
    ) {
        onNode(hasTestTag(tag)).performTouchInput { click(point) }
        waitForIdle()
    }

    fun plan(
        x: Float,
        y: Float,
    ) = tapOn(PLAN_STAGE_TAG, onNode(hasTestTag(PLAN_STAGE_TAG)).fetchSemanticsNode().config[PlanViewKey].cell(x, y))

    fun frame(
        x: Float,
        y: Float,
    ) = tapOn(
        ELEVATION_STAGE_TAG,
        onNode(hasTestTag(ELEVATION_STAGE_TAG)).fetchSemanticsNode().config[ElevationViewKey].cell(x, y),
    )

    fun planDrag(
        from: Offset,
        to: Offset,
    ) {
        val view = onNode(hasTestTag(PLAN_STAGE_TAG)).fetchSemanticsNode().config[PlanViewKey]
        onNode(hasTestTag(PLAN_STAGE_TAG)).performTouchInput {
            swipe(view.cell(from.x, from.y), view.cell(to.x, to.y), durationMillis = 300)
        }
        waitForIdle()
    }
    val from = guide.steps.indexOfFirst(skipUntil)
    for ((index, step) in guide.steps.withIndex()) {
        if (index < from) continue
        if (index > from && stopAt(step)) return
        eachStep(step)
        when (step) {
            is BuildingGuideStep.Pick -> {
                onNode(hasContentDescription("Build with: ${nameOf(step.tool)}", substring = true)).performClick()
            }

            is BuildingGuideStep.OpenFrame -> {
                onNode(hasTestTag(BUILDING_LINE_TAG + step.frame.id)).performClick()
            }

            is BuildingGuideStep.Place -> {
                val part = step.part
                if (part is BuildingPart.Beam && step.inFrame) {
                    val along = grid.along(part.line)
                    frame((along[part.bay] + along[part.bay + 1]) / 2f, grid.heightOf(part.level).toFloat())
                } else if (step.inFrame && (part is BuildingPart.Wall || part is BuildingPart.Brace)) {
                    // The middle of the panel: a brace tapped there rises.
                    val (line, bay, storey) =
                        when (part) {
                            is BuildingPart.Wall -> Triple(part.line, part.bay, part.storey)
                            else -> (part as BuildingPart.Brace).let { Triple(it.line, it.bay, it.storey) }
                        }
                    val along = grid.along(line)
                    frame((along[bay] + along[bay + 1]) / 2f, grid.heightOf(storey) + grid.storeys[storey] / 2f)
                } else if (part is BuildingPart.Beam) {
                    val (from, to) = grid.beamEnds(part)
                    planDrag(from, to)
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
                finish()
            }

            is BuildingGuideStep.Take -> {
                error("Core's tutorial swaps, it does not take")
            }
        }
        waitForIdle()
    }
}

private fun nameOf(tool: BuildingTool): String =
    when (tool) {
        is BuildingTool.Column -> if (tool.type == PartType.LIGHT_COLUMN) "Light column" else "Heavy column"
        is BuildingTool.Beam -> if (tool.type == PartType.LIGHT_BEAM) "Light beam" else "Heavy beam"
        is BuildingTool.Slab -> if (tool.type == SlabType.THIN_SLAB) "Thin slab" else "Thick slab"
        BuildingTool.Brace -> "Brace"
        BuildingTool.Wall -> "Wall"
        else -> error("Not in the tutorial: $tool")
    }
