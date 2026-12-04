package io.github.jerrycode777.structlens.features.game.building

import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.buildingGapsOf
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BuildingTutorialTest {
    private val words =
        BuildingGuideWords("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13", "14", "15", "16", "17")
    private val guide = BuildingGuide.firstDay(words)

    /** The build after the tutorial's parts, placed and taken, up to step [until]. */
    private fun builtUntil(until: Int): BuildingBuild =
        guide.steps.take(until).fold(guide.start) { build, step ->
            when (step) {
                is BuildingGuideStep.Place -> build.copy(parts = build.parts + step.part)
                is BuildingGuideStep.Take -> build.copy(parts = build.parts.filterNot { it.id == step.part.id })
                else -> build
            }
        }

    @Test
    fun theFirstTestFallsAndTheOneFixMakesItStand() {
        val firstTest = guide.steps.indexOfFirst { it is BuildingGuideStep.Test }
        val secondTest = guide.steps.indexOfLast { it is BuildingGuideStep.Test }
        val first = builtUntil(firstTest)
        assertEquals(emptyList(), buildingGapsOf(guide.level, first), "Nothing is missing at the first test")
        assertTrue(simulateBuilding(guide.level, first).outcome != RunOutcome.STANDS, "The first test does not stand")
        val second = builtUntil(secondTest)
        assertEquals(RunOutcome.STANDS, simulateBuilding(guide.level, second).outcome)
    }

    @Test
    fun aStepMovesOnOnlyWhenThePlayerHasDoneIt() {
        val start = BuildingGuideState(BuildingTool.Remove, guide.start, tested = false, shown3d = false)
        assertEquals(0, guide.advanced(0, start))
        val picked = (guide.steps[0] as BuildingGuideStep.Pick).tool
        assertEquals(1, guide.advanced(0, start.copy(tool = picked)))
        val placed = (guide.steps[1] as BuildingGuideStep.Place).part
        assertEquals(
            2,
            guide.advanced(
                1,
                start.copy(
                    tool = picked,
                    build =
                        guide.start.copy(
                            parts =
                                guide.start.parts + placed,
                        ),
                ),
            ),
        )
        // Leaving a result is told by the screen, not guessed from the state.
        val keep = guide.steps.indexOfFirst { it is BuildingGuideStep.KeepBuilding }
        assertEquals(keep, guide.advanced(keep, start.copy(tested = true)))
    }

    @Test
    fun everyPartTheTutorialAsksForIsOneTheLevelAllows() {
        var build = guide.start
        for (step in guide.steps) {
            if (step is BuildingGuideStep.Place) {
                val (next, why) =
                    applyAll(
                        guide.level,
                        build,
                        listOf(
                            io.github.jerrycode777.structlens.core.game.BuildingEdit
                                .Add(step.part),
                        ),
                    )
                assertEquals(null, why, "${step.part.id}")
                build = next!!
            }
            if (step is BuildingGuideStep.Take) {
                build =
                    build.copy(parts = build.parts.filterNot { it.id == step.part.id })
            }
        }
    }
}
