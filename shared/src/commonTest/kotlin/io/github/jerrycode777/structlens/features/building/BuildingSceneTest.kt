package io.github.jerrycode777.structlens.features.building

import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingHistory
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.PhotoScopeIssue
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The scene is what the sketch draws, so these tests are about honesty: nothing assumed, nothing left out. */
class BuildingSceneTest {
    private val engine = StructuralRuleEngine()

    private fun sceneOf(assessment: BuildingAssessment) = buildingSceneOf(assessment, engine.evaluate(assessment))

    private fun assessment(
        profile: BuildingProfile = BuildingProfile(),
        evidence: List<Evidence> = emptyList(),
        observations: List<StructuralObservation> = emptyList(),
    ) = BuildingAssessment(
        id = "a1",
        title = "Scene",
        profile = profile,
        evidence = evidence,
        observations = observations,
    )

    private fun photo(
        subject: ElementType,
        quality: EvidenceQuality = EvidenceQuality.SUFFICIENT,
        scopeIssue: PhotoScopeIssue? = null,
    ) = Evidence(
        "p-${subject.name}-${quality.name}-${scopeIssue?.name}",
        subject,
        "test://photo",
        quality,
        scopeIssue = scopeIssue,
    )

    @Test
    fun withNothingKnownNothingIsAssumed() {
        val scene = sceneOf(assessment())

        assertNull(scene.storeys)
        assertEquals(1, scene.drawnStoreys)
        assertFalse(scene.topStoreyAdded)
        assertFalse(scene.hasFrame)
        assertFalse(scene.wallBearing)
        assertFalse(scene.foundationDeclared)
        assertTrue(scene.features.isEmpty())
        assertTrue(scene.seenParts.isEmpty())
        // Everything the plan asks for is not photographed; the foundation is never visible.
        assertEquals(PartState.NOT_VISIBLE_IN_PHOTOS, scene.stateOf(BuildingPart.FOUNDATION))
        for (part in BuildingPart.entries - BuildingPart.FOUNDATION) {
            assertEquals(PartState.NOT_PHOTOGRAPHED, scene.stateOf(part), part.name)
        }
        assertTrue(scene.parts.values.all { it.isUnknown })
    }

    @Test
    fun storeysComeFromTheProfileAndAnUnknownNumberIsNeverFilledIn() {
        assertEquals(3, sceneOf(assessment(BuildingProfile(storeys = 3))).storeys)
        assertEquals(3, sceneOf(assessment(BuildingProfile(storeys = 3))).drawnStoreys)
        assertEquals(BuildingScene.MAX_DRAWN_STOREYS, sceneOf(assessment(BuildingProfile(storeys = 9))).drawnStoreys)
        assertEquals(9, sceneOf(assessment(BuildingProfile(storeys = 9))).storeys)

        val addedOnUnknown = sceneOf(assessment(BuildingProfile(hasVerticalExpansion = Answer.YES)))
        assertNull(addedOnUnknown.storeys)
        // An added storey sits on something, so two levels are drawn; the count itself stays unknown.
        assertEquals(2, addedOnUnknown.drawnStoreys)
    }

    @Test
    fun onlyADeclaredExpansionIsDrawnAsAdded() {
        fun scene(answer: Answer) = sceneOf(assessment(BuildingProfile(storeys = 2, hasVerticalExpansion = answer)))

        assertTrue(scene(Answer.YES).topStoreyAdded)
        assertFalse(scene(Answer.UNKNOWN).topStoreyAdded)
        assertFalse(scene(Answer.NO).topStoreyAdded)
        // Unknown still asks for the photograph; a declared "no" removes the part.
        assertEquals(PartState.NOT_PHOTOGRAPHED, scene(Answer.UNKNOWN).stateOf(BuildingPart.EXPANSION))
        assertEquals(PartState.NOT_APPLICABLE, scene(Answer.NO).stateOf(BuildingPart.EXPANSION))
    }

