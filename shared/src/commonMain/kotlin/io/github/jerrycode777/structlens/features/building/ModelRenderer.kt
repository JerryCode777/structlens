package io.github.jerrycode777.structlens.features.building

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import io.github.jerrycode777.structlens.features.building.scene3d.CameraPose
import io.github.jerrycode777.structlens.features.building.scene3d.ModelFrame
import io.github.jerrycode777.structlens.features.building.scene3d.ModelMesh
import io.github.jerrycode777.structlens.features.building.scene3d.ModelPin
import io.github.jerrycode777.structlens.features.building.scene3d.Viewpoint
import io.github.jerrycode777.structlens.features.building.scene3d.place
import io.github.jerrycode777.structlens.features.building.scene3d.shownTop
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Everything that changes from one frame of the model to the next. One instance is filled again for each frame. */
internal class ModelMoment {
    var yaw = CameraPose.DEFAULT_YAW
    var pitch = CameraPose.DEFAULT_PITCH
    var zoom = 1f
    var panX = 0f
    var panY = 0f
    var panZ = 0f

    /** From 0, nothing built yet, to 1. */
    var build = 1f
    var explode = 0f
    var visibleLevels = 0f

    /** From 0, the model as it looks, to 1, only what carries it. */
    var structure = 0f

    /** The number of the selected finding, or -1. */
    var selectedNumber = -1

    /** Pixels per dp. */
    var density = 1f

    /** How much larger than usual the pins are drawn: more than 1 on a tablet, where they are seen from farther. */
    var pinScale = 1f

    /** How much of the top and of the bottom of the picture is covered by buttons and the legend, in pixels. */
    var insetTop = 0f
    var insetBottom = 0f

    /** How much of the width of the picture a legend beside the model covers, in pixels. */
    var insetSide = 0f
}

/** The words drawn on the picture, measured once. */
internal class ModelLabels(
    val front: TextLayoutResult?,
    /** The number of each pin, in the order of the pins. */
    val pinNumbers: List<TextLayoutResult>,
    /** The colours of each pin: its body and the number on it. */
    val pinColors: List<Pair<Color, Color>>,
    /** The name of each storey, from the ground up, shown beside it while the storeys are lifted apart. */
    val storeys: List<TextLayoutResult>,
)

/**
 * Paints the model. It owns the frame and every array and path it needs, so painting a frame
 * allocates nothing: the mesh is projected again, in place, and painted from the farthest polygon
 * to the nearest.
 */
