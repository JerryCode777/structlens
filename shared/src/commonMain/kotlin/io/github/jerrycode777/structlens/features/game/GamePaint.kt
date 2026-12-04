package io.github.jerrycode777.structlens.features.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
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
import io.github.jerrycode777.structlens.features.plan.freehand.CanvasView
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * How the site of the game is drawn (see GameKit.kt for the look as a whole): the sky and the far
 * hills, the ground cut open, and parts that look like what they are. Every size follows the side
 * of a cell on screen, so the picture is the same at any zoom. Nothing here is allocated per part.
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

/**
 * The sky, the sun and the hills, the grid, and the ground cut open with its footings. [groundShift] moves the ground
 * sideways, in cells.
 */
internal fun DrawScope.drawSite(
    level: GameLevel,
    view: CanvasView,
    colors: GameColors,
    groundShift: Float = 0f,
    /** How far the whole scene has swayed, in cells: already in [view], and told here for the soil, which has no place on the grid. */
    cameraShift: Float = 0f,
) {
    val cell = view.scale
    val groundTop = view.cell(0f, 0f).y
    drawRect(Brush.verticalGradient(listOf(colors.skyTop, colors.skyBottom), endY = max(groundTop, 1f)))
    drawCircle(colors.sun, cell * SUN, Offset(size.width * SUN_X, max(groundTop * SUN_Y, cell)))
    drawHills(groundTop, cell, colors.hillFar, FAR_HILL, FAR_WAVE, 0f)
    drawHills(groundTop, cell, colors.hillNear, NEAR_HILL, NEAR_WAVE, 1.7f)

    val dot = max(1.2f, cell * DOT)
    for (x in 0..level.width) {
        for (y in 1..level.height) drawCircle(colors.dot, dot, view.cell(x.toFloat(), y.toFloat()))
    }

    // The ground, cut open: soil, a darker layer under a wavy line, stones, and grass along the top.
    val slide = (groundShift + cameraShift) * cell
    val depth = (size.height - groundTop).coerceAtLeast(0f)
    drawRect(colors.ground, Offset(0f, groundTop), Size(size.width, depth))
    val deepTop = groundTop + cell * DEEP_AT
    drawRect(colors.groundDeep, Offset(0f, deepTop), Size(size.width, (size.height - deepTop).coerceAtLeast(0f)))
    val step = cell * STONE_GAP
    var at = (slide % step) - step
    var index = ((-slide / step).toInt())
    while (at < size.width + step) {
        // The same stones in the same places every frame: their place comes from their number.
        val wobble = sin(index * STONE_SEED) * HALF + HALF
        val stone =
            Offset(
                at + step * wobble,
                groundTop + cell * (STONE_TOP + STONE_SPAN * sin(index * STONE_SEED_2).let { it * it }),
            )
        drawCircle(colors.pebble, cell * (STONE + STONE * wobble), stone)
        // The edge of the deeper layer, as short strokes that follow the shaking.
        drawLine(
            colors.ground,
            Offset(at, deepTop),
            Offset(at + step * HALF, deepTop),
            max(2f, cell * DEEP_EDGE),
            StrokeCap.Round,
        )
        at += step
        index++
    }
    val block = cell * FOOTING
    for (point in level.foundations) {
        val top = view.cell(point.x.toFloat() + groundShift, 0f)
        drawRoundRect(
            colors.foundation,
            Offset(top.x - block, top.y),
            Size(block * 2, block * FOOTING_DEEP),
            CornerRadius(block * CORNER),
        )
        drawRoundRect(
            colors.ink,
            Offset(top.x - block, top.y),
            Size(block * 2, block * FOOTING_DEEP),
            CornerRadius(block * CORNER),
            style = Stroke(max(1.5f, cell * OUTLINE)),
        )
    }
    val grass = cell * GRASS
    drawRect(colors.grass, Offset(0f, groundTop - grass * HALF), Size(size.width, grass))
    drawLine(
        colors.groundLine,
        Offset(0f, groundTop + grass * HALF),
        Offset(size.width, groundTop + grass * HALF),
        max(
            1.5f,
            cell * OUTLINE,
        ),
    )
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
    /** How strongly a floor that nothing carries is drawn now: below 1 while it blinks. */
    missingAlpha: Float = 1f,
) {
    val cell = view.scale
    val line = max(1.5f, cell * OUTLINE)
    val dashes = PathEffect.dashPathEffect(floatArrayOf(cell * DASH, cell * DASH))
    for (area in level.keepOpen) {
        val topLeft = view.cell(area.lowerLeft.x.toFloat(), area.upperRight.y.toFloat())
        val bottomRight = view.cell(area.upperRight.x.toFloat(), area.lowerLeft.y.toFloat())
        val box = Size(bottomRight.x - topLeft.x, bottomRight.y - topLeft.y)
        drawRect(colors.open.copy(alpha = OPEN_FILL * alpha), topLeft, box)
        drawRect(colors.ink.copy(alpha = alpha), topLeft, box, style = Stroke(line * 2, pathEffect = dashes))
        drawRect(colors.open.copy(alpha = alpha), topLeft, box, style = Stroke(line, pathEffect = dashes))
    }
    val thick = cell * SLAB
    for (floor in level.floors) {
        for (x in floor.fromX until floor.toX) {
            val at = GridPoint(x, floor.y)
            val left = view.cell(x.toFloat(), floor.y.toFloat()) + shiftOf(at)
            val right = view.cell(x + 1f, floor.y.toFloat()) + shiftOf(GridPoint(x + 1, floor.y))
            val missing = at in uncarried
            // The slab lies on the beam: its underside at the beam's top, not through it.
            val seat = Offset(0f, -cell * SLAB_SEAT)
            val up = Offset(0f, -thick * HALF) + seat
            if (missing) {
                // Not carried yet: the slab is only an outline in the colour of "this cannot be".
                val blink = alpha * missingAlpha
                drawLine(
                    colors.refused.copy(alpha = MISSING_FILL * blink),
                    left + up,
                    right + up,
                    thick,
                    StrokeCap.Butt,
                )
                drawLine(colors.refused.copy(alpha = blink), left + up * 2f, right + up * 2f, line, pathEffect = dashes)
                drawLine(colors.refused.copy(alpha = blink), left, right, line, pathEffect = dashes)
            } else {
                drawLine(colors.ink.copy(alpha = alpha), left + up, right + up, thick + line * 2, StrokeCap.Butt)
                drawLine(colors.slab.copy(alpha = alpha), left + up, right + up, thick, StrokeCap.Butt)
                // Its top edge, lit, where the furniture stands.
                val top = Offset(0f, -thick * HALF + line)
                drawLine(
                    colors.partLight.copy(alpha = alpha),
                    left + up + top,
                    right + up + top,
                    line * 1.5f,
                    StrokeCap.Butt,
                )
            }
            // The weight it carries: a piece of furniture standing on the slab's top.
            val floorTop = Offset(0f, -cell * FLOOR_TOP)
            drawFurniture(furnitureAt(x, floor.y), lerp(left, right, HALF) + floorTop, cell, colors, alpha)
        }
    }
    for (load in level.pointLoads) {
        val at = view.cell(load.at.x.toFloat(), load.at.y.toFloat()) + shiftOf(load.at)
        drawTank(at + Offset(0f, -thick), cell * TANK, colors, alpha, warned = load.at in unjoined)
        if (load.at in unjoined) {
            drawCircle(
                colors.refused.copy(alpha = alpha),
                cell * RING,
                at,
                style = Stroke(line * 1.5f, pathEffect = dashes),
            )
        }
    }
}

