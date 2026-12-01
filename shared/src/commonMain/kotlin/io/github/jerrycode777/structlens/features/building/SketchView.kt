package io.github.jerrycode777.structlens.features.building

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatorMutex
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** The camera eases to where it is going, without overshooting: a view that bounces is hard to read. */
private val CameraSpring = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 90f)

/**
 * Where the sketch is looked at from, as values that can be dragged, flung and eased.
 *
 * A finger moves the view at once, with no coroutine in between, so a drag can never arrive late
 * and undo something that started after it. Whatever moves the view by itself (a fling, an ease
 * to a finding, a reset) runs one at a time, and the next one, or [stop], ends the one before.
 */
@Stable
internal class SketchView {
    var yaw by mutableFloatStateOf(SketchCamera.DEFAULT_YAW)
        private set
    var pitch by mutableFloatStateOf(SketchCamera.DEFAULT_PITCH)
        private set
    var zoom by mutableFloatStateOf(1f)
        private set

    private val moving = MutatorMutex()

    val camera: SketchCamera
        get() = SketchCamera(yaw, pitch, zoom)

    fun turnBy(
        yawDelta: Float,
        pitchDelta: Float = 0f,
    ) {
        yaw += yawDelta
        pitch = (pitch + pitchDelta).coerceIn(SketchCamera.MIN_PITCH, SketchCamera.MAX_PITCH)
    }

    fun zoomBy(factor: Float) {
        zoom = (zoom * factor).coerceIn(SketchCamera.MIN_ZOOM, SketchCamera.MAX_ZOOM)
    }

    /** Ends whatever is moving the view by itself, where it is. A finger taking hold does this. */
    suspend fun stop() = moving.mutate {}

    /** Keeps turning after a fling at [velocity] pixels a second and slows down, unless nothing may animate. */
    suspend fun fling(
        velocity: Float,
        animated: Boolean,
    ) {
        if (!animated) return
        moving.mutate {
            AnimationState(initialValue = yaw, initialVelocity = velocity * ORBIT_PER_PIXEL)
                .animateDecay(exponentialDecay(frictionMultiplier = FLING_FRICTION)) { yaw = value }
        }
    }

    /** Turns the view, by the shortest way, until it is at [targetYaw]. */
    suspend fun turnTo(
        targetYaw: Float,
        animated: Boolean,
    ) = moving.mutate {
        val target = SketchCamera.nearestTurn(yaw, targetYaw)
        if (animated) animate(yaw, target, animationSpec = CameraSpring) { value, _ -> yaw = value } else yaw = target
    }

    suspend fun reset(animated: Boolean) =
        moving.mutate {
            val home = SketchCamera.nearestTurn(yaw, SketchCamera.DEFAULT_YAW)
            if (animated) {
                coroutineScope {
                    launch { animate(yaw, home, animationSpec = CameraSpring) { value, _ -> yaw = value } }
                    launch {
                        animate(pitch, SketchCamera.DEFAULT_PITCH, animationSpec = CameraSpring) { value, _ ->
                            pitch =
                                value
                        }
                    }
                    launch { animate(zoom, 1f, animationSpec = CameraSpring) { value, _ -> zoom = value } }
                }
            }
            // Exactly home, also after an ease that stopped a hair short of it.
            yaw = SketchCamera.DEFAULT_YAW
            pitch = SketchCamera.DEFAULT_PITCH
            zoom = 1f
        }

    private companion object {
        const val FLING_FRICTION = 1.6f
    }
}
