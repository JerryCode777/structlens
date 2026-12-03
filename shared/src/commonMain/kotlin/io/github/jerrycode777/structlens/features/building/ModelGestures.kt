package io.github.jerrycode777.structlens.features.building

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.pow

/**
 * Every way the model can be handled, on one modifier.
 *
 * One finger, or the mouse, turns the camera around the building and over it, and keeps turning
 * for a moment when let go. Two fingers zoom and move the view; so does a drag with the second
 * mouse button. The wheel zooms. A tap is handed to [onTap]; a second tap right after it brings the
 * view back to where it started.
 *
 * @param worldPerPixel how many world units one pixel is at what the camera looks at, for moving the view.
 * @param onTouch called when a finger goes down, before anything else.
 */
internal fun Modifier.modelGestures(
    view: ModelViewState,
    scope: CoroutineScope,
    animated: Boolean,
    worldPerPixel: () -> Float,
    onTouch: () -> Unit,
    onTap: (Offset) -> Unit,
): Modifier =
    this
        .pointerInput(view, animated) {
            var lastTap = 0L
            var lastTapAt = Offset.Zero
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                view.touched = true
                onTouch()
                // A finger taking hold ends a fling or a turn that was still moving the view.
                scope.launch { view.stop() }
                val tracker = VelocityTracker()
                tracker.addPosition(down.uptimeMillis, down.position)
                var dragged = false
                var several = false
                var travelled = Offset.Zero
                var upAt = down.uptimeMillis
                while (true) {
                    val event = awaitPointerEvent()
                    val pressed = event.changes.filter { it.pressed }
                    if (pressed.isEmpty()) {
                        upAt = event.changes.firstOrNull()?.uptimeMillis ?: upAt
                        break
                    }
                    if (pressed.size >= 2) {
                        several = true
                        val zoom = event.calculateZoom()
                        val pan = event.calculatePan()
                        if (zoom != 1f) view.zoomBy(zoom)
                        if (event.calculateCentroid(useCurrent = true) != Offset.Unspecified) {
                            view.panBy(-pan.x * worldPerPixel(), pan.y * worldPerPixel())
                        }
                        event.changes.forEach { it.consume() }
                        continue
                    }
                    val change = pressed.first()
                    val moved = change.positionChange()
                    travelled += moved
                    if (!dragged && travelled.getDistance() > viewConfiguration.touchSlop) dragged = true
                    if (dragged && !several) {
                        if (event.buttons.isSecondaryPressed) {
                            view.panBy(-moved.x * worldPerPixel(), moved.y * worldPerPixel())
                        } else {
                            view.orbitBy(moved.x, moved.y)
                            tracker.addPosition(change.uptimeMillis, change.position)
                        }
                        change.consume()
                    }
                }
                when {
                    dragged && !several -> {
                        val velocity = tracker.calculateVelocity()
                        if (animated) scope.launch { view.fling(velocity.x, velocity.y) }
                    }

                    !dragged && !several -> {
                        val again =
                            upAt - lastTap < DOUBLE_TAP_MILLIS &&
                                (down.position - lastTapAt).getDistance() < DOUBLE_TAP_REACH
                        if (again) {
                            lastTap = 0L
                            scope.launch { view.reset(animated) }
                        } else {
                            lastTap = upAt
                            lastTapAt = down.position
                            onTap(down.position)
                        }
                    }
                }
            }
        }.pointerInput(view) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.type != PointerEventType.Scroll) continue
                    val steps = event.changes.fold(0f) { sum, change -> sum + change.scrollDelta.y }
                    if (steps == 0f) continue
                    view.touched = true
                    onTouch()
                    view.zoomBy(WHEEL_ZOOM.pow(-steps.coerceIn(-MAX_WHEEL_STEPS, MAX_WHEEL_STEPS)))
                    event.changes.forEach { it.consume() }
                }
            }
        }

private const val DOUBLE_TAP_MILLIS = 320L
private const val DOUBLE_TAP_REACH = 60f
private const val WHEEL_ZOOM = 1.1f
private const val MAX_WHEEL_STEPS = 6f
