package io.github.jerrycode777.structlens.features.building

import androidx.compose.ui.graphics.Path
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import kotlin.math.roundToInt

/*
 * What is drawn on a wall face: the material's texture, the window or the opening, and the lines
 * of the frame. All of it is placed across the face, so it turns and tilts with it.
 */

/**
 * The material drawn as courses, only where the material was declared and the wall was seen. The
 * number of courses follows the size of a storey on screen, so the texture never turns to noise:
 * a small sketch gets a few courses, or none.
 */
internal fun SceneRenderer.wallTexture(
    face: FrameFace,
    solid: Float,
) {
    if (material == ConstructionMaterial.TIMBER) return boardTexture(face, solid)
    val blockRatio =
        when (material) {
            ConstructionMaterial.CONFINED_MASONRY, ConstructionMaterial.UNREINFORCED_MASONRY -> BRICK_RATIO
            ConstructionMaterial.ADOBE -> ADOBE_RATIO
            else -> return
        }
    val storeyPixels = frame.scale / dp
    val coarse = material == ConstructionMaterial.ADOBE
    val courses = coursesFor(storeyPixels, coarse)
    if (courses == 0) return
    val strength = TEXTURE_STRENGTH * solid * (TEXTURE_UNSEEN + (1f - TEXTURE_UNSEEN) * solidOf(BuildingPart.WALLS))
    val lines = Path()

    fun segment(
        u0: Float,
        v0: Float,
        u1: Float,
        v1: Float,
    ) {
        val from = on(face, u0, v0)
        val to = on(face, u1, v1)
        lines.moveTo(from.x, from.y)
        lines.lineTo(to.x, to.y)
    }
    for (course in 1 until courses) segment(0f, course / courses.toFloat(), 1f, course / courses.toFloat())
    // Joints between blocks only while a block is wide enough on screen to be told from its neighbour.
    if (storeyPixels / courses >= JOINT_MIN_COURSE_DP) {
        val blocks = maxOf(1, (SceneMesh.CELL * courses / blockRatio).roundToInt())
        for (course in 0 until courses) {
            val shift = if (course % 2 == 0) 0f else 0.5f
            for (block in 0..blocks) {
                val u = (block + shift) / blocks
                if (u > 0f && u < 1f) segment(u, course / courses.toFloat(), u, (course + 1) / courses.toFloat())
            }
        }
    }
    scope.drawPath(lines, paint.edge.faded(strength), style = stroke(TEXTURE_LINE))
}

/** Timber drawn as upright boards, as many as fit without turning to noise. Nothing like the courses of brick. */
private fun SceneRenderer.boardTexture(
    face: FrameFace,
    solid: Float,
) {
    val boards = boardsFor(frame.scale / dp)
    if (boards == 0) return
    val strength = TEXTURE_STRENGTH * solid * (TEXTURE_UNSEEN + (1f - TEXTURE_UNSEEN) * solidOf(BuildingPart.WALLS))
    val lines = Path()
    for (board in 1 until boards) {
        val from = on(face, board / boards.toFloat(), 0f)
        val to = on(face, board / boards.toFloat(), 1f)
        lines.moveTo(from.x, from.y)
        lines.lineTo(to.x, to.y)
    }
    scope.drawPath(lines, paint.edge.faded(strength), style = stroke(TEXTURE_LINE))
}

/** Boards across one wall face for a storey that is [storeyDp] high on screen; 0 when it is too small to show any. */
internal fun boardsFor(storeyDp: Float): Int {
    val wanted = (storeyDp * SceneMesh.CELL / BOARD_DP).toInt()
    return if (wanted < MIN_COURSES) 0 else wanted.coerceAtMost(MAX_BOARDS)
}

/** Courses per storey for a storey that is [storeyDp] high on screen; 0 when it is too small to show any. */
internal fun coursesFor(
    storeyDp: Float,
    coarse: Boolean,
): Int {
    val wanted = (storeyDp / (if (coarse) COARSE_COURSE_DP else FINE_COURSE_DP)).toInt()
    return if (wanted < MIN_COURSES) 0 else wanted.coerceAtMost(if (coarse) MAX_COARSE_COURSES else MAX_FINE_COURSES)
}

