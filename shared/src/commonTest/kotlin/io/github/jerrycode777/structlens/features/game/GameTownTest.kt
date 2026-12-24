package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.Chapter
import io.github.jerrycode777.structlens.core.game.StoryCard
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.game.scene3d.RoomUse
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The map as a town: lots, sites and finished buildings, and the engineer at the plot reached. */
@OptIn(ExperimentalTestApi::class)
class GameTownTest {
    @Test
    fun aPlotIsALotUntilItOpensASiteUntilPassedThenFinished() {
        assertEquals(PlotState.LOCKED, plotStateOf(open = false, stars = 0))
        assertEquals(PlotState.LOCKED, plotStateOf(open = false, stars = 2))
        assertEquals(PlotState.OPEN, plotStateOf(open = true, stars = 0))
        assertEquals(PlotState.PASSED, plotStateOf(open = true, stars = 1))
    }

    @Test
    fun theEngineerStandsByThePlotReachedAndThePlotsStillOpenTheirLevels() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val opened = mutableListOf<String>()
            showTown(passed = 3, opened)
            val reached = BuildingLevels.all[3].id
            onNodeWithTag(GAME_LEVEL_CARD_TAG + reached).performScrollTo()
            assertNear(reached)
            onNodeWithTag(GAME_LEVEL_CARD_TAG + reached).performClick()
            onNodeWithTag(GAME_LEVEL_CARD_TAG + BuildingLevels.all[1].id).performScrollTo().performClick()
            // A locked lot opens nothing.
            onNodeWithTag(GAME_LEVEL_CARD_TAG + BuildingLevels.all[5].id).performScrollTo().performClick()
            assertEquals(listOf(reached, BuildingLevels.all[1].id), opened)
        }

    @Test
    fun aWalkGoesAtAnEvenPacePastEveryPointBetween() {
        val points = listOf(Offset(0f, 0f), Offset(10f, 0f), Offset(10f, 30f))
        assertEquals(Offset(0f, 0f), walkPoint(points, 0f))
        assertEquals(Offset(10f, 0f), walkPoint(points, 0.25f))
        assertEquals(Offset(10f, 15f), walkPoint(points, 0.625f))
        assertEquals(Offset(10f, 30f), walkPoint(points, 1f))
        assertEquals(Offset(5f, 5f), walkPoint(listOf(Offset(5f, 5f)), 0.5f))
    }

    @Test
    fun tappingAPlotWalksTheEngineerThereAndOnlyThenOpensIt() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val opened = mutableListOf<String>()
            val left = mutableListOf<TownWalker>()
            val (first, second, third) = BuildingLevels.all
            // The clock moves only as the test says, from the first frame.
            mainClock.autoAdvance = false
            showTown(passed = 2, opened, animated = true, walker = TownWalker(third.id, third.id), onWalker = {
                left +=
                    it
            })
            mainClock.advanceTimeBy(FRAME)
            assertNear(third.id)
            onNodeWithTag(GAME_LEVEL_CARD_TAG + first.id).performClick()
            mainClock.advanceTimeBy(FRAME * 10)
            assertEquals(emptyList(), opened, "still walking")
            // A tap on the way does nothing more.
            onNodeWithTag(GAME_LEVEL_CARD_TAG + second.id).performClick()
            mainClock.advanceTimeBy(WALK)
            assertEquals(listOf(first.id), opened)
            assertEquals(TownWalker(first.id, third.id), left.last())
            assertNear(first.id)
        }

    @Test
    fun afterALevelIsPassedTheEngineerWalksOnToThePlotItOpened() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val left = mutableListOf<TownWalker>()
            val (_, second, third) = BuildingLevels.all
            // Left at the second, when it was the one reached; now the third is open.
            mainClock.autoAdvance = false
            showTown(
                passed = 2,
                mutableListOf(),
                animated = true,
                walker =
                    TownWalker(
                        second.id,
                        second.id,
                    ),
                onWalker = {
                    left +=
                        it
                },
            )
            mainClock.advanceTimeBy(FRAME)
            assertNear(second.id)
            mainClock.advanceTimeBy(WALK)
            assertNear(third.id)
            assertEquals(TownWalker(third.id, third.id), left.last())
        }

    @Test
    fun withNothingPassedSinceTheEngineerStaysWhereTheyWereLeft() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val (first, _, third) = BuildingLevels.all
            // The clock moves only as the test says, from the first frame.
            mainClock.autoAdvance = false
            showTown(passed = 2, mutableListOf(), animated = true, walker = TownWalker(first.id, third.id))
            mainClock.advanceTimeBy(WALK)
            assertNear(first.id)
        }

    @Test
    fun withLessMotionTheEngineerDoesNotWalkAndThePlotOpensAtOnce() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val opened = mutableListOf<String>()
            val (first, second, third) = BuildingLevels.all
            mainClock.autoAdvance = false
            showTown(
                passed = 2,
                opened,
                animated = true,
                walker = TownWalker(second.id, second.id),
                reducedMotion = true,
            )
            mainClock.advanceTimeBy(FRAME)
            assertNear(third.id)
            onNodeWithTag(GAME_LEVEL_CARD_TAG + first.id).performClick()
            mainClock.advanceTimeBy(FRAME)
            assertEquals(listOf(first.id), opened)
        }

    @Test
    fun theRealHomeAndTheFreeSiteStandDownTheSideStreetAndOpenAfterTheWalkTheFreeSiteOnlyOnceOpen() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val opened = mutableListOf<String>()
            mainClock.autoAdvance = false
            showTown(passed = 0, opened, animated = true, places = true, freeSiteXp = 30)
            mainClock.advanceTimeBy(FRAME)
            // Along a street that runs to the right, the side street goes down from the crossroads: the home,
            // then the free site, beyond the main road's plots and not along it.
            val home = boundsInMap(GAME_MAP_PLACE_TAG + "own-home")
            val free = boundsInMap(GAME_MAP_PLACE_TAG + "free-site")
            val first = boundsInMap(GAME_LEVEL_CARD_TAG + BuildingLevels.all.first().id)
            val corner = boundsInMap(GAME_MAP_CROSSROADS_TAG)
            assertTrue(first.bottom < home.top && home.bottom < free.top, "$home $free $first")
            assertTrue(corner.bottom < home.top && home.left < first.left, "$corner $home $first")
            // Down the street, to have the free site in view: the scroll runs with the clock.
            mainClock.autoAdvance = true
            onNodeWithTag(GAME_MAP_PLACE_TAG + "free-site").performScrollTo()
            mainClock.autoAdvance = false
            // Locked, the free site says how much experience opens it, and opens nothing.
            val saying =
                onAllNodes(
                    hasText("Needs 30 XP · you have 0") and
                        hasAnyAncestor(hasTestTag(GAME_TOWN_FREE_SITE_CAPTION_TAG)),
                    useUnmergedTree = true,
                ).fetchSemanticsNodes()
            assertTrue(saying.isNotEmpty(), "the locked free site's sign says how much experience opens it")
            onNodeWithTag(GAME_MAP_PLACE_TAG + "free-site").performClick()
            mainClock.advanceTimeBy(WALK)
            assertEquals(emptyList(), opened)
            // The home: a walk there first, then the professional mode.
            onNodeWithTag(GAME_MAP_PLACE_TAG + "own-home").performClick()
            mainClock.advanceTimeBy(FRAME * 10)
            assertEquals(emptyList(), opened, "still walking")
            mainClock.advanceTimeBy(WALK)
            assertEquals(listOf("own-home"), opened)
        }

    @Test
    fun theHopAndTheWalkMoveOnlyThemselvesAndTheTownIsNotDrawnAgain() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val opened = mutableListOf<String>()
            mainClock.autoAdvance = false
            showTown(passed = 2, opened, animated = true)
            mainClock.advanceTimeBy(FRAME * 4)
            val before = townDrawn
            // A second of the plot reached hopping.
            mainClock.advanceTimeBy(1_000)
            assertTrue(townDrawn - before <= 1, "drawn ${townDrawn - before} times while the plot hopped")
            // And a walk to another plot.
            onNodeWithTag(GAME_LEVEL_CARD_TAG + BuildingLevels.all.first().id).performClick()
            mainClock.advanceTimeBy(WALK)
            assertEquals(listOf(BuildingLevels.all.first().id), opened)
            assertTrue(townDrawn - before <= 3, "drawn ${townDrawn - before} times while the engineer walked")
        }

    @Test
    fun afterTheTutorialTheEngineerWalksFromHomeToTheFirstLevelAndItOpens() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val opened = mutableListOf<String>()
            var arrived = 0
            val first = BuildingLevels.all.first()
            mainClock.autoAdvance = false
            showTown(
                passed = 0,
                opened,
                animated = true,
                walker = TownWalker(TownPlace.OWN_HOME.id, reached = null),
                places = true,
                freeSiteXp = 30,
                opensOnArrival = first.id,
                onArrived = { arrived++ },
            )
            mainClock.advanceTimeBy(FRAME * 2)
            // Taken up at once, so going back to the town does not open it again; the walk is on.
            assertEquals(1, arrived)
            assertEquals(emptyList(), opened, "still walking")
            mainClock.advanceTimeBy(WALK)
            assertEquals(listOf(first.id), opened)
            assertNear(first.id)
        }

    @Test
    fun nextLevelWalksFromThePassedPlotToTheNextAndOpensItAtOnceWithLessMotion() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val opened = mutableListOf<String>()
            val (first, second) = BuildingLevels.all
            mainClock.autoAdvance = false
            showTown(
                passed = 1,
                opened,
                animated = true,
                walker = TownWalker(first.id, first.id),
                reducedMotion = true,
                opensOnArrival = second.id,
            )
            mainClock.advanceTimeBy(FRAME * 2)
            assertEquals(listOf(second.id), opened)
        }

    @Test
    fun aLevelNotOpenIsNotOpenedOnArrival() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val opened = mutableListOf<String>()
            showTown(passed = 0, opened, opensOnArrival = BuildingLevels.all[3].id)
            assertEquals(emptyList(), opened)
        }

    @Test
    fun everyUseHasASignOfItsOwn() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    val colors = gameColors()
                    Row {
                        RoomUse.entries.forEach { use ->
                            Canvas(Modifier.size(40.dp).testTag("sign-${use.name}")) {
                                drawUseSign(
                                    use,
                                    Offset(size.width / 2, size.height / 2),
                                    size.minDimension * 0.45f,
                                    colors,
                                )
                            }
                        }
                    }
                }
            }
            val pictures =
                RoomUse.entries.map { use ->
                    val image = onNodeWithTag("sign-${use.name}").captureToImage().toPixelMap()
                    (0 until image.width).flatMap { x -> (0 until image.height).map { y -> image[x, y] } }
                }
            assertEquals(RoomUse.entries.size, pictures.toSet().size, "two uses share a sign")
        }

    @Test
    fun thePlotJustPassedBuildsUpOnceAndThenTheEngineerWalksOn() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val (_, second, third) = BuildingLevels.all
            mainClock.autoAdvance = false
            showTown(passed = 2, mutableListOf(), animated = true, walker = TownWalker(second.id, second.id))
            mainClock.advanceTimeBy(FRAME * 2)
            // The finished building rises over its site, and the engineer waits by it.
            onNodeWithTag(GAME_MAP_BUILDING_UP_TAG + second.id, useUnmergedTree = true).assertExists()
            mainClock.advanceTimeBy(BUILD_UP / 2)
            assertNear(second.id)
            mainClock.advanceTimeBy(BUILD_UP)
            onNodeWithTag(GAME_MAP_BUILDING_UP_TAG + second.id, useUnmergedTree = true).assertDoesNotExist()
            mainClock.advanceTimeBy(WALK)
            assertNear(third.id)
        }

    @Test
    fun withLessMotionNothingBuildsUp() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val (_, second) = BuildingLevels.all
            mainClock.autoAdvance = false
            showTown(
                passed = 2,
                mutableListOf(),
                animated = true,
                walker = TownWalker(second.id, second.id),
                reducedMotion = true,
            )
            mainClock.advanceTimeBy(FRAME * 2)
            onNodeWithTag(GAME_MAP_BUILDING_UP_TAG + second.id, useUnmergedTree = true).assertDoesNotExist()
        }

    @Test
    fun aFreshTownOpensAtTheCrossroadsWithTheFirstLevelInViewAndTheHomeDownTheSideStreet() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showTown(passed = 0, mutableListOf(), places = true, freeSiteXp = 30, chapters = true)
            val window = onNodeWithTag(GAME_MAP_TAG).fetchSemanticsNode().boundsInRoot
            for (tag in listOf(GAME_MAP_CROSSROADS_TAG, GAME_LEVEL_CARD_TAG + BuildingLevels.all.first().id)) {
                val bounds = onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
                // Whole: a place scrolled out of view has no width left on the screen.
                assertTrue(
                    bounds.width >= SIGN_SHOWN && bounds.left >= window.left && bounds.right <= window.right,
                    "$tag: $bounds in $window",
                )
            }
            // The signpost says where each road goes.
            onNodeWithText("Your neighbourhood", useUnmergedTree = true).assertExists()
            // The home is down the side street, beyond the bottom of the window but for its top.
            val home = onNodeWithTag(GAME_MAP_PLACE_TAG + "own-home").fetchSemanticsNode().boundsInRoot
            assertTrue(home.height > 0f && home.height < PLOT_SHOWN, "$home in $window")
        }

    @Test
    fun anOpenFreeSiteOpensAndOnlyPassedPlotsSayTheirLesson() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val opened = mutableListOf<String>()
            showTown(passed = 2, opened, places = true)
            onNodeWithTag(GAME_MAP_PLACE_TAG + "free-site").performScrollTo().performClick()
            assertEquals(listOf("free-site"), opened)
            val (first, second, third) = BuildingLevels.all
            onNodeWithTag(GAME_MAP_LESSON_TAG + first.id, useUnmergedTree = true).assertExists()
            onNodeWithTag(GAME_MAP_LESSON_TAG + second.id, useUnmergedTree = true).assertExists()
            onNodeWithTag(GAME_MAP_LESSON_TAG + third.id, useUnmergedTree = true).assertDoesNotExist()
        }

    @Test
    fun theArrowsWalkTheEngineerOneStopPastTheChapterSignsAndEnterOpensOnlyWhatIsOpen() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val opened = mutableListOf<String>()
            val left = mutableListOf<TownWalker>()
            val first = BuildingLevels.all.first()
            showTown(
                passed = 0,
                opened,
                onWalker = { left += it },
                reducedMotion = true,
                places = true,
                freeSiteXp = 30,
                chapters = true,
            )
            assertEquals(first.id, left.last().at)
            onNodeWithText("Enter: Building 1").assertExists()
            onNodeWithTag(GAME_MAP_LOCKED_TAG).assertDoesNotExist()
            assertEquals(setOf(GAME_MAP_WALK_BACK_TAG, GAME_MAP_WALK_FORWARD_TAG), arrows())
            // Back one stop, over the chapter's sign: the crossroads, with nothing to enter and two ways on,
            // along the main road and down the side street.
            onNodeWithTag(GAME_MAP_WALK_BACK_TAG).performClick()
            assertEquals(TownWalker(CROSSROADS_ID, first.id), left.last())
            onNodeWithTag(GAME_MAP_ENTER_TAG).assertDoesNotExist()
            onNodeWithTag(GAME_MAP_LOCKED_TAG).assertDoesNotExist()
            assertEquals(setOf(GAME_MAP_WALK_FORWARD_TAG, GAME_MAP_WALK_SIDE_TAG), arrows())
            // Down the side street: the real home, which opens, and from which the street goes back or on.
            onNodeWithTag(GAME_MAP_WALK_SIDE_TAG).assertContentDescriptionEquals("Walk into your neighbourhood")
            onNodeWithTag(GAME_MAP_WALK_SIDE_TAG).performClick()
            assertEquals(TownPlace.OWN_HOME.id, left.last().at)
            assertEquals(setOf(GAME_MAP_WALK_SIDE_BACK_TAG, GAME_MAP_WALK_SIDE_TAG), arrows())
            onNodeWithText("Enter: Your real home").assertExists()
            onNodeWithTag(GAME_MAP_LOCKED_TAG).assertDoesNotExist()
            onNodeWithTag(GAME_MAP_ENTER_TAG).performClick()
            assertEquals(listOf("own-home"), opened)
            // On: the free site at the end of the street, still locked, so there is nothing to enter: a sign
            // says why.
            onNodeWithTag(GAME_MAP_WALK_SIDE_TAG).performClick()
            assertEquals(TownWalker(TownPlace.FREE_SITE.id, first.id), left.last())
            assertEquals(setOf(GAME_MAP_WALK_SIDE_BACK_TAG), arrows())
            onNodeWithTag(GAME_MAP_ENTER_TAG).assertDoesNotExist()
            onNodeWithTag(GAME_MAP_LOCKED_TAG).assertExists()
            onNode(
                hasText("Needs 30 XP · you have 0") and hasAnyAncestor(hasTestTag(GAME_MAP_LOCKED_TAG)),
                useUnmergedTree = true,
            ).assertExists()
            // Back up the street to the crossroads, and along the main road to the first level.
            onNodeWithTag(GAME_MAP_WALK_SIDE_BACK_TAG).assertContentDescriptionEquals("Walk back to the crossroads")
            onNodeWithTag(GAME_MAP_WALK_SIDE_BACK_TAG).performClick()
            onNodeWithTag(GAME_MAP_WALK_SIDE_BACK_TAG).performClick()
            assertEquals(CROSSROADS_ID, left.last().at)
            onNodeWithTag(GAME_MAP_WALK_FORWARD_TAG).performClick()
            assertEquals(first.id, left.last().at)
            assertNear(first.id)
            onNodeWithTag(GAME_MAP_ENTER_TAG).performClick()
            assertEquals(listOf("own-home", first.id), opened)
            // A plot not open yet can be walked to, but not entered: it needs more experience, and says so.
            onNodeWithTag(GAME_MAP_WALK_FORWARD_TAG).performClick()
            assertEquals(BuildingLevels.all[1].id, left.last().at)
            onNodeWithTag(GAME_MAP_ENTER_TAG).assertDoesNotExist()
            onNode(
                hasText("You need more experience to build this project") and
                    hasAnyAncestor(hasTestTag(GAME_MAP_LOCKED_TAG)),
                useUnmergedTree = true,
            ).assertExists()
            onNode(
                hasText("Needs 10 XP · you have 0") and hasAnyAncestor(hasTestTag(GAME_MAP_LOCKED_TAG)),
                useUnmergedTree = true,
            ).assertExists()
            // Enter there opens nothing.
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.Enter) }
            assertEquals(listOf("own-home", first.id), opened)
        }

    @Test
    fun aLockedPlotSaysTheExperienceItNeedsAndATapWalksThereToSayItAgain() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val opened = mutableListOf<String>()
            val left = mutableListOf<TownWalker>()
            // Two levels passed with two stars each: forty experience, and the header says so.
            showTown(passed = 2, opened, onWalker = { left += it }, reducedMotion = true)
            onNodeWithText("XP 40").assertExists()
            val xp = onNodeWithTag(GAME_MAP_XP_TAG).fetchSemanticsNode().config
            assertEquals(listOf("Experience: 40 XP"), xp.getOrNull(SemanticsProperties.ContentDescription))
            // The fourth level is locked here: its sign says what it needs against what the player has.
            val fourth = BuildingLevels.all[3]
            val words =
                onNodeWithTag(GAME_LEVEL_CARD_TAG + fourth.id)
                    .fetchSemanticsNode()
                    .config
                    .getOrNull(SemanticsProperties.ContentDescription)
                    .orEmpty()
                    .joinToString()
            assertTrue("You need more experience to build this project" in words, words)
            assertTrue("Needs 30 XP · you have 40" in words, words)
            onNode(
                hasText("Needs 30 XP · you have 40") and hasAnyAncestor(hasTestTag(GAME_LEVEL_CARD_TAG + fourth.id)),
                useUnmergedTree = true,
            ).assertExists()
            // A tap walks the engineer there, opens nothing, and the sign at the bottom says why.
            onNodeWithTag(GAME_LEVEL_CARD_TAG + fourth.id).performScrollTo().performClick()
            assertEquals(fourth.id, left.last().at)
            assertEquals(emptyList(), opened)
            onNodeWithTag(GAME_MAP_ENTER_TAG).assertDoesNotExist()
            onNodeWithTag(GAME_MAP_LOCKED_TAG).assertExists()
        }

    @Test
    fun theArrowKeysWalkAndEnterOpensWithoutAClickFirst() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val opened = mutableListOf<String>()
            val left = mutableListOf<TownWalker>()
            val (first, second, third) = BuildingLevels.all
            showTown(passed = 2, opened, onWalker = { left += it }, reducedMotion = true)
            onNodeWithTag(GAME_MAP_TAG).assertIsFocused()
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionLeft) }
            assertEquals(second.id, left.last().at)
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionLeft) }
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionRight) }
            assertEquals(second.id, left.last().at)
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.Enter) }
            assertEquals(listOf(second.id), opened)
            // Up and down point off a street that runs to the right, where there is no side street: nowhere.
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionUp) }
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionDown) }
            assertEquals(second.id, left.last().at)
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionRight) }
            assertEquals(third.id, left.last().at)
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.Spacebar) }
            assertEquals(listOf(second.id, third.id), opened)
            assertTrue(first.id !in opened)
        }

    @Test
    fun theArrowKeysTakeTheSideStreetDownFromTheCrossroadsAndBackUp() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val opened = mutableListOf<String>()
            val left = mutableListOf<TownWalker>()
            val first = BuildingLevels.all.first()
            showTown(passed = 0, opened, onWalker = { left += it }, reducedMotion = true, places = true)
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionLeft) }
            assertEquals(CROSSROADS_ID, left.last().at)
            // Left again: the main road goes no further back.
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionLeft) }
            assertEquals(CROSSROADS_ID, left.last().at)
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionDown) }
            assertEquals(TownPlace.OWN_HOME.id, left.last().at)
            // Along the side street right and left go nowhere: it runs down.
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionRight) }
            assertEquals(TownPlace.OWN_HOME.id, left.last().at)
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionDown) }
            assertEquals(TownPlace.FREE_SITE.id, left.last().at)
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.Enter) }
            assertEquals(listOf("free-site"), opened)
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionUp) }
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionUp) }
            assertEquals(CROSSROADS_ID, left.last().at)
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionRight) }
            assertEquals(first.id, left.last().at)
        }

    @Test
    fun upAClimbTheSideStreetGoesToTheRightAndItsArrowsPointThatWay() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val left = mutableListOf<TownWalker>()
            showTown(
                passed = 0,
                mutableListOf(),
                onWalker = { left += it },
                reducedMotion = true,
                places = true,
                upright = true,
            )
            val corner = boundsInMap(GAME_MAP_CROSSROADS_TAG)
            val home = boundsInMap(GAME_MAP_PLACE_TAG + "own-home")
            val free = boundsInMap(GAME_MAP_PLACE_TAG + "free-site")
            val first = boundsInMap(GAME_LEVEL_CARD_TAG + BuildingLevels.all.first().id)
            // The levels climb above the crossroads; the home and the free site stand along a street to the right.
            assertTrue(first.bottom < corner.top, "$first $corner")
            assertTrue(corner.left < home.left && home.right < free.left, "$corner $home $free")
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionDown) }
            assertEquals(CROSSROADS_ID, left.last().at)
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionRight) }
            assertEquals(TownPlace.OWN_HOME.id, left.last().at)
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionRight) }
            assertEquals(TownPlace.FREE_SITE.id, left.last().at)
            // The engineer is brought into view at the end of the street.
            val engineer = onNodeWithTag(GAME_MAP_ENGINEER_TAG).fetchSemanticsNode().boundsInRoot
            val window = onNodeWithTag(GAME_MAP_TAG).fetchSemanticsNode().boundsInRoot
            assertTrue(engineer.width > 0f && engineer.right <= window.right, "$engineer in $window")
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionLeft) }
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionLeft) }
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionUp) }
            assertEquals(BuildingLevels.all.first().id, left.last().at)
        }

    @Test
    fun aWalkFromTheHomeToALevelGoesUpTheSideStreetThroughTheCrossroadsAndAlongTheMainRoad() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val opened = mutableListOf<String>()
            val third = BuildingLevels.all[2]
            mainClock.autoAdvance = false
            showTown(
                passed = 2,
                opened,
                animated = true,
                walker = TownWalker(TownPlace.OWN_HOME.id, third.id),
                places = true,
            )
            mainClock.advanceTimeBy(FRAME * 2)
            val start = feetInMap()
            onNodeWithTag(GAME_LEVEL_CARD_TAG + third.id).performClick()
            val path = mutableListOf<Offset>()
            repeat(WALK.toInt() / (FRAME.toInt() * 4)) {
                mainClock.advanceTimeBy(FRAME * 4)
                path += feetInMap()
            }
            assertEquals(listOf(third.id), opened)
            val end = path.last()
            // Every step is on a road: up the side street, as far across as the home's spot, or along the main
            // road, as far down as the level's.
            for (at in path) {
                assertTrue(abs(at.x - start.x) < ON_THE_ROAD || abs(at.y - end.y) < ON_THE_ROAD, "$at, $start, $end")
            }
            // And the walk went up the street first: it passed the crossroads, where the two meet.
            assertTrue(path.any { abs(it.x - start.x) < ON_THE_ROAD && abs(it.y - end.y) < ON_THE_ROAD * 2 })
        }

    @Test
    fun theEngineerLeftDownTheSideStreetIsFoundThereAgain() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val left = mutableListOf<TownWalker>()
            val first = BuildingLevels.all.first()
            showTown(
                passed = 0,
                mutableListOf(),
                walker = TownWalker(TownPlace.FREE_SITE.id, first.id),
                onWalker = { left += it },
                places = true,
            )
            onNodeWithText("Enter: Free site").assertExists()
            assertEquals(TownWalker(TownPlace.FREE_SITE.id, first.id), left.last())
            val free = onNodeWithTag(GAME_MAP_PLACE_TAG + "free-site").fetchSemanticsNode().boundsInRoot
            val window = onNodeWithTag(GAME_MAP_TAG).fetchSemanticsNode().boundsInRoot
            assertTrue(free.top >= window.top && free.bottom <= window.bottom, "$free in $window")
        }

    /** Where the engineer's feet are in the whole map, in pixels: unmoved by its scrolling. */
    private fun ComposeUiTest.feetInMap(): Offset {
        val engineer = boundsInMap(GAME_MAP_ENGINEER_TAG)
        val corner = boundsInMap(GAME_MAP_CROSSROADS_TAG)
        return Offset((engineer.left + engineer.right) / 2 - corner.left, engineer.bottom - corner.top)
    }

    @Test
    fun whileTheEngineerWalksTheArrowsDoNothingAndTheMapFollowsThem() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val left = mutableListOf<TownWalker>()
            val passed = 8
            mainClock.autoAdvance = false
            showTown(passed = passed, mutableListOf(), animated = true, onWalker = { left += it })
            mainClock.advanceTimeBy(FRAME * 2)
            onNodeWithTag(GAME_MAP_WALK_FORWARD_TAG).performClick()
            mainClock.advanceTimeBy(FRAME * 4)
            // Already on the way: a second press is not a second stop.
            onNodeWithTag(GAME_MAP_WALK_FORWARD_TAG).performClick()
            mainClock.advanceTimeBy(WALK)
            assertEquals(BuildingLevels.all[passed + 1].id, left.last().at)
            repeat(4) {
                onNodeWithTag(GAME_MAP_WALK_FORWARD_TAG).performClick()
                mainClock.advanceTimeBy(WALK)
            }
            assertEquals(BuildingLevels.all[passed + 5].id, left.last().at)
            val engineer = onNodeWithTag(GAME_MAP_ENGINEER_TAG).fetchSemanticsNode().boundsInRoot
            val window = onNodeWithTag(GAME_MAP_TAG).fetchSemanticsNode().boundsInRoot
            assertTrue(engineer.left >= window.left && engineer.right <= window.right, "$engineer in $window")
        }

    @Test
    fun goToListsThePlacesAndALockedFreeSiteSaysWhatItNeeds() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            // Seventeen levels passed with two stars each: level 18 is reached, with 340 XP.
            showTown(passed = 17, mutableListOf(), places = true, training = true, freeSiteXp = 500)
            onNodeWithTag(GAME_MAP_GO_TO_TAG).performClick()
            for (words in listOf(
                "Your real home · AI Vision",
                "Next project",
                "Level 18: Building 18 · You are here",
                "Free site",
                "Needs 500 XP · you have 340",
                "Training site",
            )) {
                val onBoard =
                    onAllNodes(
                        hasText(words) and hasAnyAncestor(hasTestTag(GAME_MAP_GO_TO_MENU_TAG)),
                        useUnmergedTree = true,
                    ).fetchSemanticsNodes()
                assertEquals(1, onBoard.size, words)
            }
            // Staying puts the board away and sends nobody anywhere.
            onNodeWithText("Stay here").performClick()
            onNodeWithTag(GAME_MAP_GO_TO_MENU_TAG).assertDoesNotExist()
        }

    @Test
    fun goingHomeFromLevel18TakesUnderASecondAndOnlyShowsTheWayIn() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val opened = mutableListOf<String>()
            val left = mutableListOf<TownWalker>()
            val reached = BuildingLevels.all[17].id
            mainClock.autoAdvance = false
            showTown(passed = 17, opened, animated = true, onWalker = { left += it }, places = true)
            mainClock.advanceTimeBy(FRAME * 4)
            assertEquals(reached, left.last().at)
            val before = townDrawn
            onNodeWithTag(GAME_MAP_GO_TO_TAG).performClick()
            mainClock.advanceTimeBy(FRAME * 2)
            onNodeWithTag(GAME_MAP_GO_TO_CHOICE_TAG + TownPlace.OWN_HOME.id).performClick()
            mainClock.advanceTimeBy(FRAME * 10)
            assertEquals(reached, left.last().at, "still on the way")
            mainClock.advanceTimeBy(1_000 - FRAME * 10)
            assertEquals(TownWalker(TownPlace.OWN_HOME.id, reached), left.last())
            // There, and in view; nothing went in.
            onNodeWithText("Enter: Your real home").assertExists()
            assertEquals(emptyList(), opened)
            mainClock.advanceTimeBy(FRAME * 20)
            val engineer = onNodeWithTag(GAME_MAP_ENGINEER_TAG).fetchSemanticsNode().boundsInRoot
            val window = onNodeWithTag(GAME_MAP_TAG).fetchSemanticsNode().boundsInRoot
            assertTrue(engineer.top >= window.top && engineer.bottom <= window.bottom, "$engineer in $window")
            assertTrue(engineer.left >= window.left && engineer.right <= window.right, "$engineer in $window")
            assertTrue(townDrawn - before <= 3, "drawn ${townDrawn - before} times on the way home")
            // The way in is the player's to press.
            onNodeWithTag(GAME_MAP_ENTER_TAG).performClick()
            mainClock.advanceTimeBy(FRAME * 2)
            assertEquals(listOf("own-home"), opened)
        }

    @Test
    fun withLessMotionGoToIsAtOnceAndHGoesHomeFromTheKeyboard() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val opened = mutableListOf<String>()
            val left = mutableListOf<TownWalker>()
            val reached = BuildingLevels.all[17].id
            showTown(passed = 17, opened, onWalker = { left += it }, places = true, reducedMotion = true)
            onNodeWithTag(GAME_MAP_GO_TO_TAG).performClick()
            onNodeWithTag(GAME_MAP_GO_TO_CHOICE_TAG + TownPlace.FREE_SITE.id).performClick()
            assertEquals(TownWalker(TownPlace.FREE_SITE.id, reached), left.last())
            onNodeWithText("Enter: Free site").assertExists()
            // Back to the next project, then home with H.
            onNodeWithTag(GAME_MAP_GO_TO_TAG).performClick()
            onNodeWithTag(GAME_MAP_GO_TO_CHOICE_TAG + NEXT_PROJECT_CHOICE).performClick()
            assertEquals(reached, left.last().at)
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.H) }
            assertEquals(TownPlace.OWN_HOME.id, left.last().at)
            onNodeWithText("Enter: Your real home").assertExists()
            assertEquals(emptyList(), opened)
        }

    @Test
    fun theLongestWalkFromTheHomeToLevel18EndsWithinTheCap() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val opened = mutableListOf<String>()
            val reached = BuildingLevels.all[17].id
            mainClock.autoAdvance = false
            // Left at the home, sent to level 18: up the side street, through the crossroads and all the way along.
            showTown(
                passed = 17,
                opened,
                animated = true,
                walker = TownWalker(TownPlace.OWN_HOME.id, reached),
                places = true,
                opensOnArrival = reached,
            )
            mainClock.advanceTimeBy(FRAME * 2)
            assertEquals(emptyList(), opened, "still walking")
            mainClock.advanceTimeBy(LONGEST - FRAME * 2)
            assertEquals(listOf(reached), opened)
        }

    /**
     * The engineer stands by the plot of [id]: on the street, just before it, and between its sign and the
     * plot across the road from it.
     */
    private fun ComposeUiTest.assertNear(id: String) {
        val plot = onNodeWithTag(GAME_LEVEL_CARD_TAG + id).fetchSemanticsNode().boundsInRoot
        val engineer = onNodeWithTag(GAME_MAP_ENGINEER_TAG).fetchSemanticsNode().boundsInRoot
        val middle = (engineer.left + engineer.right) / 2
        assertTrue(middle < plot.left && middle > plot.left - 60, "$id: $engineer $plot")
        // Feet on the street, in the map.
        val road = onNodeWithTag(GAME_MAP_TAG).fetchSemanticsNode().boundsInRoot
        assertTrue(engineer.bottom > road.top && engineer.bottom < road.bottom, "$id: $engineer $road")
    }

    /** Where the node tagged [tag] stands in the whole map, scrolled into view or not, in pixels. */
    private fun ComposeUiTest.boundsInMap(tag: String): Rect {
        val node = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
        return Rect(node.positionInRoot, node.size.toSize())
    }

    /** The arrows shown at the bottom of the map, by their tags. */
    private fun ComposeUiTest.arrows(): Set<String> =
        listOf(
            GAME_MAP_WALK_BACK_TAG,
            GAME_MAP_WALK_FORWARD_TAG,
            GAME_MAP_WALK_SIDE_TAG,
            GAME_MAP_WALK_SIDE_BACK_TAG,
        ).filter { onAllNodes(hasTestTag(it)).fetchSemanticsNodes().isNotEmpty() }.toSet()

    private fun ComposeUiTest.showTown(
        passed: Int,
        opened: MutableList<String>,
        animated: Boolean = false,
        walker: TownWalker? = null,
        onWalker: (TownWalker) -> Unit = {},
        reducedMotion: Boolean = false,
        places: Boolean = false,
        training: Boolean = false,
        freeSiteXp: Int = 0,
        chapters: Boolean = false,
        opensOnArrival: String? = null,
        onArrived: () -> Unit = {},
        upright: Boolean = false,
    ) {
        // The test's window lies down: the first plots stand side by side in view, so the animated tests tap them
        // without scrolling. Upright, the map is a phone's, and its road climbs.
        setContentIn(AppLanguage.ENGLISH) {
            StructLensTheme {
                Box(if (upright) Modifier.size(400.dp, 700.dp) else Modifier.fillMaxSize()) {
                    GameMapScreen(
                        onBack = null,
                        wide = true,
                        buildings =
                            BuildingLevels.all.mapIndexed { index, level ->
                                MapBuilding(
                                    level = level,
                                    title = "Building ${level.number}",
                                    stars = if (index < passed) 2 else 0,
                                    open = index <= passed,
                                    xpNeeded = 10 * index,
                                    lesson = "Lesson ${level.number}",
                                ) { opened += level.id }
                            },
                        animated = animated,
                        walker = walker,
                        onWalker = onWalker,
                        reducedMotion = reducedMotion,
                        onOwnHome = if (places) ({ opened += "own-home" }) else null,
                        onFreeSite = if (places) ({ opened += "free-site" }) else null,
                        onTrainingSite = if (training) ({ opened += "training-site" }) else null,
                        freeSiteXpNeeded = freeSiteXp,
                        opensOnArrival = opensOnArrival,
                        onArrived = onArrived,
                        buildingChapterOf = { level ->
                            Chapter.entries
                                .firstOrNull { chapters && it.levels.first == level.number }
                                ?.let { StoryCard("Chapter ${it.name}", "Its line.") }
                        },
                    )
                }
            }
        }
    }

    private companion object {
        const val FRAME = 16L
        const val WALK = 3_000L

        /** No walk takes longer, however far it goes. */
        const val LONGEST = 2_500L
        const val BUILD_UP = 900L
        const val PLOT_SHOWN = 160f
        const val SIGN_SHOWN = 140f
        const val ON_THE_ROAD = 6f
    }
}
