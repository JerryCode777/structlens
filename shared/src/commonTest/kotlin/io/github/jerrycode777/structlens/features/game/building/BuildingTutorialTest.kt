package io.github.jerrycode777.structlens.features.game.building

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingEdit
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.BuildingTutorial
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.TutorialAction
import io.github.jerrycode777.structlens.core.game.samePartAs
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BuildingTutorialTest {
    private val guide = BuildingGuide.fromCore(Language.ENGLISH, "Look in 3D.")

    /** The build after the hand's steps up to [until], made through core's checks; a beam of another type is swapped. */
    private fun builtUntil(until: Int): BuildingBuild =
        guide.steps.take(until).fold(guide.start) { build, step ->
            if (step !is BuildingGuideStep.Place) return@fold build
            val old = build.parts.firstOrNull { it.javaClass == step.part.javaClass && it.samePlaceAs(step.part) }
            val edits = listOfNotNull(old?.let { BuildingEdit.Remove(it.id) }, BuildingEdit.Add(step.part))
            assertNotNull(applyAll(guide.level, build, edits).first, step.part.id)
        }

    /** Two beams on the same bay of the same line and floor, or two columns at the same node and storey. */
    private fun BuildingPart.samePlaceAs(other: BuildingPart) =
        (
            this is BuildingPart.Beam && other is BuildingPart.Beam && line == other.line && bay == other.bay &&
                level == other.level
        ) ||
            (this is BuildingPart.Column && other is BuildingPart.Column && at == other.at && storey == other.storey) ||
            (this is BuildingPart.Slab && other is BuildingPart.Slab && bay == other.bay && level == other.level)

    @Test
    fun theHandsStepsBuildWhatCoresTutorialAsksBeforeEachTest() {
        val tests =
            guide.steps
                .withIndex()
                .filter { it.value is BuildingGuideStep.Test }
                .map { it.index }
        val coreTests =
            BuildingTutorial.steps
                .withIndex()
                .filter { it.value.action == TutorialAction.TEST }
                .map { it.index }
        assertEquals(coreTests.size, tests.size)
        tests.zip(coreTests).forEach { (mine, core) ->
            val built = builtUntil(mine)
            val expected = BuildingTutorial.buildAfter(core)
            assertEquals(expected.parts.size, built.parts.size)
            assertTrue(expected.parts.all { want -> built.parts.any { it.samePartAs(want) } })
            assertEquals(BuildingTutorial.steps[core].outcome, simulateBuilding(guide.level, built).outcome)
        }
    }

    @Test
    fun aStepMovesOnOnlyWhenThePlayerHasDoneIt() {
        val start = BuildingGuideState(guide.startTool, guide.start, tested = false, shown3d = false)
        assertEquals(0, guide.advanced(0, start))
        val picked = (guide.steps[0] as BuildingGuideStep.Pick).tool
        assertEquals(1, guide.advanced(0, start.copy(tool = picked)))
        val frame = guide.steps.withIndex().first { it.value is BuildingGuideStep.OpenFrame }
        val line = (frame.value as BuildingGuideStep.OpenFrame).frame
        assertEquals(frame.index, guide.advanced(frame.index, start))
        assertEquals(frame.index + 1, guide.advanced(frame.index, start.copy(frame = line)))
        val keep = guide.steps.indexOfFirst { it is BuildingGuideStep.KeepBuilding }
        assertEquals(keep, guide.advanced(keep, start.copy(tested = true)))
    }

    @Test
    fun theFrontAndBackBeamsAreDrawnOnThePlanAndTheSideBeamsOnTopInTheirFrames() {
        val beams = guide.steps.filterIsInstance<BuildingGuideStep.Place>().filter { it.part is BuildingPart.Beam }
        val light = beams.takeWhile { (it.part as BuildingPart.Beam).type == PartType.LIGHT_BEAM }
        assertEquals(listOf(false, false, true, true), light.map { it.inFrame })
        // Each frame is opened before its beam is put on top.
        for (place in light.filter { it.inFrame }) {
            val at = guide.steps.indexOf(place)
            assertEquals(
                BuildingGuideStep.OpenFrame(place.line, (place.part as BuildingPart.Beam).line),
                guide.steps[at - 1],
            )
        }
        // The drag's two ends are the beam's two columns.
        val front = light.first().part as BuildingPart.Beam
        val grid = guide.level.grid
        val (a, b) = grid.beamEnds(front)
        val drawn = beamsBetween(grid.nodeAt(a.x, a.y)!!, grid.nodeAt(b.x, b.y)!!, front.level, front.type)
        assertTrue(drawn.single().samePartAs(front), "$drawn")
    }

    @Test
    fun theLinesAreCoresAndTheLastOneIsWhatTheStandingTestShowed() {
        val first = BuildingTutorial.text(BuildingTutorial.steps.first(), Language.ENGLISH).ask
        assertEquals(first, guide.steps.first().line)
        val standing = BuildingTutorial.steps.last { it.outcome == RunOutcome.STANDS }
        assertEquals(BuildingTutorial.text(standing, Language.ENGLISH).shows, guide.steps.last().line)
    }
}
