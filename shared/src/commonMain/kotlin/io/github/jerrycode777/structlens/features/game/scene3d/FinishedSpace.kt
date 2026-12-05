package io.github.jerrycode777.structlens.features.game.scene3d

import androidx.compose.ui.graphics.Color
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.PlanBay
import io.github.jerrycode777.structlens.features.building.scene3d.P2
import io.github.jerrycode777.structlens.features.game.ClientLook
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * A building that passed, finished: the rooms its client asked for on its floors, walled, windowed and
 * dressed for their use, a door or a garden on the ground, a roof over the top, and the client in their
 * room. Made from the level's grid and the slabs the player laid; the frame stays as it was built, and
 * is still seen. Decoration only, drawn after the test.
 */

/**
 * What finishes a building: every solid with the [Finish.order] it appears in (the ground first, then
 * floor by floor, the roof, and the client last); what the camera frames when it looks into the
 * client's room; and the middle of that room.
 */
internal class FinishedSpace(
    val pieces: List<Finish>,
    val clientRoom: P3?,
    val roomFocus: List<P3>,
    val top: Float,
) {
    /** How many steps it appears in. */
    val steps: Int get() = (pieces.maxOfOrNull { it.order } ?: -1) + 1
}

/** One solid of a finished building, and the step it appears at. */
internal data class Finish(
    val order: Int,
    val solid: GameSolid,
)

/** A room of a finished building: a bay of the plan on a floor, from [floor] up to [ceiling]. */
private data class Room(
    val bay: PlanBay,
    /** The level of the slab it stands on; 0 for the ground. */
    val level: Int,
    val use: RoomUse,
    val floor: Float,
    val ceiling: Float,
    val roofed: Boolean,
) {
    val onGround: Boolean get() = level == 0
}

/** The most rooms a finished building has with every room furnished: as many as the largest level of the campaign. */
internal const val FURNISHED_ROOMS = 12

/**
 * The finished space of [build] in [level], as [look] says, with its client looking as [client] does.
 * The rooms stand on the slabs that carry the floor's weight; with no such slab there is nothing to
 * finish, and the result is empty.
 */
internal fun finishedSpace(
    level: BuildingLevel,
    build: BuildingBuild,
    look: FinishedLook,
    client: ClientLook,
): FinishedSpace {
    val grid = level.grid
    val parts = level.given + build.parts
    val slabs = parts.filterIsInstance<BuildingPart.Slab>()
    val loads = level.loads.filter { it.dead > 0.0 }
    val carried =
        slabs.filter { slab -> loads.any { it.level == slab.level && (it.bays == null || slab.bay in it.bays) } }
    if (carried.isEmpty()) return FinishedSpace(emptyList(), null, emptyList(), 0f)
    val walls = parts.filterIsInstance<BuildingPart.Wall>()
    val top = grid.levels

    fun height(k: Int) = grid.heightOf(k).toFloat()

    // The rooms on the floors: one on every carrying slab, but none on the roof that holds the tank.
    val rooms = mutableListOf<Room>()
    for (slab in carried.sortedWith(compareBy({ it.level }, { it.bay.j }, { it.bay.i }))) {
        if ((look.roofTank || look.flatRoof) && slab.level == top) continue
        val floor = height(slab.level) + SLAB_TOP
        val roofed = slab.level == top
        val ceiling = if (roofed) floor + ROOM_TALL else height(slab.level + 1) - BEAM_DROP
        val beside = rooms.any { it.level == slab.level }
        val use = if (beside && look.besideUse != null) look.besideUse else look.use
        rooms += Room(slab.bay, slab.level, use, floor, ceiling, roofed)
    }
    // The ground under the first floor: a room of its own, or a garden.
    val under = carried.filter { it.level == 1 }.map { it.bay }.distinct()
    val groundRooms =
        if (look.ground == GroundFloor.ROOM && top >= 1) {
            under.mapIndexed { index, bay ->
                // On a building of one storey, the room beside the first is for its own use.
                val use = if (index > 0 && look.flatRoof && look.besideUse != null) look.besideUse else look.groundUse
                Room(bay, 0, use, 0f, height(1) - BEAM_DROP, roofed = false)
            }
        } else {
            emptyList()
        }
    val all = groundRooms + rooms
    val clientRoom =
        when (look.clientIn) {
            ClientPlace.GROUND -> groundRooms.firstOrNull() ?: rooms.firstOrNull()
            ClientPlace.FIRST_FLOOR -> rooms.firstOrNull() ?: groundRooms.firstOrNull()
            ClientPlace.TOP_FLOOR -> rooms.lastOrNull() ?: groundRooms.firstOrNull()
        }
    val pieces = mutableListOf<Finish>()
    if (look.ground == GroundFloor.GARDEN) {
        for (bay in under.ifEmpty { slabs.map { it.bay }.distinct() }) {
            garden(
                grid.xs[bay.i].toFloat(),
                grid.xs[bay.i + 1].toFloat(),
                -grid.ys[bay.j].toFloat(),
                -grid.ys[bay.j + 1].toFloat(),
            ).forEach { pieces += Finish(0, it) }
        }
    }
    for (room in all) {
        val order = room.level
        val centre = centreOf(room, grid.xs, grid.ys)
        val cut = if (room == clientRoom) centre else null
        // The walls on its outer sides: none where a room stands beside it on the same floor, or where the
        // level keeps the bay open, or where the player built a wall.
        val sides =
            listOf(
                Side(FrameLine(Axis.X, room.bay.j), room.bay.i, front = true),
                Side(FrameLine(Axis.X, room.bay.j + 1), room.bay.i, front = false),
                Side(FrameLine(Axis.Y, room.bay.i), room.bay.j, front = false),
                Side(FrameLine(Axis.Y, room.bay.i + 1), room.bay.j, front = false),
            )
        for (side in sides) {
            val storey = room.level
            val beyond = side.line.beyond(room.bay)
            val across = all.any { it.level == room.level && it.bay == beyond }
            if (across) continue
            if (level.keepOpen.any { it.line == side.line && it.bay == side.bay && it.storey == storey }) continue
            if (walls.any { it.line == side.line && it.bay == side.bay && it.storey == storey }) continue
            val (a, b) = sideEnds(side, grid.xs, grid.ys)
            val inset = if (room.roofed) -WALL_THICK / 2 else COLUMN_CLEAR
            val door =
                when {
                    !room.onGround || !side.front || side.line.index != 0 -> null
                    room.use == RoomUse.GARAGE || room.use == RoomUse.STORE -> Opening.GARAGE
                    room.use in SHOPFRONTS -> Opening.SHOPFRONT
                    room.bay.i == (grid.xs.size - 2) / 2 -> Opening.DOOR
                    else -> null
                }
            wall(a, b, inset, room.floor, room.ceiling, look.palette, door, cut).forEach { pieces += Finish(order, it) }
        }
        if (room.roofed) {
            pieces += Finish(top + 1, roof(room, grid.xs, grid.ys, look.palette, cut))
        }
        // In a building of more rooms than any level of the campaign has, only the room the camera looks into
        // is furnished: the others are plaster and glass, which keeps a large building quick to turn.
        if (all.size <= FURNISHED_ROOMS || room == clientRoom) {
            val furnished =
                furnish(
                    room,
                    grid.xs,
                    grid.ys,
                    look,
                    seatedHere = look.seated && room == clientRoom,
                    near =
                        room == clientRoom,
                )
            furnished.forEach { pieces += Finish(order, it) }
        }
    }
    if (look.roofTank) {
        carried.firstOrNull { it.level == top }?.let { slab ->
            val bay = slab.bay
            val x = (grid.xs[bay.i] + grid.xs[bay.i + 1]) / 2f
            val z = -(grid.ys[bay.j] + grid.ys[bay.j + 1]) / 2f
            val r = min(grid.xs[bay.i + 1] - grid.xs[bay.i], grid.ys[bay.j + 1] - grid.ys[bay.j]) * 0.3f
            val y = height(top) + SLAB_TOP
            pieces += Finish(top + 1, octagon(SolidKind.FINISH, x, z, y, y + r * 2.2f, r, TANK))
            pieces += Finish(top + 1, octagon(SolidKind.FINISH, x, z, y + r * 2.2f, y + r * 2.4f, r * 0.6f, TANK_LID))
        }
    }
    // The client, last, in their room.
    var focus = emptyList<P3>()
    var middle: P3? = null
    if (clientRoom != null) {
        val spot = clientSpot(clientRoom, grid.xs, grid.ys, look.seated)
        if (look.withClient) {
            figure(client, spot.x, spot.z, clientRoom.floor, look.seated && chairOf(clientRoom.use))
                .forEach { pieces += Finish(top + 2, it) }
        }
        middle = centreOf(clientRoom, grid.xs, grid.ys)
        val x0 = grid.xs[clientRoom.bay.i].toFloat()
        val x1 = grid.xs[clientRoom.bay.i + 1].toFloat()
        val z0 = -grid.ys[clientRoom.bay.j].toFloat()
        val z1 = -grid.ys[clientRoom.bay.j + 1].toFloat()
        // The camera comes in to see the client; with nobody there it keeps the whole building in frame.
        if (look.withClient) {
            focus =
                listOf(clientRoom.floor - FOCUS_BELOW, clientRoom.ceiling + FOCUS_ABOVE).flatMap { y ->
                    listOf(P3(x0, y, z0), P3(x1, y, z0), P3(x1, y, z1), P3(x0, y, z1))
                }
        }
    }
    val highest = all.maxOfOrNull { it.ceiling + if (it.roofed) ROOF_THICK else 0f } ?: 0f
    return FinishedSpace(pieces, middle, focus, highest)
}

