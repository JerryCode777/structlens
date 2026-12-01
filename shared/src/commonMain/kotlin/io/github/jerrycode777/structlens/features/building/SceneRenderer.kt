package io.github.jerrycode777.structlens.features.building

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial

/** The three ways an edge can be drawn, so knowledge is told by line style and never by colour alone. */
internal enum class LineKind { SOLID, DOTTED, DASHED }

/**
 * The animated values of one frame, besides the camera. Everything is read in the draw phase, so a
 * change between two scenes redraws without recomposing.
 */
internal class SceneMotion(
    /** 0 while a part is drawn as not seen, 1 once it is drawn as seen in a photograph. */
    val solid: (BuildingPart) -> Float,
    /** 0 while a feature is absent, 1 once it is fully drawn. */
    val shown: (SceneFeature) -> Float,
    /** 0 while a pin has not arrived, 1 once it sits on the drawing. */
    val pin: (String) -> Float,
    /** 0 before the ground is laid, 1 once it is there. */
    val ground: Float,
    /** Phase of the ring around the selected pin, or null when it is not pulsing. */
    val pulse: Float?,
)

/**
 * Paints one [SceneFrame]. Faces come sorted from the farthest to the nearest and are painted in
 * that order, so nearer faces cover farther ones without a depth buffer.
 */
