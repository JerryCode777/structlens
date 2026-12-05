package io.github.jerrycode777.structlens.features.game.scene3d

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingRun
import io.github.jerrycode777.structlens.core.game.BuildingRunStep
import io.github.jerrycode777.structlens.core.game.RunPhase
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.building.scene3d.BspNode
import io.github.jerrycode777.structlens.features.building.scene3d.CameraPose
import io.github.jerrycode777.structlens.features.building.scene3d.MeshPoly
import io.github.jerrycode777.structlens.features.building.scene3d.Viewpoint
import io.github.jerrycode777.structlens.features.game.ClientLook
import io.github.jerrycode777.structlens.features.game.FALL_STEP_SECONDS
import io.github.jerrycode777.structlens.features.game.GameColors
import io.github.jerrycode777.structlens.features.game.GameIcon
import io.github.jerrycode777.structlens.features.game.GameIconButton
import io.github.jerrycode777.structlens.features.game.GameType
import io.github.jerrycode777.structlens.features.game.building.BuildingPlayback
import io.github.jerrycode777.structlens.features.game.gameColors
import io.github.jerrycode777.structlens.features.game.ofUse
import io.github.jerrycode777.structlens.features.game.signboard
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.game_3d_fit
import io.github.jerrycode777.structlens.resources.game_3d_zoom_in
import io.github.jerrycode777.structlens.resources.game_3d_zoom_out
import io.github.jerrycode777.structlens.resources.game_exaggerated
import io.github.jerrycode777.structlens.resources.game_fall_note
import io.github.jerrycode777.structlens.resources.game_finished_note
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

internal const val GAME_VIEW_3D_TAG = "game-view-3d"

/** Where the game's building is looked at from: turned, raised and how near, the target being the middle of the scene. */
internal data class GameCamera(
    val yaw: Float = CameraPose.DEFAULT_YAW,
    /** A little above the building, looking a little down at it: it reads as a building, not a plan. */
    val pitch: Float = START_PITCH,
    /** How near, as a share of the distance that fits the whole scene: above 1 is nearer. */
    val zoom: Float = 1f,
) {
    /** The camera turned by a drag of [dx], [dy] pixels on a picture [height] pixels tall. */
    fun turned(
        dx: Float,
        dy: Float,
        height: Float,
    ): GameCamera {
        val perPixel = TURN_PER_HEIGHT / height.coerceAtLeast(1f)
        return copy(
            yaw = yaw - dx * perPixel,
            pitch = (pitch + dy * perPixel).coerceIn(CameraPose.MIN_PITCH, CameraPose.MAX_PITCH),
        )
    }

    /** The camera nearer by [factor], within its limits. */
    fun zoomed(factor: Float): GameCamera = copy(zoom = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM))

    companion object {
        const val MIN_ZOOM = 0.5f
        const val MAX_ZOOM = 4f
        private const val TURN_PER_HEIGHT = 3f
        const val START_PITCH = 0.1f
    }
}

/**
 * The game's building in three dimensions: turned by a drag, brought nearer by a pinch or the wheel,
 * and a part chosen by a tap, which [onSelect] hands on so that the plan and the elevation choose the
 * same part. [selectedPartId] is drawn with a coral outline.
 *
 * After a test, [useOf] gives how hard each part worked, and the part is drawn in the game's colours
 * for that, on its material; [broken] parts are drawn faint. Nothing here judges anything: it draws
 * what the engine measured.
 *
 * @param modifier sizes the view; it has no size of its own.
 * @param camera where it is looked at from; the caller keeps it so that it survives a new mesh.
 * @param description what the picture shows, for whoever does not see it.
 */
@Composable
internal fun GameView3D(
    mesh: GameMesh,
    camera: GameCamera,
    onCamera: (GameCamera) -> Unit,
    selectedPartId: String?,
    onSelect: (String?) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    useOf: (String) -> Float? = { null },
    broken: Set<String> = emptySet(),
    wind: Wind3D? = null,
) {
    val current by androidx.compose.runtime.rememberUpdatedState(camera)
    val blowing by androidx.compose.runtime.rememberUpdatedState(wind)
    GameView3D(mesh, { current }, onCamera, selectedPartId, onSelect, description, modifier, useOf, broken, { blowing })
}

/**
 * As the [GameView3D] above, with the camera and the wind read only while drawing: turning the
 * building or a gust redraws the picture and recomposes nothing, which is what keeps a drag smooth on
 * a tablet. While a finger is down the faces are drawn without their outlines, which halves the work of
 * a frame; they come back when it lifts.
 */
