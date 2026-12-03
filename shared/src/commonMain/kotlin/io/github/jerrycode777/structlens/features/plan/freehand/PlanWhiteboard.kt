package io.github.jerrycode777.structlens.features.plan.freehand

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.designsystem.ChoicePill
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.board_clear
import io.github.jerrycode777.structlens.resources.board_description
import io.github.jerrycode777.structlens.resources.board_fit
import io.github.jerrycode777.structlens.resources.board_full
import io.github.jerrycode777.structlens.resources.board_hint
import io.github.jerrycode777.structlens.resources.board_label_add
import io.github.jerrycode777.structlens.resources.board_label_cancel
import io.github.jerrycode777.structlens.resources.board_label_field
import io.github.jerrycode777.structlens.resources.board_pencil_only
import io.github.jerrycode777.structlens.resources.board_redo
import io.github.jerrycode777.structlens.resources.board_street
import io.github.jerrycode777.structlens.resources.board_tool_eraser
import io.github.jerrycode777.structlens.resources.board_tool_front
import io.github.jerrycode777.structlens.resources.board_tool_label
import io.github.jerrycode777.structlens.resources.board_tool_line
import io.github.jerrycode777.structlens.resources.board_tool_pen
import io.github.jerrycode777.structlens.resources.board_tool_rect
import io.github.jerrycode777.structlens.resources.board_undo
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource

/** What a finger does on the whiteboard. */
enum class BoardTool { PEN, LINE, RECT, ERASER, LABEL, FRONT }

internal const val BOARD_TAG = "plan-whiteboard"
internal const val BOARD_LABEL_FIELD_TAG = "plan-whiteboard-label"

