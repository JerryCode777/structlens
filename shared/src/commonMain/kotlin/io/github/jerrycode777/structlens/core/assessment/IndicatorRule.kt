package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EngineeringReference
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator

/**
 * A rule that reacts to one [indicator] and produces one finding per affected element type.
 *
 * It only carries text and a priority: the finding always lists several competing [hypotheses],
 * because a visible indicator is a reason to look closer and never a diagnosis.
 */
internal class IndicatorRule(
    override val id: String,
    private val indicator: StructuralIndicator,
    private val priority: InspectionPriority,
    private val title: (ElementType) -> String,
    private val technicalBasis: String,
    private val hypotheses: List<String>,
    private val missingInformation: List<String>,
    private val recommendedVerification: String,
    private val limitations: List<String> = listOf(PHOTO_LIMITATION),
    private val references: List<EngineeringReference> = emptyList(),
) : AssessmentRule {
    override fun evaluate(assessment: BuildingAssessment): List<AssessmentFinding> =
        assessment.observations
            .filter { it.indicator == indicator }
            .groupBy { it.element }
            .map { (element, observations) ->
                AssessmentFinding(
                    id = "$id:${element.name.lowercase()}",
                    ruleId = id,
                    title = title(element),
                    description = observations.joinToString(separator = " ") { it.description },
                    priority = priority,
                    element = element,
                    sources = observations.sourcesWithRuleEngine(),
                    technicalBasis = technicalBasis,
                    hypotheses = hypotheses,
                    limitations = limitations,
                    missingInformation = missingInformation,
                    recommendedVerification = recommendedVerification,
                    observationIds = observations.map { it.id },
                    evidenceIds = observations.evidenceIds(),
                    references = references,
                )
            }
}