internal class ModelRenderer(
    val mesh: ModelMesh,
    private val pins: List<ModelPin>,
) {
    val frame = ModelFrame(mesh)
    val view = Viewpoint()

    /** Where the head of each pin is on the picture, two numbers each; read to find the pin under a finger. */
    val pinHeads = FloatArray(2 * pins.size)

    /** The distance of the eye from what it looks at in the last frame, and pixels per unit there. */
    var distance = 1f
        private set

    private val path = Path()
    private val groundRadius = mesh.horizontalRadius * GROUND_REACH + GROUND_MARGIN
    private val disc = FloatArray(3 * DISC_POINTS)
    private val discBelow = FloatArray(3 * DISC_POINTS)

    /** Rings a little wider than the plate, painted faintly under it so its edge is soft. */
    private val halo = Array(HALO_RINGS) { FloatArray(3 * DISC_POINTS) }
    private val grid: FloatArray

    /** For each line of the grid, how much of its colour it keeps: less the farther it is from the building. */
    private val gridFade: FloatArray
    private var contactStroke = Stroke(1f)
    private var contactKey = 0f
    private val scratch3 = FloatArray(3 * SCRATCH_POINTS)
    private val scratch2 = FloatArray(2 * (SCRATCH_POINTS + 1))
    private val scratchBelow = FloatArray(2 * (DISC_POINTS + 1))
    private val scratchHalo = FloatArray(2 * (DISC_POINTS + 1))
    private val sky = FloatArray(SKY_NUMBERS * STARS)
    private var skyBrush: Brush? = null
    private var skyKey = 0L
    private var seam = Stroke(1f)
    private var rimStroke = Stroke(1f)
    private var areaStroke = Stroke(1f)
    private var edgeStroke = 1f
    private var dash: PathEffect? = null
    private var dashKey = 0f

    init {
        for (index in 0 until DISC_POINTS) {
            val angle = 2.0 * PI * index / DISC_POINTS
            // Walked so that the disc looks up.
            disc[3 * index] = groundRadius * cos(angle).toFloat()
            disc[3 * index + 1] = 0f
            disc[3 * index + 2] = -groundRadius * sin(angle).toFloat()
            discBelow[3 * index] = disc[3 * index]
            discBelow[3 * index + 1] = -GROUND_THICKNESS
            discBelow[3 * index + 2] = disc[3 * index + 2]
            for (ring in 0 until HALO_RINGS) {
                val wider = 1f + HALO_STEP * (ring + 1)
                halo[ring][3 * index] = disc[3 * index] * wider
                halo[ring][3 * index + 1] = -GROUND_THICKNESS
                halo[ring][3 * index + 2] = disc[3 * index + 2] * wider
            }
        }
        val lines = ArrayList<Float>()
        val fades = ArrayList<Float>()
        val reach = groundRadius * GRID_REACH
        // Squares of one metre when the owner declared lengths; otherwise a size that means nothing.
        val step = if (mesh.spec.toScale) METRE else GRID_STEP
        var at = 0f
        while (at < reach) {
            val half = sqrt(reach * reach - at * at)
            for (sign in if (at == 0f) listOf(1f) else listOf(1f, -1f)) {
                lines += listOf(at * sign, 0f, -half, at * sign, 0f, half)
                lines += listOf(-half, 0f, at * sign, half, 0f, at * sign)
                // Clear near the building, gone before the edge of the plate.
                val fade = (1f - (at / reach) * (at / reach)).coerceIn(0f, 1f)
                fades += fade
                fades += fade
            }
            at += step
        }
        grid = lines.toFloatArray()
        gridFade = fades.toFloatArray()
        // The same few clouds and stars every time: where they are is made up once, from a fixed seed.
        var seed = SKY_SEED
        for (index in sky.indices) {
            seed = (seed * LCG_A + LCG_C) and LCG_MASK
            sky[index] = (seed ushr LCG_SHIFT).toFloat() / LCG_RANGE
        }
    }

    /**
     * The distance from which the building fills most of the free area [width] by [freeHeight],
     * whichever way it is turned: a cylinder around it sets the width, so the size does not change
     * while the model turns. Upright only part of the cylinder's depth is counted, because the
     * building, unlike the ground it stands on, has to be large in the picture; its nearest corner
     * may then reach a little over the edge of the free area, which is still inside the picture.
     */
    private fun frameDistance(
        radius: Float,
        height: Float,
        pitch: Float,
        focal: Float,
        width: Float,
        freeHeight: Float,
    ): Float {
        val upright = height / 2f * cos(pitch) + radius * sin(pitch) * DEPTH_COUNTED
        val across = radius / (width.coerceAtLeast(1f) / 2f)
        return radius + focal * maxOf(across, upright / (freeHeight / 2f)) / FRAME_FILL
    }

    /** The pose of the camera for [moment] in a picture [width] by [height], and the layers placed for it. */
    fun prepare(
        moment: ModelMoment,
        width: Float,
        height: Float,
    ) {
        val top = mesh.shownTop(moment.explode, moment.visibleLevels)
        // The model sits in what the buttons and the legend leave free of the picture.
        val free = (height - moment.insetTop - moment.insetBottom).coerceAtLeast(height * MIN_FREE)
        val radius = mesh.horizontalRadius + FIT_APRON
        val focal = height / 2f / tan(CameraPose.FIELD_OF_VIEW / 2f)
        val fitted = frameDistance(radius, top, moment.pitch, focal, width - moment.insetSide, free)
        // Never so near that the eye is inside the building.
        distance = maxOf(fitted / moment.zoom, radius * NEAREST)
        // A legend beside the model takes the right of the picture: the model moves to the middle of
        // what is left, by looking at a point to the right of it.
        val aside = moment.insetSide / 2f * distance / focal
        view.set(
            yaw = moment.yaw,
            pitch = moment.pitch,
            distance = distance,
            targetX = moment.panX + aside * cos(moment.yaw),
            targetY = top * TARGET_HEIGHT + moment.panY,
            targetZ = moment.panZ - aside * sin(moment.yaw),
            width = width,
            height = height,
            middle = moment.insetTop + free / 2f,
        )
        frame.place(moment.build, moment.explode, moment.visibleLevels)
        frame.update(view)
    }

    fun draw(
        scope: DrawScope,
        moment: ModelMoment,
        colors: ModelColors,
        scenery: ModelScenery,
        labels: ModelLabels,
    ) {
        val size = scope.size
        if (size.width <= 0f || size.height <= 0f) return
        prepare(moment, size.width, size.height)
        val dp = moment.density
        if (dashKey != dp) {
            dashKey = dp
            dash = PathEffect.dashPathEffect(floatArrayOf(DASH_ON * dp, DASH_OFF * dp))
            seam = Stroke(width = SEAM_PX, join = StrokeJoin.Round)
            rimStroke = Stroke(dp)
            areaStroke = Stroke(width = AREA_LINE_DP * dp, pathEffect = dash)
            edgeStroke = EDGE_DP * dp
        }
        sky(scope, size, scenery)
        heavens(scope, size, scenery, moment, dp)
        // The ground appears first, before anything is built on it.
        val laid = (moment.build / GROUND_UNTIL).coerceIn(0f, 1f)
        ground(scope, scenery, dp, laid)
        if (mesh.spec.outlineKnown) {
            // Only a front the owner marked gets a street: an assumed front is not a fact about the site.
            if (mesh.spec.frontMarked) street(scope, scenery, laid, dp)
            shadow(scope, scenery, moment)
            contact(scope, scenery, moment)
            frontMarker(scope, scenery, labels, laid)
        }
        polygons(scope, moment, colors, dp)
        storeyNames(scope, moment, labels, dp)
        pins(scope, moment, labels, dp * moment.pinScale)
    }

    /** The name of each storey beside it, once the storeys are far enough apart to tell which is which. */
    private fun storeyNames(
        scope: DrawScope,
        moment: ModelMoment,
        labels: ModelLabels,
        dp: Float,
    ) {
        val shown = ((moment.explode - NAMES_FROM) / (1f - NAMES_FROM)).coerceIn(0f, 1f)
        if (shown <= 0f) return
        labels.storeys.forEachIndexed { storey, name ->
            val layer = 2 * storey + 1
            val alpha = shown * frame.alpha[layer] * frame.rise[layer]
            if (alpha <= 0f) return@forEachIndexed
            val y = frame.placed(layer, mesh.floorHeight(storey) + ModelMesh.STOREY_HEIGHT / 2f)
            val x = mesh.minX - NAME_GAP
            if (view.depth(x, y, mesh.maxZ) < Viewpoint.NEAR) return@forEachIndexed
            scope.drawText(
                name,
                alpha = alpha,
                topLeft =
                    Offset(
                        // Kept inside the picture, where a narrow screen would cut it off.
                        (
                            view.screenX(
                                x,
                                y,
                                mesh.maxZ,
                            ) - name.size.width - NAME_PAD_DP * dp
                        ).coerceAtLeast(NAME_PAD_DP * dp),
                        view.screenY(x, y, mesh.maxZ) - name.size.height / 2f,
                    ),
            )
        }
    }

    private fun sky(
        scope: DrawScope,
        size: Size,
        scenery: ModelScenery,
    ) {
        val key = size.height.toLong() * 2 + if (scenery.dark) 1 else 0
        if (skyBrush == null || skyKey != key) {
            skyKey = key
            skyBrush =
                Brush.verticalGradient(
                    0f to Color(scenery.skyTop),
                    SKY_HORIZON to Color(scenery.skyHorizon),
                    1f to Color(scenery.skyBottom),
                    endY = size.height,
                )
        }
        scope.drawRect(checkNotNull(skyBrush))
    }

    /**
     * A few clouds by day and stars by night, far behind the model. They drift a little as the
     * camera turns, which is what makes the model feel like it stands somewhere.
     */
    private fun heavens(
        scope: DrawScope,
        size: Size,
        scenery: ModelScenery,
        moment: ModelMoment,
        dp: Float,
    ) {
        val count = if (scenery.dark) STARS else CLOUDS
        for (index in 0 until count) {
            val at = index * SKY_NUMBERS
            // Slid sideways with the camera and wrapped round, so there is always sky ahead.
            val across = (sky[at] - moment.yaw * SKY_DRIFT).mod(SKY_WRAP) - (SKY_WRAP - 1f) / 2f
            val x = across * size.width
            if (scenery.dark) {
                val y = sky[at + 1] * size.height * STARS_DOWN_TO
                val alpha = STAR_FAINT + sky[at + 2] * (STAR_BRIGHT - STAR_FAINT)
                scope.drawCircle(
                    Color.White.copy(alpha = alpha),
                    (STAR_SMALL + sky[at + 2] * STAR_GROWTH) * dp,
                    Offset(x, y),
                )
            } else {
                val y = (CLOUDS_FROM + sky[at + 1] * CLOUDS_SPAN) * size.height
                val unit = (CLOUD_SMALL + sky[at + 2] * CLOUD_GROWTH) * dp
                val color = Color.White.copy(alpha = CLOUD_ALPHA)
                scope.drawRoundRect(
                    color,
                    Offset(x - 2f * unit, y),
                    Size(4f * unit, 0.9f * unit),
                    CornerRadius(0.45f * unit),
                )
                scope.drawRoundRect(
                    color,
                    Offset(x - 1.2f * unit, y - 0.6f * unit),
                    Size(1.9f * unit, 1.2f * unit),
                    CornerRadius(0.6f * unit),
                )
                scope.drawRoundRect(
                    color,
                    Offset(x, y - 0.3f * unit),
                    Size(1.4f * unit, 0.9f * unit),
                    CornerRadius(0.45f * unit),
                )
            }
        }
    }

    /** The round plate the model stands on, with its rim and a faint grid. */
    private fun ground(
        scope: DrawScope,
        scenery: ModelScenery,
        dp: Float,
        laid: Float,
    ) {
        if (laid <= 0f) return
        val above = view.projectClipped(disc, DISC_POINTS, scratch2)
        val below = view.projectClipped(discBelow, DISC_POINTS, scratchBelow)
        if (above < 3) return
        // A soft edge: wider rings under the plate, each fainter than the one before.
        for (ring in HALO_RINGS - 1 downTo 0) {
            val count = view.projectClipped(halo[ring], DISC_POINTS, scratchHalo)
            if (count < 3) continue
            path.rewind()
            trace(scratchHalo, count)
            scope.drawPath(path, Color(faded(scenery.groundRim, laid * HALO_ALPHA / (ring + 1))))
        }
        if (above == DISC_POINTS && below == DISC_POINTS) {
            // The rim: the plate below, and the band between its widest points and those of the plate above.
            var left = 0
            var right = 0
            for (index in 1 until DISC_POINTS) {
                if (scratch2[2 * index] < scratch2[2 * left]) left = index
                if (scratch2[2 * index] > scratch2[2 * right]) right = index
            }
            path.rewind()
            trace(scratchBelow, below)
            path.moveTo(scratch2[2 * left], scratch2[2 * left + 1])
            path.lineTo(scratch2[2 * right], scratch2[2 * right + 1])
            path.lineTo(scratchBelow[2 * right], scratchBelow[2 * right + 1])
            path.lineTo(scratchBelow[2 * left], scratchBelow[2 * left + 1])
            path.close()
            scope.drawPath(path, Color(faded(scenery.groundRim, laid)))
        }
        path.rewind()
        trace(scratch2, above)
        scope.drawPath(path, Color(faded(scenery.ground, laid)))
        scope.drawPath(path, Color(faded(scenery.groundEdge, laid * GROUND_EDGE_ALPHA)), style = rimStroke)
        for (index in 0 until grid.size / LINE) {
            val from = index * LINE
            val line = Color(faded(scenery.grid, laid * gridFade[index]))
            val a = view.depth(grid[from], grid[from + 1], grid[from + 2])
            val b = view.depth(grid[from + 3], grid[from + 4], grid[from + 5])
            if (a < Viewpoint.NEAR || b < Viewpoint.NEAR) continue
            scope.drawLine(
                line,
                Offset(view.screenX(grid[from], 0f, grid[from + 2]), view.screenY(grid[from], 0f, grid[from + 2])),
                Offset(
                    view.screenX(grid[from + 3], 0f, grid[from + 5]),
                    view.screenY(grid[from + 3], 0f, grid[from + 5]),
                ),
                strokeWidth = GRID_DP * dp,
            )
        }
    }

    /**
     * The shadow of the building on the ground: its outline pushed away from the sun by its
     * height. Painted a few times, each a little longer, so that it is dark at the foot of the
     * walls and soft where it ends, as a shadow is.
     */
    private fun shadow(
        scope: DrawScope,
        scenery: ModelScenery,
        moment: ModelMoment,
    ) {
        val height = mesh.height * moment.build
        if (height <= 0f) return
        val outline = mesh.floorOutline
        val count = outline.size
        if (count + 1 > SCRATCH_POINTS) return
        // A building nobody drew casts a faint shadow, so it does not look built.
        val strength =
            (if (mesh.spec.wallsKnown) 1f else SHADOW_GHOST) * (1f - SHADOW_EXPLODED * moment.explode) *
                (1f - SHADOW_STRUCTURE * moment.structure)
        val color = Color(faded(scenery.shadow, strength))
        for (pass in 0 until SHADOW_PASSES) {
            val reach = height * (1f + (pass - (SHADOW_PASSES - 1) / 2f) * SHADOW_SPREAD)
            val dx = -SUN_X / SUN_Y * reach
            val dz = -SUN_Z / SUN_Y * reach
            path.rewind()
            groundPolygon(0f, 0f)
            groundPolygon(dx, dz)
            for (edge in 0 until count) {
                val a = outline[edge]
                val b = outline[(edge + 1) % count]
                scratch3[0] = a.x
                scratch3[2] = a.z
                scratch3[3] = b.x
                scratch3[5] = b.z
                scratch3[6] = b.x + dx
                scratch3[8] = b.z + dz
                scratch3[9] = a.x + dx
                scratch3[11] = a.z + dz
                for (corner in 0 until QUAD) scratch3[3 * corner + 1] = SHADOW_HEIGHT
                addOriented(view.projectClipped(scratch3, QUAD, scratch2))
            }
            scope.drawPath(path, color)
        }
    }

    /**
     * Where the walls meet the ground the light does not reach: a dark line along the foot of the
     * building, wide and faint, then narrow and darker. It is what makes the building stand on the
     * ground instead of floating over it.
     */
    private fun contact(
        scope: DrawScope,
        scenery: ModelScenery,
        moment: ModelMoment,
    ) {
        if (!mesh.spec.wallsKnown || moment.build <= 0f) return
        val outline = mesh.floorOutline
        if (outline.size > SCRATCH_POINTS) return
        for (index in outline.indices) {
            scratch3[3 * index] = outline[index].x
            scratch3[3 * index + 1] = SHADOW_HEIGHT
            scratch3[3 * index + 2] = outline[index].z
        }
        val count = view.projectClipped(scratch3, outline.size, scratch2)
        if (count < 3) return
        val width = (CONTACT_REACH * view.focal / distance).coerceAtLeast(1f)
        // The stroke is made again only when the picture is zoomed, not for every frame.
        if (contactKey != width) {
            contactKey = width
            contactStroke = Stroke(width, join = StrokeJoin.Round)
        }
        path.rewind()
        trace(scratch2, count)
        val strength =
            moment.build * (1f - SHADOW_EXPLODED * moment.explode) * (1f - SHADOW_STRUCTURE * moment.structure)
        scope.drawPath(path, Color(faded(scenery.contact, strength)), style = contactStroke)
        scope.drawPath(path, Color(faded(scenery.contact, strength)), style = rimStroke)
    }

    /**
     * The street in front of the side the owner marked: a plain strip across the plate and the line
     * of its kerb. Nothing stands on it and nothing is beside it: where the street is was declared,
     * what is on it was not.
     */
    private fun street(
        scope: DrawScope,
        scenery: ModelScenery,
        laid: Float,
        dp: Float,
    ) {
        val near = mesh.maxZ + STREET_GAP
        val far = minOf(near + STREET_WIDTH, groundRadius * STREET_INSIDE)
        if (far - near < STREET_MIN || near >= groundRadius * STREET_INSIDE) return
        val reach = groundRadius * STREET_INSIDE
        val nearHalf = sqrt(reach * reach - near * near)
        val farHalf = sqrt(reach * reach - far * far)
        scratch3[0] = -nearHalf
        scratch3[2] = near
        scratch3[3] = nearHalf
        scratch3[5] = near
        scratch3[6] = farHalf
        scratch3[8] = far
        scratch3[9] = -farHalf
        scratch3[11] = far
        for (corner in 0 until QUAD) scratch3[3 * corner + 1] = SHADOW_HEIGHT / 2f
        val count = view.projectClipped(scratch3, QUAD, scratch2)
        if (count < 3) return
        path.rewind()
        trace(scratch2, count)
        scope.drawPath(path, Color(faded(scenery.street, laid * STREET_ALPHA)))
        if (view.depth(-nearHalf, 0f, near) < Viewpoint.NEAR || view.depth(nearHalf, 0f, near) < Viewpoint.NEAR) return
        scope.drawLine(
            Color(faded(scenery.kerb, laid * KERB_ALPHA)),
            Offset(view.screenX(-nearHalf, 0f, near), view.screenY(-nearHalf, 0f, near)),
            Offset(view.screenX(nearHalf, 0f, near), view.screenY(nearHalf, 0f, near)),
            strokeWidth = KERB_DP * dp,
        )
    }

    /** Adds the floor's outline, moved by ([dx], [dz]) on the ground, to the path. */
    private fun groundPolygon(
        dx: Float,
        dz: Float,
    ) {
        val outline = mesh.floorOutline
        for (index in outline.indices) {
            scratch3[3 * index] = outline[index].x + dx
            scratch3[3 * index + 1] = SHADOW_HEIGHT
            scratch3[3 * index + 2] = outline[index].z + dz
        }
        addOriented(view.projectClipped(scratch3, outline.size, scratch2))
    }

    /** Adds the polygon in the scratch array to the path, always walked the same way round, so overlaps add up. */
    private fun addOriented(count: Int) {
        if (count < 3) return
        var twice = 0f
        for (index in 0 until count) {
            val next = (index + 1) % count
            twice += scratch2[2 * index] * scratch2[2 * next + 1] - scratch2[2 * next] * scratch2[2 * index + 1]
        }
        if (twice >= 0f) {
            path.moveTo(scratch2[0], scratch2[1])
            for (index in 1 until count) path.lineTo(scratch2[2 * index], scratch2[2 * index + 1])
        } else {
            path.moveTo(scratch2[2 * (count - 1)], scratch2[2 * (count - 1) + 1])
            for (index in count - 2 downTo 0) path.lineTo(scratch2[2 * index], scratch2[2 * index + 1])
        }
        path.close()
    }

    /** An arrow on the ground that points at the front of the building, with its word. */
    private fun frontMarker(
        scope: DrawScope,
        scenery: ModelScenery,
        labels: ModelLabels,
        laid: Float,
    ) {
        val z = mesh.maxZ + MARKER_GAP
        val x = (mesh.minX + mesh.maxX) / 2f
        scratch3[0] = x
        scratch3[2] = z
        scratch3[3] = x + MARKER_HALF
        scratch3[5] = z + MARKER_LENGTH
        scratch3[6] = x
        scratch3[8] = z + MARKER_LENGTH * MARKER_NOTCH
        scratch3[9] = x - MARKER_HALF
        scratch3[11] = z + MARKER_LENGTH
        for (corner in 0 until QUAD) scratch3[3 * corner + 1] = SHADOW_HEIGHT
        val count = view.projectClipped(scratch3, QUAD, scratch2)
        if (count < 3) return
        path.rewind()
        trace(scratch2, count)
        scope.drawPath(path, Color(faded(withAlpha(scenery.marker, MARKER_ALPHA), laid)))
        val label = labels.front ?: return
        val at = z + MARKER_LENGTH + MARKER_LABEL_GAP
        if (view.depth(x, 0f, at) < Viewpoint.NEAR) return
        scope.drawText(
            label,
            alpha = laid,
            topLeft = Offset(view.screenX(x, 0f, at) - label.size.width / 2f, view.screenY(x, 0f, at)),
        )
    }

    private fun trace(
        points: FloatArray,
        count: Int,
    ) {
        path.moveTo(points[0], points[1])
        for (index in 1 until count) path.lineTo(points[2 * index], points[2 * index + 1])
        path.close()
    }

    private fun polygons(
        scope: DrawScope,
        moment: ModelMoment,
        colors: ModelColors,
        dp: Float,
    ) {
        val structure = moment.structure
        val points = frame.points
        // Courses only while a storey is tall enough on the picture for them not to turn to noise.
        val coursesFit =
            view.focal * ModelMesh.STOREY_HEIGHT / distance > COURSES_MIN_STOREY_DP * dp && structure < 0.5f
        for (drawn in 0 until frame.count) {
            val layer = frame.drawLayer[drawn]
            val poly = frame.drawPoly[drawn]
            val alpha = frame.alpha[layer]
            var fill = colors.fill[layer][poly]
            var edge = colors.edge[layer][poly]
            if (structure > 0f) {
                fill = mix(fill, colors.structureFill[layer][poly], structure)
                edge = mix(edge, colors.structureEdge[layer][poly], structure)
            }
            if (alpha < 1f) {
                fill = faded(fill, alpha)
                edge = faded(edge, alpha)
            }
            val fillAlpha = fill ushr 24
            val edgeAlpha = edge ushr 24
            if (fillAlpha == 0 && edgeAlpha == 0) continue
            val first = frame.pointStart[drawn]
            val end = frame.pointStart[drawn + 1]
            val bits = mesh.layers[layer].edges[poly]
            if (fillAlpha > 0) {
                path.rewind()
                path.moveTo(points[2 * first], points[2 * first + 1])
                for (corner in first + 1 until end) path.lineTo(points[2 * corner], points[2 * corner + 1])
                path.close()
                val color = Color(fill)
                scope.drawPath(path, color)
                // A hairline of the same colour closes the gap that smoothing leaves between two faces
                // that touch. Only where a face was cut: every other edge gets its own line.
                val every = (1 shl (end - first)) - 1
                val cut = (bits and every) != every || edgeAlpha < SEAM_EDGE_ALPHA
                if (fillAlpha == OPAQUE && cut) scope.drawPath(path, color, style = seam)
            }
            if (edgeAlpha == 0) continue
            val surface = mesh.layers[layer].surface[poly]
            if (coursesFit && colors.courses[layer] && alpha >= 1f) {
                val line = Color(faded(edge, COURSE_ALPHA))
                for (at in frame.lineStart[drawn] until frame.lineStart[drawn + 1]) {
                    scope.drawLine(
                        line,
                        Offset(frame.linePoints[4 * at], frame.linePoints[4 * at + 1]),
                        Offset(frame.linePoints[4 * at + 2], frame.linePoints[4 * at + 3]),
                        strokeWidth = COURSE_DP * dp,
                    )
                }
            }
            if (bits == 0) continue
            val color = Color(edge)
            val effect = if (surface.isGhost) dash else null
            for (corner in first until end) {
                if (bits and (1 shl (corner - first)) == 0) continue
                val next = if (corner + 1 == end) first else corner + 1
                scope.drawLine(
                    color,
                    Offset(points[2 * corner], points[2 * corner + 1]),
                    Offset(points[2 * next], points[2 * next + 1]),
                    strokeWidth = edgeStroke,
                    cap = StrokeCap.Round,
                    pathEffect = effect,
                )
            }
        }
    }

    /** The findings that have a place: the part they are about, tinted, and a numbered head on a stem above it. */
    private fun pins(
        scope: DrawScope,
        moment: ModelMoment,
        labels: ModelLabels,
        dp: Float,
    ) {
        val arrived = ((moment.build - PINS_FROM) / (1f - PINS_FROM)).coerceIn(0f, 1f)
        pins.forEachIndexed { index, pin ->
            pinHeads[2 * index] = Float.NaN
            pinHeads[2 * index + 1] = Float.NaN
            if (arrived <= 0f || frame.alpha[pin.layer] < PIN_LAYER_ALPHA) return@forEachIndexed
            val (body, onBody) = labels.pinColors[index]
            val selected = pin.number == moment.selectedNumber
            pin.area?.let { area ->
                for (corner in 0 until QUAD) {
                    scratch3[3 * corner] = area[3 * corner]
                    scratch3[3 * corner + 1] = frame.placed(pin.layer, area[3 * corner + 1])
                    scratch3[3 * corner + 2] = area[3 * corner + 2]
                }
                val count = view.projectClipped(scratch3, QUAD, scratch2)
                if (count >= 3) {
                    path.rewind()
                    trace(scratch2, count)
                    scope.drawPath(path, body.copy(alpha = arrived * if (selected) AREA_SELECTED else AREA_ALPHA))
                    scope.drawPath(
                        path,
                        body.copy(alpha = arrived),
                        style = areaStroke,
                    )
                }
            }
            val y = frame.placed(pin.layer, pin.y)
            if (view.depth(pin.x, y, pin.z) < Viewpoint.NEAR) return@forEachIndexed
            val footX = view.screenX(pin.x, y, pin.z)
            val footY = view.screenY(pin.x, y, pin.z)
            // A pin pops in: a little too large for a moment, then its own size.
            val pop = if (arrived < 1f) popped(arrived) else 1f
            val radius = PIN_RADIUS_DP * dp * pop * if (selected) PIN_SELECTED else 1f
            // It drops onto its place.
            val headY = footY - PIN_STEM_DP * dp - (1f - arrived) * PIN_DROP_DP * dp
            // A head that would cover another one steps aside; its stem still leads to its own place.
            var headX = footX
            val spacing = PIN_SPACING_DP * dp
            var step = 0
            while (step < MAX_PIN_STEPS && headTaken(index, headX, headY, spacing)) {
                step++
                headX = footX + spacing * ((step + 1) / 2) * if (step % 2 == 1) 1f else -1f
            }
            pinHeads[2 * index] = headX
            pinHeads[2 * index + 1] = headY
            scope.drawLine(
                body.copy(alpha = arrived),
                Offset(footX, footY),
                Offset(headX, headY),
                strokeWidth = PIN_STEM_LINE_DP * dp,
            )
            scope.drawCircle(body.copy(alpha = arrived), PIN_FOOT_DP * dp, Offset(footX, footY))
            if (selected) {
                scope.drawCircle(
                    body.copy(alpha = arrived * PIN_HALO),
                    radius + PIN_HALO_DP * dp,
                    Offset(headX, headY),
                )
            }
            scope.drawCircle(onBody.copy(alpha = arrived), radius + dp, Offset(headX, headY))
            scope.drawCircle(body.copy(alpha = arrived), radius, Offset(headX, headY))
            val number = labels.pinNumbers[index]
            scope.drawText(
                number,
                alpha = arrived,
                topLeft = Offset(headX - number.size.width / 2f, headY - number.size.height / 2f),
            )
        }
    }

    /** True when the head of a pin placed before pin [index] is within [spacing] of the point. */
    private fun headTaken(
        index: Int,
        x: Float,
        y: Float,
        spacing: Float,
    ): Boolean {
        for (other in 0 until index) {
            val otherX = pinHeads[2 * other]
            if (!otherX.isNaN() && hypot(otherX - x, pinHeads[2 * other + 1] - y) < spacing) return true
        }
        return false
    }

    /** The pin whose head is within [reach] pixels of the point, or -1. */
    fun pinAt(
        x: Float,
        y: Float,
        reach: Float,
    ): Int {
        var best = -1
        var bestDistance = reach
        for (index in pins.indices) {
            val headX = pinHeads[2 * index]
            if (headX.isNaN()) continue
            val away = hypot(headX - x, pinHeads[2 * index + 1] - y)
            if (away <= bestDistance) {
                bestDistance = away
                best = index
            }
        }
        return best
    }

    /** From 0 to 1 with a little too much just before the end, as something that pops into place does. */
    private fun popped(t: Float): Float {
        val back = t - 1f
        return 1f + POP_CUBIC * back * back * back + POP_SQUARE * back * back
    }

    private companion object {
        const val HALO_RINGS = 3
        const val HALO_STEP = 0.045f
        const val HALO_ALPHA = 0.5f
        const val CONTACT_REACH = 0.32f
        const val STREET_GAP = 1.5f
        const val STREET_WIDTH = 3.2f
        const val STREET_MIN = 0.8f
        const val STREET_INSIDE = 0.97f
        const val STREET_ALPHA = 0.9f
        const val KERB_ALPHA = 0.55f
        const val KERB_DP = 1.4f
        const val POP_SQUARE = 1.70158f
        const val POP_CUBIC = 2.70158f
        const val DISC_POINTS = 64
        const val SCRATCH_POINTS = 72
        const val QUAD = 4
        const val LINE = 6
        const val OPAQUE = 255
        const val GROUND_REACH = 1.35f
        const val GROUND_MARGIN = 2.6f
        const val GROUND_THICKNESS = 0.55f
        const val GROUND_EDGE_ALPHA = 0.7f
        const val GROUND_UNTIL = 0.06f
        const val GRID_REACH = 0.94f
        const val GRID_STEP = 1.5f
        const val METRE = 1f
        const val NAMES_FROM = 0.5f
        const val NAME_GAP = 0.4f
        const val NAME_PAD_DP = 6f
        const val SKY_NUMBERS = 3
        const val STARS = 56
        const val CLOUDS = 4
        const val SKY_SEED = 20261207L
        const val LCG_A = 6364136223846793005L
        const val LCG_C = 1442695040888963407L
        const val LCG_MASK = Long.MAX_VALUE
        const val LCG_SHIFT = 40
        const val LCG_RANGE = 8388608f
        const val SKY_DRIFT = 0.07f
        const val SKY_WRAP = 1.4f
        const val STARS_DOWN_TO = 0.6f
        const val STAR_FAINT = 0.15f
        const val STAR_BRIGHT = 0.7f
        const val STAR_SMALL = 0.6f
        const val STAR_GROWTH = 0.9f
        const val CLOUDS_FROM = 0.1f
        const val CLOUDS_SPAN = 0.22f
        const val CLOUD_SMALL = 16f
        const val CLOUD_GROWTH = 14f
        const val CLOUD_ALPHA = 0.5f
        const val GRID_DP = 0.8f
        const val FIT_APRON = 0.3f

        /** The share of the free area the cylinder around the building fills at zoom 1. */
        const val FRAME_FILL = 0.92f

        /** How much of the cylinder's depth counts upright when the building is framed. */
        const val DEPTH_COUNTED = 0.75f
        const val NEAREST = 1.15f
        const val MIN_FREE = 0.35f
        const val TARGET_HEIGHT = 0.46f
        const val SKY_HORIZON = 0.62f
        const val SHADOW_PASSES = 8
        const val SHADOW_SPREAD = 0.028f
        const val SHADOW_HEIGHT = 0.012f
        const val SHADOW_GHOST = 0.35f
        const val SHADOW_EXPLODED = 0.55f
        const val SHADOW_STRUCTURE = 0.7f
        const val MARKER_GAP = 1.1f
        const val MARKER_HALF = 0.62f
        const val MARKER_LENGTH = 0.95f
        const val MARKER_NOTCH = 0.62f
        const val MARKER_LABEL_GAP = 0.25f
        const val MARKER_ALPHA = 0.7f
        const val DASH_ON = 5f
        const val DASH_OFF = 4f
        const val SEAM_PX = 0.9f
        const val SEAM_EDGE_ALPHA = 128
        const val EDGE_DP = 1f
        const val COURSE_DP = 0.7f
        const val COURSE_ALPHA = 0.3f
        const val COURSES_MIN_STOREY_DP = 44f
        const val PINS_FROM = 0.92f
        const val PIN_LAYER_ALPHA = 0.5f
        const val PIN_RADIUS_DP = 12f
        const val PIN_SPACING_DP = 28f
        const val MAX_PIN_STEPS = 8
        const val PIN_SELECTED = 1.2f
        const val PIN_STEM_DP = 34f
        const val PIN_DROP_DP = 26f
        const val PIN_STEM_LINE_DP = 2f
        const val PIN_FOOT_DP = 3.5f
        const val PIN_HALO = 0.28f
        const val PIN_HALO_DP = 6f
        const val AREA_ALPHA = 0.14f
        const val AREA_SELECTED = 0.3f
        const val AREA_LINE_DP = 1.6f
    }
}