/**
 * A whiteboard to draw the plan of a home on by hand, in the spirit of a sketching tool: a pen that
 * follows the hand, a canvas without edges and a faint grid of dots.
 *
 * - **One finger draws, two move and zoom.** A second finger cancels the stroke under way, so a
 *   resting hand that touches the screen moves the canvas instead of scribbling on it. A mouse draws
 *   with its button and zooms with its wheel.
 * - **Pen.** Follows the hand, smoothed by its speed. Holding still at the end of a stroke tidies it:
 *   a nearly straight stroke becomes a straight line, a closed one a rectangle or a clean closed shape.
 * - **Line and rectangle.** Exact from the start; a line near level or upright becomes exactly so.
 * - **Eraser.** Removes the whole strokes, words and marker it passes over.
 * - **Word.** A tap asks for a short word to write there. **Street.** A tap marks the street side.
 * - Undo, redo, clear, and "fit" to bring the whole drawing back into view.
 *
 * The whiteboard keeps no drawing of its own: [drawing] is what is shown and every finished action
 * is handed to [onDrawingChange] once, so the caller decides how to save it. The tool in hand, the
 * view and the history live here.
 *
 * - **Pencil only.** Once a stylus has touched the board, only the stylus (and a mouse) draws:
 *   a finger or a resting palm moves the page instead. A switch turns that off. The eraser end or
 *   button of a stylus erases whatever tool is in hand.
 *
 * @param startPencilOnly true to start with fingers moving the page instead of drawing.
 * @param overlay drawn over the ink in the same view, for example what was understood from the drawing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanWhiteboard(
    drawing: InkDrawing,
    onDrawingChange: (InkDrawing) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    initialTool: BoardTool = BoardTool.PEN,
    startPencilOnly: Boolean = false,
    overlay: (DrawScope.(CanvasView) -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val colors =
        InkColors(
            paper = scheme.surface,
            dot = scheme.outlineVariant,
            ink = StructLensTheme.palette.drawingLine,
            faint = StructLensTheme.palette.drawingUnknownLine,
            accent = scheme.primary,
            label = scheme.onSurface,
        )
    var tool by rememberSaveable { mutableStateOf(initialTool) }
    // One canvas unit is one density-independent pixel while nothing is magnified.
    val unit = LocalDensity.current.density
    var view by remember(unit) { mutableStateOf(CanvasView(scale = unit)) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val history = remember { InkHistory() }
    // Read on every frame so the buttons follow the history, which is not observable state.
    var historyTick by remember { mutableStateOf(0) }
    var inProgress by remember { mutableStateOf<InkStroke?>(null) }
    var eraserAt by remember { mutableStateOf<InkPoint?>(null) }
    var labelAt by remember { mutableStateOf<InkPoint?>(null) }
    var labelText by remember { mutableStateOf("") }
    var full by remember { mutableStateOf(false) }
    // Offered once a stylus has been seen on this board, and switched on by its first touch.
    var stylusSeen by rememberSaveable { mutableStateOf(startPencilOnly) }
    var pencilOnly by rememberSaveable { mutableStateOf(startPencilOnly) }
    val current by rememberUpdatedState(drawing)
    val change by rememberUpdatedState(onDrawingChange)
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.bodyMedium
    val streetStyle = MaterialTheme.typography.labelSmall
    val street = stringResource(Res.string.board_street)
    val fitMargin = with(LocalDensity.current) { FIT_MARGIN.toPx() }

    /**
     * Hands over a finished action, remembering what was there before so it can be undone. An
     * action that would not fit in what can be stored is not taken, and the board says it is full:
     * ink is never dropped silently.
     */
    fun commit(
        next: InkDrawing,
        before: InkDrawing = current,
    ) {
        if (next == before) return
        if (next.strokes.size + next.labels.size > before.strokes.size + before.labels.size && !next.fitsThePage()) {
            full = true
            return
        }
        full = false
        history.record(before)
        historyTick++
        change(next)
    }

    val description = stringResource(Res.string.board_description, drawing.strokes.size, drawing.labels.size)
    Box(modifier.background(colors.paper)) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { size = it }
                .testTag(BOARD_TAG)
                .semantics { contentDescription = description }
                .pointerInput(enabled, unit) {
                    if (!enabled) return@pointerInput
                    // The wheel of a mouse zooms about the pointer.
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type != PointerEventType.Scroll) continue
                            val wheel = event.changes.first()
                            val factor = if (wheel.scrollDelta.y > 0) 1 / WHEEL_ZOOM else WHEEL_ZOOM
                            view = view.zoomedBy(factor, wheel.position.x, wheel.position.y, unit)
                            wheel.consume()
                        }
                    }
                }.pointerInput(enabled, tool, unit, pencilOnly) {
                    if (!enabled) return@pointerInput
                    val eraserRadius = ERASER_RADIUS.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (down.type == PointerType.Stylus && !stylusSeen) {
                            stylusSeen = true
                            pencilOnly = true
                        }
                        // With "pencil only" a finger never draws: it moves the page, alone or with a second one.
                        val pageOnly = pencilOnly && down.type == PointerType.Touch
                        // The eraser end of a stylus erases, whatever tool is in hand.
                        val inHand = if (down.type == PointerType.Eraser) BoardTool.ERASER else tool
                        val start = current
                        val origin = view.toCanvas(down.position.x, down.position.y)
                        val builder = StrokeBuilder(origin, down.uptimeMillis)
                        var working = start
                        var tidied: InkStroke? = null
                        var moved = false
                        var transforming = pageOnly

                        fun erase(at: InkPoint) {
                            eraserAt = at
                            working = erased(working, at, eraserRadius / view.scale)
                        }
                        if (inHand == BoardTool.ERASER && !pageOnly) erase(origin)
                        while (true) {
                            // No event for a while means the hand is holding still.
                            val event = withTimeoutOrNull(StrokeBuilder.HOLD_MILLIS) { awaitPointerEvent() }
                            if (event == null) {
                                if (inHand == BoardTool.PEN && !transforming && tidied == null) {
                                    tidied = snapped(builder.finish())?.also { inProgress = it }
                                }
                                continue
                            }
                            val fingers = event.changes.count { it.pressed }
                            if (fingers >= 2 || (pageOnly && fingers == 1)) {
                                // A second finger: whatever was being drawn is dropped and the canvas moves.
                                transforming = true
                                inProgress = null
                                eraserAt = null
                                val centre = event.calculateCentroid(useCurrent = true)
                                val pan = event.calculatePan()
                                view =
                                    view
                                        .zoomedBy(
                                            event.calculateZoom(),
                                            centre.x,
                                            centre.y,
                                            unit,
                                        ).pannedBy(pan.x, pan.y)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                                continue
                            }
                            if (fingers == 0) {
                                val up = event.changes.firstOrNull { it.id == down.id }
                                if (!transforming) {
                                    val at = up?.position?.let { view.toCanvas(it.x, it.y) } ?: origin
                                    when (inHand) {
                                        BoardTool.PEN -> {
                                            val drawn = tidied ?: builder.finish()
                                            if (moved &&
                                                drawn.points.size > 1
                                            ) {
                                                commit(start.copy(strokes = start.strokes + drawn), start)
                                            }
                                        }

                                        BoardTool.LINE -> {
                                            if (moved) {
                                                commit(
                                                    start.copy(
                                                        strokes =
                                                            start.strokes + straightLine(origin, at),
                                                    ),
                                                    start,
                                                )
                                            }
                                        }

                                        BoardTool.RECT -> {
                                            if (moved) {
                                                commit(
                                                    start.copy(strokes = start.strokes + rectangle(origin, at)),
                                                    start,
                                                )
                                            }
                                        }

                                        BoardTool.ERASER -> {
                                            commit(working, start)
                                        }

                                        BoardTool.LABEL -> {
                                            labelText = ""
                                            labelAt = at
                                        }

                                        BoardTool.FRONT -> {
                                            commit(start.copy(front = at), start)
                                        }
                                    }
                                }
                                inProgress = null
                                eraserAt = null
                                break
                            }
                            if (transforming) continue
                            val finger = event.changes.firstOrNull { it.id == down.id && it.pressed } ?: continue
                            val at = view.toCanvas(finger.position.x, finger.position.y)
                            if (at.distanceTo(origin) > MOVE_SLOP / view.scale) moved = true
                            when (inHand) {
                                BoardTool.PEN -> {
                                    builder.add(at, finger.uptimeMillis)
                                    // Moving on after a hold takes the stroke back to freehand.
                                    if (tidied != null && !builder.isHeld(finger.uptimeMillis)) tidied = null
                                    inProgress = tidied ?: InkStroke(builder.points.toList())
                                }

                                BoardTool.LINE -> {
                                    inProgress = straightLine(origin, at)
                                }

                                BoardTool.RECT -> {
                                    inProgress = rectangle(origin, at)
                                }

                                BoardTool.ERASER -> {
                                    erase(at)
                                    if (working != current) change(working)
                                }

                                BoardTool.LABEL, BoardTool.FRONT -> {
                                    Unit
                                }
                            }
                            finger.consume()
                        }
                    }
                },
        ) {
            drawDotGrid(view, colors.dot, DOT_RADIUS.toPx(), DOT_MIN_GAP.toPx())
            val width = (INK_WIDTH * view.scale).coerceAtLeast(MIN_INK_WIDTH.toPx())
            drawing.strokes.forEach { drawInkStroke(it, view, colors.ink, width) }
            inProgress?.let { drawInkStroke(it, view, colors.ink, width) }
            drawing.labels.forEach { drawWord(it.text, it.at, view, unit, textMeasurer, labelStyle, colors.label) }
            drawing.front?.let { drawStreetMarker(it, view, street, textMeasurer, streetStyle, colors.accent) }
            overlay?.invoke(this, view)
            eraserAt?.let {
                val at = view.toScreen(it)
                drawCircle(colors.faint, ERASER_RADIUS.toPx(), Offset(at.x, at.y), style = Stroke(1.dp.toPx()))
            }
        }
        if (drawing.isEmpty && inProgress == null) {
            Text(
                text = stringResource(Res.string.board_hint),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center).widthIn(max = 360.dp).padding(Spacing.Xl),
            )
        }
        Toolbar(tool, enabled, Modifier.align(Alignment.TopCenter).padding(Spacing.Sm)) { tool = it }
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            modifier = Modifier.align(Alignment.BottomStart).padding(Spacing.Sm),
        ) {
            labelAt?.let { at ->
                WordEntry(
                    text = labelText,
                    onText = { labelText = it.take(InkLabel.MAX_LENGTH) },
                    onAdd = {
                        InkLabel
                            .textOf(
                                labelText,
                            )?.let { commit(current.copy(labels = current.labels + InkLabel(it, at))) }
                        labelAt = null
                    },
                    onCancel = { labelAt = null },
                )
            }
            if (full) {
                Text(
                    text = stringResource(Res.string.board_full),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.error,
                    modifier = Modifier.widthIn(max = 420.dp),
                )
            }
            // Keyed on the tick so the buttons are read again after every step of the history.
            val canUndo = remember(historyTick) { history.canUndo }
            val canRedo = remember(historyTick) { history.canRedo }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                SecondaryButton(
                    text = stringResource(Res.string.board_undo),
                    onClick = {
                        history.undo(current)?.let(change)
                        historyTick++
                    },
                    enabled = enabled && canUndo,
                )
                SecondaryButton(
                    text = stringResource(Res.string.board_redo),
                    onClick = {
                        history.redo(current)?.let(change)
                        historyTick++
                    },
                    enabled = enabled && canRedo,
                )
                SecondaryButton(
                    text = stringResource(Res.string.board_clear),
                    onClick = { commit(InkDrawing()) },
                    enabled = enabled && !drawing.isEmpty,
                )
                if (stylusSeen) {
                    ChoicePill(
                        label = stringResource(Res.string.board_pencil_only),
                        selected = pencilOnly,
                        onClick = { pencilOnly = !pencilOnly },
                    )
                }
                SecondaryButton(
                    text = stringResource(Res.string.board_fit),
                    onClick = {
                        val bounds = drawing.bounds()
                        val width = size.width.toFloat()
                        val height = size.height.toFloat()
                        view =
                            if (bounds == null) {
                                CanvasView(scale = unit)
                            } else {
                                CanvasView.fitting(bounds, width, height, fitMargin, unit)
                            }
                    },
                )
            }
        }
    }
}