@Composable
internal fun GameView3D(
    mesh: GameMesh,
    cameraOf: () -> GameCamera,
    onCamera: (GameCamera) -> Unit,
    selectedPartId: String?,
    onSelect: (String?) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    useOf: (String) -> Float? = { null },
    broken: Set<String> = emptySet(),
    windOf: () -> Wind3D? = { null },
) {
    val colors = gameColors()
    val viewpoint = remember { Viewpoint() }
    val painter = remember { GamePainter() }
    // The picture's size, kept for the gestures; not state, as nothing is composed from it.
    val size = remember { floatArrayOf(0f, 0f) }
    val moving = remember { mutableStateOf(false) }
    // The gestures outlive a new mesh: they read the one now shown.
    val shown by androidx.compose.runtime.rememberUpdatedState(mesh)
    val turn by androidx.compose.runtime.rememberUpdatedState(onCamera)
    val choose by androidx.compose.runtime.rememberUpdatedState(onSelect)
    val cameraNow by androidx.compose.runtime.rememberUpdatedState(cameraOf)
    Canvas(
        modifier
            .testTag(GAME_VIEW_3D_TAG)
            // A layer of its own, clipped to the view: a building brought near never covers the tray or the
            // notice beside it, and a frame of a drag redraws this layer alone, not the screen around it.
            .clipToBounds()
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                // Whether a finger is down, watched after everything else has seen the event.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                    moving.value = true
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                    } while (event.changes.any { it.pressed })
                    moving.value = false
                }
            }.pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    var next = cameraNow().turned(pan.x, pan.y, size[1])
                    if (zoom != 1f) next = next.zoomed(zoom)
                    turn(next)
                }
            }.pointerInput(Unit) {
                // The wheel brings the building nearer or takes it away, a step for each notch.
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type != PointerEventType.Scroll) continue
                        val notches = event.changes.sumOf { it.scrollDelta.y.toDouble() }.toFloat()
                        if (notches != 0f) {
                            turn(cameraNow().zoomed(if (notches < 0) WHEEL_STEP else 1f / WHEEL_STEP))
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
            }.pointerInput(Unit) {
                detectTapGestures { at ->
                    place(viewpoint, shown.scene, cameraNow(), size[0], size[1])
                    choose(pick(shown, viewpoint, at.x, at.y))
                }
            },
    ) {
        size[0] = this.size.width
        size[1] = this.size.height
        val camera = cameraOf()
        val wind = windOf()
        place(viewpoint, mesh.scene, camera, this.size.width, this.size.height)
        drawWorld(viewpoint, mesh.scene, camera, colors)
        // The wind's streaks behind the building, the building, then those in front of it.
        if (wind != null) drawStreaks(viewpoint, mesh.scene, wind, behind = true, colors.ink)
        painter.draw(this, mesh, viewpoint, colors, selectedPartId, useOf, broken, wind, outlines = !moving.value)
        if (wind != null) drawStreaks(viewpoint, mesh.scene, wind, behind = false, colors.ink)
    }
}

/**
 * Sets [viewpoint] for [camera] on a picture of [width] × [height]. At zoom 1 what the scene frames, its
 * building, fills the picture with a little room around it, seen from where the camera turns.
 */
internal fun place(
    viewpoint: Viewpoint,
    scene: GameScene,
    camera: GameCamera,
    width: Float,
    height: Float,
) {
    // First the distance at which a sphere round what is framed fits the narrower side of the picture;
    // then nearer or farther until its picture fills the picture, which a sphere leaves too small.
    val narrower = min(width, height).coerceAtLeast(1f)
    val halfAngle = CameraPose.FIELD_OF_VIEW / 2 * (narrower / height.coerceAtLeast(1f))
    var fits = scene.radius / tan(halfAngle).coerceAtLeast(MIN_TAN) * FIT_MARGIN
    val nearest = scene.radius * NEAREST
    // Where the middle of the target stands down the picture: moved so that the building's picture,
    // which perspective pushes off the middle, is centred.
    var middle = height / 2f
    repeat(FIT_ROUNDS) {
        set(viewpoint, scene, camera, max(fits, nearest), width, height, middle)
        var left = Float.MAX_VALUE
        var right = -Float.MAX_VALUE
        var top = Float.MAX_VALUE
        var bottom = -Float.MAX_VALUE
        for (point in scene.framed) {
            if (viewpoint.depth(point.x, point.y, point.z) <= 0f) return@repeat
            val x = viewpoint.screenX(point.x, point.y, point.z)
            val y = viewpoint.screenY(point.x, point.y, point.z)
            left = min(left, x)
            right = max(right, x)
            top = min(top, y)
            bottom = max(bottom, y)
        }
        val share = max((right - left) / (width * FILL), (bottom - top) / (height * FILL))
        if (share > 0f) fits *= share
        middle += height / 2f - (top + bottom) / 2f
    }
    set(viewpoint, scene, camera, max(fits / camera.zoom, nearest), width, height, middle)
}

private fun set(
    viewpoint: Viewpoint,
    scene: GameScene,
    camera: GameCamera,
    distance: Float,
    width: Float,
    height: Float,
    middle: Float,
) {
    viewpoint.set(
        yaw = camera.yaw,
        pitch = camera.pitch,
        distance = distance,
        targetX = scene.centre.x,
        targetY = scene.centre.y,
        targetZ = scene.centre.z,
        width = width,
        height = height,
        middle = middle,
    )
}

/**
 * The world behind the building, drawn first and flat: the sky from its top colour down to the horizon,
 * the sun, two rows of hills on the horizon that turn as the camera turns, and the grass from the horizon
 * down, which is the ground the site is cut into. The horizon is where a far point at the eye's height
 * lands, so it stays true as the camera tilts.
 */
