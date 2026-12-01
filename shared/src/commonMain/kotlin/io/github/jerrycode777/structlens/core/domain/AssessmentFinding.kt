package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

/**
 * Review priorities, most urgent first. [NO_CONCERNING_INDICATORS] is deliberately last so that
 * missing information always outranks it: absence of visible damage is not evidence of safety.
 */
@Serializable
enum class InspectionPriority {
    IMMEDIATE_PROFESSIONAL_ATTENTION,
    HIGH_INSPECTION_PRIORITY,
    FURTHER_INVESTIGATION_REQUIRED,
    INSUFFICIENT_INFORMATION,
    NO_CONCERNING_INDICATORS,
}

/** A published document offered as background reading, identified by title and publisher only. */
@Serializable
data class EngineeringReference(
    val title: String,
    val publisher: String,
    val note: String? = null,
)

/** A traceable output of one rule. It states what to verify, never whether the building is safe. */
@Serializable
data class AssessmentFinding(
    val id: String,
    val ruleId: String,
    val title: String,
    val description: String,
    val priority: InspectionPriority,
    val element: ElementType,
    val sources: Set<InformationSource>,
    val technicalBasis: String,
    val hypotheses: List<String> = emptyList(),
    val limitations: List<String> = emptyList(),
    val missingInformation: List<String> = emptyList(),
    val recommendedVerification: String,
    val observationIds: List<String> = emptyList(),
    val evidenceIds: List<String> = emptyList(),
    val references: List<EngineeringReference> = emptyList(),
    /**
     * True when at least one observation behind this finding is backed only by photographs reviewed
     * as unclear or insufficient. Set by the rule engine together with the limitation that says so,
     * so a list can mark the finding without repeating the engine's condition.
     */
    val restsOnLowQualityEvidence: Boolean = false,
)
