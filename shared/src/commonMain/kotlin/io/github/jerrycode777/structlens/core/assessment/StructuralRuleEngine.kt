package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.InspectionPriority

data class AssessmentResult(
    val findings: List<AssessmentFinding>,
    val overallPriority: InspectionPriority,
) {
    /** True when the normal inspection flow must stop and conservative safety guidance is shown. */
    val requiresSafetyInterrupt: Boolean
        get() = overallPriority == InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION
}

class StructuralRuleEngine(
    private val rules: List<AssessmentRule> = PreliminaryRules.all,
) {
    fun evaluate(assessment: BuildingAssessment): AssessmentResult {
        val findings =
            rules
                .flatMap { it.evaluate(assessment) }
                .sortedWith(compareBy({ it.priority }, { it.id }))
        val overall = findings.minOfOrNull { it.priority } ?: InspectionPriority.NO_CONCERNING_INDICATORS
        return AssessmentResult(findings, overall)
    }
}
