package io.github.jerrycode777.structlens.features.photo

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.PhotoRegion
import io.github.jerrycode777.structlens.core.evidence.FramedPhoto
import io.github.jerrycode777.structlens.core.evidence.PlacedRegion
import io.github.jerrycode777.structlens.core.evidence.placedIn
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.StatusTone
import io.github.jerrycode777.structlens.designsystem.StructLensColors
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.onAccent
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.photo_marks_count
import io.github.jerrycode777.structlens.resources.photo_marks_none
import io.github.jerrycode777.structlens.resources.photo_marks_reading
import io.github.jerrycode777.structlens.resources.photo_pin_finding
import io.github.jerrycode777.structlens.resources.photo_pin_finding_titled
import io.github.jerrycode777.structlens.resources.photo_pin_no_finding
import io.github.jerrycode777.structlens.resources.photo_pin_weak_evidence
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** Width and height of the frame the synthetic demo illustrations are drawn in. */
const val DEMO_ILLUSTRATION_WIDTH = 400
const val DEMO_ILLUSTRATION_HEIGHT = 300

/**
 * Decodes the image of a [FramedPhoto], or returns null when the platform cannot read it. Marks
 * must be drawn over this image together with [FramedPhoto.orientation], never over the stored
 * photo, whose orientation is not known to the drawing code.
 */
suspend fun FramedPhoto.decodeOrNull(): ImageBitmap? =
    withContext(Dispatchers.Default) {
        try {
            bytes.decodeToImageBitmap()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            null
        }
    }

/**
 * A decoded [FramedPhoto] with a mark over every place in [pins]. Pass the photo's
 * [FramedPhoto.orientation] as [orientation], so the marks follow an image that is shown as stored.
 * The other parameters are those of the overload that takes the picture as content.
 */
