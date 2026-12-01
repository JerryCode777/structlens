package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.agent.VerdictLanguage
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** One test per defect found by the external technical review of the rules. */
class ReviewFixesTest {
    private val engine = StructuralRuleEngine()

    private fun assessment(
        profile: BuildingProfile = KNOWN_BUILDING,
        observations: List<StructuralObservation> = emptyList(),
    ) = BuildingAssessment(
        id = "a1",
        title = "Review",
        profile = profile,
        evidence = fullCoverageEvidence(),
        observations = observations,
    )

    private fun observation(
        indicator: StructuralIndicator,
        element: ElementType = ElementType.WALL,
    ) = StructuralObservation(
        id = "o-${indicator.name.lowercase()}",
        indicator = indicator,
        element = element,
        description = "Test observation.",
        source = InformationSource.AI_VISUAL_ANALYSIS,
        confidence = EvidenceConfidence.MEDIUM,
        evidenceIds = listOf("p1"),
    )

    private fun finding(
        ruleId: String,
        assessment: BuildingAssessment,
        language: Language = Language.ENGLISH,
    ): AssessmentFinding = engine.evaluate(assessment, language).findings.single { it.ruleId == ruleId }

    private fun AssessmentFinding.texts(): List<String> =
        listOf(title, description, technicalBasis, recommendedVerification) + hypotheses + limitations +
            missingInformation

    // 1. "No findings" needs to know what kind of building it is.

    @Test
    fun anUncharacterisedBuildingCannotEndWithNoFindings() {
        val uncharacterised = BuildingProfile(hasVerticalExpansion = Answer.NO, hasFoundationInformation = Answer.YES)
        val result = engine.evaluate(assessment(uncharacterised))

        assertEquals(listOf(IncompleteProfileRule.id), result.findings.map { it.ruleId })
        assertEquals(InspectionPriority.INSUFFICIENT_INFORMATION, result.overallPriority)
        val finding = result.findings.single()
        assertEquals(2, finding.missingInformation.size)
        assertEquals(setOf(InformationSource.OWNER_DECLARED, InformationSource.RULE_ENGINE), finding.sources)
    }

    @Test
    fun eachDecisiveUnknownIsNamedOnItsOwn() {
        val noMaterial =
            finding(
                IncompleteProfileRule.id,
                assessment(KNOWN_BUILDING.copy(primaryMaterial = ConstructionMaterial.UNKNOWN)),
            )
        val noStoreys = finding(IncompleteProfileRule.id, assessment(KNOWN_BUILDING.copy(storeys = null)))

        assertEquals(listOf("What the building is mainly built of."), noMaterial.missingInformation)
        assertEquals(listOf("How many storeys the building has."), noStoreys.missingInformation)
        assertNotEquals(
            noStoreys.missingInformation,
            finding(IncompleteProfileRule.id, assessment(KNOWN_BUILDING.copy(storeys = null)), Language.SPANISH)
                .missingInformation,
        )
    }

    @Test
    fun aCharacterisedBuildingWithUnknownUseAndLocationStillReachesNoFindings() {
        // Use and location are not decisive: they stay in the report's unknowns instead.
        val result = engine.evaluate(assessment(KNOWN_BUILDING.copy(hasVerticalExpansion = Answer.NO)))
        val report = buildAssessmentReport(assessment(KNOWN_BUILDING.copy(hasVerticalExpansion = Answer.NO)), result)

        assertTrue(result.findings.isEmpty())
        assertEquals(InspectionPriority.NO_CONCERNING_INDICATORS, result.overallPriority)
        assertTrue("Use of the building." in report.unknowns)
        assertTrue("Location of the building (country and region)." in report.unknowns)
    }

    @Test
    fun aPhotoNobodyReviewedCountsForThePlanButNeverReachesNoFindings() {
        val waiting =
            assessment().copy(
                evidence =
                    fullCoverageEvidence().map {
                        it.copy(quality = EvidenceQuality.NOT_REVIEWED)
                    },
            )

        assertTrue(inspectionPlanFor(waiting).isComplete)
        assertEquals(InspectionPriority.INSUFFICIENT_INFORMATION, engine.evaluate(waiting).overallPriority)
        assertTrue(engine.evaluate(waiting).findings.any { it.ruleId == UnreviewedEvidenceRule.id })
    }

