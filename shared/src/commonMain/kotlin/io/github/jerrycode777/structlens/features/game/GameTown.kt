package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import io.github.jerrycode777.structlens.features.game.scene3d.FinishedLook
import io.github.jerrycode777.structlens.features.game.scene3d.GroundFloor
import io.github.jerrycode777.structlens.features.game.scene3d.RoomUse

/*
 * The map as a town the player's engineer walks through: each plot an empty lot behind a fence until it
 * opens, then a site with its client waiting by it, and once passed the building finished as its client
 * asked, drawn flat from the front. Every figure here is the game's own, drawn from a few shapes.
 */

/** How a plot of the town stands. */
internal enum class PlotState {
    /** Not open yet: an empty lot behind a fence. */
    LOCKED,

    /** Open and not passed: a site, its client waiting by it. */
    OPEN,

    /** Passed: the building finished. */
    PASSED,
}

/** How the plot of a level stands: [open] says whether it can be played, [stars] what it was passed with. */
internal fun plotStateOf(
    open: Boolean,
    stars: Int,
): PlotState =
    when {
        !open -> PlotState.LOCKED
        stars > 0 -> PlotState.PASSED
        else -> PlotState.OPEN
    }

/** An empty lot: bare earth with a few tufts and stones. The fence over it is the plot's. */
@Composable
internal fun LotPicture(modifier: Modifier = Modifier) {
    val colors = gameColors()
    Canvas(modifier.clearAndSetSemantics { }) { drawLot(colors) }
}

/** A site and its client waiting by it, on the right: [site] draws the site under them. */
@Composable
internal fun SitePicture(
    client: ClientLook,
    modifier: Modifier = Modifier,
    site: @Composable (Modifier) -> Unit,
) {
    val colors = gameColors()
    androidx.compose.foundation.layout.Box(modifier) {
        site(Modifier.matchParentSize())
        Canvas(Modifier.matchParentSize().clearAndSetSemantics { }) {
            val tall = size.height * PERSON_TALL
            drawPerson(client, Offset(size.width - tall * 0.32f, size.height * 0.95f), tall, colors)
        }
    }
}

/**
 * The building of a passed level, finished as [look] says, flat from the front: [bays] wide, on
 * [storeys] slabs, and its client by the door.
 */
@Composable
internal fun FinishedPicture(
    bays: Int,
    storeys: Int,
    look: FinishedLook,
    client: ClientLook,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    Canvas(modifier.clearAndSetSemantics { }) { drawFinishedFront(bays, storeys, look, client, colors) }
}

/** The engineer the player is: a hard hat, a vest, and a rolled plan under the arm. */
@Composable
internal fun Engineer(
    modifier: Modifier = Modifier,
    stride: () -> Float = { 0f },
) {
    val colors = gameColors()
    Canvas(modifier.clearAndSetSemantics { }) {
        drawEngineer(Offset(size.width / 2, size.height), size.height, colors, stride())
    }
}

private fun DrawScope.drawLot(colors: GameColors) {
    drawRect(colors.skyBottom)
    val ground = size.height * LOT_GROUND
    drawRect(colors.grass, Offset(0f, ground), Size(size.width, size.height - ground))
    drawRect(
        colors.ground,
        Offset(size.width * 0.08f, ground + size.height * 0.08f),
        Size(size.width * 0.84f, size.height - ground - size.height * 0.12f),
    )
    for ((fx, fy) in STONES) {
        drawCircle(colors.pebble, size.minDimension * 0.035f, Offset(size.width * fx, size.height * fy))
    }
    val line = size.minDimension * 0.02f
    for (fx in TUFTS) {
        val base = Offset(size.width * fx, ground + size.height * 0.06f)
        for (lean in listOf(-0.5f, 0f, 0.5f)) {
            drawLine(
                colors.hillNear,
                base,
                base + Offset(lean * size.height * 0.05f, -size.height * 0.08f),
                line,
                StrokeCap.Round,
            )
        }
    }
}

