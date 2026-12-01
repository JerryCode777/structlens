package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.EngineeringReference
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.Localized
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
    private val title: Localized<String>,
    private val technicalBasis: Localized<String>,
    private val hypotheses: Localized<List<String>>,
    private val missingInformation: Localized<List<String>>,
    private val recommendedVerification: Localized<String>,
    private val extraLimitation: Localized<String>? = null,
    private val references: List<EngineeringReference> = emptyList(),
) : AssessmentRule {
    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> =
        assessment.observations
            .filter { it.indicator == indicator }
            .groupBy { it.element }
            .map { (element, observations) ->
                AssessmentFinding(
                    id = "$id:${element.name.lowercase()}",
                    ruleId = id,
                    title = title[language],
                    description = observations.joinToString(separator = " ") { it.description },
                    priority = priority,
                    element = element,
                    sources = observations.sourcesWithRuleEngine(),
                    technicalBasis = technicalBasis[language],
                    hypotheses = hypotheses[language],
                    limitations = listOfNotNull(PHOTO_LIMITATION[language], extraLimitation?.get(language)),
                    missingInformation = missingInformation[language],
                    recommendedVerification = recommendedVerification[language],
                    observationIds = observations.map { it.id },
                    evidenceIds = observations.evidenceIds(),
                    references = references,
                )
            }
}
