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
import io.github.jerrycode777.structlens.resources.plan_size_label
import io.github.jerrycode777.structlens.resources.plan_size_unknown
import io.github.jerrycode777.structlens.resources.plan_tool_rooms
import io.github.jerrycode777.structlens.resources.plan_tool_walls
import io.github.jerrycode777.structlens.resources.plan_understood
import io.github.jerrycode777.structlens.resources.plan_undo
import org.jetbrains.compose.resources.stringResource

/** What a touch on the grid draws. */
internal enum class PlanTool { ROOMS, WALLS }

internal const val PLAN_GRID_TAG = "plan-grid"
internal const val PLAN_SUMMARY_TAG = "plan-summary"

/**
 * Lets the owner draw the plan of their home on a grid and shows, as they draw, what was understood
 * from it. Drawing is by touch: tap or drag to mark the squares the building covers, switch to
 * walls and tap or drag along the grid lines to draw them. A stroke that starts on something
 * already drawn erases instead.
 *
 * The editor keeps no sketch of its own: [sketch] is what is shown and every change is handed to
 * [onSketchChange], so the caller decides how to save it. Only the undo history lives here, and it
 * is forgotten when the editor leaves the screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanSketchEditor(
    sketch: PlanSketch,
    onSketchChange: (PlanSketch) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var tool by rememberSaveable { mutableStateOf(PlanTool.ROOMS) }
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

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wide = maxWidth >= WIDE_LAYOUT
        val grid: @Composable (Modifier) -> Unit = { gridModifier ->
            PlanGrid(sketch, tool, enabled, gridModifier) { before, after -> change(after, before) }
        }
        val controls: @Composable (Modifier) -> Unit = { controlsModifier ->
            Column(controlsModifier, verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) {
                ReadOut(sketch)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                    modifier = Modifier.selectableGroup(),
                ) {
                    ChoicePill(stringResource(Res.string.plan_tool_rooms), tool == PlanTool.ROOMS, {
                        tool =
                            PlanTool.ROOMS
                    })
                    ChoicePill(stringResource(Res.string.plan_tool_walls), tool == PlanTool.WALLS, {
                        tool =
                            PlanTool.WALLS
                    })
                }
                Text(
                    text =
                        stringResource(
                            if (tool == PlanTool.ROOMS) Res.string.plan_hint_rooms else Res.string.plan_hint_walls,
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    SecondaryButton(
                        text = stringResource(Res.string.plan_undo),
                        onClick = { history.removeLastOrNull()?.let(onSketchChange) },
                        enabled = enabled && history.isNotEmpty(),
                    )
                    SecondaryButton(
                        text = stringResource(Res.string.plan_clear),
                        onClick = { change(sketch.copy(cells = emptySet(), walls = emptySet())) },
                        enabled = enabled && !sketch.isEmpty,
                    )
                }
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
                grid(Modifier.weight(1f).widthIn(max = MAX_GRID_WIDTH))
                controls(Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) {
                grid(Modifier.fillMaxWidth())
                controls(Modifier.fillMaxWidth())
            }
        }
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

/** What was understood from the sketch, updated as the owner draws. */
@Composable
private fun ReadOut(sketch: PlanSketch) {
    val reading = remember(sketch) { readPlan(sketch) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        MonoLabel(stringResource(Res.string.plan_understood))
        Text(
            text = planSummary(reading),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.testTag(PLAN_SUMMARY_TAG),
        )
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
 * The grid itself. One stroke, from finger down to finger up, either draws or erases, decided by
 * what it starts on, and is reported as a single change so that one undo takes it back whole.
 */
@Composable
private fun PlanGrid(
    sketch: PlanSketch,
    tool: PlanTool,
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
            .pointerInput(tool, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val geometry = PlanGridGeometry(size.width.toFloat())
                    val down = awaitFirstDown()
                    val start = current
                    // The sketch is rebuilt here as the finger moves; recomposition may lag behind it.
                    var working = start
                    var drawing: Boolean? = null

                    fun touch(position: Offset) {
                        val next =
                            when (tool) {
                                PlanTool.ROOMS -> {
                                    val cell = geometry.cellAt(position.x, position.y) ?: return
                                    val draw = drawing ?: (cell !in working.cells).also { drawing = it }
                                    working.copy(cells = if (draw) working.cells + cell else working.cells - cell)
                                }

                                PlanTool.WALLS -> {
                                    val wall = geometry.edgeAt(position.x, position.y) ?: return
                                    // A wall belongs to the building: edges away from it are not drawn.
                                    if (wall.neighbours.none { it in working.cells }) return
                                    val draw = drawing ?: (wall !in working.walls).also { drawing = it }
                                    working.copy(walls = if (draw) working.walls + wall else working.walls - wall)
                                }
                            }.normalized()
                        if (next != working) {
                            working = next
                            // Always measured from the start of the stroke, so one undo takes it back whole.
                            report(start, next)
                        }
                    }
                    touch(down.position)
                    drag(down.id) { change ->
                        touch(change.position)
                        change.consume()
                    }
                }
            },
    ) {
        drawPlan(sketch, PlanGridGeometry(size.width), colors)
    }
}

private fun DrawScope.drawPlan(
    sketch: PlanSketch,
    geometry: PlanGridGeometry,
    colors: GridColors,
) {
    val cell = geometry.cell
    sketch.cells.forEach { square ->
        val (left, top) = geometry.cornerOf(square)
        drawRect(colors.building, Offset(left, top), Size(cell, cell))
    }
    val first = geometry.lineAt(0)
    val last = geometry.lineAt(PlanSketch.GRID_SIZE)
    for (index in 0..PlanSketch.GRID_SIZE) {
        val at = geometry.lineAt(index)
        drawLine(colors.line, Offset(at, first), Offset(at, last), GRID_LINE.toPx())
        drawLine(colors.line, Offset(first, at), Offset(last, at), GRID_LINE.toPx())
    }
    sketch.walls.forEach { wall ->
        val x = geometry.lineAt(wall.column)
        val y = geometry.lineAt(wall.row)
        val end = if (wall.direction == WallDirection.HORIZONTAL) Offset(x + cell, y) else Offset(x, y + cell)
        drawLine(colors.wall, Offset(x, y), end, WALL_LINE.toPx(), StrokeCap.Round)
    }
    // The front: a bar in the margin on the side that faces the street.
    val near = geometry.margin / 2
    val far = geometry.side - near
    val (from, to) =
        when (sketch.front) {
            PlanSide.TOP -> Offset(first, near) to Offset(last, near)
            PlanSide.BOTTOM -> Offset(first, far) to Offset(last, far)
            PlanSide.LEFT -> Offset(near, first) to Offset(near, last)
            PlanSide.RIGHT -> Offset(far, first) to Offset(far, last)
        }
    drawLine(colors.front, from, to, FRONT_LINE.toPx(), StrokeCap.Round)
}

private val WIDE_LAYOUT = 720.dp
private val MAX_GRID_WIDTH = 560.dp
private val GRID_LINE = 1.dp
private val WALL_LINE = 5.dp
private val FRONT_LINE = 6.dp
private const val MAX_UNDO = 50
