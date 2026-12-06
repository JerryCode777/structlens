package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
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
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.Chapter
import io.github.jerrycode777.structlens.core.game.StoryCard
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.game.scene3d.RoomUse
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.setContentIn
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
        runComposeUiTest {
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
        runComposeUiTest {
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
        runComposeUiTest {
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
        runComposeUiTest {
            val (first, _, third) = BuildingLevels.all
            // The clock moves only as the test says, from the first frame.
            mainClock.autoAdvance = false
            showTown(passed = 2, mutableListOf(), animated = true, walker = TownWalker(first.id, third.id))
            mainClock.advanceTimeBy(WALK)
            assertNear(first.id)
        }

    @Test
    fun withLessMotionTheEngineerDoesNotWalkAndThePlotOpensAtOnce() =
        runComposeUiTest {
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
    fun theRealHomeAndTheFreeSiteStandAtTheStartAndOpenAfterTheWalkTheFreeSiteOnlyOnceOpen() =
        runComposeUiTest {
            val opened = mutableListOf<String>()
            mainClock.autoAdvance = false
            showTown(passed = 0, opened, animated = true, places = true, freeSiteXp = 30)
            mainClock.advanceTimeBy(FRAME)
            val home = onNodeWithTag(GAME_MAP_PLACE_TAG + "own-home").fetchSemanticsNode().boundsInRoot
            val free = onNodeWithTag(GAME_MAP_PLACE_TAG + "free-site").fetchSemanticsNode().boundsInRoot
            val first =
                onNodeWithTag(
                    GAME_LEVEL_CARD_TAG + BuildingLevels.all.first().id,
                ).fetchSemanticsNode().boundsInRoot
            assertTrue(home.left < free.left && free.left < first.left, "$home $free $first")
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
        runComposeUiTest {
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
        runComposeUiTest {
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
        runComposeUiTest {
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
        runComposeUiTest {
            val opened = mutableListOf<String>()
            showTown(passed = 0, opened, opensOnArrival = BuildingLevels.all[3].id)
            assertEquals(emptyList(), opened)
        }

    @Test
    fun everyUseHasASignOfItsOwn() =
        runComposeUiTest {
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
        runComposeUiTest {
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
        runComposeUiTest {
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
    fun aFreshTownOpensAtTheStartOfTheRoadWithTheHomeTheFreeSiteAndTheFirstLevelInView() =
        runComposeUiTest {
            showTown(passed = 0, mutableListOf(), places = true, freeSiteXp = 30, chapters = true)
            val window = onNodeWithTag(GAME_MAP_TAG).fetchSemanticsNode().boundsInRoot
            for (tag in listOf(
                GAME_MAP_PLACE_TAG + "own-home",
                GAME_MAP_PLACE_TAG + "free-site",
                GAME_LEVEL_CARD_TAG + BuildingLevels.all.first().id,
            )) {
                val bounds = onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
                // Whole: a place scrolled out of view has no width left on the screen.
                assertTrue(
                    bounds.width >= PLOT_SHOWN && bounds.left >= window.left && bounds.right <= window.right,
                    "$tag: $bounds in $window",
                )
            }
        }

    @Test
    fun anOpenFreeSiteOpensAndOnlyPassedPlotsSayTheirLesson() =
        runComposeUiTest {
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
        runComposeUiTest {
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
            // Back one stop: the free site, still locked, so there is nothing to enter: a sign says why.
            onNodeWithTag(GAME_MAP_WALK_BACK_TAG).performClick()
            assertEquals(TownWalker(TownPlace.FREE_SITE.id, first.id), left.last())
            onNodeWithTag(GAME_MAP_ENTER_TAG).assertDoesNotExist()
            onNodeWithTag(GAME_MAP_LOCKED_TAG).assertExists()
            onNode(
                hasText("Needs 30 XP · you have 0") and hasAnyAncestor(hasTestTag(GAME_MAP_LOCKED_TAG)),
                useUnmergedTree = true,
            ).assertExists()
            // Back again: the real home, the start of the road, which opens.
            onNodeWithTag(GAME_MAP_WALK_BACK_TAG).performClick()
            assertEquals(TownPlace.OWN_HOME.id, left.last().at)
            onNodeWithTag(GAME_MAP_WALK_BACK_TAG).assertIsNotEnabled()
            onNodeWithText("Enter: Your real home").assertExists()
            onNodeWithTag(GAME_MAP_LOCKED_TAG).assertDoesNotExist()
            onNodeWithTag(GAME_MAP_ENTER_TAG).performClick()
            assertEquals(listOf("own-home"), opened)
            // Forward twice: past the free site and over the chapter's sign, to the first level.
            onNodeWithTag(GAME_MAP_WALK_FORWARD_TAG).performClick()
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
        runComposeUiTest {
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
        runComposeUiTest {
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
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.DirectionUp) }
            assertEquals(third.id, left.last().at)
            onNodeWithTag(GAME_MAP_TAG).performKeyInput { pressKey(Key.Spacebar) }
            assertEquals(listOf(second.id, third.id), opened)
            assertTrue(first.id !in opened)
        }

    @Test
    fun whileTheEngineerWalksTheArrowsDoNothingAndTheMapFollowsThem() =
        runComposeUiTest {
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

    private fun ComposeUiTest.showTown(
        passed: Int,
        opened: MutableList<String>,
        animated: Boolean = false,
        walker: TownWalker? = null,
        onWalker: (TownWalker) -> Unit = {},
        reducedMotion: Boolean = false,
        places: Boolean = false,
        freeSiteXp: Int = 0,
        chapters: Boolean = false,
        opensOnArrival: String? = null,
        onArrived: () -> Unit = {},
    ) {
        // The test's window lies down: the first plots stand side by side in view, so the animated tests tap them
        // without scrolling.
        setContentIn(AppLanguage.ENGLISH) {
            StructLensTheme {
                Box(Modifier.fillMaxSize()) {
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
        const val BUILD_UP = 900L
        const val PLOT_SHOWN = 160f
    }
}
