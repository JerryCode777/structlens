package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.knowledge.KnowledgeCatalogue

/**
 * Prototype rule set. Every rule is preliminary and pending validation by qualified structural
 * engineers; none of them certifies safety or quantifies capacity.
 */
object PreliminaryRules {
    /** The base rule set every screening is evaluated with. */
    val all: List<AssessmentRule> =
        listOf(
            ImmediateDangerRule,
            UnverifiedVerticalExpansionRule,
            VisibleDeteriorationRule,
            SoftStoreyRule,
            ShortColumnRule,
            VerticalDiscontinuityRule,
            UnconfinedMasonryRule,
            DifferentialSettlementRule,
            CrackingRule,
            PlanIrregularityRule,
            PoundingGapRule,
            NonStructuralHazardRule,
            UnknownFoundationRule,
            MissingEvidenceRule,
            EvidenceQualityRule,
            UnreviewedEvidenceRule,
            IncompletePhotoCoverageRule,
        )
}

/** Signs compatible with an unstable condition stop the screening and show conservative safety guidance. */
object ImmediateDangerRule : AssessmentRule {
    override val id = "immediate-danger"

    override fun evaluate(assessment: BuildingAssessment): List<AssessmentFinding> {
        val signals = assessment.observations.filter { it.indicator.signalsImmediateDanger }
        if (signals.isEmpty()) return emptyList()
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title = "Possible immediate danger reported",
                description =
                    "One or more reported signs are compatible with an unstable condition. " +
                        "Stay in or move to a safe place if you can do so without exposing yourself, " +
                        "do not re-enter the building, and contact local emergency services or a " +
                        "qualified structural engineer.",
                priority = InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION,
                element = ElementType.WHOLE_BUILDING,
                sources = signals.sourcesWithRuleEngine(),
                technicalBasis =
                    "Leaning, partial collapse or cracks that grow quickly can indicate ongoing loss of " +
                        "stability. This cannot be ruled out remotely, so the screening stops here.",
                limitations = listOf("StructLens cannot confirm or dismiss an emergency from photos or answers."),
                recommendedVerification = "Urgent on-site evaluation by a qualified professional or local authority.",
                observationIds = signals.map { it.id },
                evidenceIds = signals.evidenceIds(),
            ),
        )
    }
}

/** Storeys added without a confirmed engineering assessment of the original structure. */
object UnverifiedVerticalExpansionRule : AssessmentRule {
    override val id = "unverified-vertical-expansion"

    override fun evaluate(assessment: BuildingAssessment): List<AssessmentFinding> {
        val profile = assessment.profile
        if (profile.hasVerticalExpansion != Answer.YES || profile.expansionAssessedByEngineer == Answer.YES) {
            return emptyList()
        }
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title = "Vertical expansion without a documented structural assessment",
                description =
                    "Storeys were added after the original construction and no engineering assessment " +
                        "of the original structure is documented.",
                priority = InspectionPriority.HIGH_INSPECTION_PRIORITY,
                element = ElementType.EXPANSION,
                sources = setOf(InformationSource.OWNER_DECLARED, InformationSource.RULE_ENGINE),
                technicalBasis =
                    "An added storey increases the gravity load carried by the existing columns, walls " +
                        "and foundations, and adds mass that raises seismic demand. Whether the original " +
                        "structure has enough reserve capacity is unknown until it is evaluated.",
                hypotheses =
                    listOf(
                        "The original structure may have reserve capacity for the added load.",
                        "Existing vertical elements or foundations may be carrying more load than intended.",
                    ),
                limitations = listOf(PHOTO_LIMITATION),
                missingInformation =
                    listOf(
                        "Dimensions and reinforcement of the original columns and walls.",
                        "Foundation type and soil conditions.",
                        "How the new storey is connected to the original structure.",
                    ),
                recommendedVerification =
                    "Ask a structural engineer to review the capacity of the original structure and " +
                        "foundation for the loads of the expansion.",
                references = listOf(KnowledgeCatalogue.EXISTING_STRUCTURES_ASSESSMENT),
            ),
        )
    }
}

/** Damaged concrete, exposed reinforcement or corrosion, reported once per affected element type. */
object VisibleDeteriorationRule : AssessmentRule {
    override val id = "visible-deterioration"

    private val INDICATORS =
        setOf(
            StructuralIndicator.CONCRETE_DETERIORATION,
            StructuralIndicator.EXPOSED_REINFORCEMENT,
            StructuralIndicator.CORROSION,
        )

