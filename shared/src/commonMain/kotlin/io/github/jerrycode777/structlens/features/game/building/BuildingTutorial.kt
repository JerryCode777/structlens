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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingGrid
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.BuildingTutorial
import io.github.jerrycode777.structlens.core.game.BuildingView
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.TutorialAction
import io.github.jerrycode777.structlens.core.game.samePartAs
import io.github.jerrycode777.structlens.designsystem.QuietButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.game.GameColors
import io.github.jerrycode777.structlens.features.game.GameType
import io.github.jerrycode777.structlens.features.game.TUTORIAL_LINE_TAG
import io.github.jerrycode777.structlens.features.game.TUTORIAL_SKIP_TAG
import io.github.jerrycode777.structlens.features.game.drawHand
import io.github.jerrycode777.structlens.features.game.gameColors
import io.github.jerrycode777.structlens.features.game.signboard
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

    /** Done when the frame of [line] is the one shown. */
    data class OpenFrame(
        override val line: String,
        val frame: FrameLine,
    ) : BuildingGuideStep

    /** Done when [tool] is in hand. */
    data class Pick(
        override val line: String,
        val tool: BuildingTool,
    ) : BuildingGuideStep

    /** Done when the build holds [part], the same kind and type in the same place; in the plan, or in the frame of its line when [inFrame]. */
    data class Place(
        override val line: String,
        val part: BuildingPart,
        val inFrame: Boolean = false,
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
    val frame: FrameLine? = null,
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
            is BuildingGuideStep.OpenFrame -> state.frame == step.frame

            is BuildingGuideStep.Pick -> state.tool == step.tool

            is BuildingGuideStep.Place -> state.build.parts.any { it.samePartAs(step.part) }

            is BuildingGuideStep.Take -> state.build.parts.none { it.samePartAs(step.part) }

            is BuildingGuideStep.Test -> state.tested

            // Told by the screen when the player leaves the result; never done by the state alone.
            is BuildingGuideStep.KeepBuilding, is BuildingGuideStep.Finish -> false

            is BuildingGuideStep.Look3d -> state.shown3d
        }

    companion object {
        /**
         * Core's tutorial ([BuildingTutorial]) on the training building, step by step for the hand: for each
         * step that builds, the piece to take, then each part: in the plan (a beam there drawn from column to
         * column), or, for a beam, a wall or a brace of a step done in the elevation, in the frame of its line
         * once that frame is opened; for each test, Test, then what it showed. A part that takes the place
         * of one already there is built over it. Core's own words, all but [look3d].
         */
        fun fromCore(
            language: Language,
            look3d: String,
        ): BuildingGuide {
            val steps = mutableListOf<BuildingGuideStep>()
            var shows: String? = null
            for (step in BuildingTutorial.steps) {
                val words = BuildingTutorial.text(step, language)
                when (step.action) {
                    TutorialAction.BUILD -> {
                        val inFrame = step.view == BuildingView.ELEVATION
                        for ((tool, parts) in step.parts.groupBy { toolFor(it) }) {
                            steps += BuildingGuideStep.Pick(words.ask, tool)
                            for (part in parts) {
                                val line = if (inFrame) frameLineOf(part) else null
                                if (line != null) steps += BuildingGuideStep.OpenFrame(words.ask, line)
                                steps += BuildingGuideStep.Place(words.ask, part, inFrame = line != null)
                            }
                        }
                    }

                    TutorialAction.TEST -> {
                        steps += BuildingGuideStep.Test(words.ask, words.ask)
                        if (step.outcome == RunOutcome.STANDS) {
                            shows = words.shows
                        } else {
                            steps += BuildingGuideStep.KeepBuilding(words.shows)
                        }
                    }
                }
            }
            steps += BuildingGuideStep.Look3d(look3d)
            steps += BuildingGuideStep.Finish(shows ?: look3d)
            return BuildingGuide(BuildingTutorial.level, BuildingBuild(), steps, startTool = BuildingTool.Remove)
        }

        /** The line whose frame shows [part] as its own: a beam's, a wall's or a brace's; null for a column or a slab. */
        private fun frameLineOf(part: BuildingPart): FrameLine? =
            when (part) {
                is BuildingPart.Beam -> part.line
                is BuildingPart.Wall -> part.line
                is BuildingPart.Brace -> part.line
                is BuildingPart.Column, is BuildingPart.Slab -> null
            }

        /** The tool that builds [part]. */
        private fun toolFor(part: BuildingPart): BuildingTool =
            when (part) {
                is BuildingPart.Column -> BuildingTool.Column(part.type)
                is BuildingPart.Beam -> BuildingTool.Beam(part.type)
                is BuildingPart.Wall -> BuildingTool.Wall
                is BuildingPart.Brace -> BuildingTool.Brace
                is BuildingPart.Slab -> BuildingTool.Slab(part.type)
            }
    }
}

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

