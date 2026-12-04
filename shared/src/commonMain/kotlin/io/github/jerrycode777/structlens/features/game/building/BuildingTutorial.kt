package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingGrid
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.PlanBay
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.SlabType
import io.github.jerrycode777.structlens.designsystem.QuietButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.game.GameType
import io.github.jerrycode777.structlens.features.game.TUTORIAL_LINE_TAG
import io.github.jerrycode777.structlens.features.game.TUTORIAL_SKIP_TAG
import io.github.jerrycode777.structlens.features.game.drawHand
import io.github.jerrycode777.structlens.features.game.gameColors
import io.github.jerrycode777.structlens.features.game.signboard
import io.github.jerrycode777.structlens.features.plan.freehand.CanvasView
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.game_tutorial_skip
import org.jetbrains.compose.resources.stringResource
import kotlin.math.sin

/*
 * The game's tutorial on a building: one line of words and a hand that shows the next thing to do,
 * which moves on only when the player has done it. The steps are data, so the tutorial core writes
 * for the training building can take this script's place step for step.
 */

/** One step of the tutorial, and the line said while it waits. */
internal sealed interface BuildingGuideStep {
    val line: String

    /** Done when [tool] is in hand. */
    data class Pick(
        override val line: String,
        val tool: BuildingTool,
    ) : BuildingGuideStep

    /** Done when the build holds [part], the same kind and type in the same place. */
    data class Place(
        override val line: String,
        val part: BuildingPart,
    ) : BuildingGuideStep

    /** Done when the build no longer holds [part]. */
    data class Take(
        override val line: String,
        val part: BuildingPart,
    ) : BuildingGuideStep

    /** Done when a test starts; [watching] is said while it plays. */
    data class Test(
        override val line: String,
        val watching: String,
    ) : BuildingGuideStep

    /** Done when the player goes back to building after a test that did not stand. */
    data class KeepBuilding(
        override val line: String,
    ) : BuildingGuideStep

    /** Done when the building is shown in 3D. */
    data class Look3d(
        override val line: String,
    ) : BuildingGuideStep

    /** The last step: done when the player goes on. */
    data class Finish(
        override val line: String,
    ) : BuildingGuideStep
}

/** What the tutorial needs to know of the screen to tell whether a step is done. */
internal data class BuildingGuideState(
    val tool: BuildingTool,
    val build: BuildingBuild,
    val tested: Boolean,
    val shown3d: Boolean,
)