/** One outer side of a room: the [line] it stands on, its [bay] along that line, and whether it is the street front. */
private data class Side(
    val line: FrameLine,
    val bay: Int,
    val front: Boolean,
)

/** The bay on the other side of this line from [bay], one of whose four sides it is. */
private fun FrameLine.beyond(bay: PlanBay): PlanBay =
    if (axis == Axis.X) {
        PlanBay(bay.i, if (index == bay.j) bay.j - 1 else bay.j + 1)
    } else {
        PlanBay(if (index == bay.i) bay.i - 1 else bay.i + 1, bay.j)
    }

private fun sideEnds(
    side: Side,
    xs: List<Int>,
    ys: List<Int>,
): Pair<P2, P2> =
    if (side.line.axis == Axis.X) {
        val z = -ys[side.line.index].toFloat()
        P2(xs[side.bay].toFloat(), z) to P2(xs[side.bay + 1].toFloat(), z)
    } else {
        val x = xs[side.line.index].toFloat()
        P2(x, -ys[side.bay].toFloat()) to P2(x, -ys[side.bay + 1].toFloat())
    }

private fun centreOf(
    room: Room,
    xs: List<Int>,
    ys: List<Int>,
) = P3(
    (xs[room.bay.i] + xs[room.bay.i + 1]) / 2f,
    (room.floor + room.ceiling) / 2,
    -(ys[room.bay.j] + ys[room.bay.j + 1]) / 2f,
)

/** What a wall leaves open, on the ground's street front. */
private enum class Opening { DOOR, GARAGE, SHOPFRONT }

/**
 * A wall from [a] to [b], [inset] in from each end, from [floor] to [ceiling]: plaster below a window
 * that runs from its sill to the top, or, on the street front of the ground, with a door, a garage door
 * or a shop's window in it.
 */
