package io.github.jerrycode777.structlens.features.location

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jerrycode777.structlens.core.location.DepartmentOutline
import io.github.jerrycode777.structlens.core.location.MapLabel
import io.github.jerrycode777.structlens.core.location.MapViewport
import io.github.jerrycode777.structlens.core.location.PeruDepartment
import io.github.jerrycode777.structlens.core.location.PeruMap
import io.github.jerrycode777.structlens.core.location.PeruMapProjection
import io.github.jerrycode777.structlens.core.location.boundsOf
import io.github.jerrycode777.structlens.core.location.chooseMapLabel
import io.github.jerrycode777.structlens.core.location.departmentAtScreen
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.SquareIconButton
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.location_map_description
import io.github.jerrycode777.structlens.resources.location_map_zoom_in
import io.github.jerrycode777.structlens.resources.location_map_zoom_out
import io.github.jerrycode777.structlens.resources.location_selected_none
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

private class MapColors(
    val paper: Color,
    val grid: Color,
    val shadow: Color,
    val land: Color,
    val border: Color,
    val pressed: Color,
    val selected: Color,
    val selectedLine: Color,
    val label: Color,
    val selectedLabel: Color,
    val ink: Color,
)

/**
 * The departments of Peru as a drawing to choose from, in the app's drawing language: paper, a
 * faint grid of meridians and parallels, hairline borders, and colour for one thing only, the
 * department that is selected. Nothing on it stands for a hazard, a zone or a kind of ground.
 *
 * A tap selects the department under the finger, or the nearest one for a tap just off the coast.
 * Names are written where they fit: the whole name, its three-letter code when only that fits, and
 * nothing in a department too small at the current size. Selecting a department brings it closer.
 * Two fingers zoom and move the map, a double tap zooms in on that spot or back out to the whole
 * country, and the two buttons do the same for whoever does not use gestures. While the whole
 * country is shown, a one-finger drag is left to the page so that it can scroll.
 *
 * Callao is smaller than a fingertip, so it has a marker in the sea beside it that selects it.
 *
 * The drawing is a way of choosing a name and nothing more: it is too coarse to say where a border runs.
 *
 * @param animated false to jump to the new view at once, for tests and still pictures.
 */