    @Test
    fun eachPartFollowsItsPhotographs() {
        val scene =
            sceneOf(
                assessment(
                    BuildingProfile(storeys = 2, primaryMaterial = ConstructionMaterial.REINFORCED_CONCRETE),
                    evidence =
                        listOf(
                            photo(ElementType.FACADE),
                            photo(ElementType.COLUMN, EvidenceQuality.UNCLEAR),
                            photo(ElementType.BEAM, EvidenceQuality.NOT_REVIEWED),
                            photo(ElementType.WALL, EvidenceQuality.INSUFFICIENT, PhotoScopeIssue.NOT_A_BUILDING),
                            photo(ElementType.JOINT, EvidenceQuality.INSUFFICIENT),
                            photo(ElementType.JOINT, EvidenceQuality.SUFFICIENT),
                        ),
                ),
            )

        assertEquals(PartState.SEEN, scene.stateOf(BuildingPart.FACADE))
        assertEquals(PartState.UNCLEAR, scene.stateOf(BuildingPart.COLUMNS))
        assertEquals(PartState.WAITING_FOR_REVIEW, scene.stateOf(BuildingPart.BEAMS))
        assertEquals(PartState.PHOTO_SHOWS_SOMETHING_ELSE, scene.stateOf(BuildingPart.WALLS))
        // One good photograph is enough, whatever else was taken.
        assertEquals(PartState.SEEN, scene.stateOf(BuildingPart.JOINTS))
        assertEquals(PartState.NOT_PHOTOGRAPHED, scene.stateOf(BuildingPart.NEIGHBOUR))
        assertEquals(listOf(BuildingPart.FACADE, BuildingPart.JOINTS), scene.seenParts)
        assertTrue(BuildingPart.FOUNDATION in scene.unseenParts)
    }

    @Test
    fun aPhotoThatDoesNotShowTheBuildingNeverMakesAPartSeen() {
        val drawing = photo(ElementType.FACADE, EvidenceQuality.INSUFFICIENT, PhotoScopeIssue.NOT_A_REAL_STRUCTURE)
        val scene = sceneOf(assessment(evidence = listOf(drawing)))

        assertEquals(PartState.PHOTO_SHOWS_SOMETHING_ELSE, scene.stateOf(BuildingPart.FACADE))
        assertTrue(scene.stateOf(BuildingPart.FACADE).isUnknown)
        assertTrue(scene.seenParts.isEmpty())
    }

    @Test
    fun theFoundationIsNeverSeenEvenWhenTheOwnerHasInformationAboutIt() {
        val scene =
            sceneOf(
                assessment(
                    BuildingProfile(hasFoundationInformation = Answer.YES),
                    evidence = listOf(photo(ElementType.FOUNDATION)),
                ),
            )

        assertTrue(scene.foundationDeclared)
        assertEquals(PartState.NOT_VISIBLE_IN_PHOTOS, scene.stateOf(BuildingPart.FOUNDATION))
    }

    @Test
    fun theFrameIsDrawnOnlyForMaterialsThatHaveOne() {
        for (material in ConstructionMaterial.entries) {
            val scene = sceneOf(assessment(BuildingProfile(primaryMaterial = material)))
            // The same materials the inspection plan asks columns or posts, beams and joints of.
            val framed =
                material in
                    setOf(
                        ConstructionMaterial.REINFORCED_CONCRETE,
                        ConstructionMaterial.CONFINED_MASONRY,
                        ConstructionMaterial.TIMBER,
                        ConstructionMaterial.STEEL,
                    )
            val wallBearing =
                material == ConstructionMaterial.ADOBE || material == ConstructionMaterial.UNREINFORCED_MASONRY

            assertEquals(framed, scene.hasFrame, material.name)
            assertEquals(wallBearing, scene.wallBearing, material.name)
            // Matches the plan: a wall-bearing building is not asked for columns, beams or joints.
            for (part in listOf(BuildingPart.COLUMNS, BuildingPart.BEAMS, BuildingPart.JOINTS)) {
                assertEquals(wallBearing, scene.stateOf(part) == PartState.NOT_APPLICABLE, "$material $part")
            }
            assertEquals(PartState.NOT_PHOTOGRAPHED, scene.stateOf(BuildingPart.WALLS), material.name)
        }
    }

