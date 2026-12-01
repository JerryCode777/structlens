package io.github.jerrycode777.structlens.features.building

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.pointerInput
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
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.findings.label
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.sketch_caption
import io.github.jerrycode777.structlens.resources.sketch_foundation_label
import io.github.jerrycode777.structlens.resources.sketch_front
import io.github.jerrycode777.structlens.resources.sketch_join_storeys
import io.github.jerrycode777.structlens.resources.sketch_reset_view
import io.github.jerrycode777.structlens.resources.sketch_separate_storeys
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** Radians of yaw per pixel dragged sideways. */
internal const val ORBIT_PER_PIXEL = 0.008f
private const val TILT_PER_PIXEL = 0.006f
private const val ASSEMBLY_MILLIS = 2400
private const val PULSES = 3
private const val PULSE_MILLIS = 900
private const val PIN_RADIUS_DP = 11f

/** A pin's touch area: wider than the pin, never wide enough to reach its neighbour. */
private const val PIN_TOUCH_DP = 2 * PIN_RADIUS_DP + 6f
private const val PIN_SPACING_DP = 2 * PIN_RADIUS_DP + 6f
private const val SKETCH_ASPECT = 1.12f

/** Widest the drawing gets; beyond it the lines only get thicker without showing more. */
private val MaxSketchWidth = 560.dp

/** A change settles like something with weight: quickly, with a little overshoot. */
private val ChangeSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 140f)

/**
 * The sketch of what is known about one home: a small 3D scene that can be turned, with its
 * controls, its legend and its caption.
 *
 * It is built from [assessment] and the [result] the rule engine gave for it, and from nothing else:
 * a crisp edge was seen in a photograph, a dotted one was declared or photographed unclearly, a
 * dashed grey one is unknown, and dashed amber is a storey declared as added. A part nobody has seen
 * stays a translucent wireframe however the sketch is turned or lit. It is not a survey, a design
 * model or a calculation, and the caption says so.
 *
 * The first time it is shown the building assembles itself: the ground, the storeys rising, the
 * walls filling in, the openings, the pins. After that, pass a new [assessment] and [result] and
 * only what changed moves. With [animated] false, or when the system asks for reduced motion,
 * everything shows at once in its final state.
 *
 * Dragging sideways turns the building; the page still scrolls vertically over it. A long press
 * followed by a drag also tilts it, two fingers zoom, and a double tap resets the view.
 *
 * @param selectedFindingId the finding whose pin is emphasised; the view turns to show its part of the building.
 * @param style [SketchStyle.ILLUSTRATION] draws a kind of home instead of this home: solid and neutral, with
 *   no evidence states, pins, legend or caption, since nothing in it is about what is known.
 * @param contentDescription what a screen reader says for the drawing. Null, the default, describes
 *   the scene in words; an empty string leaves the drawing out of the accessibility tree, for a
 *   caller that describes it itself.
 * @param showCaption false where the caller says elsewhere that this is a sketch and not a survey.
 * @param showLegend false where the sketch is a small illustration and the legend is shown elsewhere.
 * @param showControls false to leave out the buttons that lift the storeys apart and reset the view.
 * @param footprint the outline on the ground; by default the owner's plan when there is one in one piece,
 *   and otherwise a placeholder rectangle.
 * @param onFindingClick called with the finding id when a pin is tapped; null makes the pins inert.
 */
