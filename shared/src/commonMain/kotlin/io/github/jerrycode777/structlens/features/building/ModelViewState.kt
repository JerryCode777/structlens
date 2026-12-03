package io.github.jerrycode777.structlens.features.building

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatorMutex
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.jerrycode777.structlens.features.building.scene3d.CameraPose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * How the 3D model is being looked at: where the camera is, and which of its views is on. A screen
 * that wants to open the model in a given view, or to know which finding is selected on it, makes
 * one with [rememberModelViewState] and hands it to [BuildingModel3d].
 *
 * A finger moves the camera at once, with no coroutine in between. Whatever moves it by itself (a
 * fling, the slow turn when the view opens, a reset) runs one at a time, and the next one, or a
 * finger, ends the one before.
 */
@Stable
class ModelViewState(
    exploded: Boolean = false,
    cutAway: Boolean = false,
    lookInto: Int = 0,
    structureOnly: Boolean = false,
    painting: Boolean = false,
    selectedFindingId: String? = null,
) {
    /** True while the storeys are lifted apart. */
    var exploded by mutableStateOf(exploded)

    /** True while the roof and the storeys above [lookInto] are taken away. */
    var cutAway by mutableStateOf(cutAway)

    /** The storey looked into while [cutAway] is on, counted from 0 at the ground. */
    var lookInto by mutableIntStateOf(lookInto)

    /** True while only what carries the building is drawn solid. */
    var structureOnly by mutableStateOf(structureOnly)

    /** True while a tap on the model picks a surface to colour. */
    var painting by mutableStateOf(painting)

    /** The finding whose pin is selected, or null. */
    var selectedFindingId by mutableStateOf(selectedFindingId)

    internal var yaw by mutableFloatStateOf(DEFAULT_YAW)
        private set
    internal var pitch by mutableFloatStateOf(DEFAULT_PITCH)
        private set
    internal var zoom by mutableFloatStateOf(1f)
        private set
    internal var panX by mutableFloatStateOf(0f)
        private set
    internal var panY by mutableFloatStateOf(0f)
        private set
    internal var panZ by mutableFloatStateOf(0f)
        private set

    /** True once a finger or a mouse has handled the model: it then stops turning by itself. */
    internal var touched by mutableStateOf(false)

    /**
     * Whether the owner opened or folded the legend; null while they have not chosen, and the room
     * on screen decides. Kept here so the choice survives the whole-screen switch.
     */
    internal var legendChosen: Boolean? by mutableStateOf(null)

    /**
     * True once the model has been built up in front of the owner: a state that is kept by the host
     * then shows the model whole on every later visit, without building it or turning it again.
     */
    internal var built = false

    /** How far the camera's target may be moved from the middle of the building, in world units. */
    internal var panLimit = DEFAULT_PAN_LIMIT

    /**
     * How far the model is built, from 0 to 1, when a still picture of the build-up is wanted; null
     * lets the build-up run by itself, which is what an app does.
     */
    internal var builtSoFar: Float? by mutableStateOf(null)

    /** Puts the camera where a still picture wants it. */
    internal fun lookFrom(
        yaw: Float,
        pitch: Float,
        zoom: Float = 1f,
    ) {
        this.yaw = yaw
        this.pitch = pitch.coerceIn(CameraPose.MIN_PITCH, CameraPose.MAX_PITCH)
        this.zoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
    }

    private val moving = MutatorMutex()

    /** Turns the camera by a drag of ([dx], [dy]) pixels: sideways around the building, up and down over it. */
    internal fun orbitBy(
        dx: Float,
        dy: Float,
    ) {
        yaw -= dx * ORBIT_PER_PIXEL
        pitch = (pitch + dy * TILT_PER_PIXEL).coerceIn(CameraPose.MIN_PITCH, CameraPose.MAX_PITCH)
    }

    internal fun zoomBy(factor: Float) {
        zoom = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
    }

    /** Moves what the camera looks at by ([right], [up]) world units across the picture. */
    internal fun panBy(
        right: Float,
        up: Float,
    ) {
        val x = panX + right * cos(yaw) - up * sin(yaw) * sin(pitch)
        val y = panY + up * cos(pitch)
        val z = panZ - right * sin(yaw) - up * cos(yaw) * sin(pitch)
        val away = hypot(hypot(x, y), z)
        val keep = if (away > panLimit) panLimit / away else 1f
        panX = x * keep
        panY = y * keep
        panZ = z * keep
    }

    /** Ends whatever is moving the camera by itself, where it is. A finger taking hold does this. */
    internal suspend fun stop() = moving.mutate {}

    /** Keeps turning after a drag let go at ([velocityX], [velocityY]) pixels a second, and slows down. */
    internal suspend fun fling(
        velocityX: Float,
        velocityY: Float,
    ) {
        val speed = hypot(velocityX, velocityY)
        if (speed < MIN_FLING) return
        moving.mutate {
            var last = 0f
            AnimationState(initialValue = 0f, initialVelocity = speed)
                .animateDecay(exponentialDecay(frictionMultiplier = FLING_FRICTION)) {
                    val step = value - last
                    last = value
                    orbitBy(step * velocityX / speed, step * velocityY / speed)
                }
        }
    }

    /** Turns slowly by [sweep] radians over [millis], easing out: what the model does until it is first touched. */
    internal suspend fun turnSlowly(
        sweep: Float,
        millis: Int,
    ) = moving.mutate {
        val from = yaw
        animate(0f, 1f, animationSpec = tween(millis, easing = SlowTurn)) { value, _ -> yaw = from + sweep * value }
    }

    /**
     * Turns the camera, by the shortest way, until it looks at the building from [targetYaw]: what
     * selecting a finding does, so the part it is about comes round to the front.
     */
    internal suspend fun turnTo(
        targetYaw: Float,
        animated: Boolean,
    ) = moving.mutate {
        val target = CameraPose.nearestTurn(yaw, targetYaw)
        if (animated) animate(yaw, target, animationSpec = CameraSpring) { value, _ -> yaw = value } else yaw = target
    }

    /** Brings the camera back to where it started. */
    internal suspend fun reset(animated: Boolean) =
        moving.mutate {
            if (animated) {
                val home = CameraPose.nearestTurn(yaw, DEFAULT_YAW)
                coroutineScope {
                    launch { animate(yaw, home, animationSpec = CameraSpring) { value, _ -> yaw = value } }
                    launch {
                        animate(pitch, DEFAULT_PITCH, animationSpec = CameraSpring) { value, _ ->
                            pitch =
                                value
                        }
                    }
                    launch { animate(zoom, 1f, animationSpec = CameraSpring) { value, _ -> zoom = value } }
                    launch { animate(panX, 0f, animationSpec = CameraSpring) { value, _ -> panX = value } }
                    launch { animate(panY, 0f, animationSpec = CameraSpring) { value, _ -> panY = value } }
                    launch { animate(panZ, 0f, animationSpec = CameraSpring) { value, _ -> panZ = value } }
                }
            }
            // Exactly home, also after an ease that stopped a hair short of it.
            yaw = DEFAULT_YAW
            pitch = DEFAULT_PITCH
            zoom = 1f
            panX = 0f
            panY = 0f
            panZ = 0f
        }

    internal companion object {
        /**
         * Where the camera starts: off the front corner, so the front and one side are both seen
         * and the building reads as a solid, and a little above the eyes of someone standing there.
         */
        const val DEFAULT_YAW = 0.92f
        const val DEFAULT_PITCH = 0.36f
        const val ORBIT_PER_PIXEL = 0.0075f
        const val TILT_PER_PIXEL = 0.006f
        const val MIN_ZOOM = 0.6f
        const val MAX_ZOOM = 2.6f
        const val DEFAULT_PAN_LIMIT = 6f
        private const val FLING_FRICTION = 1.4f
        private const val MIN_FLING = 60f
        private val CameraSpring = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 90f)
        private val SlowTurn = CubicBezierEasing(0.2f, 0.6f, 0.3f, 1f)
    }
}

/** A [ModelViewState] kept for as long as the model stays on screen. */
@Composable
fun rememberModelViewState(): ModelViewState = remember { ModelViewState() }
