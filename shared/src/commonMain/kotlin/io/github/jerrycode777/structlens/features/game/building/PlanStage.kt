package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingGap
import io.github.jerrycode777.structlens.core.game.BuildingGrid
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.PlanBay
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.RunPhase
import io.github.jerrycode777.structlens.core.game.SlabSpan
import io.github.jerrycode777.structlens.core.game.lineLabel
import io.github.jerrycode777.structlens.features.game.GameColors
import io.github.jerrycode777.structlens.features.game.GameType
import io.github.jerrycode777.structlens.features.game.cell
import io.github.jerrycode777.structlens.features.game.drawBar
import io.github.jerrycode777.structlens.features.game.gameColors
import io.github.jerrycode777.structlens.features.game.ofUse
import io.github.jerrycode777.structlens.features.game.thicknessOf
import io.github.jerrycode777.structlens.features.plan.freehand.CanvasView
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** The plan of a building's storey, for tests to find. */
internal const val PLAN_STAGE_TAG = "building-plan"

/** How the plan is shown on screen, for tests to tap on its nodes and bays. */
internal val PlanViewKey = SemanticsPropertyKey<CanvasView>("BuildingPlanView")

/** Where the plan of [grid] goes in a canvas of [width] by [height] pixels: whole, centred, with room for the line names. */
internal fun planView(
    grid: BuildingGrid,
    width: Float,
    height: Float,
): CanvasView {
    val wide = grid.xs.last().toFloat()
    val deep = grid.ys.last().toFloat()
    val scale = min(width / (wide + 2 * PLAN_ROOM), height / (deep + 2 * PLAN_ROOM))
    return CanvasView(scale, (width - wide * scale) / 2, (height + deep * scale) / 2)
}

/** A point of the plan, in cells, from a point of the canvas. */
private fun CanvasView.planAt(screen: Offset): Offset =
    Offset(
        (screen.x - offsetX) / scale,
        (offsetY - screen.y) / scale,
    )

/**
 * The plan of one storey of [level]: the grid and its line names, the parts of that storey and the
 * floor over it, the storey below faint under them, and the places [tool] could build lit. A tap
 * means the place nearest to it (see [targetAt]); with a beam in hand a drag along a line means a
 * beam from the node it starts at to the node it ends at.
 */
