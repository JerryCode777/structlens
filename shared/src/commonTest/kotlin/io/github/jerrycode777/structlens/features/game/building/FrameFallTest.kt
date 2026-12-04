package io.github.jerrycode777.structlens.features.game.building

import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.partsOn
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FrameFallTest {
    private val shop = BuildingLevels.byId("corner-shop")!!
    private val front = FrameLine(Axis.X, 0)

    @Test
    fun aFrameBecomesAFlatLevelWithTheSamePartsInTheSamePlaces() {
        val build = BuildingFixtures.frame(shop)
        val frame = FrameAsLevel(shop, build.parts, front)
        val shown = build.parts.partsOn(front, shop.grid).filter { it !is BuildingPart.Slab }
        assertEquals(shown.map { it.id }.toSet(), frame.parts.map { it.id }.toSet())
        val column = shown.filterIsInstance<BuildingPart.Column>().first { it.storey == 1 }
        val flat = frame.parts.first { it.id == column.id }
        assertEquals(GridPoint(shop.grid.xs[column.at.i], shop.grid.heightOf(1)), flat.a)
        assertEquals(GridPoint(shop.grid.xs[column.at.i], shop.grid.heightOf(2)), flat.b)
        // The slabs on the line carry the level's furniture and people as floors.
        assertTrue(frame.level.floors.isNotEmpty())
    }

    @Test
    fun aBuildingThatFallsComesDownAndComesToRest() {
        val build = BuildingFixtures.frame(shop)
        val run = simulateBuilding(shop, build)
        assertEquals(RunOutcome.COLLAPSES, run.outcome)
        val playback = BuildingPlayback(run)
        val frame = FrameAsLevel(shop, build.parts, run.hardestLines.firstOrNull() ?: front)
        val fall = assertNotNull(frame.fallOf(playback))
        val highest = fall.y.max()
        var steps = 0
        while (!fall.finished && steps < 2_000) {
            fall.step()
            steps++
        }
        assertTrue(fall.finished, "It comes to rest")
        assertTrue(fall.y.max() < highest, "It came down")
    }

    @Test
    fun aBuildingThatStandsHasNoFall() {
        val rooms = BuildingLevels.byId("two-rooms")!!
        val build = BuildingFixtures.twoRoomsThatStand(rooms)
        val playback = BuildingPlayback(simulateBuilding(rooms, build))
        assertNull(FrameAsLevel(rooms, build.parts, FrameLine(Axis.X, 0)).fallOf(playback))
    }
}
