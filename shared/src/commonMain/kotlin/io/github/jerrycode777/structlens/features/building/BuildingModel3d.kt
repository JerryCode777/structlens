package io.github.jerrycode777.structlens.features.building

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.domain.AppearanceColour
import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.onAccent
import io.github.jerrycode777.structlens.features.building.scene3d.OutlineSource
import io.github.jerrycode777.structlens.features.building.scene3d.Surface
import io.github.jerrycode777.structlens.features.building.scene3d.buildModelMesh
import io.github.jerrycode777.structlens.features.building.scene3d.levels
import io.github.jerrycode777.structlens.features.building.scene3d.modelPinsOf
import io.github.jerrycode777.structlens.features.building.scene3d.modelSpecOf
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.model3d_a11y
import io.github.jerrycode777.structlens.resources.model3d_caption_placeholder
import io.github.jerrycode777.structlens.resources.model3d_caption_scaled
import io.github.jerrycode777.structlens.resources.model3d_caption_schematic
import io.github.jerrycode777.structlens.resources.model3d_front
import io.github.jerrycode777.structlens.resources.model3d_front_assumed
import io.github.jerrycode777.structlens.resources.model3d_short_placeholder
import io.github.jerrycode777.structlens.resources.model3d_short_schematic
import io.github.jerrycode777.structlens.resources.model3d_storey
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.atan2
import kotlin.math.hypot

/** The tag of the 3D model's drawing, for tests. */
const val BUILDING_MODEL_TAG = "building-model-3d"

/** A part of the model whose colour the owner can choose. */
enum class ModelPart { WALLS, ROOF, DOORS, WINDOW_FRAMES }

/**
 * The building as a 3D model that can be turned, zoomed, taken apart and looked into: what the
 * owner drew and declared, raised into a small architectural model.
 *
 * It is built from the plan the owner confirmed, the declared number of storeys and material, and
 * the colours in [BuildingAssessment.appearance]. Whatever was not drawn or declared is drawn
 * translucent with dashed edges and named in the legend; it is never drawn as fact. With no plan at
 * all the model is a placeholder volume and says so. The model is a picture, not a calculation: it
 * shows no score and no verdict, and findings appear on it only where the rule engine produced
 * them and they have a place.
 *
 * It fills whatever size it is given, so it works as a whole screen and inside a card alike.
 *
 * @param state the camera and the views; make one with [rememberModelViewState] to read or set them.
 * @param animated false to show the model at rest: no build-up, no turning by itself, no easing.
 * @param interactive false to take no touch at all, for a picture inside a list.
 * @param showControls false to leave out the buttons and the notes, keeping the legend and the caption.
 * @param fullScreen whether the host shows the model over the whole screen right now.
 * @param onFullScreenChange asks the host to show the model over the whole screen, or to stop; null hides the button.
 * @param onFindingClick opens a finding whose pin was selected; null hides that button.
 * @param onOpenFindings opens the list of all findings, from the line that counts those with no place here.
 * @param onAppearanceChange receives the appearance with a colour the owner just chose; null hides painting.
 * The model stores nothing: the host saves it, and the model shows it when it comes back in [assessment].
 */