@Composable
internal fun PlanStage(
    level: BuildingLevel,
    parts: List<BuildingPart>,
    storey: Int,
    tool: BuildingTool,
    places: List<PlanTarget>,
    anchor: PlanNode?,
    beamEnds: List<PlanNode>,
    selected: String?,
    gaps: List<BuildingGap>,
    description: String,
    onTap: (PlanTarget) -> Unit,
    onBeam: (PlanNode, PlanNode) -> Unit,
    onLine: (FrameLine) -> Unit,
    onMissed: () -> Unit,
    modifier: Modifier = Modifier,
    still: Boolean = false,
    // Parts lit by someone else than the player, such as the coach: drawn as chosen too.
    lit: Set<String> = emptySet(),
    // The colours of the site, taken where the theme of the app is still the player's, outside the signs.
    colors: GameColors = gameColors(),
    // A test being played back, and its step: parts take the colour of their use, and the load's direction is drawn.
    playback: BuildingPlayback? = null,
    step: Int = 0,
    // The studio's solution, drawn faint over the build, and the line the senior's hint points at.
    ghost: List<BuildingPart> = emptyList(),
    marked: FrameLine? = null,
) {
    val grid = level.grid
    val measurer = rememberTextMeasurer()
    val labelStyle = GameType.label()
    val currentTool by rememberUpdatedState(tool)
    val currentTap by rememberUpdatedState(onTap)
    val currentBeam by rememberUpdatedState(onBeam)
    val currentLine by rememberUpdatedState(onLine)
    val currentMissed by rememberUpdatedState(onMissed)
    var view by remember { mutableStateOf(CanvasView()) }
    var dragFrom by remember { mutableStateOf<Offset?>(null) }
    var pressedAt by remember { mutableStateOf<Offset?>(null) }
    var dragTo by remember { mutableStateOf<Offset?>(null) }
    // What still hangs blinks, slowly, unless the player asked for less motion.
    // Only while something is missing, and read where it is drawn: an idle stage is drawn once and stays still.
    val blinking = rememberBlink(still, gaps.isNotEmpty())
    val hanging = gaps.mapNotNull { it.partId }.toSet()
    Canvas(
        modifier
            .testTag(PLAN_STAGE_TAG)
            .onSizeChanged { view = planView(grid, it.width.toFloat(), it.height.toFloat()) }
            .semantics {
                contentDescription = description
                this[PlanViewKey] = view
            }.pointerInput(grid) {
                detectTapGestures { at ->
                    val point = view.planAt(at)
                    // A line's name sign opens its frame; anywhere else is a place on the plan.
                    val named = grid.lineNamedAt(point.x, point.y)
                    val target = grid.targetAt(point.x, point.y, currentTool)
                    when {
                        named != null -> currentLine(named)
                        target != null -> currentTap(target)
                        else -> currentMissed()
                    }
                }
            }.pointerInput(grid) {
                // Where the finger came down: a drag is only told once it has moved past the slop.
                awaitEachGesture { pressedAt = awaitFirstDown(requireUnconsumed = false).position }
            }.pointerInput(grid) {
                detectDragGestures(
                    onDragStart = { at ->
                        dragFrom = pressedAt ?: at
                        dragTo = at
                    },
                    onDrag = { change, _ -> dragTo = change.position },
                    onDragEnd = {
                        val from = dragFrom?.let { view.planAt(it) }
                        val to = dragTo?.let { view.planAt(it) }
                        val a = from?.let { grid.nodeAt(it.x, it.y) }
                        val b = to?.let { grid.nodeAt(it.x, it.y) }
                        if (currentTool is BuildingTool.Beam && a != null && b != null && a != b) currentBeam(a, b)
                        dragFrom = null
                        dragTo = null
                    },
                    onDragCancel = {
                        dragFrom = null
                        dragTo = null
                    },
                )
            },
    ) {
        val cell = view.scale
        val blink = blinking?.value ?: 1f

        fun at(
            x: Int,
            y: Int,
        ) = view.cell(x.toFloat(), y.toFloat())

        fun nodeAt(node: PlanNode) = at(grid.xs[node.i], grid.ys[node.j])

        drawPlot(grid, view, colors)
        drawLineNames(grid, view, measurer, labelStyle, colors)

        // The storey below, faint, so the frame is read through the plan.
        for (part in parts) {
            if (storey > 0 && part is BuildingPart.Column && part.storey == storey - 1) {
                drawColumn(nodeAt(part.at), part.type, cell, colors, GHOST)
            }
        }
        if (storey == 0) {
            for (node in level.foundations) {
                val c = nodeAt(node)
                val half = cell * FOOTING / 2
                drawRect(
                    colors.foundation.copy(alpha = FOOTING_ALPHA),
                    Offset(c.x - half, c.y - half),
                    Size(
                        half * 2,
                        half * 2,
                    ),
                )
                drawRect(
                    colors.ink.copy(alpha = FOOTING_ALPHA),
                    Offset(c.x - half, c.y - half),
                    Size(half * 2, half * 2),
                    style =
                        Stroke(
                            max(1f, cell * OUTLINE),
                            pathEffect =
                                PathEffect.dashPathEffect(
                                    floatArrayOf(cell * DASH / 2, cell * DASH / 2),
                                ),
                        ),
                )
            }
        }
        // The places the part in hand could go, lit over the ground and under the parts.
        for (place in places) {
            when (place) {
                is PlanTarget.Bay -> {
                    val (a, b) = bayCorners(grid, place.bay, view)
                    drawRect(colors.accent.copy(alpha = PLACE_FILL), a, Size(b.x - a.x, b.y - a.y))
                }

                is PlanTarget.Edge -> {
                    val (a, b) = edgeEnds(grid, place.line, place.bay, view)
                    drawLine(colors.accent.copy(alpha = PLACE_EDGE), a, b, cell * WALL_THICK, StrokeCap.Round)
                }

                is PlanTarget.Node -> {
                    drawCircle(colors.accent.copy(alpha = PLACE_EDGE), cell * PLACE_DOT, nodeAt(place.at))
                }
            }
        }

        val mine = parts.filter { it.isOnStorey(storey) }
        val chosen = lit + listOfNotNull(selected)
        val use = playback?.useAt(step).orEmpty()
        val broken = playback?.brokenAt(step).orEmpty()

        // A part's colour in a test: tinted by its use, red once broken.
        fun tested(
            id: String,
            rest: Color,
        ): Color =
            when {
                id in broken -> colors.breaking
                playback != null -> colors.ofUse((use[id] ?: 0.0).toFloat(), rest)
                else -> rest
            }
        // What the level keeps open on this storey, a shop front or a garage: a pale strip where no wall may go.
        for (open in level.keepOpen.filter { it.storey == storey }) {
            val (a, b) = edgeEnds(grid, open.line, open.bay, view)
            drawLine(colors.open, a, b, cell * WALL_THICK * OPEN_WIDE, StrokeCap.Butt)
            drawLine(
                colors.ink.copy(alpha = OPEN_EDGE),
                a,
                b,
                max(1f, cell * OUTLINE),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(cell * DASH / 2, cell * DASH / 2)),
            )
        }
        val given = level.given.map { it.id }.toSet()
        for (part in mine.filterIsInstance<BuildingPart.Slab>()) {
            val (a, b) = bayCorners(grid, part.bay, view)
            val alpha = if (part.id in hanging) blink else 1f
            drawSlab(
                a,
                b,
                part.spanIn(grid),
                cell,
                colors,
                alpha,
                hanging = part.id in hanging,
                selected =
                    part.id in chosen,
            )
        }
        // A floor the level loads but nobody laid yet, or the edge a slab still lacks a beam under.
        for (gap in gaps) {
            if (gap.bay != null && gap.level == ceilingOf(storey)) {
                val (a, b) = bayCorners(grid, gap.bay!!, view)
                drawRect(
                    colors.refused.copy(alpha = blink),
                    a,
                    Size(b.x - a.x, b.y - a.y),
                    style =
                        Stroke(
                            max(2f, cell * GAP_LINE),
                            pathEffect =
                                PathEffect.dashPathEffect(
                                    floatArrayOf(cell * DASH, cell * DASH),
                                ),
                        ),
                )
            }
            val slab = mine.firstOrNull { it.id == gap.partId } as? BuildingPart.Slab
            if (gap.edge != null && slab != null) {
                val bay = if (gap.edge!!.axis == Axis.X) slab.bay.i else slab.bay.j
                val (a, b) = edgeEnds(grid, gap.edge!!, bay, view)
                drawLine(
                    colors.refused.copy(alpha = blink),
                    a,
                    b,
                    max(2f, cell * GAP_LINE * 2),
                    StrokeCap.Round,
                    PathEffect.dashPathEffect(floatArrayOf(cell * DASH, cell * DASH)),
                )
            }
        }
        // The line the senior's hint points at, over the floor and under the parts on it.
        marked?.let { drawMarkedLine(grid, it, view, colors) }
        for (part in mine.filterIsInstance<BuildingPart.Beam>()) {
            val (a, b) = edgeEnds(grid, part.line, part.bay, view)
            val state = tested(part.id, if (part.id in given) colors.given else colors.part)
            if (part.id in chosen) {
                drawLine(colors.accent, a, b, cell * (thicknessOf(part.type) + SELECT_RING), StrokeCap.Round)
            }
            drawBar(part.type, a, b, cell, state.copy(alpha = if (part.id in hanging) blink else 1f), colors)
        }
        // A wall shows over the beam on its line, so it is never hidden in plan.
        for (part in mine.filterIsInstance<BuildingPart.Wall>()) {
            val (a, b) = edgeEnds(grid, part.line, part.bay, view)
            drawWallStrip(a, b, cell, colors, if (part.id in hanging) blink else 1f)
            if (part.id in chosen) {
                drawLine(
                    colors.accent,
                    a,
                    b,
                    cell * (WALL_THICK + SELECT_RING),
                    StrokeCap.Round,
                    alpha = SELECT_ALPHA,
                )
            }
        }
        for (part in mine.filterIsInstance<BuildingPart.Column>()) {
            val c = nodeAt(part.at)
            if (part.id in chosen) drawCircle(colors.accent, cell * (columnSide(part.type) + SELECT_RING), c)
            drawColumn(
                c,
                part.type,
                cell,
                colors,
                if (part.id in hanging) blink else 1f,
                face = tested(part.id, if (part.id in given) colors.given else colors.part),
            )
        }

        if (ghost.isNotEmpty()) drawGhostPlan(grid, ghost, storey, view, colors)

        // In a test: where the sideways load comes from, and a warning outline where core says the storey would twist.
        val along = playback?.directionAt(step)
        val phase = playback?.step(step)?.phase
        if (along != null && phase != null) {
            drawLoadArrows(grid, view, along, quake = phase == RunPhase.QUAKE, colors)
            val twist = playback.run.twist.firstOrNull { it.storey == storey && it.along == along }
            if (twist != null) drawTwistOutline(grid, view, colors)
        }

        // A beam begun with a tap: its start ringed, the ends it could reach lit.
        anchor?.let {
            drawCircle(
                colors.accent,
                cell * ANCHOR,
                nodeAt(it),
                style = Stroke(max(2f, cell * GAP_LINE * 1.5f)),
            )
        }
        for (end in beamEnds) drawCircle(colors.accent, cell * PLACE_DOT, nodeAt(end))
        // A beam being dragged: a line from where the drag began to the finger.
        val from = dragFrom
        val to = dragTo
        if (from != null && to != null && tool is BuildingTool.Beam) {
            drawLine(colors.accent, from, to, cell * thicknessOf(tool.type), StrokeCap.Round, alpha = DRAG_ALPHA)
        }
    }
}

