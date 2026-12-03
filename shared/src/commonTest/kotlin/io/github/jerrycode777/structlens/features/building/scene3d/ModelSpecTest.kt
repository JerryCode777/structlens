package io.github.jerrycode777.structlens.features.building.scene3d

import io.github.jerrycode777.structlens.core.assessment.OpenGroundFloorRule
import io.github.jerrycode777.structlens.core.assessment.PlanSketchRule
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.DeclaredLength
import io.github.jerrycode777.structlens.core.domain.DeclaredLengthSource
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanScale
import io.github.jerrycode777.structlens.core.domain.ProposedWall
import io.github.jerrycode777.structlens.core.domain.WallKind
import io.github.jerrycode777.structlens.features.building.ModelFixtures
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** What the model is built from, and which findings get a place on it. */
class ModelSpecTest {
    private val engine = StructuralRuleEngine()

    private fun near(
        expected: Float,
        actual: Float,
        tolerance: Float = 1e-3f,
    ) = assertTrue(abs(expected - actual) < tolerance, "expected $expected but was $actual")

    private fun demo(id: String) = DemoAssessments.all.first { it.id == id }

    private fun rectangle(
        width: Double,
        depth: Double,
        front: PlanPoint? = null,
        lengths: List<DeclaredLength> = emptyList(),
    ): ConfirmedPlan {
        val outline = listOf(PlanPoint(0.0, 0.0), PlanPoint(width, 0.0), PlanPoint(width, depth), PlanPoint(0.0, depth))
        val walls = outline.indices.map { ProposedWall(outline[it], outline[(it + 1) % 4], WallKind.EXTERIOR) }
        return ConfirmedPlan(PlanProposal(outline, walls), PlanProposer.OWNER_EDIT, front, declaredLengths = lengths)
    }

    private fun home(
        plan: ConfirmedPlan?,
        profile: BuildingProfile = BuildingProfile(),
    ) = BuildingAssessment(id = "a", title = "Home", profile = profile, confirmedPlan = plan)

    // The description

    @Test
    fun theConfirmedPlanGivesTheOutlineTheWallsAndTheOpenings() {
        val spec = modelSpecOf(demo("demo-open-ground-floor"))

        assertEquals(OutlineSource.CONFIRMED_PLAN, spec.outlineSource)
        assertEquals(4, spec.outline.size)
        assertTrue(signedArea(spec.outline) > 0f)
        // Four outside walls and the two walls its owner drew from front to back.
        assertEquals(4, spec.walls.count { it.exterior })
        assertEquals(2, spec.walls.count { !it.exterior })
        // The open shop front is on the wall that faces the street, which is towards +z.
        val open = spec.walls.single { it.openings.isNotEmpty() }
        assertEquals(OpeningStyle.WIDE, open.openings.single().style)
        near(spec.outline.maxOf { it.z }, open.a.z)
        near(open.a.z, open.b.z)
        assertEquals(2, spec.storeys)
        assertEquals(ConstructionMaterial.CONFINED_MASONRY, spec.material)
    }

    @Test
    fun aPlanWithoutDeclaredLengthsIsDrawnToNoScale() {
        val spec = modelSpecOf(home(rectangle(1.0, 0.5)))

        assertFalse(spec.toScale)
        near(SCHEMATIC_SPAN, spec.outline.maxOf { it.x } - spec.outline.minOf { it.x })
        near(SCHEMATIC_SPAN / 2f, spec.outline.maxOf { it.z } - spec.outline.minOf { it.z })
    }

    @Test
    fun declaredLengthsGiveThePlanItsRealSize() {
        val length =
            DeclaredLength(
                PlanPoint(0.0, 0.0),
                PlanPoint(1.0, 0.0),
                metres = 8.0,
                source = DeclaredLengthSource.entries.first(),
            )
        val plan = rectangle(1.0, 0.5, lengths = listOf(length))
        assertIs<PlanScale.Declared>(plan.scale())

        val spec = modelSpecOf(home(plan))

        assertTrue(spec.toScale)
        near(8f, spec.outline.maxOf { it.x } - spec.outline.minOf { it.x })
        near(4f, spec.outline.maxOf { it.z } - spec.outline.minOf { it.z })
    }

    @Test
    fun aDeclaredSizeTheModelCannotBeRaisedAtIsNotUsed() {
        val length =
            DeclaredLength(
                PlanPoint(0.0, 0.0),
                PlanPoint(1.0, 0.0),
                metres = 0.9,
                source = DeclaredLengthSource.entries.first(),
            )

        val spec = modelSpecOf(home(rectangle(1.0, 0.5, lengths = listOf(length))))

        assertFalse(spec.toScale)
        near(SCHEMATIC_SPAN, spec.outline.maxOf { it.x } - spec.outline.minOf { it.x })
    }

