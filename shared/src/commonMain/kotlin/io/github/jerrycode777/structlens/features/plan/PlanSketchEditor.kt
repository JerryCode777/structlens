package io.github.jerrycode777.structlens.features.plan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.readPlan
import io.github.jerrycode777.structlens.core.domain.PlanSide
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.WallDirection
import io.github.jerrycode777.structlens.designsystem.ChoicePill
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.SquareIconButton
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.plan_clear
import io.github.jerrycode777.structlens.resources.plan_front_bottom
import io.github.jerrycode777.structlens.resources.plan_front_label
import io.github.jerrycode777.structlens.resources.plan_front_left
import io.github.jerrycode777.structlens.resources.plan_front_right
import io.github.jerrycode777.structlens.resources.plan_front_top
import io.github.jerrycode777.structlens.resources.plan_grid_description
import io.github.jerrycode777.structlens.resources.plan_hint_rooms
import io.github.jerrycode777.structlens.resources.plan_hint_walls
import io.github.jerrycode777.structlens.resources.plan_not_a_survey
import io.github.jerrycode777.structlens.resources.plan_pan_down
import io.github.jerrycode777.structlens.resources.plan_pan_left
import io.github.jerrycode777.structlens.resources.plan_pan_right
import io.github.jerrycode777.structlens.resources.plan_pan_up
import io.github.jerrycode777.structlens.resources.plan_size_label
import io.github.jerrycode777.structlens.resources.plan_size_unknown
import io.github.jerrycode777.structlens.resources.plan_tool_rooms
import io.github.jerrycode777.structlens.resources.plan_tool_walls
import io.github.jerrycode777.structlens.resources.plan_understood
import io.github.jerrycode777.structlens.resources.plan_undo
import io.github.jerrycode777.structlens.resources.plan_zoom_in
import io.github.jerrycode777.structlens.resources.plan_zoom_out
import org.jetbrains.compose.resources.stringResource

/** What a touch on the grid draws. */
internal enum class PlanTool { ROOMS, WALLS }

internal const val PLAN_GRID_TAG = "plan-grid"
internal const val PLAN_SUMMARY_TAG = "plan-summary"

/**
 * Lets the owner draw the plan of their home on a grid and shows, as they draw, what was understood
 * from it. Drawing is by touch: drag over the squares the building covers, switch to walls and drag
 * roughly along a grid line to draw one. A stroke that starts on something already drawn erases
 * instead. See [GridStroke] for how a stroke is read.
 *
 * The tools sit right above the grid and the one-line read-out right below it, so on a phone
 * nothing needed while drawing is a scroll away. Zooming in shows half of the grid each way, with
 * squares twice the size, and buttons to move the view.
 *
 * The editor keeps no sketch of its own: [sketch] is what is shown and every change is handed to
 * [onSketchChange], so the caller decides how to save it. Only the undo history and the view live
 * here, and they are forgotten when the editor leaves the screen.
 */