/** The plot seen from above: the grass, the floor of the grid, its lines thin and dashed. */
private fun DrawScope.drawPlot(
    grid: BuildingGrid,
    view: CanvasView,
    colors: GameColors,
) {
    val cell = view.scale
    // The site sheet: a sheet of the firm's paper, held up in front of the scene.
    val edge = SHEET_EDGE.toPx()
    val sheet = Size(size.width - edge * 2, size.height - edge * 2)
    drawRoundRect(
        colors.ink.copy(alpha = SHADOW),
        Offset(edge, edge + SHEET_DROP.toPx()),
        sheet,
        CornerRadius(SHEET_ROUND.toPx()),
    )
    drawRoundRect(colors.sign, Offset(edge, edge), sheet, CornerRadius(SHEET_ROUND.toPx()))
    drawRoundRect(
        colors.ink,
        Offset(edge, edge),
        sheet,
        CornerRadius(SHEET_ROUND.toPx()),
        style = Stroke(SHEET_LINE.toPx()),
    )
    // The lot seen from above, cut open: soil, a darker rim.
    val low = view.cell(-PLOT_MARGIN, grid.ys.last() + PLOT_MARGIN)
    val high = view.cell(grid.xs.last() + PLOT_MARGIN, -PLOT_MARGIN)
    val lot = Size(high.x - low.x, high.y - low.y)
    drawRoundRect(colors.ground, low, lot, CornerRadius(cell * PLOT_ROUND))
    drawRoundRect(colors.groundDeep, low, lot, CornerRadius(cell * PLOT_ROUND), style = Stroke(max(2f, cell * RIM)))
    // The lines of the grid as string lines between stakes, as on a site.
    val line = max(1f, cell * GRID_LINE)

    fun string(
        a: Offset,
        b: Offset,
    ) {
        drawLine(colors.sign.copy(alpha = STRING_ALPHA), a, b, line)
        for (end in listOf(a, b)) {
            val half = max(2f, cell * STAKE)
            drawRect(colors.groundDeep, Offset(end.x - half, end.y - half), Size(half * 2, half * 2))
        }
    }
    for (y in grid.ys) string(view.cell(-LINE_OVER, y.toFloat()), view.cell(grid.xs.last() + LINE_OVER, y.toFloat()))
    for (x in grid.xs) string(view.cell(x.toFloat(), -LINE_OVER), view.cell(x.toFloat(), grid.ys.last() + LINE_OVER))
}

