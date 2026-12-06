package io.github.jerrycode777.structlens.features.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.drawscope.scale
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.features.plan.freehand.CanvasView
import kotlin.math.min

/** The view in which the whole of [level] is seen in [width] by [height] pixels, with its ground and some sky. */
internal fun fitView(
    level: GameLevel,
    width: Float,
    height: Float,
): CanvasView {
    val scale = min(width / (level.width + 2 * SIDE_ROOM), height / (level.height + SKY_ROOM + GROUND_ROOM))
    val centreX = level.width / 2f
    val centreY = (level.height + SKY_ROOM - GROUND_ROOM) / 2f
    return CanvasView(scale, width / 2f - centreX * scale, height / 2f + centreY * scale)
}

private const val SIDE_ROOM = 1.2f
private const val SKY_ROOM = 1.6f
private const val GROUND_ROOM = 1.1f
