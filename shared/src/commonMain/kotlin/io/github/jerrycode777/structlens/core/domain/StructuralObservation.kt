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

/** One reported sign on one element, with its source and the photographs that support it. */
@Serializable
data class StructuralObservation(
    val id: String,
    val indicator: StructuralIndicator,
    val element: ElementType,
    val description: String,
    val source: InformationSource,
    val confidence: EvidenceConfidence,
    val evidenceIds: List<String> = emptyList(),
)
