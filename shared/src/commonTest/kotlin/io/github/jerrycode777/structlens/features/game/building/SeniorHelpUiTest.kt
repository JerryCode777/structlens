package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.coach.GameCoach
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.scripted
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingRun
import io.github.jerrycode777.structlens.core.game.FreeSiteSize
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.buildingLevelText
import io.github.jerrycode777.structlens.features.game.CLIENT_DIALOGUE_TAG
import io.github.jerrycode777.structlens.features.game.GAME_TEST_TAG
import io.github.jerrycode777.structlens.features.game.LESSON_GOT_IT_TAG
import io.github.jerrycode777.structlens.features.game.TUTORIAL_LINE_TAG
import io.github.jerrycode777.structlens.features.game.coach.GAME_COACH_TAG
import io.github.jerrycode777.structlens.features.game.coach.GameBuildingCoachPanel
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * The senior's help is there whenever a player is stuck: a "?" on every level of the campaign that
 * gives the hints before the first test too, an offer of help after a while without building, a
 * tutorial step shown again when it waits, and, after a fall, the way to ask the AI coach why.
 */
@OptIn(ExperimentalTestApi::class)
class SeniorHelpUiTest {
    private val level = assertNotNull(BuildingLevels.byId("first-beam"))
    private val results = mutableListOf<BuildingRun>()

    private fun ComposeUiTest.show(
        build: BuildingBuild = BuildingBuild(),
        on: BuildingLevel = level,
        language: AppLanguage = AppLanguage.ENGLISH,
        coach: GameCoach? = null,
    ) {
        val words = buildingLevelText(on, language.content)
        setContentIn(language) {
            CompositionLocalProvider(LocalHelpWaits provides TEST_HELP_WAITS) {
                Box(Modifier.requiredSize(1000.dp, 760.dp)) {
                    BuildingPlanScreen(
                        on,
                        words.title,
                        onBack = {},
                        lesson = words.lesson.takeIf { on.scored },
                        onResult = { results += it },
                        initialBuild = build,
                        reducedMotion = true,
                        coach = { tried, run, onHighlight ->
                            GameBuildingCoachPanel(on, tried, run, coach, onHighlight, collapsed = true)
                        },
                        coachAnswers = coach != null,
                    )
                }
            }
        }
        waitForIdle()
        if (on.scored) {
            onNode(hasTestTag(CLIENT_DIALOGUE_TAG)).assertExists()
            onNode(
                hasText(
                    if (language ==
                        AppLanguage.SPANISH
                    ) {
                        "Aceptar el encargo"
                    } else {
                        "Take the job"
                    },
                ),
            ).performClick()
            waitForIdle()
        }
    }

    private fun ComposeUiTest.press(tag: String) {
        val node = onNode(hasTestTag(tag))
        // A button in a card that scrolls is scrolled to first; one on the screen itself is pressed where it is.
        if (onAllNodes(hasTestTag(tag) and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()) {
            node.performScrollTo()
        }
        node.performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.has(tag: String) = onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun theSeniorsQuestionMarkIsOnACampaignLevelAndNotOnTheFreeSite() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            onNode(hasTestTag(HELP_BUTTON_TAG) and hasContentDescription("Ask the senior for a hint")).assertExists()
            assertEquals(false, has(HELP_PANEL_TAG))
            press(HELP_BUTTON_TAG)
            onNode(hasTestTag(HELP_PANEL_TAG) and hasAnyDescendant(hasText("The senior's help"))).assertExists()
            press(HELP_CLOSE_TAG)
            assertEquals(false, has(HELP_PANEL_TAG))
        }

    @Test
    fun theFreeSiteHasNoQuestionMark() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val free = BuildingLevels.freeSite(FreeSiteSize.entries.first(), shake = 1.0)
            show(BuildingFixtures.frame(free), on = free)
            assertEquals(false, has(HELP_BUTTON_TAG))
        }

