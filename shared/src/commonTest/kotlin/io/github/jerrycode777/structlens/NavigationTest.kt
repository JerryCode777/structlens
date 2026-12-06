package io.github.jerrycode777.structlens

import io.github.jerrycode777.structlens.features.path.PathStepId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NavigationTest {
    private val everyScreen =
        listOf(
            Screen.Welcome,
            Screen.Start,
            Screen.Assessments,
            Screen.Settings,
            Screen.Game,
            Screen.GameLevel("first-beam"),
            Screen.GameBuilding("preview"),
            Screen.Profile("a-1"),
            Screen.Inspection("a-1"),
            Screen.Evidence("a-1", "photo-9"),
            Screen.Findings("a-1"),
            Screen.Findings("a-1", "cracking:obs-wall-crack"),
            Screen.FindingQuestions("a-1", "unknown-foundation"),
            Screen.Report("a-1"),
            Screen.Plan("a-1"),
            Screen.Drawings("a-1"),
            Screen.Overview("a-1"),
        )

    @Test
    fun everyScreenSurvivesBeingSavedAsText() {
        everyScreen.forEach { screen -> assertEquals(screen, decodeScreen(screen.encode())) }
    }

    @Test
    fun textThatIsNotAScreenDecodesToNull() {
        assertNull(decodeScreen("somewhere-else"))
        assertNull(decodeScreen("evidence|only-one-id"))
        assertNull(decodeScreen(""))
    }

    @Test
    fun aRestoredNavigatorIsOnTheSameScreenWithTheSameWayBack() {
        val navigator = Navigator()
        navigator.open(Screen.Assessments)
        navigator.open(Screen.Inspection("a-1"))
        navigator.open(Screen.Evidence("a-1", "photo-9"))

        val restored = Navigator.restore(navigator.snapshot())

        assertEquals(Screen.Evidence("a-1", "photo-9"), restored.current)
        restored.back()
        assertEquals(Screen.Inspection("a-1"), restored.current)
        restored.back()
        restored.back()
        assertEquals(Screen.Welcome, restored.current)
        assertFalse(restored.canGoBack)
    }

    @Test
    fun aDamagedSnapshotStillStartsAtTheWelcomeScreen() {
        val restored = Navigator.restore(listOf("nonsense", "assessments"))

        assertEquals(Screen.Assessments, restored.current)
        restored.back()
        assertEquals(Screen.Welcome, restored.current)
        assertFalse(restored.canGoBack)
    }

    @Test
    fun backFromAnyStepReturnsToTheOverviewAndThenToTheList() {
        PathStepId.entries.forEach { step ->
            val navigator = Navigator()

            navigator.openStep("a-1", step)

            assertEquals(step, navigator.current.pathStep)
            navigator.back()
            assertEquals(Screen.Overview("a-1"), navigator.current)
            navigator.back()
            assertEquals(Screen.Assessments, navigator.current)
        }
    }

    @Test
    fun openingFindingsPutsTheOverviewUnderneath() {
        val navigator = Navigator()

        navigator.openFindings("a-1")

        assertEquals(Screen.Findings("a-1"), navigator.current)
        navigator.back()
        assertEquals(Screen.Overview("a-1"), navigator.current)
        assertTrue(navigator.canGoBack)
    }

    @Test
    fun theScreeningStandsOnTheDrawingStartInTheTownAndTheTownOnTheTitle() {
        val navigator = Navigator()
        assertEquals(Screen.Welcome, navigator.current, "The app opens on the title of the game")

        // The screening, from wherever it is entered: back leads to the drawing start, then to the town,
        // where the player's real home stands, then to the title.
        navigator.openStep("a-1", PathStepId.FLOOR_PLAN)
        navigator.back()
        navigator.back()
        assertEquals(Screen.Assessments, navigator.current)
        navigator.back()
        assertEquals(Screen.Start, navigator.current)
        navigator.back()
        assertEquals(Screen.Game, navigator.current)
        navigator.back()
        assertEquals(Screen.Welcome, navigator.current)
        assertFalse(navigator.canGoBack)

        navigator.jumpTo(Screen.Assessments, Screen.Settings)
        assertEquals(listOf("welcome", "game", "start", "assessments", "settings"), navigator.snapshot())

        // A level stands on the map, and the map on the title.
        navigator.jumpTo(Screen.Game, Screen.GameLevel("first-beam"))
        assertEquals(Screen.Game, navigator.previous)
        navigator.back()
        navigator.back()
        assertEquals(Screen.Welcome, navigator.current)
        assertNull(navigator.previous)

        // The drawing start is one step from the town, and is not put under itself.
        navigator.jumpTo(Screen.Start)
        assertEquals(listOf("welcome", "game", "start"), navigator.snapshot())
    }

    @Test
    fun anExampleOpenedFromTheTownLeadsBackToTheTownNotOntoTheDrawingBoard() {
        val navigator = Navigator()
        navigator.jumpTo(Screen.Game)

        navigator.openExampleFromTheTown("demo-1", PathStepId.FLOOR_PLAN)

        assertEquals(listOf("welcome", "game", "overview|demo-1", "plan|demo-1"), navigator.snapshot())
        navigator.back()
        assertEquals(Screen.Overview("demo-1"), navigator.current)
        navigator.back()
        assertEquals(Screen.Game, navigator.current)
    }

    @Test
    fun aStackSavedBeforeTheTitleExistedStillOpensWhereItWas() {
        // Then "welcome" was the drawing start; the list stood directly on it.
        val restored = Navigator.restore(listOf("welcome", "assessments", "overview|a-1"))

        assertEquals(Screen.Overview("a-1"), restored.current)
        restored.back()
        assertEquals(Screen.Assessments, restored.current)
        restored.back()
        assertEquals(Screen.Welcome, restored.current)
    }

    @Test
    fun toTheTownGoesBackToTheMapUnderALevelOrPutsItInPlaceOfTheScreen() {
        val navigator = Navigator()
        navigator.jumpTo(Screen.Game, Screen.GameBuilding("first-beam"))
        navigator.toTheTown()
        assertEquals(Screen.Game, navigator.current)
        assertEquals(Screen.Welcome, navigator.previous)
        // A level opened with nothing under it: the town takes its place, and back leads where it led.
        navigator.jumpTo(Screen.GameLevel("training"))
        navigator.toTheTown()
        assertEquals(Screen.Game, navigator.current)
        assertEquals(Screen.Welcome, navigator.previous)
    }
}
