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
import io.github.jerrycode777.structlens.core.coach.GameCoach
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.calling
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.callingBoth
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.failedRun
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.failing
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.goodCall
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.level
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.middleColumn
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.scripted
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.standing
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.standingRun
import io.github.jerrycode777.structlens.core.coach.gameReading
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildEdit
import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GameFixtures
import io.github.jerrycode777.structlens.core.game.GameLevels
import io.github.jerrycode777.structlens.core.game.GameRun
import io.github.jerrycode777.structlens.core.game.GameSolutions
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.breakSentence
import io.github.jerrycode777.structlens.core.game.partName
import io.github.jerrycode777.structlens.core.game.runSentence
import io.github.jerrycode777.structlens.core.game.simulate
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The coach's panel on the result of a test: the game's own reading at once, the AI's when asked, each named. */
@OptIn(ExperimentalTestApi::class)
class GameCoachPanelTest {
    private val highlights = mutableListOf<Set<String>>()
    private var settingsOpened = 0
    private val proposed = mutableListOf<List<BuildEdit>>()
    private var showsChanges = false
    private var shownBuild by mutableStateOf(failing)
    private var shownRun by mutableStateOf(failedRun)

    private fun ComposeUiTest.show(
        agent: VisionAgent? = null,
        language: AppLanguage = AppLanguage.ENGLISH,
        build: GameBuild = failing,
        run: GameRun = failedRun,
    ) {
        shownBuild = build
        shownRun = run
        val coach = agent?.let(::GameCoach)
        setContentIn(language) {
            StructLensTheme {
                Box(Modifier.requiredSize(480.dp, 720.dp).verticalScroll(rememberScrollState())) {
                    GameCoachPanel(
                        level = level,
                        build = shownBuild,
                        run = shownRun,
                        coach = coach,
                        onHighlight = { highlights += it },
                        onOpenSettings = { settingsOpened++ },
                        onPropose = if (showsChanges) ({ proposed += it }) else null,
                    )
                }
            }
        }
    }

    /** The game's own sentence for the break the fixture ends with. */
    private fun firstBreakIn(language: Language): String =
        breakSentence(level, failing, checkNotNull(failedRun.firstBreak), language, first = true)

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
        runComposeUiTest {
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
            assertEquals(setOf("beam"), highlights.last())
            tapCard("test-0")
            assertEquals(emptySet(), highlights.last())
        }

    @Test
    fun theCoachIsAskedByThePlayerAndItsHintsComeUnderItsOwnNameBesideTheGamesReading() =
        runComposeUiTest {
            val agent = scripted(calling(goodCall))
            show(LiveLike(agent))

            // Nothing is sent until the player asks, and the line beside the button says what would be.
            assertTrue(agent.toolTurnRequests.isEmpty())
            // What is sent, in one short line; the whole sentence on "More".
            assertTrue(shown("Sends your structure and this test to your AI."))
            assertFalse(shown("Nothing else is sent."))
            onNodeWithTag(GAME_COACH_CONSENT_MORE_TAG).performScrollTo().performClick()
            assertTrue(
                shown("Your structure and this test will be sent to the AI provider you set up. Nothing else is sent."),
            )
            assertFalse(shown("The AI coach"))
            press("Ask the coach")

            assertEquals(1, agent.toolTurnRequests.size)
            assertTrue(shown("The AI coach"))
            assertTrue(shown("An AI's reading of this test. It decides nothing: the next test does."))
            assertTrue(shown("Something to try"))
            assertTrue(shown("Try a stronger beam, or something under its middle."))
            assertTrue(shown("Why it ended this way"))
            assertTrue(shown("Under the weight alone the beam was already past what it can take."))
            assertFalse(shown("EXAMPLE"), "A live answer is not marked as scripted")
            // The game's own reading stays, under its own name.
            assertTrue(shown("From the test"))
            assertTrue(shown(firstBreakIn(Language.ENGLISH)))

            tapCard("ai-1")
            assertEquals(setOf("left", "right"), highlights.last())
            tapCard("story-0")
            assertEquals(setOf("beam"), highlights.last())

            // It may be asked again, a few times; then the panel says so and asks no more.
            repeat(MAX_ASKS - 1) { press("Ask the coach again") }
            assertEquals(MAX_ASKS, agent.toolTurnRequests.size)
            onNode(hasText("Ask the coach again") and hasClickAction()).assertIsNotEnabled()
            assertTrue(shown("The coach has been asked 3 times about this test."))
        }

