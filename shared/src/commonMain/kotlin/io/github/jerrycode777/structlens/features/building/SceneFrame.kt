package io.github.jerrycode777.structlens.features.building

import kotlin.math.hypot

/** What moves between two frames: the camera, how far the storeys have risen and how far they are lifted apart. */
internal data class FramePose(
    val camera: SketchCamera = SketchCamera(),
    /** Storeys risen so far; less than the mesh's storeys while the building is still going up. */
    val height: Float,
    /** 0 with the storeys stacked, 1 with them fully lifted apart. */
    val explode: Float = 0f,
)

/** A point of the frame, in pixels. */
internal data class ScreenPoint(
    val x: Float,
    val y: Float,
) {
    fun distanceTo(other: ScreenPoint): Float = hypot(x - other.x, y - other.y)
}

/** A face after the camera: where its corners land, how near it is and whether it is turned towards the viewer. */
internal class FrameFace(
    val face: Face,
    val points: List<ScreenPoint>,
    val depth: Float,
    /** Positive when the face is turned towards the viewer. */
    val facing: Float,
    /** 0 in full shade, 1 fully lit. */
    val light: Float,
) {
    val isFrontFacing: Boolean
        get() = facing > 0f
}

/** A pin after the camera. A pin whose surface is turned away is kept but [isVisible] is false, so it can be dimmed. */
internal data class FramePin(
    val index: Int,
    val anchor: ScreenPoint,
    /** Where the pin is drawn: its anchor, moved sideways when another pin already sits there. */
    val position: ScreenPoint,
    val isVisible: Boolean,
)

/**
 * One projected view of a [SceneMesh]: faces sorted from the farthest to the nearest, ready to be
 * painted in that order, and the pins on top. Pure: the same mesh, pose and size give the same frame.
 */
internal class SceneFrame(
    val mesh: SceneMesh,
    val pose: FramePose,
    val width: Float,
    val height: Float,
    /** Pixels per world unit. */
    val scale: Float,
    /** The world height at the middle of the picture: halfway between the lowest and the highest thing drawn. */
    val centerHeight: Float,
    val faces: List<FrameFace>,
    val pins: List<FramePin>,
) {
    /** Projects a world point that stays on the ground or below it. */
    fun project(point: Vec3): ScreenPoint = toScreen(pose.camera.view(point - Vec3(0f, centerHeight, 0f)))

    /** Projects a point of [storey] as it is right now: not above what has risen, and lifted when exploded. */
    fun project(
        point: Vec3,
        storey: Int,
    ): ScreenPoint = project(placed(point, storey, pose))

    private fun toScreen(view: ViewPoint) = ScreenPoint(width / 2f + view.x * scale, height / 2f - view.y * scale)

    companion object {
        /** Share of the frame that the building may fill at zoom 1. */
        const val FILL = 0.92f

        /** Light from the front-left and above, fixed to the world so the shading changes as the sketch turns. */
        val LIGHT = Vec3(-0.45f, 0.8f, 0.55f).normalized()
        const val AMBIENT = 0.35f

        /** How far a pin's anchor may turn away before it counts as hidden. */
        const val PIN_FACING_LIMIT = -0.05f

        fun of(
            mesh: SceneMesh,
            pose: FramePose,
            width: Float,
            height: Float,
            pinSpacing: Float,
            /** Width the building is fitted to, in the middle of the frame; less than [width] leaves room at the sides. */
            fitWidth: Float = width,
        ): SceneFrame {
            val camera = pose.camera
            // Fitted to the building, not to a sphere around everything: a low home fills the width.
            val range = mesh.verticalRange(pose.explode)
            val fit =
                minOf(
                    fitWidth / (2f * mesh.horizontalRadius),
                    height / (2f * mesh.viewHalfHeight(camera.pitch, pose.explode)),
                )
            val scale = fit * FILL * camera.zoom
            val centerHeight = (range.start + range.endInclusive) / 2f
            val center = Vec3(0f, centerHeight, 0f)

            fun screen(point: Vec3): ScreenPoint {
                val view = camera.view(point - center)
                return ScreenPoint(width / 2f + view.x * scale, height / 2f - view.y * scale)
            }

            val faces =
                mesh.faces
                    // A storey that has not started to rise is not there yet.
                    .filter { it.storey < 0 || it.storey < pose.height || it.surface == Surface.LOAD }
                    .map { face ->
                        val corners = face.corners.map { placed(it, face.storey, pose) }
                        val middle = (corners[0] + corners[2]) * 0.5f
                        FrameFace(
                            face = face,
                            points = corners.map(::screen),
                            depth = camera.view(middle - center).depth,
                            facing = camera.facing(face.normal),
                            light = AMBIENT + (1f - AMBIENT) * maxOf(0f, face.normal dot LIGHT),
                        )
                    }.sortedBy { it.depth }

            val placedPins = mutableListOf<ScreenPoint>()
            val pins =
                mesh.anchors.mapIndexed { index, anchor ->
                    val at = screen(placed(anchor.position, anchor.storey, pose))
                    val position =
                        (0 until MAX_PIN_STEPS)
                            .asSequence()
                            .map { ScreenPoint(at.x + pinStep(it) * pinSpacing, at.y) }
                            .firstOrNull { candidate -> placedPins.none { it.distanceTo(candidate) < pinSpacing } }
                            ?: at
                    placedPins += position
                    // What is below the ground is drawn as a ghost from every side, so its pin is never hidden.
                    FramePin(index, at, position, anchor.storey < 0 || camera.facing(anchor.normal) > PIN_FACING_LIMIT)
                }
            return SceneFrame(mesh, pose, width, height, scale, centerHeight, faces, pins)
        }

        /**
         * [point] of [storey] as the pose has it: capped at the height risen so far, then lifted by
         * the storey's share of the exploded gap. Points that belong to no storey do not move.
         */
        fun placed(
            point: Vec3,
            storey: Int,
            pose: FramePose,
        ): Vec3 {
            if (storey < 0) return point
            val capped = minOf(point.y, maxOf(pose.height, storey.toFloat()))
            return point.copy(y = capped + storey * SceneMesh.EXPLODE_GAP * pose.explode)
        }

        private const val MAX_PIN_STEPS = 9

        /** 0, 1, -1, 2, -2: pins that would overlap step to both sides of the anchor. */
        private fun pinStep(attempt: Int): Float {
            val distance = (attempt + 1) / 2
            return if (attempt % 2 == 1) distance.toFloat() else -distance.toFloat()
        }
    }
}
