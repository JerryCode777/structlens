package io.github.jerrycode777.structlens.features.profile

import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingHistory
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.features.building.SceneFeature
import io.github.jerrycode777.structlens.features.building.buildingSceneOf
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeExamplesTest {
    private val engine = StructuralRuleEngine()

    private fun sceneOf(example: HomeExample) =
        BuildingAssessment(id = "example", title = "", profile = BuildingProfile().declaring(example.declaration))
            .let { buildingSceneOf(it, engine.evaluate(it)).copy(pins = emptyList()) }

    @Test
    fun everyExampleIsDrawnDifferentlyFromTheOthers() {
        val scenes = HomeExample.entries.map(::sceneOf)

        assertEquals(scenes.size, scenes.distinct().size, "Two examples would be the same drawing")
    }

    @Test
    fun anExampleShowsAnOpenGroundFloorOnlyWhenItDeclaresOneAndNoOtherFeature() {
        HomeExample.entries.forEach { example ->
            val declaresIt = example.declaration.openGroundFloor == Answer.YES
            val expected = if (declaresIt) setOf(SceneFeature.OPEN_GROUND_FLOOR) else emptySet()
            assertEquals(expected, sceneOf(example).features, example.name)
        }
    }

    @Test
    fun theFourStoreyExampleIsDrawnWithAllItsStoreys() {
        assertEquals(4, sceneOf(HomeExample.BRICK_COLUMNS_FOUR_GROWN).drawnStoreys)
    }

    @Test
    fun theOpenGroundFloorExampleRecordsThatFactAndNoObservation() {
        val declared = BuildingProfile().declaring(HomeExample.OPEN_GROUND.declaration)

        assertEquals(Answer.YES, declared.hasOpenGroundFloor)
        assertEquals(
            BuildingProfile(
                primaryMaterial = ConstructionMaterial.CONFINED_MASONRY,
                storeys = 2,
                hasOpenGroundFloor = Answer.YES,
            ),
            declared,
        )
    }

    @Test
    fun declaringRecordsOnlyWhatTheExampleImplies() {
        val known =
            BuildingProfile(
                country = "Peru",
                hasVerticalExpansion = Answer.NO,
                hasFoundationInformation = Answer.YES,
                history = BuildingHistory(heavyLoadAdded = Answer.YES),
            )

        val plain = known.declaring(HomeExample.ADOBE_ONE.declaration)
        val added = known.declaring(HomeExample.BRICK_COLUMNS_ADDED.declaration)

        // An example that says nothing about added storeys leaves that answer alone.
        assertEquals(known.copy(primaryMaterial = ConstructionMaterial.ADOBE, storeys = 1), plain)
        assertEquals(
            known.copy(
                primaryMaterial = ConstructionMaterial.CONFINED_MASONRY,
                storeys = 2,
                hasVerticalExpansion = Answer.YES,
            ),
            added,
        )
    }

    @Test
    fun onlyTheExamplesGrownLaterSayAnythingAboutAddedStoreys() {
        val withAnswer = HomeExample.entries.filter { it.declaration.storeyAdded != null }

        assertEquals(listOf(HomeExample.BRICK_COLUMNS_ADDED, HomeExample.BRICK_COLUMNS_FOUR_GROWN), withAnswer)
    }
}
