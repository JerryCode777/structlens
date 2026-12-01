package io.github.jerrycode777.structlens.features.building

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** The camera eases to where it is going, without overshooting: a view that bounces is hard to read. */
private val CameraSpring = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 90f)

/** Where the sketch is looked at from, as values that can be dragged, flung and eased. */
@Stable
internal class SketchView {
    val yaw = Animatable(SketchCamera.DEFAULT_YAW)
    val pitch = Animatable(SketchCamera.DEFAULT_PITCH)
    val zoom = Animatable(1f)

    val camera: SketchCamera
        get() = SketchCamera(yaw.value, pitch.value, zoom.value)

    suspend fun turnBy(
        yawDelta: Float,
        pitchDelta: Float = 0f,
    ) {
        yaw.snapTo(yaw.value + yawDelta)
        if (pitchDelta != 0f) {
            pitch.snapTo((pitch.value + pitchDelta).coerceIn(SketchCamera.MIN_PITCH, SketchCamera.MAX_PITCH))
        }
    }

    suspend fun zoomBy(factor: Float) {
        zoom.snapTo((zoom.value * factor).coerceIn(SketchCamera.MIN_ZOOM, SketchCamera.MAX_ZOOM))
    }

    /** Keeps turning after a fling and slows down, unless nothing may animate. */
    suspend fun fling(
        velocity: Float,
        animated: Boolean,
    ) {
        if (animated) yaw.animateDecay(velocity * ORBIT_PER_PIXEL, exponentialDecay(frictionMultiplier = 1.6f))
    }

    /** Turns the view until a surface with this yaw target is shown. */
    suspend fun turnTo(
        targetYaw: Float,
        animated: Boolean,
    ) {
        val target = SketchCamera.nearestTurn(yaw.value, targetYaw)
        if (animated) yaw.animateTo(target, CameraSpring) else yaw.snapTo(target)
    }

    suspend fun reset(animated: Boolean) {
        val home = SketchCamera.nearestTurn(yaw.value, SketchCamera.DEFAULT_YAW)
        if (animated) {
            coroutineScope {
                launch { yaw.animateTo(home, CameraSpring) }
                launch { pitch.animateTo(SketchCamera.DEFAULT_PITCH, CameraSpring) }
                launch { zoom.animateTo(1f, CameraSpring) }
            }
        } else {
            yaw.snapTo(home)
            pitch.snapTo(SketchCamera.DEFAULT_PITCH)
            zoom.snapTo(1f)
        }
    }
}
