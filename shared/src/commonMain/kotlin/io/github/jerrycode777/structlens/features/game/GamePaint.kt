package io.github.jerrycode777.structlens.features.game

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartKind
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.plan.freehand.CanvasView
import kotlin.math.max

/*
 * How the game is drawn: a building site seen from the front, on the paper of the app. Every size
 * follows the side of a cell on screen, so the picture is the same at any zoom.
 */

/** The colours of the game, taken from the theme so that it belongs to the app in light and in dark. */
internal data class GameColors(
    val skyTop: Color,
    val skyBottom: Color,
    val ground: Color,
    val groundLine: Color,
    val dot: Color,
    val foundation: Color,
    /** A part the player built, at rest. */
    val part: Color,
    /** A part the level gives. */
    val given: Color,
    val joint: Color,
    val accent: Color,
    val refused: Color,
    val slab: Color,
    val load: Color,
    val open: Color,
    /** A part working near its strength, and one beyond it. Neither is green: no colour here says "safe". */
    val strained: Color,
    val breaking: Color,
    val flash: Color,
    val dust: Color,
)

@Composable
internal fun gameColors(): GameColors {
    val scheme = MaterialTheme.colorScheme
    val palette = StructLensTheme.palette
    return GameColors(
        skyTop = scheme.surface,
        skyBottom = lerp(scheme.surface, scheme.primary, SKY_TINT),
        ground = lerp(scheme.surfaceVariant, scheme.onSurface, GROUND_DEPTH),
        groundLine = scheme.onSurfaceVariant,
        dot = scheme.outlineVariant,
        foundation = scheme.onSurfaceVariant,
        part = palette.drawingLine,
        given = palette.drawingUnknownLine,
        joint = scheme.surface,
        accent = scheme.primary,
        refused = palette.attention.accent,
        slab = lerp(scheme.surfaceVariant, scheme.onSurface, SLAB_DEPTH),
        load = palette.investigate.accent,
        open = palette.caution.accent,
        strained = palette.caution.accent,
        breaking = palette.attention.accent,
        flash = Color.White,
        dust = scheme.onSurfaceVariant,
    )
}

/** Where the point ([gx], [gy]) of the grid, in cells with y up, is on screen. */
internal fun CanvasView.cell(
    gx: Float,
    gy: Float,
): Offset = Offset(offsetX + gx * scale, offsetY - gy * scale)

/** The colour of a part that works at [use] of its strength: its own until half, then towards the two warnings. */
internal fun GameColors.ofUse(
    use: Float,
    rest: Color,
): Color =
    when {
        use <= CALM_USE -> rest
        use <= NEAR_USE -> lerp(rest, strained, (use - CALM_USE) / (NEAR_USE - CALM_USE))
        else -> lerp(strained, breaking, ((use - NEAR_USE) / (1f - NEAR_USE)).coerceIn(0f, 1f))
    }

/** The sky, the dots of the grid, the ground and its foundations. [groundShift] moves the ground sideways, in cells. */
internal fun DrawScope.drawSite(
    level: GameLevel,
    view: CanvasView,
    colors: GameColors,
    groundShift: Float = 0f,
) {
    drawRect(Brush.verticalGradient(listOf(colors.skyTop, colors.skyBottom)))
    val dot = max(1.2f, view.scale * DOT)
    for (x in 0..level.width) {
        for (y in 1..level.height) drawCircle(colors.dot, dot, view.cell(x.toFloat(), y.toFloat()))
    }
    val groundTop = view.cell(0f, 0f).y
    val slide = groundShift * view.scale
    drawRect(colors.ground, Offset(0f, groundTop), Size(size.width, (size.height - groundTop).coerceAtLeast(0f)))
    drawLine(
        colors.groundLine,
        Offset(0f, groundTop),
        Offset(size.width, groundTop),
        max(1.5f, view.scale * GROUND_LINE),
    )
    // The earth, hatched, so that its shaking can be seen.
    val gap = view.scale * HATCH_GAP
    var hatch = (slide % gap) - gap
    while (hatch < size.width) {
        drawLine(
            colors.groundLine.copy(alpha = HATCH_ALPHA),
            Offset(hatch, groundTop + view.scale * HATCH_DROP),
            Offset(hatch + gap * HALF, groundTop + view.scale * GROUND_LINE),
            max(1f, view.scale * HATCH_LINE),
        )
        hatch += gap
    }
    val block = view.scale * FOUNDATION
    for (point in level.foundations) {
        val at = view.cell(point.x.toFloat() + groundShift, 0f)
        drawRoundRect(
            colors.foundation,
            Offset(at.x - block, at.y),
            Size(block * 2, block),
            CornerRadius(block * CORNER),
        )
    }
}

