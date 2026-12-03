package io.github.jerrycode777.structlens.features.inspection

/*
 * Neutral drawings that stand in for the photographs of the other synthetic demo cases. Each shows
 * what the photograph is of and nothing else: no crack, no rust, no sign. Where a finding points at
 * a place, the marker over the picture says so. Like every demo illustration they are drawn on
 * screen, never stored, and captioned as illustrations.
 */

private const val GROUND = 250f
private const val STOREY_ROOM = 215f
private const val MAX_STOREY = 62f

/** A front elevation of [storeys] storeys, with a door on the ground floor and windows above. */
internal fun Pen.plainFacade(storeys: Int) {
    val storey = minOf(MAX_STOREY, STOREY_ROOM / storeys)
    val left = 95f
    val width = 210f
    for (level in 0 until storeys) {
        val top = GROUND - storey * (level + 1)
        box(left, top, width, storey, fill = colors.fill)
        val sill = top + storey * 0.28f
        val height = storey * 0.44f
        listOf(left + 22f, left + width - 62f).forEach { x -> box(x, sill, 40f, height, fill = colors.glass) }
        if (level == 0) {
            box(left + 88f, top + storey * 0.3f, 34f, storey * 0.7f, fill = colors.paper)
        } else {
            box(left + 85f, sill, 40f, height, fill = colors.glass)
        }
    }
    line(30f, GROUND, 370f, GROUND, width = 3f)
    box(left, GROUND + 8f, width, 20f, fill = null, outline = colors.unknown, dash = 6f)
}

/** A wall from the floor to the ceiling, with one window. */
internal fun Pen.plainWall() {
    box(40f, 40f, 320f, 210f, fill = colors.fill)
    line(20f, GROUND, 380f, GROUND, width = 3f)
    box(190f, 80f, 96f, 76f, fill = colors.glass)
    line(238f, 80f, 238f, 156f)
    line(190f, 118f, 286f, 118f)
}

/** A column between two walls, standing on the floor. */
internal fun Pen.plainColumn() {
    box(20f, 30f, 110f, 210f, fill = colors.fill)
    box(270f, 30f, 110f, 210f, fill = colors.fill)
    box(160f, 20f, 80f, 220f, fill = colors.paper)
    line(160f, 20f, 160f, 240f, width = 3f)
    line(240f, 20f, 240f, 240f, width = 3f)
    line(10f, 240f, 390f, 240f, width = 3f)
    box(130f, 248f, 140f, 26f, fill = null, outline = colors.unknown, dash = 6f)
}

/** A beam along the top of a room, resting on a column at each end. */
internal fun Pen.plainBeam() {
    box(52f, 96f, 44f, 154f, fill = colors.paper)
    box(304f, 96f, 44f, 154f, fill = colors.paper)
    box(30f, 60f, 340f, 36f, fill = colors.fill)
    line(30f, 96f, 370f, 96f, width = HEAVY)
    line(20f, GROUND, 380f, GROUND, width = 3f)
}

/** The place where a beam meets a column, close up. */
internal fun Pen.plainJoint() {
    box(150f, 10f, 100f, 280f, fill = colors.paper)
    box(10f, 90f, 380f, 80f, fill = colors.fill)
    box(150f, 90f, 100f, 80f, fill = colors.paper)
    line(150f, 10f, 150f, 290f, width = 3f)
    line(250f, 10f, 250f, 290f, width = 3f)
}

/** Upper storeys added on an older one: the older part solid, the newer parts dashed amber. */
internal fun Pen.plainExpansion() {
    box(95f, 44f, 210f, 62f, fill = colors.addedFill, outline = colors.added, dash = 7f)
    box(95f, 106f, 210f, 62f, fill = colors.addedFill, outline = colors.added, dash = 7f)
    box(95f, 168f, 210f, 82f, fill = colors.fill)
    line(95f, 168f, 305f, 168f, width = HEAVY)
    listOf(99f, 200f, 301f).forEach { x -> line(x, 172f, x, GROUND, width = HEAVY) }
    listOf(128f, 228f).forEach { x -> line(x, 110f, x, 164f, color = colors.added, width = 4f) }
    // Bars left above the roof for a storey that was never built.
    listOf(258f, 274f, 290f).forEach { x -> line(x, 20f, x, 44f, color = colors.added, width = 2.5f) }
    line(30f, GROUND, 370f, GROUND, width = 3f)
}

