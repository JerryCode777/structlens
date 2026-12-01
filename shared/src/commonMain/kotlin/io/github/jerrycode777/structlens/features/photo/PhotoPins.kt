package io.github.jerrycode777.structlens.features.photo

import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.PhotoRegion
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import io.github.jerrycode777.structlens.core.evidence.PlacedRegion
import io.github.jerrycode777.structlens.core.evidence.fromUpright
import io.github.jerrycode777.structlens.core.evidence.placedIn
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * One mark over a photograph: the place where an observation was pointed at, and the finding it
 * leads to. A mark never carries a judgement of its own; priority and number come from the finding
 * the rule engine produced, and are null when no rule turned the observation into a finding.
 */
data class PhotoPin(
    val observationId: String,
    /** Where the observation is, in the upright frame of the photograph. */
    val region: PhotoRegion,
    /** The finding this mark opens, or null when the observation has none. */
    val findingId: String?,
    val priority: InspectionPriority?,
    /** Position of the finding in the list the marks were built from, starting at 1. */
    val number: Int?,
    /** True when the finding rests on photographs reviewed as unclear or insufficient. */
    val restsOnWeakEvidence: Boolean,
)

/**
 * The marks to draw over the photograph [evidenceId]: one for every place an observation was
 * pointed at in that photograph, in the order of [observations] and then of their locations.
 *
 * A mark opens the finding that cites its observation. When several do, it opens the most urgent
 * one, and the first of them in [findings] when they are equally urgent. Numbers are positions in
 * [findings], so they match a list that shows the same findings in the same order.
 */
fun pinsFor(
    evidenceId: String,
    observations: List<StructuralObservation>,
    findings: List<AssessmentFinding>,
): List<PhotoPin> =
    observations.flatMap { observation ->
        val places = observation.locations.filter { it.evidenceId == evidenceId }
        if (places.isEmpty()) return@flatMap emptyList()
        val finding =
            findings
                .withIndex()
                .filter { observation.id in it.value.observationIds }
                .minByOrNull { it.value.priority.ordinal }
        places.map { place ->
            PhotoPin(
                observationId = observation.id,
                region = place.region,
                findingId = finding?.value?.id,
                priority = finding?.value?.priority,
                number = finding?.let { it.index + 1 },
                restsOnWeakEvidence = finding?.value?.restsOnLowQualityEvidence == true,
            )
        }
    }

/**
 * How far the picture is zoomed and moved inside its box: a point of the unzoomed component at
 * `p` is shown at `p * scale + offset`. The identity shows the whole picture.
 */
internal data class PhotoTransform(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
) {
    val isZoomed: Boolean get() = scale > 1f + ZOOM_TOLERANCE

    /**
     * This transform after a pinch of [zoom] around ([centroidX], [centroidY]) and a drag of
     * ([panX], [panY]), in a box of [width] x [height]. The point under the fingers stays under
     * them; the picture never gets smaller than the box and never leaves it.
     */
    fun changedBy(
        zoom: Float,
        panX: Float,
        panY: Float,
        centroidX: Float,
        centroidY: Float,
        width: Float,
        height: Float,
    ): PhotoTransform {
        val newScale = (scale * zoom).coerceIn(1f, MAX_ZOOM)
        val ratio = newScale / scale
        return PhotoTransform(
            scale = newScale,
            offsetX = centroidX - (centroidX - offsetX) * ratio + panX,
            offsetY = centroidY - (centroidY - offsetY) * ratio + panY,
        ).clampedTo(width, height)
    }

    /** The same zoom, moved back so that the box of [width] x [height] stays covered. */
    fun clampedTo(
        width: Float,
        height: Float,
    ): PhotoTransform {
        if (!isZoomed) return IDENTITY
        return copy(
            offsetX = offsetX.coerceIn(minOf(width * (1 - scale), 0f), 0f),
            offsetY = offsetY.coerceIn(minOf(height * (1 - scale), 0f), 0f),
        )
    }

    /** The transform [fraction] of the way from this one to [other]. */
    fun towards(
        other: PhotoTransform,
        fraction: Float,
    ): PhotoTransform =
        PhotoTransform(
            scale = scale + (other.scale - scale) * fraction,
            offsetX = offsetX + (other.offsetX - offsetX) * fraction,
            offsetY = offsetY + (other.offsetY - offsetY) * fraction,
        )

    companion object {
        val IDENTITY = PhotoTransform()
        const val MAX_ZOOM = 5f
        private const val ZOOM_TOLERANCE = 0.001f
    }
}

internal fun PlacedRegion.transformedBy(transform: PhotoTransform): PlacedRegion =
    PlacedRegion(
        left = left * transform.scale + transform.offsetX,
        top = top * transform.scale + transform.offsetY,
        right = right * transform.scale + transform.offsetX,
        bottom = bottom * transform.scale + transform.offsetY,
    )

internal fun PlacedRegion.overlaps(other: PlacedRegion): Boolean =
    left < other.right && other.left < right && top < other.bottom && other.top < bottom

/**
 * Where one mark is drawn. [region] is the marked area in container pixels; ([x], [y]) is the
 * centre of the numbered circle, which is the centre of the area unless it had to move away from
 * another mark or from the edge.
 */