    @Test
    fun eachDeclaredFactOfTheHistoryBecomesOneFeatureAndUnknownAddsNone() {
        fun features(history: BuildingHistory) = sceneOf(assessment(BuildingProfile(history = history))).features

        assertEquals(emptySet(), features(BuildingHistory()))
        assertEquals(
            setOf(SceneFeature.OPENING_WHERE_SUPPORT_WAS_REMOVED),
            features(BuildingHistory(supportRemovedOrOpened = Answer.YES)),
        )
        assertEquals(setOf(SceneFeature.SLOPE_OR_FILL), features(BuildingHistory(onSlopeCutOrFill = Answer.YES)))
        assertEquals(
            setOf(SceneFeature.EXCAVATION_BESIDE),
            features(BuildingHistory(excavationOrLostGroundBeside = Answer.YES)),
        )
        assertEquals(
            setOf(SceneFeature.ADDED_LOAD_ON_TOP),
            features(BuildingHistory(heavyLoadAdded = Answer.YES, addedLoadIsOnAnUpperFloor = Answer.YES)),
        )
        // Where the load is was not declared, or it is on the ground: there is no honest place to draw it.
        assertEquals(emptySet(), features(BuildingHistory(heavyLoadAdded = Answer.YES)))
        assertEquals(
            emptySet(),
            features(BuildingHistory(heavyLoadAdded = Answer.YES, addedLoadIsOnAnUpperFloor = Answer.NO)),
        )
        val allNo =
            BuildingHistory(
                damageNewOrGrowing = Answer.NO,
                supportRemovedOrOpened = Answer.NO,
                onSlopeCutOrFill = Answer.NO,
                excavationOrLostGroundBeside = Answer.NO,
                heavyLoadAdded = Answer.NO,
            )
        assertEquals(emptySet(), features(allNo))
    }

    @Test
    fun aNeighbourIsDrawnOnlyWhenLittleSeparationWasObserved() {
        val pounding =
            StructuralObservation(
                id = "o-gap",
                indicator = StructuralIndicator.POUNDING_GAP,
                element = ElementType.ADJACENT_BUILDING,
                description = "No gap to the next building.",
                source = InformationSource.AI_VISUAL_ANALYSIS,
                confidence = EvidenceConfidence.MEDIUM,
            )

        assertTrue(SceneFeature.NEIGHBOUR_CLOSE_BY in sceneOf(assessment(observations = listOf(pounding))).features)
        assertFalse(
            SceneFeature.NEIGHBOUR_CLOSE_BY in
                sceneOf(assessment(evidence = listOf(photo(ElementType.ADJACENT_BUILDING)))).features,
        )
    }

    @Test
    fun thereIsOnePinPerFindingInTheOrderAndWithTheNumbersOfTheList() {
        val demo = DemoAssessments.unverifiedExpansion
        val result = engine.evaluate(demo)
        val scene = buildingSceneOf(demo, result)

        assertEquals(result.findings.map { it.id }, scene.pins.map { it.findingId })
        assertEquals((1..result.findings.size).toList(), scene.pins.map { it.number })
        assertEquals(result.findings.map { it.priority }, scene.pins.map { it.priority })
        assertEquals(result.findings.map { it.element }, scene.pins.map { it.element })
        assertEquals(
            result.findings.map { it.restsOnLowQualityEvidence },
            scene.pins.map { it.restsOnLowQualityEvidence },
        )
        assertTrue(scene.pins.any { it.restsOnLowQualityEvidence })
    }