/** A crate standing on [foot], [side] wide: the picture of a weight to be carried. */
internal fun DrawScope.drawCrate(
    foot: Offset,
    side: Float,
    colors: GameColors,
    alpha: Float = 1f,
) {
    val topLeft = Offset(foot.x - side / 2, foot.y - side)
    val box = Size(side, side)
    val line = max(1.2f, side * CRATE_LINE)
    drawRect(colors.load.copy(alpha = alpha), topLeft, box)
    drawLine(colors.loadBand.copy(alpha = alpha), topLeft, topLeft + Offset(side, side), line)
    drawLine(colors.loadBand.copy(alpha = alpha), topLeft + Offset(side, 0f), topLeft + Offset(0f, side), line)
    drawRect(colors.ink.copy(alpha = alpha), topLeft, box, style = Stroke(line))
}

/** A tank standing on [foot]: the picture of one heavy thing. */
private fun DrawScope.drawTank(
    foot: Offset,
    half: Float,
    colors: GameColors,
    alpha: Float,
    warned: Boolean,
) {
    val topLeft = Offset(foot.x - half, foot.y - half * TANK_TALL)
    val box = Size(half * 2, half * TANK_TALL)
    val line = max(1.5f, half * TANK_LINE)
    val fill = if (warned) lerp(colors.steel, colors.refused, STATE_MIX) else colors.steel
    drawRoundRect(fill.copy(alpha = alpha), topLeft, box, CornerRadius(half * CORNER))
    for (band in 1..2) {
        val y = topLeft.y + box.height * band / 3f
        drawLine(
            colors.ink.copy(alpha = alpha * BAND_ALPHA),
            Offset(topLeft.x, y),
            Offset(topLeft.x + box.width, y),
            line,
        )
    }
    drawRoundRect(colors.ink.copy(alpha = alpha), topLeft, box, CornerRadius(half * CORNER), style = Stroke(line))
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

/** A part at rest on the grid, as the editor shows it. */
internal fun DrawScope.drawPartAtRest(
    part: GamePart,
    view: CanvasView,
    path: Path,
    state: Color,
    colors: GameColors,
    dashed: Boolean = false,
) {
    if (part.type.kind == PartKind.WALL) {
        drawPanel(
            path,
            part.shownCorners().map {
                view.cell(it.x.toFloat(), it.y.toFloat())
            },
            view.scale,
            state,
            colors,
            dashed,
        )
    } else {
        drawBar(
            part.type,
            view.cell(part.a.x.toFloat(), part.a.y.toFloat()),
            view.cell(part.b.x.toFloat(), part.b.y.toFloat()),
            view.scale,
            state,
            colors,
            dashed,
        )
    }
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
private const val SUN = 0.9f
private const val SUN_X = 0.84f
private const val SUN_Y = 0.24f
internal const val FAR_HILL = 1.9f
internal const val FAR_WAVE = 2.6f
internal const val NEAR_HILL = 1.0f
internal const val NEAR_WAVE = 1.7f
private const val BASE_HILL = 0.25f
private const val DOT = 0.03f
private const val OUTLINE = 0.02f
private const val NODE = 0.2f
private const val SHADOW_MIX = 0.22f
private const val DEEP_AT = 0.75f
private const val DEEP_EDGE = 0.08f
private const val STONE_GAP = 0.8f
private const val STONE_SEED = 12.9898f
private const val STONE_SEED_2 = 78.233f
private const val STONE_TOP = 0.3f
private const val STONE_SPAN = 0.9f
private const val STONE = 0.035f
private const val GRASS = 0.14f
private const val FOOTING = 0.34f
private const val FOOTING_DEEP = 1.3f
private const val CORNER = 0.2f
private const val DASH = 0.14f
private const val THIN = 0.03f
private const val OPEN_FILL = 0.14f
private const val SLAB = 0.2f
private const val SLAB_SEAT = 0.08f

/** Where the top of a floor's slab is, above the floor's line, in cells: furniture and people stand there. */
internal const val FLOOR_TOP = 0.28f
private const val MISSING_FILL = 0.22f
private const val CRATE = 0.3f
private const val CRATE_LINE = 0.08f
private const val TANK = 0.34f
private const val TANK_TALL = 2.1f
private const val TANK_LINE = 0.1f
private const val BAND_ALPHA = 0.5f
private const val RING = 0.4f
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