/** The floors a structure must carry, the heavy things on it, and the areas the level keeps open. */
internal fun DrawScope.drawTask(
    level: GameLevel,
    view: CanvasView,
    colors: GameColors,
    /** The left ends of the cells of a floor that nothing carries yet. */
    uncarried: Set<GridPoint>,
    /** The loads that stand where no part ends yet. */
    unjoined: Set<GridPoint>,
    alpha: Float = 1f,
    shiftOf: (GridPoint) -> Offset = { Offset.Zero },
) {
    val dashes = PathEffect.dashPathEffect(floatArrayOf(view.scale * DASH, view.scale * DASH))
    for (area in level.keepOpen) {
        val topLeft = view.cell(area.lowerLeft.x.toFloat(), area.upperRight.y.toFloat())
        val bottomRight = view.cell(area.upperRight.x.toFloat(), area.lowerLeft.y.toFloat())
        val box = Size(bottomRight.x - topLeft.x, bottomRight.y - topLeft.y)
        drawRect(colors.open.copy(alpha = OPEN_FILL * alpha), topLeft, box)
        drawRect(
            colors.open.copy(alpha = alpha),
            topLeft,
            box,
            style = Stroke(max(1f, view.scale * THIN), pathEffect = dashes),
        )
    }
    val thick = view.scale * SLAB
    for (floor in level.floors) {
        for (x in floor.fromX until floor.toX) {
            val cell = GridPoint(x, floor.y)
            val moved = shiftOf(cell)
            val left = view.cell(x.toFloat(), floor.y.toFloat()) + moved
            val missing = cell in uncarried
            val colour = if (missing) colors.refused else colors.slab
            drawRect(
                colour.copy(alpha = (if (missing) MISSING_FILL else SLAB_FILL) * alpha),
                Offset(left.x, left.y - thick),
                Size(view.scale, thick),
            )
            if (missing) {
                drawRect(
                    colour.copy(alpha = alpha),
                    Offset(left.x, left.y - thick),
                    Size(view.scale, thick),
                    style = Stroke(max(1f, view.scale * THIN), pathEffect = dashes),
                )
            }
            // The weight on it, as a small arrow pointing down.
            weightArrow(Offset(left.x + view.scale * HALF, left.y - thick), view.scale, colors.load.copy(alpha = alpha))
        }
    }
    for (load in level.pointLoads) {
        val at = view.cell(load.at.x.toFloat(), load.at.y.toFloat()) + shiftOf(load.at)
        val side = view.scale * TANK
        val colour = if (load.at in unjoined) colors.refused else colors.load
        drawRoundRect(
            colour.copy(alpha = alpha),
            Offset(at.x - side, at.y - side * 2),
            Size(side * 2, side * 2),
            CornerRadius(side * CORNER),
        )
        if (load.at in unjoined) {
            drawCircle(
                colour.copy(alpha = alpha),
                view.scale * RING,
                at,
                style = Stroke(max(1.5f, view.scale * THIN), pathEffect = dashes),
            )
        }
    }
}

private fun DrawScope.weightArrow(
    tip: Offset,
    cell: Float,
    colour: Color,
) {
    val stem = cell * ARROW
    val head = stem * ARROW_HEAD
    val line = max(1f, cell * THIN)
    drawLine(colour, Offset(tip.x, tip.y - stem), tip, line, StrokeCap.Round)
    drawLine(colour, Offset(tip.x - head, tip.y - head), tip, line, StrokeCap.Round)
    drawLine(colour, Offset(tip.x + head, tip.y - head), tip, line, StrokeCap.Round)
}

/**
 * How thick a part of [type] is drawn, as a share of a cell: the dearest column or beam the game
 * has is the thickest, and the others in proportion to their price. It follows the game's own
 * numbers, whatever they are changed to.
 */
internal fun thicknessOf(type: PartType): Float =
    when (type.kind) {
        PartKind.COLUMN, PartKind.BEAM -> {
            val dearest = PartType.entries.filter { it.kind == type.kind }.maxOf { it.costPerUnit }
            LIGHT + (HEAVY - LIGHT) * (type.costPerUnit.toFloat() / dearest).coerceIn(0f, 1f)
        }

        PartKind.BRACE -> {
            BRACE
        }

        PartKind.WALL -> {
            THIN
        }
    }