    @Test
    fun theDemoCaseIsDrawnAsDeclaredAndPhotographed() {
        val scene = sceneOf(DemoAssessments.unverifiedExpansion)

        assertEquals(2, scene.storeys)
        assertTrue(scene.topStoreyAdded)
        assertTrue(scene.hasFrame)
        assertFalse(scene.foundationDeclared)
        assertEquals(PartState.SEEN, scene.stateOf(BuildingPart.FACADE))
        assertEquals(PartState.SEEN, scene.stateOf(BuildingPart.WALLS))
        assertEquals(PartState.UNCLEAR, scene.stateOf(BuildingPart.COLUMNS))
        assertEquals(PartState.NOT_PHOTOGRAPHED, scene.stateOf(BuildingPart.EXPANSION))
        assertTrue(scene.features.isEmpty())
        assertEquals(InspectionPriority.HIGH_INSPECTION_PRIORITY, scene.pins.first().priority)
    }

    @Test
    fun theSceneIsDeterministicAndChangesOnlyWhenWhatIsKnownChanges() {
        val before = assessment(BuildingProfile(storeys = 1))
        val after = before.copy(evidence = listOf(photo(ElementType.FACADE)))

        assertEquals(sceneOf(before), sceneOf(before))
        assertEquals(PartState.NOT_PHOTOGRAPHED, sceneOf(before).stateOf(BuildingPart.FACADE))
        assertEquals(PartState.SEEN, sceneOf(after).stateOf(BuildingPart.FACADE))
        assertEquals(sceneOf(before).storeys, sceneOf(after).storeys)
    }

    @Test
    fun anIllustrationDrawsEveryPartTheBuildingHasAsSeenAndCarriesNoPins() {
        val demo = sceneOf(DemoAssessments.unverifiedExpansion)
        val adobe = sceneOf(assessment(BuildingProfile(storeys = 1, primaryMaterial = ConstructionMaterial.ADOBE)))

        val illustration = demo.asIllustration()

        assertTrue(illustration.pins.isEmpty())
        for (part in BuildingPart.entries - BuildingPart.FOUNDATION) {
            assertEquals(PartState.SEEN, illustration.stateOf(part), part.name)
        }
        // Not even an illustration shows a foundation as seen, and it invents no part the material lacks.
        assertEquals(PartState.NOT_VISIBLE_IN_PHOTOS, illustration.stateOf(BuildingPart.FOUNDATION))
        assertEquals(PartState.NOT_APPLICABLE, adobe.asIllustration().stateOf(BuildingPart.COLUMNS))
        assertEquals(demo.storeys, illustration.storeys)
        assertEquals(demo.topStoreyAdded, illustration.topStoreyAdded)
        assertEquals(demo.features, illustration.features)
        assertNull(sceneOf(assessment()).asIllustration().storeys)
    }

    @Test
    fun aDeclaredOpenGroundFloorIsAFeatureAndOpensTheFrontOfTheGroundStorey() {
        fun scene(open: Answer) = sceneOf(assessment(BuildingProfile(storeys = 2, hasOpenGroundFloor = open)))

        assertTrue(SceneFeature.OPEN_GROUND_FLOOR in scene(Answer.YES).features)
        assertFalse(SceneFeature.OPEN_GROUND_FLOOR in scene(Answer.UNKNOWN).features)
        assertFalse(SceneFeature.OPEN_GROUND_FLOOR in scene(Answer.NO).features)

        val bays = SceneMesh.of(scene(Answer.YES)).faces.filter { it.isOpenBay }
        // The whole front of the ground storey, and nothing else.
        assertEquals(3, bays.size)
        assertTrue(bays.all { it.storey == 0 && it.side == Side.FRONT && !it.hasWindow && !it.hasOpening })
        assertTrue(SceneMesh.of(scene(Answer.UNKNOWN)).faces.none { it.isOpenBay })
    }
}