/** The name of each line on a small sign at its end: X lines at the left, Y lines at the front. */
private fun DrawScope.drawLineNames(
    grid: BuildingGrid,
    view: CanvasView,
    measurer: TextMeasurer,
    style: androidx.compose.ui.text.TextStyle,
    colors: GameColors,
) {
    fun sign(
        text: String,
        centre: Offset,
    ) {
        val laid = measurer.measure(text, style.copy(color = colors.signText))
        val w = laid.size.width + view.scale * SIGN_PAD * 2
        val h = laid.size.height + view.scale * SIGN_PAD
        val corner = Offset(centre.x - w / 2, centre.y - h / 2)
        drawRoundRect(colors.sign, corner, Size(w, h), CornerRadius(h / 2))
        drawRoundRect(
            colors.ink,
            corner,
            Size(w, h),
            CornerRadius(h / 2),
            style = Stroke(max(1f, view.scale * OUTLINE)),
        )
        drawText(laid, topLeft = Offset(centre.x - laid.size.width / 2, centre.y - laid.size.height / 2))
    }
    grid.ys.forEachIndexed { j, y -> sign(lineLabel(FrameLine(Axis.X, j)), view.cell(-NAME_OUT, y.toFloat())) }
    grid.xs.forEachIndexed { i, x -> sign(lineLabel(FrameLine(Axis.Y, i)), view.cell(x.toFloat(), -NAME_OUT)) }
}

