package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.game.BuildingFixtures.frame
import io.github.jerrycode777.structlens.core.game.BuildingFixtures.wall
import io.github.jerrycode777.structlens.core.game.BuildingFixtures.with
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The figures `docs/DEMO_SCRIPT.md` quotes from the engine for its game part (steps C1, C2, C5, C6
 * and the fallback): which part breaks, how, at which step, and the shares it reads out. If a change
 * to a level or the engine moves one of them, this fails, and the script must change with it.
 */
class DemoScriptTest {
    private val line1 = FrameLine(Axis.X, 0)
    private val line2 = FrameLine(Axis.X, 1)
    private val lineA = FrameLine(Axis.Y, 0)
    private val lineC = FrameLine(Axis.Y, 2)

    private fun level(id: String) = BuildingLevels.byId(id)!!

    private fun percent(share: Double) = (share * 100).roundToInt()

    private fun BuildingBuild.heavy(ids: Collection<String>) =
        copy(
            parts =
                parts.map { part ->
                    when {
                        part.id !in ids -> part
                        part is BuildingPart.Column -> part.copy(type = PartType.HEAVY_COLUMN)
                        part is BuildingPart.Beam -> part.copy(type = PartType.HEAVY_BEAM)
                        else -> part
                    }
                },
        )

    @Test
    fun c1TheLongRoomFallsAtTheBeamOnLineAUnderItsOwnWeightAndStandsOnHeavySideBeams() {
        val level = level("first-beam")
        val plain = frame(level)
        assertEquals(9, plain.parts.size, "the fallback calls it nine parts")
        val fell = simulateBuilding(level, plain)
        assertEquals(RunOutcome.COLLAPSES, fell.outcome)
        assertEquals(CollapseKind.FLOOR_FELL, fell.collapse)
        val first = fell.firstBreak!!
        assertEquals(BuildingFixtures.beamId(lineA, 0, 1), first.partId)
        assertEquals(BreakMode.BENDING, first.mode)
        assertEquals(RunPhase.DEAD, first.phase, "under its own weight and furniture")

        val fixed = simulateBuilding(level, plain.heavy(listOf("b-A-0-1", "b-B-0-1")))
        assertEquals(RunOutcome.STANDS, fixed.outcome)
        assertEquals(3, fixed.stars)
        assertEquals("c-A-1-0", fixed.hardestPartId)
        assertEquals(81, percent(fixed.hardestUse))
    }

    @Test
    fun c2TheOpenGroundFloorFallsAtAColumnOnLineBAtTheLastStepOfTheShaking() {
        val level = level("soft-storey")
        val plain = frame(level)
        assertEquals(45, plain.parts.size, "the script calls it 45 parts")
        val run = simulateBuilding(level, plain)
        assertEquals(RunOutcome.COLLAPSES, run.outcome)
        assertEquals(CollapseKind.OVERWHELMED, run.collapse, "everything goes at once")
        val first = run.firstBreak!!
        assertEquals("c-B-1-0", first.partId)
        assertEquals(BreakMode.BENDING, first.mode)
        assertEquals(RunPhase.QUAKE, first.phase)
        assertEquals(Axis.X, first.direction)
        assertEquals(level.shakeSteps, first.phaseStep, "step 5 of 5")
        assertEquals(5, level.shakeSteps)
    }

    @Test
    fun c5OneDiagonalAloneStandsOnlyAtTheEdgeOfAColumnsStrength() {
        val level = level("soft-storey")
        val plain = frame(level)
        val free = listOf(line1 to 1, line2 to 0, line2 to 1)
        var stood = 0
        for ((line, bay) in free) {
            for (rising in listOf(true, false)) {
                val run = simulateBuilding(level, plain.with(BuildingPart.Brace("one", line, bay, 0, rising)))
                if (run.outcome == RunOutcome.STANDS) {
                    stood++
                    assertTrue(percent(run.hardestUse) in 99..100, "${line.id} $bay $rising: ${run.hardestUse}")
                }
            }
        }
        assertTrue(stood > 0, "one diagonal alone can stand")
    }

    @Test
    fun c6TheCornerShopStandsWithThreeStarsAndIsToldItWouldTwistOnBothStoreys() {
        val level = level("corner-shop")
        val heavyB =
            frame(level).heavy(listOf("c-B-1-0", "c-B-2-0", "c-B-1-1", "c-B-2-1", "b-B-0-1", "b-B-0-2"))
        val walls =
            listOf(line2 to 0, line2 to 1, lineA to 0, lineC to 0).fold(heavyB) { build, (line, bay) ->
                (0..1).fold(build) { b, storey -> b.with(wall(line, bay, storey)) }
            }
        assertTrue(walls.parts.none { it is BuildingPart.Wall && it.line == line1 }, "nothing on the glass front")
        val run = simulateBuilding(level, walls)
        assertEquals(RunOutcome.STANDS, run.outcome)
        assertEquals(3, run.stars)
        val alongX = run.twist.filter { it.along == Axis.X }.associate { it.storey to percent(it.share) }
        assertEquals(mapOf(0 to 42, 1 to 41), alongX, "storeys 1 and 2, about 40% of the plan")
    }
}
