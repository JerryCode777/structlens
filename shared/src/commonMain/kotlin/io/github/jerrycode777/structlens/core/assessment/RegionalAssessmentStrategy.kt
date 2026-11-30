package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.BuildingProfile

/**
 * Seam for rules that only make sense in one country or region, for example construction practices
 * that are typical there. The engine asks every strategy whether it applies to the declared
 * location and, if so, evaluates its rules after the base rules.
 *
 * Implementations must stay pure, like every rule, and must not treat an unknown location as a
 * match: when the owner did not declare where the building is, only the generic strategy applies.
 */
interface RegionalAssessmentStrategy {
    val id: String

    /** Rules evaluated in addition to the base rule set when this strategy applies. */
    val additionalRules: List<AssessmentRule>

    fun appliesTo(profile: BuildingProfile): Boolean
}

/** Default strategy: applies everywhere and adds nothing to the base rules. */
object GenericRegionalStrategy : RegionalAssessmentStrategy {
    override val id = "generic"

    override val additionalRules: List<AssessmentRule> = emptyList()

    override fun appliesTo(profile: BuildingProfile): Boolean = true
}
