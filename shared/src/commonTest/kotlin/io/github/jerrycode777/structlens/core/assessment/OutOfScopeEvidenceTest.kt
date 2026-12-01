package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.PhotoScopeIssue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * A photograph the review found not to show a home is treated as if its subject had not been
 * photographed. It is not a poor photograph of the building: asking to "retake" it would be wrong.
 */
class OutOfScopeEvidenceTest {
    private val engine = StructuralRuleEngine()

    private val notAHome =
        Evidence(
            id = "p-bridge",
            subject = ElementType.FACADE,
            uri = "test://p-bridge",
            quality = EvidenceQuality.INSUFFICIENT,
            scopeIssue = PhotoScopeIssue.NOT_A_BUILDING,
        )

    private fun assessment(evidence: List<Evidence>) =
        BuildingAssessment(
            id = "a1",
            title = "Scope",
            profile = KNOWN_BUILDING.copy(hasVerticalExpansion = Answer.NO),
            evidence = evidence,
        )

    private val facadeReplacedByABridge =
        assessment(fullCoverageEvidence().filterNot { it.subject == ElementType.FACADE } + notAHome)

    @Test
    fun thePlanAsksForTheSubjectAsNotPhotographedInsteadOfARetake() {
        val request = inspectionPlanFor(facadeReplacedByABridge).requests.single()

        assertEquals(ElementType.FACADE, request.subject)
        assertEquals(PhotoRequestReason.NOT_PHOTOGRAPHED, request.reason)
    }

    @Test
    fun theCoverageRuleReportsItAndTheRetakeRuleDoesNot() {
        for (language in Language.entries) {
            val result = engine.evaluate(facadeReplacedByABridge, language)

            assertEquals(listOf(IncompletePhotoCoverageRule.id), result.findings.map { it.ruleId })
            assertEquals(InspectionPriority.INSUFFICIENT_INFORMATION, result.overallPriority)
            val texts = result.findings.single().let { listOf(it.title, it.description) + it.missingInformation }
            assertTrue(texts.none { "retaken" in it || "blurred" in it || "volver a tomar" in it || "borrosa" in it })
        }
        assertTrue(
            "facade" in
                engine
                    .evaluate(facadeReplacedByABridge)
                    .findings
                    .single()
                    .description,
        )
    }

    @Test
    fun aGenuinelyPoorPhotographOfTheBuildingIsStillARetake() {
        val blurred = notAHome.copy(id = "p-blurred", scopeIssue = null)
        val withBlurredFacade =
            assessment(fullCoverageEvidence().filterNot { it.subject == ElementType.FACADE } + blurred)

        assertEquals(PhotoRequestReason.RETAKE_NEEDED, inspectionPlanFor(withBlurredFacade).requests.single().reason)
        assertEquals(listOf(EvidenceQualityRule.id), engine.evaluate(withBlurredFacade).findings.map { it.ruleId })
    }

    @Test
    fun aGoodPhotographOfTheSameSubjectStillCovers() {
        val both = assessment(fullCoverageEvidence() + notAHome)

        assertTrue(inspectionPlanFor(both).isComplete)
        assertTrue(engine.evaluate(both).findings.isEmpty())
    }

    @Test
    fun onlyPhotographsThatDoNotShowAHomeCountAsNoPhotographsAtAll() {
        val onlyTheBridge = assessment(listOf(notAHome))
        val result = engine.evaluate(onlyTheBridge)

        assertEquals(listOf(MissingEvidenceRule.id), result.findings.map { it.ruleId })
        assertEquals(InspectionPriority.INSUFFICIENT_INFORMATION, result.overallPriority)
        assertFalse(inspectionPlanFor(onlyTheBridge).isComplete)
        assertTrue(inspectionPlanFor(onlyTheBridge).requests.all { it.reason == PhotoRequestReason.NOT_PHOTOGRAPHED })
    }

    @Test
    fun theEngineFlagsFindingsThatRestOnWeakEvidenceAndOnlyThose() {
        val result = engine.evaluate(facadeReplacedByABridge)
        val demoFindings = engine.evaluate(DemoAssessments.unverifiedExpansion).findings

        assertTrue(result.findings.none { it.restsOnLowQualityEvidence })
        assertTrue(demoFindings.any { it.restsOnLowQualityEvidence })
        for (finding in demoFindings) {
            assertEquals(
                LOW_QUALITY_EVIDENCE_LIMITATION.english in finding.limitations,
                finding.restsOnLowQualityEvidence,
                finding.id,
            )
        }
    }
}