/** A tutorial: its level, the build it starts from, and its steps in order. */
internal class BuildingGuide(
    val level: BuildingLevel,
    val start: BuildingBuild,
    val steps: List<BuildingGuideStep>,
    /** What is in hand at first: not what the first step asks to pick, so that picking it is the player's. */
    val startTool: BuildingTool,
) {
    /** The step after [index] once [state] has done it, or [index] while it has not. Never goes back. */
    fun advanced(
        index: Int,
        state: BuildingGuideState,
    ): Int {
        var at = index
        while (at < steps.size && isDone(steps[at], state)) at++
        return at
    }

    private fun isDone(
        step: BuildingGuideStep,
        state: BuildingGuideState,
    ): Boolean =
        when (step) {
            is BuildingGuideStep.Pick -> state.tool == step.tool

            is BuildingGuideStep.Place -> step.part in state.build.parts

            is BuildingGuideStep.Take -> state.build.parts.none { it.id == step.part.id }

            is BuildingGuideStep.Test -> state.tested

            // Told by the screen when the player leaves the result; never done by the state alone.
            is BuildingGuideStep.KeepBuilding, is BuildingGuideStep.Finish -> false

            is BuildingGuideStep.Look3d -> state.shown3d
        }

    companion object {
        /**
         * The first day, scripted on the two rooms until core's training building comes: the plain frame
         * without line B, which the player builds; a test that falls; the one move that makes it stand
         * (a heavy beam on line B, the only single change that does in core's engine); a look in 3D.
         */
        fun firstDay(words: BuildingGuideWords): BuildingGuide {
            val level = BuildingLevels.byId("two-rooms") ?: BuildingLevels.all.first()
            val b1 = PlanNode(1, 0)
            val b2 = PlanNode(1, 1)
            val light = BuildingTool.Column(PartType.LIGHT_COLUMN)
            val lightBeam = BuildingTool.Beam(PartType.LIGHT_BEAM)
            val heavyBeam = BuildingTool.Beam(PartType.HEAVY_BEAM)
            val slab = BuildingTool.Slab(SlabType.THIN_SLAB)
            val first = partFor(light, PlanTarget.Node(b1), 0)!!
            val second = partFor(light, PlanTarget.Node(b2), 0)!!
            val beam = beamsBetween(b1, b2, 1, PartType.LIGHT_BEAM).single()
            val heavy = beamsBetween(b1, b2, 1, PartType.HEAVY_BEAM).single()
            val floor = partFor(slab, PlanTarget.Bay(PlanBay(0, 0)), 0)!!
            val start = plainFrameWithoutLineB(level)
            return BuildingGuide(
                level,
                start,
                listOf(
                    BuildingGuideStep.Pick(words.pickColumn, light),
                    BuildingGuideStep.Place(words.placeFirst, first),
                    BuildingGuideStep.Place(words.placeSecond, second),
                    BuildingGuideStep.Pick(words.pickBeam, lightBeam),
                    BuildingGuideStep.Place(words.placeBeam, beam),
                    BuildingGuideStep.Pick(words.pickSlab, slab),
                    BuildingGuideStep.Place(words.placeSlab, floor),
                    BuildingGuideStep.Test(words.test, words.watch),
                    BuildingGuideStep.KeepBuilding(words.afterFall),
                    BuildingGuideStep.Pick(words.pickRemove, BuildingTool.Remove),
                    BuildingGuideStep.Take(words.takeBeam, beam),
                    BuildingGuideStep.Pick(words.pickHeavy, heavyBeam),
                    BuildingGuideStep.Place(words.placeHeavy, heavy),
                    BuildingGuideStep.Test(words.testAgain, words.watch),
                    BuildingGuideStep.Look3d(words.look3d),
                    BuildingGuideStep.Finish(words.finish),
                ),
                startTool = lightBeam,
            )
        }

        /** Every column, beam and slab of [level], light and thin, except line B's and the slab beside it on its left. */
        private fun plainFrameWithoutLineB(level: BuildingLevel): BuildingBuild {
            val grid = level.grid
            val lineB = FrameLine(Axis.Y, 1)
            val parts = mutableListOf<BuildingPart>()
            for (i in grid.xs.indices) {
                for (j in grid.ys.indices) {
                    if (i == lineB.index) continue
                    parts += partFor(BuildingTool.Column(PartType.LIGHT_COLUMN), PlanTarget.Node(PlanNode(i, j)), 0)!!
                }
            }
            for (line in grid.lines) {
                if (line == lineB) continue
                for (bay in 0 until grid.baysOn(line)) {
                    parts += BuildingPart.Beam(beamId(line, bay, 1), line, bay, 1, PartType.LIGHT_BEAM)
                }
            }
            for (bay in grid.allBaysOf()) {
                if (bay == PlanBay(0, 0)) continue
                parts += partFor(BuildingTool.Slab(SlabType.THIN_SLAB), PlanTarget.Bay(bay), 0)!!
            }
            return BuildingBuild(parts)
        }

        private fun BuildingGrid.allBaysOf(): List<PlanBay> =
            (0 until ys.size - 1).flatMap { j -> (0 until xs.size - 1).map { i -> PlanBay(i, j) } }
    }
}

/** The tutorial's lines, in the language of the app. */
internal data class BuildingGuideWords(
    val pickColumn: String,
    val placeFirst: String,
    val placeSecond: String,
    val pickBeam: String,
    val placeBeam: String,
    val pickSlab: String,
    val placeSlab: String,
    val test: String,
    val watch: String,
    val afterFall: String,
    val pickRemove: String,
    val takeBeam: String,
    val pickHeavy: String,
    val placeHeavy: String,
    val testAgain: String,
    val look3d: String,
    val finish: String,
)

