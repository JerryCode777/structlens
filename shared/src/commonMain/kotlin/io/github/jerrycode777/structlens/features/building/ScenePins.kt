package io.github.jerrycode777.structlens.features.building

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import io.github.jerrycode777.structlens.core.domain.InspectionPriority

/** True for the priorities drawn hollow: nothing was observed, something is missing. */
internal val InspectionPriority.isMissingInformation: Boolean
    get() = this == InspectionPriority.INSUFFICIENT_INFORMATION || this == InspectionPriority.NO_CONCERNING_INDICATORS

/**
 * One finding. The shape tells the priority without colour: a diamond for immediate attention, a
 * circle for high priority, a square for further investigation and a hollow dashed circle for
 * missing information. A dashed ring marks a finding that rests on an unclear photograph. A pin
 * whose part of the building is turned away from the viewer is dimmed, and keeps its place.
 */
internal fun SceneRenderer.pin(
    placed: FramePin,
    pin: ScenePin,
    selected: Boolean,
    radiusDp: Float,
    textMeasurer: TextMeasurer,
    numberStyle: TextStyle,
) {
    val arrived = motion.pin(pin.findingId).coerceIn(0f, 1f)
    if (arrived <= 0f) return
    val alpha = arrived * if (placed.isVisible) 1f else HIDDEN_PIN
    val tone = paint.palette.toneOf(pin.priority)
    val radius = radiusDp * dp * if (selected) SELECTED_SCALE else 1f
    // It drops onto its place.
    val center = Offset(placed.position.x, placed.position.y - (1f - arrived) * PIN_DROP * dp)
    if (placed.position != placed.anchor) {
        // Moved aside for another pin: a thin line still says where it belongs.
        scope.drawLine(
            paint.edge.faded(LEADER * alpha),
            placed.anchor.toOffset(),
            center,
            strokeWidth =
                LEADER_LINE * dp,
        )
    }
    val pulse = motion.pulse
    if (selected && pulse != null) {
        scope.drawCircle(
            color = tone.accent.faded(PULSE_START * (1f - pulse)),
            radius = radius * (1f + pulse * PULSE_GROWTH),
            center = center,
            style = stroke(SceneRenderer.EDGE),
        )
    }
    val shape = pinShape(pin.priority, center, radius)
    val textColor: Color
    if (pin.priority.isMissingInformation) {
        scope.drawPath(shape, paint.wallLit.faded(alpha))
        scope.drawPath(shape, paint.ghostEdge.faded(alpha), style = stroke(SceneRenderer.GHOST_EDGE, LineKind.DASHED))
        textColor = if (paint.wallLit.luminance() > BRIGHT_PIN) TextOnBrightPin else Color.White
    } else {
        scope.drawPath(shape, tone.accent.faded(alpha))
        textColor = if (tone.accent.luminance() > BRIGHT_PIN) TextOnBrightPin else Color.White
    }
    if (pin.restsOnLowQualityEvidence) {
        scope.drawCircle(
            color = paint.edge.faded(alpha),
            radius = radius + WEAK_RING_GAP * dp,
            center = center,
            style = stroke(SceneRenderer.GHOST_EDGE, LineKind.DASHED),
        )
    }
    val fontSize = with(scope) { (radius * NUMBER_SIZE).toSp() }
    val layout = textMeasurer.measure(pin.number.toString(), numberStyle.copy(fontSize = fontSize, color = textColor))
    scope.drawText(layout, alpha = alpha, topLeft = center - Offset(layout.size.width / 2f, layout.size.height / 2f))
}

private fun pinShape(
    priority: InspectionPriority,
    center: Offset,
    radius: Float,
) = Path().apply {
    when (priority) {
        InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION -> {
            val reach = radius * DIAMOND_REACH
            moveTo(center.x, center.y - reach)
            lineTo(center.x + reach, center.y)
            lineTo(center.x, center.y + reach)
            lineTo(center.x - reach, center.y)
            close()
        }

        InspectionPriority.FURTHER_INVESTIGATION_REQUIRED -> {
            addRect(Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius))
        }

        else -> {
            addOval(Rect(center, radius))
        }
    }
}

private const val HIDDEN_PIN = 0.3f
private const val SELECTED_SCALE = 1.22f
private const val PIN_DROP = 30f
private const val LEADER = 0.5f
private const val LEADER_LINE = 0.8f
private const val PULSE_START = 0.9f
private const val PULSE_GROWTH = 1.1f
private const val BRIGHT_PIN = 0.3f
private const val WEAK_RING_GAP = 3f
private const val NUMBER_SIZE = 1.1f
private const val DIAMOND_REACH = 1.25f
private val TextOnBrightPin = Color(0xFF1F1400)
