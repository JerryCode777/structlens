package io.github.jerrycode777.structlens.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.jerrycode777.structlens.App
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.storage.FileAssessmentRepository
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.AppSettings
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Drives the real [App] through its main flows without a window. Nodes are found by the same
 * English and Spanish texts a user reads, so a renamed label breaks the test that depends on it.
 */
@OptIn(ExperimentalTestApi::class)
class AppFlowUiTest {
    // Settings and secrets are kept beside the assessments folder, so each test gets its own parent.
    private val dataDirectory =
        Path(SystemTemporaryDirectory, "structlens-ui-test-${Random.nextLong().toString(16)}", "assessments")

    private fun ComposeUiTest.launchApp() {
        setContent { App(dataDirectory = dataDirectory.toString(), settings = AppSettings(AppLanguage.ENGLISH)) }
    }

    private fun ComposeUiTest.count(matcher: SemanticsMatcher): Int = onAllNodes(matcher).fetchSemanticsNodes().size

    /** Waits until [text] is on screen; resources and stored assessments load asynchronously. */
    private fun ComposeUiTest.awaitText(text: String) {
        waitUntil("text \"$text\" to appear", TIMEOUT_MILLIS) { count(hasText(text, substring = true)) > 0 }
    }

    private fun ComposeUiTest.awaitNoText(text: String) {
        waitUntil("text \"$text\" to disappear", TIMEOUT_MILLIS) { count(hasText(text, substring = true)) == 0 }
    }

    /** Clicks the [index]-th clickable element labelled exactly [text], scrolling to it when it can scroll. */
    private fun ComposeUiTest.click(
        text: String,
        index: Int = 0,
    ) {
        val matcher = hasText(text) and hasClickAction()
        waitUntil("clickable \"$text\" #$index to appear", TIMEOUT_MILLIS) { count(matcher) > index }
        val node = onAllNodes(matcher)[index]
        runCatching { node.performScrollTo() }
        node.performClick()
    }

    private fun ComposeUiTest.openDemoFromWelcome() {
        launchApp()
        awaitText(WELCOME_TITLE)
        click("Explore the demo case")
        awaitText("OVERALL REVIEW PRIORITY")
    }

    @Test
    fun welcomeLeadsToTheAssessmentList() =
        runComposeUiTest {
            launchApp()
            awaitText(WELCOME_TITLE)
            awaitText("Preliminary screening and guidance. Not a safety certificate.")

            click("Start an assessment")

            awaitText("New assessment")
            awaitText(DEMO_TITLE)
        }

    @Test
    fun demoCaseIsLabelledAsDemoDataInTheList() =
        runComposeUiTest {
            launchApp()
            awaitText(WELCOME_TITLE)
            click("Start an assessment")

            awaitText(DEMO_TITLE)
            awaitText("DEMO DATA")
        }

    @Test
    fun openingTheDemoCaseShowsItsFindingsAndTheSyntheticNotice() =
        runComposeUiTest {
            openDemoFromWelcome()

            awaitText("Vertical expansion without a documented structural assessment")
            awaitText("High inspection priority")
            awaitText("This tells you what to verify, not whether the house is safe.")
            awaitText("Demo data. This case is synthetic and was not produced by live AI analysis.")
        }

    @Test
    fun reportOfTheDemoCaseOpensAndIsLabelledAsDemoData() =
        runComposeUiTest {
            openDemoFromWelcome()

            click("Report")

            awaitText("What to verify with a professional")
            awaitText("PRELIMINARY SCREENING REPORT")
            awaitText("DEMO DATA")
            awaitText("Limits of this report")
        }

    private fun ComposeUiTest.fillProfileWithUnassessedExpansion() {
        launchApp()
        awaitText(WELCOME_TITLE)
        click("Start an assessment")
        click("New assessment")
        awaitText("Tell us about the building")

        onAllNodes(hasSetTextAction()).onFirst().performTextInput("UI test house")
        // "Yes" and "No" repeat per question: the expansion question comes first, and answering
        // it with "Yes" reveals the engineer question right below it.
        click("Yes", index = 0)
        awaitText("Did an engineer check the original structure before adding them?")
        click("No", index = 1)
        click("Continue to photos")
    }

    @Test
    fun profileLeadsToTheInspectionWithTheFirstPhotoToTake() =
        runComposeUiTest {
            fillProfileWithUnassessedExpansion()

            awaitText("STEP 2 OF 3 · INSPECTION")
            awaitText("NEXT PHOTO · FACADE")
            awaitText("STILL NEEDED")
            // No provider key in a test: the screen must say that nothing reviews the photos.
            awaitText("No AI assistant is set up")
            awaitNoText("Demo data. This case is synthetic")
        }

    @Test
    fun profileWithAnUnassessedExpansionReachesFindingsWithTheHighPriorityFinding() =
        runComposeUiTest {
            fillProfileWithUnassessedExpansion()
            awaitText("STEP 2 OF 3 · INSPECTION")

            click("Findings")

            awaitText("OVERALL REVIEW PRIORITY")
            awaitText("Vertical expansion without a documented structural assessment")
            awaitText("High inspection priority")
            awaitNoText("Demo data. This case is synthetic")

            val saved = runSavedAssessments().single()
            assertEquals("UI test house", saved.title)
            assertEquals(Answer.YES, saved.profile.hasVerticalExpansion)
            assertEquals(Answer.NO, saved.profile.expansionAssessedByEngineer)
        }

    @Test
    fun languageSwitchesToSpanishAndBack() =
        runComposeUiTest {
            launchApp()
            awaitText(WELCOME_TITLE)

            click("ES")
            awaitText("Una primera mirada a la estructura de tu casa")
            awaitNoText(WELCOME_TITLE)

            click("EN")
            awaitText(WELCOME_TITLE)
            awaitNoText("Una primera mirada a la estructura de tu casa")
        }

    @Test
    fun spanishIsKeptWhenMovingToAnotherScreen() =
        runComposeUiTest {
            launchApp()
            awaitText(WELCOME_TITLE)
            click("ES")

            click("Iniciar una evaluación")

            awaitText("DATOS DE DEMOSTRACIÓN")
            assertTrue(count(hasText("DEMO DATA")) == 0)
        }

    private fun runSavedAssessments() =
        buildList {
            runTest { addAll(FileAssessmentRepository(dataDirectory).loadAll()) }
        }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val WELCOME_TITLE = "A first look at the structure of your home"
        const val DEMO_TITLE = "Two-storey family home (synthetic demo)"
    }
}
