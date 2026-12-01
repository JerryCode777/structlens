package io.github.jerrycode777.structlens.features.findings

import io.github.jerrycode777.structlens.core.assessment.EvidenceQualityRule
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WeakEvidenceTest {
    private val engine = StructuralRuleEngine()

    private fun crackedWall(
        quality: EvidenceQuality,
        evidenceIds: List<String> = listOf("p-wall"),
    ) = BuildingAssessment(
        id = "a-1",
        title = "Cracked wall house",
        evidence = listOf(Evidence("p-wall", ElementType.WALL, "a-1/p-wall.jpg", quality)),
        observations =
            listOf(
                StructuralObservation(
                    id = "o-crack",
                    indicator = StructuralIndicator.DIAGONAL_CRACK,
                    element = ElementType.WALL,
                    description = "A diagonal crack runs from the window corner.",
                    source = InformationSource.AI_VISUAL_ANALYSIS,
                    confidence = EvidenceConfidence.MEDIUM,
                    evidenceIds = evidenceIds,
                ),
            ),
    )

    /** The findings the engine flags as resting on weak evidence, which is what the list and the report mark. */
    private fun marked(assessment: BuildingAssessment): Set<String> =
        engine
            .evaluate(assessment)
            .findings
            .filter { it.restsOnLowQualityEvidence }
            .mapTo(mutableSetOf()) { it.id }

    @Test
    fun aFindingWhoseObservationRestsOnlyOnAnUnclearPhotoIsMarked() {
        val assessment = crackedWall(EvidenceQuality.UNCLEAR)
        // The retake finding is about the photograph itself, so it is not marked.
        val fromTheCrack =
            engine
                .evaluate(assessment)
                .findings
                .filter { "o-crack" in it.observationIds && it.ruleId != EvidenceQualityRule.id }

        assertTrue(fromTheCrack.isNotEmpty())
        assertEquals(fromTheCrack.mapTo(mutableSetOf()) { it.id }, marked(assessment))
    }

    @Test
    fun theSameFindingOnAClearPhotoOrWithoutAPhotoIsNotMarked() {
        assertEquals(emptySet(), marked(crackedWall(EvidenceQuality.SUFFICIENT)))
        assertEquals(emptySet(), marked(crackedWall(EvidenceQuality.UNCLEAR, evidenceIds = emptyList())))
    }

    @Test
    fun theMarkedFindingsAreExactlyThoseTheEngineGaveItsEvidenceQualityLimit() {
        val unclear = crackedWall(EvidenceQuality.UNCLEAR)
        val limitsOnClear =
            engine.evaluate(crackedWall(EvidenceQuality.SUFFICIENT)).findings.associate { it.id to it.limitations.size }
        // Compared by count, not by text: the engine adds one limit to a finding on weak photographs.
        val withExtraLimit =
            engine
                .evaluate(unclear)
                .findings
                .filter { it.ruleId != EvidenceQualityRule.id }
                .filter { it.limitations.size > (limitsOnClear[it.id] ?: Int.MAX_VALUE) }
                .mapTo(mutableSetOf()) { it.id }

        assertEquals(withExtraLimit, marked(unclear))
    }
}
