package io.github.jerrycode777.structlens.features.game

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.Tutorial
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The game's tutorial as the screen walks it, without a screen. */
class GameTutorialTest {
    private val words = GuideWords(pick = { "pick $it" }, watching = "watch", keepBuilding = "keep", tryAgain = "again")
    private val tutorial =
        GameTutorial.of(
            Tutorial.steps,
            Tutorial.level,
            { Tutorial.text(it, Language.ENGLISH) },
            words,
        )

    @Test
    fun aPieceIsPickedFromTheTrayBeforeItIsFirstBuiltAndEveryTestHasItsWayOn() {
        val kinds = tutorial.steps.map { it::class.simpleName }
        // The first column is already in hand; the beam is picked; after the fall the column is picked again.
        assertEquals(
            listOf("Build", "Build", "Pick", "Build", "Test", "AfterFall", "Pick", "Build", "Test", "Finish"),
            kinds,
        )
        assertEquals(PartType.LIGHT_BEAM, (tutorial.steps[2] as GuideStep.Pick).type)
        assertEquals(PartType.LIGHT_COLUMN, (tutorial.steps[6] as GuideStep.Pick).type)
        // A last test that falls goes back to picking the column for the fix.
        assertEquals(6, (tutorial.steps.last() as GuideStep.Finish).retry)
    }

    @Test
    fun theStepsSayTheGamesOwnWords() {
        val first = Tutorial.text(Tutorial.steps.first(), Language.ENGLISH)
        assertEquals(first.ask, tutorial.steps.first().line)
        val fell = Tutorial.text(Tutorial.steps.first { it.id == "first-test" }, Language.ENGLISH)
        assertEquals(fell.shows + " keep", (tutorial.steps[5] as GuideStep.AfterFall).line)
    }

    @Test
    fun aStepMovesOnOnlyWhenWhatItAsksForIsDone() {
        val held = GameTool.Build(PartType.LIGHT_COLUMN)
        val building = TutorialPhase.BUILDING
        assertEquals(0, tutorial.advanced(0, building, GameBuild(), held, null))
        // A column somewhere else is not the one asked for.
        val elsewhere = GameBuild(listOf(GamePart("x", GridPoint(1, 0), GridPoint(1, 2), PartType.LIGHT_COLUMN)))
        assertEquals(0, tutorial.advanced(0, building, elsewhere, held, null))
        // The asked column, built from its top down, counts as well.
        val asked = GameBuild(listOf(GamePart("x", GridPoint(0, 2), GridPoint(0, 0), PartType.LIGHT_COLUMN)))
        assertEquals(1, tutorial.advanced(0, building, asked, held, null))
    }

    @Test
    fun aLastTestThatDoesNotStandSendsThePlayerBackToTheFix() {
        val finish = tutorial.steps.indexOfFirst { it is GuideStep.Finish }
        val retry = (tutorial.steps[finish] as GuideStep.Finish).retry
        val tool = GameTool.Build(PartType.LIGHT_BEAM)
        val built = Tutorial.buildAfter(2)
        assertEquals(finish, tutorial.advanced(finish, TutorialPhase.TOLD, built, tool, RunOutcome.COLLAPSES))
        assertEquals(retry, tutorial.advanced(finish, TutorialPhase.BUILDING, built, tool, RunOutcome.COLLAPSES))
        assertTrue(tutorial.steps[retry] is GuideStep.Pick)
        // Over a last test that stood, the tutorial stays on its last step: the way on is the player's.
        assertEquals(finish, tutorial.advanced(finish, TutorialPhase.TOLD, built, tool, RunOutcome.STANDS))
    }
}