/** A column seen from above: a square of its material, lit on one side, outlined. */
private fun DrawScope.drawColumn(
    centre: Offset,
    type: PartType,
    cell: Float,
    colors: GameColors,
    alpha: Float,
    face: Color = colors.part,
) {
    val half = cell * columnSide(type)
    val corner = Offset(centre.x - half, centre.y - half)
    drawRect(
        colors.ink.copy(alpha = alpha),
        Offset(corner.x - cell * OUTLINE, corner.y - cell * OUTLINE),
        Size(half * 2 + cell * OUTLINE * 2, half * 2 + cell * OUTLINE * 2),
    )
    drawRect(face.copy(alpha = alpha), corner, Size(half * 2, half * 2))
    drawRect(colors.partLight.copy(alpha = alpha * LIT_ALPHA), corner, Size(half * 2, half * LIT_SHARE))
}

/** Half the side of a column of [type] seen from above, in cells. */
private fun columnSide(type: PartType): Float = thicknessOf(type) * COLUMN_SQUARE

/** A wall seen from above: a strip of brick on its line, with the joints of its courses. */
private fun DrawScope.drawWallStrip(
    a: Offset,
    b: Offset,
    cell: Float,
    colors: GameColors,
    alpha: Float,
) {
    drawLine(colors.ink.copy(alpha = alpha), a, b, cell * WALL_THICK + cell * OUTLINE * 2)
    drawLine(colors.brick.copy(alpha = alpha), a, b, cell * WALL_THICK)
    val length = (b - a).getDistance()
    val bricks = max(1, (length / (cell * BRICK)).toInt())
    for (n in 1 until bricks) {
        val p = a + (b - a) * (n.toFloat() / bricks)
        val across = Offset(-(b - a).y, (b - a).x) / length * (cell * WALL_THICK / 2)
        drawLine(colors.mortar.copy(alpha = alpha), p - across, p + across, max(1f, cell * OUTLINE))
    }
}

/**
 * A slab over a bay: a panel with its thickness at the front, and arrows for the way it carries its
 * weight, which the shape of the bay decides (see [SlabSpan]).
 */
private fun DrawScope.drawSlab(
    a: Offset,
    b: Offset,
    span: SlabSpan,
    cell: Float,
    colors: GameColors,
    alpha: Float,
    hanging: Boolean,
    selected: Boolean,
) {
    val inset = cell * SLAB_INSET
    val corner = Offset(a.x + inset, a.y + inset)
    val size = Size(b.x - a.x - inset * 2, b.y - a.y - inset * 2)
    drawRect(colors.ink.copy(alpha = alpha * SLAB_EDGE), Offset(corner.x, corner.y + cell * SLAB_DROP), size)
    drawRect(colors.slab.copy(alpha = alpha * SLAB_ALPHA), corner, size)
    drawRect(
        if (hanging) {
            colors.refused.copy(alpha = alpha)
        } else if (selected) {
            colors.accent
        } else {
            colors.ink.copy(
                alpha =
                    alpha * SLAB_EDGE,
            )
        },
        corner,
        size,
        style = Stroke(max(1.5f, cell * if (selected) GAP_LINE * 2 else OUTLINE)),
    )
    val centre = Offset(corner.x + size.width / 2, corner.y + size.height / 2)
    val arrow = colors.ink.copy(alpha = alpha * ARROW_ALPHA)
    val reachX = size.width / 2 - cell * ARROW_GAP
    val reachY = size.height / 2 - cell * ARROW_GAP
    if (span != SlabSpan.ALONG_Y) drawTwoHeaded(centre - Offset(reachX, 0f), centre + Offset(reachX, 0f), cell, arrow)
    if (span != SlabSpan.ALONG_X) drawTwoHeaded(centre - Offset(0f, reachY), centre + Offset(0f, reachY), cell, arrow)
}