/** The finished front: the ground floor, the floors above, the roof, and the client by the door. */
private fun DrawScope.drawFinishedFront(
    bays: Int,
    storeys: Int,
    look: FinishedLook,
    client: ClientLook,
    colors: GameColors,
) {
    drawRect(colors.skyBottom)
    val ground = size.height * FRONT_GROUND
    drawRect(colors.grass, Offset(0f, ground), Size(size.width, size.height - ground))
    val line = (size.minDimension * 0.018f).coerceAtLeast(1f)
    val ink = colors.ink
    // The rooms on the slabs: none on the top one when it is the roof or holds the tank.
    val upper = (storeys - if (look.flatRoof || look.roofTank) 1 else 0).coerceAtLeast(0)
    val rows = 1 + upper
    val pitched = !look.flatRoof && !look.roofTank
    val roofRise = if (pitched) size.height * ROOF_RISE else size.height * 0.04f
    val tank = if (look.roofTank) size.height * 0.14f else 0f
    val room = ((ground - size.height * TOP_MARGIN - roofRise - tank) / rows).coerceAtMost(size.height * MOST_ROW)
    val wide = (size.width * FRONT_WIDTH * (0.55f + 0.15f * bays.coerceIn(1, 3))).coerceAtMost(size.width * 0.72f)
    val left = (size.width - wide) / 2 - size.width * 0.06f
    val right = left + wide
    val windows = bays.coerceIn(1, 4) + 1
    for (row in 0 until rows) {
        val bottom = ground - row * room
        val top = bottom - room
        val garden = row == 0 && look.ground == GroundFloor.GARDEN
        if (garden) {
            // The room stands over a garden on its columns: flowers between them.
            for (k in 0..bays.coerceIn(1, 4)) {
                val x = left + wide * k / bays.coerceIn(1, 4)
                drawLine(colors.given, Offset(x, top), Offset(x, bottom), line * 2.5f)
            }
            for (k in 0 until FLOWERS) {
                val x = left + wide * (k + 0.5f) / FLOWERS
                drawCircle(FLOWER_COLOURS[k % FLOWER_COLOURS.size], room * 0.08f, Offset(x, bottom - room * 0.12f))
            }
            continue
        }
        drawRect(look.palette.walls, Offset(left, top), Size(wide, room))
        drawRect(ink, Offset(left, top), Size(wide, room), style = Stroke(line))
        val use = if (row == 0) look.groundUse else look.use
        if (row == 0) {
            drawGroundFront(use, left, right, top, bottom, look, colors, line)
            // A round sign by the door that says what the ground floor is for.
            val r = signRadius(room)
            val hang = Offset(right - r * 0.2f, top + room * 0.08f + r)
            drawLine(colors.ink, Offset(right, hang.y - r), Offset(right - r * 0.2f, hang.y - r), line)
            drawUseSign(use, hang, r, colors)
        } else if (row == rows - 1 && (use != look.groundUse || look.ground == GroundFloor.GARDEN)) {
            // The top floor, when its use is not said on the ground, says so in the middle of its front.
            drawUpperWindows(use, row, rows, left, wide, top, room, windows, look, line, middleSign = true, colors)
        } else {
            drawUpperWindows(use, row, rows, left, wide, top, room, windows, look, line, middleSign = false, colors)
        }
    }
    drawFinishedRoof(look, left, right, wide, ground, rows, room, roofRise, tank, pitched, colors, line)
    // The client by the door, when the look has one.
    if (look.withClient) {
        val tall = size.height * PERSON_TALL
        drawPerson(client, Offset(right + (size.width - right) * 0.45f, ground + size.height * 0.04f), tall, colors)
    }
}

/** The windows of an upper floor, and, with [middleSign], the sign of its [use] in place of the middle one. */
private fun DrawScope.drawUpperWindows(
    use: RoomUse,
    row: Int,
    rows: Int,
    left: Float,
    wide: Float,
    top: Float,
    room: Float,
    windows: Int,
    look: FinishedLook,
    line: Float,
    middleSign: Boolean,
    colors: GameColors,
) {
    val glass = if (use == RoomUse.LOOKOUT && row == rows - 1) 0.8f else 0.42f
    val middle = windows / 2
    for (k in 0 until windows) {
        val cx = left + wide * (k + 0.5f) / windows
        if (middleSign && k == middle) {
            drawUseSign(use, Offset(cx, top + room * 0.47f), signRadius(room), colors)
            continue
        }
        val w = wide / windows * glass
        val h = room * 0.46f
        drawRect(GLASS, Offset(cx - w / 2, top + room * 0.24f), Size(w, h))
        drawRect(look.palette.trim, Offset(cx - w / 2, top + room * 0.24f), Size(w, h), style = Stroke(line))
    }
}

/** How big a use's sign is on a floor [room] high: big enough to read, and never taller than the floor. */
private fun DrawScope.signRadius(room: Float): Float =
    maxOf(room * SIGN_SIZE, size.minDimension * SIGN_LEAST).coerceAtMost(room * SIGN_MOST)

/** The roof of a finished front: pitched, or flat with its trim and, when it has one, the tank. */
private fun DrawScope.drawFinishedRoof(
    look: FinishedLook,
    left: Float,
    right: Float,
    wide: Float,
    ground: Float,
    rows: Int,
    room: Float,
    roofRise: Float,
    tank: Float,
    pitched: Boolean,
    colors: GameColors,
    line: Float,
) {
    val ink = colors.ink
    val roofBase = ground - rows * room
    if (pitched) {
        val roof = Path()
        roof.moveTo(left - wide * 0.06f, roofBase)
        roof.lineTo((left + right) / 2, roofBase - roofRise)
        roof.lineTo(right + wide * 0.06f, roofBase)
        roof.close()
        drawPath(roof, look.palette.roof)
        drawPath(roof, ink, style = Stroke(line))
    } else {
        drawRect(look.palette.trim, Offset(left - wide * 0.03f, roofBase - roofRise), Size(wide * 1.06f, roofRise))
        if (look.roofTank) {
            val r = tank * 0.5f
            val centre = Offset((left + right) / 2, roofBase - roofRise - r)
            drawCircle(TANK, r, centre)
            drawCircle(ink, r, centre, style = Stroke(line))
        }
    }
}

/**
 * The sign of what a room is for, a round board with [r] of radius at [centre]: a book, a note, a cup,
 * a dancer, a newspaper, a clock, a loaf, a bus, a leaf, a hat, a curtain, a telescope, a heart or a sack.
 */
