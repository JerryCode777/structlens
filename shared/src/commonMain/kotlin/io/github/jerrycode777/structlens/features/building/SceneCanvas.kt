package io.github.jerrycode777.structlens.features.building

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.features.findings.label
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.sketch_foundation_label
import io.github.jerrycode777.structlens.resources.sketch_front
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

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

/** A change settles like something with weight: quickly, with a little overshoot. */
private val ChangeSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 140f)

/** The part of the first assembly between [from] and [to] of its time, eased, as a fraction from 0 to 1. */
private fun stage(
    assembly: Float,
    from: Float,
    to: Float,
): Float = FastOutSlowInEasing.transform(((assembly - from) / (to - from)).coerceIn(0f, 1f))

/**
 * Sizes the drawing from the width it is offered: as wide as allowed up to its maximum, and as
 * high as the building needs at that width. With room for labels, the extra width becomes gutters
 * and the height still follows the building, not the gutters.
 */
private fun Modifier.sketchSize(
    aspect: Float,
    labels: Boolean,
): Modifier =
    layout { measurable, constraints ->
        val cap = (if (labels) MAX_LABELLED_WIDTH_DP else MAX_SKETCH_WIDTH_DP).dp.roundToPx()
        // Asked for its size with no width given, as intrinsic measurement does, it answers for a plain sketch.
        val offered = if (constraints.hasBoundedWidth) constraints.maxWidth else MAX_SKETCH_WIDTH_DP.dp.roundToPx()
        val width = minOf(offered, cap).coerceAtLeast(constraints.minWidth)
        val gutter = if (labels) labelGutterDp(width / density).dp.roundToPx() else 0
        val wanted = ((width - 2 * gutter) / aspect).roundToInt()
        val height = if (constraints.hasBoundedHeight) minOf(wanted, constraints.maxHeight) else wanted
        val placeable = measurable.measure(Constraints.fixed(width, height.coerceAtLeast(constraints.minHeight)))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

@Composable
internal fun SceneCanvas(
    scene: BuildingScene,
    material: ConstructionMaterial?,
    /** What a screen reader says for the drawing; empty leaves it out of the accessibility tree. */
    description: String,
    /** False for an illustration, which carries no words on the drawing. */
    labelled: Boolean,
    /** True to show finding titles in gutters when the drawing is wide enough for them. */
    showLabels: Boolean,
    /** False to install no pointer input at all. */
    interactive: Boolean,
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
    val titleStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface)
    val frontWord = stringResource(Res.string.sketch_front)
    val foundationWords = stringResource(Res.string.sketch_foundation_label)
    val frontLabel = remember(frontWord, labelStyle) { textMeasurer.measure(frontWord, labelStyle) }
    val foundationLabel = remember(foundationWords, labelStyle) { textMeasurer.measure(foundationWords, labelStyle) }
    val questionStyle = MaterialTheme.typography.headlineMedium.copy(color = paint.ghostEdge)
    val questionMark = remember(questionStyle) { textMeasurer.measure("?", questionStyle) }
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
    val selectedIndex = scene.pins.indexOfFirst { it.findingId == selectedFindingId }
    LaunchedEffect(selectedFindingId, mesh) {
        if (selectedIndex < 0) return@LaunchedEffect
        SketchCamera.yawShowing(mesh.anchors[selectedIndex].normal)?.let { launch { view.turnTo(it, animated) } }
        if (animated) {
            pulsing = true
            repeat(PULSES) {
                pulse.snapTo(0f)
                pulse.animateTo(1f, tween(PULSE_MILLIS, easing = LinearEasing))
            }
            pulsing = false
        }
    }

    // The size comes from layout, not from subcomposition, so the sketch can be measured intrinsically.
    var size by remember { mutableStateOf(IntSize.Zero) }
    val gutter = if (showLabels && scene.pins.isNotEmpty()) labelGutterDp(size.width / density) * density else 0f
    // Projected once per camera position and reused by the drawing, the labels and every pin: nothing
    // is projected again, and nothing is redrawn, until one of the values it reads changes.
    val frame by remember(mesh, size, gutter, density) {
        derivedStateOf {
            SceneFrame.of(
                mesh = mesh,
                pose =
                    FramePose(
                        camera = view.camera,
                        height = height.value * stage(assembly.value, STOREYS_FROM, STOREYS_TO),
                        explode = explode.value.coerceIn(0f, 1f),
                    ),
                width = size.width.toFloat(),
                height = size.height.toFloat(),
                pinSpacing = PIN_SPACING_DP * density,
                fitWidth = size.width - 2f * gutter,
            )
        }
    }
    val titles =
        remember(scene.pins, gutter, titleStyle) {
            if (gutter <= 0f) {
                emptyList()
            } else {
                val room = (gutter - (2 * LABEL_PAD_DP + LABEL_STUB_DP) * density).roundToInt().coerceAtLeast(1)
                scene.pins.map { pin ->
                    textMeasurer.measure(
                        text = "${pin.number}  ${pin.label}",
                        style = titleStyle,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = LABEL_LINES,
                        constraints = Constraints(maxWidth = room),
                    )
                }
            }
        }
    // Laid out again only when a pin moves on screen, and dropped entirely when they do not fit.
    val labels by remember(titles, density) {
        derivedStateOf {
            if (titles.isEmpty() || size == IntSize.Zero) {
                null
            } else {
                layoutPinLabels(
                    pins = frame.pins,
                    heights = titles.map { it.size.height + LABEL_PAD_DP * density },
                    frameWidth = frame.width,
                    frameHeight = frame.height,
                    gap = LABEL_GAP_DP * density,
                )
            }
        }
    }

    Box(modifier.sketchSize(mesh.aspect, showLabels && scene.pins.isNotEmpty()).onSizeChanged { size = it }) {
        Canvas(
            Modifier
                .matchParentSize()
                .clipToBounds()
                .then(if (description.isEmpty()) Modifier else Modifier.semantics { contentDescription = description })
                .then(if (interactive) Modifier.sketchGestures(view, animated) else Modifier),
        ) {
            if (size == IntSize.Zero) return@Canvas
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
            if (labelled) {
                renderer.frontMarker(frontLabel)
                renderer.foundationLabel(foundationLabel)
            }
            if (scene.storeys == null) renderer.unknownStoreysMark(questionMark)
            labels?.let { renderer.pinLabels(it, titles, gutter, selectedIndex) }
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
                            val at = frame.pins.getOrNull(index)?.position ?: ScreenPoint(0f, 0f)
                            val half = PIN_TOUCH_DP * density / 2f
                            IntOffset((at.x - half).roundToInt(), (at.y - half).roundToInt())
                        }.size(PIN_TOUCH_DP.dp),
            )
        }
    }
}

private const val ASSEMBLY_MILLIS = 2400
private const val PULSES = 3
private const val PULSE_MILLIS = 900
private const val PIN_RADIUS_DP = 11f

/** A pin's touch area: wider than the pin, never wide enough to reach its neighbour. */
private const val PIN_TOUCH_DP = 2 * PIN_RADIUS_DP + 6f
private const val PIN_SPACING_DP = 2 * PIN_RADIUS_DP + 6f
private const val LABEL_LINES = 2
private const val GROUND_TO = 0.18f
private const val STOREYS_FROM = 0.14f
private const val STOREYS_TO = 0.55f
private const val WALLS_FROM = 0.5f
private const val WALLS_TO = 0.78f
private const val FEATURES_FROM = 0.7f
private const val FEATURES_TO = 0.9f
private const val PINS_FROM = 0.82f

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
