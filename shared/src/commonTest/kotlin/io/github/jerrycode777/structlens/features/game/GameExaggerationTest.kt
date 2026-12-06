package io.github.jerrycode777.structlens.features.game

import io.github.jerrycode777.structlens.features.game.building.BuildingPlayback
import kotlin.test.Test
import kotlin.test.assertTrue

class GameExaggerationTest {
    private fun shown(
        use: Double,
        broke: Boolean = false,
    ): Double {
        val widest = 0.002
        return widest * BuildingPlayback.exaggerationFor(widest, use, broke)
    }

    @Test
    fun aStructureThatWorksLightlyIsDrawnAlmostStill() {
        assertTrue(shown(0.44) < BuildingPlayback.SHOWN_MOST / 3)
    }

    @Test
    fun theDrawnMovementGrowsWithTheHardestUseAndStaysUnderAThirdOfACell() {
        val uses = listOf(0.1, 0.3, 0.5, 0.7, 0.9, 1.0)
        val drawn = uses.map { shown(it) }
        assertTrue(drawn.zipWithNext().all { (a, b) -> a <= b })
        assertTrue(drawn.all { it <= BuildingPlayback.SHOWN_MOST + 1e-9 })
    }

    @Test
    fun aTestThatBrokeIsDrawnAsWideAsOneAtItsLimit() {
        assertTrue(shown(0.3, broke = true) >= shown(0.99))
    }

    @Test
    fun aMovementAlreadyWideIsNeverShrunk() {
        assertTrue(BuildingPlayback.exaggerationFor(widest = 2.0, hardestUse = 1.0, broke = true) == 1)
    }
}
