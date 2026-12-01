package io.github.jerrycode777.structlens.features.building

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.findings.label
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.building_storeys_unknown
import io.github.jerrycode777.structlens.resources.count_findings
import io.github.jerrycode777.structlens.resources.count_storeys
import io.github.jerrycode777.structlens.resources.element_adjacent_building
import io.github.jerrycode777.structlens.resources.element_beam
import io.github.jerrycode777.structlens.resources.element_column
import io.github.jerrycode777.structlens.resources.element_expansion
import io.github.jerrycode777.structlens.resources.element_facade
import io.github.jerrycode777.structlens.resources.element_foundation
import io.github.jerrycode777.structlens.resources.element_joint
import io.github.jerrycode777.structlens.resources.element_wall
import io.github.jerrycode777.structlens.resources.finding_unclear_photo
import io.github.jerrycode777.structlens.resources.sketch_a11y_added
import io.github.jerrycode777.structlens.resources.sketch_a11y_features
import io.github.jerrycode777.structlens.resources.sketch_a11y_findings
import io.github.jerrycode777.structlens.resources.sketch_a11y_intro
import io.github.jerrycode777.structlens.resources.sketch_a11y_seen
import io.github.jerrycode777.structlens.resources.sketch_a11y_seen_none
import io.github.jerrycode777.structlens.resources.sketch_a11y_unseen
import io.github.jerrycode777.structlens.resources.sketch_caption
import io.github.jerrycode777.structlens.resources.sketch_feature_excavation
import io.github.jerrycode777.structlens.resources.sketch_feature_load
import io.github.jerrycode777.structlens.resources.sketch_feature_neighbour
import io.github.jerrycode777.structlens.resources.sketch_feature_opening
import io.github.jerrycode777.structlens.resources.sketch_feature_slope
import io.github.jerrycode777.structlens.resources.sketch_legend_added
import io.github.jerrycode777.structlens.resources.sketch_legend_declared
import io.github.jerrycode777.structlens.resources.sketch_legend_seen
import io.github.jerrycode777.structlens.resources.sketch_legend_unknown
import io.github.jerrycode777.structlens.resources.sketch_pin
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val CHANGE_MILLIS = 700
private const val PIN_MILLIS = 450
private const val SCAN_HALF_CYCLE_MILLIS = 3500
private const val PULSE_MILLIS = 2400

/** A pin's touch area in drawing units: wider than the pin, never wide enough to overlap its neighbour. */
private const val PIN_TOUCH_SIZE = IsoBuildingGeometry.MARKER_SPACING

/**
 * The sketch of what is known about one home, with its legend and its caption.
 *
 * It is built from [assessment] and the [result] the rule engine gave for it, and from nothing else:
 * a solid line was seen in a photograph, a dotted one was declared or photographed unclearly, a
 * dashed grey one is unknown, and dashed amber is a storey declared as added. It is not a survey, a
 * design model or a calculation, and the caption says so.
 *
 * Pass a new [assessment] and [result] and the sketch animates what changed between the two: a
 * storey rises, a part goes from outline to solid, an opening is cut, a pin drops in. With
 * [animated] false, or when the system asks for reduced motion, every change shows at once.
 *
 * @param selectedFindingId the finding whose part of the building is outlined and whose pin is emphasised.
 * @param showLegend false where the sketch is a small illustration and the legend is shown elsewhere.
 * @param onFindingClick called with the finding id when a pin is tapped; null makes the pins inert.
 */