private fun wall(
    a: P2,
    b: P2,
    inset: Float,
    floor: Float,
    ceiling: Float,
    palette: Palette,
    opening: Opening?,
    cut: P3?,
): List<GameSolid> {
    val length = distance(a, b)
    if (length <= inset * 2 + MIN_WALL) return emptyList()
    val ux = (b.x - a.x) / length
    val uz = (b.z - a.z) / length

    fun at(along: Float) = P2(a.x + ux * along, a.z + uz * along)

    fun panel(
        from: Float,
        to: Float,
        y0: Float,
        y1: Float,
        kind: SolidKind = SolidKind.ENCLOSURE,
        tint: Color? = palette.walls,
        thick: Float = WALL_THICK,
    ): GameSolid {
        val p = at(from)
        val q = at(to)
        return GameSolid.Panel(
            null,
            kind,
            listOf(P3(p.x, y0, p.z), P3(q.x, y0, q.z), P3(q.x, y1, q.z), P3(p.x, y1, p.z)),
            thick,
            tint = tint,
            room = cut,
        )
    }
    val start = inset
    val end = length - inset
    val tall = ceiling - floor
    return when (opening) {
        null -> {
            if (end - start < WINDOW_LEAST) {
                listOf(panel(start, end, floor, ceiling))
            } else if (cut == null) {
                // Away from the client's room: plaster to the sill and glass above it, which reads as a window
                // from afar in a third of the faces.
                val sill = floor + min(SILL, tall * 0.35f)
                listOf(
                    panel(start, end, floor, sill),
                    panel(start, end, sill, ceiling, SolidKind.GLASS, null, GLASS_THICK),
                )
            } else {
                val sill = floor + min(SILL, tall * 0.35f)
                val lintel = ceiling - min(LINTEL, tall * 0.15f)
                // In the client's room, where the camera comes close: a window with its piers, lintel and ledge.
                listOf(
                    panel(start, end, floor, sill),
                    panel(start, end, lintel, ceiling),
                    panel(start, start + PIER, sill, lintel),
                    panel(end - PIER, end, sill, lintel),
                    panel(start + PIER, end - PIER, sill, lintel, SolidKind.GLASS, null, GLASS_THICK),
                    panel(
                        start + PIER,
                        end - PIER,
                        sill - LEDGE,
                        sill,
                        tint = palette.trim,
                        thick = WALL_THICK + LEDGE,
                    ),
                )
            }
        }

        Opening.DOOR -> {
            val middle = (start + end) / 2
            val half = min(DOOR_WIDE / 2, (end - start) / 2 - PIER)
            val head = floor + min(DOOR_TALL, tall - LINTEL)
            listOf(
                panel(start, middle - half, floor, ceiling),
                panel(middle + half, end, floor, ceiling),
                panel(middle - half, middle + half, head, ceiling),
                panel(middle - half, middle + half, floor, head, tint = palette.trim, thick = WALL_THICK * 0.6f),
                panel(
                    middle - half - FRAME,
                    middle + half + FRAME,
                    head,
                    head + FRAME,
                    tint = palette.trim,
                    thick =
                        WALL_THICK + LEDGE,
                ),
            )
        }

        Opening.GARAGE -> {
            val head = ceiling - min(LINTEL, tall * 0.15f)
            listOf(
                panel(start, start + PIER, floor, ceiling),
                panel(end - PIER, end, floor, ceiling),
                panel(start + PIER, end - PIER, head, ceiling),
                panel(
                    start + PIER,
                    end - PIER,
                    floor,
                    head,
                    tint = lerpColor(palette.trim, Color.White, 0.3f),
                    thick =
                        WALL_THICK * 0.5f,
                ),
            )
        }

        Opening.SHOPFRONT -> {
            val sill = floor + SHOP_SILL
            val head = ceiling - min(LINTEL, tall * 0.15f)
            listOf(
                panel(start, end, floor, sill, tint = palette.trim),
                panel(start, end, head, ceiling),
                panel(start, end, head - AWNING_DROP, head, tint = palette.roof, thick = WALL_THICK + AWNING),
                panel(start, end, sill, head - AWNING_DROP, SolidKind.GLASS, null, GLASS_THICK),
            )
        }
    }
}

/** The roof over a top-floor room: a slab in the roof's colour, a little wider than the room. */
private fun roof(
    room: Room,
    xs: List<Int>,
    ys: List<Int>,
    palette: Palette,
    cut: P3?,
): GameSolid {
    val x0 = xs[room.bay.i] - EAVE
    val x1 = xs[room.bay.i + 1] + EAVE
    val z0 = -ys[room.bay.j] + EAVE
    val z1 = -ys[room.bay.j + 1] - EAVE
    return GameSolid.Block(
        null,
        SolidKind.ENCLOSURE,
        listOf(P2(x0, z0), P2(x1, z0), P2(x1, z1), P2(x0, z1)),
        room.ceiling,
        room.ceiling + ROOF_THICK,
        tint = palette.roof,
        room = cut,
    )
}

/** Flower beds, bushes and a bench on the ground of the bay from [x0] to [x1], [z0] at the front to [z1] at the back. */
private fun garden(
    x0: Float,
    x1: Float,
    z0: Float,
    z1: Float,
): List<GameSolid> {
    val pieces = mutableListOf<GameSolid>()
    val w = x1 - x0
    val d = z0 - z1
    // A bed of soil along each side, and flowers in it.
    for (left in listOf(true, false)) {
        val bx0 = if (left) x0 + COLUMN_CLEAR else x1 - COLUMN_CLEAR - BED
        pieces += block(bx0, bx0 + BED, z1 + COLUMN_CLEAR, z0 - COLUMN_CLEAR, 0f, BED_HIGH, SOIL)
        val count = max(2, (d / FLOWER_EVERY).toInt())
        for (n in 0 until count) {
            val z = z1 + COLUMN_CLEAR + (d - COLUMN_CLEAR * 2) * (n + 0.5f) / count
            pieces +=
                octagon(
                    SolidKind.FINISH,
                    bx0 + BED / 2,
                    z,
                    BED_HIGH,
                    BED_HIGH + FLOWER,
                    FLOWER,
                    FLOWERS[
                        n %
                            FLOWERS.size,
                    ],
                )
        }
    }
    // A round bush at the back, and a bench in the middle facing the front.
    pieces += octagon(SolidKind.FINISH, x0 + w / 2, z1 + d * 0.18f, 0f, BUSH * 1.6f, BUSH, LEAVES)
    val bz = z1 + d * 0.55f
    pieces += block(x0 + w * 0.3f, x1 - w * 0.3f, bz - BENCH_DEEP, bz, BENCH_SEAT - 0.06f, BENCH_SEAT, WOOD)
    pieces +=
        block(
            x0 + w * 0.3f,
            x1 - w * 0.3f,
            bz - BENCH_DEEP,
            bz - BENCH_DEEP + 0.07f,
            BENCH_SEAT,
            BENCH_SEAT + 0.4f,
            WOOD,
        )
    pieces += block(x0 + w * 0.3f, x0 + w * 0.3f + 0.08f, bz - BENCH_DEEP, bz, 0f, BENCH_SEAT - 0.06f, IRON)
    pieces += block(x1 - w * 0.3f - 0.08f, x1 - w * 0.3f, bz - BENCH_DEEP, bz, 0f, BENCH_SEAT - 0.06f, IRON)
    return pieces
}

