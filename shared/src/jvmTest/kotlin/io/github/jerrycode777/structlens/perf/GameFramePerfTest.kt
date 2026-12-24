package io.github.jerrycode777.structlens.perf

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.LocalSystemTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.SystemTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.Chapter
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.StoryCard
import io.github.jerrycode777.structlens.core.game.buildingLevelText
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.game.GAME_MAP_WALK_BACK_TAG
import io.github.jerrycode777.structlens.features.game.GAME_TEST_TAG
import io.github.jerrycode777.structlens.features.game.GameMapScreen
import io.github.jerrycode777.structlens.features.game.GamePlayer
import io.github.jerrycode777.structlens.features.game.GameStanding
import io.github.jerrycode777.structlens.features.game.GameStoryIntro
import io.github.jerrycode777.structlens.features.game.GameTitleScreen
import io.github.jerrycode777.structlens.features.game.MapBuilding
import io.github.jerrycode777.structlens.features.game.StoryScene
import io.github.jerrycode777.structlens.features.game.building.BUILDING_TAB_3D_TAG
import io.github.jerrycode777.structlens.features.game.building.BuildingPlanScreen
import io.github.jerrycode777.structlens.features.game.building.BuildingPlayback
import io.github.jerrycode777.structlens.features.game.clientLookOf
import io.github.jerrycode777.structlens.features.game.scene3d.GAME_VIEW_3D_TAG
import io.github.jerrycode777.structlens.features.game.scene3d.GameBuilding3D
import io.github.jerrycode777.structlens.features.game.scene3d.buildingExaggeration
import io.github.jerrycode777.structlens.features.game.townDrawn
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import java.io.File
import kotlin.test.Test

