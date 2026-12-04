package io.github.jerrycode777.structlens.features.plan.freehand

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.PlanBox
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.WallKind

/** The colours of a proposal drawn over the ink. The accent marks what was understood, and the selection. */
internal class ProposalColors(
    val paper: Color,
    val ink: Color,
    val accent: Color,
    val fill: Color,
)

/**
 * Draws [proposal] over the drawing it was made from: the outline as a clean closed line, exterior
 * walls heavy and interior ones lighter, openings as gaps with ticks, columns as squares, and a beam
 * as two thin dashed lines, one on each side of where it runs, so that it shows both alone and along
 * the top of a wall.
 *
 * [showCorners] marks the corners of the outline as things that can be dragged, for the review.
 *
 * [progress] runs from 0 to 1 while the proposal is being revealed: the outline is traced, the
 * walls, openings and columns follow in order, and a line sweeps across the drawing, so the owner
 * sees the drawing being read instead of a result appearing from nowhere. At 1 everything is shown.
 */
internal fun DrawScope.drawProposal(
    proposal: PlanProposal,
    box: PlanBox,
    view: CanvasView,
    colors: ProposalColors,
    selected: PlanElement? = null,
    progress: Float = 1f,
    showCorners: Boolean = false,
) {
    fun on(point: PlanPoint): Offset {
        val at = view.toScreen(box.toCanvas(point).toInkPoint())
        return Offset(at.x, at.y)
    }
    if (proposal.outline.size >= 3) {
        val path =
            Path().apply {
                proposal.outline.forEachIndexed { index, corner ->
                    val at = on(corner)
                    if (index == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y)
                }
                close()
            }
        val traced = (progress / OUTLINE_SHARE).coerceIn(0f, 1f)
        if (traced >= 1f) {
            drawPath(path, colors.fill)
            drawPath(path, colors.accent, style = Stroke(OUTLINE_LINE.toPx(), join = StrokeJoin.Round))
        } else {
            val measure = PathMeasure().apply { setPath(path, true) }
            val part = Path()
            measure.getSegment(0f, measure.length * traced, part, true)
            drawPath(
                part,
                colors.accent,
                style = Stroke(OUTLINE_LINE.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
    // What follows the outline appears item by item over the rest of the pass.
    val items =
        proposal.walls.size + proposal.openings.size + proposal.beams.size + proposal.columns.size +
            proposal.stairs.size
    var order = 0

    fun shown(): Float {
        val starts = OUTLINE_SHARE + (1f - OUTLINE_SHARE) * (order++ / items.coerceAtLeast(1).toFloat())
        return ((progress - starts) / ITEM_FADE).coerceIn(0f, 1f)
    }
    proposal.walls.forEachIndexed { index, wall ->
        val alpha = shown()
        if (alpha <= 0f) return@forEachIndexed
        val isSelected = selected == PlanElement.Wall(index)
        val width = if (wall.kind == WallKind.EXTERIOR) EXTERIOR_LINE else INTERIOR_LINE
        val color = if (isSelected) colors.accent else colors.ink
        // A selected wall stands out by more than its colour: a wide glow under the line.
        if (isSelected) {
            val glow = (width * SELECTED_GLOW).toPx()
            drawLine(colors.accent, on(wall.a), on(wall.b), glow, StrokeCap.Round, alpha = SELECTED_ALPHA)
        }
        drawLine(color, on(wall.a), on(wall.b), width.toPx(), StrokeCap.Round, alpha = alpha)
        if (isSelected) {
            // The two ends can be dragged: each gets a handle.
            for (end in listOf(wall.a, wall.b)) {
                drawCircle(colors.paper, HANDLE.toPx(), on(end))
                drawCircle(colors.accent, HANDLE.toPx(), on(end), style = Stroke(OUTLINE_LINE.toPx()))
            }
        }
    }
    proposal.openings.indices.forEach { index ->
        val alpha = shown()
        val (from, to) = proposal.openingEnds(index) ?: return@forEach
        if (alpha <= 0f) return@forEach
        val start = on(from)
        val end = on(to)
        val isSelected = selected == PlanElement.Opening(index)
        // A gap in the wall: the paper shows through, and a tick closes each side of it.
        drawLine(colors.paper, start, end, (EXTERIOR_LINE + 2.dp).toPx(), alpha = alpha)
        drawLine(colors.accent, start, end, if (isSelected) INTERIOR_LINE.toPx() else HAIRLINE.toPx(), alpha = alpha)
        val length = (end - start).getDistance().coerceAtLeast(1f)
        val across = Offset(-(end.y - start.y) / length, (end.x - start.x) / length) * TICK.toPx()
        drawLine(colors.accent, start - across, start + across, OUTLINE_LINE.toPx(), StrokeCap.Round, alpha = alpha)
        drawLine(colors.accent, end - across, end + across, OUTLINE_LINE.toPx(), StrokeCap.Round, alpha = alpha)
    }
    proposal.beams.forEachIndexed { index, beam ->
        val alpha = shown()
        if (alpha <= 0f) return@forEachIndexed
        val start = on(beam.a)
        val end = on(beam.b)
        val isSelected = selected == PlanElement.Beam(index)
        val color = if (isSelected) colors.accent else colors.ink
        val length = (end - start).getDistance().coerceAtLeast(1f)
        // The two edges of the beam, seen from above: outside the line of a wall, so both can be seen.
        val across = Offset(-(end.y - start.y) / length, (end.x - start.x) / length) * BEAM_HALF.toPx()
        val dashes = PathEffect.dashPathEffect(floatArrayOf(BEAM_DASH.toPx(), BEAM_GAP.toPx()))
        if (isSelected) {
            drawLine(
                colors.accent,
                start,
                end,
                (BEAM_HALF * SELECTED_GLOW).toPx(),
                StrokeCap.Round,
                alpha = SELECTED_ALPHA,
            )
        }
        for (side in listOf(across, -across)) {
            drawLine(color, start + side, end + side, BEAM_LINE.toPx(), alpha = alpha, pathEffect = dashes)
        }
        if (isSelected) {
            for (at in listOf(start, end)) {
                drawCircle(colors.paper, HANDLE.toPx(), at)
                drawCircle(colors.accent, HANDLE.toPx(), at, style = Stroke(OUTLINE_LINE.toPx()))
            }
        }
    }
    proposal.columns.forEachIndexed { index, column ->
        val alpha = shown()
        if (alpha <= 0f) return@forEachIndexed
        val at = on(column)
        val half = COLUMN.toPx() / 2
        val color = if (selected == PlanElement.Column(index)) colors.accent else colors.ink
        drawRect(colors.paper, at - Offset(half + 1.5f, half + 1.5f), Size(2 * half + 3f, 2 * half + 3f), alpha = alpha)
        drawRect(color, at - Offset(half, half), Size(2 * half, 2 * half), alpha = alpha)
    }
    proposal.stairs.forEachIndexed { index, flight ->
        val alpha = shown()
        if (alpha <= 0f) return@forEachIndexed
        // Stairs as plans draw them: a small box of treads.
        val at = on(flight)
        val half = STAIRS.toPx() / 2
        val low = half * STAIRS_DEPTH
        val color = if (selected == PlanElement.Stairs(index)) colors.accent else colors.ink
        val line = Stroke(STAIRS_LINE.toPx())
        drawRect(colors.paper, at - Offset(half, low), Size(2 * half, 2 * low), alpha = alpha)
        drawRect(color, at - Offset(half, low), Size(2 * half, 2 * low), alpha = alpha, style = line)
        for (tread in 1 until STAIRS_TREADS) {
            val x = at.x - half + tread * 2 * half / STAIRS_TREADS
            drawLine(color, Offset(x, at.y - low), Offset(x, at.y + low), STAIRS_LINE.toPx(), alpha = alpha)
        }
    }
    if (showCorners && progress >= 1f) {
        // The corners of the outline can be dragged: each shows a small handle.
        proposal.outline.forEach { corner ->
            drawCircle(colors.paper, CORNER.toPx(), on(corner))
            drawCircle(colors.accent, CORNER.toPx(), on(corner), style = Stroke(HAIRLINE.toPx() * 1.5f))
        }
    }
    if (progress < 1f) {
        // The reading line, sweeping from one side of the drawing to the other.
        val topLeft = on(PlanPoint(0.0, 0.0))
        val bottomRight = on(PlanPoint(1.0, 1.0))
        val x = topLeft.x + (bottomRight.x - topLeft.x) * progress
        drawLine(
            colors.accent,
            Offset(x, topLeft.y),
            Offset(x, bottomRight.y),
            HAIRLINE.toPx() * 2,
            alpha = SWEEP_ALPHA,
        )
    }
}

private const val OUTLINE_SHARE = 0.4f
private const val ITEM_FADE = 0.12f
private const val SWEEP_ALPHA = 0.55f
private val OUTLINE_LINE = 2.dp
private val EXTERIOR_LINE = 5.dp
private val INTERIOR_LINE = 3.dp
private const val SELECTED_GLOW = 4
private const val SELECTED_ALPHA = 0.35f
private val HAIRLINE = 1.dp
private val HANDLE = 7.dp
private val CORNER = 4.5.dp
private val TICK = 6.dp
private val COLUMN = 10.dp
private val BEAM_HALF = 5.dp
private val BEAM_LINE = 1.5.dp
private val BEAM_DASH = 7.dp
private val BEAM_GAP = 4.dp
private val STAIRS = 34.dp
private val STAIRS_LINE = 2.5.dp
private const val STAIRS_DEPTH = 0.65f
private const val STAIRS_TREADS = 4