@Composable
internal fun PeruDepartmentMap(
    selected: PeruDepartment?,
    enabled: Boolean,
    onSelect: (PeruDepartment) -> Unit,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = StructLensTheme.isDark
    val colors =
        MapColors(
            paper = scheme.surface,
            grid = scheme.outlineVariant.copy(alpha = if (dark) 0.5f else 0.7f),
            shadow = Color.Black.copy(alpha = if (dark) 0.35f else 0.10f),
            land = scheme.surfaceVariant,
            border = scheme.outline,
            pressed = scheme.primary.copy(alpha = 0.16f),
            selected = scheme.primaryContainer,
            selectedLine = scheme.primary,
            label = scheme.onSurfaceVariant,
            selectedLabel = scheme.onPrimaryContainer,
            ink = StructLensTheme.palette.drawingLine,
        )
    val select by rememberUpdatedState(onSelect)
    val scope = rememberCoroutineScope()
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(fontSize = LABEL_SIZE)
    val labels = remember(textMeasurer, labelStyle) { MapLabels(textMeasurer, labelStyle) }

    var size by remember { mutableStateOf(IntSize.Zero) }
    var viewport by remember { mutableStateOf(MapViewport.WHOLE) }
    var pressed by remember { mutableStateOf<PeruDepartment?>(null) }
    // The department that was selected before this one, fading out while the new one fades in.
    var previous by remember { mutableStateOf<PeruDepartment?>(null) }
    var shown by remember { mutableStateOf(selected) }
    val fade = remember { Animatable(1f) }
    val travel = remember { Animatable(1f) }

    /** Moves the view to [target], gliding there unless animation is off. */
    suspend fun show(target: MapViewport) {
        val from = viewport
        if (!animated) {
            viewport = target
            return
        }
        travel.snapTo(0f)
        travel.animateTo(1f, tween(VIEW_MILLIS, easing = FastOutSlowInEasing)) {
            viewport =
                MapViewport(
                    scale = from.scale + (target.scale - from.scale) * value,
                    offsetX = from.offsetX + (target.offsetX - from.offsetX) * value,
                    offsetY = from.offsetY + (target.offsetY - from.offsetY) * value,
                )
        }
    }

    val density = androidx.compose.ui.platform.LocalDensity.current
    val paddingPx = with(density) { MAP_PADDING.toPx() }
    val marginPx = with(density) { SELECTION_MARGIN.toPx() }
    val markerOffset = with(density) { Offset(-CALLAO_MARKER_AWAY.toPx(), CALLAO_MARKER_DOWN.toPx()) }
    val markerReach = with(density) { CALLAO_MARKER_REACH.toPx() }
    val tolerancePx = with(density) { TAP_TOLERANCE.toPx() }

    // A new selection, from the map or from the list, is brought closer; none shows the whole country.
    LaunchedEffect(selected?.code, size) {
        if (size == IntSize.Zero) return@LaunchedEffect
        show(selectionViewport(selected, size.width.toFloat(), size.height.toFloat(), paddingPx, marginPx))
    }
    LaunchedEffect(selected?.code) {
        if (selected == shown) return@LaunchedEffect
        previous = shown
        shown = selected
        if (animated) {
            fade.snapTo(0f)
            fade.animateTo(1f, tween(FADE_MILLIS))
        }
        previous = null
    }

    fun projection() = PeruMapProjection(size.width.toFloat(), size.height.toFloat(), paddingPx)

    fun departmentAt(position: Offset): PeruDepartment? {
        val projection = projection()
        val marker = callaoMarker(projection, viewport, markerOffset)
        if (marker != null && hypot(position.x - marker.x, position.y - marker.y) <= markerReach) {
            return PeruMap.outlines.first { it.department.code == CALLAO }.department
        }
        return projection.departmentAtScreen(position.x, position.y, viewport, tolerancePx)
    }

    fun zoomBy(
        factor: Float,
        focus: Offset = Offset(size.width / 2f, size.height / 2f),
    ) {
        val target = viewport.zoomedBy(factor, focus.x, focus.y, size.width.toFloat(), size.height.toFloat())
        scope.launch { show(target) }
    }

    val description =
        stringResource(
            Res.string.location_map_description,
            selected?.name ?: stringResource(Res.string.location_selected_none),
        )
    Box(
        modifier
            .clip(StructLensShapes.Card)
            .background(colors.paper)
            .border(Dimens.Hairline, scheme.outlineVariant, StructLensShapes.Card),
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { size = it }
                .testTag(LOCATION_MAP_TAG)
                .semantics { contentDescription = description }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(
                        onPress = { position ->
                            pressed = departmentAt(position)
                            tryAwaitRelease()
                            pressed = null
                        },
                        onDoubleTap = { position ->
                            if (viewport.isZoomed) {
                                scope.launch {
                                    show(
                                        MapViewport.WHOLE,
                                    )
                                }
                            } else {
                                zoomBy(DOUBLE_TAP_ZOOM, position)
                            }
                        },
                        onTap = { position -> departmentAt(position)?.let { select(it) } },
                    )
                }.pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var travelled = 0f
                        do {
                            val event = awaitPointerEvent()
                            val fingers = event.changes.count { it.pressed }
                            val pan = event.calculatePan()
                            travelled += abs(pan.x) + abs(pan.y)
                            // One finger on the whole country belongs to the page. Past a small
                            // distance, one finger on a magnified map moves it; two always do.
                            val moving = fingers > 1 || (viewport.isZoomed && travelled > viewConfiguration.touchSlop)
                            if (moving) {
                                val centre = event.calculateCentroid(useCurrent = true)
                                val width = size.width.toFloat()
                                val height = size.height.toFloat()
                                viewport =
                                    viewport
                                        .zoomedBy(event.calculateZoom(), centre.x, centre.y, width, height)
                                        .pannedBy(pan.x, pan.y, width, height)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
        ) {
            val projection = PeruMapProjection(this.size.width, this.size.height, MAP_PADDING.toPx())
            drawMap(projection, viewport, colors, labels, shown, previous, fade.value, pressed, markerOffset)
        }
        // Bottom left is open sea while the whole country is shown, so the buttons cover no department.
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
            modifier = Modifier.align(Alignment.BottomStart).padding(Spacing.Sm),
        ) {
            SquareIconButton(
                stringResource(Res.string.location_map_zoom_in),
                { if (enabled) zoomBy(BUTTON_ZOOM) },
            ) { color ->
                drawSign(color, plus = true)
            }
            SquareIconButton(
                stringResource(Res.string.location_map_zoom_out),
                { if (enabled) zoomBy(1 / BUTTON_ZOOM) },
            ) { color ->
                drawSign(color, plus = false)
            }
        }
    }
}

