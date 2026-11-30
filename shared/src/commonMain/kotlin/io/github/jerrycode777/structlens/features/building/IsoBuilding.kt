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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.designsystem.StructLensPalette
import io.github.jerrycode777.structlens.designsystem.StructLensTheme

private const val SCAN_HALF_CYCLE_MILLIS = 3500
private const val PULSE_MILLIS = 2400
private const val PULSE_GROWTH = 1f
private const val PULSE_START_ALPHA = 0.9f
private const val TAP_SLOP = 1.6f
private val ScanColor = Color(0xFF5B8CFF)
private val TextOnBrightMarker = Color(0xFF1F1400)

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

/** What the profile lets us draw. Derived once so the drawing code never reads the profile itself. */
@Immutable
private data class BuildingShape(
    val storeys: Int,
    val storeysKnown: Boolean,
    val topStoreyAdded: Boolean,
    val foundationDocumented: Boolean,
    val showColumns: Boolean,
) {
    companion object {
        fun of(profile: BuildingProfile): BuildingShape {
            val added = profile.hasVerticalExpansion == Answer.YES
            // A declared added floor needs something to sit on, even if the storey count is unknown.
            val minimum = if (added) 2 else 1
            return BuildingShape(
                storeys = maxOf(profile.storeys ?: minimum, minimum),
                storeysKnown = profile.storeys != null,
                topStoreyAdded = added,
                foundationDocumented = profile.hasFoundationInformation == Answer.YES,
                showColumns =
                    profile.primaryMaterial == ConstructionMaterial.REINFORCED_CONCRETE ||
                        profile.primaryMaterial == ConstructionMaterial.CONFINED_MASONRY,
            )
        }
    }
}

@Immutable
private data class BuildingColors(
    val ink: Color,
    val muted: Color,
    val ground: Color,
    val leftFace: Color,
    val rightFace: Color,
    val addedLeftFace: Color,
    val addedRightFace: Color,
    val addedLine: Color,
    val glass: Color,
    val palette: StructLensPalette,
)

@Composable
private fun buildingColors(): BuildingColors {
    val scheme = MaterialTheme.colorScheme
    val palette = StructLensTheme.palette
    val dark = scheme.background.luminance() < 0.5f
    val amber = palette.caution.accent
    return BuildingColors(
        ink = palette.drawingLine,
        muted = palette.drawingUnknownLine,
        ground = scheme.surface,
        leftFace = if (dark) scheme.surfaceVariant else scheme.surface,
        rightFace = if (dark) scheme.surface else scheme.surfaceVariant,
        addedLeftFace = amber.copy(alpha = if (dark) 0.20f else 0.14f),
        addedRightFace = amber.copy(alpha = if (dark) 0.12f else 0.26f),
        addedLine = amber,
        glass = scheme.primaryContainer,
        palette = palette,
    )
}

private fun IsoBuildingGeometry.toCanvas(
    point: IsoPoint,
    scale: Float,
) = Offset((point.x - viewLeft) * scale, (point.y - viewTop) * scale)