internal fun DrawScope.drawUseSign(
    use: RoomUse,
    centre: Offset,
    r: Float,
    colors: GameColors,
) {
    val ink = colors.ink
    val line = (r * 0.12f).coerceAtLeast(1f)
    drawCircle(colors.sign, r, centre)
    drawCircle(ink, r, centre, style = Stroke(line))
    val k = r * 0.55f

    fun p(
        x: Float,
        y: Float,
    ) = centre + Offset(x * k, y * k)
    when (use) {
        RoomUse.READING -> {
            // An open book.
            drawRect(BOOK_RED, p(-1f, -0.6f), Size(k * 0.95f, k * 1.2f))
            drawRect(BOOK_BLUE, p(0.05f, -0.6f), Size(k * 0.95f, k * 1.2f))
            drawLine(ink, p(0f, -0.6f), p(0f, 0.6f), line)
        }

        RoomUse.MUSIC -> {
            // A note.
            drawCircle(ink, k * 0.32f, p(-0.3f, 0.55f))
            drawLine(ink, p(0f, 0.5f), p(0f, -0.8f), line * 1.2f)
            drawLine(ink, p(0f, -0.8f), p(0.6f, -0.4f), line * 1.2f, StrokeCap.Round)
        }

        RoomUse.CAFE -> {
            // A cup with its steam.
            drawRect(VEST_BAND, p(-0.6f, -0.1f), Size(k * 1.0f, k * 0.8f))
            drawRect(ink, p(-0.6f, -0.1f), Size(k * 1.0f, k * 0.8f), style = Stroke(line))
            drawCircle(ink, k * 0.22f, p(0.55f, 0.25f), style = Stroke(line))
            drawLine(ink, p(-0.25f, -0.35f), p(-0.15f, -0.8f), line, StrokeCap.Round)
            drawLine(ink, p(0.1f, -0.35f), p(0.2f, -0.8f), line, StrokeCap.Round)
        }

        RoomUse.DANCE -> {
            // A dancer, one arm up.
            drawCircle(ink, k * 0.2f, p(0f, -0.65f))
            drawLine(ink, p(0f, -0.45f), p(0f, 0.2f), line, StrokeCap.Round)
            drawLine(ink, p(0f, -0.25f), p(0.6f, -0.8f), line, StrokeCap.Round)
            drawLine(ink, p(0f, -0.25f), p(-0.5f, 0f), line, StrokeCap.Round)
            drawLine(ink, p(0f, 0.2f), p(-0.4f, 0.8f), line, StrokeCap.Round)
            drawLine(ink, p(0f, 0.2f), p(0.6f, 0.5f), line, StrokeCap.Round)
        }

        RoomUse.KIOSK -> {
            // A newspaper.
            drawRect(VEST_BAND, p(-0.7f, -0.7f), Size(k * 1.4f, k * 1.4f))
            drawRect(ink, p(-0.7f, -0.7f), Size(k * 1.4f, k * 1.4f), style = Stroke(line))
            for (y in listOf(-0.35f, 0f, 0.35f)) drawLine(ink, p(-0.45f, y), p(0.45f, y), line * 0.7f)
        }

        RoomUse.CLOCKS -> {
            // A clock face at ten past two.
            drawCircle(VEST_BAND, k * 0.85f, centre)
            drawCircle(ink, k * 0.85f, centre, style = Stroke(line))
            drawLine(ink, centre, p(0.35f, -0.35f), line, StrokeCap.Round)
            drawLine(ink, centre, p(0f, -0.65f), line, StrokeCap.Round)
        }

        RoomUse.BAKERY -> {
            // A loaf with its cuts.
            drawOval(BREAD, p(-0.85f, -0.45f), Size(k * 1.7f, k * 0.9f))
            drawOval(ink, p(-0.85f, -0.45f), Size(k * 1.7f, k * 0.9f), style = Stroke(line))
            for (x in listOf(-0.4f, 0f, 0.4f)) drawLine(ink, p(x - 0.1f, 0.2f), p(x + 0.15f, -0.2f), line * 0.8f)
        }

        RoomUse.GARAGE -> {
            // A bus.
            drawRect(HARD_HAT, p(-0.85f, -0.5f), Size(k * 1.7f, k * 0.9f))
            drawRect(ink, p(-0.85f, -0.5f), Size(k * 1.7f, k * 0.9f), style = Stroke(line))
            for (x in listOf(-0.6f, -0.15f, 0.3f)) drawRect(GLASS, p(x, -0.35f), Size(k * 0.35f, k * 0.3f))
            drawCircle(ink, k * 0.18f, p(-0.45f, 0.45f))
            drawCircle(ink, k * 0.18f, p(0.45f, 0.45f))
        }

        RoomUse.YOGA -> {
            // A leaf.
            drawOval(LEAVES, p(-0.4f, -0.85f), Size(k * 0.8f, k * 1.7f))
            drawLine(ink, p(0f, -0.7f), p(0f, 0.85f), line, StrokeCap.Round)
        }

        RoomUse.SHOP -> {
            // A hat.
            drawRect(BOOK_BLUE, p(-0.45f, -0.6f), Size(k * 0.9f, k * 0.8f))
            drawLine(ink, p(-0.85f, 0.25f), p(0.85f, 0.25f), line * 1.6f, StrokeCap.Round)
        }

        RoomUse.THEATRE -> {
            // A stage between its curtains.
            val left = Path()
            left.moveTo(p(-0.85f, -0.7f).x, p(-0.85f, -0.7f).y)
            left.lineTo(p(-0.1f, -0.7f).x, p(-0.1f, -0.7f).y)
            left.lineTo(p(-0.85f, 0.7f).x, p(-0.85f, 0.7f).y)
            left.close()
            val right = Path()
            right.moveTo(p(0.85f, -0.7f).x, p(0.85f, -0.7f).y)
            right.lineTo(p(0.1f, -0.7f).x, p(0.1f, -0.7f).y)
            right.lineTo(p(0.85f, 0.7f).x, p(0.85f, 0.7f).y)
            right.close()
            drawPath(left, BOOK_RED)
            drawPath(right, BOOK_RED)
            drawLine(ink, p(-0.85f, 0.7f), p(0.85f, 0.7f), line)
        }

        RoomUse.LOOKOUT -> {
            // A telescope on its legs.
            drawLine(ink, p(-0.7f, 0.2f), p(0.6f, -0.6f), line * 2.6f, StrokeCap.Round)
            drawLine(ink, p(-0.05f, -0.15f), p(-0.5f, 0.8f), line, StrokeCap.Round)
            drawLine(ink, p(-0.05f, -0.15f), p(0.4f, 0.8f), line, StrokeCap.Round)
        }

        RoomUse.HOME -> {
            // A heart.
            drawCircle(BOOK_RED, k * 0.38f, p(-0.33f, -0.25f))
            drawCircle(BOOK_RED, k * 0.38f, p(0.33f, -0.25f))
            val tip = Path()
            tip.moveTo(p(-0.7f, -0.1f).x, p(-0.7f, -0.1f).y)
            tip.lineTo(p(0.7f, -0.1f).x, p(0.7f, -0.1f).y)
            tip.lineTo(p(0f, 0.75f).x, p(0f, 0.75f).y)
            tip.close()
            drawPath(tip, BOOK_RED)
        }

        RoomUse.STORE -> {
            // A sack tied at its neck.
            drawOval(BREAD, p(-0.6f, -0.4f), Size(k * 1.2f, k * 1.2f))
            drawOval(ink, p(-0.6f, -0.4f), Size(k * 1.2f, k * 1.2f), style = Stroke(line))
            drawLine(ink, p(-0.25f, -0.55f), p(0.25f, -0.55f), line * 1.4f, StrokeCap.Round)
        }
    }
}

