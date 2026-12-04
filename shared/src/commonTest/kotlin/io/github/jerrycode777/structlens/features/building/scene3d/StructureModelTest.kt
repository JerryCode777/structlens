package io.github.jerrycode777.structlens.features.building.scene3d

import io.github.jerrycode777.structlens.core.assessment.PLAN_ANSWER_DISAGREES_ID
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.assessment.buildAssessmentReport
import io.github.jerrycode777.structlens.core.assessment.detectContradictions
import io.github.jerrycode777.structlens.core.assessment.inspectionPlanFor
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.MemberKind
import io.github.jerrycode777.structlens.core.domain.MemberSizes
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.ProposedBeam
import io.github.jerrycode777.structlens.core.domain.SectionCm
import io.github.jerrycode777.structlens.core.domain.StructuralSystem
import io.github.jerrycode777.structlens.core.domain.planSizeConflicts
import io.github.jerrycode777.structlens.core.domain.withPlanAnswers
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Beams, what holds the building up and the declared sizes of its members: drawn in the model, printed
 * in the report, and never an input of a rule.
 */
class StructureModelTest {
    private val engine = StructuralRuleEngine()

    private fun demo(id: String) = DemoAssessments.all.first { it.id == id }

    private val shop get() = demo("demo-open-ground-floor")

    private fun BuildingAssessment.sized(sizes: MemberSizes) = copy(profile = profile.copy(memberSizes = sizes))

    private fun BuildingAssessment.withBeams(beams: List<ProposedBeam>): BuildingAssessment {
        val plan = assertNotNull(confirmedPlan)
        return copy(confirmedPlan = plan.copy(proposal = plan.proposal.copy(beams = beams)))
    }

    private fun columnPolys(
        assessment: BuildingAssessment,
        storey: Int = 0,
    ) = modelLayers(modelSpecOf(assessment))
        .single { it.kind == LayerKind.WALLS && it.storey == storey }
        .polys
        .filter { it.surface == Surface.COLUMN }

    private fun MeshPoly.ys() = (0 until size).map { xyz[3 * it + 1] }

    @Test
    fun theBeamsOfThePlanHangUnderTheFloorAbove() {
        val spec = modelSpecOf(shop)
        assertEquals(3, spec.beams.size, "one between each pair of the four columns along the front")
        val without = columnPolys(shop.withBeams(emptyList()))
        val with = columnPolys(shop)
        assertTrue(with.size > without.size)

        val layer = modelLayers(spec).single { it.kind == LayerKind.WALLS && it.storey == 0 }
        val added = with.size - without.size
        // The beams' faces are the ones that start at the underside of a beam and not at the floor.
        val beamFaces = with.filter { poly -> abs(poly.ys().min() - (layer.yTop - spec.sizes.beamDepth)) < 1e-3f }
        assertTrue(beamFaces.isNotEmpty())
        assertTrue(beamFaces.all { it.ys().max() <= layer.yTop + 1e-3f }, "a beam never rises into the floor above")
        assertTrue(added >= 3 * 4, "at least the sides and ends of each beam: $added")
    }

    @Test
    fun aBeamAlongAWallStandsProudOfItAndOneInTheOpenIsAWholeBox() {
        val plan = assertNotNull(shop.confirmedPlan).proposal
        val wall = plan.walls.first()
        val alongAWall = shop.withBeams(listOf(ProposedBeam(wall.a, wall.b)))
        // Across the middle of the shop, where no wall runs.
        val free = shop.withBeams(listOf(ProposedBeam(PlanPoint(0.4, 0.3), PlanPoint(0.6, 0.3))))
        assertTrue(assertNotNull(free.confirmedPlan).isUsable)
        val none = columnPolys(shop.withBeams(emptyList())).size
        // Along a wall the wall closes it above and below: four faces. In the open it has six.
        assertEquals(4, columnPolys(alongAWall).size - none)
        assertEquals(6, columnPolys(free).size - none)
    }

    @Test
    fun membersAreDrawnAtTheDeclaredSizeAndTheSpecSaysWhichSizesAreDeclared() {
        val schematic = modelSpecOf(shop.sized(MemberSizes())).sizes
        assertEquals(ModelSizes(), schematic)
        assertFalse(schematic.columnDeclared || schematic.beamDeclared || schematic.wallDeclared)

        val declared = modelSpecOf(shop.sized(MemberSizes(SectionCm(30, 60), SectionCm(25, 50), 24))).sizes
        assertTrue(declared.columnDeclared && declared.beamDeclared && declared.wallDeclared)
        assertEquals(0.3f to 0.6f, declared.columnWidth to declared.columnDepth)
        assertEquals(0.25f to 0.5f, declared.beamWidth to declared.beamDepth)
        assertEquals(0.12f to 0.12f, declared.exteriorHalf to declared.interiorHalf)

        // Each kind on its own: declaring one leaves the others schematic.
        val onlyWalls = modelSpecOf(shop.sized(MemberSizes(wallThicknessCm = 40))).sizes
        assertTrue(onlyWalls.wallDeclared && !onlyWalls.columnDeclared && !onlyWalls.beamDeclared)
        assertEquals(schematic.columnWidth, onlyWalls.columnWidth)

        // The mesh follows: a deeper beam hangs lower, a wider column has a wider top.
        val layerTop = modelLayers(modelSpecOf(shop)).single { it.kind == LayerKind.WALLS && it.storey == 0 }.yTop
        val lowest =
            columnPolys(shop.sized(MemberSizes(beam = SectionCm(25, 80)))).filter {
                it.ys().min() >
                    layerTop - 1f
            }
        assertTrue(lowest.any { abs(it.ys().min() - (layerTop - 0.8f)) < 1e-3f })
        val thick = buildModelMesh(modelSpecOf(shop.sized(MemberSizes(wallThicknessCm = 60))))
        val thin = buildModelMesh(modelSpecOf(shop.sized(MemberSizes(wallThicknessCm = 10))))
        assertTrue(thick.maxX - thin.maxX > 0.2f, "the floor grows with the walls it carries")
    }