/** The two ends of [beam] on the plan, in cells: the hand drags from the first to the second. */
internal fun BuildingGrid.beamEnds(beam: BuildingPart.Beam): Pair<Offset, Offset> {
    val a = nodeOn(beam.line, beam.bay)
    val b = nodeOn(beam.line, beam.bay + 1)
    return Offset(xs[a.i].toFloat(), ys[a.j].toFloat()) to Offset(xs[b.i].toFloat(), ys[b.j].toFloat())
}

/**
 * The hand and the one line over the building screen. [at] is where the hand taps, in this layer's
 * own pixels, or null when nothing is to be tapped; with [from] the hand drags instead, from [from] to
 * [at], over the path it draws. With [still] the hand stands without moving. With [nudge], for a step
 * that has waited a while, a wide ring of light stands round the place the hand shows.
 */
@Composable
internal fun BuildingGuideLayer(
    line: String?,
    at: Offset?,
    still: Boolean,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    top: Dp = 0.dp,
    from: Offset? = null,
    nudge: Boolean = false,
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
        if (nudge && at != null) {
            val t = time?.value
            Canvas(Modifier.fillMaxSize().testTag(GUIDE_NUDGE_TAG)) {
                // A halo that breathes in and out round the place to tap; with less motion it stands still.
                val breath = t?.let { sin(it * TAU) * 0.5f + 0.5f } ?: 1f
                val centre = from ?: at
                drawCircle(colors.coin.copy(alpha = NUDGE_FILL), 56.dp.toPx() + breath * 8.dp.toPx(), centre)
                drawCircle(
                    colors.coinEdge,
                    56.dp.toPx() + breath * 8.dp.toPx(),
                    centre,
                    style = Stroke(4.dp.toPx()),
                )
            }
        }
        if (at != null && from != null) {
            val t = time?.value
            Canvas(Modifier.fillMaxSize().testTag(GUIDE_DRAG_TAG)) { drawDrag(from, at, t, colors) }
        } else if (at != null) {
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

/**
 * A drag shown by the hand: the path from [from] to [to] lit, a ring where it starts, and the hand
 * pressing at [from], sliding along to [to] and lifting there. At [t] null (less motion) the hand
 * rests at [from] over the whole path, with a mark at its end.
 */
private fun DrawScope.drawDrag(
    from: Offset,
    to: Offset,
    t: Float?,
    colors: GameColors,
) {
    val width = 6.dp.toPx()
    drawLine(colors.accent.copy(alpha = PATH_ALPHA), from, to, width, StrokeCap.Round)
    drawCircle(colors.accent, 7.dp.toPx(), from)
    drawCircle(colors.accent, 7.dp.toPx(), to, style = Stroke(3.dp.toPx()))
    if (t == null) {
        drawHand(from, 30.dp.toPx(), colors, lifted = false)
        return
    }
    // Pressed down at the start, sliding along, then lifted at the end before it starts again.
    val slid = ((t - PRESS_SHARE) / (SLIDE_END - PRESS_SHARE)).coerceIn(0f, 1f)
    val hand = from + (to - from) * slid
    if (slid > 0f) drawLine(colors.accent, from, hand, width, StrokeCap.Round)
    if (t < PRESS_SHARE) {
        val ring = t / PRESS_SHARE
        drawCircle(
            colors.accent.copy(alpha = (1f - ring) * RING_ALPHA),
            12.dp.toPx() + ring * 20.dp.toPx(),
            from,
            style = Stroke(4.dp.toPx()),
        )
    }
    drawHand(hand, 30.dp.toPx(), colors, lifted = t > SLIDE_END)
}

/** The tag of the hand's drag, while it shows one. */
internal const val GUIDE_DRAG_TAG = "building-guide-drag"
internal const val GUIDE_NUDGE_TAG = "building-guide-nudge"

private const val PRESS_SHARE = 0.2f
private const val SLIDE_END = 0.8f
private const val PATH_ALPHA = 0.5f
private const val HAND_MILLIS = 1_400
private const val NUDGE_FILL = 0.25f
private const val RING_ALPHA = 0.7f
private const val TAU = 6.2831855f