/** An arrow with a head at both ends, from [a] to [b]. */
private fun DrawScope.drawTwoHeaded(
    a: Offset,
    b: Offset,
    cell: Float,
    color: Color,
) {
    val width = max(1.5f, cell * ARROW_LINE)
    drawLine(color, a, b, width, StrokeCap.Round)
    val along = (b - a) / (b - a).getDistance()
    val across = Offset(-along.y, along.x)
    val head = cell * ARROW_HEAD
    for ((tip, back) in listOf(a to along, b to -along)) {
        drawLine(color, tip, tip + back * head + across * head * 0.6f, width, StrokeCap.Round)
        drawLine(color, tip, tip + back * head - across * head * 0.6f, width, StrokeCap.Round)
    }
}

private fun bayCorners(
    grid: BuildingGrid,
    bay: PlanBay,
    view: CanvasView,
): Pair<Offset, Offset> =
    view.cell(grid.xs[bay.i].toFloat(), grid.ys[bay.j + 1].toFloat()) to
        view.cell(grid.xs[bay.i + 1].toFloat(), grid.ys[bay.j].toFloat())

private fun edgeEnds(
    grid: BuildingGrid,
    line: FrameLine,
    bay: Int,
    view: CanvasView,
): Pair<Offset, Offset> {
    val a = grid.nodeOn(line, bay)
    val b = grid.nodeOn(line, bay + 1)
    return view.cell(grid.xs[a.i].toFloat(), grid.ys[a.j].toFloat()) to
        view.cell(grid.xs[b.i].toFloat(), grid.ys[b.j].toFloat())
}

/** The line whose name sign is at [x], [y] on the plan (in cells), or null. */
internal fun BuildingGrid.lineNamedAt(
    x: Float,
    y: Float,
): FrameLine? =
    ys.indices
        .firstOrNull {
            abs(x + NAME_OUT) <= SIGN_REACH && abs(y - ys[it]) <= SIGN_REACH
        }?.let { FrameLine(Axis.X, it) }
        ?: xs.indices
            .firstOrNull {
                abs(y + NAME_OUT) <= SIGN_REACH && abs(x - xs[it]) <= SIGN_REACH
            }?.let { FrameLine(Axis.Y, it) }

private const val SIGN_REACH = 0.45f
private const val PLAN_ROOM = 1.6f
private const val PLOT_MARGIN = 0.7f
private const val RIM = 0.05f
private const val STAKE = 0.06f
private const val STRING_ALPHA = 0.85f
private const val SHADOW = 0.25f
private val SHEET_EDGE = 6.dp
private val SHEET_DROP = 4.dp
private val SHEET_ROUND = 14.dp
private val SHEET_LINE = 2.dp
private const val PLOT_ROUND = 0.4f
private const val PLOT_ALPHA = 0.55f
private const val LINE_OVER = 0.5f
private const val NAME_OUT = 1.0f
private const val SIGN_PAD = 0.12f
private const val GRID_LINE = 0.025f
private const val GRID_ALPHA = 0.45f
private const val DASH = 0.18f
private const val OUTLINE = 0.03f
private const val FOOTING = 0.5f
private const val FOOTING_ALPHA = 0.6f
private const val COLUMN_SQUARE = 1.3f
private const val LIT_SHARE = 0.55f
private const val LIT_ALPHA = 0.7f
private const val WALL_THICK = 0.22f
private const val BRICK = 0.5f
private const val SLAB_INSET = 0.08f
private const val SLAB_DROP = 0.08f
private const val SLAB_ALPHA = 0.85f
private const val SLAB_EDGE = 0.35f
private const val ARROW_ALPHA = 0.55f
private const val ARROW_GAP = 0.35f
private const val ARROW_LINE = 0.035f
private const val ARROW_HEAD = 0.18f
private const val PLACE_FILL = 0.2f
private const val PLACE_EDGE = 0.45f
private const val PLACE_DOT = 0.12f
private const val ANCHOR = 0.3f
private const val GAP_LINE = 0.03f
private const val SELECT_RING = 0.12f
private const val SELECT_ALPHA = 0.8f
private const val DRAG_ALPHA = 0.5f
private const val GHOST = 0.18f
private const val OPEN_WIDE = 2.4f
private const val OPEN_EDGE = 0.4f