/** The ground floor's front by its use: a shopfront, a wide door, or a door and a window. */
private fun DrawScope.drawGroundFront(
    use: RoomUse,
    left: Float,
    right: Float,
    top: Float,
    bottom: Float,
    look: FinishedLook,
    colors: GameColors,
    line: Float,
) {
    val wide = right - left
    val room = bottom - top
    when (use) {
        RoomUse.SHOP, RoomUse.BAKERY, RoomUse.KIOSK, RoomUse.CAFE, RoomUse.CLOCKS -> {
            // A shop window under an awning of stripes.
            drawRect(GLASS, Offset(left + wide * 0.08f, top + room * 0.38f), Size(wide * 0.84f, room * 0.62f))
            val stripes = AWNING_STRIPES
            for (k in 0 until stripes) {
                drawRect(
                    if (k % 2 == 0) look.palette.roof else look.palette.walls,
                    Offset(left + wide * k / stripes, top + room * 0.12f),
                    Size(wide / stripes, room * 0.2f),
                )
            }
            drawRect(colors.ink, Offset(left, top + room * 0.12f), Size(wide, room * 0.2f), style = Stroke(line))
        }

        RoomUse.GARAGE, RoomUse.STORE -> {
            drawRect(
                look.palette.trim,
                Offset(left + wide * 0.18f, top + room * 0.22f),
                Size(wide * 0.64f, room * 0.78f),
            )
            for (k in 1..3) {
                val y = top + room * (0.22f + 0.19f * k)
                drawLine(colors.ink, Offset(left + wide * 0.18f, y), Offset(left + wide * 0.82f, y), line)
            }
        }

        else -> {
            drawRect(look.palette.trim, Offset(left + wide * 0.42f, top + room * 0.3f), Size(wide * 0.16f, room * 0.7f))
            drawRect(GLASS, Offset(left + wide * 0.1f, top + room * 0.26f), Size(wide * 0.22f, room * 0.4f))
            drawRect(GLASS, Offset(left + wide * 0.68f, top + room * 0.26f), Size(wide * 0.22f, room * 0.4f))
        }
    }
}

/**
 * A person standing with their feet at [feet], [tall] high, as [look] draws them: legs, a shirt, arms
 * and a head with its hair and hat. [stride] from -1 to 1 swings the legs and arms while walking.
 */