/** True when a room of [use] has a chair the client can sit in. */
private fun chairOf(use: RoomUse): Boolean = use == RoomUse.READING || use == RoomUse.HOME

/** Where in [room] the client stands, or sits in its chair. */
private fun clientSpot(
    room: Room,
    xs: List<Int>,
    ys: List<Int>,
    seated: Boolean,
): P2 {
    val r = Rect.of(room, xs, ys)
    return if (seated && chairOf(room.use)) r.at(CHAIR_U, CHAIR_V) else r.at(0.42f, 0.66f)
}

/** The inside of a room in plan: [x0] to [x1] left to right, [back] to [front] in the view's z. */
private data class Rect(
    val x0: Float,
    val x1: Float,
    val back: Float,
    val front: Float,
    val floor: Float,
) {
    val wide: Float get() = x1 - x0
    val deep: Float get() = front - back

    /** The point [u] of the way from left to right and [v] from the back to the front. */
    fun at(
        u: Float,
        v: Float,
    ) = P2(x0 + wide * u, back + deep * v)

    companion object {
        fun of(
            room: Room,
            xs: List<Int>,
            ys: List<Int>,
        ) = Rect(
            xs[room.bay.i] + COLUMN_CLEAR,
            xs[room.bay.i + 1] - COLUMN_CLEAR,
            -ys[room.bay.j + 1] + COLUMN_CLEAR,
            -ys[room.bay.j] - COLUMN_CLEAR,
            room.floor,
        )
    }
}