/** Drawing helpers bound to one frame: every length is given in drawing units and scaled here. */
private class Sketch(
    private val scope: DrawScope,
    private val geometry: IsoBuildingGeometry,
    private val scale: Float,
) {
    private fun at(point: IsoPoint) = geometry.toCanvas(point, scale)

    private fun pathOf(
        vararg points: IsoPoint,
        closed: Boolean = false,
    ) = Path().apply {
        points.forEachIndexed { index, point ->
            val offset = at(point)
            if (index == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
        }
        if (closed) close()
    }

    private fun stroke(
        width: Float,
        dash: Float? = null,
        gap: Float? = null,
    ) = Stroke(
        width = width * scale,
        join = StrokeJoin.Round,
        pathEffect = dash?.let { PathEffect.dashPathEffect(floatArrayOf(it * scale, (gap ?: it) * scale)) },
    )

    fun foundation(
        colors: BuildingColors,
        documented: Boolean,
    ) {
        val depth = IsoBuildingGeometry.FOUNDATION_DEPTH
        val left = geometry.left(0f)
        val front = geometry.front(0f)
        val right = geometry.right(0f)
        val outline =
            pathOf(left, left.movedBy(0f, depth), front.movedBy(0f, depth), right.movedBy(0f, depth), right).apply {
                val corner = at(front)
                moveTo(corner.x, corner.y)
                lineTo(corner.x, corner.y + depth * scale)
            }
        if (documented) {
            scope.drawPath(outline, colors.ink, style = stroke(LINE))
        } else {
            scope.drawPath(outline, colors.muted, style = stroke(LINE, dash = 4f))
        }
    }

    fun storeys(
        colors: BuildingColors,
        shape: BuildingShape,
    ) {
        val top = geometry.storeys - 1
        for (storey in 0..top) {
            val base = storey.toFloat()
            val ceiling = base + 1f
            val added = shape.topStoreyAdded && storey == top
            val line =
                when {
                    added -> LineStyle(colors.addedLine, stroke(LINE, dash = 5f, gap = 4f))
                    shape.storeysKnown -> LineStyle(colors.ink, stroke(LINE))
                    else -> LineStyle(colors.muted, stroke(LINE, dash = 4f))
                }
            face(
                pathOf(
                    geometry.left(base),
                    geometry.front(base),
                    geometry.front(ceiling),
                    geometry.left(ceiling),
                    closed = true,
                ),
                fill = if (added) colors.addedLeftFace else colors.leftFace,
                ground = colors.ground,
                line = line,
            )
            face(
                pathOf(
                    geometry.front(base),
                    geometry.right(base),
                    geometry.right(ceiling),
                    geometry.front(ceiling),
                    closed = true,
                ),
                fill = if (added) colors.addedRightFace else colors.rightFace,
                ground = colors.ground,
                line = line,
            )
            if (storey == top) {
                face(
                    pathOf(
                        geometry.back(ceiling),
                        geometry.right(ceiling),
                        geometry.front(ceiling),
                        geometry.left(ceiling),
                        closed = true,
                    ),
                    fill = if (added) colors.addedLeftFace else colors.leftFace,
                    ground = colors.ground,
                    line = line,
                )
            }
            if (!added && shape.storeysKnown) {
                if (shape.showColumns) columns(colors.ink, base)
                if (storey < top) {
                    scope.drawPath(
                        pathOf(geometry.left(ceiling), geometry.front(ceiling), geometry.right(ceiling)),
                        colors.ink,
                        style = stroke(SLAB_LINE),
                    )
                }
            }
        }
        if (shape.storeysKnown) windows(colors)
    }

    private fun face(
        path: Path,
        fill: Color,
        ground: Color,
        line: LineStyle,
    ) {
        // Translucent fills are laid over the ground color so lower storeys never show through.
        scope.drawPath(path, ground)
        scope.drawPath(path, fill)
        scope.drawPath(path, line.color, style = line.stroke)
    }

    private fun columns(
        ink: Color,
        base: Float,
    ) {
        val style = stroke(COLUMN_LINE)
        LEFT_FACE_COLUMNS.forEach { along ->
            scope.drawPath(
                pathOf(geometry.onLeftFace(along, base), geometry.onLeftFace(along, base + 1f)),
                ink,
                style = style,
            )
        }
        RIGHT_FACE_COLUMNS.forEach { along ->
            scope.drawPath(
                pathOf(geometry.onRightFace(along, base), geometry.onRightFace(along, base + 1f)),
                ink,
                style = style,
            )
        }
    }

    private fun windows(colors: BuildingColors) {
        val leftWindow =
            pathOf(
                geometry.onLeftFace(0.40f, 0.27f),
                geometry.onLeftFace(0.58f, 0.27f),
                geometry.onLeftFace(0.58f, 0.67f),
                geometry.onLeftFace(0.40f, 0.67f),
                closed = true,
            )
        val rightWindow =
            pathOf(
                geometry.onRightFace(0.21f, 0.27f),
                geometry.onRightFace(0.41f, 0.27f),
                geometry.onRightFace(0.41f, 0.63f),
                geometry.onRightFace(0.21f, 0.63f),
                closed = true,
            )
        listOf(leftWindow, rightWindow).forEach { window ->
            scope.drawPath(window, colors.glass)
            scope.drawPath(window, colors.ink, style = stroke(1.2f))
        }
    }

    fun scanLine(level: Float) {
        scope.drawPath(
            pathOf(geometry.left(level), geometry.front(level), geometry.right(level)),
            ScanColor,
            style = stroke(2.5f),
        )
    }

    fun marker(
        marker: BuildingMarker,
        colors: BuildingColors,
        pulse: Float?,
        emphasized: Boolean,
        textMeasurer: TextMeasurer,
        numberStyle: TextStyle,
    ) {
        val tone = colors.palette.toneOf(marker.priority)
        val center = at(marker.position)
        val radius = IsoBuildingGeometry.MARKER_RADIUS * (if (emphasized) EMPHASIS else 1f) * scale
        // Missing information is a hollow dashed marker: unknown must look different from observed.
        val hollow = marker.priority == InspectionPriority.INSUFFICIENT_INFORMATION

        if (pulse != null) {
            scope.drawCircle(
                color = tone.accent.copy(alpha = PULSE_START_ALPHA * (1f - pulse)),
                radius = radius * (1f + PULSE_GROWTH * pulse),
                center = center,
                style = stroke(LINE),
            )
        }
        val textColor: Color
        if (hollow) {
            scope.drawCircle(colors.ground, radius, center)
            scope.drawCircle(colors.muted, radius, center, style = stroke(LINE, dash = 3f))
            textColor = colors.ink
        } else {
            scope.drawCircle(tone.accent, radius, center)
            textColor = if (tone.accent.luminance() > BRIGHT_MARKER_LUMINANCE) TextOnBrightMarker else Color.White
        }
        val fontSize = with(scope) { (radius * NUMBER_SIZE_RATIO).toSp() }
        val layout =
            textMeasurer.measure(
                marker.number.toString(),
                numberStyle.copy(fontSize = fontSize, color = textColor),
            )
        scope.drawText(layout, topLeft = center - Offset(layout.size.width / 2f, layout.size.height / 2f))
    }

    private class LineStyle(
        val color: Color,
        val stroke: Stroke,
    )

    private companion object {
        const val LINE = 1.5f
        const val COLUMN_LINE = 3.5f
        const val SLAB_LINE = 4f
        const val EMPHASIS = 1.22f
        const val NUMBER_SIZE_RATIO = 1.1f
        const val BRIGHT_MARKER_LUMINANCE = 0.3f
        val LEFT_FACE_COLUMNS = listOf(0f, 0.33f, 0.66f, 1f)
        val RIGHT_FACE_COLUMNS = listOf(0.5f, 1f)
    }
}