internal fun DrawScope.drawWorld(
    viewpoint: Viewpoint,
    scene: GameScene,
    camera: GameCamera,
    colors: GameColors,
) {
    val dx = scene.centre.x - viewpoint.eyeX
    val dz = scene.centre.z - viewpoint.eyeZ
    val flat = sqrt(dx * dx + dz * dz).coerceAtLeast(MIN_TAN)
    val farX = viewpoint.eyeX + dx / flat * FAR
    val farZ = viewpoint.eyeZ + dz / flat * FAR
    val horizon =
        if (viewpoint.depth(farX, viewpoint.eyeY, farZ) > 0f) {
            viewpoint.screenY(farX, viewpoint.eyeY, farZ)
        } else {
            0f
        }.coerceIn(-size.height, size.height * 2)
    val skyLow = horizon.coerceIn(0f, size.height)
    if (skyLow > 0f) {
        drawRect(
            Brush.verticalGradient(listOf(colors.skyTop, colors.skyBottom), 0f, skyLow.coerceAtLeast(1f)),
            size = Size(size.width, skyLow),
        )
        val unit = min(size.width, size.height)
        drawCircle(
            colors.sun,
            unit * SUN,
            Offset(
                size.width * SUN_ACROSS,
                (horizon * SUN_UP).coerceAtLeast(unit * SUN * 1.5f),
            ),
        )
        // The hills slide as the camera turns, a whole picture's width for a quarter turn.
        val slide = camera.yaw / (PI.toFloat() / 2) * size.width
        hills(horizon, unit * HILL_FAR, slide * HALF, colors.hillFar, FAR_WAVE)
        hills(horizon, unit * HILL_NEAR, slide, colors.hillNear, NEAR_WAVE)
    }
    if (horizon < size.height) {
        val from = horizon.coerceAtLeast(0f)
        drawRect(
            Brush.verticalGradient(listOf(lerp(colors.grass, colors.skyBottom, HAZE), colors.grass), from, size.height),
            topLeft = Offset(0f, from),
            size = Size(size.width, size.height - from),
        )
    }
}

/** The path the hills are drawn in, made once and redrawn every frame. */
private val hillPath = Path()

/** A row of soft hills standing on [horizon], [tall] at most, slid sideways by [slide]. */
private fun DrawScope.hills(
    horizon: Float,
    tall: Float,
    slide: Float,
    colour: Color,
    wave: Float,
) {
    val path = hillPath
    path.reset()
    path.moveTo(0f, horizon)
    val step = max(size.width / HILL_STEPS, 4f)
    var x = 0f
    val span = size.width * wave
    while (x <= size.width + step) {
        val at = (x + slide) / span * 2 * PI.toFloat()
        val rise = (sin(at) * HALF + HALF) * 0.65f + (sin(at * 2.3f + 1f) * HALF + HALF) * 0.35f
        path.lineTo(x, horizon - tall * (HILL_BASE + (1f - HILL_BASE) * rise))
        x += step
    }
    path.lineTo(size.width, horizon)
    path.close()
    drawPath(path, colour)
}

/**
 * The part under the point ([x], [y]) of the picture: the nearest polygon whose picture holds the
 * point, found by walking the tree from the eye outwards, through glass. Null for the sky, the ground and furniture.
 */
internal fun pick(
    mesh: GameMesh,
    viewpoint: Viewpoint,
    x: Float,
    y: Float,
): String? {
    val buffer = FloatArray(MAX_CORNERS * 2)
    var hit: MeshPoly? = null

    fun visit(node: BspNode?) {
        if (node == null || hit != null) return
        val side = node.nx * viewpoint.eyeX + node.ny * viewpoint.eyeY + node.nz * viewpoint.eyeZ - node.d
        // Nearest first: the side the eye is on, then the polygons of the plane, then the far side.
        val near = if (side >= 0f) node.front else node.back
        val far = if (side >= 0f) node.back else node.front
        visit(near)
        if (hit != null) return
        for (poly in node.polys) {
            if (!facesEye(poly, viewpoint)) continue
            // Glass is seen through, and tapped through, to the part behind it; so is what finishes a building.
            if (mesh.scene.solids
                    .getOrNull(poly.group)
                    ?.kind
                    ?.let { it == SolidKind.GLASS || isFinishing(it) } == true
            ) {
                continue
            }
            val count = viewpoint.projectClipped(poly.xyz, poly.size, buffer)
            if (count >= 3 && contains(buffer, count, x, y)) {
                hit = poly
                return
            }
        }
        visit(far)
    }
    visit(mesh.tree)
    val group = hit?.group ?: return null
    return mesh.scene.solids
        .getOrNull(group)
        ?.partId
}

/** True for what finishes a building that passed: its rooms, their walls and roof, and the client. */
internal fun isFinishing(kind: SolidKind): Boolean =
    kind == SolidKind.FINISH || kind == SolidKind.ENCLOSURE || kind == SolidKind.FIGURE

/** The middle of [solid]'s corners. */
internal fun middleOf(solid: GameSolid): P3 {
    val corners =
        when (solid) {
            is GameSolid.Panel -> solid.corners
            is GameSolid.Block -> solid.corners.map { P3(it.x, (solid.y0 + solid.y1) / 2, it.z) }
            is GameSolid.Bar -> listOf(solid.a, solid.b)
        }
    return P3(
        corners.sumOf { it.x.toDouble() }.toFloat() / corners.size,
        corners.sumOf { it.y.toDouble() }.toFloat() / corners.size,
        corners.sumOf { it.z.toDouble() }.toFloat() / corners.size,
    )
}