/** The tools as a row of buttons where one is in hand. */
@Composable
private fun Toolbar(
    selected: BoardTool,
    enabled: Boolean,
    modifier: Modifier,
    onSelect: (BoardTool) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier =
            modifier
                .clip(StructLensShapes.Card)
                .background(scheme.surface)
                .border(Dimens.Hairline, scheme.outlineVariant, StructLensShapes.Card)
                .padding(Spacing.Xxs)
                .selectableGroup(),
    ) {
        BoardTool.entries.forEach { tool ->
            val isSelected = tool == selected
            val description = tool.label()
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(Dimens.TouchTarget)
                        .clip(StructLensShapes.Control)
                        .background(if (isSelected) scheme.primaryContainer else Color.Transparent)
                        .selectable(isSelected, enabled, Role.RadioButton) { onSelect(tool) }
                        .semantics { contentDescription = description },
            ) {
                val ink = if (isSelected) scheme.onPrimaryContainer else scheme.onSurface
                Canvas(Modifier.size(22.dp)) { drawToolIcon(tool, ink) }
            }
        }
    }
}

@Composable
private fun BoardTool.label(): String =
    stringResource(
        when (this) {
            BoardTool.PEN -> Res.string.board_tool_pen
            BoardTool.LINE -> Res.string.board_tool_line
            BoardTool.RECT -> Res.string.board_tool_rect
            BoardTool.ERASER -> Res.string.board_tool_eraser
            BoardTool.LABEL -> Res.string.board_tool_label
            BoardTool.FRONT -> Res.string.board_tool_front
        },
    )

