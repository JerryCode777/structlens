package io.github.jerrycode777.structlens.features.building.scene3d

import io.github.jerrycode777.structlens.core.agent.InspectionToolbox
import io.github.jerrycode777.structlens.core.agent.ToolCall
import io.github.jerrycode777.structlens.core.agent.ToolOutcome
import io.github.jerrycode777.structlens.core.agent.TurnScope
import io.github.jerrycode777.structlens.core.agent.inspectionStatus
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.assessment.buildAssessmentReport
import io.github.jerrycode777.structlens.core.assessment.detectContradictions
import io.github.jerrycode777.structlens.core.assessment.inspectionPlanFor
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.core.domain.SiteContext
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import io.github.jerrycode777.structlens.core.storage.applyChanges
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The shape of the roof: declared by the owner, unknown until then, and used by the model alone. */
class RoofShapeTest {
    private val engine = StructuralRuleEngine()

    private fun home(profile: BuildingProfile = BuildingProfile()) =
        BuildingAssessment(id = "a", title = "Home", profile = profile)

    private fun demo(id: String) = DemoAssessments.all.first { it.id == id }

    private fun surfacesOf(assessment: BuildingAssessment) =
        modelLayers(modelSpecOf(assessment)).flatMap { layer -> layer.polys.map { it.surface } }