internal fun DrawScope.drawPerson(
    look: ClientLook,
    feet: Offset,
    tall: Float,
    colors: GameColors,
    stride: Float = 0f,
) {
    val ink = colors.ink
    val line = (tall * 0.035f).coerceAtLeast(1f)
    val hip = feet - Offset(0f, tall * 0.42f)
    val swing = tall * 0.1f * stride
    drawLine(
        TROUSERS,
        hip + Offset(-tall * 0.05f, 0f),
        feet + Offset(-tall * 0.07f + swing, 0f),
        tall * 0.09f,
        StrokeCap.Round,
    )
    drawLine(
        TROUSERS,
        hip + Offset(tall * 0.05f, 0f),
        feet + Offset(tall * 0.07f - swing, 0f),
        tall * 0.09f,
        StrokeCap.Round,
    )
    val shoulders = hip - Offset(0f, tall * 0.3f)
    drawLine(
        look.shirt,
        shoulders + Offset(-tall * 0.1f, 0f),
        hip + Offset(-tall * 0.13f - swing * 0.6f, -tall * 0.04f),
        tall * 0.07f,
        StrokeCap.Round,
    )
    drawLine(
        look.shirt,
        shoulders + Offset(tall * 0.1f, 0f),
        hip + Offset(tall * 0.13f + swing * 0.6f, -tall * 0.04f),
        tall * 0.07f,
        StrokeCap.Round,
    )
    val body = Size(tall * 0.24f, tall * 0.34f)
    val corner = CornerRadius(tall * 0.08f)
    drawRoundRect(look.shirt, shoulders - Offset(body.width / 2, tall * 0.02f), body, corner)
    drawRoundRect(ink, shoulders - Offset(body.width / 2, tall * 0.02f), body, corner, style = Stroke(line))
    val r = tall * 0.12f
    val head = shoulders - Offset(0f, r * 1.1f)
    if (look.hairStyle == 2) drawCircle(look.hair, r * 1.12f, head + Offset(0f, r * 0.3f))
    drawCircle(look.skin, r, head)
    drawCircle(ink, r, head, style = Stroke(line))
    if (look.hairStyle != 3) drawArc(look.hair, 180f, 180f, true, head - Offset(r, r), Size(r * 2, r * 1.15f))
    if (look.hairStyle == 1) drawCircle(look.hair, r * 0.4f, head - Offset(0f, r * 1.05f))
    when (look.hat) {
        1 -> {
            drawArc(look.shirt, 180f, 180f, true, head - Offset(r, r * 1.1f), Size(r * 2, r * 1.2f))
        }

        2 -> {
            drawLine(
                ink,
                head + Offset(-r * 1.4f, -r * 0.6f),
                head + Offset(r * 1.4f, -r * 0.6f),
                line * 1.6f,
                StrokeCap.Round,
            )
            drawRect(look.hair, head + Offset(-r * 0.7f, -r * 1.3f), Size(r * 1.4f, r * 0.72f))
        }

        else -> {
            Unit
        }
    }
    drawCircle(ink, r * 0.12f, head + Offset(-r * 0.36f, 0f))
    drawCircle(ink, r * 0.12f, head + Offset(r * 0.36f, 0f))
}

/** The engineer: a person in a yellow hard hat and an orange vest, a rolled plan under one arm. */
internal fun DrawScope.drawEngineer(
    feet: Offset,
    tall: Float,
    colors: GameColors,
    stride: Float = 0f,
) {
    drawPerson(ENGINEER, feet, tall, colors, stride)
    val ink = colors.ink
    val line = (tall * 0.035f).coerceAtLeast(1f)
    val shoulders = feet - Offset(0f, tall * 0.72f)
    // The vest over the shirt, with its light band.
    val vest = Size(tall * 0.2f, tall * 0.28f)
    drawRect(VEST, shoulders - Offset(vest.width / 2, 0f), vest)
    drawRect(VEST_BAND, shoulders + Offset(-vest.width / 2, vest.height * 0.55f), Size(vest.width, vest.height * 0.12f))
    // The hard hat: a dome and its brim.
    val r = tall * 0.12f
    val head = shoulders - Offset(0f, r * 1.1f)
    drawArc(HARD_HAT, 180f, 180f, true, head - Offset(r * 1.05f, r * 1.25f), Size(r * 2.1f, r * 1.5f))
    drawArc(ink, 180f, 180f, true, head - Offset(r * 1.05f, r * 1.25f), Size(r * 2.1f, r * 1.5f), style = Stroke(line))
    drawLine(
        ink,
        head + Offset(-r * 1.35f, -r * 0.5f),
        head + Offset(r * 1.35f, -r * 0.5f),
        line * 1.8f,
        StrokeCap.Round,
    )
    // The plan, rolled, under the arm.
    val plan = shoulders + Offset(tall * 0.14f, tall * 0.12f)
    drawLine(
        PLAN,
        plan - Offset(tall * 0.02f, tall * 0.1f),
        plan + Offset(tall * 0.06f, tall * 0.1f),
        tall * 0.07f,
        StrokeCap.Round,
    )
}

private const val LOT_GROUND = 0.35f
private const val FRONT_GROUND = 0.86f
private const val ROOF_RISE = 0.2f
private const val TOP_MARGIN = 0.06f
private const val MOST_ROW = 0.24f
private const val FRONT_WIDTH = 0.6f
private const val PERSON_TALL = 0.5f
private const val FLOWERS = 5
private const val AWNING_STRIPES = 6
private val STONES = listOf(0.2f to 0.62f, 0.46f to 0.8f, 0.7f to 0.58f, 0.84f to 0.86f, 0.32f to 0.9f)
private val TUFTS = listOf(0.12f, 0.38f, 0.63f, 0.9f)
private val GLASS = Color(0xFFBFE3F2)
private val BOOK_RED = Color(0xFFC8553D)
private val BOOK_BLUE = Color(0xFF3F6FA8)
private val BREAD = Color(0xFFD9A35B)
private const val SIGN_SIZE = 0.3f
private const val SIGN_LEAST = 0.085f
private const val SIGN_MOST = 0.46f
private val TANK = Color(0xFF8FA7B8)
private val TROUSERS = Color(0xFF3A4A66)
private val HARD_HAT = Color(0xFFF4C430)
private val VEST = Color(0xFFF08A3C)
private val VEST_BAND = Color(0xFFF2F2E8)
private val PLAN = Color(0xFF7FB3E0)
private val FLOWER_COLOURS = listOf(Color(0xFFE86A7A), Color(0xFFF4C430), Color(0xFFB07AD8))

