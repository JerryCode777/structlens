package io.github.jerrycode777.structlens.features.game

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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GameStory
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartKind
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.Tutorial
import io.github.jerrycode777.structlens.core.game.TutorialAction
import io.github.jerrycode777.structlens.core.game.TutorialStep
import io.github.jerrycode777.structlens.core.game.TutorialText
import io.github.jerrycode777.structlens.designsystem.QuietButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.building.systemPrefersReducedMotion
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.game_tutorial_keep_building
import io.github.jerrycode777.structlens.resources.game_tutorial_pick_beam
import io.github.jerrycode777.structlens.resources.game_tutorial_pick_column
import io.github.jerrycode777.structlens.resources.game_tutorial_skip
import io.github.jerrycode777.structlens.resources.game_tutorial_try_again
import io.github.jerrycode777.structlens.resources.game_tutorial_watch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.sin

/*
 * The tutorial: the first level played with a hand that shows what to do next. It is the real level
 * screen and the real engine; nothing is a picture of the game. Each step says one short thing and
 * waits for the player to do it, and only that moves it on. The first test is made to fall on
 * purpose, so that the second, with the one change the hand shows, can stand.
 *
 * No AI takes part, and nothing of it is stored: it can be skipped, and played again from the
 * start.
 */

internal const val TUTORIAL_LINE_TAG = "game-tutorial-line"
internal const val TUTORIAL_SKIP_TAG = "game-tutorial-skip"

/** What the hand of the tutorial points at on the screen around the site. */
internal sealed interface TutorialTarget {
    /** A piece on the tray. */
    data class Tray(
        val type: PartType,
    ) : TutorialTarget

    data object Test : TutorialTarget

    data object Coins : TutorialTarget

    data object KeepBuilding : TutorialTarget

    data object Next : TutorialTarget

    /** A piece on a building's tray, by the key of its tool. */
    data class Tool(
        val key: String,
    ) : TutorialTarget

    /** The plan of a building, whose own view places a node or a bay on it. */
    data object Plan : TutorialTarget

    /** The way to a building in 3D: its tab or its chip. */
    data object ThreeD : TutorialTarget

    /** The chip that opens the frame of a line, by the line's id. */
    data class Line(
        val id: String,
    ) : TutorialTarget

    /** The elevation of a building, whose own view places a bay and a floor on it. */
    data object Frame : TutorialTarget
}

/** Where the hand is: dragging from one point of the grid to another, or tapping something around the site. */
internal sealed interface TutorialPointer {
    data class Drag(
        val from: GridPoint,
        val to: GridPoint,
    ) : TutorialPointer

    data class Tap(
        val target: TutorialTarget,
    ) : TutorialPointer
}

/** One step as the screen walks it: what it says, where the hand is, and what the player must do to move on. */
internal sealed interface GuideStep {
    val line: String
    val pointer: TutorialPointer?

    /** Done when the build holds a part like [part]: the same type between the same two points. */
    data class Build(
        override val line: String,
        val part: GamePart,
    ) : GuideStep {
        override val pointer: TutorialPointer get() = TutorialPointer.Drag(part.a, part.b)

        fun isIn(build: GameBuild): Boolean =
            build.parts.any { it.type == part.type && setOf(it.a, it.b) == setOf(part.a, part.b) }
    }

    /** Done when a piece of [type] is in hand. */
    data class Pick(
        override val line: String,
        val type: PartType,
    ) : GuideStep {
        override val pointer: TutorialPointer get() = TutorialPointer.Tap(TutorialTarget.Tray(type))
    }

    /** Done when a test starts. While the test plays, [watching] is said instead. */
    data class Test(
        override val line: String,
        val watching: String,
    ) : GuideStep {
        override val pointer: TutorialPointer get() = TutorialPointer.Tap(TutorialTarget.Test)
    }