/** This building and the one next to it, seen from the street. */
internal fun Pen.plainNeighbour() {
    box(60f, 96f, 128f, 154f, fill = colors.fill)
    box(194f, 66f, 146f, 184f, fill = colors.paper)
    listOf(82f, 136f).forEach { x -> box(x, 122f, 32f, 36f, fill = colors.glass) }
    listOf(218f, 280f).forEach { x -> box(x, 96f, 34f, 38f, fill = colors.glass) }
    line(30f, GROUND, 370f, GROUND, width = 3f)
}

/** A one-storey timber house raised on posts, with a pitched roof and steps up to its door. */
internal fun Pen.timberHouse() {
    val floor = 196f
    val left = 90f
    val width = 220f
    // The posts first, so the floor they carry is drawn over their tops.
    listOf(left + 8f, left + 76f, left + 144f, left + width - 8f).forEach { x ->
        line(x, floor, x, GROUND, width = HEAVY)
    }
    box(left, 112f, width, floor - 112f, fill = colors.fill)
    boards(left, 112f, width, floor - 112f)
    box(left - 10f, floor, width + 20f, 8f, fill = colors.paper)
    box(left + 30f, 132f, 44f, 34f, fill = colors.glass)
    box(left + 146f, 128f, 36f, floor - 128f, fill = colors.paper)
    // The roof, wider than the walls, and the steps.
    val roof = path(left - 26f to 112f, left + width / 2f to 52f, left + width + 26f to 112f, closed = true)
    scope.drawPath(roof, colors.fill)
    line(left - 26f, 112f, left + width / 2f, 52f, width = 3f)
    line(left + width / 2f, 52f, left + width + 26f, 112f, width = 3f)
    line(left - 26f, 112f, left + width + 26f, 112f, width = 3f)
    for (step in 0 until STEPS) {
        val y = floor + 8f + step * (GROUND - floor - 8f) / STEPS
        line(left + 142f - step * 7f, y, left + 186f - step * 7f, y)
    }
    line(30f, GROUND, 370f, GROUND, width = 3f)
}

/** One timber post from the floor it carries down to the ground, with what is below the ground left unknown. */
internal fun Pen.timberPost() {
    box(20f, 30f, 360f, 30f, fill = colors.fill)
    box(170f, 60f, 60f, 180f, fill = colors.fill)
    listOf(190f, 210f).forEach { x -> line(x, 64f, x, 236f, color = colors.unknown) }
    // A diagonal brace from the post up to the floor.
    line(230f, 150f, 310f, 62f, width = HEAVY)
    line(10f, 240f, 390f, 240f, width = 3f)
    box(170f, 244f, 60f, 40f, fill = null, outline = colors.unknown, dash = 6f)
}

/** A wall of upright boards between two posts, with a diagonal brace across it. */
internal fun Pen.timberWall() {
    box(50f, 40f, 300f, 200f, fill = colors.fill)
    boards(50f, 40f, 300f, 200f)
    line(50f, 40f, 50f, 240f, width = HEAVY)
    line(350f, 40f, 350f, 240f, width = HEAVY)
    line(54f, 236f, 346f, 44f, width = 4f)
    line(20f, 240f, 380f, 240f, width = 3f)
}

/** Upright boards across a box. */
private fun Pen.boards(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
) {
    var at = x + BOARD
    while (at < x + width - 1f) {
        line(at, y + 2f, at, y + height - 2f, color = colors.unknown, width = 1f)
        at += BOARD
    }
}

private const val BOARD = 20f
private const val STEPS = 4