/**
 * The view the map settles on for a selection: the selected department with room around it, or the
 * whole country when nothing is selected. Also what a test uses to know where a place is drawn.
 */
internal fun selectionViewport(
    selected: PeruDepartment?,
    width: Float,
    height: Float,
    padding: Float,
    margin: Float,
): MapViewport {
    val outline = PeruMap.outlines.firstOrNull { it.department == selected } ?: return MapViewport.WHOLE
    val bounds = PeruMapProjection(width, height, padding).boundsOf(outline)
    return MapViewport.fitting(bounds, width, height, margin, SELECTION_MAX_SCALE)
}

/** Where Callao's marker is on screen, or null if the map has no Callao. */
private fun callaoMarker(
    projection: PeruMapProjection,
    viewport: MapViewport,
    away: Offset,
): Offset? {
    val spot = PeruMap.labelSpots[CALLAO] ?: return null
    return Offset(
        viewport.screenX(projection.x(spot.anchor)) + away.x,
        viewport.screenY(projection.y(spot.anchor)) + away.y,
    )
}

/** Measured names of the departments, kept so that drawing a frame measures nothing twice. */
private class MapLabels(
    private val measurer: TextMeasurer,
    private val style: TextStyle,
) {
    private val cache = mutableMapOf<String, TextLayoutResult>()

    fun of(
        text: String,
        bold: Boolean,
        color: Color,
    ): TextLayoutResult =
        cache.getOrPut("$text|$bold|${color.value}") {
            measurer.measure(
                text,
                style.copy(color = color, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium),
            )
        }
}

private fun DrawScope.drawMap(
    projection: PeruMapProjection,
    viewport: MapViewport,
    colors: MapColors,
    labels: MapLabels,
    selected: PeruDepartment?,
    previous: PeruDepartment?,
    fade: Float,
    pressed: PeruDepartment?,
    markerOffset: Offset,
) {
    drawGraticule(projection, viewport, colors)
    val paths = PeruMap.outlines.associate { it.department.code to it.pathIn(projection, viewport) }
    // The country lifted a little off the paper.
    translate(SHADOW_X.toPx(), SHADOW_Y.toPx()) { paths.values.forEach { drawPath(it, colors.shadow) } }
    val border = Stroke(BORDER_LINE.toPx(), join = StrokeJoin.Round)
    paths.values.forEach { path ->
        drawPath(path, colors.land)
        drawPath(path, colors.border, style = border)
    }
    pressed?.let { paths[it.code] }?.let { drawPath(it, colors.pressed) }
    // Selection is the only thing colour says here. The outgoing one fades as the new one appears.
    val selectedLine = Stroke(SELECTED_LINE.toPx(), join = StrokeJoin.Round)
    previous?.let { paths[it.code] }?.let { drawPath(it, colors.selected, alpha = 1f - fade) }
    selected?.let { paths[it.code] }?.let { path ->
        drawPath(path, colors.selected, alpha = fade)
        drawPath(path, colors.selectedLine, alpha = fade * SELECTED_TINT)
        drawPath(path, colors.selectedLine, alpha = fade, style = selectedLine)
    }
    PeruMap.outlines.forEach { outline ->
        if (outline.department.code != CALLAO) drawName(outline, projection, viewport, colors, labels, selected)
    }
    drawCallaoMarker(projection, viewport, colors, labels, selected, markerOffset)
    drawScaleBar(projection, viewport, colors, labels)
}