internal data class PinPlacement(
    val region: PlacedRegion,
    val x: Float,
    val y: Float,
) {
    /** True when the circle is not on the place it marks, so a line back to it is worth drawing. */
    val isNudged: Boolean get() = x != region.centerX || y != region.centerY
}

/**
 * Places [pins] over an image of [imageWidth] x [imageHeight] shown whole and centred in the
 * container, still needing [orientation] to be upright, and then zoomed and moved by [transform].
 * Circles closer than [minDistance] on screen are pushed apart, so zooming in separates crowded
 * marks, and a circle whose place is in view is kept inside the container. A place that was moved
 * out of view takes its circle with it. The result is in the order of [pins] and depends on
 * nothing else.
 */
internal fun placePins(
    pins: List<PhotoPin>,
    orientation: Int,
    containerWidth: Float,
    containerHeight: Float,
    imageWidth: Int,
    imageHeight: Int,
    minDistance: Float,
    transform: PhotoTransform = PhotoTransform.IDENTITY,
): List<PinPlacement> {
    val regions =
        pins.map {
            it.region
                .fromUpright(orientation)
                .placedIn(containerWidth, containerHeight, imageWidth, imageHeight)
                .transformedBy(transform)
        }
    val marginX = minOf(minDistance / 2, containerWidth / 2)
    val marginY = minOf(minDistance / 2, containerHeight / 2)
    val xs = FloatArray(regions.size) { regions[it].centerX }
    val ys = FloatArray(regions.size) { regions[it].centerY }
    val inView = BooleanArray(regions.size) { xs[it] in 0f..containerWidth && ys[it] in 0f..containerHeight }

    fun keepInside() {
        for (index in xs.indices) {
            if (!inView[index]) continue
            xs[index] = xs[index].coerceIn(marginX, containerWidth - marginX)
            ys[index] = ys[index].coerceIn(marginY, containerHeight - marginY)
        }
    }

    for (pass in 0 until SEPARATION_PASSES) {
        keepInside()
        var moved = false
        for (first in xs.indices) {
            for (second in first + 1 until xs.size) {
                val dx = xs[second] - xs[first]
                val dy = ys[second] - ys[first]
                val distance = sqrt(dx * dx + dy * dy)
                if (distance >= minDistance - TOLERANCE) continue
                // Marks on exactly the same spot have no direction to part in: each pair gets its own.
                val angle = (first + second) * GOLDEN_ANGLE
                val unitX = if (distance > TOLERANCE) dx / distance else cos(angle)
                val unitY = if (distance > TOLERANCE) dy / distance else sin(angle)
                val push = (minDistance - distance) / 2
                xs[first] -= unitX * push
                ys[first] -= unitY * push
                xs[second] += unitX * push
                ys[second] += unitY * push
                moved = true
            }
        }
        if (!moved) break
    }
    keepInside()
    return regions.mapIndexed { index, region -> PinPlacement(region, xs[index], ys[index]) }
}

/** Outer size of a label chip, in container pixels. */
internal data class LabelSize(
    val width: Float,
    val height: Float,
)

/** Where the label of one mark goes: beside its circle, on the right or on the left. */
internal data class LabelPlacement(
    val rect: PlacedRegion,
    val onRight: Boolean,
)

/**
 * Finds room for a label beside each mark that has one ([sizes] is null where it has none). A
 * label goes on the side of its circle with more space, level with it and [gap] away. It is left
 * out, rather than squeezed in, when on neither side it fits inside the container without covering
 * another circle or a label placed before it.
 */
internal fun placeLabels(
    placements: List<PinPlacement>,
    sizes: List<LabelSize?>,
    containerWidth: Float,
    containerHeight: Float,
    pinRadius: Float,
    gap: Float,
): List<LabelPlacement?> {
    val taken = mutableListOf<PlacedRegion>()
    val circles =
        placements.map {
            PlacedRegion(
                it.x - pinRadius,
                it.y - pinRadius,
                it.x + pinRadius,
                it.y + pinRadius,
            )
        }
    return placements.mapIndexed { index, pin ->
        val size = sizes.getOrNull(index) ?: return@mapIndexed null
        val rightFirst = containerWidth - pin.x >= pin.x
        listOf(rightFirst, !rightFirst).firstNotNullOfOrNull { onRight ->
            val left = if (onRight) pin.x + pinRadius + gap else pin.x - pinRadius - gap - size.width
            val rect = PlacedRegion(left, pin.y - size.height / 2, left + size.width, pin.y + size.height / 2)
            val inside =
                rect.left >= 0f && rect.top >= 0f && rect.right <= containerWidth && rect.bottom <= containerHeight
            val free =
                circles.withIndex().none { (other, circle) -> other != index && rect.overlaps(circle) } &&
                    taken.none(rect::overlaps)
            if (inside && free) LabelPlacement(rect, onRight).also { taken += rect } else null
        }
    }
}

private const val SEPARATION_PASSES = 24
private const val TOLERANCE = 0.01f
private const val GOLDEN_ANGLE = 2.3999631f
