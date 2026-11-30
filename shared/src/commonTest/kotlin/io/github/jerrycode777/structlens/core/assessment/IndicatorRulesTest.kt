package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class IndicatorRulesTest {
    private val engine = StructuralRuleEngine()

    private data class Expectation(
        val rule: AssessmentRule,
        val indicator: StructuralIndicator,
        val priority: InspectionPriority,
    )

    private val expectations =
        listOf(
            Expectation(SoftStoreyRule, StructuralIndicator.SOFT_STOREY, InspectionPriority.HIGH_INSPECTION_PRIORITY),
            Expectation(ShortColumnRule, StructuralIndicator.SHORT_COLUMN, InspectionPriority.HIGH_INSPECTION_PRIORITY),
            Expectation(
                VerticalDiscontinuityRule,
                StructuralIndicator.VERTICAL_DISCONTINUITY,
                InspectionPriority.HIGH_INSPECTION_PRIORITY,
            ),
            Expectation(
                UnconfinedMasonryRule,
                StructuralIndicator.UNCONFINED_MASONRY,
                InspectionPriority.HIGH_INSPECTION_PRIORITY,
            ),
            Expectation(
                DifferentialSettlementRule,
                StructuralIndicator.DIFFERENTIAL_SETTLEMENT,
                InspectionPriority.HIGH_INSPECTION_PRIORITY,
            ),
            Expectation(
                PlanIrregularityRule,
                StructuralIndicator.PLAN_IRREGULARITY,
                InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
            ),
            Expectation(
                PoundingGapRule,
                StructuralIndicator.POUNDING_GAP,
                InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
            ),
            Expectation(
                NonStructuralHazardRule,
                StructuralIndicator.NON_STRUCTURAL_HAZARD,
                InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
            ),
        )

    private fun observation(
        indicator: StructuralIndicator,
        id: String = "o-${indicator.name}",
        element: ElementType = ElementType.WALL,
        source: InformationSource = InformationSource.AI_VISUAL_ANALYSIS,
    ) = StructuralObservation(
        id = id,
        indicator = indicator,
        element = element,
        description = "Test observation.",
        source = source,
        confidence = EvidenceConfidence.MEDIUM,
        evidenceIds = listOf("p1"),
    )

    private fun assessment(vararg observations: StructuralObservation) =
        BuildingAssessment(
            id = "a1",
            title = "Test",
            profile = BuildingProfile(hasFoundationInformation = Answer.YES),
            evidence = listOf(Evidence("p1", ElementType.WALL, "test://p1", EvidenceQuality.SUFFICIENT)),
            observations = observations.toList(),
        )

    private fun AssessmentFinding.ruleAuthoredText(): String =
        (listOf(title, technicalBasis, recommendedVerification) + hypotheses + limitations + missingInformation)
            .joinToString(separator = " ")

    @Test
    fun eachIndicatorRuleProducesATraceableFindingWithItsPriority() {
        for ((rule, indicator, priority) in expectations) {
            val result = engine.evaluate(assessment(observation(indicator)))

            val finding = result.findings.single()
            assertEquals(rule.id, finding.ruleId)
            assertEquals(priority, finding.priority, rule.id)
            assertEquals(priority, result.overallPriority, rule.id)
            assertEquals(listOf("o-${indicator.name}"), finding.observationIds)
            assertEquals(listOf("p1"), finding.evidenceIds)
            assertEquals(setOf(InformationSource.AI_VISUAL_ANALYSIS, InformationSource.RULE_ENGINE), finding.sources)
        }
    }

    @Test
    fun indicatorFindingsAreHypothesesNotDiagnoses() {
        for ((rule, indicator) in expectations) {
            val finding = rule.evaluate(assessment(observation(indicator))).single()

            assertTrue(finding.hypotheses.size > 1, rule.id)
            assertTrue(finding.missingInformation.isNotEmpty(), rule.id)
            assertTrue(finding.limitations.isNotEmpty(), rule.id)
            assertTrue(finding.recommendedVerification.isNotBlank(), rule.id)
        }
    }

    @Test
    fun ruleTextContainsNoNumbersSoItCannotCarryScoresOrDimensions() {
        for ((rule, indicator) in expectations) {
            val finding = rule.evaluate(assessment(observation(indicator))).single()

            assertFalse(finding.ruleAuthoredText().any { it.isDigit() || it == '%' }, rule.id)
        }
    }

    @Test
    fun observationsOfTheSameIndicatorAreGroupedByElement() {
        val findings =
            ShortColumnRule.evaluate(
                assessment(
                    observation(StructuralIndicator.SHORT_COLUMN, id = "o1", element = ElementType.COLUMN),
                    observation(StructuralIndicator.SHORT_COLUMN, id = "o2", element = ElementType.COLUMN),
                    observation(StructuralIndicator.SHORT_COLUMN, id = "o3", element = ElementType.FACADE),
                ),
            )

        assertEquals(listOf("short-column:column", "short-column:facade"), findings.map { it.id })
        assertEquals(listOf("o1", "o2"), findings.first().observationIds)
    }

    @Test
    fun rulesIgnoreOtherIndicators() {
        for ((rule, indicator) in expectations) {
            val other = StructuralIndicator.entries.first { it != indicator }

            assertTrue(rule.evaluate(assessment(observation(other))).isEmpty(), rule.id)
        }
    }

    @Test
    fun ownerDeclaredObservationKeepsItsSource() {
        val observation = observation(StructuralIndicator.SOFT_STOREY, source = InformationSource.OWNER_DECLARED)

        val finding = SoftStoreyRule.evaluate(assessment(observation)).single()

        assertEquals(setOf(InformationSource.OWNER_DECLARED, InformationSource.RULE_ENGINE), finding.sources)
    }

    @Test
    fun everyIndicatorIsHandledByAtLeastOneRule() {
        for (indicator in StructuralIndicator.entries) {
            val result = engine.evaluate(assessment(observation(indicator)))

            assertTrue(result.findings.isNotEmpty(), indicator.name)
            assertNotEquals(InspectionPriority.NO_CONCERNING_INDICATORS, result.overallPriority, indicator.name)
        }
    }
}