/** What stands in [room], for its use. */
private fun furnish(
    room: Room,
    xs: List<Int>,
    ys: List<Int>,
    look: FinishedLook,
    seatedHere: Boolean,
    near: Boolean,
): List<GameSolid> {
    val r = Rect.of(room, xs, ys)
    val f = r.floor
    val out = mutableListOf<GameSolid>()
    val tall = room.ceiling - room.floor
    when (room.use) {
        RoomUse.READING -> {
            // Shelves of books on the back wall, tall, and low ones down both sides, so the room is still seen
            // over them: wall to wall.
            val high = min(SHELF_TALL, tall - 0.3f)
            out += block(r.x0, r.x1, r.back, r.back + SHELF_DEEP, f, f + high, WOOD)
            books(
                out,
                r.x0 + 0.08f,
                r.x1 - 0.08f,
                r.back + SHELF_DEEP,
                r.back + SHELF_DEEP + BOOK_OUT,
                f,
                high,
                alongX = true,
                runs = if (near) 3 else 1,
            )
            for (left in listOf(true, false)) {
                val sx0 = if (left) r.x0 else r.x1 - SHELF_DEEP
                val sx1 = if (left) r.x0 + SHELF_DEEP else r.x1
                val z0 = r.back + SHELF_DEEP + 0.1f
                val z1 = r.front - r.deep * 0.2f
                out += block(sx0, sx1, z0, z1, f, f + LOW_SHELF, WOOD)
                val bx0 = if (left) sx1 else sx0 - BOOK_OUT
                val bx1 = if (left) sx1 + BOOK_OUT else sx0
                books(
                    out,
                    bx0,
                    bx1,
                    z0 + 0.08f,
                    z1 - 0.08f,
                    f,
                    LOW_SHELF,
                    alongX = false,
                    rows = 2,
                    runs = if (near) 3 else 1,
                )
                // And a row of books lying on top.
                out +=
                    block(
                        sx0 + 0.04f,
                        sx1 - 0.04f,
                        z0 + 0.2f,
                        z0 + (z1 - z0) * 0.4f,
                        f + LOW_SHELF,
                        f + LOW_SHELF + 0.08f,
                        BOOKS[if (left) 1 else 3],
                    )
            }
            // A rug, an armchair on it and a lamp beside it.
            val chair = r.at(CHAIR_U, CHAIR_V)
            out += block(chair.x - 0.8f, chair.x + 0.8f, chair.z - 0.9f, chair.z + 0.6f, f, f + RUG, RUG_RED)
            armchair(out, chair, f, ARMCHAIR)
            val lamp = P2(chair.x + 0.75f, chair.z - 0.35f)
            out +=
                GameSolid.Bar(
                    null,
                    SolidKind.FINISH,
                    P3(lamp.x, f, lamp.z),
                    P3(lamp.x, f + LAMP_TALL, lamp.z),
                    0.06f,
                    tint = IRON,
                )
            out += octagon(SolidKind.FINISH, lamp.x, lamp.z, f + LAMP_TALL - 0.1f, f + LAMP_TALL + 0.22f, 0.22f, LAMP)
        }

        RoomUse.MUSIC -> {
            val at = r.at(0.5f, 0.22f)
            out += block(at.x - 0.75f, at.x + 0.75f, at.z - 0.3f, at.z + 0.3f, f, f + 1.15f, PIANO)
            out += block(at.x - 0.7f, at.x + 0.7f, at.z + 0.3f, at.z + 0.48f, f + 0.72f, f + 0.78f, KEYS)
            out += block(at.x - 0.4f, at.x + 0.4f, at.z + 0.75f, at.z + 1.05f, f, f + 0.45f, PIANO)
            plant(out, r.at(0.1f, 0.85f), f)
        }

        RoomUse.CAFE -> {
            out += block(r.x0, r.x1, r.back, r.back + 0.5f, f, f + 1.0f, look.palette.trim)
            for ((u, v) in listOf(0.3f to 0.55f, 0.7f to 0.75f)) {
                val t = r.at(u, v)
                table(out, t, f)
                out += block(t.x - 0.7f, t.x - 0.35f, t.z - 0.18f, t.z + 0.18f, f, f + 0.45f, CHAIR)
                out += block(t.x + 0.35f, t.x + 0.7f, t.z - 0.18f, t.z + 0.18f, f, f + 0.45f, CHAIR)
            }
        }

        RoomUse.DANCE -> {
            out += block(r.x0 + 0.1f, r.x1 - 0.1f, r.back, r.back + 0.05f, f + 0.2f, f + min(2.2f, tall - 0.2f), MIRROR)
            out +=
                GameSolid.Bar(
                    null,
                    SolidKind.FINISH,
                    P3(r.x0 + 0.2f, f + 1.0f, r.back + 0.25f),
                    P3(
                        r.x1 - 0.2f,
                        f + 1.0f,
                        r.back + 0.25f,
                    ),
                    0.06f,
                    tint = WOOD,
                )
            out += block(r.x1 - 0.5f, r.x1, r.front - 0.5f, r.front, f, f + 0.9f, PIANO)
        }

        RoomUse.KIOSK -> {
            val c = r.at(0.5f, 0.6f)
            out += block(r.x0 + 0.2f, r.x1 - 0.2f, c.z - 0.3f, c.z + 0.3f, f, f + 1.0f, look.palette.trim)
            for (n in 0 until 4) {
                val x = r.x0 + 0.5f + n * (r.wide - 1f) / 3
                out +=
                    block(
                        x - 0.2f,
                        x + 0.2f,
                        c.z - 0.15f,
                        c.z + 0.15f,
                        f + 1.0f,
                        f + 1.12f + n % 2 * 0.06f,
                        PAPERS[
                            n %
                                PAPERS.size,
                        ],
                    )
            }
            out += block(r.x0 + 0.2f, r.x1 - 0.2f, r.back, r.back + 0.4f, f, f + 1.8f, WOOD)
        }

        RoomUse.CLOCKS -> {
            out += block(r.x0 + 0.2f, r.x0 + 1.6f, r.back, r.back + 0.6f, f, f + 0.85f, WOOD)
            val tall0 = r.at(0.85f, 0.15f)
            out += block(tall0.x - 0.25f, tall0.x + 0.25f, tall0.z - 0.2f, tall0.z + 0.2f, f, f + 2.0f, PIANO)
            out += block(tall0.x - 0.18f, tall0.x + 0.18f, tall0.z + 0.2f, tall0.z + 0.24f, f + 1.4f, f + 1.76f, KEYS)
            for (n in 0 until 3) {
                val x = r.x0 + 0.5f + n * 0.55f
                out += block(x - 0.18f, x + 0.18f, r.back, r.back + 0.05f, f + 1.4f, f + 1.76f, KEYS)
            }
        }

        RoomUse.BAKERY -> {
            val c = r.at(0.5f, 0.55f)
            out += block(r.x0 + 0.3f, r.x1 - 0.3f, c.z - 0.3f, c.z + 0.3f, f, f + 0.95f, look.palette.trim)
            for (n in 0 until 5) {
                val x = r.x0 + 0.6f + n * (r.wide - 1.2f) / 4
                out += block(x - 0.18f, x + 0.18f, c.z - 0.12f, c.z + 0.12f, f + 0.95f, f + 1.1f, BREAD)
            }
            out += block(r.x0 + 0.3f, r.x0 + 1.4f, r.back, r.back + 0.8f, f, f + 1.5f, OVEN)
        }

        RoomUse.GARAGE -> {
            val busWide = min(r.wide * 0.6f, 1.6f)
            val c = r.at(0.5f, 0.5f)
            val y0 = f + 0.25f
            val y1 = min(f + 2.6f, room.ceiling - 0.15f)
            out += block(c.x - busWide / 2, c.x + busWide / 2, r.back + 0.2f, r.front - 0.4f, y0, y1, BUS)
            out +=
                block(
                    c.x - busWide / 2 - 0.02f,
                    c.x + busWide / 2 + 0.02f,
                    r.back + 0.4f,
                    r.front - 0.6f,
                    y1 - 0.8f,
                    y1 - 0.3f,
                    BUS_GLASS,
                )
            for ((u, v) in listOf(0f to 0.2f, 1f to 0.2f, 0f to 0.85f, 1f to 0.85f)) {
                val x = c.x - busWide / 2 + busWide * u
                val z = r.back + 0.2f + (r.deep - 0.6f) * v
                out += block(x - 0.08f, x + 0.08f, z - 0.25f, z + 0.25f, f, f + 0.5f, TYRE)
            }
        }

        RoomUse.YOGA -> {
            for ((n, u) in listOf(0.25f, 0.5f, 0.75f).withIndex()) {
                val m = r.at(u, 0.55f)
                out += block(m.x - 0.3f, m.x + 0.3f, m.z - 0.9f, m.z + 0.9f, f, f + 0.03f, MATS[n % MATS.size])
            }
            plant(out, r.at(0.1f, 0.1f), f)
            plant(out, r.at(0.9f, 0.1f), f)
        }

        RoomUse.SHOP -> {
            out += block(r.x0, r.x1, r.back, r.back + 0.45f, f, f + 1.8f, WOOD)
            for (row in 0 until 2) {
                for (n in 0 until 4) {
                    val x = r.x0 + 0.4f + n * (r.wide - 0.8f) / 3
                    val y = f + 0.5f + row * 0.6f
                    out +=
                        block(
                            x - 0.2f,
                            x + 0.2f,
                            r.back + 0.45f,
                            r.back + 0.6f,
                            y,
                            y + 0.25f,
                            PAPERS[
                                (n + row) %
                                    PAPERS.size,
                            ],
                        )
                }
            }
            val stand = r.at(0.75f, 0.6f)
            out +=
                GameSolid.Bar(
                    null,
                    SolidKind.FINISH,
                    P3(stand.x, f, stand.z),
                    P3(stand.x, f + 1.5f, stand.z),
                    0.06f,
                    tint = IRON,
                )
            out += octagon(SolidKind.FINISH, stand.x, stand.z, f + 1.5f, f + 1.56f, 0.3f, HAT)
            out += octagon(SolidKind.FINISH, stand.x, stand.z, f + 1.56f, f + 1.75f, 0.17f, HAT)
        }

        RoomUse.THEATRE -> {
            val stageHigh = 0.5f
            out += block(r.x0, r.x1, r.back, r.back + r.deep * 0.35f, f, f + stageHigh, WOOD)
            val curtainTop = min(f + 2.6f, room.ceiling - 0.1f)
            out += block(r.x0, r.x0 + r.wide * 0.18f, r.back, r.back + 0.2f, f + stageHigh, curtainTop, CURTAIN)
            out += block(r.x1 - r.wide * 0.18f, r.x1, r.back, r.back + 0.2f, f + stageHigh, curtainTop, CURTAIN)
            for (row in 0 until 2) {
                for (n in 0 until 3) {
                    val s = r.at(0.25f + n * 0.25f, 0.65f + row * 0.2f)
                    out += block(s.x - 0.2f, s.x + 0.2f, s.z - 0.2f, s.z + 0.2f, f, f + 0.45f, CURTAIN)
                }
            }
        }

        RoomUse.LOOKOUT -> {
            val t = r.at(0.5f, 0.7f)
            for (k in 0 until 3) {
                val angle = k * 2 * PI.toFloat() / 3
                out +=
                    GameSolid.Bar(
                        null,
                        SolidKind.FINISH,
                        P3(t.x + 0.3f * cos(angle), f, t.z + 0.3f * sin(angle)),
                        P3(
                            t.x,
                            f + 1.2f,
                            t.z,
                        ),
                        0.05f,
                        tint = IRON,
                    )
            }
            out +=
                GameSolid.Bar(
                    null,
                    SolidKind.FINISH,
                    P3(t.x - 0.2f, f + 1.1f, t.z + 0.3f),
                    P3(
                        t.x + 0.25f,
                        f + 1.45f,
                        t.z - 0.45f,
                    ),
                    0.14f,
                    tint = BRASS,
                )
            out += block(r.x0 + 0.3f, r.x1 - 0.3f, r.back + 0.1f, r.back + 0.5f, f, f + 0.45f, WOOD)
        }

        RoomUse.STORE -> {
            // Sacks stacked in rows, two high, along the back and down one side.
            for (row in 0 until 2) {
                for (n in 0 until 3) {
                    val s = r.at(0.2f + n * 0.3f, 0.15f + row * 0.3f)
                    out += block(s.x - 0.35f, s.x + 0.35f, s.z - 0.25f, s.z + 0.25f, f, f + 0.45f, SACK)
                    if ((n + row) % 2 == 0) {
                        out += block(s.x - 0.3f, s.x + 0.3f, s.z - 0.22f, s.z + 0.22f, f + 0.45f, f + 0.85f, SACK_DARK)
                    }
                }
            }
        }

        RoomUse.HOME -> {
            val sofa = r.at(0.5f, 0.2f)
            val wide = min(r.wide * 0.6f, 2.0f)
            out +=
                block(
                    sofa.x - wide / 2,
                    sofa.x + wide / 2,
                    sofa.z - 0.35f,
                    sofa.z + 0.35f,
                    f,
                    f + 0.45f,
                    look.palette.trim,
                )
            out +=
                block(
                    sofa.x - wide / 2,
                    sofa.x + wide / 2,
                    sofa.z - 0.35f,
                    sofa.z - 0.15f,
                    f + 0.45f,
                    f + 0.9f,
                    look.palette.trim,
                )
            if (seatedHere) armchair(out, r.at(CHAIR_U, CHAIR_V), f, ARMCHAIR)
            table(out, r.at(0.5f, 0.55f), f, low = true)
            // A plant only where the camera comes close: homes come many to a building.
            if (near) plant(out, r.at(0.1f, 0.12f), f)
        }
    }
    return out
}

