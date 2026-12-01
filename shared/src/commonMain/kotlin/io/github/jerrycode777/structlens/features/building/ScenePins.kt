package io.github.jerrycode777.structlens.features.building

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.InspectionPriority

/*
 * What sits on top of the drawing: the finding pins, the outline of the selected part, the idle scan
 * line and the question mark of an unknown number of storeys.
 */

/** A question mark on the front of the outline when the number of storeys is unknown: the outline is a placeholder. */
internal fun SceneSketch.unknownStoreysMark(
    textMeasurer: TextMeasurer,
    style: TextStyle,
) {
    val fontSize = with(scope) { (QUESTION_SIZE * scale).toSp() }
    val layout = textMeasurer.measure("?", style.copy(fontSize = fontSize, color = colors.muted))
    val center = at(geometry.onLeftFace(QUESTION_ALONG, motion.height * QUESTION_LEVEL))
    scope.drawText(layout, topLeft = center - Offset(layout.size.width / 2f, layout.size.height / 2f))
}

/** A heavier outline around the part a selected finding is about. */
internal fun SceneSketch.highlight(
    element: ElementType,
    color: Color,
) {
    val top = motion.height
    val path =
        when (element) {
            ElementType.COLUMN -> {
                pathOf(geometry.onLeftFace(0.66f, 0f), geometry.onLeftFace(0.66f, minOf(1f, top)))
            }

            ElementType.BEAM -> {
                pathOf(geometry.left(1f), geometry.front(1f))
            }

            ElementType.JOINT -> {
                Path().apply { addOval(Rect(at(geometry.front(minOf(1f, top))), JOINT_RING * scale)) }
            }

            ElementType.WALL -> {
                facePath(left = true, from = 0f, to = minOf(1f, top))
            }

            ElementType.FACADE -> {
                facePath(left = false, from = 0f, to = top)
            }

            ElementType.EXPANSION -> {
                facePath(left = true, from = maxOf(top - 1f, 0f), to = top)
            }

            ElementType.FOUNDATION -> {
                pathOf(
                    geometry.left(0f),
                    geometry.left(0f).movedBy(0f, IsoBuildingGeometry.FOUNDATION_DEPTH),
                    geometry.front(0f).movedBy(0f, IsoBuildingGeometry.FOUNDATION_DEPTH),
                    geometry.right(0f).movedBy(0f, IsoBuildingGeometry.FOUNDATION_DEPTH),
                    geometry.right(0f),
                )
            }

            ElementType.ADJACENT_BUILDING -> {
                pathOf(geometry.right(0f), geometry.right(top))
            }

            ElementType.SLAB, ElementType.NON_STRUCTURAL -> {
                pathOf(
                    geometry.back(top),
                    geometry.right(top),
                    geometry.front(top),
                    geometry.left(top),
                    closed = true,
                )
            }

            ElementType.WHOLE_BUILDING -> {
                pathOf(
                    geometry.left(0f),
                    geometry.front(0f),
                    geometry.right(0f),
                    geometry.right(top),
                    geometry.back(top),
                    geometry.left(top),
                    closed = true,
                )
            }
        }
    scope.drawPath(path, color, style = stroke(HIGHLIGHT_LINE))
}

internal fun SceneSketch.facePath(
    left: Boolean,
    from: Float,
    to: Float,
) = if (left) {
    pathOf(geometry.left(from), geometry.front(from), geometry.front(to), geometry.left(to), closed = true)
} else {
    pathOf(geometry.front(from), geometry.right(from), geometry.right(to), geometry.front(to), closed = true)
}

internal fun SceneSketch.scanLine(fraction: Float) {
    val level = fraction * motion.height
    scope.drawPath(
        pathOf(geometry.left(level), geometry.front(level), geometry.right(level)),
        ScanLineColor,
        style = stroke(SCAN_LINE),
    )
}

/**
 * One finding. The shape tells the priority without colour: a diamond for immediate attention,
 * a circle for high priority, a square for further investigation and a hollow dashed circle for
 * missing information. A dashed ring marks a finding that rests on an unclear photograph.
 */
internal fun SceneSketch.pin(
    marker: BuildingMarker,
    pin: ScenePin,
    emphasized: Boolean,
    textMeasurer: TextMeasurer,
    numberStyle: TextStyle,
) {
    val arrived = motion.pin(pin.findingId).coerceIn(0f, 1f)
    if (arrived <= 0f) return
    val tone = colors.palette.toneOf(pin.priority)
    val center = at(marker.position.movedBy(0f, -(1f - arrived) * PIN_DROP))
    val radius = IsoBuildingGeometry.MARKER_RADIUS * (if (emphasized) EMPHASIS else 1f) * scale
    val pulse = motion.pulse
    if (emphasized && pulse != null) {
        scope.drawCircle(
            color = tone.accent.copy(alpha = PULSE_START_ALPHA * (1f - pulse)),
            radius = radius * (1f + pulse),
            center = center,
            style = stroke(LINE),
        )
    }
    val shape = pinShape(pin.priority, center, radius)
    val hollow = pin.priority.isMissingInformation
    val textColor: Color
    if (hollow) {
        scope.drawPath(shape, colors.ground.copy(alpha = arrived))
        scope.drawPath(shape, colors.muted.copy(alpha = arrived), style = stroke(LINE, LineKind.DASHED))
        textColor = colors.ink
    } else {
        scope.drawPath(shape, tone.accent.copy(alpha = arrived))
        textColor = if (tone.accent.luminance() > BRIGHT_PIN_LUMINANCE) TextOnBrightPin else Color.White
    }
    if (pin.restsOnLowQualityEvidence) {
        scope.drawCircle(
            color = colors.ink.copy(alpha = arrived),
            radius = radius + WEAK_RING_GAP * scale,
            center = center,
            style = stroke(LINE, LineKind.DASHED),
        )
    }
    val fontSize = with(scope) { (radius * NUMBER_SIZE_RATIO).toSp() }
    val layout =
        textMeasurer.measure(
            pin.number.toString(),
            numberStyle.copy(fontSize = fontSize, color = textColor.copy(alpha = arrived)),
        )
    scope.drawText(layout, topLeft = center - Offset(layout.size.width / 2f, layout.size.height / 2f))
}

internal fun SceneSketch.pinShape(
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

/** True for the priorities drawn hollow: nothing was observed, something is missing. */
internal val InspectionPriority.isMissingInformation: Boolean
    get() = this == InspectionPriority.INSUFFICIENT_INFORMATION || this == InspectionPriority.NO_CONCERNING_INDICATORS

private const val LINE = 1.5f
private const val HIGHLIGHT_LINE = 4.5f
private const val SCAN_LINE = 2.5f
private const val JOINT_RING = 8f
private const val EMPHASIS = 1.22f
private const val NUMBER_SIZE_RATIO = 1.1f
private const val BRIGHT_PIN_LUMINANCE = 0.3f
private const val PULSE_START_ALPHA = 0.9f
private const val DIAMOND_REACH = 1.25f
private const val WEAK_RING_GAP = 3f
private const val PIN_DROP = 26f
private const val QUESTION_SIZE = 26f
private const val QUESTION_ALONG = 0.5f
private const val QUESTION_LEVEL = 0.5f
private val ScanLineColor = Color(0xFF5B8CFF)
private val TextOnBrightPin = Color(0xFF1F1400)