/** Meridians and parallels every two degrees: the grid of a drawing, with nothing to read off it. */
private fun DrawScope.drawGraticule(
    projection: PeruMapProjection,
    viewport: MapViewport,
    colors: MapColors,
) {
    val line = GRID_LINE.toPx()
    val origin = projection.pointAt(0f, 0f)
    for (step in GRATICULE_RANGE) {
        val degrees = step * GRATICULE_DEGREES
        val x = viewport.screenX(projection.x(origin.copy(longitude = degrees.toDouble())))
        val y = viewport.screenY(projection.y(origin.copy(latitude = degrees.toDouble())))
        if (x in 0f..size.width) drawLine(colors.grid, Offset(x, 0f), Offset(x, size.height), line)
        if (y in 0f..size.height) drawLine(colors.grid, Offset(0f, y), Offset(size.width, y), line)
    }
}

/** Writes the name of a department in its widest part: whole, as its code, or not at all. */
private fun DrawScope.drawName(
    outline: DepartmentOutline,
    projection: PeruMapProjection,
    viewport: MapViewport,
    colors: MapColors,
    labels: MapLabels,
    selected: PeruDepartment?,
) {
    val department = outline.department
    val spot = PeruMap.labelSpots.getValue(department.code)
    val isSelected = department == selected
    val color = if (isSelected) colors.selectedLabel else colors.label
    val full = labels.of(department.name, isSelected, color)
    val short = labels.of(department.code, isSelected, color)
    val perDegree = projection.unitsPerDegree * viewport.scale
    val perDegreeOfLongitude = projection.unitsPerDegreeOfLongitude * viewport.scale
    // The name is centred on the spot, so the narrower side decides how wide it can be.
    val roomWidth = 2 * min(spot.reachWest, spot.reachEast).toFloat() * perDegreeOfLongitude * LABEL_ROOM
    val roomHeight = 2 * spot.clearance.toFloat() * perDegree * LABEL_ROOM
    val layout =
        when (
            chooseMapLabel(
                roomWidth = roomWidth,
                roomHeight = roomHeight,
                fullWidth = full.size.width.toFloat(),
                shortWidth = short.size.width.toFloat(),
                textHeight = full.size.height.toFloat(),
            )
        ) {
            MapLabel.FULL -> full
            MapLabel.SHORT -> short
            MapLabel.NONE -> return
        }
    val x = viewport.screenX(projection.x(spot.anchor)) - layout.size.width / 2f
    val y = viewport.screenY(projection.y(spot.anchor)) - layout.size.height / 2f
    if (x + layout.size.width < 0f || y + layout.size.height < 0f || x > size.width || y > size.height) return
    drawText(layout, topLeft = Offset(x, y))
}

/** Callao's marker: a ring in the sea joined to the place by a short line, with its name beside it. */
private fun DrawScope.drawCallaoMarker(
    projection: PeruMapProjection,
    viewport: MapViewport,
    colors: MapColors,
    labels: MapLabels,
    selected: PeruDepartment?,
    markerOffset: Offset,
) {
    val spot = PeruMap.labelSpots[CALLAO] ?: return
    val place = Offset(viewport.screenX(projection.x(spot.anchor)), viewport.screenY(projection.y(spot.anchor)))
    val marker = place + markerOffset
    val isSelected = selected?.code == CALLAO
    val radius = CALLAO_MARKER_RADIUS.toPx()
    drawLine(colors.ink, place, marker, BORDER_LINE.toPx(), StrokeCap.Round)
    drawCircle(if (isSelected) colors.selectedLine else colors.paper, radius, marker)
    drawCircle(
        if (isSelected) colors.selectedLine else colors.ink,
        radius,
        marker,
        style = Stroke(SELECTED_LINE.toPx()),
    )
    drawCircle(if (isSelected) colors.paper else colors.ink, radius / 3, marker)
    val name = labels.of("Callao", isSelected, if (isSelected) colors.selectedLine else colors.label)
    val x = marker.x - radius - CALLAO_LABEL_GAP.toPx() - name.size.width
    if (x >= 0f) drawText(name, topLeft = Offset(x, marker.y - name.size.height / 2f))
}

