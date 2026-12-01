package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.Language

/**
 * A deterministic, explicit screening rule. Rules are pure functions of the assessment: the same
 * input always yields the same findings, and no AI model can add, remove or alter them.
 */
interface AssessmentRule {
    /** Stable identifier, used as the `ruleId` of every finding this rule produces. */
    val id: String

    /**
     * Returns the findings for [assessment], or an empty list when the rule does not apply.
     *
     * [language] chooses the wording only. Which findings are returned, their ids, priorities,
     * sources and order must be the same in every language.
     */
    fun evaluate(
        assessment: BuildingAssessment,
        language: Language = Language.ENGLISH,
    ): List<AssessmentFinding>
}