    // 3. The expansion finding says what the owner actually answered.

    @Test
    fun theExpansionFindingDistinguishesNotAssessedFromNotKnown() {
        val expanded = KNOWN_BUILDING.copy(hasVerticalExpansion = Answer.YES)
        for (language in Language.entries) {
            val declaredNo =
                finding(
                    UnverifiedVerticalExpansionRule.id,
                    assessment(expanded.copy(expansionAssessedByEngineer = Answer.NO)),
                    language,
                )
            val notKnown = finding(UnverifiedVerticalExpansionRule.id, assessment(expanded), language)

            assertNotEquals(declaredNo.title, notKnown.title)
            assertNotEquals(declaredNo.description, notKnown.description)
            assertEquals(declaredNo.priority, notKnown.priority)
            assertEquals(declaredNo.id, notKnown.id)
            assertEquals(declaredNo.hypotheses, notKnown.hypotheses)
        }
        val declaredNo =
            finding(
                UnverifiedVerticalExpansionRule.id,
                assessment(expanded.copy(expansionAssessedByEngineer = Answer.NO)),
            )
        val notKnown = finding(UnverifiedVerticalExpansionRule.id, assessment(expanded))
        assertTrue("declares that no engineer" in declaredNo.description)
        assertTrue("does not know whether" in notKnown.description)
        assertFalse("documented" in declaredNo.title + notKnown.title)
    }

    @Test
    fun theExpansionFindingOffersNoFavourableOpinion() {
        val expanded = assessment(KNOWN_BUILDING.copy(hasVerticalExpansion = Answer.YES))
        for (language in Language.entries) {
            val hypotheses = finding(UnverifiedVerticalExpansionRule.id, expanded, language).hypotheses
            assertTrue(hypotheses.size > 1)
            assertTrue(
                hypotheses.none { "may have reserve capacity" in it || "puede tener capacidad de reserva" in it },
            )
        }
        assertTrue(
            finding(UnverifiedVerticalExpansionRule.id, expanded).hypotheses.any { "not known how, or whether" in it },
        )
    }

    // 4. A foundation can be partly exposed; what a photograph cannot give is the whole picture.

    @Test
    fun foundationTextDoesNotClaimThatFoundationsAreNeverVisible() {
        val unknownFoundation = assessment(KNOWN_BUILDING.copy(hasFoundationInformation = Answer.UNKNOWN))
        val settlement = assessment(observations = listOf(observation(StructuralIndicator.DIFFERENTIAL_SETTLEMENT)))
        val texts =
            Language.entries.flatMap { language ->
                finding(UnknownFoundationRule.id, unknownFoundation, language).texts() +
                    finding(DifferentialSettlementRule.id, settlement, language).texts()
            }

        assertTrue(texts.none { "not visible" in it || "no se ve" in it }, texts.joinToString("\n"))
        assertTrue(FOUNDATION_LIMITATION.english in finding(UnknownFoundationRule.id, unknownFoundation).limitations)
        assertTrue("even where part of it is exposed" in FOUNDATION_LIMITATION.english)
    }

    // 5. The plan follows the material.

    @Test
    fun wallBearingBuildingsAreNotAskedForColumnsBeamsOrJoints() {
        for (material in listOf(ConstructionMaterial.ADOBE, ConstructionMaterial.UNREINFORCED_MASONRY)) {
            val building =
                BuildingAssessment(id = "a1", title = "Walls", profile = BuildingProfile(primaryMaterial = material))
            val english = inspectionPlanFor(building).requests
            val spanish = inspectionPlanFor(building, Language.SPANISH).requests

            assertEquals(
                listOf(ElementType.FACADE, ElementType.WALL, ElementType.EXPANSION, ElementType.ADJACENT_BUILDING),
                english.map { it.subject },
                material.name,
            )
            val wall = english.single { it.subject == ElementType.WALL }
            assertTrue("the walls carry the weight" in wall.purpose)
            assertTrue("corner" in wall.guidance && "roof" in wall.guidance)
            assertTrue("safe, accessible place" in wall.guidance)
            assertTrue("esquina" in spanish.single { it.subject == ElementType.WALL }.guidance)
            assertEquals(english.map { it.subject }, spanish.map { it.subject })
        }
    }