@Composable
fun BuildingModel3d(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    modifier: Modifier = Modifier,
    state: ModelViewState = rememberModelViewState(),
    animated: Boolean = true,
    interactive: Boolean = true,
    showControls: Boolean = true,
    fullScreen: Boolean = false,
    onFullScreenChange: ((Boolean) -> Unit)? = null,
    onFindingClick: ((String) -> Unit)? = null,
    onAppearanceChange: ((BuildingAppearance) -> Unit)? = null,
    onOpenFindings: (() -> Unit)? = null,
) {
    val spec = remember(assessment.profile, assessment.confirmedPlan, assessment.planSketch) { modelSpecOf(assessment) }
    val mesh = remember(spec) { buildModelMesh(spec) }
    val pins = remember(mesh, result, assessment.confirmedPlan) { modelPinsOf(assessment, result, mesh) }
    val renderer = remember(mesh, pins) { ModelRenderer(mesh, pins.pins) }
    val dark = StructLensTheme.isDark
    val scenery = remember(dark) { ModelScenery(dark) }
    val colors = remember(mesh, scenery, assessment.appearance) { ModelColors(mesh, scenery, assessment.appearance) }
    val moves = animated && remember { !systemPrefersReducedMotion() }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    SideEffect { state.panLimit = mesh.horizontalRadius }

    // Built up once when the model opens; a touch shows it whole at once. A view state the host
    // keeps remembers that it was built, so coming back to the model does not play it again.
    val entrance = moves && remember(state) { !state.built }
    val build = remember(mesh) { Animatable(if (entrance) 0f else 1f) }
    LaunchedEffect(mesh, entrance) {
        if (entrance) {
            val millis = minOf(BUILD_BASE_MILLIS + BUILD_LEVEL_MILLIS * mesh.levels, BUILD_MAX_MILLIS)
            build.animateTo(1f, tween(millis, easing = LinearEasing))
        } else {
            build.snapTo(1f)
        }
        state.built = true
    }
    LaunchedEffect(entrance, state.touched) {
        if (entrance && !state.touched) state.turnSlowly(SLOW_TURN_SWEEP, SLOW_TURN_MILLIS)
    }
    // Selecting a finding brings the part it is about round to the viewer, a little to one side.
    LaunchedEffect(state.selectedFindingId, pins) {
        val pin = pins.pins.firstOrNull { it.findingId == state.selectedFindingId } ?: return@LaunchedEffect
        if (hypot(pin.x, pin.z) < PIN_OFF_CENTRE) return@LaunchedEffect
        state.touched = true
        state.turnTo(atan2(pin.x, pin.z) + PIN_VIEW_OFFSET, moves)
    }
    val settle = if (moves) spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 70f) else snap()
    val explode = animateFloatAsState(if (state.exploded) 1f else 0f, settle)
    val structure = animateFloatAsState(if (state.structureOnly) 1f else 0f, settle)
    val lookInto = state.lookInto.coerceIn(0, spec.storeys - 1)
    val visible = animateFloatAsState(if (state.cutAway) lookInto + 1f else mesh.levels.toFloat(), settle)

    val palette = StructLensTheme.palette
    val textMeasurer = rememberTextMeasurer()
    val frontWords =
        when {
            spec.outlineSource == OutlineSource.PLACEHOLDER -> null
            spec.frontMarked -> stringResource(Res.string.model3d_front)
            else -> stringResource(Res.string.model3d_front_assumed)
        }
    val markerStyle =
        MaterialTheme.typography.labelSmall.copy(
            color = Color(scenery.marker).copy(alpha = 0.8f),
            fontWeight = FontWeight.SemiBold,
        )
    // A tablet: the buttons and the pins are larger there, like the tools of the whiteboard.
    var roomy by remember { mutableStateOf(false) }
    val numberStyle =
        (if (roomy) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelMedium)
            .copy(fontWeight = FontWeight.Bold)
    val storeyNames = (1..spec.storeys).map { stringResource(Res.string.model3d_storey, it) }
    val labels =
        remember(pins, frontWords, storeyNames, markerStyle, numberStyle, palette) {
            val tones = pins.pins.map { palette.toneOf(it.priority) }
            ModelLabels(
                front = frontWords?.let { textMeasurer.measure(it, markerStyle) },
                pinNumbers =
                    pins.pins.mapIndexed { index, pin ->
                        textMeasurer.measure(pin.number.toString(), numberStyle.copy(color = tones[index].onAccent))
                    },
                pinColors = tones.map { it.accent to it.onAccent },
                storeys = storeyNames.map { textMeasurer.measure(it, markerStyle) },
            )
        }
    val caption =
        stringResource(
            when {
                spec.outlineSource == OutlineSource.PLACEHOLDER -> Res.string.model3d_caption_placeholder
                spec.toScale -> Res.string.model3d_caption_scaled
                else -> Res.string.model3d_caption_schematic
            },
        )
    val description = stringResource(Res.string.model3d_a11y, caption)
    // The one line that is on screen whatever else is folded away.
    val shortCaption =
        stringResource(
            if (spec.outlineSource == OutlineSource.PLACEHOLDER) {
                Res.string.model3d_short_placeholder
            } else {
                Res.string.model3d_short_schematic
            },
        )

    val moment = remember { ModelMoment() }
    var painted by remember { mutableStateOf<ModelPart?>(null) }
    var barHeight by remember { mutableIntStateOf(0) }
    var legendHeight by remember { mutableIntStateOf(0) }
    var sideLegendWidth by remember { mutableIntStateOf(0) }
    var toolsHeight by remember { mutableIntStateOf(0) }
    var sideLegendHeight by remember { mutableIntStateOf(0) }
    var landscape by remember { mutableStateOf(true) }
    var wide by remember { mutableStateOf(false) }
    var tall by remember { mutableStateOf(true) }
    val selectedNumber = pins.pins.firstOrNull { it.findingId == state.selectedFindingId }?.number ?: -1
    // The gestures outlive a change of the plan: they read the model that is shown now, not the one they started with.
    val shown by rememberUpdatedState(renderer)
    val pinned by rememberUpdatedState(pins)
    val building by rememberUpdatedState(build)
    val canPaint by rememberUpdatedState(onAppearanceChange != null)

    Box(
        modifier
            .clipToBounds()
            .background(Color(scenery.skyBottom))
            .onSizeChanged {
                wide = it.width >= COMPACT_WIDTH_DP * density
                roomy = it.width >= ROOMY_WIDTH_DP * density
                landscape = it.width > it.height
                tall = it.height >= NOTES_HEIGHT_DP * density
            },
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .testTag(BUILDING_MODEL_TAG)
                .semantics { contentDescription = description }
                .then(
                    if (!interactive) {
                        Modifier
                    } else {
                        Modifier.modelGestures(
                            view = state,
                            scope = scope,
                            animated = moves,
                            worldPerPixel = { shown.distance / shown.view.focal },
                            onTouch = { building.let { if (it.value < 1f) scope.launch { it.snapTo(1f) } } },
                            onTap = { at ->
                                val reach = PIN_REACH_DP * density * if (roomy) ROOMY_PIN_SCALE else 1f
                                val pin = shown.pinAt(at.x, at.y, reach)
                                when {
                                    pin >= 0 -> {
                                        val id = pinned.pins[pin].findingId
                                        state.selectedFindingId = id.takeIf { it != state.selectedFindingId }
                                    }

                                    state.painting && canPaint -> {
                                        val drawn = shown.frame.pick(at.x, at.y)
                                        painted = if (drawn >= 0) partOf(shown.frame.surfaceAt(drawn)) else null
                                    }

                                    else -> {
                                        state.selectedFindingId = null
                                    }
                                }
                            },
                        )
                    },
                ),
        ) {
            // Everything below is read while drawing, so the camera and the animations redraw without recomposing.
            moment.yaw = state.yaw
            moment.pitch = state.pitch
            moment.zoom = state.zoom
            moment.panX = state.panX
            moment.panY = state.panY
            moment.panZ = state.panZ
            moment.build = state.builtSoFar ?: build.value
            moment.explode = explode.value
            moment.visibleLevels = visible.value
            moment.structure = structure.value
            moment.selectedNumber = selectedNumber
            moment.density = density
            moment.pinScale = if (roomy) ROOMY_PIN_SCALE else 1f
            // On a narrow screen the legend spans the width, and the model sits above it.
            moment.insetTop = barHeight.toFloat()
            // Beside a legend the row of findings still lies along the bottom.
            // In a picture that is wider than tall the open legend is beside the model and takes width;
            // in a tall one it is under the model, and takes height.
            val beside = wide && landscape
            moment.insetBottom =
                when {
                    !wide -> legendHeight.toFloat()
                    beside -> toolsHeight.toFloat()
                    else -> maxOf(toolsHeight, sideLegendHeight).toFloat()
                }
            moment.insetSide = if (beside) sideLegendWidth.toFloat() else 0f
            renderer.draw(this, moment, colors, scenery, labels)
        }
        if (showControls && interactive) {
            ModelViewBar(
                state = state,
                storeys = spec.storeys,
                lookInto = lookInto,
                canPaint = onAppearanceChange != null,
                fullScreen = fullScreen,
                onFullScreenChange = onFullScreenChange,
                onReset = { scope.launch { state.reset(moves) } },
                isDemo = assessment.isDemo,
                roomy = roomy,
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .onSizeChanged { barHeight = it.height }
                        .padding(Spacing.Sm),
            )
        }
        val tools: @Composable () -> Unit = {
            if (showControls && interactive) {
                if (state.painting && onAppearanceChange != null) {
                    ModelPaintBar(
                        part = painted,
                        onPick = { part, rgb -> onAppearanceChange(painted(assessment.appearance, part, rgb)) },
                    )
                }
                ModelFindingsBar(
                    pins = pins,
                    selectedFindingId = state.selectedFindingId,
                    onSelect = { id -> state.selectedFindingId = id.takeIf { it != state.selectedFindingId } },
                    onOpen = onFindingClick,
                    onOpenAll = onOpenFindings,
                )
            }
        }
        // Open beside the model where there is room, folded into one line on a phone, until the owner
        // chooses. While a finding is being read the legend steps aside unless the owner opened it.
        // A placeholder has a card to read over it: its legend starts folded too.
        val legendOpen =
            state.legendChosen
                ?: (wide && state.selectedFindingId == null && spec.outlineSource != OutlineSource.PLACEHOLDER)
        val legend: @Composable () -> Unit = {
            when {
                // A picture inside a list: only the line that says what it is.
                !interactive || !showControls -> {
                    ModelShortCaption(shortCaption, onShowLegend = null)
                }

                legendOpen -> {
                    ModelLegend(
                        spec = spec,
                        structureOnly = state.structureOnly,
                        // Where the model is short the notes would leave it no room: the legend and the caption stay.
                        showNotes = tall,
                        scenery = scenery,
                        caption = caption,
                        wallRgb = colors.walls,
                        onHide = { state.legendChosen = false },
                    )
                }

                else -> {
                    ModelShortCaption(shortCaption, onShowLegend = { state.legendChosen = true })
                }
            }
        }
        if (wide) {
            // With room to spare the legend goes to the far corner, clear of the front of the building.
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(TOOLS_SHARE)
                        .onSizeChanged { toolsHeight = it.height }
                        .padding(Spacing.Sm),
            ) { tools() }
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    // Only the open legend is wide enough to matter; the folded line is not.
                    .onSizeChanged {
                        val open = legendOpen && interactive && showControls
                        sideLegendWidth = if (open) it.width else 0
                        sideLegendHeight = if (open) it.height else 0
                    }.padding(Spacing.Sm),
            ) { legend() }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .onSizeChanged { legendHeight = it.height }
                        .padding(Spacing.Sm),
            ) {
                tools()
                legend()
            }
        }
    }
}

