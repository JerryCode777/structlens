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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GameLevels
import io.github.jerrycode777.structlens.core.game.GameNotice
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GameRun
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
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
    ) {
        setContentIn(language) {
            StructLensTheme {
                Box(Modifier.requiredSize(width.dp, 700.dp)) {
                    GameLevelScreen(
                        level = level,
                        title = "A first beam",
                        brief = brief,
                        onBack = {},
                        onResult = { results += it },
                        onNext = { leftForNext++ },
                        initialBuild = build,
                        // The film is played to its end at once; what it shows on the way is tested without a screen.
                        reducedMotion = true,
                    )
                }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.count(text: String): Int =
        onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().size

    /** Where the point ([x], [y]) of the grid is on the stage, in the stage's own pixels. */
    private fun ComposeUiTest.cell(
        x: Int,
        y: Int,
    ): Offset {
        val size = onNode(hasTestTag(GAME_STAGE_TAG)).fetchSemanticsNode().size
        return fitView(level, size.width.toFloat(), size.height.toFloat()).cell(x.toFloat(), y.toFloat())
    }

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

    private fun ComposeUiTest.pick(description: String) {
        onNode(hasContentDescription(description) and hasClickAction()).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.press(text: String) {
        onNode(hasText(text) and hasClickAction()).performClick()
        waitForIdle()
    }

    private fun part(
        id: String,
        ax: Int,
        ay: Int,
        bx: Int,
        by: Int,
        type: PartType,
    ) = GamePart(id, GridPoint(ax, ay), GridPoint(bx, by), type)

    private val weak =
        GameBuild(
            listOf(
                part("a", 0, 0, 0, 2, PartType.LIGHT_COLUMN),
                part("b", 4, 0, 4, 2, PartType.LIGHT_COLUMN),
                part("c", 0, 2, 4, 2, PartType.LIGHT_BEAM),
            ),
        )

    private val sound =
        GameBuild(
            listOf(
                part("a", 0, 0, 0, 2, PartType.LIGHT_COLUMN),
                part("m", 2, 0, 2, 2, PartType.LIGHT_COLUMN),
                part("b", 4, 0, 4, 2, PartType.LIGHT_COLUMN),
                part("c", 0, 2, 2, 2, PartType.LIGHT_BEAM),
                part("d", 2, 2, 4, 2, PartType.LIGHT_BEAM),
            ),
        )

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

            pick("Build with: Light beam")
            drag(0, 2, 4, 2)
            onNode(hasTestTag(GAME_TEST_TAG)).assertIsEnabled()
            assertEquals(0, count("A floor has no beam under it yet"))
        }

    @Test
    fun undoRedoRemoveAndClearChangeTheBuild() =
        runComposeUiTest {
            show(build = weak)
            onNode(hasContentDescription("The site of the level, with 3 parts built")).assertExists()

            pick("Remove")
            onNode(hasTestTag(GAME_STAGE_TAG)).performTouchInput { click((cell(0, 1))) }
            waitForIdle()
            onNode(hasContentDescription("The site of the level, with 2 parts built")).assertExists()

            press("Undo")
            onNode(hasContentDescription("The site of the level, with 3 parts built")).assertExists()
            press("Redo")
            onNode(hasContentDescription("The site of the level, with 2 parts built")).assertExists()
            press("Clear")
            onNode(hasContentDescription("The site of the level, with 0 parts built")).assertExists()
            press("Undo")
            onNode(hasContentDescription("The site of the level, with 2 parts built")).assertExists()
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
            onNode(hasContentDescription("The site of the level, with 3 parts built")).assertExists()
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
            assertEquals(1, count("Cost: ${run.cost} of ${level.budget}"))

            press("Next level")
            assertEquals(1, leftForNext)
        }

    @Test
    fun anEmptyLevelOpensOnWhatItAsksAndSaysItIsAGame() =
        runComposeUiTest {
            show(brief = "Carry the floor to the ground.")

            assertEquals(1, count(GameNotice.ENGLISH))
            assertEquals(1, count("Carry the floor to the ground."))
            press("Build")
            assertEquals(0, count("Carry the floor to the ground."))
            assertEquals(1, count(GameNotice.ENGLISH))
            onNode(hasTestTag(GAME_TEST_TAG)).assertExists()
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
    fun theLevelSpeaksSpanish() =
        runComposeUiTest {
            show(AppLanguage.SPANISH, build = weak)

            assertEquals(1, count(GameNotice.SPANISH))
            onNode(hasContentDescription("Construir con: Columna ligera")).assertExists()
            onNode(hasText("Probar") and hasClickAction()).performClick()
            waitUntil("the result to be told", TIMEOUT) { count("Se cayó") > 0 }
            assertEquals(1, count("Seguir construyendo"))
        }

    @Test
    fun onAPhoneTheSameLevelIsBuiltAndTested() =
        runComposeUiTest {
            show(width = 400)

            drag(0, 0, 0, 2)
            drag(2, 0, 2, 2)
            drag(4, 0, 4, 2)
            pick("Build with: Light beam")
            drag(0, 2, 2, 2)
            drag(2, 2, 4, 2)
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitUntil("the result to be told", TIMEOUT) { count("It stands") > 0 }
        }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
