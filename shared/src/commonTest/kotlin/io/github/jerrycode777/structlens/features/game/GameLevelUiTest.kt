package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.coach.gameReading
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GameFixtures
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GameLevels
import io.github.jerrycode777.structlens.core.game.GameNotice
import io.github.jerrycode777.structlens.core.game.GameRun
import io.github.jerrycode777.structlens.core.game.GameSolutions
import io.github.jerrycode777.structlens.core.game.GameStory
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.simulate
import io.github.jerrycode777.structlens.designsystem.QuietButton
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.game.coach.GAME_COACH_CARD_TAG
import io.github.jerrycode777.structlens.features.game.coach.GAME_COACH_MORE_TAG
import io.github.jerrycode777.structlens.features.game.coach.GAME_COACH_TAG
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.gameCoachSlot
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A level of the game played the way a player would: by dragging on the site and pressing its buttons. */
@OptIn(ExperimentalTestApi::class)
class GameLevelUiTest {
    private val level = GameLevels.all.first()
    private val results = mutableListOf<GameRun>()
    private var leftForNext = 0

    private fun ComposeUiTest.show(
        language: AppLanguage = AppLanguage.ENGLISH,
        build: GameBuild = GameBuild(),
        brief: String? = null,
        width: Int = 900,
        site: GameLevel = level,
        coach: GameCoachSlot = { _, _, _, onPropose ->
            QuietButton("Show the change", { onPropose(listOf(GameFixtures.fix)) })
        },
    ) {
        setContentIn(language) {
            StructLensTheme {
                Box(Modifier.requiredSize(width.dp, 700.dp)) {
                    GameLevelScreen(
                        level = site,
                        title = "A first beam",
                        brief = brief,
                        onBack = {},
                        onResult = { results += it },
                        onNext = { leftForNext++ },
                        lesson = "A long beam bends more.",
                        hint = "Try a column in the middle.",
                        // By default a coach that puts forward one change as soon as a result is told, as the real panel may.
                        coach = coach,
                        initialBuild = build,
                        // The film is played to its end at once; what it shows on the way is tested without a screen.
                        reducedMotion = true,
                    )
                }
            }
        }
        waitForIdle()
        // The level's client asks first; the player takes the job, and then the site is theirs.
        if (brief == null) {
            onAllNodes(hasText("Take the job") and hasClickAction()).fetchSemanticsNodes().firstOrNull()?.let {
                onNode(hasText("Take the job") and hasClickAction()).performClick()
                waitForIdle()
            }
            onAllNodes(hasText("Aceptar el encargo") and hasClickAction()).fetchSemanticsNodes().firstOrNull()?.let {
                onNode(hasText("Aceptar el encargo") and hasClickAction()).performClick()
                waitForIdle()
            }
        }
    }

    private fun ComposeUiTest.count(text: String): Int =
        onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().size

    /** Where the point ([x], [y]) of the grid is on the stage, in the stage's own pixels, as the stage itself says. */
    private fun ComposeUiTest.cell(
        x: Int,
        y: Int,
    ): Offset =
        onNode(hasTestTag(GAME_STAGE_TAG))
            .fetchSemanticsNode()
            .config[StageViewKey]
            .cell(x.toFloat(), y.toFloat())

    private fun ComposeUiTest.drag(
        fromX: Int,
        fromY: Int,
        toX: Int,
        toY: Int,
        release: Boolean = true,
    ) {
        val from = cell(fromX, fromY)
        val to = cell(toX, toY)
        onNode(hasTestTag(GAME_STAGE_TAG)).performTouchInput {
            down(from)
            for (step in 1..6) {
                advanceEventTime(16)
                moveTo(from + (to - from) * (step / 6f))
            }
            if (release) up()
        }
        waitForIdle()
    }

