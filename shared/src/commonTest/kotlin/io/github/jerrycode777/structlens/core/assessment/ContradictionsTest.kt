package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ContradictionsTest {
    private fun assessment(
        profile: BuildingProfile = BuildingProfile(),
        vararg observations: StructuralObservation,
    ) = BuildingAssessment(id = "a1", title = "Test", profile = profile, observations = observations.toList())

    private fun observation(
        indicator: StructuralIndicator,
        element: ElementType = ElementType.WALL,
        source: InformationSource = InformationSource.AI_VISUAL_ANALYSIS,
        id: String = "o1",
    ) = StructuralObservation(
        id = id,
        indicator = indicator,
        element = element,
        description = "Test observation.",
        source = source,
        confidence = EvidenceConfidence.MEDIUM,
    )

    @Test
    fun unknownAnswersContradictNothing() {
        assertTrue(detectContradictions(assessment()).isEmpty())
        assertTrue(
            detectContradictions(
                assessment(BuildingProfile(), observation(StructuralIndicator.DIAGONAL_CRACK, ElementType.EXPANSION)),
            ).isEmpty(),
        )
    }

    @Test
    fun oneStoreyWithADeclaredExpansionIsAContradiction() {
        val found =
            detectContradictions(assessment(BuildingProfile(storeys = 1, hasVerticalExpansion = Answer.YES))).single()

        assertEquals("single-storey-with-expansion", found.id)
        assertEquals(ContradictionKind.OWNER_STATEMENTS_DISAGREE, found.kind)
        assertEquals(setOf(ProfileField.STOREYS, ProfileField.HAS_VERTICAL_EXPANSION), found.profileFields)
        assertTrue(found.suggestedQuestion.endsWith("?"))
    }

    @Test
    fun severalStoreysWithAnExpansionAreConsistent() {
        assertTrue(
            detectContradictions(assessment(BuildingProfile(storeys = 2, hasVerticalExpansion = Answer.YES))).isEmpty(),
        )
    }

    @Test
    fun assessedExpansionWithoutAnExpansionIsAContradiction() {
        val profile = BuildingProfile(hasVerticalExpansion = Answer.NO, expansionAssessedByEngineer = Answer.YES)

        assertEquals("assessed-expansion-without-expansion", detectContradictions(assessment(profile)).single().id)
        assertTrue(
            detectContradictions(assessment(profile.copy(expansionAssessedByEngineer = Answer.NO))).isEmpty(),
        )
    }

    @Test
    fun aiObservationOnAnExpansionContradictsTheOwnerDeclaringNone() {
        val found =
            detectContradictions(
                assessment(
                    BuildingProfile(hasVerticalExpansion = Answer.NO),
                    observation(StructuralIndicator.DIAGONAL_CRACK, ElementType.EXPANSION),
                ),
            ).single()

        assertEquals(ContradictionKind.AI_OBSERVATION_DISAGREES_WITH_OWNER, found.kind)
        assertEquals(listOf("o1"), found.observationIds)
    }

    @Test
    fun ownerObservationAgainstOwnerAnswerIsReportedAsOwnerStatementsDisagreeing() {
        val found =
            detectContradictions(
                assessment(
                    BuildingProfile(hasVerticalExpansion = Answer.NO),
                    observation(
                        StructuralIndicator.DIAGONAL_CRACK,
                        ElementType.EXPANSION,
                        InformationSource.OWNER_DECLARED,
                    ),
                ),
            ).single()

        assertEquals(ContradictionKind.OWNER_STATEMENTS_DISAGREE, found.kind)
    }

    @Test
    fun observedMaterialSignsAgainstTheDeclaredMaterialAreContradictions() {
        val unconfined =
            detectContradictions(
                assessment(
                    BuildingProfile(primaryMaterial = ConstructionMaterial.CONFINED_MASONRY),
                    observation(StructuralIndicator.UNCONFINED_MASONRY),
                ),
            ).single()
        val concrete =
            detectContradictions(
                assessment(
                    BuildingProfile(primaryMaterial = ConstructionMaterial.ADOBE),
                    observation(StructuralIndicator.EXPOSED_REINFORCEMENT, ElementType.COLUMN),
                ),
            ).single()

        assertEquals("unconfined-masonry-declared-confined", unconfined.id)
        assertEquals("concrete-sign-declared-other-material", concrete.id)
        assertEquals(setOf(ProfileField.PRIMARY_MATERIAL), concrete.profileFields)
    }

    @Test
    fun exposedReinforcementIsConsistentWithConcreteOrConfinedMasonry() {
        for (material in listOf(ConstructionMaterial.REINFORCED_CONCRETE, ConstructionMaterial.CONFINED_MASONRY)) {
            assertTrue(
                detectContradictions(
                    assessment(
                        BuildingProfile(primaryMaterial = material),
                        observation(StructuralIndicator.EXPOSED_REINFORCEMENT, ElementType.COLUMN),
                    ),
                ).isEmpty(),
                material.name,
            )
        }
    }

    @Test
    fun detectionNeverChangesTheAssessmentAndIsDeterministic() {
        val conflicting =
            assessment(
                BuildingProfile(
                    storeys = 1,
                    hasVerticalExpansion = Answer.YES,
                    expansionAssessedByEngineer = Answer.NO,
                ),
            )
        val before = conflicting.copy()

        val first = detectContradictions(conflicting)

        assertEquals(before, conflicting)
        assertEquals(first, detectContradictions(conflicting))
        // The engine still treats the declared expansion as declared: the contradiction is not resolved.
        assertTrue(
            StructuralRuleEngine().evaluate(conflicting).findings.any {
                it.ruleId ==
                    UnverifiedVerticalExpansionRule.id
            },
        )
    }

    @Test
    fun demoCaseHasNoContradictions() {
        assertTrue(detectContradictions(DemoAssessments.unverifiedExpansion).isEmpty())
    }
}