    @Test
    fun theTutorialHasNoQuestionMarkButShowsAStepAgainAfterAWhile() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            setContentIn(AppLanguage.ENGLISH) {
                CompositionLocalProvider(LocalHelpWaits provides TEST_HELP_WAITS) {
                    Box(Modifier.requiredSize(1000.dp, 720.dp)) {
                        BuildingTutorialScreen(onDone = {}, onSkip = {}, reducedMotion = true, playerName = "Ana")
                    }
                }
            }
            waitForIdle()
            onNode(hasText("Start")).performClick()
            waitForIdle()
            assertEquals(false, has(HELP_BUTTON_TAG))
            onNode(hasTestTag(TUTORIAL_LINE_TAG)).assertExists()
            mainClock.advanceTimeBy(TEST_TUTORIAL_NUDGE_MILLIS - 1_000)
            assertEquals(false, has(TUTORIAL_NUDGE_TAG), "not before the step has waited")
            assertEquals(false, has(GUIDE_NUDGE_TAG))
            mainClock.advanceTimeBy(2_000)
            onNode(hasTestTag(TUTORIAL_NUDGE_TAG) and hasText("Try this:")).assertExists()
            onNode(hasTestTag(GUIDE_NUDGE_TAG)).assertExists()
            // The senior's offer is not the tutorial's: the guide does the guiding.
            mainClock.advanceTimeBy(TEST_IDLE_HELP_MILLIS)
            assertEquals(false, has(HELP_IDLE_TAG))
        }

    @Test
    fun beforeTheFirstTestTheHelpGivesTheIdeaWhatToDoFirstAndTheStudiosSolutionWithItsCap() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            press(HELP_BUTTON_TAG)
            onNode(hasTestTag(HINT_OFFER_TAG) and hasAnyDescendant(hasText("Want a hint?"))).assertExists()

            press(HINT_OFFER_TAG)
            onNode(
                hasTestTag(HINT_IDEA_TAG) and hasText(buildingLevelText(level, Language.ENGLISH).lesson),
            ).assertExists()

            // Hint 2 before any test: what to build first, read from the level, not where it broke.
            press(HINT_OFFER_TAG)
            onNode(
                hasTestTag(HINT_FIRST_STEP_TAG) and hasText("What to do first", substring = true) and
                    hasText("storey 1 still needs columns at A-1", substring = true),
            ).assertExists()
            assertEquals(false, has(HINT_PLACE_TAG))
            assertEquals(false, has(HELP_ASK_WHY_TAG), "nothing to ask why before a test")

            press(HINT_OFFER_TAG)
            onNode(hasTestTag(HINT_STUDIO_TAG)).assertExists()
            press(HINT_COPY_TAG)
            assertEquals(false, has(HELP_PANEL_TAG), "the copied build is shown")
            press(GAME_TEST_TAG)
            assertEquals(RunOutcome.STANDS, results.last().outcome)
            assertEquals(1, results.last().stars, "seeing the studio's solution caps the visit at one star")
            press(LESSON_GOT_IT_TAG)
            onNode(hasTestTag(HINT_CAPPED_TAG)).assertExists()
        }

    @Test
    fun afterAFallTheHelpSaysWhereItBrokeAndOffersToAskTheSeniorWhy() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(BuildingFixtures.frame(level), coach = GameCoach(scripted()))
            press(GAME_TEST_TAG)
            assertEquals(RunOutcome.COLLAPSES, results.last().outcome)
            press(HELP_BUTTON_TAG)
            press(HINT_OFFER_TAG)
            press(HINT_OFFER_TAG)
            onNode(hasTestTag(HINT_PLACE_TAG) and hasText("try a heavy beam there", substring = true)).assertExists()
            assertEquals(false, has(HINT_FIRST_STEP_TAG))
            onNode(hasTestTag(HELP_ASK_WHY_TAG) and hasAnyDescendant(hasText("Ask the senior why"))).assertExists()
            assertEquals(false, has(GAME_COACH_TAG))
            press(HELP_ASK_WHY_TAG)
            // The same coach as behind "Why?", inside the help.
            onNode(hasTestTag(GAME_COACH_TAG) and hasAnyAncestor(hasTestTag(HELP_PANEL_TAG))).assertExists()
        }

    @Test
    fun withoutAnAiThereIsNoAskingTheSeniorWhy() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(BuildingFixtures.frame(level))
            press(GAME_TEST_TAG)
            assertEquals(RunOutcome.COLLAPSES, results.last().outcome)
            press(HELP_BUTTON_TAG)
            onNode(hasTestTag(HELP_PANEL_TAG)).assertExists()
            assertEquals(false, has(HELP_ASK_WHY_TAG))
        }

    @Test
    fun theGameWaitsLongerThanTheseTestsDo() {
        assertEquals(HelpWaits(idleHelpMillis = 45_000, tutorialNudgeMillis = 15_000), HelpWaits())
    }

    @Test
    fun theSeniorOffersHelpOnceAfterAWhileWithoutBuildingOrTesting() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            mainClock.advanceTimeBy(TEST_IDLE_HELP_MILLIS - 1_000)
            assertEquals(false, has(HELP_IDLE_TAG), "not before the player has been idle a while")
            mainClock.advanceTimeBy(2_000)
            onNode(
                hasTestTag(HELP_IDLE_TAG) and hasAnyDescendant(hasText("Stuck? I can give you a hint.")),
            ).assertExists()
            // Dismissed, it does not come back on this visit.
            press(HELP_IDLE_DISMISS_TAG)
            assertEquals(false, has(HELP_IDLE_TAG))
            mainClock.advanceTimeBy(TEST_IDLE_HELP_MILLIS * 2)
            assertEquals(false, has(HELP_IDLE_TAG))
        }

    @Test
    fun theOfferOpensTheHelpAndATestStartsTheWaitAgain() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(BuildingFixtures.frame(level))
            mainClock.advanceTimeBy(TEST_IDLE_HELP_MILLIS - 5_000)
            // A test, and its result on the screen, keep the senior quiet.
            press(GAME_TEST_TAG)
            mainClock.advanceTimeBy(TEST_IDLE_HELP_MILLIS * 2)
            assertEquals(false, has(HELP_IDLE_TAG), "not while a result is shown")
            onNode(hasText("Keep building")).performScrollTo().performClick()
            waitForIdle()
            mainClock.advanceTimeBy(TEST_IDLE_HELP_MILLIS + 1_000)
            press(HELP_IDLE_OPEN_TAG)
            onNode(hasTestTag(HELP_PANEL_TAG)).assertExists()
            assertEquals(false, has(HELP_IDLE_TAG))
        }

    @Test
    fun theHelpSpeaksSpanish() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(language = AppLanguage.SPANISH)
            onNode(hasTestTag(HELP_BUTTON_TAG) and hasContentDescription("Pídele una pista al sénior del estudio"))
                .assertExists()
            mainClock.advanceTimeBy(TEST_IDLE_HELP_MILLIS + 1_000)
            onNode(hasText("¿Atascado? Te puedo dar una pista.")).assertExists()
            press(HELP_IDLE_OPEN_TAG)
            onNode(hasText("La ayuda del sénior")).assertExists()
            press(HINT_OFFER_TAG)
            press(HINT_OFFER_TAG)
            onNode(
                hasTestTag(HINT_FIRST_STEP_TAG) and hasText("Qué hacer primero", substring = true) and
                    hasText("columnas", substring = true),
            ).assertExists()
        }
}
