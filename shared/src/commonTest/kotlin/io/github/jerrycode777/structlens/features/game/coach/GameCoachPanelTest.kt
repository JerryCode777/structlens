package io.github.jerrycode777.structlens.features.game.coach

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.agent.AgentReply
import io.github.jerrycode777.structlens.core.agent.VisionAgent
import io.github.jerrycode777.structlens.core.coach.BuildingCoachFixtures.broke
import io.github.jerrycode777.structlens.core.coach.BuildingCoachFixtures.failedRun
import io.github.jerrycode777.structlens.core.coach.BuildingCoachFixtures.failing
import io.github.jerrycode777.structlens.core.coach.BuildingCoachFixtures.goodCall
import io.github.jerrycode777.structlens.core.coach.BuildingCoachFixtures.level
import io.github.jerrycode777.structlens.core.coach.BuildingCoachFixtures.other
import io.github.jerrycode777.structlens.core.coach.BuildingCoachFixtures.otherRun
import io.github.jerrycode777.structlens.core.coach.GameCoach
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.calling
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.scripted
import io.github.jerrycode777.structlens.core.coach.buildingReading
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingRun
import io.github.jerrycode777.structlens.core.game.buildingBreakSentence
import io.github.jerrycode777.structlens.core.game.buildingRunSentence
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The coach's panel on the result of a building's test, as the app shows it: the game's own reading at
 * once, the AI's when asked, each named.
 */
@OptIn(ExperimentalTestApi::class)
class GameCoachPanelTest {
    private val highlights = mutableListOf<Set<String>>()
    private var settingsOpened = 0
    private var shownBuild by mutableStateOf(failing)
    private var shownRun by mutableStateOf(failedRun)

    private fun ComposeUiTest.show(
        agent: VisionAgent? = null,
        language: AppLanguage = AppLanguage.ENGLISH,
        headed: Boolean = true,
    ) {
        val coach = agent?.let(::GameCoach)
        setContentIn(language) {
            StructLensTheme {
                Box(Modifier.requiredSize(480.dp, 720.dp).verticalScroll(rememberScrollState())) {
                    GameBuildingCoachPanel(
                        level = level,
                        build = shownBuild,
                        run = shownRun,
                        coach = coach,
                        onHighlight = { highlights += it },
                        onOpenSettings = { settingsOpened++ },
                        headed = headed,
                    )
                }
            }
        }
    }

    /** The game's own sentence for the break the fixture ends with. */
    private fun firstBreakIn(language: Language): String =
        buildingBreakSentence(level, failing, checkNotNull(failedRun.firstBreak), language, first = true)

    private fun ComposeUiTest.shown(text: String) =
        onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.press(label: String) {
        onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.tapCard(key: String) {
        onNode(hasTestTag(GAME_COACH_CARD_TAG + key)).performScrollTo().performClick()
        waitForIdle()
    }

    /** A live agent in everything but the network: it is not synthetic, and answers from a script. */
    private class LiveLike(
        private val scripted: VisionAgent,
    ) : VisionAgent by scripted {
        override val isSynthetic: Boolean = false
    }

    @Test
    fun withoutAnAiTheGameReadsTheTestItselfAndSaysItIsNotAnAi() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(agent = null)

            assertTrue(shown("From the test"))
            assertTrue(shown("Written by the game from what the test measured. No AI."))
            assertTrue(shown(firstBreakIn(Language.ENGLISH)))
            assertTrue(shown("broke first"))
            // Nothing here is presented as an AI's, and there is no coach to ask.
            assertFalse(shown("The AI coach"))
            assertEquals(0, onAllNodes(hasText("Ask the coach")).fetchSemanticsNodes().size)
            assertTrue(
                shown("An AI coach can also read your test once an AI is set up. The game is complete without it."),
            )
            press("Open Settings")
            assertEquals(1, settingsOpened)

            // A sentence that points at a part lights it up, and tapping it again puts it out.
            tapCard("test-0")
            assertEquals(setOf(broke), highlights.last())
            tapCard("test-0")
            assertEquals(emptySet(), highlights.last())
        }

    @Test
    fun theCoachIsAskedByThePlayerAndItsHintsComeUnderItsOwnNameBesideTheGamesReading() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val agent = scripted(calling(goodCall))
            show(LiveLike(agent))

            // Nothing is sent until the player asks, and the line beside the button says what would be.
            assertTrue(agent.toolTurnRequests.isEmpty())
            // What is sent, in one short line; the whole sentence on "More".
            assertTrue(shown("Sends your structure and this test to the AI."))
            assertFalse(shown("Nothing else is sent."))
            onNodeWithTag(GAME_COACH_CONSENT_MORE_TAG).performScrollTo().performClick()
            assertTrue(
                shown(
                    "Your structure and this test will be sent to the AI: through the contest demo access, or to your own provider if you saved a key. Nothing else is sent.",
                ),
            )
            assertFalse(shown("The AI coach"))
            press("Ask the coach")

            assertEquals(1, agent.toolTurnRequests.size)
            // The building's coach is offered hints only: a building's changes are made in its plan and frames.
            assertEquals(
                1,
                agent.toolTurnRequests
                    .single()
                    .tools.size,
            )
            assertTrue(shown("The AI coach"))
            assertTrue(shown("An AI's reading of this test. It decides nothing: the next test does."))
            assertTrue(shown("Something to try"))
            assertTrue(shown("Try a deeper beam where it broke."))
            assertTrue(shown("Why it ended this way"))
            assertTrue(shown("Under the weight alone the beam was already past what it can take."))
            assertFalse(shown("EXAMPLE"), "A live answer is not marked as scripted")
            assertFalse(shown("A change to try"))
            // The game's own reading stays, under its own name.
            assertTrue(shown("From the test"))
            assertTrue(shown(firstBreakIn(Language.ENGLISH)))

