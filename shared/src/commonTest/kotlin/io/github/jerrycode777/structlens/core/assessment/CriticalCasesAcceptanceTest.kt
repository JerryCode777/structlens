package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.BuildingUse
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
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

/**
 * The six situations the product must get right, checked end to end at engine level: findings,
 * overall priority, inspection plan and report are asserted together for each case.
 */
class CriticalCasesAcceptanceTest {
    private class Screening(
        assessment: BuildingAssessment,
    ) {
        val result = StructuralRuleEngine().evaluate(assessment)
        val plan = inspectionPlanFor(assessment)
        val report = buildAssessmentReport(assessment, result)

        fun finding(ruleId: String) = result.findings.single { it.ruleId == ruleId }

        fun ruleIds() = result.findings.map { it.ruleId }.toSet()
    }

    /** Every profile question answered in the most favourable way. */
    private val favourableProfile =
        BuildingProfile(
            country = "Peru",
            region = "Arequipa",
            storeys = 2,
            approximateAgeYears = 10,
            primaryMaterial = ConstructionMaterial.CONFINED_MASONRY,
            use = BuildingUse.RESIDENTIAL,
            hasVerticalExpansion = Answer.NO,
            hasStructuralDrawings = Answer.YES,
            builtWithProfessionalSupervision = Answer.YES,
            hasFoundationInformation = Answer.YES,
        )

    private fun assessment(
        profile: BuildingProfile = favourableProfile,
        evidence: List<Evidence> = fullCoverageEvidence(),
        observations: List<StructuralObservation> = emptyList(),
    ) = BuildingAssessment(
        id = "a1",
        title = "Acceptance case",
        profile = profile,
        evidence = evidence,
        observations = observations,
        drawings = attachedStructuralDrawings(),
    )

    private fun observation(
        indicator: StructuralIndicator,
        element: ElementType,
        source: InformationSource = InformationSource.AI_VISUAL_ANALYSIS,
        evidenceIds: List<String> = emptyList(),
    ) = StructuralObservation(
        id = "o-${indicator.name.lowercase()}",
        indicator = indicator,
        element = element,
        description = "Test observation.",
        source = source,
        confidence = EvidenceConfidence.MEDIUM,
        evidenceIds = evidenceIds,
    )

    @Test
    fun unassessedVerticalExpansion() {
        val screening =
            Screening(
                assessment(
                    favourableProfile.copy(hasVerticalExpansion = Answer.YES, expansionAssessedByEngineer = Answer.NO),
                ),
            )

        val finding = screening.finding(UnverifiedVerticalExpansionRule.id)
        assertEquals(setOf(UnverifiedVerticalExpansionRule.id), screening.ruleIds())
        assertEquals(InspectionPriority.HIGH_INSPECTION_PRIORITY, finding.priority)
        assertEquals(setOf(InformationSource.OWNER_DECLARED, InformationSource.RULE_ENGINE), finding.sources)
        assertTrue(finding.hypotheses.size > 1)
        assertEquals(InspectionPriority.HIGH_INSPECTION_PRIORITY, screening.result.overallPriority)
        assertFalse(screening.result.requiresSafetyInterrupt)

        assertTrue(screening.plan.isComplete)

        assertEquals(1, screening.report.findingCounts[InspectionPriority.HIGH_INSPECTION_PRIORITY])
        assertEquals(
            finding.recommendedVerification,
            screening.report.actions
                .single()
                .action,
        )
        assertTrue("Foundation type and soil conditions." in screening.report.unknowns)
    }

    @Test
    fun visibleDeterioration() {
        val screening =
            Screening(
                assessment(
                    observations =
                        listOf(
                            observation(
                                StructuralIndicator.EXPOSED_REINFORCEMENT,
                                ElementType.COLUMN,
                                evidenceIds = listOf("p-column"),
                            ),
                        ),
                ),
            )

        val finding = screening.finding(VisibleDeteriorationRule.id)
        assertEquals(setOf(VisibleDeteriorationRule.id), screening.ruleIds())
        assertEquals(InspectionPriority.HIGH_INSPECTION_PRIORITY, finding.priority)
        assertEquals(ElementType.COLUMN, finding.element)
        assertEquals(listOf("p-column"), finding.evidenceIds)
        assertEquals(setOf(InformationSource.AI_VISUAL_ANALYSIS, InformationSource.RULE_ENGINE), finding.sources)
        assertFalse(LOW_QUALITY_EVIDENCE_LIMITATION.english in finding.limitations)
        assertEquals(InspectionPriority.HIGH_INSPECTION_PRIORITY, screening.result.overallPriority)

        assertTrue(screening.plan.isComplete)

        assertEquals(
            InspectionPriority.HIGH_INSPECTION_PRIORITY,
            screening.report.actions
                .single()
                .priority,
        )
        assertTrue(PHOTO_LIMITATION.english in screening.report.limitations)
        assertTrue("Depth and extent of the deterioration." in screening.report.unknowns)
    }