    @Test
    fun theRoofIsUnknownUntilTheOwnerSaysAndOldFilesLoadWithoutIt() {
        assertEquals(RoofShape.UNKNOWN, BuildingProfile().roofShape)
        assertEquals(RoofKind.UNDECLARED, roofKindOf(home()))

        val stored = home(BuildingProfile(roofShape = RoofShape.SLOPED))
        val text = AssessmentCodec.encode(stored)
        assertEquals(stored, AssessmentCodec.decodeOrNull(text))
        val old = text.replace(Regex(""",\s*"roofShape"\s*:\s*"SLOPED""""), "")
        assertFalse("roofShape" in old)
        assertEquals(RoofShape.UNKNOWN, assertNotNull(AssessmentCodec.decodeOrNull(old)).profile.roofShape)
    }

    @Test
    fun onlyTheDeclaredShapeDecidesTheRoofOfTheModel() {
        assertEquals(RoofKind.FLAT, roofKindOf(home(BuildingProfile(roofShape = RoofShape.FLAT))))
        assertEquals(RoofKind.GABLE, roofKindOf(home(BuildingProfile(roofShape = RoofShape.SLOPED))))
        // A heavy roof on adobe walls is an answer about weight: it does not say what the roof looks like.
        val heavy =
            BuildingProfile(
                primaryMaterial = ConstructionMaterial.ADOBE,
                siteContext = SiteContext(heavyRoofOnEarthenWalls = Answer.YES),
            )
        assertEquals(RoofKind.UNDECLARED, roofKindOf(home(heavy)))
        assertEquals(RoofKind.UNDECLARED, modelSpecOf(home(heavy)).roof)
        assertEquals(RoofKind.FLAT, modelSpecOf(home(BuildingProfile(roofShape = RoofShape.FLAT))).roof)
    }

    @Test
    fun aSlopedRoofIsDrawnWithTwoSlopesOverFourCornersAndOneOverAnyOtherOutline() {
        // The brick home is a rectangle: two slopes, and nothing drawn as unknown above it.
        val brick = demo("demo-removed-wall")
        assertEquals(RoofShape.SLOPED, brick.profile.roofShape)
        assertFalse(modelSpecOf(brick).slopedRoofNotDrawn)
        assertTrue(modelLayers(modelSpecOf(brick)).any { it.kind == LayerKind.ROOF })
        assertTrue(surfacesOf(brick).none { it == Surface.GHOST_ROOF })

        // The adobe home has a kitchen sticking out: one slope over the whole of it, never a flat roof.
        val adobe = demo("demo-adobe-heavy-roof")
        assertEquals(RoofShape.SLOPED, adobe.profile.roofShape)
        assertFalse(modelSpecOf(adobe).slopedRoofNotDrawn)
        assertTrue(surfacesOf(adobe).none { it == Surface.GHOST_ROOF })
        val roof = modelLayers(modelSpecOf(adobe)).single { it.kind == LayerKind.ROOF }
        val up = roof.polys.filter { it.ny > 0.1f }
        assertTrue(up.isNotEmpty())
        // One plane: every face that looks up looks the same way, and it is tilted, not level.
        for (face in up) {
            assertEquals(up[0].nx, face.nx, 1e-4f)
            assertEquals(up[0].ny, face.ny, 1e-4f)
            assertEquals(up[0].nz, face.nz, 1e-4f)
        }
        assertTrue(up[0].ny < 0.999f)
        // It is a roof with a thickness, not a block: an underside parallel to its top, an edge all
        // round, and the walls of the home going on up to it.
        val down = roof.polys.filter { it.ny < -0.1f }
        assertTrue(down.isNotEmpty())
        assertEquals(-up[0].ny, down[0].ny, 1e-4f)
        val eaves = modelSpecOf(adobe).outline.size
        val fascia = roof.polys.filter { it.surface == Surface.ROOF && kotlin.math.abs(it.ny) < 0.1f }
        assertEquals(eaves, fascia.size, "one piece of fascia for each side of the roof")
        assertTrue(roof.polys.any { it.surface == Surface.WALL })
        assertTrue(roof.polys.filter { it.surface == Surface.WALL }.all { kotlin.math.abs(it.ny) < 1e-4f })
        // The lid under it is a plain slab, and the roof stands on it.
        assertEquals(roof.yBase, modelLayers(modelSpecOf(adobe)).last { it.kind == LayerKind.FLOOR }.yTop)

        // An outline that is not a shape cannot be roofed: a lid, and the model says so.
        val line = modelSpecOf(adobe).copy(outline = listOf(P2(0f, 0f), P2(4f, 0f)))
        assertTrue(line.slopedRoofNotDrawn)

        // A flat roof is drawn flat over any outline, and an undeclared one is a lid.
        val narrow = demo("demo-grown-in-stages")
        assertEquals(RoofShape.FLAT, narrow.profile.roofShape)
        assertTrue(surfacesOf(narrow).any { it == Surface.ROOF })
        val shop = demo("demo-open-ground-floor")
        assertEquals(RoofShape.UNKNOWN, shop.profile.roofShape)
        assertTrue(surfacesOf(shop).any { it == Surface.GHOST_ROOF })
        assertTrue(surfacesOf(shop).none { it == Surface.ROOF })
    }

    @Test
    fun aModelRecordsTheShapeOnlyFromTheOwnersWordsThroughTheProfileTool() {
        val toolbox = InspectionToolbox(newId = { "obs-1" })

        fun answer(value: String) =
            toolbox.execute(
                ToolCall(
                    "call-1",
                    InspectionToolbox.UPDATE_PROFILE_ANSWER,
                    JsonObject(mapOf("field" to JsonPrimitive("ROOF_SHAPE"), "value" to JsonPrimitive(value))),
                ),
                home(),
                TurnScope.Interview(hasOwnerAnswer = true),
            )

        val sloped = answer("SLOPED")
        assertIs<ToolOutcome.Accepted>(sloped.outcome)
        assertEquals(RoofShape.SLOPED, sloped.assessment.profile.roofShape)
        assertEquals(RoofShape.UNKNOWN, answer("UNKNOWN").assessment.profile.roofShape)
        // Not one of the listed shapes: refused, nothing recorded.
        val refused = answer("TILES")
        assertIs<ToolOutcome.Rejected>(refused.outcome)
        assertEquals(RoofShape.UNKNOWN, refused.assessment.profile.roofShape)

        val status = inspectionStatus(sloped.assessment).getValue("profile").jsonObject
        assertEquals("SLOPED", status.getValue("ROOF_SHAPE").jsonPrimitive.content)
    }

    @Test
    fun aLateWriterCarriesTheShapeItChangedAndLeavesItAloneOtherwise() {
        val before = home()
        val declared = before.copy(profile = BuildingProfile(roofShape = RoofShape.FLAT))

        assertEquals(RoofShape.FLAT, applyChanges(before, declared, before.copy(title = "Renamed")).profile.roofShape)
        assertEquals(RoofShape.FLAT, applyChanges(before, before.copy(title = "Renamed"), declared).profile.roofShape)
    }

    @Test
    fun nothingTheEngineSaysDependsOnTheShapeOfTheRoof() {
        for (language in Language.entries) {
            for (case in DemoAssessments.all(language)) {
                val results =
                    RoofShape.entries.map { shape ->
                        val shaped = case.copy(profile = case.profile.copy(roofShape = shape))
                        val result = engine.evaluate(shaped, language)
                        listOf(
                            result,
                            detectContradictions(shaped, language),
                            inspectionPlanFor(shaped, language),
                            buildAssessmentReport(shaped, result, language),
                        )
                    }
                assertEquals(1, results.toSet().size, case.id)
            }
        }
    }
}