@Composable
fun AnnotatedPhoto(
    bitmap: ImageBitmap,
    orientation: Int,
    pins: List<PhotoPin>,
    onPinClick: (PhotoPin) -> Unit,
    modifier: Modifier = Modifier,
    selectedFindingId: String? = null,
    findingTitles: Map<String, String> = emptyMap(),
    isReading: Boolean = false,
    zoomable: Boolean = true,
    animated: Boolean = true,
) {
    AnnotatedPhoto(
        pins = pins,
        imageWidth = bitmap.width,
        imageHeight = bitmap.height,
        onPinClick = onPinClick,
        modifier = modifier,
        orientation = orientation,
        selectedFindingId = selectedFindingId,
        findingTitles = findingTitles,
        isReading = isReading,
        zoomable = zoomable,
        animated = animated,
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * Any picture with a mark over every place in [pins]. [image] is given the whole component and has
 * to show a picture of [imageWidth] x [imageHeight] whole and centred (`ContentScale.Fit`); the
 * marks are placed on that assumption. For a demo illustration these are
 * [DEMO_ILLUSTRATION_WIDTH] and [DEMO_ILLUSTRATION_HEIGHT].
 *
 * Without a bounded height the component takes the height that fits the picture to its width.
 * The picture can be pinched to zoom and dragged while zoomed; a double tap zooms in on a spot and,
 * when zoomed, shows the whole picture again. Marks keep their size on screen and stay on their
 * place. A one-finger drag over a picture that is not zoomed is left to the page.
 *
 * @param orientation the EXIF orientation the picture still needs to be upright; 1 when it is.
 * @param selectedFindingId marks that open this finding are highlighted; the others step back.
 * @param findingTitles finding id to title: read aloud with the mark's number, and shown in a
 *   label beside the mark when there is room.
 * @param isReading true only while the picture is really being analysed: a scan is drawn over it
 *   and the marks wait; they arrive one by one when it turns false.
 * @param zoomable false leaves every gesture except a tap on a mark to the surroundings.
 * @param animated false shows the final state at once, for tests and for reduced motion.
 */
@Composable
fun AnnotatedPhoto(
    pins: List<PhotoPin>,
    imageWidth: Int,
    imageHeight: Int,
    onPinClick: (PhotoPin) -> Unit,
    modifier: Modifier = Modifier,
    orientation: Int = FramedPhoto.UPRIGHT,
    selectedFindingId: String? = null,
    findingTitles: Map<String, String> = emptyMap(),
    isReading: Boolean = false,
    zoomable: Boolean = true,
    animated: Boolean = true,
    image: @Composable () -> Unit,
) {
    val palette = StructLensTheme.palette
    val scheme = MaterialTheme.colorScheme
    val anySelected = selectedFindingId != null && pins.any { it.findingId == selectedFindingId }
    val styles =
        pins.map { pin ->
            val selected = anySelected && pin.findingId == selectedFindingId
            PinStyle(
                tone = pin.priority?.let(palette::toneOf) ?: palette.unknown,
                dashed = pin.findingId == null || pin.restsOnWeakEvidence,
                selected = selected,
                dimmed = anySelected && !selected,
            )
        }
    val summary =
        when {
            isReading -> stringResource(Res.string.photo_marks_reading)
            pins.isEmpty() -> stringResource(Res.string.photo_marks_none)
            else -> pluralStringResource(Res.plurals.photo_marks_count, pins.size, pins.size)
        }

    // One label for each finding, on its first mark; with a selection, only the selected one.
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = MaterialTheme.typography.labelMedium.copy(color = scheme.onSurface)
    val labels =
        remember(pins, findingTitles, selectedFindingId, labelStyle, density, measurer) {
            val maxWidth = with(density) { LabelMaxTextWidth.roundToPx() }
            val labelled = mutableSetOf<String>()
            pins.map { pin ->
                val id = pin.findingId ?: return@map null
                val title = findingTitles[id]
                if (title.isNullOrBlank() || (anySelected && id != selectedFindingId) || !labelled.add(id)) {
                    return@map null
                }
                measurer.measure(
                    text = title,
                    style = labelStyle,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = maxWidth),
                )
            }
        }

    // Read in the draw and placement phases only, so a running animation never recomposes anything.
    val fade: AnimationSpec<Float> = if (animated) tween(FADE_MILLIS) else snap()
    val reading = animateFloatAsState(if (isReading) 1f else 0f, fade)
    val marksShown = animateFloatAsState(if (isReading && animated) 0f else 1f, fade)
    val spotlight = animateFloatAsState(if (anySelected) 1f else 0f, fade)
    val scanPhase = if (isReading && animated) rememberScanPhase() else null
    val colors = MarkColors(halo = scheme.surface, scan = StructLensColors.InkAccent, bracket = StructLensColors.OnInk)

    var transform by remember { mutableStateOf(PhotoTransform.IDENTITY) }
    val scope = rememberCoroutineScope()
    val gestures =
        if (!zoomable) {
            Modifier
        } else {
            Modifier
                .pointerInput(Unit) { detectZoom(current = { transform }, onChange = { transform = it }) }
                .pointerInput(animated) {
                    detectTapGestures(
                        onDoubleTap = { tap ->
                            val from = transform
                            val to =
                                if (from.isZoomed) {
                                    PhotoTransform.IDENTITY
                                } else {
                                    from.changedBy(
                                        DOUBLE_TAP_ZOOM,
                                        0f,
                                        0f,
                                        tap.x,
                                        tap.y,
                                        size.width.toFloat(),
                                        size.height.toFloat(),
                                    )
                                }
                            if (animated) {
                                scope.launch {
                                    animate(0f, 1f, animationSpec = tween(FADE_MILLIS)) { fraction, _ ->
                                        transform = from.towards(to, fraction)
                                    }
                                }
                            } else {
                                transform = to
                            }
                        },
                    )
                }
        }

    Layout(
        content = {
            Box(
                propagateMinConstraints = true,
                modifier =
                    Modifier.graphicsLayer {
                        val current = transform.clampedTo(size.width, size.height)
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = current.scale
                        scaleY = current.scale
                        translationX = current.offsetX
                        translationY = current.offsetY
                    },
            ) { image() }
            Spacer(
                Modifier.drawBehind {
                    val current = transform.clampedTo(size.width, size.height)
                    val picture =
                        WHOLE_PICTURE
                            .placedIn(size.width, size.height, imageWidth, imageHeight)
                            .transformedBy(current)
                    drawScan(picture, reading.value, scanPhase?.value ?: STILL_SCAN_PHASE, colors)
                    val shown = marksShown.value
                    if (shown <= 0f || pins.isEmpty()) return@drawBehind
                    val placements =
                        placePins(
                            pins,
                            orientation,
                            size.width,
                            size.height,
                            imageWidth,
                            imageHeight,
                            PinSpacing.toPx(),
                            current,
                        )
                    drawSpotlight(placements, styles, spotlight.value * shown)
                    val labelPlacements =
                        placeLabels(
                            placements = placements,
                            sizes =
                                labels.map { label ->
                                    label?.let {
                                        LabelSize(
                                            width = it.size.width + 2 * LabelPaddingX.toPx(),
                                            height = it.size.height + 2 * LabelPaddingY.toPx(),
                                        )
                                    }
                                },
                            containerWidth = size.width,
                            containerHeight = size.height,
                            pinRadius = SelectedPinRadius.toPx(),
                            gap = LabelGap.toPx(),
                        )
                    placements.forEachIndexed { index, placement ->
                        val style = styles[index]
                        val alpha = shown * if (style.dimmed) DIMMED_ALPHA else 1f
                        drawArea(placement, style, colors.halo, alpha)
                        val label = labels[index]
                        val labelPlacement = labelPlacements[index]
                        if (label != null && labelPlacement != null) {
                            drawLabel(placement, labelPlacement, label, style, colors.halo, alpha)
                        }
                    }
                },
            )
            pins.forEachIndexed { index, pin ->
                // Keyed by what the mark is, so a mark that stays keeps its state and does not arrive again.
                key(pin.observationId, pin.region) {
                    PinMarker(
                        pin = pin,
                        style = styles[index],
                        halo = colors.halo,
                        description = pinDescription(pin, pin.findingId?.let(findingTitles::get)),
                        order = index,
                        isReading = isReading,
                        animated = animated,
                        onClick = { onPinClick(pin) },
                    )
                }
            }
        },
        modifier = modifier.clipToBounds().semantics { contentDescription = summary }.then(gestures),
    ) { measurables, constraints ->
        val frame = frameSize(constraints, imageWidth, imageHeight)
        val whole = Constraints.fixed(frame.width, frame.height)
        val picture = measurables[0].measure(whole)
        val areas = measurables[1].measure(whole)
        val markers = measurables.drop(2).map { it.measure(Constraints()) }
        val spacing = PinSpacing.toPx()
        layout(frame.width, frame.height) {
            picture.place(0, 0)
            areas.place(0, 0)
            // The transform is read here, so zooming only places the marks again.
            val width = frame.width.toFloat()
            val height = frame.height.toFloat()
            val placements =
                placePins(
                    pins,
                    orientation,
                    width,
                    height,
                    imageWidth,
                    imageHeight,
                    spacing,
                    transform.clampedTo(width, height),
                )
            markers.forEachIndexed { index, marker ->
                val placement = placements[index]
                marker.place(
                    x = (placement.x - marker.width / 2f).roundToInt(),
                    y = (placement.y - marker.height / 2f).roundToInt(),
                    zIndex = if (styles[index].selected) 1f else 0f,
                )
            }
        }
    }
}

/** How one mark looks. Dashed lines say "less certain" without relying on colour. */
private data class PinStyle(
    val tone: StatusTone,
    val dashed: Boolean,
    val selected: Boolean,
    /** Another finding is selected: this mark steps back. */
    val dimmed: Boolean,
)

private class MarkColors(
    val halo: Color,
    val scan: Color,
    val bracket: Color,
)

/** The component fills what it is given; a side left open follows the shape of the picture. */
internal fun frameSize(
    constraints: Constraints,
    imageWidth: Int,
    imageHeight: Int,
): IntSize {
    val known = imageWidth > 0 && imageHeight > 0
    val width =
        when {
            constraints.hasBoundedWidth -> constraints.maxWidth
            constraints.hasBoundedHeight && known -> constraints.maxHeight * imageWidth / imageHeight
            else -> imageWidth
        }.coerceAtLeast(constraints.minWidth)
    val height =
        when {
            constraints.hasBoundedHeight -> constraints.maxHeight
            known -> (width.toLong() * imageHeight / imageWidth).toInt()
            else -> imageHeight
        }.coerceAtLeast(constraints.minHeight)
    return IntSize(width.coerceAtLeast(0), height.coerceAtLeast(0))
}

/**
 * Pinch to zoom, and drag while zoomed. A one-finger drag is taken only while the picture is
 * zoomed and can still move that way, so a page that scrolls keeps scrolling over the picture.
 */
private suspend fun PointerInputScope.detectZoom(
    current: () -> PhotoTransform,
    onChange: (PhotoTransform) -> Unit,
) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        do {
            val event = awaitPointerEvent()
            val fingers = event.changes.count { it.pressed }
            val before = current()
            if (fingers > 1 || before.isZoomed) {
                val centroid = event.calculateCentroid(useCurrent = false)
                val pan = event.calculatePan()
                val after =
                    if (centroid.isSpecified) {
                        before.changedBy(
                            zoom = event.calculateZoom(),
                            panX = pan.x,
                            panY = pan.y,
                            centroidX = centroid.x,
                            centroidY = centroid.y,
                            width = size.width.toFloat(),
                            height = size.height.toFloat(),
                        )
                    } else {
                        before
                    }
                if (after != before) onChange(after)
                if (after != before || fingers > 1) {
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                }
            }
        } while (event.changes.any { it.pressed })
    }
}

