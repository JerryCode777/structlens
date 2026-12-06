package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.Chapter
import io.github.jerrycode777.structlens.core.game.GameLevels
import io.github.jerrycode777.structlens.core.game.GameStory
import io.github.jerrycode777.structlens.core.game.StoryCard
import io.github.jerrycode777.structlens.core.game.buildingLevelText
import io.github.jerrycode777.structlens.core.game.requiredXp
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The two screens around the game's stage: its title, which is where the app starts, and its map. */
@OptIn(ExperimentalTestApi::class)
class GameFrontTest {
    private val pressed = mutableListOf<String>()
    private val opened = mutableListOf<String>()

    private fun standing(
        next: Int = 1,
        stars: Int = 0,
        toFreeSite: Int = 3,
    ) = GameStanding(nextLevel = next, stars = stars, levels = GameLevels.all.size, starsToFreeSite = toFreeSite)

    private fun ComposeUiTest.showTitle(
        standing: GameStanding,
        width: Int = 400,
        height: Int = 760,
        shownIn: AppLanguage = AppLanguage.ENGLISH,
        tutorial: Boolean = false,
        player: GamePlayer? = null,
    ) {
        setContentIn(shownIn) {
            StructLensTheme {
                Box(Modifier.requiredSize(width.dp, height.dp)) {
                    GameTitleScreen(
                        standing = standing,
                        onPlay = { pressed += "play" },
                        onLevels = { pressed += "levels" },
                        onFreeSite = { pressed += "free" },
                        onProfessional = { pressed += "pro" },
                        language = shownIn,
                        onLanguageChange = { pressed += "language-${it.name}" },
                        onOpenSettings = { pressed += "settings" },
                        onReplayTutorial = if (tutorial) ({ pressed += "tutorial" }) else null,
                        player = player,
                        onChangeName = { pressed += "name" },
                        animated = false,
                    )
                }
            }
        }
    }

    private fun ComposeUiTest.showMap(
        open: Int,
        stars: Map<Int, Int> = emptyMap(),
        width: Int = 400,
        height: Int = 760,
        shownIn: AppLanguage = AppLanguage.ENGLISH,
    ) {
        setContentIn(shownIn) {
            StructLensTheme {
                Box(Modifier.requiredSize(width.dp, height.dp)) {
                    GameMapScreen(
                        buildings =
                            BuildingLevels.all.map { level ->
                                MapBuilding(
                                    level = level,
                                    title = buildingLevelText(level, shownIn.content).title,
                                    stars = stars[level.number] ?: 0,
                                    open = level.number <= open,
                                    xpNeeded = requiredXp(level),
                                ) { opened += level.id }
                            },
                        onBack = { pressed += "back" },
                        wide = width >= 800,
                        animated = false,
                    )
                }
            }
        }
    }