/** A column, a beam or a brace from [a] to [b] on screen. */
internal fun DrawScope.drawBar(
    type: PartType,
    a: Offset,
    b: Offset,
    cell: Float,
    colour: Color,
    jointColour: Color,
    dashed: Boolean = false,
) {
    val width = max(2f, cell * thicknessOf(type))
    val effect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(cell * DASH, cell * DASH)) else null
    drawLine(colour, a, b, width, StrokeCap.Round, effect)
    if (type.kind == PartKind.BRACE) {
        // A brace is pinned: a small eye at each end.
        drawCircle(jointColour, cell * PIN, a)
        drawCircle(colour, cell * PIN, a, style = Stroke(max(1f, cell * THIN)))
        drawCircle(jointColour, cell * PIN, b)
        drawCircle(colour, cell * PIN, b, style = Stroke(max(1f, cell * THIN)))
    }
}

/** A wall between its four corners, in order around it. [path] is reused from frame to frame. */
internal fun DrawScope.drawPanel(
    path: Path,
    corners: List<Offset>,
    cell: Float,
    colour: Color,
    dashed: Boolean = false,
) {
    path.rewind()
    path.moveTo(corners[0].x, corners[0].y)
    for (i in 1 until corners.size) path.lineTo(corners[i].x, corners[i].y)
    path.close()
    drawPath(path, colour.copy(alpha = colour.alpha * PANEL_FILL))
    val effect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(cell * DASH, cell * DASH)) else null
    drawPath(path, colour, style = Stroke(max(1.5f, cell * THIN * 2), pathEffect = effect))
    // Courses of blocks, so that a wall is not mistaken for an empty frame.
    val courses = WALL_COURSES
    for (i in 1 until courses) {
        val t = i / courses.toFloat()
        drawLine(
            colour.copy(alpha = colour.alpha * COURSE_ALPHA),
            androidx.compose.ui.geometry
                .lerp(corners[0], corners[3], t),
            androidx.compose.ui.geometry
                .lerp(corners[1], corners[2], t),
            max(1f, cell * THIN),
        )
    }
}

/** A part at rest on the grid, as the editor shows it. */
internal fun DrawScope.drawPartAtRest(
    part: GamePart,
    view: CanvasView,
    path: Path,
    colour: Color,
    jointColour: Color,
    dashed: Boolean = false,
) {
    if (part.type.kind == PartKind.WALL) {
        drawPanel(
            path,
            part.shownCorners().map { view.cell(it.x.toFloat(), it.y.toFloat()) },
            view.scale,
            colour,
            dashed,
        )
    } else {
        drawBar(
            part.type,
            view.cell(part.a.x.toFloat(), part.a.y.toFloat()),
            view.cell(part.b.x.toFloat(), part.b.y.toFloat()),
            view.scale,
            colour,
            jointColour,
            dashed,
        )
    }
}

/** The joint of a frame: a disc where parts meet. */
internal fun DrawScope.drawJoint(
    at: Offset,
    cell: Float,
    colors: GameColors,
) {
    drawCircle(colors.joint, cell * JOINT, at)
    drawCircle(colors.part, cell * JOINT, at, style = Stroke(max(1.2f, cell * THIN)))
}

private const val SKY_TINT = 0.08f
private const val GROUND_DEPTH = 0.12f
private const val SLAB_DEPTH = 0.35f
private const val DOT = 0.035f
private const val GROUND_LINE = 0.05f
private const val HATCH_GAP = 0.5f
private const val HATCH_DROP = 0.42f
private const val HATCH_LINE = 0.03f
private const val HATCH_ALPHA = 0.35f
private const val FOUNDATION = 0.26f
private const val CORNER = 0.25f
private const val DASH = 0.14f
private const val THIN = 0.03f
private const val OPEN_FILL = 0.08f
private const val SLAB = 0.2f
private const val SLAB_FILL = 0.55f
private const val MISSING_FILL = 0.18f
private const val TANK = 0.3f
private const val RING = 0.34f
private const val ARROW = 0.3f
private const val ARROW_HEAD = 0.35f
private const val HALF = 0.5f
private const val HEAVY = 0.2f
private const val LIGHT = 0.04f
private const val BRACE = 0.06f
private const val PIN = 0.07f
private const val JOINT = 0.09f
private const val PANEL_FILL = 0.22f
private const val COURSE_ALPHA = 0.5f
private const val WALL_COURSES = 4
private const val CALM_USE = 0.5f
private const val NEAR_USE = 0.85f
