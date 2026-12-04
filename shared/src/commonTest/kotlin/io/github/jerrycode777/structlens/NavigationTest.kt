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
            Screen.Assessments,
            Screen.Settings,
            Screen.Game,
            Screen.GameLevel("first-beam"),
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
}
