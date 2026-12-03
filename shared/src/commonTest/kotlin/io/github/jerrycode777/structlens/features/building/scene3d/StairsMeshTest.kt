package io.github.jerrycode777.structlens.features.building.scene3d

import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The stairs of a plan in the model: where they are drawn and what they are drawn as. */
class StairsMeshTest {
    private fun demo(id: String) = DemoAssessments.all.first { it.id == id }

    @Test
    fun aFlightIsLaidAlongTheNearestWallAndStaysInsideTheHome() {
        for (assessment in DemoAssessments.all.filter { it.confirmedPlan != null }) {
            val spec = modelSpecOf(assessment)
            assertEquals(
                assessment.confirmedPlan
                    ?.proposal
                    ?.stairs
                    ?.size,
                spec.stairs.size,
                assessment.id,
            )
            for (flight in spec.stairs) {
                val run = flight.head - flight.foot
                assertTrue(run.length in 1.19f..2.41f, "${assessment.id}: a run of ${run.length}")
                assertTrue(inside(flight.foot, spec.outline) && inside(flight.head, spec.outline), assessment.id)
                // Parallel to some wall of the plan.
                assertTrue(
                    spec.walls.any { wall ->
                        val along = wall.b - wall.a
                        abs(run.x * along.z - run.z * along.x) < 1e-3f * run.length * along.length
                    },
                    assessment.id,
                )
            }
        }
        // The timber home's steps are outside its walls: stamped on the drawing, not part of the plan or the model.
        assertTrue(modelSpecOf(demo("demo-timber-on-posts")).stairs.isEmpty())
        assertEquals(1, modelSpecOf(demo("demo-unverified-expansion")).stairs.size)
    }

    @Test
    fun aFlightIsStepsThatClimbFromTheFloorToTheCeilingOfThePlansStorey() {
        // With nothing said about the other storeys, so that they are unknown shells.
        val shown = demo("demo-unverified-expansion")
        val home = shown.copy(profile = shown.profile.copy(storeysAlike = Answer.UNKNOWN))
        val spec = modelSpecOf(home)

        fun planWalls(of: BuildingModelSpec) =
            modelLayers(of).single { it.kind == LayerKind.WALLS && it.storey == spec.planStorey }
        val walls = planWalls(spec)
        val without = planWalls(spec.copy(stairs = emptyList()))

        // Seven steps, each a tread and four sides.
        assertEquals(35, walls.polys.size - without.polys.size)
        val treads =
            walls.polys
                .drop(without.polys.size)
                .filter { it.ny > 0.99f }
                .map { it.xyz[1] }
                .sorted()
        assertEquals(7, treads.size)
        assertEquals(treads.distinct(), treads, "every step is higher than the one before")
        assertTrue(treads.first() > walls.yBase)
        assertEquals(walls.yTop, treads.last(), 1e-3f)
        // Only the storey the plan shows has them; the others stay unknown shells.
        val shells = modelLayers(spec).filter { it.kind == LayerKind.WALLS && it.storey != spec.planStorey }
        assertTrue(shells.all { it.polys.size <= spec.outline.size })
    }
}