/** The part of the building a tapped surface is painted as, or null for a surface that has no colour to choose. */
private fun partOf(surface: Surface): ModelPart? =
    when (surface) {
        Surface.WALL, Surface.PARTITION, Surface.GHOST_WALL -> ModelPart.WALLS
        Surface.ROOF, Surface.GHOST_ROOF -> ModelPart.ROOF
        Surface.DOOR -> ModelPart.DOORS
        Surface.GLASS, Surface.FRAME -> ModelPart.WINDOW_FRAMES
        else -> null
    }

/**
 * [appearance] with the colour the owner chose for [part]: [rgb], or null to go back to the model's
 * own colour. A colour chosen for the walls is the colour of every storey's walls.
 */
internal fun painted(
    appearance: BuildingAppearance?,
    part: ModelPart,
    rgb: Int?,
): BuildingAppearance {
    val base = appearance ?: BuildingAppearance()
    val colour = rgb?.let(AppearanceColour::chosenByOwner)
    return when (part) {
        ModelPart.WALLS -> base.copy(wallColour = colour, storeyWallColours = emptyMap())
        ModelPart.ROOF -> base.copy(roofColour = colour)
        ModelPart.DOORS -> base.copy(doorColour = colour)
        ModelPart.WINDOW_FRAMES -> base.copy(windowFrameColour = colour)
    }
}

