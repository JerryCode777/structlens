package io.github.jerrycode777.structlens.features.building

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText

/*
 * On a wide sketch, each pin gets its finding's title in a column at the side, joined to the pin
 * by a thin line. The titles never sit on the building: they live in gutters the building is not
 * fitted into, and when they do not fit there, none is shown.
 */

/** Where one label goes: which gutter, and its top and height in pixels. */
internal data class LabelBox(
    val index: Int,
    val onLeft: Boolean,
    val top: Float,
    val height: Float,
) {
    val bottom: Float get() = top + height
    val middle: Float get() = top + height / 2f
}

/**
 * Stacks one label per pin in the gutter on the pin's side, as near to the pin's height as the
 * other labels allow, in the order of the pins from top to bottom so that no two lines cross.
 * Returns null when a gutter cannot hold its labels without overlap: no labels is better than a mess.
 *
 * Pure: the same pins, heights and frame give the same boxes.
 */
internal fun layoutPinLabels(
    pins: List<FramePin>,
    heights: List<Float>,
    frameWidth: Float,
    frameHeight: Float,
    gap: Float,
): List<LabelBox>? {
    if (pins.isEmpty()) return emptyList()
    val boxes = mutableListOf<LabelBox>()
    for (onLeft in listOf(true, false)) {
        val side = pins.filter { (it.position.x < frameWidth / 2f) == onLeft }.sortedBy { it.position.y }
        if (side.sumOf { (heights[it.index] + gap).toDouble() } - gap > frameHeight) return null
        // Downwards: each label as near its pin as the one above allows.
        val tops = FloatArray(side.size)
        var floor = 0f
        side.forEachIndexed { order, pin ->
            tops[order] = maxOf(pin.position.y - heights[pin.index] / 2f, floor)
            floor = tops[order] + heights[pin.index] + gap
        }
        // Upwards: whatever ran past the bottom is pushed back, and pushes its neighbours.
        var ceiling = frameHeight
        for (order in side.indices.reversed()) {
            val height = heights[side[order].index]
            tops[order] = minOf(tops[order], ceiling - height)
            ceiling = tops[order] - gap
        }
        side.forEachIndexed { order, pin -> boxes += LabelBox(pin.index, onLeft, tops[order], heights[pin.index]) }
    }
    return boxes.sortedBy { it.index }
}

/** How wide each side gutter is for a frame [widthDp] wide: nothing below [LABELS_MIN_WIDTH_DP]. */
internal fun labelGutterDp(widthDp: Float): Float =
    if (widthDp <
        LABELS_MIN_WIDTH_DP
    ) {
        0f
    } else {
        ((widthDp - LABELS_FIT_WIDTH_DP) / 2f).coerceIn(MIN_GUTTER_DP, MAX_GUTTER_DP)
    }

/** Draws the labels and their leader lines. [texts] are the measured titles, one per pin. */
internal fun SceneRenderer.pinLabels(
    boxes: List<LabelBox>,
    texts: List<TextLayoutResult>,
    gutter: Float,
    selectedIndex: Int,
) {
    val pad = LABEL_PAD_DP * dp
    for (box in boxes) {
        val placed = frame.pins[box.index]
        val arrived = motion.pin(scene.pins[box.index].findingId).coerceIn(0f, 1f)
        if (arrived <= 0f) continue
        val alpha = arrived * if (placed.isVisible) 1f else HIDDEN_LABEL
        val text = texts[box.index]
        val left = if (box.onLeft) pad else frame.width - gutter + pad
        val edge = if (box.onLeft) left + text.size.width + pad else left - pad
        // A plate under the words, so ground lines running into the gutter do not cross them.
        scope.drawRoundRect(
            color = paint.ground.faded(LABEL_PLATE * alpha),
            topLeft = Offset(left - pad / 2f, box.top),
            size = Size(text.size.width + pad, box.height),
            cornerRadius = CornerRadius(LABEL_CORNER_DP * dp),
        )
        scope.drawText(text, alpha = alpha, topLeft = Offset(left, box.top + (box.height - text.size.height) / 2f))
        // From the words, a short level stub, then straight to the pin.
        val stub = if (box.onLeft) edge + LABEL_STUB_DP * dp else edge - LABEL_STUB_DP * dp
        val leader =
            Path().apply {
                moveTo(edge, box.middle)
                lineTo(stub, box.middle)
                lineTo(placed.position.x, placed.position.y)
            }
        val strength = if (box.index == selectedIndex) LEADER_SELECTED else LEADER
        scope.drawPath(leader, paint.edge.faded(strength * alpha), style = stroke(LEADER_LINE))
    }
}

/** Below this width there are no labels: the building needs the room. */
internal const val LABELS_MIN_WIDTH_DP = 760f

/** The width the building keeps for itself when there are gutters. */
private const val LABELS_FIT_WIDTH_DP = 520f
private const val MIN_GUTTER_DP = 150f
private const val MAX_GUTTER_DP = 230f
internal const val LABEL_PAD_DP = 8f
internal const val LABEL_STUB_DP = 10f
internal const val LABEL_GAP_DP = 6f
private const val LABEL_CORNER_DP = 6f
private const val LABEL_PLATE = 0.85f
private const val HIDDEN_LABEL = 0.4f
private const val LEADER = 0.45f
private const val LEADER_SELECTED = 0.95f
private const val LEADER_LINE = 0.8f