@Composable
fun BuildingSketch(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    modifier: Modifier = Modifier,
    selectedFindingId: String? = null,
    animated: Boolean = true,
    style: SketchStyle = SketchStyle.EVIDENCE,
    contentDescription: String? = null,
    showCaption: Boolean = true,
    showLegend: Boolean = true,
    showControls: Boolean = true,
    footprint: Footprint = footprintFor(assessment),
    onFindingClick: ((String) -> Unit)? = null,
) {
    val evidence = style == SketchStyle.EVIDENCE
    val scene =
        remember(assessment, result, footprint, style) {
            buildingSceneOf(assessment, result, footprint).let { if (evidence) it else it.asIllustration() }
        }
    val moves = animated && remember { !systemPrefersReducedMotion() }
    val view = remember { SketchView() }
    var exploded by rememberSaveable { mutableStateOf(false) }
    val material = assessment.profile.primaryMaterial.takeIf { it != ConstructionMaterial.UNKNOWN }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm), modifier = modifier) {
        SceneCanvas(
            scene = scene,
            material = material,
            description = contentDescription ?: sceneDescription(scene),
            labelled = evidence,
            view = view,
            exploded = exploded,
            selectedFindingId = selectedFindingId,
            animated = moves,
            onFindingClick = onFindingClick,
            modifier = Modifier.widthIn(max = MaxSketchWidth).align(Alignment.CenterHorizontally),
        )
        if (showControls) {
            val scope = rememberCoroutineScope()
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                // Lifting one storey apart from nothing shows nothing.
                if (scene.drawnStoreys > 1) {
                    TextButton(onClick = { exploded = !exploded }) {
                        Text(
                            stringResource(
                                if (exploded) Res.string.sketch_join_storeys else Res.string.sketch_separate_storeys,
                            ),
                        )
                    }
                }
                TextButton(onClick = { scope.launch { view.reset(moves) } }) {
                    Text(stringResource(Res.string.sketch_reset_view))
                }
            }
        }
        // The legend and the caption are about what is known of one home; an illustration is not.
        if (showLegend && evidence) SketchLegend()
        if (showCaption && evidence) {
            Text(
                text = stringResource(Res.string.sketch_caption),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A value that settles on [target] with a spring when it changes, or jumps to it when nothing may animate. */
@Composable
private fun settlingOn(
    target: Float,
    animated: Boolean,
): Animatable<Float, AnimationVector1D> {
    val value = remember { Animatable(target) }
    LaunchedEffect(target, animated) { if (animated) value.animateTo(target, ChangeSpring) else value.snapTo(target) }
    return value
}

/** The part of the first assembly between [from] and [to] of its time, eased, as a fraction from 0 to 1. */
private fun stage(
    assembly: Float,
    from: Float,
    to: Float,
): Float = FastOutSlowInEasing.transform(((assembly - from) / (to - from)).coerceIn(0f, 1f))

@Composable
private fun SceneCanvas(
    scene: BuildingScene,
    material: ConstructionMaterial?,
    /** What a screen reader says for the drawing; empty leaves it out of the accessibility tree. */
    description: String,
    /** False for an illustration, which carries no words about evidence on the drawing. */
    labelled: Boolean,
    view: SketchView,
    exploded: Boolean,
    selectedFindingId: String?,
    animated: Boolean,
    onFindingClick: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val mesh = remember(scene) { SceneMesh.of(scene) }
    val paint = sketchPaint()
    val textMeasurer = rememberTextMeasurer()
    val numberStyle = MaterialTheme.typography.labelMedium
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = paint.label)
    val frontWord = stringResource(Res.string.sketch_front)
    val foundationWords = stringResource(Res.string.sketch_foundation_label)
    val frontLabel = remember(frontWord, labelStyle) { textMeasurer.measure(frontWord, labelStyle) }
    val foundationLabel = remember(foundationWords, labelStyle) { textMeasurer.measure(foundationWords, labelStyle) }
    val questionStyle = MaterialTheme.typography.headlineMedium.copy(color = paint.ghostEdge)
    val questionMark = remember(questionStyle) { textMeasurer.measure("?", questionStyle) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density

    // The first time, everything arrives in sequence; afterwards only what changed moves.
    val assembly = remember { Animatable(if (animated) 0f else 1f) }
    LaunchedEffect(animated) {
        if (animated) assembly.animateTo(1f, tween(ASSEMBLY_MILLIS, easing = LinearEasing)) else assembly.snapTo(1f)
    }
    // The enums have a fixed order, so these calls happen in the same order on every composition.
    val height = settlingOn(scene.drawnStoreys.toFloat(), animated)
    val explode = settlingOn(if (exploded) 1f else 0f, animated)
    val solid =
        BuildingPart.entries.associateWith {
            settlingOn(
                if (scene.stateOf(it) ==
                    PartState.SEEN
                ) {
                    1f
                } else {
                    0f
                },
                animated,
            )
        }
    val shown = SceneFeature.entries.associateWith { settlingOn(if (it in scene.features) 1f else 0f, animated) }
    val pinArrival = remember { mutableStateMapOf<String, Animatable<Float, AnimationVector1D>>() }
    val pinIds = scene.pins.map { it.findingId }
    LaunchedEffect(pinIds, animated) {
        pinArrival.keys.retainAll(pinIds.toSet())
        pinIds.filterNot { it in pinArrival }.forEach { id ->
            val arrival = Animatable(if (animated) 0f else 1f)
            pinArrival[id] = arrival
            // One after another, so several new findings do not land as one blur.
            if (animated) arrival.animateTo(1f, ChangeSpring)
        }
    }

    // Selecting a finding turns the view to its part of the building and pulses its pin a few times.
    val pulse = remember { Animatable(0f) }
    var pulsing by remember { mutableStateOf(false) }
    LaunchedEffect(selectedFindingId, mesh) {
        val index = scene.pins.indexOfFirst { it.findingId == selectedFindingId }
        if (index < 0) return@LaunchedEffect
        SketchCamera.yawShowing(mesh.anchors[index].normal)?.let { launch { view.turnTo(it, animated) } }
        if (animated) {
            pulsing = true
            repeat(PULSES) {
                pulse.snapTo(0f)
                pulse.animateTo(1f, tween(PULSE_MILLIS, easing = LinearEasing))
            }
            pulsing = false
        }
    }

    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(SKETCH_ASPECT)) {
        val width = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        // Projected once per camera position and reused by the drawing and by every pin: nothing is
        // projected again, and nothing is redrawn, until one of the values it reads changes.
        val frame by remember(mesh, width, heightPx, density) {
            derivedStateOf {
                SceneFrame.of(
                    mesh = mesh,
                    pose =
                        FramePose(
                            camera = view.camera,
                            height = height.value * stage(assembly.value, STOREYS_FROM, STOREYS_TO),
                            explode = explode.value.coerceIn(0f, 1f),
                        ),
                    width = width,
                    height = heightPx,
                    pinSpacing = PIN_SPACING_DP * density,
                )
            }
        }
        Canvas(
            Modifier
                .matchParentSize()
                .clipToBounds()
                .then(if (description.isEmpty()) Modifier else Modifier.semantics { contentDescription = description })
                .draggable(
                    state = rememberDraggableState { delta -> scope.launch { view.turnBy(delta * ORBIT_PER_PIXEL) } },
                    // Only sideways: a vertical drag is left to the page, which still scrolls over the sketch.
                    orientation = Orientation.Horizontal,
                    onDragStopped = { velocity -> view.fling(velocity, animated) },
                ).pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { scope.launch { view.reset(animated) } })
                }.pointerInput(Unit) {
                    detectDragGesturesAfterLongPress { change, drag ->
                        change.consume()
                        scope.launch { view.turnBy(drag.x * ORBIT_PER_PIXEL, drag.y * TILT_PER_PIXEL) }
                    }
                }.pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.count { it.pressed } >= 2) {
                                val factor = event.calculateZoom()
                                if (factor != 1f) scope.launch { view.zoomBy(factor) }
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }.pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            // A wheel zooms only with Ctrl held, so a plain wheel still scrolls the page.
                            if (event.type == PointerEventType.Scroll && event.keyboardModifiers.isCtrlPressed) {
                                val steps = event.changes.sumOf { it.scrollDelta.y.toDouble() }.toFloat()
                                scope.launch { view.zoomBy(if (steps < 0f) WHEEL_ZOOM else 1f / WHEEL_ZOOM) }
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                },
        ) {
            val built = assembly.value
            val motion =
                SceneMotion(
                    solid = { solid.getValue(it).value * stage(built, WALLS_FROM, WALLS_TO) },
                    shown = { shown.getValue(it).value * stage(built, FEATURES_FROM, FEATURES_TO) },
                    // A pin not registered yet is one frame old: hidden while animating, in place otherwise.
                    pin = { (pinArrival[it]?.value ?: if (animated) 0f else 1f) * stage(built, PINS_FROM, 1f) },
                    ground = stage(built, 0f, GROUND_TO),
                    pulse = pulse.value.takeIf { pulsing },
                )
            val renderer = SceneRenderer(this, frame, scene, paint, motion, density, material)
            renderer.draw()
            renderer.frontMarker(frontLabel)
            if (labelled) renderer.foundationLabel(foundationLabel)
            if (scene.storeys == null) renderer.unknownStoreysMark(questionMark)
            frame.pins.forEach { placed ->
                val pin = scene.pins[placed.index]
                renderer.pin(placed, pin, pin.findingId == selectedFindingId, PIN_RADIUS_DP, textMeasurer, numberStyle)
            }
        }
        // The pins are drawn on the canvas; these invisible targets make each one tappable and readable.
        scene.pins.forEachIndexed { index, pin ->
            PinTarget(
                label = pinLabel(pin),
                onClick = onFindingClick?.let { click -> { click(pin.findingId) } },
                modifier =
                    Modifier
                        .offset {
                            // Read here, in the layout phase, so a turning sketch moves the targets without recomposing.
                            val at = frame.pins[index].position
                            val half = PIN_TOUCH_DP * density / 2f
                            IntOffset((at.x - half).roundToInt(), (at.y - half).roundToInt())
                        }.size(PIN_TOUCH_DP.dp),
            )
        }
    }
}

private const val GROUND_TO = 0.18f
private const val STOREYS_FROM = 0.14f
private const val STOREYS_TO = 0.55f
private const val WALLS_FROM = 0.5f
private const val WALLS_TO = 0.78f
private const val FEATURES_FROM = 0.7f
private const val FEATURES_TO = 0.9f
private const val PINS_FROM = 0.82f
private const val WHEEL_ZOOM = 1.12f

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