/**
 * Where a sideways load comes from, at the edge of the plan: three arrows pushing in for the wind,
 * three arrows both ways for the shaking.
 */
private fun DrawScope.drawLoadArrows(
    grid: BuildingGrid,
    view: CanvasView,
    along: Axis,
    quake: Boolean,
    colors: GameColors,
) {
    val cell = view.scale
    val wide = grid.xs.last().toFloat()
    val deep = grid.ys.last().toFloat()
    val color = colors.accent
    val width = max(2f, cell * ARROW_LOAD)
    for (n in 1..LOAD_ARROWS) {
        val t = n / (LOAD_ARROWS + 1f)
        val (from, to) =
            if (along == Axis.X) {
                view.cell(-LOAD_OUT - LOAD_LONG, deep * t) to view.cell(-LOAD_OUT, deep * t)
            } else {
                view.cell(wide * t, -LOAD_OUT - LOAD_LONG) to view.cell(wide * t, -LOAD_OUT)
            }
        val dir = (to - from) / (to - from).getDistance()
        val across = Offset(-dir.y, dir.x)
        val head = cell * ARROW_HEAD * 1.6f
        drawLine(color, from, to, width, StrokeCap.Round)
        drawLine(color, to, to - dir * head + across * head * 0.6f, width, StrokeCap.Round)
        drawLine(color, to, to - dir * head - across * head * 0.6f, width, StrokeCap.Round)
        if (quake) {
            drawLine(color, from, from + dir * head + across * head * 0.6f, width, StrokeCap.Round)
            drawLine(color, from, from + dir * head - across * head * 0.6f, width, StrokeCap.Round)
        }
    }
}

/**
 * The storey's outline turned a little, dashed, where core warns it would twist. It is a warning
 * drawn in place, not a movement: the game does not simulate twisting, and the result says so.
 */
private fun DrawScope.drawTwistOutline(
    grid: BuildingGrid,
    view: CanvasView,
    colors: GameColors,
) {
    val a = view.cell(0f, grid.ys.last().toFloat())
    val b = view.cell(grid.xs.last().toFloat(), 0f)
    val centre = Offset((a.x + b.x) / 2, (a.y + b.y) / 2)
    rotate(TWIST_DEGREES, centre) {
        drawRect(
            colors.refused.copy(alpha = TWIST_ALPHA),
            a,
            Size(b.x - a.x, b.y - a.y),
            style =
                Stroke(
                    max(2f, view.scale * GAP_LINE * 2),
                    pathEffect =
                        PathEffect.dashPathEffect(
                            floatArrayOf(view.scale * DASH, view.scale * DASH),
                        ),
                ),
        )
    }
}

private const val LOAD_ARROWS = 3
private const val LOAD_OUT = 0.15f
private const val LOAD_LONG = 0.55f
private const val ARROW_LOAD = 0.06f
private const val TWIST_DEGREES = 5f
private const val TWIST_ALPHA = 0.75f

/**
 * The slow blink of what is still missing, from faint to full: null, so nothing runs and nothing is
 * redrawn, when the player asked for less motion or nothing is [missing]. Read it where it is drawn.
 */
@Composable
internal fun rememberBlink(
    still: Boolean,
    missing: Boolean,
): State<Float>? =
    if (still || !missing) {
        null
    } else {
        rememberInfiniteTransition().animateFloat(
            BLINK_LOW,
            1f,
            infiniteRepeatable(tween(BLINK_MILLIS), RepeatMode.Reverse),
        )
    }

private const val BLINK_LOW = 0.3f
private const val BLINK_MILLIS = 600