/** Where on the plan, in cells, a part is pointed at: a column at its node, a beam or a wall at the middle of its side, a slab in its bay. */
internal fun BuildingGrid.pointOf(part: BuildingPart): Offset =
    when (part) {
        is BuildingPart.Column -> {
            Offset(xs[part.at.i].toFloat(), ys[part.at.j].toFloat())
        }

        is BuildingPart.Beam, is BuildingPart.Wall, is BuildingPart.Brace -> {
            val (line, bay) =
                when (part) {
                    is BuildingPart.Beam -> part.line to part.bay
                    is BuildingPart.Wall -> part.line to part.bay
                    else -> (part as BuildingPart.Brace).line to part.bay
                }
            val a = nodeOn(line, bay)
            val b = nodeOn(line, bay + 1)
            Offset((xs[a.i] + xs[b.i]) / 2f, (ys[a.j] + ys[b.j]) / 2f)
        }

        is BuildingPart.Slab -> {
            Offset((xs[part.bay.i] + xs[part.bay.i + 1]) / 2f, (ys[part.bay.j] + ys[part.bay.j + 1]) / 2f)
        }
    }

/** Where the hand points on the plan for a beam begun at [anchor]: its first end, then its far one. */
internal fun BuildingGrid.beamPoint(
    beam: BuildingPart.Beam,
    anchor: PlanNode?,
): Offset {
    val a = nodeOn(beam.line, beam.bay)
    val b = nodeOn(beam.line, beam.bay + 1)
    val at = if (anchor == a) b else a
    return Offset(xs[at.i].toFloat(), ys[at.j].toFloat())
}

/** The plan's view on screen, for the hand: where the plan is, and how its cells are shown in it. */
internal data class PlanPlace(
    val origin: Offset,
    val view: CanvasView,
)

/**
 * The hand and the one line over the building screen. [at] is where the hand taps, in this layer's
 * own pixels, or null when nothing is to be tapped. With [still] the hand stands without moving.
 */
@Composable
internal fun BuildingGuideLayer(
    line: String?,
    at: Offset?,
    still: Boolean,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    top: Dp = 0.dp,
) {
    val colors = gameColors()
    val time =
        if (still) {
            null
        } else {
            rememberInfiniteTransition(label = "hand").animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(HAND_MILLIS, easing = LinearEasing), RepeatMode.Restart),
                label = "hand-time",
            )
        }
    Box(modifier.fillMaxSize()) {
        if (at != null) {
            val t = time?.value ?: 1f
            Canvas(Modifier.fillMaxSize()) {
                // A finger that taps and a ring that spreads from it.
                val dip = sin(t * TAU) * 0.5f + 0.5f
                val ring = (t * 2f) % 1f
                drawCircle(
                    colors.accent.copy(alpha = (1f - ring) * RING_ALPHA),
                    12.dp.toPx() + ring * 26.dp.toPx(),
                    at,
                    style = Stroke(4.dp.toPx()),
                )
                drawHand(at + Offset(0f, dip * 8.dp.toPx()), 30.dp.toPx(), colors, lifted = dip > 0.5f)
            }
        }
        if (line != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = top, start = Spacing.Sm, end = Spacing.Sm)
                        .widthIn(max = 560.dp)
                        .signboard()
                        .padding(start = Spacing.Md, end = Spacing.Xs, top = Spacing.Xs, bottom = Spacing.Xs),
            ) {
                Text(
                    line,
                    style = GameType.body(),
                    color = colors.signText,
                    modifier = Modifier.weight(1f, fill = false).testTag(TUTORIAL_LINE_TAG),
                )
                QuietButton(
                    text = stringResource(Res.string.game_tutorial_skip),
                    onClick = onSkip,
                    contentColor = colors.signTextSoft,
                    modifier = Modifier.testTag(TUTORIAL_SKIP_TAG),
                )
            }
        }
    }
}

private const val HAND_MILLIS = 1_400
private const val RING_ALPHA = 0.7f
private const val TAU = 6.2831855f