/**
 * True when [solid], a wall or the roof of the room the camera looks into, stands between the eye and
 * the middle of that room: it is then drawn faint, so the room is seen.
 */
internal fun hidesTheRoom(
    solid: GameSolid,
    viewpoint: Viewpoint,
): Boolean {
    val room = solid.room ?: return false
    return hidesTheRoom(middleOf(solid), room, viewpoint)
}

/** True when a wall whose middle is [middle] stands on the eye's side of the [room] it closes. */
internal fun hidesTheRoom(
    middle: P3,
    room: P3,
    viewpoint: Viewpoint,
): Boolean {
    val cx = middle.x - room.x
    val cy = middle.y - room.y
    val cz = middle.z - room.z
    val ex = viewpoint.eyeX - room.x
    val ey = viewpoint.eyeY - room.y
    val ez = viewpoint.eyeZ - room.z
    // On the eye's side of the room, along the way out from its middle.
    val length = sqrt(cx * cx + cy * cy + cz * cz).coerceAtLeast(MIN_TAN)
    return (cx * ex + cy * ey + cz * ez) / length > length
}

/** True for what stands around the site only to dress it: the tree and the flag. */
internal fun isScenery(kind: SolidKind): Boolean =
    kind == SolidKind.TRUNK || kind == SolidKind.CROWN || kind == SolidKind.FLAG

/** True when [poly] is nearer the eye than the nearest corner of what [scene] frames. */
internal fun nearerThanBuilding(
    poly: MeshPoly,
    scene: GameScene,
    viewpoint: Viewpoint,
): Boolean {
    val nearest = scene.framed.minOf { viewpoint.depth(it.x, it.y, it.z) }
    return viewpoint.depth(poly.xyz[0], poly.xyz[1], poly.xyz[2]) < nearest
}

/** True when the polygon's outer side is turned towards the eye. */
private fun facesEye(
    poly: MeshPoly,
    viewpoint: Viewpoint,
): Boolean = poly.nx * viewpoint.eyeX + poly.ny * viewpoint.eyeY + poly.nz * viewpoint.eyeZ - poly.d > 0f

/** True when ([x], [y]) is inside the polygon of [count] points in [points], two numbers each. */
private fun contains(
    points: FloatArray,
    count: Int,
    x: Float,
    y: Float,
): Boolean {
    var inside = false
    var j = count - 1
    for (i in 0 until count) {
        val xi = points[2 * i]
        val yi = points[2 * i + 1]
        val xj = points[2 * j]
        val yj = points[2 * j + 1]
        if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
        j = i
    }
    return inside
}

/**
 * Draws a [GameMesh] from the back to the front, every polygon that faces the eye filled, with its edges
 * in the game's ink. Where the platform can, the whole frame is one list of triangles drawn in one call
 * ([TriangleBatch]); elsewhere each polygon is a path. One instance keeps its buffers from frame to frame.
 */
internal class GamePainter {
    private val buffer = FloatArray(MAX_CORNERS * 2)
    private val path = Path()
    private val batch = TriangleBatch()

    // Each face's colour depends on the mesh, the test and the theme, not on where the camera is: worked
    // out once and kept, so a frame of a drag does no colour arithmetic.
    private var paintedMesh: GameMesh? = null
    private var paintedUses: ((String) -> Float?)? = null
    private var paintedColors: GameColors? = null
    private val fills = HashMap<MeshPoly, Color>()

    /** Where the middle of each wall or roof of the client's room is, by face: what the cut-away measures. */
    private val middles = HashMap<MeshPoly, P3>()

    /** The corners of a polygon of the scenery as the wind has moved them, for this frame only. */
    private val blown = FloatArray(MAX_CORNERS * 3)

    private val edgePath = Path()

    /** The edges of [poly] marked as edges of the building, as separate strokes from the projected points. */
    private fun edgesOf(
        poly: MeshPoly,
        count: Int,
    ): Path {
        edgePath.reset()
        for (index in 0 until count) {
            if (poly.edges and (1 shl index) == 0) continue
            val next = (index + 1) % count
            edgePath.moveTo(buffer[2 * index], buffer[2 * index + 1])
            edgePath.lineTo(buffer[2 * next], buffer[2 * next + 1])
        }
        return edgePath
    }

    /** How many polygons the last frame drew: for tests and for the budget. */
    var drawn = 0
        private set

    /** How many triangle corners the last frame handed over in its one call: for tests. */
    val corners: Int get() = batch.count