/** A small scale bar, so that a zoomed view still says roughly how big what it shows is. */
private fun DrawScope.drawScaleBar(
    projection: PeruMapProjection,
    viewport: MapViewport,
    colors: MapColors,
    labels: MapLabels,
) {
    val perKilometre = projection.unitsPerDegree * viewport.scale / KILOMETRES_PER_DEGREE
    val kilometres = SCALE_BAR_STEPS.lastOrNull { it * perKilometre <= SCALE_BAR_MAX.toPx() } ?: return
    val length = kilometres * perKilometre
    val left = SCALE_BAR_INSET.toPx()
    val tick = SCALE_BAR_TICK.toPx()
    // Top left, clear of the zoom buttons: the name of the length above its bar.
    val y = SCALE_BAR_INSET.toPx() + tick + labels.of("0 km", false, colors.label).size.height
    val line = BORDER_LINE.toPx()
    drawLine(colors.ink, Offset(left, y), Offset(left + length, y), line)
    drawLine(colors.ink, Offset(left, y - tick), Offset(left, y), line)
    drawLine(colors.ink, Offset(left + length, y - tick), Offset(left + length, y), line)
    val text = labels.of("$kilometres km", false, colors.label)
    drawText(text, topLeft = Offset(left, y - tick - text.size.height))
}

private fun DrawScope.drawSign(
    color: Color,
    plus: Boolean,
) {
    val width = SIGN_LINE.toPx()
    val reach = size.minDimension * SIGN_REACH
    val centre = Offset(size.width / 2, size.height / 2)
    drawLine(color, centre - Offset(reach, 0f), centre + Offset(reach, 0f), width, StrokeCap.Round)
    if (plus) drawLine(color, centre - Offset(0f, reach), centre + Offset(0f, reach), width, StrokeCap.Round)
}

private fun DepartmentOutline.pathIn(
    projection: PeruMapProjection,
    viewport: MapViewport,
): Path =
    Path().apply {
        ring.forEachIndexed { index, point ->
            val x = viewport.screenX(projection.x(point))
            val y = viewport.screenY(projection.y(point))
            if (index == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

private const val CALLAO = "CAL"

/** Space left around the country inside the drawing; a test needs it to tap where a department is drawn. */
internal val MAP_PADDING = 12.dp

/** Room left around a selected department when the map closes in on it. */
internal val SELECTION_MARGIN = 28.dp

/** A selected department is never magnified more than this, so its neighbours stay in sight. */
internal const val SELECTION_MAX_SCALE = 3.2f
private val TAP_TOLERANCE = 10.dp
private val BORDER_LINE = 1.dp
private val GRID_LINE = 0.75.dp
private val SELECTED_LINE = 2.dp
private val SHADOW_X = 2.dp
private val SHADOW_Y = 3.dp
private val LABEL_SIZE = 10.sp
private const val LABEL_ROOM = 0.86f

/** How much of the outline's colour is washed over the selected department. */
private const val SELECTED_TINT = 0.16f
private val CALLAO_MARKER_AWAY = 26.dp
private val CALLAO_MARKER_DOWN = 8.dp
private val CALLAO_MARKER_RADIUS = 6.dp
private val CALLAO_MARKER_REACH = 20.dp
private val CALLAO_LABEL_GAP = 4.dp
private val SCALE_BAR_MAX = 72.dp
private val SCALE_BAR_INSET = 10.dp
private val SCALE_BAR_TICK = 4.dp
private val SCALE_BAR_STEPS = listOf(25, 50, 100, 200, 500)
private const val KILOMETRES_PER_DEGREE = 111f
private const val GRATICULE_DEGREES = 2
private val GRATICULE_RANGE = -45..5
private val SIGN_LINE = 1.8.dp
private const val SIGN_REACH = 0.3f
private const val VIEW_MILLIS = 450
private const val FADE_MILLIS = 260
private const val DOUBLE_TAP_ZOOM = 2.2f
private const val BUTTON_ZOOM = 1.6f
