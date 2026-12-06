package io.github.jerrycode777.structlens.features.game

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartType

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

private const val LIFT_BY = 0.25f