    fun draw(
        scope: DrawScope,
        mesh: GameMesh,
        viewpoint: Viewpoint,
        colors: GameColors,
        selectedPartId: String?,
        useOf: (String) -> Float?,
        broken: Set<String>,
        wind: Wind3D? = null,
        outlines: Boolean = true,
        triangles: Boolean = canDrawTriangles,
    ) {
        drawn = 0
        batch.clear()
        if (paintedMesh !== mesh || paintedUses !== useOf || paintedColors != colors) {
            fills.clear()
            middles.clear()
            paintedMesh = mesh
            paintedUses = useOf
            paintedColors = colors
        }
        val edgeWidth = EDGE_WIDTH * scope.density
        val selectedWidth = SELECTED_WIDTH * scope.density
        // The nearest corner of the building, once a frame: what the tree and the flag are measured against.
        val nearest = mesh.scene.framed.minOfOrNull { viewpoint.depth(it.x, it.y, it.z) } ?: 0f
        val edge = Stroke(width = EDGE_WIDTH * scope.density, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val selectedEdge =
            Stroke(width = SELECTED_WIDTH * scope.density, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun visit(node: BspNode?) {
            if (node == null) return
            val side = node.nx * viewpoint.eyeX + node.ny * viewpoint.eyeY + node.nz * viewpoint.eyeZ - node.d
            // Farthest first: what is behind the plane from the eye, then the plane, then what is in front.
            val far = if (side >= 0f) node.back else node.front
            val near = if (side >= 0f) node.front else node.back
            visit(far)
            for (poly in node.polys) {
                if (!facesEye(poly, viewpoint)) continue
                val solid = mesh.scene.solids.getOrNull(poly.group)
                val corners = if (wind != null && solid != null) blownBy(poly, solid, wind) else poly.xyz
                val count = viewpoint.projectClipped(corners, poly.size, buffer)
                if (count < 3) continue
                if (!triangles) {
                    path.reset()
                    path.moveTo(buffer[0], buffer[1])
                    for (index in 1 until count) path.lineTo(buffer[2 * index], buffer[2 * index + 1])
                    path.close()
                }
                val part = solid?.partId
                val faint = part != null && part in broken
                // The tree and the flag, when the camera has come round to their side, stand between it and
                // the building: there they are only a faint shape, so they do not fill the picture's edge.
                val inTheWay =
                    solid != null && isScenery(solid.kind) &&
                        viewpoint.depth(poly.xyz[0], poly.xyz[1], poly.xyz[2]) < nearest
                // The walls and roof of the client's room that face the eye are drawn faint: a cut-away, so she is seen.
                val room = solid?.room
                val cutAway =
                    room != null &&
                        hidesTheRoom(middles.getOrPut(poly) { middleOf(solid) }, room, viewpoint)
                val alpha =
                    when {
                        cutAway -> CUT_AWAY_ALPHA
                        inTheWay -> SCENERY_NEAR_ALPHA
                        faint -> BROKEN_ALPHA
                        else -> 1f
                    }
                val colour = fills.getOrPut(poly) { fill(poly, solid, colors, part?.let(useOf)) }
                if (triangles) {
                    batch.polygon(buffer, count, colour.copy(alpha = colour.alpha * alpha).toArgb())
                } else {
                    scope.drawPath(path, colour, alpha = alpha)
                }
                val selected = part != null && part == selectedPartId
                drawn++
                // While the building is turned, only the chosen part keeps its outline.
                if (!outlines && !selected) continue
                // Only the edges of the building get a line: not the seams the tree cut into a face. A face
                // cut by the eye's near plane has lost its edge order and is outlined whole.
                if (triangles) {
                    val ink =
                        if (selected) {
                            colors.action
                        } else {
                            colors.ink.copy(
                                alpha =
                                    colors.ink.alpha * alpha * EDGE_ALPHA,
                            )
                        }
                    val argb = ink.toArgb()
                    val width = if (selected) selectedWidth else edgeWidth
                    val whole = count != poly.size
                    for (index in 0 until count) {
                        if (!whole && poly.edges and (1 shl index) == 0) continue
                        val next = (index + 1) % count
                        batch.line(
                            buffer[2 * index],
                            buffer[2 * index + 1],
                            buffer[2 * next],
                            buffer[2 * next + 1],
                            width,
                            argb,
                        )
                    }
                    continue
                }
                val lines = if (count == poly.size) edgesOf(poly, count) else path
                scope.drawPath(
                    lines,
                    if (selected) colors.action else colors.ink,
                    alpha = if (selected) 1f else alpha * EDGE_ALPHA,
                    style = if (selected) selectedEdge else edge,
                )
            }
            visit(near)
        }
        visit(mesh.tree)
        if (triangles) scope.drawTriangles(batch)
    }

    /**
     * The corners of [poly] as [wind] moves them: the crown's and the flag's swayed, anything else as it
     * stands. The order of drawing stays the one worked out for them at rest; they move too little, and
     * stand too far from the building, for that to show.
     */
    private fun blownBy(
        poly: MeshPoly,
        solid: GameSolid,
        wind: Wind3D,
    ): FloatArray {
        if (solid.kind != SolidKind.CROWN && solid.kind != SolidKind.FLAG) return poly.xyz
        val pole = (solid as? GameSolid.Panel)?.corners?.firstOrNull()
        for (index in 0 until poly.size) {
            val moved =
                swayed(
                    solid.kind,
                    poly.xyz[3 * index],
                    poly.xyz[3 * index + 1],
                    poly.xyz[3 * index + 2],
                    wind,
                    pole?.x ?: 0f,
                    pole?.z ?: 0f,
                )
            blown[3 * index] = moved.x
            blown[3 * index + 1] = moved.y
            blown[3 * index + 2] = moved.z
        }
        return blown
    }
}

/**
 * The colour of one face: its material, lighter on top and darker on the sides turned from the
 * light, which is the game's one shading; after a test, warmed by how hard its part worked, on that
 * material, so the picture still reads without colour.
 */
private fun fill(
    poly: MeshPoly,
    solid: GameSolid?,
    colors: GameColors,
    use: Float?,
): Color {
    val kind = solid?.kind ?: SolidKind.SLAB
    val base =
        when (kind) {
            SolidKind.COLUMN, SolidKind.BEAM -> if (solid?.given == true) colors.given else colors.part

            SolidKind.BRACE -> colors.steel

            SolidKind.WALL -> colors.brick

            SolidKind.SLAB -> colors.slab

            SolidKind.FURNITURE -> colors.load

            // The site is cut into the grass: its top a little bare, its sides soil.
            SolidKind.GROUND -> if (poly.ny > TOP) lerp(colors.grass, colors.ground, SITE_BARE) else colors.ground

            SolidKind.FOOTING -> colors.foundation

            SolidKind.TRUNK -> TRUNK

            SolidKind.CROWN -> colors.grass

            SolidKind.FLAG -> colors.action

            SolidKind.FINISH, SolidKind.ENCLOSURE, SolidKind.FIGURE -> solid?.tint ?: colors.slab

            // The sky seen through it: light, and let through.
            SolidKind.GLASS -> return lerp(colors.skyBottom, Color.White, GLASS_SHINE).copy(alpha = GLASS_ALPHA)
        }
    val worked = if (use != null) colors.ofUse(use, base) else base
    return when {
        // The upper face: the lighter edge of the kit.
        poly.ny > TOP -> {
            if (use == null &&
                (kind == SolidKind.COLUMN || kind == SolidKind.BEAM)
            ) {
                colors.partLight
            } else {
                lerp(worked, Color.White, TOP_LIGHT)
            }
        }

        poly.ny < -TOP -> {
            lerp(worked, colors.ink, UNDER_SHADE)
        }

        // The sides: the one facing the light a little lighter than the one across from it.
        poly.nx * LIGHT_X + poly.nz * LIGHT_Z > 0f -> {
            worked
        }

        else -> {
            lerp(worked, colors.ink, SIDE_SHADE)
        }
    }
}

private const val MAX_CORNERS = 16
private const val FIT_MARGIN = 1.15f

/** How much of the picture's width or height the framed building takes at zoom 1. */
private const val FILL = 0.68f
private const val FIT_ROUNDS = 3
private const val FAR = 10_000f
private const val SUN = 0.06f
private const val SUN_ACROSS = 0.8f
private const val SUN_UP = 0.35f
private const val HILL_FAR = 0.09f
private const val HILL_NEAR = 0.05f
private const val HILL_BASE = 0.3f
private const val HILL_STEPS = 48f
private const val FAR_WAVE = 0.9f
private const val NEAR_WAVE = 0.55f
private const val HALF = 0.5f
private const val HAZE = 0.35f
private const val SITE_BARE = 0.35f
private val TRUNK = Color(0xFF8A5A3A)
private const val NEAREST = 1.2f
private const val MIN_TAN = 0.05f
private const val WHEEL_STEP = 1.12f
private const val TOP = 0.7f
private const val TOP_LIGHT = 0.18f
private const val UNDER_SHADE = 0.35f
private const val SIDE_SHADE = 0.16f
private const val LIGHT_X = 0.6f
private const val LIGHT_Z = 0.8f
private const val EDGE_WIDTH = 1.3f
private const val SELECTED_WIDTH = 3.5f
private const val EDGE_ALPHA = 0.85f
private const val BROKEN_ALPHA = 0.3f
private const val SCENERY_NEAR_ALPHA = 0.18f
private const val CUT_AWAY_ALPHA = 0.14f

/**
 * The building of a level of the game in three dimensions, as the player has built it: what the plan
 * and the elevation show, from any side. The mesh is made again only when the level, the build or
 * the run changes; turning and zooming only look at it again. The camera is kept here.
 *
 * After a test, [run] colours every part by the most of its strength it used and draws broken parts
 * faint; its final shape is drawn with its movement [exaggeration] times larger. Without a run, or
 * before the engine has steps to give, the building is drawn as built.
 *
 * While a wind step of a test plays, [windStep] is that step, and the view shows the wind blowing along
 * it, as strong as the step's share: streaks through the site, the crown leaning, the flag flapping; with
 * [reducedMotion], the same standing still. Decoration only, which changes no result.
 *
 * When [finished], the test passed and its playback is over: the building is shown finished, as its
 * client asked for it ([look], or else [finishedLookOf] its level), floor by floor from the ground up, with [client] in their room
 * and the camera easing in to see them there; with [reducedMotion], all at once. It says it is only for
 * show. Built again, or tested again, it goes back to its frame.
 *
 * @param selectedPartId the part chosen in the plan, the elevation or here: drawn outlined in coral.
 * @param onSelect the part tapped here, or null for a tap on nothing.
 * @param modifier sizes the view; it has no size of its own.
 */
@Composable
internal fun GameBuilding3D(
    level: BuildingLevel,
    build: BuildingBuild,
    selectedPartId: String?,
    onSelect: (String?) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    run: BuildingRun? = null,
    exaggeration: Float = 1f,
    reducedMotion: Boolean = false,
    windStep: BuildingRunStep? = null,
    finished: Boolean = false,
    client: ClientLook? = null,
    look: FinishedLook? = null,
) {
    // After a collapse the building comes down, for show only; with reduced motion it lies where it ends.
    val fall = remember(level, build, run) { BuildingFall.make(level, build, run) }
    var fell by remember(fall) { mutableStateOf(0) }
    LaunchedEffect(fall, reducedMotion) {
        if (fall == null) return@LaunchedEffect
        if (reducedMotion) {
            fall.settle()
            fell++
            return@LaunchedEffect
        }
        var last = withFrameNanos { it }
        var owed = 0f
        while (!fall.finished) {
            withFrameNanos { now ->
                owed += (now - last) / NANOS_A_SECOND
                last = now
            }
            while (owed >= FALL_STEP_SECONDS && !fall.finished) {
                fall.step()
                owed -= FALL_STEP_SECONDS
            }
            fell++
        }
    }
    // The wind of the step that plays: its own clock, from when the wind starts to blow.
    val windAxis = windStep?.direction?.takeIf { windStep.phase == RunPhase.WIND }
    var windSeconds by remember(windAxis) { mutableStateOf(0f) }
    LaunchedEffect(windAxis, reducedMotion) {
        if (windAxis == null || reducedMotion) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now -> windSeconds = (now - start) / NANOS_A_SECOND }
        }
    }
    // Read only while drawing, so a gust redraws the picture and recomposes nothing.
    val windShare = windStep?.wind?.toFloat() ?: 0f
    val windOf: () -> Wind3D? = {
        windAxis?.let { Wind3D(it, windShare, windSeconds, still = reducedMotion) }
    }
    // A building that passed, finished: the steps it appears in, and how far the camera has come in.
    val space =
        remember(level, build, finished, client, look) {
            if (finished) {
                finishedSpace(level, build, look ?: finishedLookOf(level.id), client ?: PLAIN_CLIENT)
            } else {
                null
            }
        }
    var shown by remember(space) { mutableStateOf(0) }
    var eased by remember(space) { mutableStateOf(0f) }
    // The camera is read while drawing and in the gestures, not while composing: turning recomposes nothing.
    val cameraState = remember(level.id) { mutableStateOf(GameCamera()) }
    var camera by cameraState
    LaunchedEffect(space, reducedMotion) {
        if (space == null) return@LaunchedEffect
        val from = camera
        val to = from.copy(pitch = REVEAL_PITCH, zoom = 1f)
        if (reducedMotion) {
            shown = space.steps
            eased = 1f
            camera = to
            return@LaunchedEffect
        }
        val start = withFrameNanos { it }
        while (shown < space.steps || eased < 1f) {
            withFrameNanos { now ->
                val seconds = (now - start) / NANOS_A_SECOND
                shown = (seconds / REVEAL_STEP_SECONDS).toInt().coerceAtMost(space.steps)
                eased = smooth((seconds - REVEAL_EASE_AFTER) / REVEAL_EASE_SECONDS)
                camera =
                    from.copy(
                        pitch = lerpFloat(from.pitch, to.pitch, eased),
                        zoom = lerpFloat(from.zoom, to.zoom, eased),
                    )
            }
        }
    }
    val built =
        remember(level, build, run, exaggeration, fell, windAxis, space, shown) {
            when {
                space != null -> buildGameMesh(finishedScene(level, build, space, shown))
                fall != null && fell > 0 -> buildGameMesh(fall.scene())
                else -> buildGameMesh(buildingScene(level, build, run, exaggeration, windAxis))
            }
        }
    // The camera eases from the whole building to the client's room: the same mesh, framed anew, made once
    // for each step of the ease and not again while it is turned.
    val mesh =
        remember(built, space, eased) {
            if (space != null && space.roomFocus.isNotEmpty() && eased > 0f) {
                GameMesh(
                    built.scene.copy(focus = blendFocus(envelopeOf(level), space.roomFocus, eased)),
                    built.tree,
                    built.polygons,
                )
            } else {
                built
            }
        }
    val uses = remember(run, space) { if (space != null) emptyMap() else usesOf(run) }
    val broken =
        remember(run) {
            run
                ?.breaks
                .orEmpty()
                .map { it.partId }
                .toSet()
        }
    val colors = gameColors()
    // The buttons recompose only when one of them turns on or off, not for every step of a drag.
    val canZoomIn by remember(cameraState) { derivedStateOf { cameraState.value.zoom < GameCamera.MAX_ZOOM } }
    val canZoomOut by remember(cameraState) { derivedStateOf { cameraState.value.zoom > GameCamera.MIN_ZOOM } }
    val moved by remember(cameraState) { derivedStateOf { cameraState.value != GameCamera() } }
    Box(modifier) {
        GameView3D(
            mesh = mesh,
            cameraOf = { cameraState.value },
            onCamera = { cameraState.value = it },
            selectedPartId = selectedPartId,
            onSelect = onSelect,
            description = description,
            modifier = Modifier.fillMaxSize(),
            useOf = { uses[it] },
            broken = broken,
            windOf = windOf,
        )
        // How much larger the movement is drawn than solved, said whenever it is: the shape is never passed off as real.
        if (run != null && exaggeration > 1f && space == null) {
            Text(
                text = stringResource(Res.string.game_exaggerated, exaggeration.roundToInt()),
                style = GameType.label(),
                color = colors.signText,
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(Spacing.Sm)
                        .testTag(GAME_3D_EXAGGERATED_TAG)
                        .signboard()
                        .padding(horizontal = Spacing.Sm, vertical = Spacing.Xxs),
            )
        }
        // The fall is decoration, and says so, as the frame's does.
        if (fall != null) {
            Text(
                text = stringResource(Res.string.game_fall_note),
                style = GameType.label(),
                color = colors.signText,
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(Spacing.Sm)
                        .padding(end = FALL_NOTE_ROOM)
                        .testTag(GAME_3D_FALL_NOTE_TAG)
                        .signboard()
                        .padding(horizontal = Spacing.Sm, vertical = Spacing.Xxs),
            )
        }
        // The finished space is decoration, and says so.
        if (space != null) {
            Text(
                text = stringResource(Res.string.game_finished_note),
                style = GameType.label(),
                color = colors.signText,
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(Spacing.Sm)
                        .padding(end = FALL_NOTE_ROOM)
                        .testTag(GAME_3D_FINISHED_NOTE_TAG)
                        .signboard()
                        .padding(horizontal = Spacing.Sm, vertical = Spacing.Xxs),
            )
        }
        // Nearer, farther, and back to the whole building, for those who cannot pinch or would rather not.
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
            modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.Sm),
        ) {
            GameIconButton(
                stringResource(Res.string.game_3d_zoom_in),
                GameIcon.ZOOM_IN,
                { camera = camera.zoomed(ZOOM_STEP) },
                enabled = canZoomIn,
            )
            GameIconButton(
                stringResource(Res.string.game_3d_zoom_out),
                GameIcon.ZOOM_OUT,
                { camera = camera.zoomed(1f / ZOOM_STEP) },
                enabled = canZoomOut,
            )
            GameIconButton(
                stringResource(Res.string.game_3d_fit),
                GameIcon.FIT,
                { camera = GameCamera() },
                enabled = moved,
            )
        }
    }
}

