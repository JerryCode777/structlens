package io.github.jerrycode777.structlens.features.building

import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import kotlin.jvm.JvmName
import kotlin.math.hypot

/** A point in drawing units. Kept free of Compose types so the geometry can be unit-tested anywhere. */
internal data class IsoPoint(
    val x: Float,
    val y: Float,
) {
    fun movedBy(
        dx: Float,
        dy: Float,
    ) = IsoPoint(x + dx, y + dy)

    fun distanceTo(other: IsoPoint): Float = hypot(x - other.x, y - other.y)
}

/** A finding pinned on the drawing. [number] is the finding's position in the list, starting at 1. */
internal data class BuildingMarker(
    val number: Int,
    val findingId: String,
    val priority: InspectionPriority,
    val position: IsoPoint,
)

/**
 * Isometric box of [storeys] levels in drawing units. A "level" is a height measured in storeys:
 * 0 is the ground line, 1 the first slab, and fractions fall inside a storey.
 */
internal class IsoBuildingGeometry(
    storeys: Int,
) {
    val storeys: Int = storeys.coerceIn(1, MAX_DRAWN_STOREYS)

    val viewLeft: Float = VIEW_LEFT
    val viewWidth: Float = VIEW_WIDTH
    val viewTop: Float = back(this.storeys.toFloat()).y - VIEW_MARGIN
    val viewHeight: Float = front(0f).y + FOUNDATION_DEPTH + VIEW_MARGIN - viewTop

    fun left(level: Float) = IsoPoint(LEFT_X, LEFT_BASE_Y - level * STOREY_HEIGHT)

    fun front(level: Float) = IsoPoint(FRONT_X, FRONT_BASE_Y - level * STOREY_HEIGHT)

    fun right(level: Float) = IsoPoint(RIGHT_X, RIGHT_BASE_Y - level * STOREY_HEIGHT)

    fun back(level: Float) = IsoPoint(BACK_X, BACK_BASE_Y - level * STOREY_HEIGHT)

    /** Point on the left face: [along] goes from the left corner (0) to the front corner (1). */
    fun onLeftFace(
        along: Float,
        level: Float,
    ) = between(left(level), front(level), along)

    /** Point on the right face: [along] goes from the front corner (0) to the right corner (1). */
    fun onRightFace(
        along: Float,
        level: Float,
    ) = between(front(level), right(level), along)

    fun roofCenter(): IsoPoint = between(left(storeys.toFloat()), right(storeys.toFloat()), 0.5f)

    /** Where a finding about [element] is pinned, plus the direction in which repeated markers stack. */
    private fun anchorOf(element: ElementType): Anchor {
        val top = storeys - 1f
        return when (element) {
            ElementType.EXPANSION -> Anchor(onLeftFace(0.5f, top + 0.55f), Slope.LEFT_FACE)
            ElementType.COLUMN -> Anchor(onLeftFace(0.66f, 0.3f), Slope.LEFT_FACE)
            ElementType.WALL -> Anchor(onLeftFace(0.2f, 0.5f), Slope.LEFT_FACE)
            ElementType.BEAM -> Anchor(onLeftFace(0.2f, 1f), Slope.LEFT_FACE)
            ElementType.JOINT -> Anchor(front(1f), Slope.RIGHT_FACE)
            ElementType.FACADE -> Anchor(onRightFace(0.3f, 0.5f), Slope.RIGHT_FACE)
            ElementType.ADJACENT_BUILDING -> Anchor(onRightFace(0.6f, 0.75f), Slope.RIGHT_FACE)
            ElementType.NON_STRUCTURAL -> Anchor(onRightFace(0.3f, top + 0.8f), Slope.RIGHT_FACE)
            ElementType.FOUNDATION -> Anchor(onRightFace(0.5f, 0f).movedBy(0f, FOUNDATION_DEPTH), Slope.RIGHT_FACE)
            ElementType.SLAB -> Anchor(roofCenter().movedBy(-ROOF_OFFSET, 0f), Slope.FLAT)
            ElementType.WHOLE_BUILDING -> Anchor(roofCenter().movedBy(ROOF_OFFSET, 0f), Slope.FLAT)
        }
    }

    /**
     * Pins every finding, numbered in list order so a number means the same finding on every screen.
     * A marker that would cover an earlier one steps sideways along its face until it is clear, so
     * the sketch stays readable when several findings concern the same or neighbouring elements.
     */
    fun placeMarkers(findings: List<AssessmentFinding>): List<BuildingMarker> =
        place(findings.map { PinnedFinding(it.id, it.priority, it.element) })

    /** Pins the findings of a scene the same way, so the old and the new sketch agree on every position. */
    @JvmName("placeScenePins")
    fun placeMarkers(pins: List<ScenePin>): List<BuildingMarker> =
        place(pins.map { PinnedFinding(it.findingId, it.priority, it.element) })

    private class PinnedFinding(
        val id: String,
        val priority: InspectionPriority,
        val element: ElementType,
    )

    private fun place(findings: List<PinnedFinding>): List<BuildingMarker> {
        val placed = mutableListOf<IsoPoint>()
        return findings.mapIndexed { index, finding ->
            val anchor = anchorOf(finding.element)
            val position =
                (0 until MAX_STACK_STEPS)
                    .asSequence()
                    .map { anchor.stepped(stackStep(it)) }
                    .filter(::isInsideView)
                    .firstOrNull { candidate -> placed.none { it.distanceTo(candidate) < MARKER_SPACING } }
                    ?: anchor.point
            placed += position
            BuildingMarker(
                number = index + 1,
                findingId = finding.id,
                priority = finding.priority,
                position = position,
            )
        }
    }

    private fun isInsideView(point: IsoPoint): Boolean =
        point.x in viewLeft + MARKER_RADIUS..viewLeft + viewWidth - MARKER_RADIUS &&
            point.y in viewTop + MARKER_RADIUS..viewTop + viewHeight - MARKER_RADIUS

    private class Anchor(
        val point: IsoPoint,
        val slope: Slope,
    ) {
        /** The anchor moved [steps] marker widths along its face; negative steps go left. */
        fun stepped(steps: Float) = point.movedBy(steps * STACK_DX, steps * STACK_DX * slope.rise)
    }

    /** Vertical change per horizontal unit when moving right along a face of the box. */
    private enum class Slope(
        val rise: Float,
    ) {
        LEFT_FACE(ISO_RISE),
        RIGHT_FACE(-ISO_RISE),
        FLAT(0f),
    }

    companion object {
        const val MAX_DRAWN_STOREYS = 4
        const val STOREY_HEIGHT = 45f
        const val FOUNDATION_DEPTH = 18f
        const val MARKER_RADIUS = 9f

        private const val LEFT_X = 99.4f
        private const val FRONT_X = 186f
        private const val RIGHT_X = 246.6f
        private const val BACK_X = 160f
        private const val LEFT_BASE_Y = 185f
        private const val FRONT_BASE_Y = 235f
        private const val RIGHT_BASE_Y = 200f
        private const val BACK_BASE_Y = 150f

        private const val VIEW_LEFT = 70f
        private const val VIEW_WIDTH = 210f
        private const val VIEW_MARGIN = 20f

        /** 30° isometric projection: the faces rise 50 units over 86.6. */
        private const val ISO_RISE = 0.577f
        private const val STACK_DX = 21f
        private const val MAX_STACK_STEPS = 9

        /** Minimum distance between marker centres: two radii plus room for the pulsing one. */
        const val MARKER_SPACING = 2 * MARKER_RADIUS + 4f
        private const val ROOF_OFFSET = 12f

        /** 0, 1, -1, 2, -2: repeated markers alternate to both sides of the anchor. */
        private fun stackStep(repeat: Int): Float {
            val distance = (repeat + 1) / 2
            return if (repeat % 2 == 1) distance.toFloat() else -distance.toFloat()
        }

        private fun between(
            start: IsoPoint,
            end: IsoPoint,
            fraction: Float,
        ) = IsoPoint(start.x + (end.x - start.x) * fraction, start.y + (end.y - start.y) * fraction)
    }
}