    @Test
    fun otherMaterialsAndAnUnknownMaterialAreStillAskedForEverything() {
        val others =
            ConstructionMaterial.entries - ConstructionMaterial.ADOBE - ConstructionMaterial.UNREINFORCED_MASONRY
        for (material in others) {
            val building =
                BuildingAssessment(id = "a1", title = "Frame", profile = BuildingProfile(primaryMaterial = material))

            assertEquals(PLANNED_PHOTO_SUBJECTS, inspectionPlanFor(building).requests.map { it.subject }, material.name)
        }
    }

    @Test
    fun aWallBearingBuildingWithItsPhotosIsNotHeldBackByMissingColumnPhotos() {
        val adobe = KNOWN_BUILDING.copy(primaryMaterial = ConstructionMaterial.ADOBE, hasVerticalExpansion = Answer.NO)
        val wallBearingSubjects = setOf(ElementType.FACADE, ElementType.WALL, ElementType.ADJACENT_BUILDING)
        val photographed =
            assessment(adobe).copy(evidence = fullCoverageEvidence().filter { it.subject in wallBearingSubjects })

        assertTrue(inspectionPlanFor(photographed).isComplete)
        assertTrue(engine.evaluate(photographed).findings.none { it.ruleId == IncompletePhotoCoverageRule.id })
    }

    @Test
    fun theColumnRequestDoesNotRankColumnsAboveEverythingElse() {
        val requests =
            Language.entries.flatMap { inspectionPlanFor(BuildingAssessment(id = "a1", title = "Any"), it).requests }

        assertTrue(requests.none { "matters most" in it.purpose || "lo que más importa" in it.purpose })
    }

    // 6. A sign in concrete in a building declared as another material is a question, not an error.

    @Test
    fun theConcreteContradictionAsksWhereEachMaterialIsInsteadOfDenyingConcrete() {
        val adobeWithConcreteSign =
            assessment(
                KNOWN_BUILDING.copy(primaryMaterial = ConstructionMaterial.ADOBE),
                listOf(observation(StructuralIndicator.EXPOSED_REINFORCEMENT, ElementType.COLUMN)),
            )
        val english =
            detectContradictions(adobeWithConcreteSign).single {
                it.id ==
                    "concrete-sign-declared-other-material"
            }
        val spanish =
            detectContradictions(adobeWithConcreteSign, Language.SPANISH)
                .single { it.id == "concrete-sign-declared-other-material" }

        assertFalse("has no reinforced concrete" in english.description)
        assertFalse("no tiene elementos de concreto armado" in spanish.description)
        assertTrue("Both can be true" in english.description)
        assertTrue("Which parts of the building" in english.suggestedQuestion)
        assertTrue("stages" in english.suggestedQuestion && "etapas" in spanish.suggestedQuestion)
    }

    // 7. Confinement and reinforcement are different things, and a partition is not a hazard by itself.

    @Test
    fun unconfinedMasonryKeepsConfinementAndReinforcementApart() {
        val masonry = assessment(observations = listOf(observation(StructuralIndicator.UNCONFINED_MASONRY)))
        val finding = finding(UnconfinedMasonryRule.id, masonry)

        assertTrue(finding.hypotheses.any { "reinforced inside without having confining columns" in it })
        assertTrue(finding.missingInformation.any { "reinforcement inside" in it })
        assertTrue(finding.texts().none { "falling hazard" in it })
        assertTrue(finding.hypotheses.any { "partition" in it && "should then be checked" in it })
        assertTrue(
            finding(UnconfinedMasonryRule.id, masonry, Language.SPANISH).texts().none { "peligro de caída" in it },
        )
    }

    // 8. Rust is not always reinforcement inside a loaded element.