/** The field for a word to write on the drawing, with its two buttons. */
@Composable
private fun WordEntry(
    text: String,
    onText: (String) -> Unit,
    onAdd: () -> Unit,
    onCancel: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clip(StructLensShapes.Card)
                .background(scheme.surface)
                .border(Dimens.Hairline, scheme.outlineVariant, StructLensShapes.Card)
                .padding(Spacing.Sm),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = onText,
            label = { Text(stringResource(Res.string.board_label_field)) },
            singleLine = true,
            shape = StructLensShapes.Control,
            modifier = Modifier.weight(1f).testTag(BOARD_LABEL_FIELD_TAG),
        )
        SecondaryButton(stringResource(Res.string.board_label_add), onAdd, enabled = text.isNotBlank())
        SecondaryButton(stringResource(Res.string.board_label_cancel), onCancel)
    }
}

/** A word of the drawing: it grows and shrinks with the drawing, like the ink around it. */
private fun DrawScope.drawWord(
    text: String,
    at: InkPoint,
    view: CanvasView,
    unit: Float,
    measurer: TextMeasurer,
    style: TextStyle,
    color: Color,
) {
    val layout = measurer.measure(text, style.copy(color = color))
    val on = view.toScreen(at)
    scale(view.scale / unit, pivot = Offset(on.x, on.y)) {
        drawText(layout, topLeft = Offset(on.x - layout.size.width / 2f, on.y - layout.size.height / 2f))
    }
}

