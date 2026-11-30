package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EvidenceCoverageRulesTest {
    private val engine = StructuralRuleEngine()

    private fun assessment(
        evidence: List<Evidence>,
        hasVerticalExpansion: Answer = Answer.UNKNOWN,
    ) = BuildingAssessment(
        id = "a1",
        title = "Test",
        profile = BuildingProfile(hasFoundationInformation = Answer.YES, hasVerticalExpansion = hasVerticalExpansion),
        evidence = evidence,
    )

    @Test
    fun unreviewedPhotosKeepTheScreeningAtInsufficientInformation() {
        val evidence = fullCoverageEvidence().map { it.copy(quality = EvidenceQuality.NOT_REVIEWED) }

        val result = engine.evaluate(assessment(evidence))

        val finding = result.findings.single()
        assertEquals(UnreviewedEvidenceRule.id, finding.ruleId)
        assertEquals(evidence.map { it.id }, finding.evidenceIds)
        assertEquals(InspectionPriority.INSUFFICIENT_INFORMATION, result.overallPriority)
    }

    @Test
    fun subjectsWithoutAnyPhotographAreReportedTogether() {
        val evidence = fullCoverageEvidence().filter { it.subject in setOf(ElementType.FACADE, ElementType.WALL) }

        val result = engine.evaluate(assessment(evidence))

        val finding = result.findings.single()
        assertEquals(IncompletePhotoCoverageRule.id, finding.ruleId)
        assertEquals(5, finding.missingInformation.size)
        assertTrue("A photograph of the adjacent building." in finding.missingInformation)
        assertEquals(InspectionPriority.INSUFFICIENT_INFORMATION, result.overallPriority)
    }

    @Test
    fun expansionPhotoIsNotMissedWhenTheOwnerDeclaredNoExpansion() {
        val evidence = fullCoverageEvidence().filter { it.subject != ElementType.EXPANSION }

        assertTrue(IncompletePhotoCoverageRule.evaluate(assessment(evidence, Answer.NO)).isEmpty())
        assertEquals(1, IncompletePhotoCoverageRule.evaluate(assessment(evidence, Answer.UNKNOWN)).size)
    }

    @Test
    fun coverageRuleLeavesNoPhotosAndRetakesToTheOtherEvidenceRules() {
        assertTrue(IncompletePhotoCoverageRule.evaluate(assessment(emptyList())).isEmpty())

        val unclear = fullCoverageEvidence().map { it.copy(quality = EvidenceQuality.UNCLEAR) }
        assertTrue(IncompletePhotoCoverageRule.evaluate(assessment(unclear)).isEmpty())
    }

    @Test
    fun fullCoverageWithSufficientPhotosProducesNoEvidenceFinding() {
        assertTrue(engine.evaluate(assessment(fullCoverageEvidence())).findings.isEmpty())
    }
}
