package io.github.jerrycode777.structlens.features.building

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText

/*
 * What lies on the ground around the building: the grid, the shadow, the slope or the excavation
 * the owner declared, and the marker that says which side is the front.
 */

/** The ground plane with its grid and the building's shadow, then what the owner declared about the site. */
internal fun SceneRenderer.ground() {
    val laid = motion.ground
    if (laid <= 0f) return
    val half = frame.mesh.groundHalf

    fun at(
        x: Float,
        z: Float,
    ) = frame.project(Vec3(x, 0f, z))

    // Translucent, so the block of the foundation below it still shows through.
    val plane = pathOf(listOf(at(-half, half), at(half, half), at(half, -half), at(-half, -half)))
    scope.drawPath(plane, paint.ground.faded(GROUND_FILL * laid))
    val grid = Path()
    var line = -half
    while (line <= half + GRID_TOLERANCE) {
        // The lines grow out from the middle as the ground is laid.
        val reach = half * laid
        listOf(at(line, -reach) to at(line, reach), at(-reach, line) to at(reach, line)).forEach { (from, to) ->
            grid.moveTo(from.x, from.y)
            grid.lineTo(to.x, to.y)
        }
        line += SceneMesh.CELL
    }
    scope.drawPath(grid, paint.grid.faded(laid), style = stroke(GRID_LINE))
    slope()
    excavation()
    shadow()
}

/**
 * A soft shadow on the ground: the outline of the building pushed away from the light by its
 * height. A part nobody has seen casts a faint one, so an unknown building does not look built.
 */
private fun SceneRenderer.shadow() {
    val mesh = frame.mesh
    val height = frame.pose.height.coerceAtLeast(0f)
    if (height <= 0f) return
    val light = SceneFrame.LIGHT
    val reach = height / light.y
    val corners =
        listOf(
            -mesh.halfWidth to mesh.halfDepth,
            mesh.halfWidth to mesh.halfDepth,
            mesh.halfWidth to -mesh.halfDepth,
            -mesh.halfWidth to -mesh.halfDepth,
        )
    val points =
        corners.map { (x, z) -> frame.project(Vec3(x, 0f, z)) } +
            corners.map { (x, z) -> frame.project(Vec3(x - light.x * reach, 0f, z - light.z * reach)) }
    val outline = pathOf(convexHull(points))
    val strength = SHADOW_UNSEEN + (1f - SHADOW_UNSEEN) * solidOf(BuildingPart.FACADE)
    // A wide faint rim under a darker core stands in for a blur, which a plain canvas does not have.
    scope.drawPath(outline, paint.shadow.faded(SHADOW_RIM * strength), style = stroke(SHADOW_RIM_WIDTH))
    scope.drawPath(outline, paint.shadow.faded(strength))
}

/** The convex outline around [points], counter-clockwise. */
internal fun convexHull(points: List<ScreenPoint>): List<ScreenPoint> {
    val sorted = points.distinct().sortedWith(compareBy({ it.x }, { it.y }))
    if (sorted.size < 3) return sorted

    fun cross(
        origin: ScreenPoint,
        a: ScreenPoint,
        b: ScreenPoint,
    ) = (a.x - origin.x) * (b.y - origin.y) - (a.y - origin.y) * (b.x - origin.x)

    fun half(ordered: List<ScreenPoint>): List<ScreenPoint> {
        val hull = mutableListOf<ScreenPoint>()
        for (point in ordered) {
            while (hull.size >= 2 && cross(hull[hull.size - 2], hull.last(), point) <= 0f) hull.removeAt(hull.lastIndex)
            hull += point
        }
        return hull.dropLast(1)
    }
    return half(sorted) + half(sorted.reversed())
}

/** Declared, not seen: the ground falling away in front of the building, dotted. */
private fun SceneRenderer.slope() {
    val shown = shownOf(SceneFeature.SLOPE_OR_FILL)
    if (shown <= 0f) return
    val mesh = frame.mesh
    val half = mesh.groundHalf
    val lines = Path()
    for (step in 0..SLOPE_LINES) {
        val along = step / SLOPE_LINES.toFloat()
        val z = mesh.halfDepth + (half + SLOPE_RUN - mesh.halfDepth) * along
        val drop = -SLOPE_FALL * along * shown
        val from = frame.project(Vec3(-half, drop, z))
        val to = frame.project(Vec3(half, drop, z))
        lines.moveTo(from.x, from.y)
        lines.lineTo(to.x, to.y)
    }
    scope.drawPath(lines, paint.edge.faded(shown), style = stroke(SceneRenderer.GHOST_EDGE, LineKind.DOTTED))
}

