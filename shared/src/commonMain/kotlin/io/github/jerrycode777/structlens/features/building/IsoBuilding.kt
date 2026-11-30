package io.github.jerrycode777.structlens.features.building

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingProfile

private const val SCAN_HALF_CYCLE_MILLIS = 3500
private const val PULSE_MILLIS = 2400
private const val TAP_SLOP = 1.6f

/**
 * Isometric sketch of the building described by [profile], with one numbered marker per finding.
 *
 * Nothing here is decorative guesswork. Solid lines are what the owner declared; dashed gray is
 * unknown (an unknown number of storeys, an undocumented foundation); dashed amber is a storey the
 * owner said was added later. Marker numbers follow the order of [findings], which is the order of
 * the rule engine, so "2" is the same finding here, in the list and in the report.
 */
@Composable
fun IsoBuilding(
    profile: BuildingProfile,
    findings: List<AssessmentFinding>,
    contentDescription: String,
    modifier: Modifier = Modifier,
    selectedFindingId: String? = null,
    animated: Boolean = true,
    onFindingClick: ((String) -> Unit)? = null,
) {
    val shape = remember(profile) { BuildingShape.of(profile) }
    val geometry = remember(shape.storeys) { IsoBuildingGeometry(shape.storeys) }
    val markers = remember(geometry, findings) { geometry.placeMarkers(findings) }
    val pulsingId = selectedFindingId ?: markers.firstOrNull()?.findingId
    val colors = buildingColors()
    val textMeasurer = rememberTextMeasurer()
    val numberStyle = MaterialTheme.typography.labelMedium
    val currentOnClick by rememberUpdatedState(onFindingClick)

    val transition = rememberInfiniteTransition()
    val scan by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(SCAN_HALF_CYCLE_MILLIS, easing = LinearEasing), RepeatMode.Reverse),
    )
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(PULSE_MILLIS, easing = LinearEasing), RepeatMode.Restart),
    )

    Canvas(
        modifier =
            modifier
                .fillMaxWidth()
                .aspectRatio(geometry.viewWidth / geometry.viewHeight)
                .semantics { this.contentDescription = contentDescription }
                .pointerInput(geometry, markers) {
                    detectTapGestures { tap ->
                        val scale = size.width / geometry.viewWidth
                        val reach = IsoBuildingGeometry.MARKER_RADIUS * TAP_SLOP * scale
                        markers
                            .lastOrNull { marker ->
                                val center = geometry.toCanvas(marker.position, scale)
                                (center - tap).getDistance() <= reach
                            }?.let { currentOnClick?.invoke(it.findingId) }
                    }
                },
    ) {
        val sketch = Sketch(this, geometry, size.width / geometry.viewWidth)
        sketch.foundation(colors, documented = shape.foundationDocumented)
        sketch.storeys(colors, shape)
        // The animated values are read here, in the draw phase, so each frame only redraws.
        if (animated) sketch.scanLine(level = scan * geometry.storeys)
        markers.forEach { marker ->
            sketch.marker(
                marker = marker,
                colors = colors,
                pulse = pulse.takeIf { animated && marker.findingId == pulsingId },
                emphasized = marker.findingId == pulsingId,
                textMeasurer = textMeasurer,
                numberStyle = numberStyle,
            )
        }
    }
}