@Composable
fun BuildingSketch(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    modifier: Modifier = Modifier,
    selectedFindingId: String? = null,
    animated: Boolean = true,
    showLegend: Boolean = true,
    onFindingClick: ((String) -> Unit)? = null,
) {
    val scene = remember(assessment, result) { buildingSceneOf(assessment, result) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md), modifier = modifier) {
        SceneCanvas(
            scene = scene,
            selectedFindingId = selectedFindingId,
            animated = animated && remember { !systemPrefersReducedMotion() },
            onFindingClick = onFindingClick,
            modifier = Modifier.widthIn(max = MaxSketchWidth).align(Alignment.CenterHorizontally),
        )
        if (showLegend) SketchLegend()
        Text(
            text = stringResource(Res.string.sketch_caption),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Widest the drawing gets; beyond it the lines only get thicker without showing more. */
private val MaxSketchWidth = 520.dp

/** A value that moves towards [target] when it changes, or jumps to it when nothing may animate. */
@Composable
private fun movingTowards(
    target: Float,
    animated: Boolean,
    from: Float = 0f,
): State<Float> {
    val value = remember { Animatable(if (animated) from else target) }
    LaunchedEffect(target, animated) {
        if (animated) {
            value.animateTo(
                target,
                tween(CHANGE_MILLIS, easing = FastOutSlowInEasing),
            )
        } else {
            value.snapTo(target)
        }
    }
    return value.asState()
}

@Composable
private fun SceneCanvas(
    scene: BuildingScene,
    selectedFindingId: String?,
    animated: Boolean,
    onFindingClick: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val geometry = remember(scene.drawnStoreys) { IsoBuildingGeometry(scene.drawnStoreys) }
    val markers = remember(geometry, scene.pins) { geometry.placeMarkers(scene.pins) }
    val emphasizedId = selectedFindingId ?: scene.pins.firstOrNull()?.findingId
    val colors = buildingColors()
    val textMeasurer = rememberTextMeasurer()
    val numberStyle = MaterialTheme.typography.labelMedium
    val description = sceneDescription(scene)

    // The enums have a fixed order, so these calls happen in the same order on every composition.
    val height = movingTowards(scene.drawnStoreys.toFloat(), animated)
    val solid =
        BuildingPart.entries.associateWith { part ->
            movingTowards(if (scene.stateOf(part) == PartState.SEEN) 1f else 0f, animated)
        }
    val shown =
        SceneFeature.entries.associateWith { feature ->
            movingTowards(
                if (feature in
                    scene.features
                ) {
                    1f
                } else {
                    0f
                },
                animated,
            )
        }
    val pinArrival = remember { mutableStateMapOf<String, Animatable<Float, AnimationVector1D>>() }
    val pinIds = scene.pins.map { it.findingId }
    LaunchedEffect(pinIds, animated) {
        pinArrival.keys.retainAll(pinIds.toSet())
        pinIds.filterNot { it in pinArrival }.forEachIndexed { index, id ->
            val arrival = Animatable(if (animated) 0f else 1f)
            pinArrival[id] = arrival
            // One after another, so several new findings do not land as one blur.
            if (animated) arrival.animateTo(1f, tween(PIN_MILLIS, delayMillis = index * PIN_MILLIS / 3))
        }
    }

    val idle = if (animated) idleMotion() else null
    val selectedElement = scene.pins.firstOrNull { it.findingId == selectedFindingId }?.element
    val selectedTone =
        scene.pins
            .firstOrNull {
                it.findingId == selectedFindingId
            }?.let { colors.palette.toneOf(it.priority) }

    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(geometry.viewWidth / geometry.viewHeight)) {
        val scale = constraints.maxWidth / geometry.viewWidth
        Canvas(
            Modifier
                .matchParentSize()
                .clipToBounds()
                .semantics { contentDescription = description },
        ) {
            val motion =
                SceneMotion(
                    height = height.value,
                    solid = { solid.getValue(it).value },
                    shown = { shown.getValue(it).value },
                    // A pin not registered yet is one frame old: hidden while animating, in place otherwise.
                    pin = { pinArrival[it]?.value ?: if (animated) 0f else 1f },
                    scan = idle?.first?.value,
                    pulse = idle?.second?.value,
                )
            val sketch = SceneSketch(this, geometry, size.width / geometry.viewWidth, colors, scene, motion)
            sketch.draw()
            if (scene.storeys == null) sketch.unknownStoreysMark(textMeasurer, numberStyle)
            if (selectedElement != null && selectedTone != null) sketch.highlight(selectedElement, selectedTone.accent)
            motion.scan?.let(sketch::scanLine)
            markers.forEachIndexed { index, marker ->
                sketch.pin(
                    marker = marker,
                    pin = scene.pins[index],
                    emphasized = marker.findingId == emphasizedId,
                    textMeasurer = textMeasurer,
                    numberStyle = numberStyle,
                )
            }
        }
        // The pins are drawn on the canvas; these invisible targets make each one tappable and readable.
        val touch = with(LocalDensity.current) { (PIN_TOUCH_SIZE * scale).toDp() }
        markers.forEachIndexed { index, marker ->
            val center = geometry.toCanvas(marker.position, scale)
            PinTarget(
                label = pinLabel(scene.pins[index]),
                onClick = onFindingClick?.let { click -> { click(marker.findingId) } },
                modifier =
                    Modifier
                        .offset { center.minus(Offset(PIN_TOUCH_SIZE, PIN_TOUCH_SIZE) * (scale / 2f)).toIntOffset() }
                        .size(touch),
            )
        }
    }
}

private fun Offset.toIntOffset() = IntOffset(x.roundToInt(), y.roundToInt())

@Composable
private fun idleMotion(): Pair<State<Float>, State<Float>> {
    val transition = rememberInfiniteTransition()
    val scan =
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    tween(SCAN_HALF_CYCLE_MILLIS, easing = LinearEasing),
                    RepeatMode.Reverse,
                ),
        )
    val pulse =
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(PULSE_MILLIS, easing = LinearEasing), RepeatMode.Restart),
        )
    return scan to pulse
}