/** The engineer's own look: no level's client, the same in every run. */
private val ENGINEER =
    ClientLook(
        skin = Color(0xFFD9A57C),
        hair = Color(0xFF2B2F3A),
        shirt = Color(0xFF5E7FA6),
        hairStyle = 0,
        hat = 0,
    )

/**
 * Where the engineer was left on the map: the plot they stood at, and the plot that was the one reached
 * then. When the plot reached has moved on since, a level was passed, and they walk on to it.
 */
data class TownWalker(
    val at: String,
    val reached: String?,
)

/**
 * The point [t] of the way along the line through [points], from the first to the last, by length: a
 * walk at an even pace past every point between.
 */
internal fun walkPoint(
    points: List<Offset>,
    t: Float,
): Offset {
    if (points.isEmpty()) return Offset.Zero
    if (points.size == 1) return points.first()
    val lengths = points.zipWithNext { a, b -> (b - a).getDistance() }
    val total = lengths.sum()
    if (total <= 0f) return points.first()
    var left = total * t.coerceIn(0f, 1f)
    for ((index, length) in lengths.withIndex()) {
        if (left <= length || index == lengths.lastIndex) {
            val k = if (length > 0f) (left / length).coerceIn(0f, 1f) else 1f
            return points[index] + (points[index + 1] - points[index]) * k
        }
        left -= length
    }
    return points.last()
}

/**
 * The value [t] of the way along the line through [points], by length, where each point has its own of
 * [values]: in between two points, as far from the one value to the other as the walk is from the one
 * point to the other.
 */
internal fun walkValue(
    points: List<Offset>,
    values: List<Float>,
    t: Float,
): Float {
    if (values.isEmpty()) return 0f
    if (points.size < 2) return values.first()
    val lengths = points.zipWithNext { a, b -> (b - a).getDistance() }
    val total = lengths.sum()
    if (total <= 0f) return values.first()
    var left = total * t.coerceIn(0f, 1f)
    for ((index, length) in lengths.withIndex()) {
        if (left <= length || index == lengths.lastIndex) {
            val k = if (length > 0f) (left / length).coerceIn(0f, 1f) else 1f
            return values[index] + (values[index + 1] - values[index]) * k
        }
        left -= length
    }
    return values.last()
}

/**
 * The side street of the town, in dp or pixels: it leaves the main road [at] so far along it, and runs
 * across it to [end]. The player's own neighbourhood lies beyond [edge] across the main road, from the
 * start of the main road to [far] along it. Each of [places] stands so far along the main road and so far
 * across it.
 */
internal class TownSideStreet(
    val at: Dp,
    val end: Dp,
    val edge: Dp,
    val far: Dp,
    val places: List<Pair<Dp, Dp>>,
) {
    /** The same street in pixels, as [density] draws it. */
    fun toPx(density: Density): TownSideStreetPx =
        with(density) {
            TownSideStreetPx(
                at.toPx(),
                end.toPx(),
                edge.toPx(),
                far.toPx(),
                places.map { (a, c) ->
                    a.toPx() to c.toPx()
                },
            )
        }
}

/** A [TownSideStreet] in pixels. */
internal class TownSideStreetPx(
    val at: Float,
    val end: Float,
    val edge: Float,
    val far: Float,
    val places: List<Pair<Float, Float>>,
)

/** How many times the town has been drawn in this run: for tests that check a hop or a walk does not redraw it. */
internal var townDrawn = 0
    private set

/**
 * The town the map's road runs through, drawn under its plots. [lying] for a street that runs to the
 * right, else a road that climbs. [road] is where the middle of the road is across the screen. For each
 * place along it: [along], how far along the screen it stands; [side], how far across; [hood], which
 * neighbourhood it is in, one for each chapter; [drive], whether a driveway runs from it to the road.
 * The main road's own part of the town is [band] across; with a [street], the side street leaves it at a
 * right angle to the player's own neighbourhood beyond.
 */
