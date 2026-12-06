package io.github.jerrycode777.structlens.features.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import io.github.jerrycode777.structlens.core.game.PartKind
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.features.plan.freehand.CanvasView
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * How the site of the game is drawn (see GameKit.kt for the look as a whole): the far hills, and
 * parts that look like what they are. Every size follows the side of a cell on screen, so the
 * picture is the same at any zoom. Nothing here is allocated per part.
 */

/** Where the point ([gx], [gy]) of the grid, in cells with y up, is on screen. */
internal fun CanvasView.cell(
    gx: Float,
    gy: Float,
): Offset = Offset(offsetX + gx * scale, offsetY - gy * scale)

/**
 * The colour a part is drawn in when it is in the state [state] asks for. A part at rest keeps the
 * colour of its material; any other state (being proposed, refused, working hard, broken) tints
 * the material and never replaces it, so a column is still seen to be a column.
 */
private fun GameColors.fillOf(
    type: PartType,
    state: Color,
): Color {
    val material =
        when (type.kind) {
            PartKind.COLUMN, PartKind.BEAM -> part
            PartKind.BRACE -> steel
            PartKind.WALL -> brick
        }
    val tint = state.copy(alpha = 1f)
    return when (tint) {
        part -> material
        given -> lerp(material, given, GIVEN_MIX)
        else -> lerp(material, tint, STATE_MIX)
    }.copy(alpha = state.alpha)
}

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

/** A line of soft hills standing on the horizon. */
internal fun DrawScope.drawHills(
    groundTop: Float,
    cell: Float,
    colour: Color,
    height: Float,
    wave: Float,
    phase: Float,
) {
    val path = Path()
    path.moveTo(0f, groundTop)
    var x = 0f
    val step = max(cell * HALF, 8f)
    while (x <= size.width + step) {
        val rise =
            (sin(x / (cell * wave) + phase) * HALF + HALF) * HALF +
                (sin(x / (cell * wave * THIRD) + phase * 2) * HALF + HALF) * HALF
        path.lineTo(x, groundTop - cell * height * (BASE_HILL + rise))
        x += step
    }
    path.lineTo(size.width, groundTop)
    path.close()
    drawPath(path, colour)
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

/**
 * A column, a beam or a brace from [a] to [b] on screen, in the state [state] (see [fillOf]):
 * outlined in ink, with a lighter edge along its upper side, and for a brace a plate with a pin at
 * each end. [strain] from 0 to 1 and beyond thickens the outline and, near the limit, breaks it
 * into dashes, so that hard work is seen without colour too.
 */
internal fun DrawScope.drawBar(
    type: PartType,
    a: Offset,
    b: Offset,
    cell: Float,
    state: Color,
    colors: GameColors,
    dashed: Boolean = false,
    strain: Float = 0f,
) {
    val width = max(3f, cell * thicknessOf(type))
    val fill = colors.fillOf(type, state)
    val worked = ((strain - CALM_USE) / (1f - CALM_USE)).coerceIn(0f, 1f)
    val outline = max(1.5f, cell * OUTLINE) * (1f + worked)
    val broken = dashed || strain >= NEAR_USE
    val effect = if (broken) PathEffect.dashPathEffect(floatArrayOf(cell * DASH, cell * DASH * HALF)) else null
    val cap = if (type.kind == PartKind.BRACE) StrokeCap.Round else StrokeCap.Butt
    drawLine(colors.ink.copy(alpha = state.alpha), a, b, width + outline * 2, cap, effect)
    drawLine(fill, a, b, width, cap)
    // The lighter edge on its upper or left side: the one bit of shading a part has.
    val dx = b.x - a.x
    val dy = b.y - a.y
    val length = sqrt(dx * dx + dy * dy)
    if (length > 1f && type.kind != PartKind.BRACE) {
        var nx = -dy / length
        var ny = dx / length
        if (ny > 0f || (ny == 0f && nx > 0f)) {
            nx = -nx
            ny = -ny
        }
        val lift = Offset(nx, ny) * (width * EDGE_AT)
        // A lit top face and a shadow side: a square section seen a little from above.
        drawLine(
            lerp(fill, colors.partLight, EDGE_MIX).copy(alpha = state.alpha),
            a + lift,
            b + lift,
            width * EDGE_WIDE,
            cap,
        )
        drawLine(
            lerp(fill, colors.ink, SHADOW_MIX).copy(alpha = state.alpha),
            a - lift,
            b - lift,
            width * EDGE_WIDE,
            cap,
        )
    }
    if (type.kind == PartKind.BRACE) {
        for (end in listOf(a, b)) {
            drawCircle(colors.ink.copy(alpha = state.alpha), cell * PLATE + outline, end)
            drawCircle(fill, cell * PLATE, end)
            drawCircle(colors.joint.copy(alpha = state.alpha), cell * PIN, end)
        }
    }
}

/** A wall between its four corners, in order around it, as courses of brick. [path] is reused from frame to frame. */
internal fun DrawScope.drawPanel(
    path: Path,
    corners: List<Offset>,
    cell: Float,
    state: Color,
    colors: GameColors,
    dashed: Boolean = false,
) {
    path.rewind()
    path.moveTo(corners[0].x, corners[0].y)
    for (i in 1 until corners.size) path.lineTo(corners[i].x, corners[i].y)
    path.close()
    val fill = colors.fillOf(PartType.WALL, state)
    drawPath(path, fill)
    // Courses, and the joints of the bricks set off from course to course.
    val tall = sqrt((corners[3] - corners[0]).getDistanceSquared()) / cell
    val wide = sqrt((corners[1] - corners[0]).getDistanceSquared()) / cell
    val courses = max(2, (tall * COURSES).toInt())
    val bricks = max(2, (wide * BRICKS).toInt())
    val mortar = colors.mortar.copy(alpha = state.alpha * MORTAR_ALPHA)
    val line = max(1f, cell * MORTAR)
    for (i in 1 until courses) {
        val t = i / courses.toFloat()
        drawLine(mortar, lerp(corners[0], corners[3], t), lerp(corners[1], corners[2], t), line)
    }
    for (i in 0 until courses) {
        val low = i / courses.toFloat()
        val high = (i + 1) / courses.toFloat()
        val offset = if (i % 2 == 0) 0f else HALF
        for (j in 0 until bricks) {
            val s = (j + offset) / bricks
            if (s <= 0f || s >= 1f) continue
            val bottom = lerp(lerp(corners[0], corners[3], low), lerp(corners[1], corners[2], low), s)
            val top = lerp(lerp(corners[0], corners[3], high), lerp(corners[1], corners[2], high), s)
            drawLine(mortar, bottom, top, line)
        }
    }
    val effect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(cell * DASH, cell * DASH)) else null
    drawPath(
        path,
        colors.ink.copy(alpha = state.alpha),
        style = Stroke(max(2f, cell * OUTLINE * 1.5f), pathEffect = effect),
    )
}