    /** Said over a result that fell; done when the player goes back to building. */
    data class AfterFall(
        override val line: String,
    ) : GuideStep {
        override val pointer: TutorialPointer get() = TutorialPointer.Tap(TutorialTarget.KeepBuilding)
    }

    /**
     * Said over the last result. If it stood, [line] and the way on; if it did not, [again], and
     * going back to building returns to the step [retry].
     */
    data class Finish(
        override val line: String,
        val again: String,
        val retry: Int,
    ) : GuideStep {
        override val pointer: TutorialPointer get() = TutorialPointer.Tap(TutorialTarget.Next)
    }
}

/** The words the screen adds to the game's own words of a step: the ones about the hand and the screen. */
internal class GuideWords(
    val pick: (PartType) -> String,
    val watching: String,
    val keepBuilding: String,
    val tryAgain: String,
)

/** A level and the steps that teach it, as the screen walks them. */
internal class GameTutorial(
    val level: GameLevel,
    val steps: List<GuideStep>,
) {
    /** What the tutorial says while the test of the step before [index] plays. */
    fun watchingBefore(index: Int): String? =
        steps
            .take(index + 1)
            .filterIsInstance<GuideStep.Test>()
            .lastOrNull()
            ?.watching

    companion object {
        /**
         * The game's tutorial ([Tutorial], data of the game) as steps a hand can show: a piece is
         * picked from the tray before it is first built, a test that falls is followed by the way
         * back to building, and the last test by the way on. [text] gives the game's words of a step,
         * [words] the screen's own.
         */
        fun of(
            steps: List<TutorialStep>,
            level: GameLevel,
            text: (TutorialStep) -> TutorialText,
            words: GuideWords,
        ): GameTutorial {
            val guide = ArrayList<GuideStep>()
            var inHand = level.firstTool()
            var retry = 0
            val lastTest = steps.indexOfLast { it.action == TutorialAction.TEST }
            steps.forEachIndexed { index, step ->
                val said = text(step)
                when (step.action) {
                    TutorialAction.BUILD -> {
                        val part = step.part ?: return@forEachIndexed
                        if (part.type != inHand) {
                            guide += GuideStep.Pick(words.pick(part.type), part.type)
                            inHand = part.type
                        }
                        guide += GuideStep.Build(said.ask, part)
                    }

                    TutorialAction.TEST -> {
                        guide += GuideStep.Test(said.ask, words.watching)
                        if (index == lastTest) {
                            guide += GuideStep.Finish(said.shows, words.tryAgain, retry)
                        } else {
                            guide += GuideStep.AfterFall(said.shows + " " + words.keepBuilding)
                            // After a fall the player builds on from here; a last test that falls comes back here.
                            retry = guide.size
                            // The result's way back leaves the tool as it was: no pick is assumed.
                        }
                    }
                }
            }
            return GameTutorial(level, guide)
        }
    }
}

/** The game's tutorial in the words of [language], as the screen walks it. */
@Composable
internal fun rememberGameTutorial(language: Language): GameTutorial {
    val column = stringResource(Res.string.game_tutorial_pick_column)
    val beam = stringResource(Res.string.game_tutorial_pick_beam)
    val watching = stringResource(Res.string.game_tutorial_watch)
    val keepBuilding = stringResource(Res.string.game_tutorial_keep_building)
    val tryAgain = stringResource(Res.string.game_tutorial_try_again)
    return remember(language, column, beam, watching, keepBuilding, tryAgain) {
        val words =
            GuideWords(
                pick = { type -> if (type.kind == PartKind.BEAM) beam else column },
                watching = watching,
                keepBuilding = keepBuilding,
                tryAgain = tryAgain,
            )
        GameTutorial.of(Tutorial.steps, Tutorial.level, { Tutorial.text(it, language) }, words)
    }
}

/**
 * Where the step at [index] goes now that the level is [phase], [build] stands on the site, the
 * piece [inHand] is in hand and the last test ended in [lastOutcome]. Only the player's own doing
 * moves it: nothing here moves on with time.
 */
