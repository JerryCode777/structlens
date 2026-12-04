package io.github.jerrycode777.structlens.features.game

import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.checkPart
import io.github.jerrycode777.structlens.core.game.simulate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The script of the tutorial, against the game's own rules and engine. */
class GameTutorialTest {
    private val tutorial = GameTutorial.levelOne
    private val level = tutorial.level

    @Test
    fun theFirstTryFallsAndTheSecondStandsAsTheGameIsTunedNow() {
        // If the first level is retuned so that the lesson no longer holds, this says so.
        assertEquals(RunOutcome.COLLAPSES, simulate(level, tutorial.firstTry).outcome)
        assertEquals(RunOutcome.STANDS, simulate(level, tutorial.secondTry).outcome)
    }

    @Test
    fun everyPartTheHandShowsCanBeBuiltWhereItIsShown() {
        var build = GameBuild()
        for (step in tutorial.steps.filterIsInstance<TutorialStep.Build>()) {
            val part = step.part.copy(id = "t${build.parts.size}")
            assertNull(checkPart(level, build, part), "The level takes $part")
            build = build.copy(parts = build.parts + part)
        }
    }

    @Test
    fun aStepMovesOnOnlyWhenWhatItAsksForIsDone() {
        val held = GameTool.Build(PartType.LIGHT_COLUMN)
        val building = TutorialPhase.BUILDING
        assertEquals(0, tutorial.advanced(0, building, GameBuild(), held, null))
        // A column somewhere else is not the one asked for.
        val elsewhere = GameBuild(listOf(GamePart("x", GridPoint(2, 0), GridPoint(2, 2), PartType.LIGHT_COLUMN)))
        assertEquals(0, tutorial.advanced(0, building, elsewhere, held, null))
        // The asked column, built from its top down, counts as well.
        val asked = GameBuild(listOf(GamePart("x", GridPoint(0, 2), GridPoint(0, 0), PartType.LIGHT_COLUMN)))
        assertEquals(1, tutorial.advanced(0, building, asked, held, null))
    }

    @Test
    fun aLastTestThatDoesNotStandSendsThePlayerBackToTheFix() {
        val finish = tutorial.steps.indexOfFirst { it is TutorialStep.Finish }
        val retry = (tutorial.steps[finish] as TutorialStep.Finish).retry
        val tool = GameTool.Build(PartType.LIGHT_BEAM)
        assertEquals(
            finish,
            tutorial.advanced(finish, TutorialPhase.TOLD, tutorial.firstTry, tool, RunOutcome.COLLAPSES),
        )
        val back = tutorial.advanced(finish, TutorialPhase.BUILDING, tutorial.firstTry, tool, RunOutcome.COLLAPSES)
        assertEquals(retry, back)
        assertTrue(tutorial.steps[retry] is TutorialStep.Pick)
        // Over a last test that stood, the tutorial stays on its last step: the way on is the player's.
        assertEquals(finish, tutorial.advanced(finish, TutorialPhase.TOLD, tutorial.secondTry, tool, RunOutcome.STANDS))
    }
}