@Composable
private fun PinTarget(
    label: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .semantics {
                contentDescription = label
                if (onClick != null) role = Role.Button
            }.then(
                // No ripple: the pin itself is the feedback, and it is drawn on the canvas below.
                if (onClick !=
                    null
                ) {
                    Modifier.clickable(interaction, indication = null, onClick = onClick)
                } else {
                    Modifier
                },
            ),
    )
}

/** What a screen reader says for a pin: its number, its priority, and whether it rests on an unclear photo. */
@Composable
private fun pinLabel(pin: ScenePin): String {
    val label = stringResource(Res.string.sketch_pin, pin.number, pin.priority.label())
    return if (pin.restsOnLowQualityEvidence) "$label · ${stringResource(Res.string.finding_unclear_photo)}" else label
}

/**
 * The scene in words, for a screen reader: how many storeys, what was seen, what was not, what was
 * declared, and how many findings are marked.
 */
@Composable
internal fun sceneDescription(scene: BuildingScene): String {
    val storeys =
        scene.storeys?.let { pluralStringResource(Res.plurals.count_storeys, it, it) }
            ?: stringResource(Res.string.building_storeys_unknown)
    val seen = scene.seenParts.map { it.name() }
    val unseen = scene.unseenParts.map { it.name() }
    val features = SceneFeature.entries.filter { it in scene.features }.map { it.name() }
    val findings = pluralStringResource(Res.plurals.count_findings, scene.pins.size, scene.pins.size)
    return listOfNotNull(
        stringResource(Res.string.sketch_a11y_intro, storeys),
        stringResource(Res.string.sketch_a11y_added).takeIf { scene.topStoreyAdded },
        if (seen.isEmpty()) {
            stringResource(Res.string.sketch_a11y_seen_none)
        } else {
            stringResource(Res.string.sketch_a11y_seen, seen.joinToString())
        },
        stringResource(Res.string.sketch_a11y_unseen, unseen.joinToString()).takeIf { unseen.isNotEmpty() },
        stringResource(Res.string.sketch_a11y_features, features.joinToString()).takeIf { features.isNotEmpty() },
        stringResource(Res.string.sketch_a11y_findings, findings),
    ).joinToString(" ")
}

@Composable
private fun BuildingPart.name(): String =
    stringResource(
        when (this) {
            BuildingPart.FACADE -> Res.string.element_facade
            BuildingPart.COLUMNS -> Res.string.element_column
            BuildingPart.BEAMS -> Res.string.element_beam
            BuildingPart.WALLS -> Res.string.element_wall
            BuildingPart.JOINTS -> Res.string.element_joint
            BuildingPart.EXPANSION -> Res.string.element_expansion
            BuildingPart.NEIGHBOUR -> Res.string.element_adjacent_building
            BuildingPart.FOUNDATION -> Res.string.element_foundation
        },
    ).lowercase()

@Composable
private fun SceneFeature.name(): String =
    stringResource(
        when (this) {
            SceneFeature.OPENING_WHERE_SUPPORT_WAS_REMOVED -> Res.string.sketch_feature_opening
            SceneFeature.SLOPE_OR_FILL -> Res.string.sketch_feature_slope
            SceneFeature.EXCAVATION_BESIDE -> Res.string.sketch_feature_excavation
            SceneFeature.ADDED_LOAD_ON_TOP -> Res.string.sketch_feature_load
            SceneFeature.NEIGHBOUR_CLOSE_BY -> Res.string.sketch_feature_neighbour
        },
    )

/** How a line of the sketch is drawn, shown next to what it means. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SketchLegend(modifier: Modifier = Modifier) {
    val palette = StructLensTheme.palette
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        modifier = modifier,
    ) {
        LegendEntry(stringResource(Res.string.sketch_legend_seen), palette.drawingLine, dash = null)
        LegendEntry(stringResource(Res.string.sketch_legend_declared), palette.drawingLine, dash = DOTS)
        LegendEntry(stringResource(Res.string.sketch_legend_unknown), palette.drawingUnknownLine, dash = DASHES)
        LegendEntry(stringResource(Res.string.sketch_legend_added), palette.caution.accent, dash = DASHES)
    }
}

/** On and off lengths in dp: round dots, and dashes. */
private val DOTS = floatArrayOf(0.1f, 5f)
private val DASHES = floatArrayOf(6f, 4f)

@Composable
private fun LegendEntry(
    label: String,
    color: Color,
    dash: FloatArray?,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        Canvas(Modifier.size(width = 26.dp, height = 10.dp)) {
            drawLine(
                color = color,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 2.dp.toPx(),
                cap = if (dash === DOTS) StrokeCap.Round else StrokeCap.Butt,
                pathEffect = dash?.let { PathEffect.dashPathEffect(floatArrayOf(it[0].dp.toPx(), it[1].dp.toPx())) },
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