    override fun evaluate(assessment: BuildingAssessment): List<AssessmentFinding> =
        assessment.observations
            .filter { it.indicator in INDICATORS }
            .groupBy { it.element }
            .map { (element, observations) ->
                AssessmentFinding(
                    id = "$id:${element.name.lowercase()}",
                    ruleId = id,
                    title = "Visible deterioration in a ${element.displayName()}",
                    description = observations.joinToString(separator = " ") { it.description },
                    priority = InspectionPriority.HIGH_INSPECTION_PRIORITY,
                    element = element,
                    sources = observations.sourcesWithRuleEngine(),
                    technicalBasis =
                        "Damaged concrete cover and corroding reinforcement can reduce the cross-section " +
                            "and bond of a load-bearing element over time. The extent cannot be judged " +
                            "from the surface alone.",
                    hypotheses =
                        listOf(
                            "Deterioration may be limited to the surface or finishes.",
                            "Reinforcement may have lost section due to corrosion.",
                        ),
                    limitations = listOf(PHOTO_LIMITATION),
                    missingInformation =
                        listOf(
                            "Depth and extent of the deterioration.",
                            "Cause of moisture exposure.",
                        ),
                    recommendedVerification =
                        "Have a qualified professional inspect the element on site before any repair is decided.",
                    observationIds = observations.map { it.id },
                    evidenceIds = observations.evidenceIds(),
                    references = listOf(KnowledgeCatalogue.EXISTING_STRUCTURES_ASSESSMENT),
                )
            }
}

/** One finding per observed crack, listing the possible causes instead of choosing one. */
object CrackingRule : AssessmentRule {
    override val id = "cracking"

    private val INDICATORS =
        setOf(
            StructuralIndicator.DIAGONAL_CRACK,
            StructuralIndicator.VERTICAL_CRACK,
            StructuralIndicator.HORIZONTAL_CRACK,
        )

    override fun evaluate(assessment: BuildingAssessment): List<AssessmentFinding> =
        assessment.observations
            .filter { it.indicator in INDICATORS }
            .map { observation ->
                AssessmentFinding(
                    id = "$id:${observation.id}",
                    ruleId = id,
                    title = "Possible ${observation.indicator.displayName()} in a ${observation.element.displayName()}",
                    description = observation.description,
                    priority = InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
                    element = observation.element,
                    sources = setOf(observation.source, InformationSource.RULE_ENGINE),
                    technicalBasis =
                        "A crack pattern alone does not identify its cause. The same pattern can come from " +
                            "structural actions or from non-structural movement of finishes.",
                    hypotheses = hypothesesFor(observation.indicator),
                    limitations =
                        listOf(
                            PHOTO_LIMITATION,
                            "Crack width, depth and activity cannot be measured from a photo.",
                        ),
                    missingInformation =
                        listOf(
                            "Whether the crack goes through the element or only the finish.",
                            "When it appeared and whether it is growing.",
                            "Whether similar cracks exist in other elements.",
                        ),
                    recommendedVerification =
                        "Monitor the crack and have a qualified professional determine its cause on site.",
                    observationIds = listOf(observation.id),
                    evidenceIds = observation.evidenceIds,
                    references = listOf(KnowledgeCatalogue.EXISTING_STRUCTURES_ASSESSMENT),
                )
            }

    private fun hypothesesFor(indicator: StructuralIndicator): List<String> =
        when (indicator) {
            StructuralIndicator.DIAGONAL_CRACK -> {
                listOf(
                    "In-plane shear demand, for example from past earthquakes.",
                    "Differential settlement of the foundation.",
                    "Shrinkage or thermal movement.",
                    "Cracking limited to plaster or finishes.",
                )
            }

            else -> {
                listOf(
                    "Shrinkage or thermal movement.",
                    "Separation between different materials or construction stages.",
                    "Structural action that requires on-site evaluation.",
                )
            }
        }
}

/** Without confirmed foundation information the screening cannot be complete. */
object UnknownFoundationRule : AssessmentRule {
    override val id = "unknown-foundation"

    override fun evaluate(assessment: BuildingAssessment): List<AssessmentFinding> {
        if (assessment.profile.hasFoundationInformation == Answer.YES) return emptyList()
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title = "Foundation capacity is unknown",
                description = "No information about the foundation type, depth or soil is available.",
                priority = InspectionPriority.INSUFFICIENT_INFORMATION,
                element = ElementType.FOUNDATION,
                sources = setOf(InformationSource.OWNER_DECLARED, InformationSource.RULE_ENGINE),
                technicalBasis =
                    "Every load in the building reaches the ground through the foundation. Without " +
                        "information about it, no conclusion about the load path can be complete.",
                limitations = listOf("Foundations are not visible in photographs."),
                missingInformation = listOf("Foundation type and depth.", "Soil conditions."),
                recommendedVerification =
                    "Look for construction records, or ask a professional whether an exploration is warranted.",
            ),
        )
    }
}
