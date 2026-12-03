package io.github.jerrycode777.structlens.features.plan.freehand

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import io.github.jerrycode777.structlens.core.domain.PlanDrawing

/**
 * The whiteboard on the drawing an assessment stores. [drawing] is what is shown, null for a page
 * nobody has drawn on; every finished action is handed to [onDrawingChange] once, with null when
 * the page is empty again, so the caller saves it through the store.
 *
 * Give it the whole screen: it has no size of its own and must not sit inside something that
 * scrolls, because one finger draws here.
 */
@Composable
fun FreehandPlanEditor(
    drawing: PlanDrawing?,
    onDrawingChange: (PlanDrawing?) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    hint: String? = null,
    ghost: Boolean = false,
    overlay: (DrawScope.(CanvasView) -> Unit)? = null,
) {
    val ink = remember(drawing) { drawing?.toInkDrawing() ?: InkDrawing() }
    PlanWhiteboard(
        drawing = ink,
        onDrawingChange = { next -> onDrawingChange(next.takeUnless { it.isEmpty }?.toPlanDrawing()) },
        modifier = modifier,
        enabled = enabled,
        hint = hint,
        ghost = ghost,
        overlay = overlay,
    )
}
