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

/*
 * What the hand of the tutorial needs from the screens around the site: where the things it points
 * at are, and the hand itself. The tutorial's steps are in building/BuildingTutorial.kt.
 */

internal const val TUTORIAL_LINE_TAG = "game-tutorial-line"
internal const val TUTORIAL_SKIP_TAG = "game-tutorial-skip"

/** What the hand of the tutorial points at on the screen around the site. */
internal sealed interface TutorialTarget {
    data object Test : TutorialTarget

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