internal fun DrawScope.drawTown(
    lying: Boolean,
    colors: GameColors,
    road: Float,
    along: List<Float>,
    side: List<Float>,
    hood: List<Int>,
    drive: List<Boolean>,
    step: Float,
    band: Float = if (lying) size.height else size.width,
    street: TownSideStreetPx? = null,
) {
    townDrawn++
    val length = if (lying) size.width else size.height
    val width = if (lying) size.height else size.width

    /** A point [a] along the road and [c] across it, on the screen. */
    fun at(
        a: Float,
        c: Float,
    ) = if (lying) Offset(a, c) else Offset(c, a)

    fun rect(
        a0: Float,
        c0: Float,
        a1: Float,
        c1: Float,
        colour: Color,
    ) {
        val p = at(minOf(a0, a1), minOf(c0, c1))
        val q = at(maxOf(a0, a1), maxOf(c0, c1))
        drawRect(colour, p, Size(q.x - p.x, q.y - p.y))
    }
    // Where each neighbourhood runs along the road: from halfway before its first place to halfway past its last.
    val spans = mutableListOf<Triple<Float, Float, Int>>()
    var start = 0
    for (index in 1..along.size) {
        if (index == along.size || hood[index] != hood[start]) {
            val from = if (start == 0) (if (lying) 0f else length) else (along[start - 1] + along[start]) / 2
            val to = if (index == along.size) (if (lying) length else 0f) else (along[index - 1] + along[index]) / 2
            spans += Triple(from, to, hood[start])
            start = index
        }
    }
    val horizon = if (lying) band * STREET_SKY else 0f
    if (lying) {
        drawRect(
            Brush.verticalGradient(listOf(colors.skyTop, colors.skyBottom), endY = horizon),
        )
    }
    val roadStart = if (lying) 0f else length
    if (lying) {
        // Hills far behind the houses.
        val hills = Path()
        hills.moveTo(0f, horizon)
        val hillSteps = (size.width / (step / 4)).toInt().coerceAtLeast(2)
        for (s in 0..hillSteps) {
            val wave = (kotlin.math.sin(s * 0.9f) + 1) / 2
            hills.lineTo(size.width * s / hillSteps, horizon - band * 0.06f * (0.4f + wave) - step * 0.22f)
        }
        hills.lineTo(size.width, horizon)
        hills.close()
        drawPath(hills, colors.hillNear.copy(alpha = 0.55f))
        drawRect(colors.grass, Offset(0f, horizon), Size(size.width, band * 0.012f))
    }
    for ((from, to, k) in spans) rect(from, horizon, to, width, neighbourhood(k, colors))
    // Where one neighbourhood gives way to the next, the ground blends from one to the other.
    for ((before, after) in spans.zipWithNext()) {
        val edge = before.second
        val reach = step * HOOD_FADE
        val a = neighbourhood(before.third, colors)
        val b = neighbourhood(after.third, colors)
        // Along the screen the road may run either way: the colours go from the earlier to the later.
        val (p0, p1) = if (lying) (edge - reach) to (edge + reach) else (edge + reach) to (edge - reach)
        val brush =
            if (lying) {
                Brush.horizontalGradient(listOf(a, b), startX = p0, endX = p1)
            } else {
                Brush.verticalGradient(listOf(a, b), startY = p0, endY = p1)
            }
        val topLeft = at(minOf(p0, p1), horizon)
        val far = at(maxOf(p0, p1), width)
        drawRect(brush, topLeft, Size(far.x - topLeft.x, far.y - topLeft.y))
    }
    val half = step * ROAD_HALF
    val kerb = step * KERB
    if (street != null) {
        // The player's own neighbourhood, past a hedge: the ground of the first, around the side street.
        rect(roadStart, street.edge, street.far, width, neighbourhood(0, colors))
        drawHedge(street, roadStart, half + kerb, width, step, ::at)
    }
    for ((from, to, k) in spans) {
        // The neighbourhood's houses: in a row on the skyline of a street, or along the edges of a climb.
        val houses = ((kotlin.math.abs(to - from)) / (step * HOUSE_EVERY)).toInt().coerceAtLeast(1)
        for (h in 0 until houses) {
            val a = from + (to - from) * (h + 0.5f) / houses
            val roofColour = HOUSE_ROOFS[(k + h) % HOUSE_ROOFS.size]
            val wallColour = HOUSE_WALLS[(k * 2 + h) % HOUSE_WALLS.size]
            if (lying) {
                drawHouse(
                    Offset(a, horizon),
                    step * 0.28f,
                    step * (0.2f + 0.06f * (h % 3)),
                    wallColour,
                    roofColour,
                    colors,
                )
            } else {
                val edge = if (h % 2 == 0) band * 0.07f else band * 0.93f
                // None on the side street's side where it runs, nor in the way of its places.
                if (street != null && h % 2 == 1 && a > street.far - step * 0.4f) continue
                drawHouse(Offset(edge, a + step * 0.12f), step * 0.2f, step * 0.18f, wallColour, roofColour, colors)
            }
        }
    }
    // A driveway from the road to every plot.
    for (index in along.indices) {
        if (!drive[index]) continue
        rect(along[index] - step * DRIVE_HALF, road, along[index] + step * DRIVE_HALF, side[index], colors.pebble)
    }
    if (street != null) {
        // And from the side street to each of its places.
        for ((a, c) in street.places) {
            rect(street.at, c - step * DRIVE_HALF, a, c + step * DRIVE_HALF, colors.pebble)
        }
        // Its pavements, under the main road's where they meet.
        rect(street.at - half - kerb, road, street.at + half + kerb, street.end, KERB_STONE)
        drawCircle(KERB_STONE, half * TURNING + kerb, at(street.at, street.end))
    }
    // The pavements, the road, and the dashes down its middle.
    rect(0f, road - half - kerb, length, road + half + kerb, KERB_STONE)
    if (street != null) {
        // The side street, which ends in a circle to turn round in, and the dashes down its middle.
        rect(street.at - half, road, street.at + half, street.end, ASPHALT)
        drawCircle(ASPHALT, half * TURNING, at(street.at, street.end))
        var dash = road + half + kerb + step * 0.06f
        while (dash < street.end - step * 0.12f) {
            rect(street.at - step * 0.012f, dash, street.at + step * 0.012f, dash + step * 0.12f, ROAD_DASH)
            dash += step * 0.24f
        }
    }
    rect(0f, road - half, length, road + half, ASPHALT)
    var dash = 0f
    while (dash < length) {
        // No dashes across the crossroads.
        val crossing = street != null && kotlin.math.abs(dash + step * 0.06f - street.at) < half + step * 0.08f
        if (!crossing) rect(dash, road - step * 0.012f, dash + step * 0.12f, road + step * 0.012f, ROAD_DASH)
        dash += step * 0.24f
    }
    if (street != null) {
        // Trees on the other side of the side street, across from its places.
        for ((a, c) in street.places) {
            val away = if (a > street.at) -1f else 1f
            drawTree(at(street.at + away * (half + step * 0.16f), c), step * 0.07f, colors)
        }
    }
    // Trees along both sides, between the places.
    for (index in 0 until along.size - 1) {
        val a = (along[index] + along[index + 1]) / 2
        for (s in listOf(-1f, 1f)) {
            drawTree(at(a, road + s * (half + step * 0.16f)), step * 0.07f, colors)
        }
    }
}

