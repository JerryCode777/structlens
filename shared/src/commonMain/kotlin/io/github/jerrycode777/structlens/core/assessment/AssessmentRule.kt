package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment

/**
 * A deterministic, explicit screening rule. Rules are pure functions of the assessment: the same
 * input always yields the same findings, and no AI model can add, remove or alter them.
 */
interface AssessmentRule {
    val id: String

    fun evaluate(assessment: BuildingAssessment): List<AssessmentFinding>
}
