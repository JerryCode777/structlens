package io.github.jerrycode777.structlens.features.plan.freehand

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.PlanDimension
import io.github.jerrycode777.structlens.core.domain.PlanSymbolKind
import io.github.jerrycode777.structlens.designsystem.ChoicePill
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.QuietButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.welcome.GuideSpot
import io.github.jerrycode777.structlens.features.welcome.guideSpot
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.board_clear
import io.github.jerrycode777.structlens.resources.board_clear_confirm
import io.github.jerrycode777.structlens.resources.board_clear_keep
import io.github.jerrycode777.structlens.resources.board_clear_question
import io.github.jerrycode777.structlens.resources.board_description
import io.github.jerrycode777.structlens.resources.board_fit
import io.github.jerrycode777.structlens.resources.board_full
import io.github.jerrycode777.structlens.resources.board_hint
import io.github.jerrycode777.structlens.resources.board_label_add
import io.github.jerrycode777.structlens.resources.board_label_cancel
import io.github.jerrycode777.structlens.resources.board_label_field
import io.github.jerrycode777.structlens.resources.board_measure_field
import io.github.jerrycode777.structlens.resources.board_measure_set
import io.github.jerrycode777.structlens.resources.board_measure_skip
import io.github.jerrycode777.structlens.resources.board_measure_unknown
import io.github.jerrycode777.structlens.resources.board_measure_value
import io.github.jerrycode777.structlens.resources.board_pencil_only
import io.github.jerrycode777.structlens.resources.board_redo
import io.github.jerrycode777.structlens.resources.board_room_bathroom
import io.github.jerrycode777.structlens.resources.board_room_bedroom
import io.github.jerrycode777.structlens.resources.board_room_garage
import io.github.jerrycode777.structlens.resources.board_room_kitchen
import io.github.jerrycode777.structlens.resources.board_room_living
import io.github.jerrycode777.structlens.resources.board_room_patio
import io.github.jerrycode777.structlens.resources.board_room_shop
import io.github.jerrycode777.structlens.resources.board_room_stairs
import io.github.jerrycode777.structlens.resources.board_selected_delete
import io.github.jerrycode777.structlens.resources.board_selected_duplicate
import io.github.jerrycode777.structlens.resources.board_short_eraser
import io.github.jerrycode777.structlens.resources.board_short_front
import io.github.jerrycode777.structlens.resources.board_short_label
import io.github.jerrycode777.structlens.resources.board_short_line
import io.github.jerrycode777.structlens.resources.board_short_measure
import io.github.jerrycode777.structlens.resources.board_short_pen
import io.github.jerrycode777.structlens.resources.board_short_rect
import io.github.jerrycode777.structlens.resources.board_short_select
import io.github.jerrycode777.structlens.resources.board_short_stamp
import io.github.jerrycode777.structlens.resources.board_stamp_column
import io.github.jerrycode777.structlens.resources.board_stamp_door
import io.github.jerrycode777.structlens.resources.board_stamp_stairs
import io.github.jerrycode777.structlens.resources.board_stamp_window
import io.github.jerrycode777.structlens.resources.board_street
import io.github.jerrycode777.structlens.resources.board_tool_eraser
import io.github.jerrycode777.structlens.resources.board_tool_front
import io.github.jerrycode777.structlens.resources.board_tool_label
import io.github.jerrycode777.structlens.resources.board_tool_line
import io.github.jerrycode777.structlens.resources.board_tool_measure
import io.github.jerrycode777.structlens.resources.board_tool_pen
import io.github.jerrycode777.structlens.resources.board_tool_rect
import io.github.jerrycode777.structlens.resources.board_tool_select
import io.github.jerrycode777.structlens.resources.board_tool_stamp
import io.github.jerrycode777.structlens.resources.board_undo
import io.github.jerrycode777.structlens.resources.board_zoom_in
import io.github.jerrycode777.structlens.resources.board_zoom_level
import io.github.jerrycode777.structlens.resources.board_zoom_out
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource

/** What a finger does on the whiteboard. */
enum class BoardTool { PEN, LINE, RECT, STAMP, MEASURE, SELECT, ERASER, LABEL, FRONT }

