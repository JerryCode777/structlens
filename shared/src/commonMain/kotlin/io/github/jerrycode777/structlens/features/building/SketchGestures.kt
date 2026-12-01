package io.github.jerrycode777.structlens.features.building

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch

/** Radians of yaw per pixel dragged sideways. */
internal const val ORBIT_PER_PIXEL = 0.008f
private const val TILT_PER_PIXEL = 0.006f
private const val WHEEL_ZOOM = 1.12f

/**
 * Every way the sketch can be handled, on one modifier, so a sketch that is not interactive simply
 * does not have it and takes no pointer input at all.
 *
 * A sideways drag turns the building and a fling keeps it turning for a moment. Only sideways: a
 * vertical drag is left to whatever is behind, so a page with the sketch on it still scrolls. A
 * long press followed by a drag also tilts the view, two fingers zoom, a wheel zooms only with
 * Ctrl held (a plain wheel still scrolls the page), and a double tap resets the view.
 */
@Composable
internal fun Modifier.sketchGestures(
    view: SketchView,
    animated: Boolean,
): Modifier {
    val scope = rememberCoroutineScope()
    return this
        .draggable(
            state = rememberDraggableState { delta -> view.turnBy(delta * ORBIT_PER_PIXEL) },
            orientation = Orientation.Horizontal,
            // A finger taking hold ends a fling or an ease that was still turning the view.
            onDragStarted = { view.stop() },
            onDragStopped = { velocity -> view.fling(velocity, animated) },
        ).pointerInput(animated) {
            detectTapGestures(onDoubleTap = { scope.launch { view.reset(animated) } })
        }.pointerInput(Unit) {
            detectDragGesturesAfterLongPress { change, drag ->
                change.consume()
                view.turnBy(drag.x * ORBIT_PER_PIXEL, drag.y * TILT_PER_PIXEL)
            }
        }.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                do {
                    val event = awaitPointerEvent()
                    if (event.changes.count { it.pressed } >= 2) {
                        val factor = event.calculateZoom()
                        if (factor != 1f) view.zoomBy(factor)
                        event.changes.forEach { it.consume() }
                    }
                } while (event.changes.any { it.pressed })
            }
        }.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.type == PointerEventType.Scroll && event.keyboardModifiers.isCtrlPressed) {
                        val steps = event.changes.sumOf { it.scrollDelta.y.toDouble() }.toFloat()
                        view.zoomBy(if (steps < 0f) WHEEL_ZOOM else 1f / WHEEL_ZOOM)
                        event.changes.forEach { it.consume() }
                    }
                }
            }
        }
}