/**
 * How many times larger the 3D view draws the movement of [run]: exactly as many as the frame's
 * playback draws it, so the two views of one test never state different factors. One with no test, so a
 * building at rest is drawn as built.
 */
internal fun buildingExaggeration(run: BuildingRun?): Int = run?.let { BuildingPlayback(it).exaggeration } ?: 1

internal const val GAME_3D_EXAGGERATED_TAG = "game-3d-exaggerated"
internal const val GAME_3D_FALL_NOTE_TAG = "game-3d-fall-note"
internal const val GAME_3D_FINISHED_NOTE_TAG = "game-3d-finished-note"

/**
 * The scene of a building that passed, finished: its frame as built, standing still, without the
 * blocks that stood for its weight, and the first [shown] steps of [space].
 */
internal fun finishedScene(
    level: BuildingLevel,
    build: BuildingBuild,
    space: FinishedSpace,
    shown: Int,
): GameScene {
    val frame = buildingScene(level, build)
    val solids =
        frame.solids.filter { it.kind != SolidKind.FURNITURE } +
            space.pieces.filter { it.order < shown }.map { it.solid }
    return GameScene(solids, frame.focus)
}

/** What the camera frames [t] of the way from [from] to [to], point by point. */
internal fun blendFocus(
    from: List<P3>,
    to: List<P3>,
    t: Float,
): List<P3> =
    if (from.size != to.size) {
        to
    } else {
        from.zip(to) { a, b -> P3(lerpFloat(a.x, b.x, t), lerpFloat(a.y, b.y, t), lerpFloat(a.z, b.z, t)) }
    }

private fun lerpFloat(
    a: Float,
    b: Float,
    t: Float,
) = a + (b - a) * t

/** From 0 to 1, slow at both ends. */
private fun smooth(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3 - 2 * x)
}

/** A client with no face of their own, for a level without a story. */
private val PLAIN_CLIENT =
    ClientLook(
        skin = Color(0xFFC68A5E),
        hair = Color(0xFF3A2A22),
        shirt = Color(0xFF3E6FA8),
        hairStyle = 0,
        hat = 0,
    )
private const val REVEAL_PITCH = 0.32f
private const val REVEAL_STEP_SECONDS = 0.3f
private const val REVEAL_EASE_AFTER = 0.4f
private const val REVEAL_EASE_SECONDS = 1.4f
private const val NANOS_A_SECOND = 1_000_000_000f

/** Room kept clear on the right of the fall's note for the zoom buttons. */
private val FALL_NOTE_ROOM = 56.dp
private const val ZOOM_STEP = 1.25f

private const val GLASS_SHINE = 0.35f
private const val GLASS_ALPHA = 0.45f