/**
 * Rows of books, three shelves high, on the face from ([x0], [z0]) to ([x1], [z1]): [runs] of them along
 * each shelf in mixed colours, or, away from where the camera comes close, one.
 */
private fun books(
    out: MutableList<GameSolid>,
    x0: Float,
    x1: Float,
    z0: Float,
    z1: Float,
    floor: Float,
    high: Float,
    alongX: Boolean,
    rows: Int = 3,
    runs: Int = 3,
) {
    for (row in 0 until rows) {
        val y0 = floor + 0.15f + row * (high - 0.2f) / rows
        val y1 = y0 + (high - 0.2f) / rows - 0.12f
        for (run in 0 until runs) {
            val colour = BOOKS[(row * runs + run) % BOOKS.size]
            if (alongX) {
                val a = x0 + (x1 - x0) * run / runs
                val b = x0 + (x1 - x0) * (run + 1) / runs - 0.04f
                out += block(a, b, z0, z1, y0, y1 - run % 2 * 0.06f, colour)
            } else {
                val a = z0 + (z1 - z0) * run / runs
                val b = z0 + (z1 - z0) * (run + 1) / runs - 0.04f
                out += block(x0, x1, a, b, y0, y1 - run % 2 * 0.06f, colour)
            }
        }
    }
}

/** An armchair at [at], facing the front. */
private fun armchair(
    out: MutableList<GameSolid>,
    at: P2,
    floor: Float,
    colour: Color,
) {
    out += block(at.x - 0.42f, at.x + 0.42f, at.z - 0.4f, at.z + 0.35f, floor, floor + SEAT_HIGH, colour)
    out += block(at.x - 0.42f, at.x + 0.42f, at.z - 0.4f, at.z - 0.2f, floor + SEAT_HIGH, floor + 1.05f, colour)
    out += block(at.x - 0.42f, at.x - 0.3f, at.z - 0.2f, at.z + 0.35f, floor + SEAT_HIGH, floor + 0.65f, colour)
    out += block(at.x + 0.3f, at.x + 0.42f, at.z - 0.2f, at.z + 0.35f, floor + SEAT_HIGH, floor + 0.65f, colour)
}

/** A round table on one leg at [at]; [low] for one before a sofa. */
private fun table(
    out: MutableList<GameSolid>,
    at: P2,
    floor: Float,
    low: Boolean = false,
) {
    val high = if (low) 0.4f else 0.72f
    out += octagon(SolidKind.FINISH, at.x, at.z, floor, floor + high, 0.06f, IRON)
    out += octagon(SolidKind.FINISH, at.x, at.z, floor + high, floor + high + 0.05f, if (low) 0.45f else 0.38f, WOOD)
}

/** A plant in a pot at [at]. */
private fun plant(
    out: MutableList<GameSolid>,
    at: P2,
    floor: Float,
) {
    out += octagon(SolidKind.FINISH, at.x, at.z, floor, floor + 0.32f, 0.16f, POT)
    out += octagon(SolidKind.FINISH, at.x, at.z, floor + 0.32f, floor + 0.95f, 0.3f, LEAVES)
}