internal fun GameTutorial.advanced(
    index: Int,
    phase: TutorialPhase,
    build: GameBuild,
    inHand: GameTool,
    lastOutcome: RunOutcome?,
): Int {
    var at = index
    while (at < steps.size) {
        val next =
            when (val step = steps[at]) {
                is GuideStep.Build -> {
                    if (step.isIn(build)) at + 1 else at
                }

                is GuideStep.Pick -> {
                    if (inHand == GameTool.Build(step.type)) at + 1 else at
                }

                is GuideStep.Test -> {
                    if (phase != TutorialPhase.BUILDING) at + 1 else at
                }

                is GuideStep.AfterFall -> {
                    if (phase == TutorialPhase.BUILDING) at + 1 else at
                }

                is GuideStep.Finish -> {
                    // Back to building after a last test that did not stand: try the fix again.
                    if (phase == TutorialPhase.BUILDING && lastOutcome != RunOutcome.STANDS) step.retry else at
                }
            }
        if (next == at) return at
        at = next
    }
    return at
}

/** The moments of a level, as the tutorial needs to know them. */
internal enum class TutorialPhase { BUILDING, TESTING, TOLD }

/** Where the things the hand points at are on the screen, by what they are. Filled as they are laid out. */
internal val LocalTutorialTargets = compositionLocalOf<SnapshotStateMap<TutorialTarget, Rect>?> { null }

/** Tells the tutorial, if there is one, where this is on the screen. */
@Composable
internal fun Modifier.tutorialTarget(target: TutorialTarget): Modifier {
    val targets = LocalTutorialTargets.current ?: return this
    return onGloballyPositioned { targets[target] = it.boundsInRoot() }
}

/** Provides the place where the things the hand points at report their position. */
@Composable
internal fun ProvideTutorialTargets(
    active: Boolean,
    content: @Composable (SnapshotStateMap<TutorialTarget, Rect>?) -> Unit,
) {
    val targets = remember { mutableStateMapOf<TutorialTarget, Rect>() }
    if (!active) {
        content(null)
        return
    }
    CompositionLocalProvider(LocalTutorialTargets provides targets) { content(targets) }
}

/**
 * The hand of the tutorial and its one line, over the whole level screen. [origin] is where this
 * layer is on the screen, so the places of the targets, which are told from the screen's corner,
 * can be drawn here. With [still] the hand does not move: it stands where it would end.
 */
