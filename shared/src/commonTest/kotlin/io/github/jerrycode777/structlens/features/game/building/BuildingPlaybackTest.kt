package io.github.jerrycode777.structlens.features.game.building

import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.RunPhase
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import io.github.jerrycode777.structlens.features.game.GamePlayback
import io.github.jerrycode777.structlens.features.game.PhaseMark
import kotlin.math.abs
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BuildingPlaybackTest {
    private val rooms = BuildingLevels.byId("two-rooms")!!
    private val shop = BuildingLevels.byId("corner-shop")!!

    @Test
    fun aBuildingThatStandsIsDrawnWithinTheSameHonestLimitAsTheElevationLevels() {
        val run = simulateBuilding(rooms, BuildingFixtures.twoRoomsThatStand(rooms))
        assertEquals(RunOutcome.STANDS, run.outcome)
        val playback = BuildingPlayback(run)
        val widest = run.steps.maxOf { step -> step.shifts.maxOf { max(abs(it.dx), max(abs(it.dy), abs(it.dz))) } }
        // The widest drawn movement stays under the elevation levels' limit for a structure that stood.
        assertTrue(widest * playback.exaggeration <= GamePlayback.SHOWN_MOST + 1e-9)
    }

    @Test
    fun aFrameShowsTheMovementAlongItsOwnLineAndUp() {
        val run = simulateBuilding(shop, BuildingFixtures.frame(shop))
        val playback = BuildingPlayback(run)
        val last = run.steps.lastIndex
        val shift = run.steps[last].shifts.first { abs(it.dx) > 0 || abs(it.dy) > 0 }
        val x = FrameLine(Axis.X, shift.at.j)
        val y = FrameLine(Axis.Y, shift.at.i)
        val k = playback.exaggeration.toFloat()
        assertEquals((shift.dx * k).toFloat() to (shift.dz * k).toFloat(), playback.shiftOn(x, last, shift.at))
        assertEquals((shift.dy * k).toFloat() to (shift.dz * k).toFloat(), playback.shiftOn(y, last, shift.at))
    }

    @Test
    fun aPartIsBrokenFromTheStepItBrokeAtAndTheLoadsDirectionIsOnlyForSidewaysLoads() {
        val run = simulateBuilding(shop, BuildingFixtures.frame(shop))
        val playback = BuildingPlayback(run)
        val first = run.breaks.first()
        val at = run.steps.indexOfFirst { it.loadStep == first.loadStep }
        assertTrue(first.partId in playback.brokenAt(at))
        if (at > 0) assertTrue(first.partId !in playback.brokenAt(at - 1))
        run.steps.forEachIndexed { index, step ->
            if (step.phase == RunPhase.DEAD || step.phase == RunPhase.LIVE) assertNull(playback.directionAt(index))
            if (step.phase == RunPhase.QUAKE) assertEquals(step.direction, playback.directionAt(index))
        }
    }

    @Test
    fun theStripHasOnePictureForEachLoadAndWayInTheOrderTheTestGoesAndLightsThemInTurn() {
        for (run in listOf(
            simulateBuilding(rooms, BuildingFixtures.twoRoomsThatStand(rooms)),
            simulateBuilding(shop, BuildingFixtures.frame(shop)),
        )) {
            val playback = BuildingPlayback(run)
            val marks = playback.marks
            assertEquals(marks.distinct(), marks)
            assertEquals(run.steps.map { PhaseMark(it.phase, it.direction) }.toSet(), marks.toSet())
            val lit = run.steps.indices.map { playback.markAt(it) }
            run.steps.forEachIndexed { index, step ->
                assertEquals(PhaseMark(step.phase, step.direction), marks[lit[index]])
            }
            // Never back to a load already passed: the strip goes one way.
            assertEquals(lit.sorted(), lit)
        }
    }
}