    @Test
    fun insufficientOrLowQualityPhotos() {
        val evidence =
            fullCoverageEvidence().map {
                when (it.subject) {
                    ElementType.COLUMN -> it.copy(quality = EvidenceQuality.UNCLEAR)
                    ElementType.BEAM -> it.copy(quality = EvidenceQuality.INSUFFICIENT)
                    else -> it
                }
            }
        val crack =
            observation(StructuralIndicator.DIAGONAL_CRACK, ElementType.COLUMN, evidenceIds = listOf("p-column"))
        val screening = Screening(assessment(evidence = evidence, observations = listOf(crack)))

        val retakes = screening.result.findings.filter { it.ruleId == EvidenceQualityRule.id }
        assertEquals(listOf(ElementType.BEAM, ElementType.COLUMN), retakes.map { it.element })
        assertTrue(retakes.all { it.priority == InspectionPriority.INSUFFICIENT_INFORMATION })
        assertTrue(LOW_QUALITY_EVIDENCE_LIMITATION.english in screening.finding(CrackingRule.id).limitations)
        assertEquals(InspectionPriority.FURTHER_INVESTIGATION_REQUIRED, screening.result.overallPriority)

        assertEquals(
            listOf(
                ElementType.COLUMN to PhotoRequestReason.RETAKE_NEEDED,
                ElementType.BEAM to PhotoRequestReason.RETAKE_NEEDED,
            ),
            screening.plan.requests.map { it.subject to it.reason },
        )

        assertEquals(2, screening.report.findingCounts[InspectionPriority.INSUFFICIENT_INFORMATION])
        assertTrue(LOW_QUALITY_EVIDENCE_LIMITATION.english in screening.report.limitations)
        assertTrue(screening.report.actions.any { "Retake" in it.action })
    }

    @Test
    fun noVisibleDamageButUnknownFoundation() {
        for (answer in listOf(Answer.UNKNOWN, Answer.NO)) {
            val screening = Screening(assessment(favourableProfile.copy(hasFoundationInformation = answer)))

            assertEquals(setOf(UnknownFoundationRule.id), screening.ruleIds())
            assertEquals(InspectionPriority.INSUFFICIENT_INFORMATION, screening.result.overallPriority)
            assertNotEquals(InspectionPriority.NO_CONCERNING_INDICATORS, screening.report.overallPriority)

            assertTrue(screening.plan.isComplete)

            assertEquals(1, screening.report.findingCounts[InspectionPriority.INSUFFICIENT_INFORMATION])
            assertTrue("Foundation type and depth." in screening.report.unknowns)
            assertEquals(1, screening.report.actions.size)
        }
    }

    @Test
    fun aSafeOutcomeCannotBeReachedWithoutEvidence() {
        val onlyFacade = fullCoverageEvidence().filter { it.subject == ElementType.FACADE }
        val attempts =
            mapOf(
                "no photographs" to emptyList(),
                "one photograph" to onlyFacade,
                "photographs nobody reviewed" to
                    fullCoverageEvidence().map { it.copy(quality = EvidenceQuality.NOT_REVIEWED) },
                "unusable photographs" to fullCoverageEvidence().map { it.copy(quality = EvidenceQuality.UNCLEAR) },
            )

        for ((name, evidence) in attempts) {
            val screening = Screening(assessment(evidence = evidence))

            assertEquals(InspectionPriority.INSUFFICIENT_INFORMATION, screening.result.overallPriority, name)
            assertTrue(screening.result.findings.isNotEmpty(), name)
            assertTrue(screening.report.actions.isNotEmpty(), name)
            assertTrue(screening.report.unknowns.isNotEmpty(), name)
            assertTrue(SCREENING_LIMITATION.english in screening.report.limitations, name)
        }

        assertEquals(setOf(MissingEvidenceRule.id), Screening(assessment(evidence = emptyList())).ruleIds())
        assertFalse(Screening(assessment(evidence = emptyList())).plan.isComplete)
        assertFalse(Screening(assessment(evidence = onlyFacade)).plan.isComplete)

        // An unanswered profile cannot reach it either, however good the photographs are.
        val unanswered = Screening(assessment(profile = BuildingProfile()))
        assertEquals(InspectionPriority.INSUFFICIENT_INFORMATION, unanswered.result.overallPriority)

        // Only complete, sufficient evidence and a known foundation produce no finding, and even
        // then the report states its limits instead of claiming safety.
        val clean = Screening(assessment())
        assertTrue(clean.result.findings.isEmpty())
        assertEquals(InspectionPriority.NO_CONCERNING_INDICATORS, clean.result.overallPriority)
        assertEquals(listOf(SCREENING_LIMITATION.english, NO_FINDING_LIMITATION.english), clean.report.limitations)
    }

    @Test
    fun possibleImmediateDanger() {
        val leaning =
            observation(
                StructuralIndicator.VISIBLE_LEANING,
                ElementType.WHOLE_BUILDING,
                InformationSource.OWNER_DECLARED,
            )
        val screening = Screening(assessment(evidence = emptyList(), observations = listOf(leaning)))

        val finding = screening.result.findings.first()
        assertEquals(ImmediateDangerRule.id, finding.ruleId)
        assertEquals(InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION, finding.priority)
        assertTrue(InformationSource.OWNER_DECLARED in finding.sources)
        assertEquals(InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION, screening.result.overallPriority)
        assertTrue(screening.result.requiresSafetyInterrupt)

        assertTrue(screening.plan.isSuspendedForSafety)
        assertTrue(screening.plan.requests.isEmpty())
        assertFalse(screening.plan.isComplete)

        assertTrue(screening.report.requiresSafetyInterrupt)
        assertEquals(1, screening.report.findingCounts[InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION])
        assertEquals(
            finding.recommendedVerification,
            screening.report.actions
                .first()
                .action,
        )
    }
}