/** Declared, not seen: a pit beside the left wall, dotted, with its far sides showing its depth. */
private fun SceneRenderer.excavation() {
    val shown = shownOf(SceneFeature.EXCAVATION_BESIDE)
    if (shown <= 0f) return
    val mesh = frame.mesh
    val x1 = -mesh.halfWidth - PIT_GAP
    val x0 = x1 - PIT_WIDTH
    val z0 = -mesh.halfDepth * PIT_SPAN
    val z1 = mesh.halfDepth * PIT_SPAN
    val depth = -PIT_DEPTH * shown
    val rim = listOf(Vec3(x0, 0f, z1), Vec3(x1, 0f, z1), Vec3(x1, 0f, z0), Vec3(x0, 0f, z0))
    val floor = rim.map { it.copy(y = depth) }
    scope.drawPath(pathOf(rim.map(frame::project)), paint.hollow.faded(PIT_FILL * shown))
    val lines = pathOf(rim.map(frame::project))
    lines.addPath(pathOf(floor.map(frame::project)))
    rim.zip(floor).forEach { (top, bottom) ->
        val from = frame.project(top)
        val to = frame.project(bottom)
        lines.moveTo(from.x, from.y)
        lines.lineTo(to.x, to.y)
    }
    scope.drawPath(lines, paint.edge.faded(shown), style = stroke(SceneRenderer.GHOST_EDGE, LineKind.DOTTED))
}

/** A small arrow on the ground pointing at the front, with its word, so a turned sketch can still be read. */
internal fun SceneRenderer.frontMarker(label: TextLayoutResult) {
    val laid = motion.ground
    if (laid <= 0f) return
    val mesh = frame.mesh
    val z = mesh.halfDepth + MARKER_DISTANCE
    val tip = frame.project(Vec3(0f, 0f, z - MARKER_LENGTH))
    val arrow =
        pathOf(listOf(tip, frame.project(Vec3(-MARKER_HALF, 0f, z)), frame.project(Vec3(MARKER_HALF, 0f, z))))
    scope.drawPath(arrow, paint.label.faded(MARKER_STRENGTH * laid))
    val anchor = frame.project(Vec3(0f, 0f, z + MARKER_LABEL_GAP))
    scope.drawText(
        label,
        alpha = laid,
        topLeft =
            anchor.toOffset().minus(
                androidx.compose.ui.geometry
                    .Offset(label.size.width / 2f, 0f),
            ),
    )
}

/** A question mark on the front of the outline when the number of storeys is unknown: the outline is a placeholder. */
internal fun SceneRenderer.unknownStoreysMark(mark: TextLayoutResult) {
    val risen = frame.pose.height
    if (risen <= 0f) return
    val center = frame.project(Vec3(0f, risen / 2f, frame.mesh.halfDepth))
    scope.drawText(
        mark,
        topLeft =
            center.toOffset().minus(
                androidx.compose.ui.geometry.Offset(
                    mark.size.width / 2f,
                    mark.size.height / 2f,
                ),
            ),
    )
}

/** The words beside the block below the ground: it is drawn, and it was not seen. */
internal fun SceneRenderer.foundationLabel(label: TextLayoutResult) {
    val laid = motion.ground
    if (laid <= 0f) return
    val mesh = frame.mesh
    // Under the corner of the block that is nearest to the viewer, so the words stay beside it at any angle.
    val nearest =
        listOf(
            -mesh.halfWidth to mesh.halfDepth,
            mesh.halfWidth to mesh.halfDepth,
            mesh.halfWidth to -mesh.halfDepth,
            -mesh.halfWidth to -mesh.halfDepth,
        ).map { (x, z) -> frame.project(Vec3(x, -SceneMesh.FOUNDATION_DEPTH, z)) }
            .maxBy { it.y }
    val left = (nearest.x - label.size.width / 2f).coerceIn(0f, maxOf(0f, frame.width - label.size.width))
    scope.drawText(
        label,
        alpha = laid,
        topLeft =
            androidx.compose.ui.geometry
                .Offset(left, nearest.y + LABEL_GAP * dp),
    )
}

private const val GROUND_FILL = 0.72f
private const val GRID_LINE = 0.8f
private const val GRID_TOLERANCE = 0.001f
private const val SHADOW_UNSEEN = 0.3f
private const val SHADOW_RIM = 0.35f
private const val SHADOW_RIM_WIDTH = 7f
private const val SLOPE_LINES = 4
private const val SLOPE_RUN = 0.5f
private const val SLOPE_FALL = 0.7f
private const val PIT_GAP = 0.12f
private const val PIT_WIDTH = 0.8f
private const val PIT_SPAN = 0.7f
private const val PIT_DEPTH = 0.4f
private const val PIT_FILL = 0.35f
private const val MARKER_DISTANCE = 0.75f
private const val MARKER_LENGTH = 0.3f
private const val MARKER_HALF = 0.14f
private const val MARKER_LABEL_GAP = 0.08f
private const val MARKER_STRENGTH = 0.7f
private const val LABEL_GAP = 4f
