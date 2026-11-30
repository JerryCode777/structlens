package io.github.jerrycode777.structlens.core.knowledge

import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KnowledgeCatalogueTest {
    private fun findingsFor(indicator: StructuralIndicator) =
        StructuralRuleEngine()
            .evaluate(
                BuildingAssessment(
                    id = "a1",
                    title = "Test",
                    observations =
                        listOf(
                            StructuralObservation(
                                id = "o1",
                                indicator = indicator,
                                element = ElementType.WALL,
                                description = "Test observation.",
                                source = InformationSource.AI_VISUAL_ANALYSIS,
                                confidence = EvidenceConfidence.MEDIUM,
                            ),
                        ),
                ),
            ).findings

    @Test
    fun entriesAreIdentifiedByTitleAndPublisherAndAreUnique() {
        assertTrue(KnowledgeCatalogue.all.isNotEmpty())
        assertTrue(KnowledgeCatalogue.all.all { it.title.isNotBlank() && it.publisher.isNotBlank() })
        assertEquals(
            KnowledgeCatalogue.all.size,
            KnowledgeCatalogue.all
                .map { it.title }
                .toSet()
                .size,
        )
    }

    @Test
    fun entriesNeverCiteClausesSectionsOrFormulas() {
        val forbidden = listOf("clause", "section", "chapter", "table", "equation", "§", "=")

        for (reference in KnowledgeCatalogue.all) {
            val text = "${reference.title} ${reference.note.orEmpty()}".lowercase()
            assertFalse(forbidden.any { it in text }, reference.title)
        }
    }

    @Test
    fun everyReferenceOnAFindingComesFromTheCatalogue() {
        for (indicator in StructuralIndicator.entries) {
            val references = findingsFor(indicator).flatMap { it.references }

            assertTrue(KnowledgeCatalogue.all.containsAll(references), indicator.name)
        }
    }

    @Test
    fun configurationFindingsPointToScreeningAndEvaluationReferences() {
        val softStorey = findingsFor(StructuralIndicator.SOFT_STOREY).single { it.ruleId == "soft-storey" }

        assertEquals(
            listOf(KnowledgeCatalogue.rapidVisualScreening, KnowledgeCatalogue.seismicEvaluationOfExistingBuildings),
            softStorey.references,
        )
    }

    @Test
    fun nonStructuralHazardPointsToTheNonStructuralGuide() {
        val hazard =
            findingsFor(StructuralIndicator.NON_STRUCTURAL_HAZARD).single { it.ruleId == "non-structural-hazard" }

        assertTrue(KnowledgeCatalogue.nonStructuralEarthquakeDamage in hazard.references)
    }

    @Test
    fun findingsAboutMissingInformationCarryNoReference() {
        val insufficient = findingsFor(StructuralIndicator.SOFT_STOREY).filter { it.ruleId != "soft-storey" }

        assertTrue(insufficient.isNotEmpty())
        assertTrue(insufficient.all { it.references.isEmpty() })
    }
}