            tapCard("ai-1")
            assertEquals(setOf("c00", "c10"), highlights.last())
            tapCard("story-0")
            assertEquals(setOf(broke), highlights.last())

            // It may be asked again, a few times; then the panel says so and asks no more.
            repeat(MAX_ASKS - 1) { press("Ask the coach again") }
            assertEquals(MAX_ASKS, agent.toolTurnRequests.size)
            onNode(hasText("Ask the coach again") and hasClickAction()).assertIsNotEnabled()
            assertTrue(shown("The coach has been asked 3 times about this test."))
        }

    @Test
    fun aScriptedCoachIsNeverShownAsALiveOneAndTheWholePanelIsInSpanish() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(scripted(calling(goodCall)), AppLanguage.SPANISH)

            assertTrue(shown("De la prueba"))
            assertTrue(shown(firstBreakIn(Language.SPANISH)))
            assertTrue(shown("se rompió primero"))
            // A scripted agent sends nothing anywhere, and says what it is before and after.
            assertFalse(shown("se enviarán al proveedor"))
            assertTrue(shown("EJEMPLO · entrenador con guion, no es una respuesta de IA en vivo"))
            press("Preguntar al entrenador")

            assertTrue(shown("El entrenador de IA"))
            assertTrue(shown("Algo que probar"))
            assertEquals(
                2,
                onAllNodes(hasText("EJEMPLO · entrenador con guion", substring = true)).fetchSemanticsNodes().size,
                "Above the hints and beside the button",
            )
        }

    @Test
    fun aCoachThatCannotAnswerLeavesTheGamesReadingAndSaysSo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(LiveLike(scripted({ AgentReply.Failure(AgentFailure.NETWORK) })))
            press("Ask the coach")

            assertTrue(shown("The coach could not answer this time. What the test itself showed is above."))
            assertTrue(shown(firstBreakIn(Language.ENGLISH)))
            assertFalse(shown("The AI coach"))
            // It can be tried again.
            onNode(hasText("Ask the coach") and hasClickAction()).assertExists()
        }

    @Test
    fun aNewTestStartsAfreshAndABuildThatWasNotTestedHasNoCoachToAsk() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val agent = scripted(calling(goodCall))
            show(LiveLike(agent))
            press("Ask the coach")
            tapCard("ai-0")
            assertEquals(setOf(broke), highlights.last())

            // The player changes the structure and tests again: the old hints are gone with the old test.
            shownBuild = other
            shownRun = otherRun
            waitForIdle()
            assertEquals(emptySet(), highlights.last())
            assertFalse(shown("The AI coach"))
            assertTrue(shown(buildingRunSentence(level, other, otherRun, Language.ENGLISH)))
            onNode(hasText("Ask the coach") and hasClickAction()).assertExists()

            // Nothing built: nothing was tested, so there is nothing to send and nothing to ask.
            val empty = BuildingBuild()
            val untested: BuildingRun = simulateBuilding(level, empty)
            shownBuild = empty
            shownRun = untested
            waitForIdle()
            assertTrue(shown(buildingRunSentence(level, empty, untested, Language.ENGLISH)))
            assertEquals(0, onAllNodes(hasText("Ask the coach")).fetchSemanticsNodes().size)
            assertEquals(1, agent.toolTurnRequests.size)
        }

    @Test
    fun foldedThePanelShowsOneSentenceOfTheTestAndTheRestOnMore() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            // The plain frame of a campaign level whose reading has more than one sentence.
            val (site, built, tested) =
                BuildingLevels.all
                    .map { it to BuildingFixtures.frame(it) }
                    .map { (site, built) -> Triple(site, built, simulateBuilding(site, built)) }
                    .first { (site, built, tested) ->
                        buildingReading(site, built, tested, Language.ENGLISH).hints.size > 1
                    }
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    Box(Modifier.requiredSize(480.dp, 720.dp).verticalScroll(rememberScrollState())) {
                        GameBuildingCoachPanel(
                            level = site,
                            build = built,
                            run = tested,
                            coach = null,
                            onHighlight = {},
                            collapsed = true,
                        )
                    }
                }
            }

            onNodeWithTag(GAME_COACH_CARD_TAG + "test-0").assertExists()
            assertEquals(0, onAllNodes(hasTestTag(GAME_COACH_CARD_TAG + "test-1")).fetchSemanticsNodes().size)
            onNodeWithTag(GAME_COACH_MORE_TAG).performScrollTo().performClick()
            onNodeWithTag(GAME_COACH_CARD_TAG + "test-1").assertExists()
            assertEquals(0, onAllNodes(hasTestTag(GAME_COACH_MORE_TAG)).fetchSemanticsNodes().size)
        }

    @Test
    fun withoutItsHeadingTheGamesReadingStandsAloneAndTheAiAnswerKeepsItsLabel() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(LiveLike(scripted(calling(goodCall))), headed = false)

            assertFalse(shown("From the test"))
            assertTrue(shown(firstBreakIn(Language.ENGLISH)))
            press("Ask the coach")
            // The AI's part is always named for what it is, whatever the screen around it shows.
            assertTrue(shown("The AI coach"))
            assertTrue(shown("An AI's reading of this test. It decides nothing: the next test does."))
        }
}