    @Test
    fun thePlanIsTurnedSoThatTheStreetSideLooksTowardsTheViewer() {
        // The street is marked to the right of the drawing: the long side then runs from front to back.
        val spec = modelSpecOf(home(rectangle(1.0, 0.5, front = PlanPoint(1.1, 0.25))))

        assertTrue(spec.frontMarked)
        near(SCHEMATIC_SPAN / 2f, spec.outline.maxOf { it.x } - spec.outline.minOf { it.x })
        near(SCHEMATIC_SPAN, spec.outline.maxOf { it.z } - spec.outline.minOf { it.z })
    }

    @Test
    fun whatWasNotDeclaredStaysUndeclared() {
        val spec = modelSpecOf(home(rectangle(1.0, 0.5)))

        assertFalse(spec.storeysDeclared)
        assertEquals(1, spec.storeys)
        assertEquals(ConstructionMaterial.UNKNOWN, spec.material)
        assertEquals(RoofKind.UNDECLARED, spec.roof)
        assertFalse(spec.frontMarked)
    }

    @Test
    fun withoutAPlanTheModelIsAPlaceholder() {
        val spec = modelSpecOf(home(null, BuildingProfile(storeys = 3)))

        assertEquals(OutlineSource.PLACEHOLDER, spec.outlineSource)
        assertFalse(spec.outlineKnown)
        assertTrue(spec.walls.isEmpty())
        assertEquals(3, spec.storeys)
    }

    @Test
    fun aGridSketchGivesAnOutlineAndNoWalls() {
        val drawn = demo("demo-slope-and-tank").copy(confirmedPlan = null)

        val spec = modelSpecOf(drawn)

        assertEquals(OutlineSource.GRID_SKETCH, spec.outlineSource)
        // An L has six corners.
        assertEquals(6, spec.outline.size)
        assertTrue(spec.walls.isEmpty())
    }

    // Findings

    @Test
    fun anOpenSideIsPinnedOnTheSideThatIsOpen() {
        val shop = demo("demo-open-ground-floor")
        val result = engine.evaluate(shop)
        val mesh = buildModelMesh(modelSpecOf(shop))

        val pins = modelPinsOf(shop, result, mesh)

        val open = pins.pins.filter { it.findingId == PlanSketchRule.OPEN_SIDE_ID }
        assertEquals(1, open.size)
        // On the front, which is towards +z, in the middle of it.
        near(mesh.spec.outline.maxOf { it.z }, open.single().z)
        near(0f, open.single().x, 0.05f)
        assertTrue(open.single().area != null)
        assertEquals(result.findings.indexOfFirst { it.id == PlanSketchRule.OPEN_SIDE_ID } + 1, open.single().number)
    }

    @Test
    fun anOpenGroundFloorIsPinnedOnTheGroundStorey() {
        val shop = demo("demo-open-ground-floor")
        val mesh = buildModelMesh(modelSpecOf(shop))

        val pin = modelPinsOf(shop, engine.evaluate(shop), mesh).pins.single { it.findingId == OpenGroundFloorRule.id }

        assertEquals(1, pin.layer)
        assertTrue(pin.y < mesh.floorHeight(1))
    }

    @Test
    fun anInwardCornerIsPinnedOnTheCorner() {
        val home = ModelFixtures.familyHome
        val result = engine.evaluate(home)
        val mesh = buildModelMesh(modelSpecOf(home))

        val pin = modelPinsOf(home, result, mesh).pins.single { it.findingId == PlanSketchRule.INWARD_CORNERS_ID }

        assertTrue(mesh.spec.outline.any { abs(it.x - pin.x) < 1e-3f && abs(it.z - pin.z) < 1e-3f })
    }

    @Test
    fun aFindingWithoutAPlaceGetsNoPinAndIsCounted() {
        for (assessment in DemoAssessments.all + ModelFixtures.all.map { it.second }) {
            val result = engine.evaluate(assessment)
            val pins = modelPinsOf(assessment, result, buildModelMesh(modelSpecOf(assessment)))

            // Every pin is a finding the engine produced, and every finding is either pinned or counted.
            assertTrue(pins.pins.all { pin -> result.findings[pin.number - 1].id == pin.findingId })
            assertEquals(
                result.findings.size,
                pins.pins
                    .map { it.findingId }
                    .distinct()
                    .size + pins.withoutPlace,
                assessment.id,
            )
        }
    }

    @Test
    fun aHomeNobodyDrewHasNoPinFromThePlan() {
        val empty = BuildingAssessment(id = "a", title = "Home")
        val result = engine.evaluate(empty)

        val pins = modelPinsOf(empty, result, buildModelMesh(modelSpecOf(empty)))

        assertTrue(pins.pins.isEmpty())
        assertEquals(result.findings.size, pins.withoutPlace)
    }
}
