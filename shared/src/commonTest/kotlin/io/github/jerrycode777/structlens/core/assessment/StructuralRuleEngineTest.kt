package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class StructuralRuleEngineTest {
    private val engine = StructuralRuleEngine()

    private val facadePhoto = Evidence(id = "p1", subject = ElementType.FACADE, uri = "test://p1")

    private fun assessment(
        profile: BuildingProfile = BuildingProfile(),
        evidence: List<Evidence> = listOf(facadePhoto),
        observations: List<StructuralObservation> = emptyList(),
    ) = BuildingAssessment(
        id = "a1",
        title = "Test",
        profile = profile,
        evidence = evidence,
        observations = observations,
    )

    private fun observation(
        indicator: StructuralIndicator,
        element: ElementType = ElementType.WALL,
        source: InformationSource = InformationSource.AI_VISUAL_ANALYSIS,
    ) = StructuralObservation(
        id = "o-${indicator.name}",
        indicator = indicator,
        element = element,
        description = "Test observation.",
        source = source,
        confidence = EvidenceConfidence.MEDIUM,
        evidenceIds = listOf("p1"),
    )

    @Test
    fun unassessedVerticalExpansionIsHighPriority() {
        val result =
            engine.evaluate(
                assessment(BuildingProfile(hasVerticalExpansion = Answer.YES, expansionAssessedByEngineer = Answer.NO)),
            )

        val finding = result.findings.single { it.ruleId == UnverifiedVerticalExpansionRule.id }
        assertEquals(InspectionPriority.HIGH_INSPECTION_PRIORITY, finding.priority)
        assertEquals(InspectionPriority.HIGH_INSPECTION_PRIORITY, result.overallPriority)
        assertTrue(InformationSource.OWNER_DECLARED in finding.sources)
    }

    @Test
    fun expansionWithUnknownAssessmentIsStillFlagged() {
        val result = engine.evaluate(assessment(BuildingProfile(hasVerticalExpansion = Answer.YES)))

        assertTrue(result.findings.any { it.ruleId == UnverifiedVerticalExpansionRule.id })
    }

    @Test
    fun expansionAssessedByEngineerIsNotFlagged() {
        val result =
            engine.evaluate(
                assessment(
                    BuildingProfile(hasVerticalExpansion = Answer.YES, expansionAssessedByEngineer = Answer.YES),
                ),
            )

        assertFalse(result.findings.any { it.ruleId == UnverifiedVerticalExpansionRule.id })
    }

    @Test
    fun visibleDeteriorationIsHighPriorityAndTraceableToEvidence() {
        val result =
            engine.evaluate(
                assessment(
                    observations = listOf(observation(StructuralIndicator.EXPOSED_REINFORCEMENT, ElementType.COLUMN)),
                ),
            )

        val finding = result.findings.single { it.ruleId == VisibleDeteriorationRule.id }
        assertEquals(InspectionPriority.HIGH_INSPECTION_PRIORITY, finding.priority)
        assertEquals(listOf("p1"), finding.evidenceIds)
        assertTrue(InformationSource.AI_VISUAL_ANALYSIS in finding.sources)
    }

    @Test
    fun diagonalCrackYieldsSeveralHypothesesInsteadOfADiagnosis() {
        val result = engine.evaluate(assessment(observations = listOf(observation(StructuralIndicator.DIAGONAL_CRACK))))

        val finding = result.findings.single { it.ruleId == CrackingRule.id }
        assertEquals(InspectionPriority.FURTHER_INVESTIGATION_REQUIRED, finding.priority)
        assertTrue(finding.hypotheses.size > 1)
        assertTrue(finding.missingInformation.isNotEmpty())
    }

    @Test
    fun noVisibleDamageWithUnknownFoundationIsNeverReportedAsNoConcerns() {
        val result = engine.evaluate(assessment())

        assertEquals(InspectionPriority.INSUFFICIENT_INFORMATION, result.overallPriority)
        assertNotEquals(InspectionPriority.NO_CONCERNING_INDICATORS, result.overallPriority)
    }

    @Test
    fun missingPhotographsAreReportedAsInsufficientInformation() {
        val result = engine.evaluate(assessment(evidence = emptyList()))

        val finding = result.findings.single { it.ruleId == MissingEvidenceRule.id }
        assertEquals(InspectionPriority.INSUFFICIENT_INFORMATION, finding.priority)
    }

    @Test
    fun immediateDangerSignalInterruptsTheInspection() {
        val result =
            engine.evaluate(
                assessment(
                    observations =
                        listOf(
                            observation(
                                StructuralIndicator.VISIBLE_LEANING,
                                ElementType.WHOLE_BUILDING,
                                InformationSource.OWNER_DECLARED,
                            ),
                        ),
                ),
            )

        assertTrue(result.requiresSafetyInterrupt)
        assertEquals(ImmediateDangerRule.id, result.findings.first().ruleId)
    }

    @Test
    fun noConcerningIndicatorsRequiresEvidenceAndKnownFoundation() {
        val result =
            engine.evaluate(
                assessment(BuildingProfile(hasFoundationInformation = Answer.YES), evidence = fullCoverageEvidence()),
            )

        assertTrue(result.findings.isEmpty())
        assertEquals(InspectionPriority.NO_CONCERNING_INDICATORS, result.overallPriority)
        assertFalse(result.requiresSafetyInterrupt)
    }

    @Test
    fun evaluationIsDeterministic() {
        assertEquals(
            engine.evaluate(DemoAssessments.unverifiedExpansion),
            engine.evaluate(DemoAssessments.unverifiedExpansion),
        )
    }

    @Test
    fun demoCaseProducesFindingsOrderedByPriority() {
        val result = engine.evaluate(DemoAssessments.unverifiedExpansion)

        assertEquals(InspectionPriority.HIGH_INSPECTION_PRIORITY, result.overallPriority)
        assertEquals(result.findings.sortedBy { it.priority }, result.findings)
        assertEquals(6, result.findings.size)
    }
}