/** A tree of the town standing at [trunk], its crown [r] round. */
private fun DrawScope.drawTree(
    trunk: Offset,
    r: Float,
    colors: GameColors,
) {
    drawLine(TRUNK, trunk, trunk - Offset(0f, r * 1.4f), r * 0.35f)
    drawCircle(lerp(LEAVES, colors.ground, HOOD_BLEND), r, trunk - Offset(0f, r * 1.8f))
    drawCircle(colors.ink.copy(alpha = 0.5f), r, trunk - Offset(0f, r * 1.8f), style = Stroke(r * 0.12f))
}

/**
 * The hedge round the player's own neighbourhood: along its [street]'s edge from the [start] of the main
 * road to the far side, open where the side street, [gap] to either side of its middle, goes through, and
 * down the far side to the [width] of the town. [at] puts a point along and across the main road on the screen.
 */
private fun DrawScope.drawHedge(
    street: TownSideStreetPx,
    start: Float,
    gap: Float,
    width: Float,
    step: Float,
    at: (Float, Float) -> Offset,
) {
    val r = step * HEDGE
    val leaves = lerp(HEDGE_LEAVES, LEAVES, 0.3f)
    val bushes = mutableListOf<Offset>()

    fun row(
        from: Offset,
        to: Offset,
    ) {
        val count = ((to - from).getDistance() / (r * 1.6f)).toInt()
        for (k in 0..count) bushes += from + (to - from) * (if (count == 0) 0f else k.toFloat() / count)
    }
    val toFar = if (street.far > street.at) 1f else -1f
    row(at(start, street.edge), at(street.at - toFar * gap, street.edge))
    row(at(street.at + toFar * gap, street.edge), at(street.far, street.edge))
    row(at(street.far, street.edge), at(street.far, width))
    for (bush in bushes) drawCircle(leaves, r, bush)
    for (bush in bushes) drawCircle(HEDGE_LEAVES, r, bush, style = Stroke(r * 0.18f))
}

/** A little house of the town: its front [wide] across and [tall] high, standing on [base]. */
private fun DrawScope.drawHouse(
    base: Offset,
    wide: Float,
    tall: Float,
    walls: Color,
    roof: Color,
    colors: GameColors,
) {
    val line = (wide * 0.03f).coerceAtLeast(1f)
    drawRect(walls, Offset(base.x - wide / 2, base.y - tall), Size(wide, tall))
    drawRect(colors.ink, Offset(base.x - wide / 2, base.y - tall), Size(wide, tall), style = Stroke(line))
    val top = Path()
    top.moveTo(base.x - wide * 0.6f, base.y - tall)
    top.lineTo(base.x, base.y - tall - wide * 0.4f)
    top.lineTo(base.x + wide * 0.6f, base.y - tall)
    top.close()
    drawPath(top, roof)
    drawPath(top, colors.ink, style = Stroke(line))
    drawRect(GLASS, Offset(base.x - wide * 0.3f, base.y - tall * 0.75f), Size(wide * 0.22f, tall * 0.3f))
    drawRect(GLASS, Offset(base.x + wide * 0.08f, base.y - tall * 0.75f), Size(wide * 0.22f, tall * 0.3f))
}

/** The ground of neighbourhood [k]: each chapter of the story its own, a little dimmed at dusk with the rest. */
internal fun neighbourhood(
    k: Int,
    colors: GameColors,
): Color =
    androidx.compose.ui.graphics
        .lerp(NEIGHBOURHOODS[k.mod(NEIGHBOURHOODS.size)], colors.ground, HOOD_BLEND)

private const val STREET_SKY = 0.22f
private const val HOUSE_EVERY = 0.75f

/** Half the width of a road, and the width of its pavement, in steps between plots. */
internal const val ROAD_HALF = 0.1f
internal const val KERB = 0.035f
private const val TURNING = 1.8f
private const val HEDGE = 0.04f
private val HEDGE_LEAVES = Color(0xFF4F8A45)
private const val DRIVE_HALF = 0.07f
private const val HOOD_BLEND = 0.18f
private const val HOOD_FADE = 0.35f
private val ASPHALT = Color(0xFF6E737C)
private val KERB_STONE = Color(0xFFD9D3C5)
private val ROAD_DASH = Color(0xFFF2EFE6)
private val TRUNK = Color(0xFF7A5236)
private val LEAVES = Color(0xFF6FAF5B)
private val NEIGHBOURHOODS =
    listOf(
        Color(0xFFB9D88F),
        Color(0xFFE6CF98),
        Color(0xFFDDB197),
        Color(0xFFBCCBDC),
        Color(0xFFCDBFDD),
    )
private val HOUSE_WALLS =
    listOf(Color(0xFFF1E2C4), Color(0xFFE2A27E), Color(0xFFC9D8B6), Color(0xFFC4DCEB), Color(0xFFF0C9C4))
private val HOUSE_ROOFS = listOf(Color(0xFFB8573A), Color(0xFF6E5A48), Color(0xFF5F6F80), Color(0xFF9A5049))