@Composable
internal fun TutorialLayer(
    step: GuideStep?,
    line: String?,
    targets: Map<TutorialTarget, Rect>,
    view: StageViewState,
    origin: Offset,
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
        val pointer = step?.pointer
        if (pointer != null) {
            val t = time?.value ?: 1f
            Canvas(Modifier.fillMaxSize()) {
                when (pointer) {
                    is TutorialPointer.Drag -> {
                        val from = view.view.cell(pointer.from.x.toFloat(), pointer.from.y.toFloat())
                        val to = view.view.cell(pointer.to.x.toFloat(), pointer.to.y.toFloat())
                        // The path, dotted, so the eye knows where the hand will go.
                        drawLine(
                            colors.accent.copy(alpha = PATH_ALPHA),
                            from,
                            to,
                            view.view.scale * PATH_WIDE,
                            StrokeCap.Round,
                            androidx.compose.ui.graphics.PathEffect
                                .dashPathEffect(floatArrayOf(12f, 10f)),
                        )
                        // Press, slide, lift, rest.
                        val slide = ((t - PRESS) / (LIFT - PRESS)).coerceIn(0f, 1f)
                        val at =
                            androidx.compose.ui.geometry
                                .lerp(from, to, slide * slide * (3f - 2f * slide))
                        val pressed = t in PRESS..LIFT
                        if (pressed) {
                            drawCircle(
                                colors.accent.copy(alpha = RING_ALPHA),
                                22.dp.toPx(),
                                at,
                                style = Stroke(4.dp.toPx()),
                            )
                        }
                        drawHand(at, 30.dp.toPx(), colors, lifted = !pressed)
                    }

                    is TutorialPointer.Tap -> {
                        val bounds = targets[pointer.target] ?: return@Canvas
                        val centre = bounds.center - origin
                        // A finger that taps and a ring that spreads from it.
                        val dip = (sin(t * TAU) * 0.5f + 0.5f)
                        val ring = (t * 2f) % 1f
                        drawCircle(
                            colors.accent.copy(alpha = (1f - ring) * RING_ALPHA),
                            12.dp.toPx() + ring * 26.dp.toPx(),
                            centre,
                            style = Stroke(4.dp.toPx()),
                        )
                        drawHand(centre + Offset(0f, dip * 8.dp.toPx()), 30.dp.toPx(), colors, lifted = dip > 0.5f)
                    }
                }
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
                    text = line,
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
 * A hand with its first finger out, its tip at [tip], [size] tall: drawn from a few round shapes in
 * the ink and the cream of the signs. Ours, and like no one's in particular.
 */
internal fun DrawScope.drawHand(
    tip: Offset,
    size: Float,
    colors: GameColors,
    lifted: Boolean,
) {
    val lift = if (lifted) Offset(0f, -size * LIFT_BY) else Offset.Zero
    val finger = tip + lift
    val knuckle = finger + Offset(size * 0.18f, size * 0.5f)
    val palm = finger + Offset(size * 0.42f, size * 0.85f)
    val ink = colors.ink
    val skin = colors.sign
    val line = size * 0.07f
    // Ink first, a little larger, then the cream inside it: an outlined shape.
    drawLine(ink, finger, knuckle, size * 0.3f + line * 2, StrokeCap.Round)
    drawCircle(ink, size * 0.38f + line, palm)
    drawLine(
        ink,
        palm + Offset(-size * 0.36f, -size * 0.05f),
        palm + Offset(-size * 0.55f, -size * 0.3f),
        size * 0.22f + line * 2,
        StrokeCap.Round,
    )
    drawLine(skin, finger, knuckle, size * 0.3f, StrokeCap.Round)
    drawCircle(skin, size * 0.38f, palm)
    drawLine(
        skin,
        palm + Offset(-size * 0.36f, -size * 0.05f),
        palm + Offset(-size * 0.55f, -size * 0.3f),
        size * 0.22f,
        StrokeCap.Round,
    )
    // The fold of the other fingers.
    drawLine(
        ink,
        palm + Offset(-size * 0.05f, -size * 0.25f),
        palm + Offset(size * 0.22f, -size * 0.12f),
        line,
        StrokeCap.Round,
    )
}

/**
 * The tutorial, played: the player's first day at the firm, on the training site with the hand. [onDone] when the player has seen it stand
 * and goes on; [onSkip] when they leave it before that. Opening it again starts it again.
 */
@Composable
fun GameTutorialScreen(
    onDone: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = systemPrefersReducedMotion(),
    playerName: String? = null,
) {
    val language = LocalAppLanguage.current.content
    val tutorial = rememberGameTutorial(language)
    // The tutorial is the player's first day at the firm: that is read first, then the hand shows the way.
    val firstDay = GameStory.firstDay(language, playerName)
    GameLevelScreen(
        level = tutorial.level,
        title = firstDay.title,
        brief = firstDay.line,
        onBack = onSkip,
        onResult = {},
        onNext = onDone,
        modifier = modifier,
        reducedMotion = reducedMotion,
        tutorial = tutorial,
        onSkipTutorial = onSkip,
    )
}

private const val HAND_MILLIS = 1_900
private const val PRESS = 0.15f
private const val LIFT = 0.75f
private const val LIFT_BY = 0.25f
private const val PATH_WIDE = 0.06f
private const val PATH_ALPHA = 0.55f
private const val RING_ALPHA = 0.6f
private const val TAU = 6.2831855f