    @Test
    fun aScriptedCoachIsNeverShownAsALiveOneAndTheWholePanelIsInSpanish() =
        runComposeUiTest {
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
        runComposeUiTest {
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
        runComposeUiTest {
            val agent = scripted(calling(goodCall))
            show(LiveLike(agent))
            press("Ask the coach")
            tapCard("ai-0")
            assertEquals(setOf("beam"), highlights.last())

            // The player fixes the structure and tests again: the old hints are gone with the old test.
            shownBuild = standing
            shownRun = standingRun
            waitForIdle()
            assertEquals(emptySet(), highlights.last())
            assertFalse(shown("The AI coach"))
            assertTrue(shown(runSentence(level, standing, standingRun, Language.ENGLISH)))
            onNode(hasText("Ask the coach") and hasClickAction()).assertExists()

            // Nothing built: nothing was tested, so there is nothing to send and nothing to ask.
            shownBuild = GameBuild()
            shownRun = simulate(level, GameBuild())
            waitForIdle()
            assertTrue(shown(runSentence(level, GameBuild(), simulate(level, GameBuild()), Language.ENGLISH)))
            assertEquals(0, onAllNodes(hasText("Ask the coach")).fetchSemanticsNodes().size)
            assertEquals(1, agent.toolTurnRequests.size)
        }

    @Test
    fun aProposedChangeIsShownAsACardThatSaysNobodyKnowsYetAndIsOnlyHandedToTheBoard() =
        runComposeUiTest {
            showsChanges = true
            val agent = scripted(callingBoth(goodCall, middleColumn))
            show(LiveLike(agent))
            press("Ask the coach")

            assertTrue(shown("A change to try"))
            // What the change is, in the game's own words; why, in the coach's.
            assertTrue(
                shown(
                    "Add " +
                        partName(
                            level,
                            GameFixtures.fix.let { (it as BuildEdit.Add).part },
                            Language.ENGLISH,
                        ) + ".",
                ),
            )
            assertTrue(shown("A support under the middle shortens how far the beam has to reach."))
            assertTrue(
                shown("The coach does not know whether this will hold. If you make the change, the test decides."),
            )
            assertTrue(proposed.isEmpty(), "Nothing is handed over until the player asks to see it")

            press("Show it on the board")
            val add = assertIs<BuildEdit.Add>(proposed.single().single())
            assertEquals(GridPoint(2, 0) to GridPoint(2, 2), add.part.a to add.part.b)
            // The panel changed nothing: the build it was given is the one it still shows.
            assertEquals(failing, shownBuild)
        }

    @Test
    fun whereTheBoardCannotShowAChangeNoneIsAskedForAndNoneIsShown() =
        runComposeUiTest {
            showsChanges = false
            val agent = scripted(callingBoth(goodCall, middleColumn))
            show(LiveLike(agent))
            press("Ask the coach")

            assertTrue(shown("The AI coach"))
            assertFalse(shown("A change to try"))
            assertEquals(0, onAllNodes(hasText("Show it on the board")).fetchSemanticsNodes().size)
            assertEquals(
                1,
                agent.toolTurnRequests
                    .single()
                    .tools.size,
                "The change tool was not even offered",
            )
        }

    @Test
    fun foldedThePanelShowsOneSentenceOfTheTestAndTheRestOnMore() =
        runComposeUiTest {
            // A first try of one of the game's levels whose reading has more than one sentence.
            val (site, built, tested) =
                GameLevels.all
                    .map { it to GameSolutions.byLevel.getValue(it.id).naive }
                    .map { (site, built) -> Triple(site, built, simulate(site, built)) }
                    .first { (site, built, tested) ->
                        gameReading(site, built, tested, Language.ENGLISH).hints.size > 1
                    }
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    Box(Modifier.requiredSize(480.dp, 720.dp).verticalScroll(rememberScrollState())) {
                        GameCoachPanel(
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
        runComposeUiTest {
            val agent = scripted(calling(goodCall))
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    Box(Modifier.requiredSize(480.dp, 720.dp).verticalScroll(rememberScrollState())) {
                        GameCoachPanel(
                            level = level,
                            build = failing,
                            run = failedRun,
                            coach = GameCoach(LiveLike(agent)),
                            onHighlight = {},
                            headed = false,
                        )
                    }
                }
            }

            assertFalse(shown("From the test"))
            assertTrue(shown(firstBreakIn(Language.ENGLISH)))
            press("Ask the coach")
            // The AI's part is always named for what it is, whatever the screen around it shows.
            assertTrue(shown("The AI coach"))
            assertTrue(shown("An AI's reading of this test. It decides nothing: the next test does."))
        }
}
