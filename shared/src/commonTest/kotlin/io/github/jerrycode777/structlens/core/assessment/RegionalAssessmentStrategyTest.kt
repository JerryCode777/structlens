package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RegionalAssessmentStrategyTest {
    private object TestRegionalRule : AssessmentRule {
        override val id = "test-regional-rule"

        override fun evaluate(
            assessment: BuildingAssessment,
            language: Language,
        ): List<AssessmentFinding> =
            listOf(
                AssessmentFinding(
                    id = id,
                    ruleId = id,
                    title = "Regional test finding",
                    description = "Produced by a regional rule in a test.",
                    priority = InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
                    element = ElementType.WHOLE_BUILDING,
                    sources = setOf(InformationSource.RULE_ENGINE),
                    technicalBasis = "Test.",
                    recommendedVerification = "Test.",
                ),
            )
    }

    private object TestlandStrategy : RegionalAssessmentStrategy {
        override val id = "testland"

        override val additionalRules = listOf<AssessmentRule>(TestRegionalRule)

        override fun appliesTo(profile: BuildingProfile): Boolean = profile.country == "Testland"
    }

    private val engine = StructuralRuleEngine(regionalStrategies = listOf(GenericRegionalStrategy, TestlandStrategy))

    private fun assessmentIn(country: String?) =
        BuildingAssessment(id = "a1", title = "Test", profile = BuildingProfile(country = country))

    @Test
    fun genericStrategyAppliesEverywhereAndAddsNoRules() {
        assertTrue(GenericRegionalStrategy.appliesTo(BuildingProfile()))
        assertTrue(GenericRegionalStrategy.additionalRules.isEmpty())
        assertEquals(
            StructuralRuleEngine(regionalStrategies = emptyList()).evaluate(DemoAssessments.unverifiedExpansion),
            StructuralRuleEngine().evaluate(DemoAssessments.unverifiedExpansion),
        )
    }

    @Test
    fun regionalRulesRunOnlyForMatchingLocations() {
        assertTrue(engine.evaluate(assessmentIn("Testland")).findings.any { it.ruleId == TestRegionalRule.id })
        assertFalse(engine.evaluate(assessmentIn("Elsewhere")).findings.any { it.ruleId == TestRegionalRule.id })
    }

    @Test
    fun unknownLocationDoesNotTriggerRegionalRules() {
        assertFalse(engine.evaluate(assessmentIn(null)).findings.any { it.ruleId == TestRegionalRule.id })
    }

    @Test
    fun regionalFindingsAreAddedToTheBaseFindingsAndSortedWithThem() {
        val base = StructuralRuleEngine().evaluate(assessmentIn("Testland"))

        val regional = engine.evaluate(assessmentIn("Testland"))

        assertEquals(base.findings.size + 1, regional.findings.size)
        assertTrue(regional.findings.containsAll(base.findings))
        assertEquals(regional.findings.sortedBy { it.priority }, regional.findings)
        assertEquals(InspectionPriority.FURTHER_INVESTIGATION_REQUIRED, regional.overallPriority)
    }

    @Test
    fun aRuleListedTwiceIsEvaluatedOnce() {
        val twice = StructuralRuleEngine(regionalStrategies = listOf(TestlandStrategy, TestlandStrategy))

        assertEquals(1, twice.evaluate(assessmentIn("Testland")).findings.count { it.ruleId == TestRegionalRule.id })
    }
}