internal const val BOARD_TAG = "plan-whiteboard"
internal const val BOARD_LABEL_FIELD_TAG = "plan-whiteboard-label"
internal const val BOARD_MEASURE_FIELD_TAG = "plan-whiteboard-measure"
internal const val BOARD_ZOOM_OUT_TAG = "plan-whiteboard-zoom-out"
internal const val BOARD_ZOOM_IN_TAG = "plan-whiteboard-zoom-in"
internal const val BOARD_ZOOM_LEVEL_TAG = "plan-whiteboard-zoom-level"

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
 * - **Stamp.** A tap places a door, a window, a column or stairs, chosen in a row under the tools.
 * - **Measure.** A line with a tick at each end; once drawn, the board asks how many metres it is.
 *   The number is the owner's word and is only written beside the line: nothing is measured.
 * - **Move.** A tap picks up a stroke or a word; dragging moves it, and two buttons copy or delete it.
 * - **Eraser.** Removes the whole strokes, words and marker it passes over.
 * - **Word.** A tap asks for a short word to write there. **Street.** A tap marks the street side.
 * - Undo, redo, clear (asked twice), zoom out and in with the magnification between them, and
 *   "fit" to bring the whole drawing back into view.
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
 * @param hint what the empty board says in words; null for its usual sentence.
 * @param ghost true to have the empty board draw a small example by itself, once, until it is touched.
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
    hint: String? = null,
    ghost: Boolean = false,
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
    // What the move tool holds, and the drawing as it looks while that is being dragged.
    var selected by remember { mutableStateOf<InkTarget?>(null) }
    var moving by remember { mutableStateOf<InkDrawing?>(null) }
    var confirmingClear by remember { mutableStateOf(false) }
    var stampKind by rememberSaveable { mutableStateOf(PlanSymbolKind.DOOR) }
    var measureInProgress by remember { mutableStateOf<InkMeasure?>(null) }
    // The measure line whose length is being asked for, by its place in the list, and what was typed.
    var measureAsked by remember { mutableStateOf<Int?>(null) }
    var measureText by remember { mutableStateOf("") }
    // The example the empty board draws: under way from 0 to 1, and gone at the first touch.
    var touched by remember { mutableStateOf(false) }
    val ghostProgress = remember { Animatable(0f) }
    if (ghost) {
        LaunchedEffect(Unit) { ghostProgress.animateTo(1f, tween(GHOST_MILLIS, easing = LinearEasing)) }
    }
    // Offered once a stylus has been seen on this board, and switched on by its first touch.
    var stylusSeen by rememberSaveable { mutableStateOf(startPencilOnly) }
    var pencilOnly by rememberSaveable { mutableStateOf(startPencilOnly) }
    val current by rememberUpdatedState(drawing)
    val change by rememberUpdatedState(onDrawingChange)
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.bodyMedium
    val streetStyle = MaterialTheme.typography.labelSmall
    val street = stringResource(Res.string.board_street)
    val measureUnknown = stringResource(Res.string.board_measure_unknown)
    val measureValue = stringResource(Res.string.board_measure_value, METRES_SLOT)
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
        if (next.pieces > before.pieces && !next.fitsThePage()) {
            full = true
            return
        }
        full = false
        history.record(before)
        historyTick++
        change(next)
    }

    val description = stringResource(Res.string.board_description, drawing.strokes.size, drawing.labels.size)
    val held = selected?.takeIf { tool == BoardTool.SELECT && drawing.has(it) }
    val shown = moving ?: drawing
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
                            // A sideways slide of two fingers on a trackpad is not a zoom and is left alone.
                            val factor = wheelZoomFactor(wheel.scrollDelta.y) ?: continue
                            view = view.zoomedBy(factor, wheel.position.x, wheel.position.y, unit)
                            wheel.consume()
                        }
                    }
                }.pointerInput(enabled, tool, unit, pencilOnly) {
                    if (!enabled) return@pointerInput
                    val eraserRadius = ERASER_RADIUS.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        touched = true
                        confirmingClear = false
                        measureAsked = null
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
                        // The move tool picks up what is under the finger; a tap on empty paper lets go.
                        val picked =
                            if (inHand == BoardTool.SELECT && !pageOnly) {
                                start.targetAt(origin, PICK_RADIUS.toPx() / view.scale).also { selected = it }
                            } else {
                                null
                            }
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
                                moving = null
                                measureInProgress = null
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

                                        BoardTool.SELECT -> {
                                            moving?.let { commit(it, start) }
                                            // A measure line that is held can be given its length, or a new one.
                                            (picked as? InkTarget.Measure)?.let { held ->
                                                measureText =
                                                    current.measures
                                                        .getOrNull(
                                                            held.index,
                                                        )?.metres
                                                        ?.let(::metresText)
                                                        .orEmpty()
                                                measureAsked = held.index
                                            }
                                        }

                                        BoardTool.STAMP -> {
                                            commit(
                                                start.copy(symbols = start.symbols + InkSymbol(stampKind, at)),
                                                start,
                                            )
                                        }

                                        BoardTool.MEASURE -> {
                                            if (moved) {
                                                commit(
                                                    start.copy(measures = start.measures + InkMeasure(origin, at)),
                                                    start,
                                                )
                                                if (!full) {
                                                    measureText = ""
                                                    measureAsked = start.measures.size
                                                }
                                            }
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
                                moving = null
                                measureInProgress = null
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

                                BoardTool.SELECT -> {
                                    if (picked != null && moved) moving = start.moved(picked, at - origin)
                                }

                                BoardTool.MEASURE -> {
                                    measureInProgress = InkMeasure(origin, at)
                                }

                                BoardTool.LABEL, BoardTool.FRONT, BoardTool.STAMP -> {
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
            if (ghost && !touched && shown.isEmpty) {
                drawGhost(ghostProgress.value, colors.faint, GHOST_LINE.toPx())
            }
            shown.strokes.forEachIndexed { index, stroke ->
                val isHeld = held == InkTarget.Stroke(index)
                drawInkStroke(
                    stroke,
                    view,
                    if (isHeld) colors.accent else colors.ink,
                    if (isHeld) width * 1.5f else width,
                )
            }
            inProgress?.let { drawInkStroke(it, view, colors.ink, width) }
            shown.labels.forEachIndexed { index, label ->
                val color = if (held == InkTarget.Word(index)) colors.accent else colors.label
                drawWord(label.text, label.at, view, unit, textMeasurer, labelStyle, color)
            }
            val symbolReach = SYMBOL_REACH * view.scale
            shown.symbols.forEachIndexed { index, symbol ->
                val color = if (held == InkTarget.Symbol(index)) colors.accent else colors.ink
                drawSymbol(symbol.kind, symbol.at, view, color, symbolReach, width)
            }
            (shown.measures + listOfNotNull(measureInProgress)).forEachIndexed { index, measure ->
                val isHeld = held == InkTarget.Measure(index) || measureAsked == index
                drawMeasureLine(
                    measure,
                    view,
                    colors.accent,
                    MEASURE_LINE.toPx() * (if (isHeld) 2f else 1f),
                    MEASURE_TICK.toPx(),
                )
                val words = measure.metres?.let { measureValue.replace(METRES_SLOT, metresText(it)) } ?: measureUnknown
                drawWord(
                    words,
                    measure.labelPlace(MEASURE_LABEL_AWAY),
                    view,
                    unit,
                    textMeasurer,
                    streetStyle,
                    colors.accent,
                )
            }
            shown.front?.let { drawStreetMarker(it, view, street, textMeasurer, streetStyle, colors.accent) }
            overlay?.invoke(this, view)
            eraserAt?.let {
                val at = view.toScreen(it)
                drawCircle(colors.faint, ERASER_RADIUS.toPx(), Offset(at.x, at.y), style = Stroke(1.dp.toPx()))
            }
        }
        if (drawing.isEmpty && inProgress == null) {
            Text(
                text = hint ?: stringResource(Res.string.board_hint),
                style =
                    if (size.width / unit >= ROOMY_BOARD) {
                        MaterialTheme.typography.titleLarge
                    } else {
                        MaterialTheme.typography.bodyLarge
                    },
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier =
                    Modifier
                        // Under the example when the board draws one, in the middle otherwise.
                        .align(if (ghost && !touched) BiasAlignment(0f, GHOST_HINT_BIAS) else Alignment.Center)
                        .widthIn(max = 480.dp)
                        .padding(Spacing.Xl),
            )
        }
        // On a phone the bottom of the board belongs to whatever hosts it, so the group sits under the tools.
        val narrow = size.width > 0 && size.width / unit < NARROW_BOARD
        val historyGroup: @Composable () -> Unit = {
            // Keyed on the tick so the buttons are read again after every step of the history.
            val canUndo = remember(historyTick) { history.canUndo }
            val canRedo = remember(historyTick) { history.canRedo }
            val historyScroll = rememberScrollState()
            // One quiet group: they serve the drawing and must not compete with what the screen is for.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .clip(StructLensShapes.Card)
                        .background(scheme.surface)
                        .border(Dimens.Hairline, scheme.outlineVariant, StructLensShapes.Card)
                        // Where the group is wider than the board its end fades, which says it slides.
                        .drawWithCache {
                            val fade =
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, scheme.surface),
                                    // The board keeps a size of its own under the same name.
                                    this.size.width - GROUP_FADE.toPx(),
                                    this.size.width,
                                )
                            onDrawWithContent {
                                drawContent()
                                if (historyScroll.canScrollForward) drawRect(fade)
                            }
                        }.horizontalScroll(historyScroll),
            ) {
                QuietButton(
                    text = stringResource(Res.string.board_undo),
                    onClick = {
                        history.undo(current)?.let(change)
                        selected = null
                        historyTick++
                    },
                    enabled = enabled && canUndo,
                )
                QuietButton(
                    text = stringResource(Res.string.board_redo),
                    onClick = {
                        history.redo(current)?.let(change)
                        selected = null
                        historyTick++
                    },
                    enabled = enabled && canRedo,
                )
                ZoomControls(
                    percent = view.zoomPercent(unit),
                    canZoomOut = view.scale > CanvasView.MIN_ZOOM * unit * ZOOM_LIMIT_SLACK,
                    canZoomIn = view.scale * ZOOM_LIMIT_SLACK < CanvasView.MAX_ZOOM * unit,
                    // About the middle of the board, so what is being looked at stays in view.
                    onZoom = { factor -> view = view.zoomedBy(factor, size.width / 2f, size.height / 2f, unit) },
                    onNaturalSize = {
                        view = view.zoomedBy(unit / view.scale, size.width / 2f, size.height / 2f, unit)
                    },
                )
                QuietButton(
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
                // Last, where a narrow board lets the row slide: the rarest of these, and the one that destroys.
                QuietButton(
                    text = stringResource(Res.string.board_clear),
                    // Asked once more: a whole drawing is a lot to lose to a slip of the finger.
                    onClick = { confirmingClear = true },
                    enabled = enabled && !drawing.isEmpty,
                )
                if (stylusSeen) {
                    ChoicePill(
                        label = stringResource(Res.string.board_pencil_only),
                        selected = pencilOnly,
                        onClick = { pencilOnly = !pencilOnly },
                    )
                }
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
            modifier = Modifier.align(Alignment.TopCenter).padding(Spacing.Sm),
        ) {
            // As much of a tablet as the tools can use, and as little as nine of them need on a phone.
            val toolWidth =
                ((size.width / unit - TOOLBAR_MARGIN) / BoardTool.entries.size).dp.coerceIn(
                    MIN_TOOL,
                    MAX_TOOL,
                )
            Toolbar(tool, enabled, toolWidth, Modifier.guideSpot(GuideSpot.TOOLS)) {
                tool = it
                selected = null
                measureAsked = null
            }
            if (narrow) historyGroup()
            if (tool == BoardTool.STAMP && enabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = Modifier.selectableGroup()) {
                    PlanSymbolKind.entries.forEach { kind ->
                        ChoicePill(label = kind.label(), selected = kind == stampKind, onClick = { stampKind = kind })
                    }
                }
            }
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            modifier = Modifier.align(Alignment.BottomStart).padding(Spacing.Sm),
        ) {
            labelAt?.let { at ->
                WordEntry(
                    text = labelText,
                    onText = { labelText = it.take(InkLabel.MAX_LENGTH) },
                    onAdd = { word ->
                        InkLabel.textOf(word)?.let { commit(current.copy(labels = current.labels + InkLabel(it, at))) }
                        labelAt = null
                    },
                    onCancel = { labelAt = null },
                )
            }
            measureAsked?.takeIf { it in drawing.measures.indices && enabled }?.let { index ->
                MeasureEntry(
                    text = measureText,
                    onText = { measureText = it.take(MEASURE_TEXT_LENGTH) },
                    onSet = {
                        PlanDimension.parseMetres(measureText)?.let { metres ->
                            commit(
                                current.copy(
                                    measures =
                                        current.measures.mapIndexed { at, measure ->
                                            if (at == index) measure.copy(metres = metres) else measure
                                        },
                                ),
                            )
                            measureAsked = null
                        }
                    },
                    onSkip = { measureAsked = null },
                )
            }
            if (held != null && enabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    SecondaryButton(
                        text = stringResource(Res.string.board_selected_duplicate),
                        onClick = {
                            current.duplicated(held, InkPoint(DUPLICATE_SHIFT, DUPLICATE_SHIFT))?.let { (next, copy) ->
                                commit(next)
                                if (!full) selected = copy
                            }
                        },
                    )
                    SecondaryButton(
                        text = stringResource(Res.string.board_selected_delete),
                        onClick = {
                            commit(current.without(held))
                            selected = null
                        },
                    )
                }
            }
            if (confirmingClear) {
                // It wraps on a narrow screen, so neither answer is ever off the edge.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
                    itemVerticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier
                            .clip(StructLensShapes.Card)
                            .background(scheme.surface)
                            .border(Dimens.Hairline, scheme.outlineVariant, StructLensShapes.Card)
                            .padding(Spacing.Sm),
                ) {
                    Text(
                        text = stringResource(Res.string.board_clear_question),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                    )
                    SecondaryButton(
                        text = stringResource(Res.string.board_clear_confirm),
                        onClick = {
                            commit(InkDrawing())
                            selected = null
                            confirmingClear = false
                        },
                    )
                    SecondaryButton(stringResource(Res.string.board_clear_keep), { confirmingClear = false })
                }
            }
            if (full) {
                Text(
                    text = stringResource(Res.string.board_full),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.error,
                    modifier = Modifier.widthIn(max = 420.dp),
                )
            }
            if (!narrow) historyGroup()
        }
    }
}