/**
 * How long a frame of the game's heaviest screens takes to make on the JVM: composition, layout and drawing,
 * in software, with the test's clock stepped one frame of 16 ms at a time. It runs only when STRUCTLENS_PERF
 * is 1; otherwise every test does nothing.
 *
 * Each screen is shown at a wide window's size and a phone's, warmed up, then timed frame by frame while it
 * animates as it does in play. A row per screen and size is printed, and appended to the file
 * STRUCTLENS_PERF_OUT names, when it names one: the median, the 95th percentile and the longest frame, and
 * how many took longer than 16.6 ms; then how many times the town was drawn and the building's 3D view composed
 * while they were timed. Software drawing on a desktop is slower than a phone's GPU, so the
 * numbers compare the screens with each other; they do not say how fast a device is.
 */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class GameFramePerfTest {
    // How many times the 3D view's slot of the building screen was composed, as townDrawn counts the town drawn.
    private var slotComposed = 0
    private val on = System.getenv("STRUCTLENS_PERF") == "1"
    private val out = System.getenv("STRUCTLENS_PERF_OUT")?.takeIf { it.isNotBlank() }?.let(::File)

    private enum class Screen(
        val width: Int,
        val height: Int,
    ) {
        WIDE(1280, 800),
        PHONE(360, 760),
    }

    private fun ComposeUiTest.showIn(
        screen: Screen,
        content: @Composable () -> Unit,
    ) = setContentIn(AppLanguage.ENGLISH) {
        CompositionLocalProvider(LocalDensity provides Density(1f), LocalSystemTheme provides SystemTheme.Light) {
            StructLensTheme {
                Box(Modifier.requiredSize(screen.width.dp, screen.height.dp)) { content() }
            }
        }
    }

    private fun measured(
        screen: Screen,
        content: @Composable () -> Unit,
        script: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(screen.width, screen.height, testTimeout = UI_TEST_TIMEOUT) {
        mainClock.autoAdvance = false
        showIn(screen, content)
        mainClock.advanceTimeBy(FRAME)
        script()
    }

    /**
     * Steps [count] frames after [warm] untimed ones, doing [before] ahead of each (with its number from the
     * start of the warm-up), and reports how long each took.
     */
    private fun ComposeUiTest.frames(
        name: String,
        screen: Screen,
        count: Int = FRAMES,
        warm: Int = WARM,
        before: ComposeUiTest.(Int) -> Unit = {},
    ) {
        repeat(warm) {
            before(it)
            mainClock.advanceTimeBy(FRAME)
        }
        val drawn = townDrawn
        val slot = slotComposed
        val times = LongArray(count)
        for (i in 0 until count) {
            before(warm + i)
            val start = System.nanoTime()
            mainClock.advanceTimeBy(FRAME)
            times[i] = System.nanoTime() - start
        }
        report(name, screen, times, townDrawn - drawn, slotComposed - slot)
    }

    private fun report(
        name: String,
        screen: Screen,
        times: LongArray,
        drawn: Int,
        slot: Int,
    ) {
        val ms = times.map { it / 1e6 }.sorted()

        fun at(q: Double) = ms[((ms.size - 1) * q).toInt()]
        val row =
            "| $name | ${screen.name.lowercase()} ${screen.width}×${screen.height} | ${ms.size} | " +
                "%.1f | %.1f | %.1f | %d | %d | %d |".format(
                    at(0.5),
                    at(0.95),
                    ms.last(),
                    ms.count { it > BUDGET },
                    drawn,
                    slot,
                )
        println("PERF$row")
        out?.let {
            it.parentFile?.mkdirs()
            it.appendText(row + "\n")
        }
    }

    private fun ComposeUiTest.has(tag: String) =
        onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    // ---- The baseline: an empty screen, what a frame costs the harness ----

    @Test
    fun baseline() {
        if (!on) return
        for (screen in Screen.entries) measured(screen, { Box(Modifier) }) { frames("empty screen (harness)", screen) }
    }

    // ---- The title ----

    @Test
    fun title() {
        if (!on) return
        for (screen in Screen.entries) {
            measured(screen, {
                GameTitleScreen(
                    standing = GameStanding(nextLevel = 4, stars = 9),
                    onPlay = {},
                    language = AppLanguage.ENGLISH,
                    onLanguageChange = {},
                    onOpenSettings = {},
                    player = GamePlayer("Ana", "Junior engineer"),
                    onReplayTutorial = {},
                    onWatchStory = {},
                )
            }) { frames("title, frame swaying", screen) }
        }
    }

    // ---- The opening story ----

    @Test
    fun story() {
        if (!on) return
        for (screen in Screen.entries) {
            for (scene in StoryScene.entries) {
                measured(screen, {
                    GameStoryIntro(onDone = {}, onSkip = {}, reducedMotion = false, startAt = scene)
                }) { frames("story, ${scene.name.lowercase()}", screen, count = STORY_FRAMES) }
            }
        }
    }

    // ---- The town ----

    @Test
    fun town() {
        if (!on) return
        for (screen in Screen.entries) {
            // Drawn still: what a frame costs when nothing on the screen changes.
            measured(screen, { town(screen, animated = false) }) { frames("town, still (nothing animates)", screen) }
            measured(screen, { town(screen) }) {
                frames("town, hop only", screen)
                // The engineer walks back a stop at a time, a new walk as soon as the last one ended.
                frames("town, engineer walking", screen) {
                    if (it % WALK_EVERY == 0 &&
                        has(GAME_MAP_WALK_BACK_TAG)
                    ) {
                        tapTag(GAME_MAP_WALK_BACK_TAG)
                    }
                }
            }
        }
    }

    @Composable
    private fun town(
        screen: Screen,
        animated: Boolean = true,
    ) = GameMapScreen(
        onBack = {},
        wide = screen == Screen.WIDE,
        buildings =
            BuildingLevels.all.mapIndexed { index, level ->
                MapBuilding(
                    level = level,
                    title = "Building ${level.number}",
                    stars = if (index < PASSED) 2 else 0,
                    open = index <= PASSED,
                    xpNeeded = 10 * index,
                    lesson = "Lesson ${level.number}",
                ) {}
            },
        animated = animated,
        onOwnHome = {},
        onFreeSite = {},
        buildingChapterOf = { level ->
            Chapter.entries
                .firstOrNull { it.levels.first == level.number }
                ?.let { StoryCard("Chapter ${it.name}", "Its line.") }
        },
    )

    private fun ComposeUiTest.tapTag(tag: String) = onNode(hasTestTag(tag)).performClick()

    // ---- A building: in plan and frame, in a test, falling, and finished in 3D ----

    private fun building(
        level: BuildingLevel,
        build: BuildingBuild,
        screen: Screen,
        script: ComposeUiTest.() -> Unit,
    ) = measured(screen, {
        BuildingPlanScreen(
            level = level,
            title = buildingLevelText(level, Language.ENGLISH).title,
            onBack = {},
            playerName = "Ana",
            initialBuild = build,
            view3d = { b, run, selected, onSelect, modifier, windStep, playing ->
                slotComposed++
                GameBuilding3D(
                    level = level,
                    build = b,
                    selectedPartId = selected,
                    onSelect = onSelect,
                    description = "The building in 3D",
                    modifier = modifier,
                    run = run,
                    exaggeration = remember(run) { buildingExaggeration(run).toFloat() },
                    windStep = windStep,
                    finished = run?.outcome == RunOutcome.STANDS && !playing,
                    client = clientLookOf(level.id),
                )
            },
        )
    }) {
        mainClock.advanceTimeBy(SETTLE)
        // The client's card comes first: the job is taken, as a player does.
        if (onAllNodes(hasText("Take the job")).fetchSemanticsNodes().isNotEmpty()) {
            onNode(hasText("Take the job")).performClick()
            mainClock.advanceTimeBy(SETTLE)
        }
        script()
    }

    /** Frames for the whole of a test's playback of [level] with [build], and [after] more ms. */
    private fun playbackFrames(
        level: BuildingLevel,
        build: BuildingBuild,
        after: Long,
    ): Int = ((simulateBuilding(level, build).steps.size * BuildingPlayback.STEP_MILLIS + after) / FRAME).toInt()

    @Test
    fun buildingPlanAndFrame() {
        if (!on) return
        val level = BuildingLevels.byId("four-storeys")!!
        val build = BuildingFixtures.frame(level)
        val outcome = simulateBuilding(level, build).outcome
        for (screen in Screen.entries) {
            building(level, build, screen) {
                frames("four storeys, plan + frame, idle", screen)
                onNode(hasTestTag(GAME_TEST_TAG)).performClick()
                frames(
                    "four storeys, plan + frame, test playback ($outcome) + fall",
                    screen,
                    count = playbackFrames(level, build, FALL_MILLIS),
                    warm = 0,
                )
            }
        }
    }

    @Test
    fun building3dTest() {
        if (!on) return
        val level = BuildingLevels.byId("four-storeys")!!
        val build = BuildingFixtures.frame(level)
        val outcome = simulateBuilding(level, build).outcome
        for (screen in Screen.entries) {
            building(level, build, screen) {
                if (!has(BUILDING_TAB_3D_TAG)) return@building
                tapTag(BUILDING_TAB_3D_TAG)
                mainClock.advanceTimeBy(SETTLE)
                onNode(hasTestTag(GAME_TEST_TAG)).performClick()
                frames(
                    "four storeys, 3D, test playback ($outcome) + fall",
                    screen,
                    count = playbackFrames(level, build, FALL_MILLIS),
                    warm = 0,
                )
            }
        }
        val tower = BuildingLevels.byId("narrow-tower")!!
        val frame = BuildingFixtures.frame(tower)
        for (screen in Screen.entries) {
            building(tower, frame, screen) {
                if (!has(BUILDING_TAB_3D_TAG)) return@building
                tapTag(BUILDING_TAB_3D_TAG)
                mainClock.advanceTimeBy(SETTLE)
                onNode(hasTestTag(GAME_TEST_TAG)).performClick()
                frames(
                    "narrow tower, 3D, test playback with wind",
                    screen,
                    count = playbackFrames(tower, frame, 0),
                    warm = 0,
                )
            }
        }
    }

    @Test
    fun finished3dRotating() {
        if (!on) return
        val shop = BuildingLevels.byId("corner-shop")!!
        val build = shopThatStands(shop)
        for (screen in Screen.entries) {
            building(shop, build, screen) {
                if (!has(BUILDING_TAB_3D_TAG)) return@building
                tapTag(BUILDING_TAB_3D_TAG)
                mainClock.advanceTimeBy(SETTLE)
                onNode(hasTestTag(GAME_TEST_TAG)).performClick()
                // The playback, then the finished building rising floor by floor and the camera easing in.
                mainClock.advanceTimeBy(playbackFrames(shop, build, REVEAL_MILLIS) * FRAME)
                frames("corner shop, 3D finished, still", screen)
                val view = onNode(hasTestTag(GAME_VIEW_3D_TAG), useUnmergedTree = true)
                view.performTouchInput { down(center) }
                frames("corner shop, 3D finished, dragged round", screen) {
                    view.performTouchInput { moveBy(Offset(DRAG, 0f)) }
                }
                view.performTouchInput { up() }
            }
        }
    }

    /** The corner shop with heavy parts on its middle line and walls at the back and at both ends: it stands. */
    private fun shopThatStands(shop: BuildingLevel): BuildingBuild {
        val middle = setOf("c-B-1-0", "c-B-2-0", "c-B-1-1", "c-B-2-1", "b-B-0-1", "b-B-0-2")
        val frame = BuildingFixtures.frame(shop)
        val heavier =
            frame.parts.map {
                when {
                    it.id !in middle -> it
                    it is BuildingPart.Column -> it.copy(type = PartType.HEAVY_COLUMN)
                    it is BuildingPart.Beam -> it.copy(type = PartType.HEAVY_BEAM)
                    else -> it
                }
            }
        val walls =
            listOf(
                FrameLine(Axis.X, 1) to 0,
                FrameLine(Axis.X, 1) to 1,
                FrameLine(Axis.Y, 0) to 0,
                FrameLine(Axis.Y, 2) to 0,
            ).flatMap { (line, bay) -> (0..1).map { BuildingFixtures.wall(line, bay, it) } }
        return BuildingBuild(heavier + walls)
    }

    private companion object {
        const val FRAME = 16L
        const val BUDGET = 16.6
        const val FRAMES = 300
        const val WARM = 60
        const val STORY_FRAMES = 180
        const val PASSED = 12
        const val WALK_EVERY = 45
        const val SETTLE = 1_500L
        const val FALL_MILLIS = 7_000L
        const val REVEAL_MILLIS = 9_000L
        const val DRAG = 6f
    }
}