    private fun ComposeUiTest.shown(text: String) =
        onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.words(tag: String): String =
        onNodeWithTag(tag)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.ContentDescription)
            .orEmpty()
            .joinToString(" ")

    private fun ComposeUiTest.press(tag: String) {
        onNodeWithTag(tag).performScrollTo().performClick()
    }

    @Test
    fun theTitleHasOneBigPlayThreeModesAndSaysItIsAGame() =
        runComposeUiTest {
            showTitle(standing())

            assertTrue(shown("Build it, test it"))
            assertTrue(shown("Next: level 1"))
            assertTrue(shown("A game with simplified physics. It says nothing about a real building."))
            onNodeWithTag(GAME_TITLE_PLAY_TAG).assertIsDisplayed().assertHasClickAction()
            press(GAME_TITLE_PLAY_TAG)
            press(GAME_MODE_LEVELS_TAG)
            press(GAME_MODE_PRO_TAG)
            assertEquals(listOf("play", "levels", "pro"), pressed)
            assertTrue("${GameLevels.all.size} sites, one after another" in words(GAME_MODE_LEVELS_TAG))

            // The professional mode says honestly what it is: a tool with an AI and a checklist, no test, no stars.
            val pro = words(GAME_MODE_PRO_TAG)
            assertTrue("Professional mode" in pro && "Prepare a review of your real home" in pro, pro)
            assertTrue("an AI reads the plan" in pro && "what an engineer should look at" in pro, pro)
            assertTrue("No stars and no test here." in pro, pro)

            // The language and the settings are reachable from the start.
            onNode(hasText("ES") and hasClickAction()).performClick()
            onNode(hasContentDescription("Settings")).performClick()
            assertEquals(listOf("language-SPANISH", "settings"), pressed.drop(3))
            // No tutorial to replay until there is one.
            assertFalse(shown("Replay the tutorial"))
        }

    @Test
    fun oneStarMoreIsSaidInTheSingular() =
        runComposeUiTest {
            showTitle(standing(toFreeSite = 1))
            assertTrue("Opens with 1 more star" in words(GAME_MODE_FREE_TAG), words(GAME_MODE_FREE_TAG))
            assertFalse("1 more stars" in words(GAME_MODE_FREE_TAG))
        }

    @Test
    fun oneStarMoreIsSaidInTheSingularInSpanishToo() =
        runComposeUiTest {
            showTitle(standing(toFreeSite = 1), shownIn = AppLanguage.SPANISH)
            assertTrue("Se abre con 1 estrella más" in words(GAME_MODE_FREE_TAG), words(GAME_MODE_FREE_TAG))
        }

    @Test
    fun theFreeSiteWaitsForAFewStarsAndThenOpens() =
        runComposeUiTest {
            showTitle(standing(toFreeSite = 2))

            assertTrue("Opens with 2 more stars" in words(GAME_MODE_FREE_TAG), words(GAME_MODE_FREE_TAG))
            assertEquals(0, onAllNodes(hasTestTag(GAME_MODE_FREE_TAG) and hasClickAction()).fetchSemanticsNodes().size)
            press(GAME_MODE_FREE_TAG)
            assertTrue(pressed.isEmpty(), "A locked mode does nothing")
        }

    @Test
    fun anOpenFreeSiteIsEnteredAndATutorialCanBeReplayedWhereThereIsOne() =
        runComposeUiTest {
            showTitle(standing(next = 5, stars = 9, toFreeSite = 0), tutorial = true)

            assertTrue(shown("Level 5 · 9 stars"))
            assertTrue("Choose a building and a test, then build" in words(GAME_MODE_FREE_TAG))
            press(GAME_MODE_FREE_TAG)
            onNode(hasText("Replay the tutorial") and hasClickAction()).performScrollTo().performClick()
            assertEquals(listOf("free", "tutorial"), pressed)
        }

    @Test
    fun theTitleSpeaksSpanishAndFitsAWindowThatLiesDown() =
        runComposeUiTest {
            showTitle(standing(next = 2, stars = 1), width = 1000, height = 700, shownIn = AppLanguage.SPANISH)

            assertTrue(shown("Constrúyelo"))
            assertTrue(shown("Nivel 2 · 1 estrella"))
            assertFalse(shown("1 estrellas"))
            assertTrue("Modo profesional" in words(GAME_MODE_PRO_TAG))
            assertTrue("Aquí no hay estrellas ni prueba." in words(GAME_MODE_PRO_TAG))
            assertTrue(shown("Un juego con física simplificada. No dice nada sobre un edificio real."))
            onNodeWithTag(GAME_TITLE_PLAY_TAG).assertIsDisplayed()
            onNodeWithTag(GAME_MODE_PRO_TAG).assertIsDisplayed()
        }

    @Test
    fun theMapIsAPathOfPlotsWithStarsOnSignsFencedOnesAndTheOneThePlayerReached() =
        runComposeUiTest {
            val levels = BuildingLevels.all
            // One star in each of the first two levels: twenty experience, enough for the third.
            showMap(open = 3, stars = mapOf(1 to 1, 2 to 1))

            assertTrue(shown("The building sites"))
            assertTrue(shown("★ 2 / ${levels.size * 3}"))
            assertTrue(shown("XP 20"))
            assertTrue(shown("A game with simplified physics. It says nothing about a real building."))
            // It opens with the plot the player has reached in view, and that plot says so.
            onNodeWithTag(GAME_LEVEL_CARD_TAG + levels[2].id).assertIsDisplayed()
            assertTrue("You are here" in words(GAME_LEVEL_CARD_TAG + levels[2].id))
            assertFalse("You are here" in words(GAME_LEVEL_CARD_TAG + levels[0].id))
            assertTrue("1 of 3 stars" in words(GAME_LEVEL_CARD_TAG + levels[0].id))
            assertTrue(words(GAME_LEVEL_CARD_TAG + levels[1].id).startsWith("Level 2: "))

            // An open plot is entered with a tap; a fenced one says the experience it needs and opens nothing.
            onNodeWithTag(GAME_LEVEL_CARD_TAG + levels[2].id).performClick()
            assertEquals(listOf(levels[2].id), opened)
            val fenced = GAME_LEVEL_CARD_TAG + levels[3].id
            assertTrue("You need more experience to build this project" in words(fenced), words(fenced))
            assertTrue("Needs 30 XP · you have 20" in words(fenced), words(fenced))
            onNodeWithTag(fenced).performScrollTo().performClick()
            assertEquals(listOf(levels[2].id), opened)
            levels.forEach { onNodeWithTag(GAME_LEVEL_CARD_TAG + it.id).assertExists() }

            onNode(hasContentDescription("Back")).performClick()
            assertEquals(listOf("back"), pressed)
        }

    @Test
    fun theMapIsAStreetInAWindowThatLiesDownAndSpeaksSpanish() =
        runComposeUiTest {
            val levels = BuildingLevels.all
            showMap(open = 1, width = 1000, height = 700, shownIn = AppLanguage.SPANISH)

            assertTrue(shown("Las obras"))
            onNodeWithTag(GAME_LEVEL_CARD_TAG + levels[0].id).assertIsDisplayed().performClick()
            assertEquals(listOf(levels[0].id), opened)
            assertTrue("Estás aquí" in words(GAME_LEVEL_CARD_TAG + levels[0].id))
            assertTrue(
                "Necesitas más experiencia para construir este proyecto" in words(GAME_LEVEL_CARD_TAG + levels[1].id),
            )
            assertTrue("Necesitas 10 XP · tienes 0" in words(GAME_LEVEL_CARD_TAG + levels[1].id))
            assertTrue(shown("XP 0"))
            onNode(hasContentDescription("Atrás")).performClick()
            assertEquals(listOf("back"), pressed)
        }

    @Test
    fun aNewPlayerIsToldPlayLeadsToTheTrainingSite() =
        runComposeUiTest {
            showTitle(standing().copy(training = true))

            assertTrue(shown("First: your first day"))
            assertFalse(shown("Next: level 1"))
            press(GAME_TITLE_PLAY_TAG)
            assertEquals(listOf("play"), pressed)
        }

    @Test
    fun onAPhoneHeldUprightEveryModeIsInViewWithoutScrolling() =
        runComposeUiTest {
            showTitle(standing(), width = 400, height = 800, player = GamePlayer("Ana", "Junior engineer"))

            // Everything the player meets first is on the one screen, the professional mode with what it says.
            onNodeWithTag(GAME_TITLE_PLAY_TAG).assertIsDisplayed()
            onNodeWithTag(GAME_MODE_LEVELS_TAG).assertIsDisplayed()
            onNodeWithTag(GAME_MODE_FREE_TAG).assertIsDisplayed()
            onNodeWithTag(GAME_MODE_PRO_TAG).assertIsDisplayed()
            assertTrue("No stars and no test here." in words(GAME_MODE_PRO_TAG))
        }

    @Test
    fun theTitleSaysWhoThePlayerIsAndTheirNameIsChangedFromThere() =
        runComposeUiTest {
            showTitle(standing(), player = GamePlayer("Ana", "Junior engineer"))

            assertTrue(shown("Ana"))
            assertTrue(shown("Junior engineer"))
            onNodeWithTag(GAME_PLAYER_TAG).performClick()
            assertEquals(listOf("name"), pressed)
            assertTrue("Change your name" in words(GAME_PLAYER_TAG))
        }

    @Test
    fun aPlayerWithoutANameIsCalledColleague() =
        runComposeUiTest {
            showTitle(standing(), shownIn = AppLanguage.SPANISH, player = GamePlayer(null, "Junior del estudio"))

            assertTrue(shown("Colega"))
            assertTrue(shown("Junior del estudio"))
        }

    private fun ComposeUiTest.showNameCard(
        firstTime: Boolean,
        initial: String? = null,
        shownIn: AppLanguage = AppLanguage.ENGLISH,
    ) {
        setContentIn(shownIn) {
            StructLensTheme {
                Box(Modifier.requiredSize(400.dp, 760.dp)) {
                    GameNameCard(
                        initial = initial,
                        firstTime = firstTime,
                        onDone = { pressed += "done:$it" },
                        onCancel = { pressed += "cancel" },
                    )
                }
            }
        }
    }

    @Test
    fun theFirstTimeTheNameIsAskedItCanBeGivenOrSkippedAndItSaysItStaysHere() =
        runComposeUiTest {
            showNameCard(firstTime = true)

            assertTrue(shown("What's your name?"))
            assertTrue(shown("You start today at Viga & Vaivén."))
            assertTrue(shown("Kept on this device only. It is never sent anywhere, not even to the AI coach."))
            onNode(hasText("Skip") and hasClickAction()).performClick()
            // Spaces and line breaks are tidied as the game keeps names.
            onNodeWithTag(GAME_NAME_FIELD_TAG).performTextInput("  Ana   María ")
            onNode(hasText("Start") and hasClickAction()).performClick()
            assertEquals(listOf("done:null", "done:Ana María"), pressed)
        }

    @Test
    fun laterTheNameIsChangedOrLeftAsItWas() =
        runComposeUiTest {
            showNameCard(firstTime = false, initial = "Ana", shownIn = AppLanguage.SPANISH)

            assertTrue(shown("¿Cómo te llamas?"))
            onNode(hasText("Ana")).assertExists()
            onNode(hasText("Cancelar") and hasClickAction()).performClick()
            onNodeWithTag(GAME_NAME_FIELD_TAG).performTextClearance()
            onNode(hasText("Guardar") and hasClickAction()).performClick()
            // An emptied name is forgotten: the story then says "colleague".
            assertEquals(listOf("cancel", "done:null"), pressed)
        }

    @Test
    fun theMapReadsAsTheChaptersOfTheStory() =
        runComposeUiTest {
            val levels = BuildingLevels.all
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    Box(Modifier.requiredSize(400.dp, 760.dp)) {
                        GameMapScreen(
                            buildings =
                                levels.map { level ->
                                    MapBuilding(
                                        level,
                                        buildingLevelText(level, Language.ENGLISH).title,
                                        0,
                                        level.number == 1,
                                    ) {}
                                },
                            onBack = {},
                            wide = false,
                            buildingChapterOf = { level ->
                                Chapter.entries
                                    .firstOrNull { it.levels.first == level.number }
                                    ?.let { GameStory.chapterCard(it, Language.ENGLISH) }
                            },
                            animated = false,
                        )
                    }
                }
            }

            // Every chapter on the map has its card, before the plot of its first level.
            val onMap = Chapter.entries.filter { chapter -> levels.any { it.number == chapter.levels.first } }
            assertTrue(onMap.size >= 2, "$onMap")
            for (chapter in onMap) onNodeWithTag(GAME_CHAPTER_TAG + chapter.levels.first).assertExists()
            val first = onNodeWithTag(GAME_CHAPTER_TAG + 1).fetchSemanticsNode()
            assertTrue(
                "First jobs" in
                    first.config
                        .getOrNull(SemanticsProperties.ContentDescription)
                        .orEmpty()
                        .joinToString(),
            )
            // The track climbs: what comes first stands lower, so the chapter's card is below level 1.
            val plot = onNodeWithTag(GAME_LEVEL_CARD_TAG + levels.first().id).fetchSemanticsNode()
            assertTrue(first.boundsInRoot.top > plot.boundsInRoot.top, "${first.boundsInRoot} ${plot.boundsInRoot}")
        }

    @Test
    fun theCampaignOfWholeBuildingsStandsUnderItsChaptersLockedUntilReachedAndHoldingTheTitleSkipsAhead() =
        runComposeUiTest {
            var skipped = false
            var skipping by mutableStateOf(false)
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    Box(Modifier.requiredSize(400.dp, 760.dp)) {
                        GameMapScreen(
                            onBack = {},
                            wide = false,
                            buildings =
                                BuildingLevels.all.map { level ->
                                    MapBuilding(
                                        level,
                                        "Building ${level.number}",
                                        0,
                                        skipping || level.number == 1,
                                        requiredXp(level),
                                    ) {
                                        pressed += level.id
                                    }
                                },
                            buildingChapterOf = { level ->
                                Chapter.entries.firstOrNull { it.levels.first == level.number }?.let {
                                    StoryCard("Chapter ${it.name}", "Its line.")
                                }
                            },
                            onSkipAhead = {
                                skipped = true
                                skipping = true
                            },
                            animated = false,
                        )
                    }
                }
            }

            val (first, second) = BuildingLevels.all
            // Each chapter's card stands before the first level of it.
            for (chapter in Chapter.entries) {
                onNodeWithTag(GAME_CHAPTER_TAG + chapter.levels.first).performScrollTo()
                assertTrue("Chapter ${chapter.name}" in words(GAME_CHAPTER_TAG + chapter.levels.first))
            }
            // The first level is open; the second waits behind its fence for the experience of a star.
            onNodeWithTag(GAME_LEVEL_CARD_TAG + second.id).performScrollTo()
            assertTrue("Needs 10 XP · you have 0" in words(GAME_LEVEL_CARD_TAG + second.id))
            onNodeWithTag(GAME_LEVEL_CARD_TAG + second.id).performClick()
            assertEquals(emptyList(), pressed)
            onNodeWithTag(GAME_LEVEL_CARD_TAG + first.id).performScrollTo().performClick()
            assertEquals(listOf(first.id), pressed)

            // Holding the title opens every level; nothing on the map says it can.
            onNodeWithTag(GAME_MAP_TITLE_TAG).performTouchInput { longClick() }
            assertTrue(skipped)
            onNodeWithTag(GAME_LEVEL_CARD_TAG + second.id).performScrollTo().performClick()
            assertEquals(listOf(first.id, second.id), pressed)
            onNode(hasText("★ 0 / ${BuildingLevels.all.size * 3}")).assertExists()
        }
}