@Composable
fun PlanSketchEditor(
    sketch: PlanSketch,
    onSketchChange: (PlanSketch) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var tool by rememberSaveable { mutableStateOf(PlanTool.ROOMS) }
    var zoomed by rememberSaveable { mutableStateOf(false) }
    var firstColumn by rememberSaveable { mutableIntStateOf(0) }
    var firstRow by rememberSaveable { mutableIntStateOf(0) }
    val window = if (zoomed) GridWindow(firstColumn, firstRow, GridWindow.ZOOMED_SIZE) else GridWindow.WHOLE
    val history = remember { mutableStateListOf<PlanSketch>() }
    val current by rememberUpdatedState(sketch)

    // Every change goes through here so that it can be undone.
    fun change(
        next: PlanSketch,
        from: PlanSketch = current,
    ) {
        if (next == from) return
        if (history.lastOrNull() != from) history += from
        if (history.size > MAX_UNDO) history.removeAt(0)
        onSketchChange(next)
    }

    fun show(next: GridWindow) {
        zoomed = next.isZoomed
        firstColumn = next.firstColumn
        firstRow = next.firstRow
    }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wide = maxWidth >= WIDE_LAYOUT
        val drawing: @Composable (Modifier) -> Unit = { drawingModifier ->
            Column(drawingModifier, verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                Toolbar(
                    tool = tool,
                    onTool = { tool = it },
                    canUndo = enabled && history.isNotEmpty(),
                    onUndo = { history.removeLastOrNull()?.let(onSketchChange) },
                    canClear = enabled && !sketch.isEmpty,
                    onClear = { change(sketch.copy(cells = emptySet(), walls = emptySet())) },
                    window = window,
                    onWindow = ::show,
                    zoomTarget = { GridWindow.zoomedOn(sketch) },
                )
                PlanGrid(
                    sketch,
                    tool,
                    window,
                    enabled,
                    Modifier.fillMaxWidth(),
                ) { before, after -> change(after, before) }
                Text(
                    text = planSummary(remember(sketch) { readPlan(sketch) }),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag(PLAN_SUMMARY_TAG),
                )
                Text(
                    text =
                        stringResource(
                            if (tool == PlanTool.ROOMS) Res.string.plan_hint_rooms else Res.string.plan_hint_walls,
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val details: @Composable (Modifier) -> Unit = { detailsModifier ->
            Column(detailsModifier, verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) {
                ReadOut(sketch)
                Choice(stringResource(Res.string.plan_size_label)) {
                    ChoicePill(
                        label = stringResource(Res.string.plan_size_unknown),
                        selected = sketch.cellSizeMetres == null,
                        onClick = { if (enabled) change(sketch.copy(cellSizeMetres = null)) },
                    )
                    PlanSketch.CELL_SIZES_METRES.forEach { size ->
                        ChoicePill(
                            label = "${tenths(size)} m",
                            selected = sketch.cellSizeMetres == size,
                            onClick = { if (enabled) change(sketch.copy(cellSizeMetres = size)) },
                        )
                    }
                }
                Choice(stringResource(Res.string.plan_front_label)) {
                    PlanSide.entries.forEach { side ->
                        ChoicePill(
                            label = side.label(),
                            selected = sketch.front == side,
                            onClick = { if (enabled) change(sketch.copy(front = side)) },
                        )
                    }
                }
            }
        }
        if (wide) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xxl)) {
                drawing(Modifier.weight(1f).widthIn(max = MAX_GRID_WIDTH))
                details(Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) {
                drawing(Modifier.fillMaxWidth())
                details(Modifier.fillMaxWidth())
            }
        }
    }
}

/** Everything needed while drawing, kept next to the grid: the tool, undo, clear and the view. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Toolbar(
    tool: PlanTool,
    onTool: (PlanTool) -> Unit,
    canUndo: Boolean,
    onUndo: () -> Unit,
    canClear: Boolean,
    onClear: () -> Unit,
    window: GridWindow,
    onWindow: (GridWindow) -> Unit,
    zoomTarget: () -> GridWindow,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), modifier = Modifier.selectableGroup()) {
            ChoicePill(stringResource(Res.string.plan_tool_rooms), tool == PlanTool.ROOMS, { onTool(PlanTool.ROOMS) })
            ChoicePill(stringResource(Res.string.plan_tool_walls), tool == PlanTool.WALLS, { onTool(PlanTool.WALLS) })
        }
        SecondaryButton(stringResource(Res.string.plan_undo), onUndo, enabled = canUndo)
        SecondaryButton(stringResource(Res.string.plan_clear), onClear, enabled = canClear)
        SecondaryButton(
            text = stringResource(if (window.isZoomed) Res.string.plan_zoom_out else Res.string.plan_zoom_in),
            onClick = { onWindow(if (window.isZoomed) GridWindow.WHOLE else zoomTarget()) },
        )
        if (window.isZoomed) {
            val step = GridWindow.PAN_STEP
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                PanButton(stringResource(Res.string.plan_pan_left), -1, 0) { onWindow(window.movedBy(-step, 0)) }
                PanButton(stringResource(Res.string.plan_pan_up), 0, -1) { onWindow(window.movedBy(0, -step)) }
                PanButton(stringResource(Res.string.plan_pan_down), 0, 1) { onWindow(window.movedBy(0, step)) }
                PanButton(stringResource(Res.string.plan_pan_right), 1, 0) { onWindow(window.movedBy(step, 0)) }
            }
        }
    }
}

/** A button with an arrowhead pointing where the view moves: ([towardsX], [towardsY]) is its direction. */
@Composable
private fun PanButton(
    description: String,
    towardsX: Int,
    towardsY: Int,
    onClick: () -> Unit,
) {
    SquareIconButton(description, onClick) { color ->
        val centre = Offset(size.width / 2, size.height / 2)
        val reach = size.minDimension * ARROW_REACH
        val tip = centre + Offset(towardsX * reach, towardsY * reach)
        // The two barbs start behind the tip, one on each side of the direction of travel.
        val back = centre - Offset(towardsX * reach, towardsY * reach) * ARROW_BACK
        val across = Offset(towardsY * reach, towardsX * reach)
        drawLine(color, back + across, tip, ARROW_LINE.toPx(), StrokeCap.Round)
        drawLine(color, back - across, tip, ARROW_LINE.toPx(), StrokeCap.Round)
    }
}

/** A labelled group of pills where one is chosen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choice(
    label: String,
    pills: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            modifier = Modifier.selectableGroup(),
        ) { pills() }
    }
}

@Composable
private fun PlanSide.label(): String =
    stringResource(
        when (this) {
            PlanSide.TOP -> Res.string.plan_front_top
            PlanSide.RIGHT -> Res.string.plan_front_right
            PlanSide.BOTTOM -> Res.string.plan_front_bottom
            PlanSide.LEFT -> Res.string.plan_front_left
        },
    )

/** The rest of what was understood from the sketch: its size, what it still does not say, and what it is not. */
@Composable
private fun ReadOut(sketch: PlanSketch) {
    val reading = remember(sketch) { readPlan(sketch) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        MonoLabel(stringResource(Res.string.plan_understood))
        if (!sketch.isEmpty) {
            Text(planSize(reading), style = MaterialTheme.typography.bodyMedium)
            planGaps(reading).forEach { gap ->
                Text(
                    text = gap,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = stringResource(Res.string.plan_not_a_survey),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private class GridColors(
    val paper: Color,
    val line: Color,
    val building: Color,
    val wall: Color,
    val front: Color,
)

/**
 * The grid itself, showing [window]. One stroke, from finger down to finger up, is reported as a
 * single change measured from where it started, so one undo takes it back whole.
 */
@Composable
private fun PlanGrid(
    sketch: PlanSketch,
    tool: PlanTool,
    window: GridWindow,
    enabled: Boolean,
    modifier: Modifier,
    onStroke: (before: PlanSketch, after: PlanSketch) -> Unit,
) {
    val current by rememberUpdatedState(sketch)
    val report by rememberUpdatedState(onStroke)
    val scheme = MaterialTheme.colorScheme
    val colors =
        GridColors(
            paper = scheme.surface,
            line = scheme.outlineVariant,
            building = scheme.primaryContainer,
            wall = StructLensTheme.palette.drawingLine,
            front = scheme.primary,
        )
    val description = stringResource(Res.string.plan_grid_description, planSummary(readPlan(sketch)))
    Canvas(
        modifier
            .aspectRatio(1f)
            .clip(StructLensShapes.Card)
            .background(colors.paper)
            .border(Dimens.Hairline, scheme.outlineVariant, StructLensShapes.Card)
            .testTag(PLAN_GRID_TAG)
            .semantics { contentDescription = description }
            .pointerInput(tool, window, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val start = current
                    // The stroke keeps its own copy of the sketch: recomposition may lag behind the finger.
                    val stroke = GridStroke(PlanGridGeometry(size.width.toFloat(), window), tool, start)
                    var reported = start

                    fun reportIfChanged() {
                        if (stroke.sketch != reported) {
                            reported = stroke.sketch
                            report(start, reported)
                        }
                    }
                    stroke.down(down.position.x, down.position.y)
                    reportIfChanged()
                    val lifted =
                        drag(down.id) { change ->
                            stroke.move(change.position.x, change.position.y)
                            change.consume()
                            reportIfChanged()
                        }
                    if (lifted) stroke.up()
                    reportIfChanged()
                }
            },
    ) {
        drawPlan(sketch, PlanGridGeometry(size.width, window), colors)
    }
}

private fun DrawScope.drawPlan(
    sketch: PlanSketch,
    geometry: PlanGridGeometry,
    colors: GridColors,
) {
    val window = geometry.window
    val cell = geometry.cell
    val left = geometry.columnLine(window.firstColumn)
    val top = geometry.rowLine(window.firstRow)
    val right = geometry.columnLine(window.columns.last + 1)
    val bottom = geometry.rowLine(window.rows.last + 1)
    // Half a wall's thickness of slack, so walls on the border of the view are not cut in half.
    val slack = WALL_LINE.toPx()
    clipRect(left - slack, top - slack, right + slack, bottom + slack) {
        sketch.cells.forEach { square ->
            val (x, y) = geometry.cornerOf(square)
            drawRect(colors.building, Offset(x, y), Size(cell, cell))
        }
        for (index in window.firstColumn..window.columns.last + 1) {
            val at = geometry.columnLine(index)
            drawLine(colors.line, Offset(at, top), Offset(at, bottom), GRID_LINE.toPx())
        }
        for (index in window.firstRow..window.rows.last + 1) {
            val at = geometry.rowLine(index)
            drawLine(colors.line, Offset(left, at), Offset(right, at), GRID_LINE.toPx())
        }
        sketch.walls.forEach { wall ->
            val x = geometry.columnLine(wall.column)
            val y = geometry.rowLine(wall.row)
            val end = if (wall.direction == WallDirection.HORIZONTAL) Offset(x + cell, y) else Offset(x, y + cell)
            drawLine(colors.wall, Offset(x, y), end, WALL_LINE.toPx(), StrokeCap.Round)
        }
    }
    // The front: a bar in the margin on the side that faces the street.
    val near = geometry.margin / 2
    val far = geometry.side - near
    val (from, to) =
        when (sketch.front) {
            PlanSide.TOP -> Offset(left, near) to Offset(right, near)
            PlanSide.BOTTOM -> Offset(left, far) to Offset(right, far)
            PlanSide.LEFT -> Offset(near, top) to Offset(near, bottom)
            PlanSide.RIGHT -> Offset(far, top) to Offset(far, bottom)
        }
    drawLine(colors.front, from, to, FRONT_LINE.toPx(), StrokeCap.Round)
}

private val WIDE_LAYOUT = 720.dp
private val MAX_GRID_WIDTH = 560.dp
private val GRID_LINE = 1.dp
private val WALL_LINE = 5.dp
private val FRONT_LINE = 6.dp
private val ARROW_LINE = 1.8.dp
private const val ARROW_REACH = 0.28f
private const val ARROW_BACK = 0.2f
private const val MAX_UNDO = 50