/**
 * The client at ([x], [z]) on a floor at [floor], facing the front, as [look] draws them: shoes and legs,
 * their shirt and arms, their head, hair and hat. [seated] sits them in the chair there.
 */
internal fun figure(
    look: ClientLook,
    x: Float,
    z: Float,
    floor: Float,
    seated: Boolean,
): List<GameSolid> {
    val out = mutableListOf<GameSolid>()
    val hip = if (seated) floor + SEAT_HIGH + 0.08f else floor + LEGS
    val shoulders = hip + TORSO
    val bz = if (seated) z - 0.2f else z
    // Legs, rounded, and shoes; seated, the thighs lie on the seat and the shins come down to the floor.
    for (side in listOf(-1f, 1f)) {
        val lx = x + side * LEG_APART
        if (seated) {
            val knee = P3(lx, hip - 0.07f, z + 0.28f)
            out += limb(P3(lx, hip - 0.07f, bz), knee, LEG_WIDE, TROUSERS)
            out += limb(knee, P3(lx, floor + SHOE, z + 0.3f), LEG_WIDE * 0.9f, TROUSERS)
            out += figureBlock(lx - 0.06f, lx + 0.06f, z + 0.24f, z + 0.42f, floor, floor + SHOE, EYES)
        } else {
            out += oval(lx, z, floor + SHOE, hip, LEG_WIDE / 2, LEG_WIDE / 2, TROUSERS)
            out += figureBlock(lx - 0.06f, lx + 0.06f, z - 0.07f, z + 0.13f, floor, floor + SHOE, EYES)
        }
    }
    // A round body, narrower at the shoulders.
    out += oval(x, bz, hip, shoulders - SHOULDER, BODY_X, BODY_Z, look.shirt)
    out += oval(x, bz, shoulders - SHOULDER, shoulders, BODY_X * 0.8f, BODY_Z * 0.85f, look.shirt)
    // Arms down the sides, or, seated, forward onto the lap; and hands.
    for (side in listOf(-1f, 1f)) {
        val from = P3(x + side * (BODY_X + 0.02f), shoulders - 0.06f, bz)
        val to =
            if (seated) {
                P3(x + side * (BODY_X - 0.02f), hip + 0.08f, bz + 0.3f)
            } else {
                P3(x + side * (BODY_X + 0.07f), shoulders - ARM, bz + 0.03f)
            }
        out += limb(from, to, ARM_WIDE, look.shirt)
        out += octagon(SolidKind.FIGURE, to.x, to.z, to.y - HAND, to.y + HAND * 0.4f, HAND, look.skin)
    }
    val chin = shoulders + 0.04f
    val crown = chin + HEAD
    out += octagon(SolidKind.FIGURE, x, bz, shoulders, chin, 0.07f, look.skin)
    out += octagon(SolidKind.FIGURE, x, bz, chin, crown, 0.15f, look.skin)
    // Eyes on the front of the face.
    out += figureBlock(x - 0.08f, x - 0.035f, bz + 0.135f, bz + 0.16f, chin + 0.13f, chin + 0.17f, EYES)
    out += figureBlock(x + 0.035f, x + 0.08f, bz + 0.135f, bz + 0.16f, chin + 0.13f, chin + 0.17f, EYES)
    when (look.hairStyle) {
        HAIR_SHORT -> {
            out += octagon(SolidKind.FIGURE, x, bz - 0.01f, crown - 0.08f, crown + 0.04f, 0.16f, look.hair)
        }

        HAIR_BUN -> {
            out += octagon(SolidKind.FIGURE, x, bz - 0.01f, crown - 0.08f, crown + 0.03f, 0.16f, look.hair)
            out += octagon(SolidKind.FIGURE, x, bz - 0.08f, crown + 0.03f, crown + 0.15f, 0.08f, look.hair)
        }

        HAIR_LONG -> {
            out += octagon(SolidKind.FIGURE, x, bz - 0.01f, crown - 0.08f, crown + 0.04f, 0.16f, look.hair)
            out += figureBlock(x - 0.16f, x + 0.16f, bz - 0.17f, bz - 0.06f, chin - 0.12f, crown - 0.04f, look.hair)
        }

        else -> {
            Unit
        }
    }
    when (look.hat) {
        HAT_CAP -> {
            out += octagon(SolidKind.FIGURE, x, bz, crown, crown + 0.08f, 0.165f, look.shirt)
            out += figureBlock(x - 0.12f, x + 0.12f, bz + 0.1f, bz + 0.28f, crown, crown + 0.03f, look.shirt)
        }

        HAT_BRIM -> {
            out += octagon(SolidKind.FIGURE, x, bz, crown, crown + 0.03f, 0.28f, EYES)
            out += octagon(SolidKind.FIGURE, x, bz, crown + 0.03f, crown + 0.16f, 0.15f, look.hair)
        }

        else -> {
            Unit
        }
    }
    return out
}

/** A rounded limb of the client from [a] to [b]. */
private fun limb(
    a: P3,
    b: P3,
    width: Float,
    tint: Color,
) = GameSolid.Bar(null, SolidKind.FIGURE, a, b, width, tint = tint)

/** An upright, eight-sided block round ([x], [z]), [rx] wide and [rz] deep: the client's body or a leg. */
private fun oval(
    x: Float,
    z: Float,
    y0: Float,
    y1: Float,
    rx: Float,
    rz: Float,
    tint: Color,
) = GameSolid.Block(
    null,
    SolidKind.FIGURE,
    (0 until SIDES).map { side ->
        val angle = (side + 0.5f) * 2 * PI.toFloat() / SIDES
        P2(x + rx * cos(angle), z + rz * sin(angle))
    },
    y0,
    y1,
    tint = tint,
)

private fun figureBlock(
    x0: Float,
    x1: Float,
    z0: Float,
    z1: Float,
    y0: Float,
    y1: Float,
    tint: Color,
) = GameSolid.Block(null, SolidKind.FIGURE, listOf(P2(x0, z1), P2(x1, z1), P2(x1, z0), P2(x0, z0)), y0, y1, tint = tint)