/**
 * The tools as a row of buttons where one is in hand, each with its picture and a short name under
 * it. On a screen too narrow for all of them the row itself slides sideways.
 */
@Composable
private fun Toolbar(
    selected: BoardTool,
    enabled: Boolean,
    toolWidth: Dp,
    modifier: Modifier,
    onSelect: (BoardTool) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // On a tablet a tool is a square a finger cannot miss, with a name that can be read at arm's length.
    val roomy = toolWidth >= ROOMY_TOOL
    Row(
        modifier =
            modifier
                .clip(StructLensShapes.Card)
                .background(scheme.surface)
                .border(Dimens.Hairline, scheme.outlineVariant, StructLensShapes.Card)
                .horizontalScroll(rememberScrollState())
                .padding(Spacing.Xxs)
                .selectableGroup(),
    ) {
        BoardTool.entries.forEach { tool ->
            val isSelected = tool == selected
            val description = tool.label()
            val ink = if (isSelected) scheme.onPrimaryContainer else scheme.onSurface
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier =
                    Modifier
                        .size(width = toolWidth, height = maxOf(toolWidth, MIN_TOOL_HEIGHT))
                        .clip(StructLensShapes.Control)
                        .background(if (isSelected) scheme.primaryContainer else Color.Transparent)
                        .selectable(isSelected, enabled, Role.RadioButton) { onSelect(tool) }
                        .semantics { contentDescription = description },
            ) {
                Canvas(Modifier.size(if (roomy) 28.dp else 20.dp)) { drawToolIcon(tool, ink) }
                Text(
                    text = tool.shortName(),
                    style = if (roomy) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelSmall,
                    color = ink,
                    maxLines = 1,
                    // The full sentence above is what a screen reader says; this is its short form.
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

/**
 * Zoom out, how much the drawing is magnified, zoom in. Two fingers and the wheel of a mouse do the
 * same, but nothing on the board says so: these are the way that can be seen. The figure in the
 * middle brings the drawing back to its natural size.
 */
@Composable
private fun ZoomControls(
    percent: Int,
    canZoomOut: Boolean,
    canZoomIn: Boolean,
    onZoom: (Float) -> Unit,
    onNaturalSize: () -> Unit,
) {
    val zoomOut = stringResource(Res.string.board_zoom_out)
    val zoomIn = stringResource(Res.string.board_zoom_in)
    val level = stringResource(Res.string.board_zoom_level, percent)
    QuietButton(
        text = ZOOM_OUT_SIGN,
        style = MaterialTheme.typography.titleLarge,
        onClick = { onZoom(1 / BUTTON_ZOOM) },
        enabled = canZoomOut,
        modifier = Modifier.testTag(BOARD_ZOOM_OUT_TAG).semantics { contentDescription = zoomOut },
    )
    QuietButton(
        text = "$percent%",
        onClick = onNaturalSize,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag(BOARD_ZOOM_LEVEL_TAG).semantics { contentDescription = level },
    )
    QuietButton(
        text = ZOOM_IN_SIGN,
        style = MaterialTheme.typography.titleLarge,
        onClick = { onZoom(BUTTON_ZOOM) },
        enabled = canZoomIn,
        modifier = Modifier.testTag(BOARD_ZOOM_IN_TAG).semantics { contentDescription = zoomIn },
    )
}

@Composable
private fun BoardTool.shortName(): String =
    stringResource(
        when (this) {
            BoardTool.PEN -> Res.string.board_short_pen
            BoardTool.LINE -> Res.string.board_short_line
            BoardTool.RECT -> Res.string.board_short_rect
            BoardTool.STAMP -> Res.string.board_short_stamp
            BoardTool.MEASURE -> Res.string.board_short_measure
            BoardTool.SELECT -> Res.string.board_short_select
            BoardTool.ERASER -> Res.string.board_short_eraser
            BoardTool.LABEL -> Res.string.board_short_label
            BoardTool.FRONT -> Res.string.board_short_front
        },
    )

@Composable
private fun BoardTool.label(): String =
    stringResource(
        when (this) {
            BoardTool.PEN -> Res.string.board_tool_pen
            BoardTool.LINE -> Res.string.board_tool_line
            BoardTool.RECT -> Res.string.board_tool_rect
            BoardTool.STAMP -> Res.string.board_tool_stamp
            BoardTool.MEASURE -> Res.string.board_tool_measure
            BoardTool.SELECT -> Res.string.board_tool_select
            BoardTool.ERASER -> Res.string.board_tool_eraser
            BoardTool.LABEL -> Res.string.board_tool_label
            BoardTool.FRONT -> Res.string.board_tool_front
        },
    )

/**
 * The field for a word to write on the drawing, with its two buttons, under the names of the rooms
 * most homes have: one tap on a name writes it, with no typing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordEntry(
    text: String,
    onText: (String) -> Unit,
    onAdd: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier =
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clip(StructLensShapes.Card)
                .background(scheme.surface)
                .border(Dimens.Hairline, scheme.outlineVariant, StructLensShapes.Card)
                .padding(Spacing.Sm),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        ) {
            ROOM_NAMES.forEach { name ->
                val room = stringResource(name)
                ChoicePill(label = room, selected = false, onClick = { onAdd(room) })
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = onText,
                label = { Text(stringResource(Res.string.board_label_field)) },
                singleLine = true,
                shape = StructLensShapes.Control,
                modifier = Modifier.weight(1f).testTag(BOARD_LABEL_FIELD_TAG),
            )
            SecondaryButton(stringResource(Res.string.board_label_add), { onAdd(text) }, enabled = text.isNotBlank())
            SecondaryButton(stringResource(Res.string.board_label_cancel), onCancel)
        }
    }
}

/** The field for the length of a measure line. Only a length that can be read is taken. */
@Composable
private fun MeasureEntry(
    text: String,
    onText: (String) -> Unit,
    onSet: () -> Unit,
    onSkip: () -> Unit,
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
            label = { Text(stringResource(Res.string.board_measure_field)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = StructLensShapes.Control,
            modifier = Modifier.weight(1f).testTag(BOARD_MEASURE_FIELD_TAG),
        )
        SecondaryButton(
            text = stringResource(Res.string.board_measure_set),
            onClick = onSet,
            enabled = PlanDimension.parseMetres(text) != null,
        )
        SecondaryButton(stringResource(Res.string.board_measure_skip), onSkip)
    }
}

@Composable
private fun PlanSymbolKind.label(): String =
    stringResource(
        when (this) {
            PlanSymbolKind.DOOR -> Res.string.board_stamp_door
            PlanSymbolKind.WINDOW -> Res.string.board_stamp_window
            PlanSymbolKind.COLUMN -> Res.string.board_stamp_column
            PlanSymbolKind.STAIRS -> Res.string.board_stamp_stairs
        },
    )

/** The example of the empty board, as far as it has been drawn, in the middle of the page. */
private fun DrawScope.drawGhost(
    progress: Float,
    color: Color,
    width: Float,
) {
    val side = minOf(size.width, size.height) * GHOST_SHARE
    val left = (size.width - side) / 2
    val top = (size.height - side) / 2
    ghostDrawnSoFar(progress).forEach { line ->
        line.zipWithNext { from, to ->
            drawLine(
                color,
                Offset(left + from.x * side, top + from.y * side),
                Offset(left + to.x * side, top + to.y * side),
                width,
                StrokeCap.Round,
            )
        }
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

        BoardTool.STAMP -> {
            // A door: its leaf and the arc it swings through.
            drawLine(color, Offset(w * 0.2f, h * 0.85f), Offset(w * 0.2f, h * 0.2f), line, StrokeCap.Round)
            drawArc(
                color,
                -90f,
                90f,
                false,
                Offset(w * -0.45f, h * 0.2f),
                androidx.compose.ui.geometry
                    .Size(w * 1.3f, h * 1.3f),
                style = stroke,
            )
        }

        BoardTool.MEASURE -> {
            drawLine(color, Offset(w * 0.1f, h * 0.5f), Offset(w * 0.9f, h * 0.5f), line, StrokeCap.Round)
            drawLine(color, Offset(w * 0.1f, h * 0.25f), Offset(w * 0.1f, h * 0.75f), line, StrokeCap.Round)
            drawLine(color, Offset(w * 0.9f, h * 0.25f), Offset(w * 0.9f, h * 0.75f), line, StrokeCap.Round)
        }

        BoardTool.SELECT -> {
            // An arrow with four heads: pick up and move.
            drawLine(color, Offset(w * 0.1f, h * 0.5f), Offset(w * 0.9f, h * 0.5f), line, StrokeCap.Round)
            drawLine(color, Offset(w * 0.5f, h * 0.1f), Offset(w * 0.5f, h * 0.9f), line, StrokeCap.Round)
            for ((x, y, dx, dy) in MOVE_ARROW_HEADS) {
                drawLine(color, Offset(w * x, h * y), Offset(w * (x + dx), h * (y + dy)), line, StrokeCap.Round)
            }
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
private val PICK_RADIUS = 18.dp

/** Half the size of a stamp, in canvas units, so it grows with the drawing. */
private const val SYMBOL_REACH = 14f
private const val MEASURE_LABEL_AWAY = 12f
private val MEASURE_LINE = 1.4.dp
private val MEASURE_TICK = 6.dp
private const val MEASURE_TEXT_LENGTH = 10
private const val METRES_SLOT = "#"
private const val DUPLICATE_SHIFT = 24f
private val MIN_TOOL = 40.dp
private val MAX_TOOL = 76.dp
private val ROOMY_TOOL = 64.dp
private val MIN_TOOL_HEIGHT = 52.dp

/** What the row of tools leaves free on each side of the board, in dp. */
private const val TOOLBAR_MARGIN = 40f
private const val GHOST_MILLIS = 3_000
private const val GHOST_SHARE = 0.42f

/** Below this width in dp the board is on a phone. */
private const val NARROW_BOARD = 480f

/** From this width in dp on, the board is on a tablet and writes its invitation larger. */
private const val ROOMY_BOARD = 600f
private const val GHOST_HINT_BIAS = 0.7f
private val GHOST_LINE = 2.dp

/** The eight short strokes of the four heads of the move arrow: where each starts and how far it goes. */
private val MOVE_ARROW_HEADS =
    listOf(
        listOf(0.1f, 0.5f, 0.14f, -0.14f),
        listOf(0.1f, 0.5f, 0.14f, 0.14f),
        listOf(0.9f, 0.5f, -0.14f, -0.14f),
        listOf(0.9f, 0.5f, -0.14f, 0.14f),
        listOf(0.5f, 0.1f, -0.14f, 0.14f),
        listOf(0.5f, 0.1f, 0.14f, 0.14f),
        listOf(0.5f, 0.9f, -0.14f, -0.14f),
        listOf(0.5f, 0.9f, 0.14f, -0.14f),
    )

private val ROOM_NAMES =
    listOf(
        Res.string.board_room_kitchen,
        Res.string.board_room_living,
        Res.string.board_room_bedroom,
        Res.string.board_room_bathroom,
        Res.string.board_room_patio,
        Res.string.board_room_stairs,
        Res.string.board_room_shop,
        Res.string.board_room_garage,
    )

/** One press of a zoom button: three of them double the drawing. */
private const val BUTTON_ZOOM = 1.26f

/** How close to a limit of the zoom counts as being at it, so a button that would do nothing is off. */
private const val ZOOM_LIMIT_SLACK = 1.01f
private const val ZOOM_OUT_SIGN = "\u2212"
private const val ZOOM_IN_SIGN = "+"
private val GROUP_FADE = 28.dp