/** The window of a wall that was photographed, or the opening where a support was declared removed. */
internal fun SceneRenderer.wallOpenings(
    face: FrameFace,
    solid: Float,
) {
    val f = face.face
    if (f.hasOpening) {
        val shown = shownOf(SceneFeature.OPENING_WHERE_SUPPORT_WAS_REMOVED)
        if (shown <= 0f) return
        // It widens from its middle, the way an opening is cut.
        val half = OPENING_HALF * shown
        val gap =
            pathOf(
                listOf(
                    on(face, 0.5f - half, 0f),
                    on(face, 0.5f - half, OPENING_HEIGHT),
                    on(face, 0.5f + half, OPENING_HEIGHT),
                    on(
                        face,
                        0.5f + half,
                        0f,
                    ),
                ),
                closed = false,
            )
        scope.drawPath(
            gap,
            paint.hollow.faded(HOLLOW_STRENGTH * shown * (HOLLOW_UNSEEN + (1f - HOLLOW_UNSEEN) * solid)),
        )
        scope.drawPath(gap, paint.edge.faded(shown), style = stroke(SceneRenderer.GHOST_EDGE, LineKind.DOTTED))
        return
    }
    if (f.isOpenBay) {
        val shown = shownOf(SceneFeature.OPEN_GROUND_FLOOR)
        if (shown <= 0f) return
        // Declared, not seen: dotted, and rising from the ground as it appears.
        val head = BAY_HEIGHT * shown
        val bay =
            pathOf(
                listOf(on(face, BAY_FROM, 0f), on(face, BAY_FROM, head), on(face, BAY_TO, head), on(face, BAY_TO, 0f)),
                closed = false,
            )
        scope.drawPath(
            bay,
            paint.hollow.faded(HOLLOW_STRENGTH * shown * (HOLLOW_UNSEEN + (1f - HOLLOW_UNSEEN) * solid)),
        )
        scope.drawPath(bay, paint.edge.faded(shown), style = stroke(SceneRenderer.GHOST_EDGE, LineKind.DOTTED))
        return
    }
    val walls = scene.stateOf(BuildingPart.WALLS)
    // Windows are a detail of walls somebody photographed; an unseen wall is left blank.
    if (!f.hasWindow || walls.isUnknown || walls == PartState.NOT_APPLICABLE) return
    val window =
        pathOf(
            listOf(
                on(face, WINDOW_FROM, WINDOW_SILL),
                on(face, WINDOW_TO, WINDOW_SILL),
                on(face, WINDOW_TO, WINDOW_HEAD),
                on(face, WINDOW_FROM, WINDOW_HEAD),
            ),
        )
    val seen = solidOf(BuildingPart.WALLS)
    scope.drawPath(window, paint.glass.faded(solid * seen))
    partEdge(window, walls, seen, width = WINDOW_LINE, alpha = maxOf(solid, WINDOW_UNSEEN))
}

/** Columns, beams and joints, only for a building declared to have a frame, each in the state of its photographs. */
internal fun SceneRenderer.frameLines(face: FrameFace) {
    if (!scene.hasFrame) return
    val f = face.face
    val risen = (frame.pose.height - f.storey).coerceIn(0f, 1f)
    if (risen <= 0f) return
    val columns = scene.stateOf(BuildingPart.COLUMNS)
    if (columns != PartState.NOT_APPLICABLE) {
        val lines = Path()
        for (u in listOf(0f, 1f)) {
            val from = on(face, u, 0f)
            val to = on(face, u, 1f)
            lines.moveTo(from.x, from.y)
            lines.lineTo(to.x, to.y)
        }
        partEdge(lines, columns, solidOf(BuildingPart.COLUMNS), width = COLUMN_LINE)
    }
    // Only a storey that has fully risen has a beam on top of it.
    if (risen < 1f) return
    val beams = scene.stateOf(BuildingPart.BEAMS)
    if (beams != PartState.NOT_APPLICABLE) {
        partEdge(
            pathOf(listOf(on(face, 0f, 1f), on(face, 1f, 1f)), closed = false),
            beams,
            solidOf(BuildingPart.BEAMS),
            width = BEAM_LINE,
        )
    }
    val joints = scene.stateOf(BuildingPart.JOINTS)
    if (joints != PartState.NOT_APPLICABLE) {
        val seen = solidOf(BuildingPart.JOINTS)
        val half = JOINT_HALF * dp
        for (u in listOf(0f, 1f)) {
            val center = on(face, u, 1f)
            val square =
                pathOf(
                    listOf(
                        ScreenPoint(center.x - half, center.y - half),
                        ScreenPoint(center.x + half, center.y - half),
                        ScreenPoint(center.x + half, center.y + half),
                        ScreenPoint(center.x - half, center.y + half),
                    ),
                )
            scope.drawPath(square, paint.edge.faded(seen))
            partEdge(square, joints, seen)
        }
    }
}

private const val BRICK_RATIO = 2.4f
private const val ADOBE_RATIO = 1.8f
private const val FINE_COURSE_DP = 9f
private const val COARSE_COURSE_DP = 16f
private const val MIN_COURSES = 3
private const val BOARD_DP = 10f
private const val MAX_BOARDS = 12
private const val MAX_FINE_COURSES = 10
private const val MAX_COARSE_COURSES = 6
private const val JOINT_MIN_COURSE_DP = 11f
private const val TEXTURE_LINE = 0.7f
private const val TEXTURE_STRENGTH = 0.3f

/** How much of the texture shows on a wall whose facade was seen but whose walls were not photographed up close. */
private const val TEXTURE_UNSEEN = 0.45f
private const val OPENING_HALF = 0.38f
private const val OPENING_HEIGHT = 0.74f
private const val BAY_FROM = 0.1f
private const val BAY_TO = 0.9f
private const val BAY_HEIGHT = 0.8f
private const val HOLLOW_STRENGTH = 0.85f
private const val HOLLOW_UNSEEN = 0.35f
private const val WINDOW_FROM = 0.3f
private const val WINDOW_TO = 0.7f
private const val WINDOW_SILL = 0.34f
private const val WINDOW_HEAD = 0.74f
private const val WINDOW_LINE = 1f
private const val WINDOW_UNSEEN = 0.6f
private const val COLUMN_LINE = 3f
private const val BEAM_LINE = 3.2f
private const val JOINT_HALF = 2.6f