/** The street side: a short heavy dash with its word, in the one accent colour. */
private fun DrawScope.drawStreetMarker(
    at: InkPoint,
    view: CanvasView,
    word: String,
    measurer: TextMeasurer,
    style: TextStyle,
    color: Color,
) {
    val on = view.toScreen(at)
    val reach = STREET_MARK.toPx()
    drawLine(color, Offset(on.x - reach, on.y), Offset(on.x + reach, on.y), STREET_LINE.toPx(), StrokeCap.Round)
    drawCircle(color, STREET_DOT.toPx(), Offset(on.x, on.y))
    val layout = measurer.measure(word.uppercase(), style.copy(color = color))
    drawText(layout, topLeft = Offset(on.x - layout.size.width / 2f, on.y + STREET_LINE.toPx() + 2.dp.toPx()))
}

private fun DrawScope.drawToolIcon(
    tool: BoardTool,
    color: Color,
) {
    val w = size.width
    val h = size.height
    val line = 1.8.dp.toPx()
    val stroke = Stroke(line, cap = StrokeCap.Round)
    when (tool) {
        BoardTool.PEN -> {
            // A freehand squiggle.
            val path =
                androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.08f, h * 0.7f)
                    cubicTo(w * 0.3f, h * 0.05f, w * 0.45f, h * 1.05f, w * 0.62f, h * 0.45f)
                    cubicTo(w * 0.7f, h * 0.2f, w * 0.85f, h * 0.3f, w * 0.92f, h * 0.55f)
                }
            drawPath(path, color, style = stroke)
        }

        BoardTool.LINE -> {
            drawLine(color, Offset(w * 0.1f, h * 0.85f), Offset(w * 0.9f, h * 0.15f), line, StrokeCap.Round)
        }

        BoardTool.RECT -> {
            drawRect(
                color,
                Offset(w * 0.12f, h * 0.22f),
                androidx.compose.ui.geometry
                    .Size(w * 0.76f, h * 0.56f),
                style = stroke,
            )
        }

        BoardTool.ERASER -> {
            drawRoundRect(
                color,
                Offset(w * 0.15f, h * 0.3f),
                androidx.compose.ui.geometry
                    .Size(w * 0.7f, h * 0.4f),
                androidx.compose.ui.geometry
                    .CornerRadius(h * 0.1f),
                style = stroke,
            )
            drawLine(color, Offset(w * 0.45f, h * 0.3f), Offset(w * 0.45f, h * 0.7f), line)
        }

        BoardTool.LABEL -> {
            drawLine(color, Offset(w * 0.2f, h * 0.2f), Offset(w * 0.8f, h * 0.2f), line, StrokeCap.Round)
            drawLine(color, Offset(w * 0.5f, h * 0.2f), Offset(w * 0.5f, h * 0.85f), line, StrokeCap.Round)
        }

        BoardTool.FRONT -> {
            drawLine(color, Offset(w * 0.1f, h * 0.55f), Offset(w * 0.9f, h * 0.55f), line * 1.6f, StrokeCap.Round)
            drawCircle(color, h * 0.1f, Offset(w * 0.5f, h * 0.55f))
            drawLine(color, Offset(w * 0.3f, h * 0.85f), Offset(w * 0.7f, h * 0.85f), line, StrokeCap.Round)
        }
    }
}

/** Width of the ink in canvas units, so it grows with the drawing when magnified. */
private const val INK_WIDTH = 2.6f
private val MIN_INK_WIDTH = 1.2.dp
private val DOT_RADIUS = 1.dp
private val DOT_MIN_GAP = 14.dp
private val ERASER_RADIUS = 14.dp
private val FIT_MARGIN = 72.dp
private val STREET_MARK = 22.dp
private val STREET_LINE = 4.dp
private val STREET_DOT = 5.dp
private const val MOVE_SLOP = 4f
private const val WHEEL_ZOOM = 1.12f