/**
 * A joint of a frame: a block of concrete where parts meet, which covers the ends of their
 * outlines so the frame reads as one cast piece. While building, a small bolt marks it as a place
 * a part can start from; in a test it is quiet.
 */
internal fun DrawScope.drawJoint(
    at: Offset,
    cell: Float,
    colors: GameColors,
    editing: Boolean = false,
) {
    val side = cell * NODE
    drawRect(colors.part, Offset(at.x - side / 2, at.y - side / 2), Size(side, side))
    if (editing) drawCircle(colors.ink, cell * JOINT, at)
}

private const val HALF = 0.5f
private const val THIRD = 0.37f
private const val GIVEN_MIX = 0.55f
private const val STATE_MIX = 0.72f
internal const val FAR_HILL = 1.9f
internal const val FAR_WAVE = 2.6f
internal const val NEAR_HILL = 1.0f
internal const val NEAR_WAVE = 1.7f
private const val BASE_HILL = 0.25f
private const val OUTLINE = 0.02f
private const val NODE = 0.2f
private const val SHADOW_MIX = 0.22f
private const val DASH = 0.14f
private const val THIN = 0.03f
private const val LIGHT = 0.1f
private const val HEAVY = 0.3f
private const val BRACE = 0.07f
private const val PLATE = 0.1f
private const val PIN = 0.04f
private const val JOINT = 0.035f
private const val EDGE_AT = 0.26f
private const val EDGE_WIDE = 0.24f
private const val EDGE_MIX = 0.65f
private const val COURSES = 5f
private const val BRICKS = 2.5f
private const val MORTAR = 0.022f
private const val MORTAR_ALPHA = 0.85f
private const val CALM_USE = 0.5f
private const val NEAR_USE = 0.85f