    @Test
    fun aDeclaredSizeTheModelCannotDrawIsDrawnAtTheNearestItCanAndStillCountsAsDeclared() {
        val huge = modelSizesOf(MemberSizes(SectionCm(200, 200), SectionCm(200, 200), 150))
        assertTrue(huge.columnDeclared && huge.beamDeclared && huge.wallDeclared)
        assertTrue(huge.columnWidth <= 1.2f && huge.beamDepth <= 1.2f && huge.exteriorHalf <= 0.4f)
        val tiny = modelSizesOf(MemberSizes(SectionCm(5, 5), SectionCm(5, 5), 5))
        assertTrue(tiny.columnWidth >= 0.08f && tiny.exteriorHalf >= 0.04f)
        // Out of range in a file is not a declaration at all.
        assertEquals(ModelSizes(), modelSizesOf(MemberSizes(SectionCm(900, 1), null, 999)))
    }

    @Test
    fun theSpecCarriesWhatTheOwnerSaysHoldsTheBuildingUpAndTheMeshDoesNotChangeWithIt() {
        val meshes =
            StructuralSystem.entries.map { system ->
                val said = shop.copy(profile = shop.profile.copy(structuralSystem = system))
                assertEquals(system, modelSpecOf(said).structuralSystem)
                modelLayers(modelSpecOf(said)).map { layer -> layer.polys.map { it.surface to it.xyz.toList() } }
            }
        assertEquals(1, meshes.toSet().size)
    }

    @Test
    fun everyDemoStaysWithinThePolygonBudgetWithBeamsOverEveryWall() {
        for (case in DemoAssessments.all) {
            val plan = case.confirmedPlan ?: continue
            val beamed = case.withBeams(plan.proposal.walls.map { ProposedBeam(it.a, it.b) })
            assertTrue(assertNotNull(beamed.confirmedPlan).isUsable, case.id)
            val polygons = buildModelMesh(modelSpecOf(beamed)).layers.sumOf { it.polyCount }
            assertTrue(polygons < MAX_POLYGONS, "${case.id} has $polygons polygons")
        }
    }

    @Test
    fun theShopExampleIsConsistentWithWhatItsOwnerAnswered() {
        for (language in Language.entries) {
            val case = DemoAssessments.all(language).first { it.id == shop.id }
            val interview = assertNotNull(case.confirmedPlan?.interview)
            val result = case.profile.withPlanAnswers(interview)
            assertEquals(case.profile, result.profile, "the details already hold every answer")
            assertTrue(result.conflicts.isEmpty() && result.sizeConflicts.isEmpty())
            assertEquals(StructuralSystem.BOTH, case.profile.structuralSystem)
            assertEquals(MemberKind.entries.toSet(), interview.sizes.map { it.member }.toSet())
            assertTrue(assertNotNull(interview.sizeOf(MemberKind.WALL)).isUnknown)
            assertEquals(null, case.profile.memberSizes.wallThicknessCm, "not known stays unknown")
        }
        for (language in Language.entries) {
            for (case in DemoAssessments.all(language)) {
                assertTrue(case.profile.planSizeConflicts(case.confirmedPlan?.interview).isEmpty(), case.id)
                assertTrue(
                    detectContradictions(case, language).none { it.id.startsWith(PLAN_ANSWER_DISAGREES_ID) },
                    case.id,
                )
            }
        }
    }

    /**
     * The boundary: with and without beams, with any structural system and with any declared sizes,
     * the engine's findings and priority, the contradictions, the inspection plan and the report say
     * exactly the same. The report's own record of what was declared about the plan is left out,
     * because printing a declaration is its whole purpose.
     */
    @Test
    fun nothingTheEngineSaysDependsOnBeamsSizesOrTheStructuralSystem() {
        val sizes =
            listOf(
                MemberSizes(),
                MemberSizes(SectionCm(5, 5), SectionCm(5, 5), 5),
                MemberSizes(SectionCm(25, 25), SectionCm(25, 40), 15),
                MemberSizes(SectionCm(200, 200), SectionCm(200, 200), 150),
            )
        for (language in Language.entries) {
            for (case in DemoAssessments.all(language)) {
                val plan = case.confirmedPlan
                val beamChoices =
                    if (plan == null) {
                        listOf(null)
                    } else {
                        listOf(emptyList(), plan.proposal.walls.map { ProposedBeam(it.a, it.b) })
                    }
                val results =
                    beamChoices.flatMap { beams ->
                        StructuralSystem.entries.flatMap { system ->
                            sizes.map { size ->
                                // The plan interview is left out so that only what is under test differs.
                                val varied =
                                    case.copy(
                                        profile = case.profile.copy(structuralSystem = system, memberSizes = size),
                                        confirmedPlan =
                                            plan?.copy(
                                                interview = null,
                                                proposal = plan.proposal.copy(beams = beams.orEmpty()),
                                            ),
                                    )
                                val result = engine.evaluate(varied, language)
                                listOf(
                                    result,
                                    detectContradictions(varied, language),
                                    inspectionPlanFor(varied, language),
                                    buildAssessmentReport(varied, result, language).copy(planDeclarations = null),
                                )
                            }
                        }
                    }
                assertEquals(1, results.toSet().size, case.id)
            }
        }
    }

    private companion object {
        const val MAX_POLYGONS = 2500
    }
}