    @Test
    fun deteriorationNamesTheDifferentThingsRustCanBe() {
        val rust = assessment(observations = listOf(observation(StructuralIndicator.CORROSION, ElementType.COLUMN)))
        val english = finding(VisibleDeteriorationRule.id, rust)
        val spanish = finding(VisibleDeteriorationRule.id, rust, Language.SPANISH)

        for (case in listOf("future storey", "steel section", "reinforcement")) {
            assertTrue(english.hypotheses.any { case in it.lowercase() }, case)
        }
        for (case in listOf("piso futuro", "perfil de acero", "acero de refuerzo")) {
            assertTrue(spanish.hypotheses.any { case in it.lowercase() }, case)
        }
        assertTrue(english.missingInformation.first().startsWith("What exactly is deteriorated"))
    }

    // 9. The title says what is seen, and flexible and weak are two hypotheses.

    @Test
    fun theOpenStoreyTitleDescribesWhatIsSeenAndKeepsFlexibleAndWeakApart() {
        val open = assessment(observations = listOf(observation(StructuralIndicator.SOFT_STOREY, ElementType.FACADE)))
        val english = finding(SoftStoreyRule.id, open)
        val spanish = finding(SoftStoreyRule.id, open, Language.SPANISH)

        assertEquals("A storey that looks more open than the ones above", english.title)
        assertFalse("blando" in spanish.title)
        assertTrue(english.hypotheses.any { "more flexible" in it && "weaker" !in it })
        assertTrue(english.hypotheses.any { "weaker" in it && "more flexible" !in it })
        assertEquals(english.hypotheses.size, spanish.hypotheses.size)
    }

    // 10. Nothing in a recommendation reads as "wait and see".

    @Test
    fun recommendationsPutTheProfessionalFirstAndDoNotSuggestWaiting() {
        val observed =
            assessment(
                observations =
                    listOf(
                        observation(StructuralIndicator.DIAGONAL_CRACK),
                        observation(StructuralIndicator.DIFFERENTIAL_SETTLEMENT, ElementType.FOUNDATION),
                    ),
            )
        for (ruleId in listOf(CrackingRule.id, DifferentialSettlementRule.id)) {
            val english = finding(ruleId, observed).recommendedVerification
            val spanish = finding(ruleId, observed, Language.SPANISH).recommendedVerification

            assertFalse(english.startsWith("Monitor"), english)
            assertFalse(spanish.startsWith("Vigila"), spanish)
            assertTrue("qualified professional" in english.substringBefore('.'), english)
            assertTrue("profesional calificado" in spanish.substringBefore('.'), spanish)
        }
        assertEquals(
            InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
            finding(CrackingRule.id, observed).priority,
        )
    }

    // 11. A sign seen only in a weak photograph is kept, with its priority, and marked.

    @Test
    fun aSignFromAnUnclearPhotographKeepsItsPriorityAndGainsALimitation() {
        val sign = listOf(observation(StructuralIndicator.EXPOSED_REINFORCEMENT, ElementType.COLUMN))
        val clear = assessment(observations = sign)
        val unclear =
            clear.copy(
                evidence = clear.evidence.map { if (it.id == "p1") it.copy(quality = EvidenceQuality.UNCLEAR) else it },
            )

        val fromClear = finding(VisibleDeteriorationRule.id, clear)
        val fromUnclear = finding(VisibleDeteriorationRule.id, unclear)
        assertEquals(fromClear.priority, fromUnclear.priority)
        assertEquals(fromClear.limitations + LOW_QUALITY_EVIDENCE_LIMITATION.english, fromUnclear.limitations)
    }

    @Test
    fun theReworkedSpanishTextStillDoesNotReadAsAVerdict() {
        val everything =
            assessment(
                BuildingProfile(hasVerticalExpansion = Answer.YES),
                StructuralIndicator.entries.filterNot { it.signalsImmediateDanger }.map { observation(it) },
            )
        val texts =
            engine.evaluate(everything, Language.SPANISH).findings.flatMap { it.texts() } +
                inspectionPlanFor(
                    BuildingAssessment(
                        id = "a1",
                        title = "Adobe",
                        profile = BuildingProfile(primaryMaterial = ConstructionMaterial.ADOBE),
                    ),
                    Language.SPANISH,
                ).requests.flatMap { listOf(it.purpose, it.guidance) }

        texts.filterNot { it == "Test observation." }.forEach { assertFalse(VerdictLanguage.containsVerdict(it), it) }
    }
}