private const val BUILD_BASE_MILLIS = 900
private const val BUILD_LEVEL_MILLIS = 650
private const val BUILD_MAX_MILLIS = 4600
private const val SLOW_TURN_SWEEP = -0.9f
private const val SLOW_TURN_MILLIS = 16_000
private const val PIN_REACH_DP = 26f
private const val PIN_OFF_CENTRE = 0.3f
private const val PIN_VIEW_OFFSET = 0.45f
private const val COMPACT_WIDTH_DP = 600f
private const val ROOMY_WIDTH_DP = 700f
private const val ROOMY_PIN_SCALE = 1.3f
private const val TOOLS_SHARE = 0.55f
private const val NOTES_HEIGHT_DP = 420f

/**
 * The model as a still picture for a page that scrolls: it takes no touch, shows no buttons, and
 * marks the finding [selectedFindingId] by turning its pin towards the viewer. Its width over its
 * height is fixed, because the model has no size of its own.
 */
@Composable
fun BuildingModelPicture(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    modifier: Modifier = Modifier,
    selectedFindingId: String? = null,
) {
    val state = rememberModelViewState()
    LaunchedEffect(selectedFindingId) { state.selectedFindingId = selectedFindingId }
    BuildingModel3d(
        assessment = assessment,
        result = result,
        state = state,
        animated = false,
        interactive = false,
        showControls = false,
        modifier = modifier.aspectRatio(PICTURE_RATIO).clip(StructLensShapes.Control),
    )
}

/** Width over height of the model where it is a picture on a page. */
private const val PICTURE_RATIO = 4f / 3f
