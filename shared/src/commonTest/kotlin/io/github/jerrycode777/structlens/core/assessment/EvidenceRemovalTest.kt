package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.ObservationLocation
import io.github.jerrycode777.structlens.core.domain.PhotoRegion
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import io.github.jerrycode777.structlens.core.storage.withoutEvidence
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Removing a photograph removes what was seen only in it, and the rule engine then says what is left. */
class EvidenceRemovalTest {
    private val engine = StructuralRuleEngine()

    private fun seen(
        id: String,
        indicator: StructuralIndicator,
        element: ElementType,
        vararg photoIds: String,
        source: InformationSource = InformationSource.AI_VISUAL_ANALYSIS,
    ) = StructuralObservation(
        id = id,
        indicator = indicator,
        element = element,
        description = "Test observation.",
        source = source,
        confidence = EvidenceConfidence.MEDIUM,
        evidenceIds = photoIds.toList(),
        locations = photoIds.map { ObservationLocation(it, PhotoRegion.point(0.5, 0.5)) },
    )

    /** "p1" is the wall photo of the full set. */
    private val assessment =
        BuildingAssessment(
            id = "a1",
            title = "Removal",
            profile = KNOWN_BUILDING.copy(hasVerticalExpansion = Answer.NO),
            evidence = fullCoverageEvidence(),
            observations =
                listOf(
                    seen("o-crack", StructuralIndicator.DIAGONAL_CRACK, ElementType.WALL, "p1"),
                    seen("o-rust", StructuralIndicator.CORROSION, ElementType.COLUMN, "p-column", "p1"),
                    seen(
                        "o-leak",
                        StructuralIndicator.DIFFERENTIAL_SETTLEMENT,
                        ElementType.WALL,
                        source = InformationSource.OWNER_DECLARED,
                    ),
                ),
        )

    private fun ruleIds(assessment: BuildingAssessment) =
        engine
            .evaluate(assessment)
            .findings
            .map { it.ruleId }
            .toSet()

    @Test
    fun theObservationSeenOnlyInTheRemovedPhotoGoesAndItsFindingWithIt() {
        assertTrue(CrackingRule.id in ruleIds(assessment))

        val after = assessment.withoutEvidence("p1")

        assertTrue(after.evidence.none { it.id == "p1" })
        assertTrue(after.observations.none { it.id == "o-crack" })
        assertTrue(CrackingRule.id !in ruleIds(after))
        // The part of the building has no photograph any more, and the plan and the engine say so.
        assertEquals(listOf(ElementType.WALL), inspectionPlanFor(after).requests.map { it.subject })
        assertTrue(IncompletePhotoCoverageRule.id in ruleIds(after))
    }

    @Test
    fun anObservationThatAlsoRestsOnAnotherPhotoStaysWithoutTheRemovedOne() {
        val after = assessment.withoutEvidence("p1")

        val rust = after.observations.single { it.id == "o-rust" }
        assertEquals(listOf("p-column"), rust.evidenceIds)
        assertEquals(listOf("p-column"), rust.locations.map { it.evidenceId })
        assertTrue(VisibleDeteriorationRule.id in ruleIds(after))
        // Nothing left in the assessment points at the removed photograph.
        assertTrue(
            after.observations.none {
                "p1" in it.evidenceIds ||
                    it.locations.any { place -> place.evidenceId == "p1" }
            },
        )
        assertTrue(engine.evaluate(after).findings.none { "p1" in it.evidenceIds })
    }

    @Test
    fun whatTheOwnerDeclaredWithoutAPhotoIsKept() {
        val after = assessment.withoutEvidence("p1").withoutEvidence("p-column")

        assertEquals(listOf("o-leak"), after.observations.map { it.id })
        assertTrue(DifferentialSettlementRule.id in ruleIds(after))
        assertTrue(VisibleDeteriorationRule.id !in ruleIds(after))
    }

    @Test
    fun removingAPhotoThatIsNotThereChangesNothing() {
        assertSame(assessment, assessment.withoutEvidence("no-such-photo"))
    }

    @Test
    fun removingEveryPhotoLeavesAScreeningWithoutPhotographsNotAResult() {
        val after = assessment.evidence.fold(assessment) { current, photo -> current.withoutEvidence(photo.id) }

        assertTrue(after.evidence.isEmpty())
        assertTrue(MissingEvidenceRule.id in ruleIds(after))
        assertEquals(listOf("o-leak"), after.observations.map { it.id })
    }
}
