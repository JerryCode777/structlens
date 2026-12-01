package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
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
import kotlin.test.assertTrue

class EvidenceQualityRuleTest {
    private val engine = StructuralRuleEngine()

    private fun photo(
        id: String,
        quality: EvidenceQuality,
        subject: ElementType = ElementType.COLUMN,
    ) = Evidence(id = id, subject = subject, uri = "test://$id", quality = quality)

    private fun crack(vararg evidenceIds: String) =
        StructuralObservation(
            id = "o1",
            indicator = StructuralIndicator.DIAGONAL_CRACK,
            element = ElementType.COLUMN,
            description = "Test observation.",
            source = InformationSource.AI_VISUAL_ANALYSIS,
            confidence = EvidenceConfidence.LOW,
            evidenceIds = evidenceIds.toList(),
        )

    private fun assessment(
        evidence: List<Evidence>,
        observations: List<StructuralObservation> = emptyList(),
    ) = BuildingAssessment(
        id = "a1",
        title = "Test",
        profile = BuildingProfile(hasFoundationInformation = Answer.YES),
        evidence = evidence,
        observations = observations,
    )

    @Test
    fun unclearAndInsufficientPhotosAskForARetake() {
        for (quality in listOf(EvidenceQuality.UNCLEAR, EvidenceQuality.INSUFFICIENT)) {
            val result = engine.evaluate(assessment(listOf(photo("p1", quality))))

            val finding = result.findings.single { it.ruleId == EvidenceQualityRule.id }
            assertEquals(InspectionPriority.INSUFFICIENT_INFORMATION, finding.priority)
            assertEquals(ElementType.COLUMN, finding.element)
            assertEquals(listOf("p1"), finding.evidenceIds)
            assertTrue("Retake" in finding.recommendedVerification)
            assertEquals(InspectionPriority.INSUFFICIENT_INFORMATION, result.overallPriority)
        }
    }

    @Test
    fun sufficientAndUnreviewedPhotosDoNotAskForARetake() {
        val result =
            engine.evaluate(
                assessment(
                    listOf(photo("p1", EvidenceQuality.SUFFICIENT), photo("p2", EvidenceQuality.NOT_REVIEWED)),
                ),
            )

        assertFalse(result.findings.any { it.ruleId == EvidenceQualityRule.id })
    }

    @Test
    fun lowQualityPhotosAreGroupedIntoOneFindingPerSubject() {
        val result =
            engine.evaluate(
                assessment(
                    listOf(
                        photo("p1", EvidenceQuality.UNCLEAR),
                        photo("p2", EvidenceQuality.INSUFFICIENT),
                        photo("p3", EvidenceQuality.UNCLEAR, ElementType.BEAM),
                    ),
                ),
            )

        val findings = result.findings.filter { it.ruleId == EvidenceQualityRule.id }
        assertEquals(listOf("evidence-quality:beam", "evidence-quality:column"), findings.map { it.id })
        assertEquals(listOf("p1", "p2"), findings.last().evidenceIds)
    }

    @Test
    fun findingBackedOnlyByLowQualityPhotosSaysSoInItsLimitations() {
        val result =
            engine.evaluate(
                assessment(
                    evidence = listOf(photo("p1", EvidenceQuality.UNCLEAR), photo("p2", EvidenceQuality.INSUFFICIENT)),
                    observations = listOf(crack("p1", "p2")),
                ),
            )

        val cracking = result.findings.single { it.ruleId == CrackingRule.id }
        assertTrue(LOW_QUALITY_EVIDENCE_LIMITATION.english in cracking.limitations)
        val retake = result.findings.single { it.ruleId == EvidenceQualityRule.id }
        assertEquals(listOf("o1"), retake.observationIds)
        assertFalse(LOW_QUALITY_EVIDENCE_LIMITATION.english in retake.limitations)
    }

    @Test
    fun findingWithAtLeastOneSufficientPhotoIsNotMarked() {
        val result =
            engine.evaluate(
                assessment(
                    evidence = listOf(photo("p1", EvidenceQuality.UNCLEAR), photo("p2", EvidenceQuality.SUFFICIENT)),
                    observations = listOf(crack("p1", "p2")),
                ),
            )

        val cracking = result.findings.single { it.ruleId == CrackingRule.id }
        assertFalse(LOW_QUALITY_EVIDENCE_LIMITATION.english in cracking.limitations)
    }

    @Test
    fun observationWithoutPhotosIsNotMarked() {
        val result =
            engine.evaluate(
                assessment(evidence = listOf(photo("p1", EvidenceQuality.UNCLEAR)), observations = listOf(crack())),
            )

        val cracking = result.findings.single { it.ruleId == CrackingRule.id }
        assertFalse(LOW_QUALITY_EVIDENCE_LIMITATION.english in cracking.limitations)
    }
}