    private fun ComposeUiTest.pick(
        description: String,
        substring: Boolean = false,
    ) {
        onNode(hasContentDescription(description, substring = substring) and hasClickAction()).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.press(text: String) {
        onNode(hasText(text) and hasClickAction()).performClick()
        waitForIdle()
    }

    // The game's own stored builds for its first level: a first try that must not pass, and one that stands.
    private val played = GameSolutions.byLevel.getValue(level.id)
    private val weak = played.naive
    private val sound = played.solution

    @Test
    fun aDragBuildsAPartAndTheBudgetFollows() =
        runComposeUiTest {
            show()
            onNode(hasContentDescription("Budget: 0 of ${level.budget} spent")).assertExists()

            // The first tool in hand is a column: dragged up from a foundation, two cells.
            drag(0, 0, 0, 2)

            val cost = 2 * PartType.LIGHT_COLUMN.costPerUnit
            onNode(hasContentDescription("Budget: $cost of ${level.budget} spent")).assertExists()
            onNode(hasContentDescription("The site of the level, with 1 parts built")).assertExists()
        }

    @Test
    fun whileDraggingThePriceIsToldAndARefusedPartSaysWhyAndIsNotBuilt() =
        runComposeUiTest {
            show()

            drag(0, 0, 0, 2, release = false)
            assertEquals(1, count("This part costs ${2 * PartType.LIGHT_COLUMN.costPerUnit}."))
            onNode(hasTestTag(GAME_STAGE_TAG)).performTouchInput { up() }
            waitForIdle()

            // Up from the ground where the level has no foundation.
            drag(1, 0, 1, 2, release = false)
            assertEquals(1, count("There is no foundation there to stand on."))
            onNode(hasTestTag(GAME_STAGE_TAG)).performTouchInput { up() }
            waitForIdle()
            onNode(hasContentDescription("The site of the level, with 1 parts built")).assertExists()
        }

    @Test
    fun theTestStaysOffAndSaysWhyUntilEveryFloorHasABeamUnderIt() =
        runComposeUiTest {
            show()
            onNode(hasTestTag(GAME_TEST_TAG)).assertIsNotEnabled()

            drag(0, 0, 0, 2)
            drag(4, 0, 4, 2)
            assertEquals(1, count("A floor has no beam under it yet"))
            onNode(hasTestTag(GAME_TEST_TAG)).assertIsNotEnabled()

            pick("Build with: Light beam.", substring = true)
            drag(0, 2, 4, 2)
            onNode(hasTestTag(GAME_TEST_TAG)).assertIsEnabled()
            assertEquals(0, count("A floor has no beam under it yet"))
        }

    @Test
    fun undoRedoRemoveAndClearChangeTheBuild() =
        runComposeUiTest {
            show(build = weak)
            onNode(hasContentDescription("The site of the level, with ${weak.parts.size} parts built")).assertExists()

            pick("Remove")
            // A tap on the middle of the first part of the build.
            val first = weak.parts.first()
            val middle = (cell(first.a.x, first.a.y) + cell(first.b.x, first.b.y)) / 2f
            onNode(hasTestTag(GAME_STAGE_TAG)).performTouchInput { click(middle) }
            waitForIdle()
            onNode(
                hasContentDescription("The site of the level, with ${weak.parts.size - 1} parts built"),
            ).assertExists()

            pick("Undo")
            onNode(hasContentDescription("The site of the level, with ${weak.parts.size} parts built")).assertExists()
            pick("Redo")
            onNode(
                hasContentDescription("The site of the level, with ${weak.parts.size - 1} parts built"),
            ).assertExists()
            pick("Clear")
            onNode(hasContentDescription("The site of the level, with 0 parts built")).assertExists()
            pick("Undo")
            onNode(
                hasContentDescription("The site of the level, with ${weak.parts.size - 1} parts built"),
            ).assertExists()
        }

    @Test
    fun aStructureThatFallsIsToldAsFallenAndThePlayerGoesBackToTheSameBuild() =
        runComposeUiTest {
            show(build = weak)

            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitUntil("the result to be told", TIMEOUT) { count("It fell") > 0 }

            assertEquals(RunOutcome.COLLAPSES, results.single().outcome)
            assertEquals(0, count("Next level"))
            assertEquals(
                0,
                onAllNodes(hasContentDescription("of 3 stars", substring = true)).fetchSemanticsNodes().size,
            )

            press("Keep building")
            onNode(hasContentDescription("The site of the level, with ${weak.parts.size} parts built")).assertExists()
            onNode(hasTestTag(GAME_TEST_TAG)).assertIsEnabled()
        }

    @Test
    fun aStructureThatStandsGetsItsStarsAndTheWayToTheNextLevel() =
        runComposeUiTest {
            show(build = sound)

            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitUntil("the result to be told", TIMEOUT) { count("It stands") > 0 }

            val run = results.single()
            assertEquals(RunOutcome.STANDS, run.outcome)
            assertTrue(run.stars in 1..3)
            onNode(hasContentDescription("${run.stars} of 3 stars")).assertExists()
            onNode(
                hasTestTag(GAME_RESULT_TAG) and hasAnyDescendant(hasText("${run.cost} / ${level.budget}")),
            ).assertExists()

            press("Next level")
            assertEquals(1, leftForNext)
        }

    @Test
    fun aLevelOfTheStoryOpensOnItsClientWhoReactsToTheTest() =
        runComposeUiTest {
            // A brief is given here only to keep the helper from taking the job: the client speaks instead of it.
            show(build = GameBuild(), brief = "unused")
            val story = assertNotNull(GameStory.commission(level.id)).text(Language.ENGLISH, null)

            onNode(hasTestTag(CLIENT_DIALOGUE_TAG)).assertExists()
            assertEquals(1, count(story.request))
            assertEquals(1, count(story.demand))
            assertEquals(1, count(GameNotice.ENGLISH))
            press("Take the job")
            onNode(hasTestTag(CLIENT_DIALOGUE_TAG)).assertDoesNotExist()
            onNode(hasTestTag(GAME_TEST_TAG)).assertExists()
        }

    @Test
    fun theClientIsPleasedWithABuildingThatStandsAndDustyBesideOneThatFell() =
        runComposeUiTest {
            show(build = weak)
            val story = assertNotNull(GameStory.commission(level.id)).text(Language.ENGLISH, null)
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitUntil("the result to be told", TIMEOUT) { count("It fell") > 0 }
            onNode(hasTestTag(CLIENT_REACTION_TAG)).assertExists()
            assertEquals(1, count(story.afterCollapse))
            assertEquals(0, count(story.afterWin))
        }

    @Test
    fun theSiteAndTheResultSayItIsAGame() =
        runComposeUiTest {
            show(build = weak)

            assertEquals(1, count(GameNotice.ENGLISH))
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitUntil("the result to be told", TIMEOUT) { count("It fell") > 0 }
            assertEquals(1, count(GameNotice.ENGLISH))
        }

    @Test
    fun theCoachsPanelWaitsBehindWhyFoldedToItsFirstSentence() =
        runComposeUiTest {
            // A first try of a level whose reading has more than one sentence, and the panel as the
            // routing builds it, without an AI coach.
            val (site, built) =
                GameLevels.all
                    .map { it to GameSolutions.byLevel.getValue(it.id).naive }
                    .first { (site, built) ->
                        gameReading(site, built, simulate(site, built), Language.ENGLISH).hints.size > 1
                    }
            show(build = built, site = site, coach = gameCoachSlot(site, coach = null) {})
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitUntil(
                "the result to be told",
                TIMEOUT,
            ) { onAllNodes(hasTestTag(GAME_WHY_TAG)).fetchSemanticsNodes().isNotEmpty() }

            // Nothing of the coach is on the result until the player asks why.
            onNode(hasTestTag(GAME_COACH_TAG)).assertDoesNotExist()
            onNode(hasTestTag(GAME_WHY_TAG)).performClick()
            waitForIdle()
            onNode(hasTestTag(GAME_COACH_TAG)).assertExists()
            // Folded: the first sentence of the game's reading, and the rest only after "More".
            onNode(hasTestTag(GAME_COACH_CARD_TAG + "test-0")).assertExists()
            onNode(hasTestTag(GAME_COACH_CARD_TAG + "test-1")).assertDoesNotExist()
            onNode(hasTestTag(GAME_COACH_MORE_TAG)).performScrollTo().performClick()
            waitForIdle()
            onNode(hasTestTag(GAME_COACH_CARD_TAG + "test-1")).assertExists()
        }

    @Test
    fun aChangeTheCoachPutsForwardIsShownOnTheSiteAndBuiltOnlyByThePlayer() =
        runComposeUiTest {
            show(build = GameFixtures.failingBuild)
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitUntil("the result to be told", TIMEOUT) { count("It fell") > 0 }

            onNode(hasTestTag(GAME_WHY_TAG)).performClick()
            waitForIdle()
            press("Show the change")

            // Back on the site: the change is said to be a suggestion, and nothing was built.
            assertEquals(1, count("the change the coach suggests"))
            val parts = GameFixtures.failingBuild.parts.size
            onNode(hasContentDescription("The site of the level, with $parts parts built")).assertExists()

            // Dismissed, it is gone and still nothing was built.
            press("Dismiss")
            assertEquals(0, count("the change the coach suggests"))
            onNode(hasContentDescription("The site of the level, with $parts parts built")).assertExists()
        }

    @Test
    fun thePlayerMakesTheCoachsChangeWithOneTapAndCanUndoIt() =
        runComposeUiTest {
            show(build = GameFixtures.failingBuild)
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitUntil("the result to be told", TIMEOUT) { count("It fell") > 0 }
            onNode(hasTestTag(GAME_WHY_TAG)).performClick()
            waitForIdle()
            press("Show the change")
            val parts = GameFixtures.failingBuild.parts.size

            press("Make this change")
            onNode(hasContentDescription("The site of the level, with ${parts + 1} parts built")).assertExists()
            assertEquals(0, count("the change the coach suggests"))

            pick("Undo")
            onNode(hasContentDescription("The site of the level, with $parts parts built")).assertExists()
        }

    @Test
    fun theGamesOwnHintIsOfferedAfterAFailedTestAndShownWhenAskedFor() =
        runComposeUiTest {
            show(build = weak)
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitUntil("the result to be told", TIMEOUT) { count("It fell") > 0 }

            // Offered, not pushed. And no lesson for a level that was not won.
            assertEquals(0, count("Try a column in the middle."))
            assertEquals(0, count("A long beam bends more."))
            // The hint waits behind "Why?" with the rest of the reasons.
            onNode(hasTestTag(GAME_WHY_TAG)).performClick()
            waitForIdle()
            assertEquals(1, count("A hint from the game"))
            assertEquals(1, count("Try a column in the middle."))
        }

    @Test
    fun aLevelThatIsWonSaysWhatItShowedAndOffersNoHint() =
        runComposeUiTest {
            show(build = sound)
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitUntil("the result to be told", TIMEOUT) { count("It stands") > 0 }

            assertEquals(1, count("Learned"))
            assertEquals(1, count("A long beam bends more."))
            // The hint is for a test that fell: behind "Why?" there is the coach, and no hint.
            onNode(hasTestTag(GAME_WHY_TAG)).performClick()
            waitForIdle()
            assertEquals(0, count("A hint from the game"))
        }

    @Test
    fun theTestShowsItsLoadsAsAStripOfPictures() =
        runComposeUiTest {
            show(build = weak)
            mainClock.autoAdvance = false
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            mainClock.advanceTimeBy(100)
            // The first phase is the furniture, said in words for whoever does not see the pictures.
            onNode(hasTestTag(GAME_PHASES_TAG)).assertExists()
            onNode(hasContentDescription("Carrying its own weight and furniture")).assertExists()
            mainClock.autoAdvance = true
        }

    private fun ComposeUiTest.tap(
        x: Int,
        y: Int,
    ) {
        val at = cell(x, y)
        onNode(hasTestTag(GAME_STAGE_TAG)).performTouchInput { click(at) }
        waitForIdle()
    }

    @Test
    fun twoTapsBuildTheSamePartAsADrag() =
        runComposeUiTest {
            show()
            // A tap chooses where the column starts and a second where it ends.
            tap(0, 0)
            onNode(hasContentDescription("The site of the level, with 0 parts built")).assertExists()
            tap(0, 2)
            onNode(hasContentDescription("The site of the level, with 1 parts built")).assertExists()
            val cost = 2 * PartType.LIGHT_COLUMN.costPerUnit
            onNode(hasContentDescription("Budget: $cost of ${level.budget} spent")).assertExists()

            // Tapping the start again lets it go: nothing is built.
            tap(4, 0)
            tap(4, 0)
            tap(4, 2)
            onNode(hasContentDescription("The site of the level, with 1 parts built")).assertExists()
        }

    @Test
    fun aPartTheBudgetCannotPayForSaysHowManyCoinsItLacks() =
        runComposeUiTest {
            show()
            pick("Build with: Heavy beam.", substring = true)
            // A heavy beam across the whole first level costs more than its budget.
            val from = cell(0, 2)
            val to = cell(level.width, 2)
            onNode(hasTestTag(GAME_STAGE_TAG)).performTouchInput {
                down(from)
                for (step in 1..6) {
                    advanceEventTime(16)
                    moveTo(from + (to - from) * (step / 6f))
                }
            }
            waitForIdle()
            val part = proposedPart(PartType.HEAVY_BEAM, GridPoint(0, 2), GridPoint(level.width, 2), "x")
            if (part.cost > level.budget) {
                assertEquals(1, count("That needs ${part.cost - level.budget} coins more than you have left."))
            }
            onNode(hasTestTag(GAME_STAGE_TAG)).performTouchInput { up() }
        }

    @Test
    fun theGoalOfALevelIsSaidUnderItsName() =
        runComposeUiTest {
            show()
            onNode(hasContentDescription("What it must take:", substring = true)).assertExists()
        }

    @Test
    fun theLevelSpeaksSpanish() =
        runComposeUiTest {
            show(AppLanguage.SPANISH, build = weak)

            assertEquals(1, count(GameNotice.SPANISH))
            onNode(hasContentDescription("Construir con: Columna ligera", substring = true)).assertExists()
            onNode(hasText("Probar") and hasClickAction()).performClick()
            waitUntil("the result to be told", TIMEOUT) { count("Se cayó") > 0 }
            assertEquals(1, count("Seguir construyendo"))
        }

    @Test
    fun onAPhoneTheSameLevelIsBuiltByHandAndTested() =
        runComposeUiTest {
            show(width = 400)

            // Every part of the game's stored solution, dragged from its one end to its other.
            for (part in sound.parts) {
                pick("Build with: " + NAMES.getValue(part.type) + ".", substring = true)
                drag(part.a.x, part.a.y, part.b.x, part.b.y)
            }
            onNode(hasContentDescription("The site of the level, with ${sound.parts.size} parts built")).assertExists()
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitUntil("the result to be told", TIMEOUT) { count("It stands") > 0 }
        }

    private companion object {
        const val TIMEOUT = 10_000L
        val NAMES =
            mapOf(
                PartType.LIGHT_COLUMN to "Light column",
                PartType.HEAVY_COLUMN to "Heavy column",
                PartType.LIGHT_BEAM to "Light beam",
                PartType.HEAVY_BEAM to "Heavy beam",
                PartType.BRACE to "Brace",
                PartType.WALL to "Wall",
            )
    }
}
