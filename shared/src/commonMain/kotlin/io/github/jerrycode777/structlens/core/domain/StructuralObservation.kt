package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

/**
 * A visible or reported sign. An indicator is never a diagnosis: the rule engine turns it into
 * hypotheses that a professional has to confirm or discard.
 */
@Serializable
enum class StructuralIndicator(
    val signalsImmediateDanger: Boolean = false,
) {
    DIAGONAL_CRACK,
    VERTICAL_CRACK,
    HORIZONTAL_CRACK,
    SHORT_COLUMN,
    SOFT_STOREY,
    VERTICAL_DISCONTINUITY,
    PLAN_IRREGULARITY,
    UNCONFINED_MASONRY,
    CONCRETE_DETERIORATION,
    EXPOSED_REINFORCEMENT,
    CORROSION,
    DIFFERENTIAL_SETTLEMENT,
    POUNDING_GAP,
    NON_STRUCTURAL_HAZARD,
    RAPIDLY_GROWING_CRACKS(signalsImmediateDanger = true),
    VISIBLE_LEANING(signalsImmediateDanger = true),
    PARTIAL_COLLAPSE(signalsImmediateDanger = true),
}

/** Where a piece of information came from. Kept on every observation and finding for traceability. */
@Serializable
enum class InformationSource { OWNER_DECLARED, AI_VISUAL_ANALYSIS, AI_INFERENCE, RULE_ENGINE }

/** How sure the source of an observation is about what it reported. It is not a measure of risk. */
@Serializable
enum class EvidenceConfidence { HIGH, MEDIUM, LOW }

/**
 * A place in a photograph: a box, or a point when the box has no size.
 *
 * Coordinates are fractions of the image, from 0 to 1, with the origin at the top-left corner, x to
 * the right and y downwards. The frame is always the photograph upright, as the owner sees it: with
 * the orientation recorded by the camera applied, whatever way the pixels are stored and whatever
 * size the image was scaled to. Fractions do not change with scaling.
 */
@Serializable
data class PhotoRegion(
    val left: Double,
    val top: Double,
    val right: Double,
    val bottom: Double,
) {
    /** True when this marks a single spot rather than an area. */
    val isPoint: Boolean get() = left == right && top == bottom

    /** The middle of the region: where a pin goes. */
    val centerX: Double get() = (left + right) / 2
    val centerY: Double get() = (top + bottom) / 2

    companion object {
        /** A single spot at ([x], [y]). */
        fun point(
            x: Double,
            y: Double,
        ): PhotoRegion = PhotoRegion(x, y, x, y)
    }
}

/**
 * Where in one photograph an observation can be seen. An observation may rest on several
 * photographs, so the place belongs to the pair of observation and photograph.
 */
@Serializable
data class ObservationLocation(
    val evidenceId: String,
    val region: PhotoRegion,
)

/**
 * One reported sign on one element, with its source and the photographs that support it.
 * [locations] says where in those photographs it was pointed at; it is often empty, because a
 * place is recorded only when the source could actually point at it.
 */
@Serializable
data class StructuralObservation(
    val id: String,
    val indicator: StructuralIndicator,
    val element: ElementType,
    val description: String,
    val source: InformationSource,
    val confidence: EvidenceConfidence,
    val evidenceIds: List<String> = emptyList(),
    val locations: List<ObservationLocation> = emptyList(),
)