private fun block(
    x0: Float,
    x1: Float,
    z0: Float,
    z1: Float,
    y0: Float,
    y1: Float,
    tint: Color,
): GameSolid {
    val lowX = min(x0, x1)
    val highX = max(x0, x1)
    val lowZ = min(z0, z1)
    val highZ = max(z0, z1)
    return GameSolid.Block(
        null,
        SolidKind.FINISH,
        listOf(P2(lowX, highZ), P2(highX, highZ), P2(highX, lowZ), P2(lowX, lowZ)),
        y0,
        y1,
        tint = tint,
    )
}

/** An eight-sided upright block of radius [r] round ([x], [z]). */
internal fun octagon(
    kind: SolidKind,
    x: Float,
    z: Float,
    y0: Float,
    y1: Float,
    r: Float,
    tint: Color,
) = GameSolid.Block(
    null,
    kind,
    (0 until SIDES).map { side ->
        val angle = (side + 0.5f) * 2 * PI.toFloat() / SIDES
        P2(x + r * cos(angle), z + r * sin(angle))
    },
    y0,
    y1,
    tint = tint,
)

private fun distance(
    a: P2,
    b: P2,
): Float {
    val dx = b.x - a.x
    val dz = b.z - a.z
    return kotlin.math.sqrt(dx * dx + dz * dz)
}

private fun lerpColor(
    a: Color,
    b: Color,
    t: Float,
) = androidx.compose.ui.graphics
    .lerp(a, b, t)

// The client's portrait's styles, as GameStoryUi numbers them.
private const val HAIR_SHORT = 0
private const val HAIR_BUN = 1
private const val HAIR_LONG = 2
private const val HAT_CAP = 1
private const val HAT_BRIM = 2

/** The uses whose ground room has a shop window on the street. */
private val SHOPFRONTS = setOf(RoomUse.SHOP, RoomUse.BAKERY, RoomUse.KIOSK)

private const val SIDES = 8
private const val SLAB_TOP = 0.42f / 2 + 0.2f / 2 + 0.2f / 2
private const val BEAM_DROP = 0.21f
private const val ROOM_TALL = 2.5f
private const val ROOF_THICK = 0.18f
private const val EAVE = 0.2f
private const val COLUMN_CLEAR = 0.21f
private const val WALL_THICK = 0.14f
private const val GLASS_THICK = 0.04f
private const val MIN_WALL = 0.2f
private const val WINDOW_LEAST = 1.0f
private const val SILL = 0.9f
private const val SHOP_SILL = 0.35f
private const val LINTEL = 0.35f
private const val PIER = 0.25f
private const val LEDGE = 0.06f
private const val FRAME = 0.08f
private const val DOOR_WIDE = 0.95f
private const val DOOR_TALL = 2.1f
private const val AWNING = 0.35f
private const val AWNING_DROP = 0.12f
private const val FOCUS_BELOW = 0.2f
private const val FOCUS_ABOVE = 0.3f
private const val SHELF_TALL = 2.1f
private const val SHELF_DEEP = 0.32f
private const val LOW_SHELF = 1.0f
private const val BOOK_OUT = 0.05f
private const val CHAIR_U = 0.55f
private const val CHAIR_V = 0.62f
private const val SEAT_HIGH = 0.42f
private const val RUG = 0.02f
private const val LAMP_TALL = 1.55f
private const val LEGS = 0.78f
private const val TORSO = 0.55f
private const val HEAD = 0.3f
private const val LEG_APART = 0.085f
private const val LEG_WIDE = 0.14f
private const val SHOE = 0.08f
private const val SHOULDER = 0.08f
private const val BODY_X = 0.2f
private const val BODY_Z = 0.13f
private const val ARM = 0.5f
private const val ARM_WIDE = 0.09f
private const val HAND = 0.05f
private const val BED = 0.5f
private const val BED_HIGH = 0.18f
private const val FLOWER = 0.14f
private const val FLOWER_EVERY = 0.8f
private const val BUSH = 0.45f
private const val BENCH_SEAT = 0.42f
private const val BENCH_DEEP = 0.4f

private val WOOD = Color(0xFF8B5E3C)
private val IRON = Color(0xFF3B3B42)
private val LAMP = Color(0xFFF5D67A)
private val RUG_RED = Color(0xFFB5463E)
private val ARMCHAIR = Color(0xFF3F7F74)
private val PIANO = Color(0xFF2A2A33)
private val KEYS = Color(0xFFF7F4EC)
private val CHAIR = Color(0xFF6A4A33)
private val MIRROR = Color(0xFFCFE6F2)
private val BREAD = Color(0xFFD9A04E)
private val OVEN = Color(0xFF9B4B35)
private val BUS = Color(0xFFE9B53B)
private val BUS_GLASS = Color(0xFF34495E)
private val TYRE = Color(0xFF222228)
private val CURTAIN = Color(0xFFA8283A)
private val BRASS = Color(0xFFC59A3E)
private val HAT = Color(0xFF5B4B8A)
private val POT = Color(0xFFC0643F)
private val LEAVES = Color(0xFF4E9A5A)
private val SOIL = Color(0xFF7A5538)
private val TANK = Color(0xFF6F8FA8)
private val TANK_LID = Color(0xFF4F6A80)
private val TROUSERS = Color(0xFF3A4058)
private val SACK = Color(0xFFC9A56E)
private val SACK_DARK = Color(0xFFAE8A55)
private val EYES = Color(0xFF26262E)
private val BOOKS =
    listOf(
        Color(0xFFB5463E),
        Color(0xFF3E6FA8),
        Color(0xFF4E8A5A),
        Color(0xFFD9A04E),
        Color(0xFF7A4E8A),
        Color(0xFFE6DCC4),
    )
private val PAPERS = listOf(Color(0xFFF2EEE4), Color(0xFFE5C46A), Color(0xFFD7735A), Color(0xFF7FA6C9))
private val MATS = listOf(Color(0xFF3FA39A), Color(0xFFE2786A), Color(0xFF8A6FB0))
private val FLOWERS = listOf(Color(0xFFE85D75), Color(0xFFF2C14E), Color(0xFFB07CE0), Color(0xFFF59A4E))