internal class SceneRenderer(
    internal val scope: DrawScope,
    internal val frame: SceneFrame,
    internal val scene: BuildingScene,
    internal val paint: SketchPaint,
    internal val motion: SceneMotion,
    /** Pixels per dp, for line widths that do not grow with zoom. */
    internal val dp: Float,
    /** The declared material, or null when it is unknown and walls are left plain. */
    internal val material: ConstructionMaterial?,
) {
    internal fun pathOf(
        points: List<ScreenPoint>,
        closed: Boolean = true,
    ) = Path().apply {
        points.forEachIndexed { index, point -> if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y) }
        if (closed) close()
    }

    internal fun stroke(
        width: Float,
        kind: LineKind = LineKind.SOLID,
    ) = Stroke(
        width = width * dp,
        join = StrokeJoin.Round,
        cap = if (kind == LineKind.DOTTED) StrokeCap.Round else StrokeCap.Butt,
        pathEffect =
            when (kind) {
                LineKind.SOLID -> null
                LineKind.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(0.1f * dp, 4f * dp))
                LineKind.DASHED -> PathEffect.dashPathEffect(floatArrayOf(6f * dp, 4.5f * dp))
            },
    )

    /** The edges of [face] that are outlines of the building, as one path. */
    internal fun outlineOf(face: FrameFace): Path {
        if (face.face.outline.all { it }) return pathOf(face.points)
        return Path().apply {
            face.face.outline.forEachIndexed { index, drawn ->
                if (drawn) {
                    val from = face.points[index]
                    val to = face.points[(index + 1) % face.points.size]
                    moveTo(from.x, from.y)
                    lineTo(to.x, to.y)
                }
            }
        }
    }

    internal fun solidOf(part: BuildingPart) = motion.solid(part).coerceIn(0f, 1f)

    internal fun shownOf(feature: SceneFeature) = motion.shown(feature).coerceIn(0f, 1f)

    internal fun Color.faded(alpha: Float) = copy(alpha = this.alpha * alpha.coerceIn(0f, 1f))

    /**
     * Draws [path] as the edge of a part in [state]: dashed grey while nothing usable shows it,
     * dotted while a photograph exists but is unclear or not reviewed, crisp once seen. The crisp
     * line fades in over the other as [solid] goes from 0 to 1.
     */
    internal fun partEdge(
        path: Path,
        state: PartState,
        solid: Float,
        width: Float = EDGE,
        alpha: Float = 1f,
    ) {
        if (solid < 1f) {
            val unknown = state.isUnknown
            scope.drawPath(
                path,
                (if (unknown) paint.ghostEdge else paint.edge).faded(alpha * (1f - solid)),
                style = stroke(GHOST_EDGE, if (unknown) LineKind.DASHED else LineKind.DOTTED),
            )
        }
        if (solid > 0f) scope.drawPath(path, paint.edge.faded(alpha * solid), style = stroke(width))
    }

    fun draw() {
        val below = frame.faces.filter { it.face.surface == Surface.FOUNDATION }
        below.forEach(::foundation)
        ground()
        frame.faces.forEach { face ->
            when (face.face.surface) {
                Surface.FOUNDATION -> Unit
                Surface.WALL -> wall(face)
                Surface.TOP -> top(face)
                Surface.NEIGHBOUR -> neighbour(face)
                Surface.LOAD -> load(face)
            }
        }
    }

    /** Never solid: photographs cannot establish a foundation. Dotted says the owner has information about it. */
    private fun foundation(face: FrameFace) {
        val path = pathOf(face.points)
        scope.drawPath(path, paint.ghostEdge.faded(FOUNDATION_FILL * motion.ground))
        if (scene.foundationDeclared) {
            scope.drawPath(
                path,
                paint.edge.faded(FOUNDATION_EDGE * motion.ground),
                style = stroke(GHOST_EDGE, LineKind.DOTTED),
            )
        } else {
            scope.drawPath(path, paint.ghostEdge.faded(motion.ground), style = stroke(GHOST_EDGE, LineKind.DASHED))
        }
    }

    private fun wall(face: FrameFace) {
        if (face.face.added) {
            addedFace(face)
            return
        }
        val state = scene.stateOf(BuildingPart.FACADE)
        val solid = solidOf(BuildingPart.FACADE)
        val path = pathOf(face.points)
        val outline = outlineOf(face)
        if (!face.isFrontFacing) {
            // The far side of a part nobody has seen shows through, as a wireframe. Once seen, it is hidden.
            if (solid < 1f) partEdge(outline, state, solid = 0f, alpha = BACK_EDGE * (1f - solid))
            return
        }
        scope.drawPath(
            path,
            paint.wall(face.light, material.takeIf { solid > 0f }).faded(GHOST_FILL + (1f - GHOST_FILL) * solid),
        )
        if (solid > 0f) {
            contactShade(face, solid)
            wallTexture(face, solid)
        }
        wallOpenings(face, solid)
        frameLines(face)
        partEdge(outline, state, solid)
    }

    private fun top(face: FrameFace) {
        val isRoof = face.face.storey == frame.mesh.storeys - 1 || face.face.storey + 1 >= frame.pose.height
        // A floor below another storey shows only while the storeys are lifted apart.
        val visible = if (isRoof) 1f else frame.pose.explode
        if (visible <= 0f || !face.isFrontFacing) return
        if (face.face.added) {
            addedFace(face)
            return
        }
        val state = scene.stateOf(BuildingPart.FACADE)
        val solid = solidOf(BuildingPart.FACADE)
        val path = pathOf(face.points)
        scope.drawPath(
            path,
            androidx.compose.ui.graphics
                .lerp(
                    paint.wallShade,
                    paint.roofLit,
                    face.light,
                ).faded(visible * (GHOST_FILL + (1f - GHOST_FILL) * solid)),
        )
        partEdge(outlineOf(face), state, solid, alpha = visible)
    }

    /** A storey the owner declared was added: always dashed amber, and filled more once it was photographed. */
    private fun addedFace(face: FrameFace) {
        val seen = solidOf(BuildingPart.EXPANSION)
        val path = pathOf(face.points)
        if (face.isFrontFacing) {
            val fill =
                androidx.compose.ui.graphics
                    .lerp(paint.amberShade, paint.amberLit, face.light)
            scope.drawPath(path, fill.faded(ADDED_GHOST_FILL + (1f - ADDED_GHOST_FILL) * seen))
            scope.drawPath(outlineOf(face), paint.amber, style = stroke(ADDED_EDGE, LineKind.DASHED))
        } else if (seen < 1f) {
            scope.drawPath(
                outlineOf(face),
                paint.amber.faded(BACK_EDGE * (1f - seen)),
                style = stroke(GHOST_EDGE, LineKind.DASHED),
            )
        }
    }

    private fun neighbour(face: FrameFace) {
        val shown = shownOf(SceneFeature.NEIGHBOUR_CLOSE_BY)
        if (shown <= 0f) return
        val state =
            scene.stateOf(BuildingPart.NEIGHBOUR).let {
                if (it ==
                    PartState.NOT_APPLICABLE
                ) {
                    PartState.NOT_PHOTOGRAPHED
                } else {
                    it
                }
            }
        val solid = solidOf(BuildingPart.NEIGHBOUR)
        val path = pathOf(face.points)
        if (!face.isFrontFacing) {
            if (solid < 1f) partEdge(path, state, solid = 0f, alpha = BACK_EDGE * shown * (1f - solid))
            return
        }
        scope.drawPath(path, paint.wall(face.light, null).faded(shown * (GHOST_FILL + (1f - GHOST_FILL) * solid)))
        partEdge(path, state, solid, alpha = shown)
    }

    /** Declared by the owner and seen by nobody: dotted, whatever the photographs show. */
    private fun load(face: FrameFace) {
        val shown = shownOf(SceneFeature.ADDED_LOAD_ON_TOP)
        if (shown <= 0f || !face.isFrontFacing) return
        val path = pathOf(face.points)
        scope.drawPath(path, paint.wall(face.light, null).faded(DECLARED_FILL * shown))
        scope.drawPath(path, paint.edge.faded(shown), style = stroke(GHOST_EDGE, LineKind.DOTTED))
    }

    /** A darker band where a wall meets the ground or the storey below, which is what makes the storeys read as stacked. */
    private fun contactShade(
        face: FrameFace,
        solid: Float,
    ) {
        val f = face.face
        val band =
            listOf(
                f.at(0f, 0f),
                f.at(1f, 0f),
                f.at(1f, CONTACT_BAND),
                f.at(0f, CONTACT_BAND),
            ).map { frame.project(it, f.storey) }
        scope.drawPath(pathOf(band), paint.shadow.faded(CONTACT_STRENGTH * solid))
    }

    internal companion object {
        const val EDGE = 1.3f
        const val GHOST_EDGE = 1.3f
        const val ADDED_EDGE = 1.6f

        /** How much of a face's fill shows before it was seen: a translucent volume, not a wall. */
        const val GHOST_FILL = 0.1f
        const val ADDED_GHOST_FILL = 0.22f
        const val DECLARED_FILL = 0.55f
        const val BACK_EDGE = 0.55f
        const val FOUNDATION_FILL = 0.1f
        const val FOUNDATION_EDGE = 0.8f
        const val CONTACT_BAND = 0.12f
        const val CONTACT_STRENGTH = 0.9f
    }
}

/** A point of [face] at [u] across and [v] up, where the frame has it right now. */
internal fun SceneRenderer.on(
    face: FrameFace,
    u: Float,
    v: Float,
): ScreenPoint = frame.project(face.face.at(u, v), face.face.storey)

internal fun ScreenPoint.toOffset() = Offset(x, y)
