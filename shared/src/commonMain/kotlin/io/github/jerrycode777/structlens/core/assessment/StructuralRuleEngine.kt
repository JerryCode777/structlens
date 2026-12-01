package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.knowledge.KnowledgeCatalogue

/** Output of one evaluation: findings ordered by priority, and the most urgent priority among them. */
data class AssessmentResult(
    val findings: List<AssessmentFinding>,
    val overallPriority: InspectionPriority,
) {
    /** True when the normal inspection flow must stop and conservative safety guidance is shown. */
    val requiresSafetyInterrupt: Boolean
        get() = overallPriority == InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION
}

/**
 * Evaluates every rule against an assessment and orders the findings. It is the only source of
 * findings and priorities, and it is deterministic: the same assessment gives the same result.
 */
class StructuralRuleEngine(
    private val rules: List<AssessmentRule> = PreliminaryRules.all,
    private val regionalStrategies: List<RegionalAssessmentStrategy> = listOf(GenericRegionalStrategy),
) {
    /**
     * Evaluates [assessment] and writes the findings in [language]. The language changes wording
     * only: the same findings come back with the same ids, priorities, sources and order.
     */
    fun evaluate(
        assessment: BuildingAssessment,
        language: Language = Language.ENGLISH,
    ): AssessmentResult {
        val weakObservationIds = assessment.observationIdsBackedOnlyByLowQualityEvidence()
        val regionalRules =
            regionalStrategies.filter { it.appliesTo(assessment.profile) }.flatMap { it.additionalRules }
        val findings =
            (rules + regionalRules)
                .distinctBy { it.id }
                .flatMap { it.evaluate(assessment, language) }
                .map { it.withEvidenceQualityLimitation(weakObservationIds, language) }
                .map { it.copy(references = it.references.map { ref -> KnowledgeCatalogue.inLanguage(ref, language) }) }
                .sortedWith(compareBy({ it.priority }, { it.id }))
        val overall = findings.minOfOrNull { it.priority } ?: InspectionPriority.NO_CONCERNING_INDICATORS
        return AssessmentResult(findings, overall)
    }
}

/**
 * Applied by the engine to every rule's output, so no rule can forget to disclose that one of its
 * observations rests only on unclear or insufficient photographs. The retake finding itself is
 * skipped because it already says exactly that.
 */
private fun AssessmentFinding.withEvidenceQualityLimitation(
    weakObservationIds: Set<String>,
    language: Language,
): AssessmentFinding =
    if (ruleId == EvidenceQualityRule.id || observationIds.none { it in weakObservationIds }) {
        this
    } else {
        copy(
            limitations = limitations + LOW_QUALITY_EVIDENCE_LIMITATION[language],
            restsOnLowQualityEvidence = true,
        )
    }