/** Position of the scan band, from 0 to 1, running for as long as this is in the composition. */
@Composable
private fun rememberScanPhase(): State<Float> =
    rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(SCAN_MILLIS, easing = LinearEasing), RepeatMode.Restart),
    )

@Composable
private fun pinDescription(
    pin: PhotoPin,
    findingTitle: String?,
): String {
    val number = pin.number
    val base =
        when {
            pin.findingId == null || number == null -> stringResource(Res.string.photo_pin_no_finding)
            findingTitle != null -> stringResource(Res.string.photo_pin_finding_titled, number, findingTitle)
            else -> stringResource(Res.string.photo_pin_finding, number)
        }
    return if (pin.restsOnWeakEvidence) stringResource(Res.string.photo_pin_weak_evidence, base) else base
}

@Composable
private fun PinMarker(
    pin: PhotoPin,
    style: PinStyle,
    halo: Color,
    description: String,
    order: Int,
    isReading: Boolean,
    animated: Boolean,
    onClick: () -> Unit,
) {
    // 0 is not there yet, 1 is settled; the spring overshoots a little on the way.
    val arrival = remember { Animatable(if (animated) 0f else 1f) }
    // The ring that spreads from the spot where the mark lands; 1 means it is gone.
    val ripple = remember { Animatable(1f) }
    LaunchedEffect(isReading, animated) {
        when {
            !animated -> {
                arrival.snapTo(1f)
            }

            isReading -> {
                arrival.snapTo(0f)
            }

            arrival.value < 1f -> {
                delay(order * STAGGER_MILLIS)
                launch {
                    delay(RIPPLE_DELAY_MILLIS)
                    ripple.snapTo(0f)
                    ripple.animateTo(1f, tween(RIPPLE_MILLIS))
                }
                arrival.animateTo(1f, spring(dampingRatio = DROP_DAMPING, stiffness = DROP_STIFFNESS))
            }
        }
    }
    val presence =
        animateFloatAsState(if (style.dimmed) DIMMED_ALPHA else 1f, if (animated) tween(FADE_MILLIS) else snap())
    val pulse = if (style.selected && animated) rememberPulse() else null
    val hasNumber = pin.findingId != null && pin.number != null
    val radius =
        when {
            style.selected -> SelectedPinRadius
            hasNumber -> PinRadius
            else -> UnnumberedPinRadius
        }
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(Dimens.TouchTarget)
                // Rings spread around the place itself, so they are drawn outside the moving layer.
                .drawBehind {
                    val from = radius.toPx()
                    val spreading = ripple.value
                    if (spreading < 1f) {
                        drawCircle(
                            color = style.tone.accent.copy(alpha = (1f - spreading) * RING_ALPHA),
                            radius = from + (RippleReach.toPx() - from) * spreading,
                            style = Stroke(RingWidth.toPx()),
                        )
                    }
                    val beat = pulse?.value
                    if (beat != null) {
                        drawCircle(
                            color = style.tone.accent.copy(alpha = (1f - beat) * RING_ALPHA),
                            radius = from + PulseReach.toPx() * beat,
                            style = Stroke(RingWidth.toPx()),
                        )
                    }
                }.graphicsLayer {
                    val arrived = arrival.value
                    alpha = (arrived * ARRIVAL_FADE_SPEED).coerceIn(0f, 1f) * presence.value
                    translationY = (arrived - 1f) * DropHeight.toPx()
                    val scale = (ARRIVAL_FROM_SCALE + (1f - ARRIVAL_FROM_SCALE) * arrived).coerceAtLeast(0f)
                    scaleX = scale
                    scaleY = scale
                }.clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics {
                    contentDescription = description
                    selected = style.selected
                }.drawBehind { drawPin(style, halo, radius.toPx(), hasNumber) },
    ) {
        if (hasNumber) {
            Text(
                text = pin.number.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (style.dashed) style.tone.content else style.tone.onAccent,
                maxLines = 1,
                // The number is already part of the description read for the whole mark.
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

@Composable
private fun rememberPulse(): State<Float> =
    rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(PULSE_MILLIS), RepeatMode.Restart),
    )

/**
 * The circle: a soft shadow and a light rim so it reads on any photograph, solid for a finding,
 * hollow and dashed when less certain, and with a second ring when selected.
 */
private fun DrawScope.drawPin(
    style: PinStyle,
    halo: Color,
    radius: Float,
    hasNumber: Boolean,
) {
    val rim = RimWidth.toPx()
    val shadowCentre = center + Offset(0f, ShadowDrop.toPx())
    val shadowRadius = radius + ShadowSpread.toPx()
    drawCircle(
        brush =
            Brush.radialGradient(
                SHADOW_CORE to Color.Black.copy(alpha = SHADOW_ALPHA),
                1f to Color.Transparent,
                center = shadowCentre,
                radius = shadowRadius,
            ),
        radius = shadowRadius,
        center = shadowCentre,
    )
    drawCircle(halo, radius)
    if (style.dashed) {
        drawCircle(style.tone.container, radius - rim)
        drawCircle(
            color = style.tone.accent,
            radius = radius - rim - rim / 2,
            style = Stroke(rim, pathEffect = dashes()),
        )
        if (!hasNumber) drawCircle(style.tone.accent, rim * 1.5f)
    } else {
        drawCircle(style.tone.accent, radius - rim)
    }
    // A hairline around the rim keeps the edge crisp on a light wall.
    drawCircle(Color.Black.copy(alpha = HAIRLINE_ALPHA), radius, style = Stroke(1f))
    if (style.selected) {
        val ring = radius + SelectionGap.toPx()
        drawCircle(halo, ring, style = Stroke(RingWidth.toPx() + rim))
        drawCircle(style.tone.accent, ring, style = Stroke(RingWidth.toPx()))
    }
}

/** The reading state: the picture dimmed under a faint grid, a band sweeping down, viewfinder corners. */
private fun DrawScope.drawScan(
    picture: PlacedRegion,
    amount: Float,
    phase: Float,
    colors: MarkColors,
) {
    if (amount <= 0f) return
    val left = picture.left.coerceIn(0f, size.width)
    val top = picture.top.coerceIn(0f, size.height)
    val right = picture.right.coerceIn(0f, size.width)
    val bottom = picture.bottom.coerceIn(0f, size.height)
    val width = right - left
    val height = bottom - top
    if (width <= 0f || height <= 0f) return
    clipRect(left, top, right, bottom) {
        drawRect(Color.Black.copy(alpha = SCAN_DIM * amount), Offset(left, top), Size(width, height))
        val line = colors.scan.copy(alpha = SCAN_GRID_ALPHA * amount)
        val step = ScanGridStep.toPx()
        var x = left + step
        while (x < right) {
            drawLine(line, Offset(x, top), Offset(x, bottom), 1f)
            x += step
        }
        var y = top + step
        while (y < bottom) {
            drawLine(line, Offset(left, y), Offset(right, y), 1f)
            y += step
        }
        val band = height * SCAN_BAND_SHARE
        val edge = top + (height + band) * phase
        drawRect(
            brush =
                Brush.verticalGradient(
                    listOf(Color.Transparent, colors.scan.copy(alpha = SCAN_BAND_ALPHA * amount)),
                    startY = edge - band,
                    endY = edge,
                ),
            topLeft = Offset(left, edge - band),
            size = Size(width, band),
        )
        drawLine(
            colors.bracket.copy(alpha = SCAN_EDGE_ALPHA * amount),
            Offset(left, edge),
            Offset(right, edge),
            ScanEdgeWidth.toPx(),
        )
    }
    val inset = BracketInset.toPx()
    val reach = minOf(BracketLength.toPx(), width / 4, height / 4)
    val brackets =
        cornerPath(
            PlacedRegion(left + inset, top + inset, right - inset, bottom - inset),
            reach,
            reach,
        )
    drawPath(
        brackets,
        colors.bracket.copy(alpha = SCAN_EDGE_ALPHA * amount),
        style = Stroke(BracketWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

/** Darkens everything but the places of the selected finding. */
private fun DrawScope.drawSpotlight(
    placements: List<PinPlacement>,
    styles: List<PinStyle>,
    amount: Float,
) {
    if (amount <= 0f || styles.none { it.selected }) return
    val margin = SpotlightMargin.toPx()
    val path =
        Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, size.width, size.height))
            placements.forEachIndexed { index, placement ->
                if (!styles[index].selected) return@forEachIndexed
                val region = placement.region
                if (region.hasArea) {
                    addRect(
                        Rect(
                            region.left - margin,
                            region.top - margin,
                            region.right + margin,
                            region.bottom + margin,
                        ),
                    )
                } else {
                    addOval(Rect(Offset(region.centerX, region.centerY), SpotlightRadius.toPx()))
                }
            }
        }
    drawPath(path, Color.Black.copy(alpha = SPOTLIGHT_DIM * amount))
}

private val PlacedRegion.hasArea: Boolean get() = right > left || bottom > top

/** Four corner ticks of [region], each reaching [reachX] and [reachY] along its sides. */
private fun cornerPath(
    region: PlacedRegion,
    reachX: Float,
    reachY: Float,
): Path =
    Path().apply {
        for ((x, towardsX) in listOf(region.left to 1f, region.right to -1f)) {
            for ((y, towardsY) in listOf(region.top to 1f, region.bottom to -1f)) {
                moveTo(x + towardsX * reachX, y)
                lineTo(x, y)
                lineTo(x, y + towardsY * reachY)
            }
        }
    }

/** Corner ticks around a marked area, and a line from a circle that had to move back to its place. */
private fun DrawScope.drawArea(
    placement: PinPlacement,
    style: PinStyle,
    halo: Color,
    alpha: Float,
) {
    val region = placement.region
    val width = (if (style.selected) SelectedAreaWidth else AreaWidth).toPx()
    val under = width + RimWidth.toPx()
    val accent = style.tone.accent.copy(alpha = alpha)
    val light = halo.copy(alpha = alpha)
    val effect = if (style.dashed) dashes() else null
    if (placement.isNudged) {
        val from = Offset(placement.x, placement.y)
        val to = Offset(region.centerX, region.centerY)
        drawLine(light, from, to, strokeWidth = under)
        drawLine(accent, from, to, strokeWidth = width, pathEffect = effect)
        drawCircle(light, width * 2, to)
        drawCircle(accent, width * 1.25f, to)
    }
    if (region.hasArea) {
        val ticks =
            cornerPath(
                region,
                minOf(TickLength.toPx(), (region.right - region.left) / 3),
                minOf(TickLength.toPx(), (region.bottom - region.top) / 3),
            )
        drawPath(ticks, light, style = Stroke(under, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(ticks, accent, style = Stroke(width, pathEffect = effect, join = StrokeJoin.Round))
    }
}

/** A chip with the finding's title beside its mark, joined to it by a thin line. */
private fun DrawScope.drawLabel(
    pin: PinPlacement,
    label: LabelPlacement,
    text: TextLayoutResult,
    style: PinStyle,
    halo: Color,
    alpha: Float,
) {
    val rect = label.rect
    val accent = style.tone.accent.copy(alpha = alpha)
    val effect = if (style.dashed) dashes() else null
    val reach = (if (style.selected) SelectedPinRadius else PinRadius).toPx()
    val from = Offset(if (label.onRight) pin.x + reach else pin.x - reach, pin.y)
    val to = Offset(if (label.onRight) rect.left else rect.right, pin.y)
    drawLine(halo.copy(alpha = alpha), from, to, strokeWidth = LeaderWidth.toPx() + RimWidth.toPx())
    drawLine(accent, from, to, strokeWidth = LeaderWidth.toPx(), pathEffect = effect)
    val topLeft = Offset(rect.left, rect.top)
    val chip = Size(rect.right - rect.left, rect.bottom - rect.top)
    val corner = CornerRadius(chip.height / 2)
    drawRoundRect(
        Color.Black.copy(alpha = LABEL_SHADOW_ALPHA * alpha),
        topLeft + Offset(0f, ShadowDrop.toPx()),
        chip,
        corner,
    )
    drawRoundRect(halo.copy(alpha = alpha), topLeft, chip, corner)
    drawRoundRect(accent, topLeft, chip, corner, style = Stroke(LeaderWidth.toPx(), pathEffect = effect))
    drawText(text, topLeft = topLeft + Offset(LabelPaddingX.toPx(), LabelPaddingY.toPx()), alpha = alpha)
}

private fun DrawScope.dashes(): PathEffect = PathEffect.dashPathEffect(floatArrayOf(DashLength.toPx(), DashGap.toPx()))

private val WHOLE_PICTURE = PhotoRegion(0.0, 0.0, 1.0, 1.0)

private val PinRadius = 14.dp
private val UnnumberedPinRadius = 11.dp
private val SelectedPinRadius = 17.dp
private val SelectionGap = 4.dp
private val RingWidth = 2.dp
private val RimWidth = 2.dp
private val ShadowDrop = 1.5.dp
private val ShadowSpread = 4.dp
private val AreaWidth = 2.dp
private val SelectedAreaWidth = 3.dp
private val TickLength = 14.dp
private val DashLength = 4.dp
private val DashGap = 3.dp
private val LeaderWidth = 1.5.dp
private val LabelGap = 10.dp
private val LabelPaddingX = 10.dp
private val LabelPaddingY = 4.dp
private val LabelMaxTextWidth = 132.dp
private val SpotlightMargin = 6.dp
private val SpotlightRadius = 44.dp
private val DropHeight = 28.dp
private val RippleReach = 34.dp
private val PulseReach = 12.dp
private val ScanGridStep = 24.dp
private val ScanEdgeWidth = 1.5.dp
private val BracketInset = 10.dp
private val BracketLength = 22.dp
private val BracketWidth = 3.dp

/** Closest two circles may be: they do not cover each other, and each keeps most of its touch target. */
private val PinSpacing = 36.dp

private const val DOUBLE_TAP_ZOOM = 2.5f
private const val FADE_MILLIS = 260
private const val STAGGER_MILLIS = 110L
private const val RIPPLE_DELAY_MILLIS = 120L
private const val RIPPLE_MILLIS = 520
private const val PULSE_MILLIS = 1400
private const val SCAN_MILLIS = 1900
private const val DROP_DAMPING = 0.48f
private const val DROP_STIFFNESS = 320f
private const val ARRIVAL_FADE_SPEED = 3f
private const val ARRIVAL_FROM_SCALE = 0.7f
private const val DIMMED_ALPHA = 0.5f
private const val RING_ALPHA = 0.7f
private const val SHADOW_CORE = 0.62f
private const val SHADOW_ALPHA = 0.4f
private const val HAIRLINE_ALPHA = 0.28f
private const val LABEL_SHADOW_ALPHA = 0.22f
private const val SPOTLIGHT_DIM = 0.4f
private const val SCAN_DIM = 0.3f
private const val SCAN_GRID_ALPHA = 0.14f
private const val SCAN_BAND_SHARE = 0.24f
private const val SCAN_BAND_ALPHA = 0.45f
private const val SCAN_EDGE_ALPHA = 0.9f
private const val STILL_SCAN_PHASE = 0.5f
