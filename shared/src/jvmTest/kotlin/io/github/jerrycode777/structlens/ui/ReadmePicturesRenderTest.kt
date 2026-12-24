package io.github.jerrycode777.structlens.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.LocalSystemTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.SystemTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.App
import io.github.jerrycode777.structlens.core.agent.ScriptedVisionAgent
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.FreeSiteSpec
import io.github.jerrycode777.structlens.core.game.FreeSiteUse
import io.github.jerrycode777.structlens.core.game.GameProgressStore
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.RunPhase
import io.github.jerrycode777.structlens.core.game.buildingLevelText
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import io.github.jerrycode777.structlens.core.sound.SilentSoundPlayer
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.game.GAME_TEST_TAG
import io.github.jerrycode777.structlens.features.game.GameStoryIntro
import io.github.jerrycode777.structlens.features.game.StoryScene
import io.github.jerrycode777.structlens.features.game.building.BUILDING_TAB_3D_TAG
import io.github.jerrycode777.structlens.features.game.building.BuildingPlanScreen
import io.github.jerrycode777.structlens.features.game.building.BuildingPlayback
import io.github.jerrycode777.structlens.features.game.building.HINT_OFFER_TAG
import io.github.jerrycode777.structlens.features.game.clientLookOf
import io.github.jerrycode777.structlens.features.game.free.FreeBuildingScreen
import io.github.jerrycode777.structlens.features.game.scene3d.FinishedLook
import io.github.jerrycode777.structlens.features.game.scene3d.FreeSiteLooks
import io.github.jerrycode777.structlens.features.game.scene3d.GameBuilding3D
import io.github.jerrycode777.structlens.features.game.scene3d.buildingExaggeration
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.AppSettings
import kotlinx.coroutines.runBlocking
import kotlinx.io.files.Path
import kotlinx.io.files.SystemTemporaryDirectory
import java.io.File
import javax.imageio.ImageIO
import kotlin.random.Random
import kotlin.test.Test

/**
 * Writes the pictures of the README (docs/images), under the same names, in English, by day: the game's
 * title, its town, a building in plan, frame and 3D, a test, a fall and the senior's hints, a pass with
 * its lesson and its finished room, the free site, a picture of the opening story, and professional mode
 * on a built-in example. It runs only when STRUCTLENS_RENDER_DIR names a folder; otherwise every test does nothing.
 *
 * The pictures come out as full-colour PNG files; they are reduced to 256 colours before they are
 * committed. Every AI answer in them is the scripted, synthetic one of the test harness.
 */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class ReadmePicturesRenderTest {
    private val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File)

    private val shop = BuildingLevels.byId("corner-shop")!!

    private fun ComposeUiTest.snap(name: String) {
        val out = checkNotNull(folder).also { it.mkdirs() }
        ImageIO.write(onNode(hasTestTag(SHOT)).captureToImage().toAwtImage(), "png", File(out, "$name.png"))
    }

    /** Taps the first control that says [text], scrolling it into view first; false when there is none. */
    private fun ComposeUiTest.tap(text: String): Boolean {
        val m = (hasText(text, substring = true) or hasContentDescription(text, substring = true)) and hasClickAction()
        val found =
            runCatching {
                waitUntil("a control saying $text", WAIT_MILLIS) {
                    if (onAllNodes(m).fetchSemanticsNodes().isEmpty()) {
                        onAllNodes(hasScrollToNodeAction()).fetchSemanticsNodes().indices.forEach { i ->
                            runCatching { onAllNodes(hasScrollToNodeAction())[i].performScrollToNode(m) }
                        }
                    }
                    onAllNodes(m).fetchSemanticsNodes().isNotEmpty()
                }
            }.isSuccess
        if (found) {
            onAllNodes(m).onFirst().performClick()
            waitForIdle()
        }
        return found
    }

    private fun ComposeUiTest.settle(millis: Long = 1800) {
        waitForIdle()
        Thread.sleep(millis)
        waitForIdle()
    }

    private fun ComposeUiTest.showIn(
        width: Int,
        height: Int,
        content: @Composable () -> Unit,
    ) = setContentIn(AppLanguage.ENGLISH) {
        CompositionLocalProvider(LocalDensity provides Density(1f), LocalSystemTheme provides SystemTheme.Light) {
            StructLensTheme {
                Box(Modifier.requiredSize(width.dp, height.dp).testTag(SHOT)) { content() }
            }
        }
    }

    // ---- The game, a whole building ----

    private fun building(
        level: BuildingLevel,
        build: BuildingBuild,
        width: Int = WIDE,
        height: Int = LOW,
        look: FinishedLook? = null,
        script: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width, height, testTimeout = UI_TEST_TIMEOUT) {
        val words = buildingLevelText(level, Language.ENGLISH)
        showIn(width, height) {
            BuildingPlanScreen(
                level = level,
                title = words.title,
                onBack = {},
                brief = words.goal,
                // The free site, as the app shows it, teaches no lesson, gives no hint and has no next level.
                lesson = words.lesson.takeIf { level.scored },
                hint = words.hint.takeIf { level.scored },
                playerName = "Ana",
                onNext = if (level.scored) ({}) else null,
                initialBuild = build,
                onChangeSetup = if (level.scored) null else ({}),
                view3d = { b, run, selected, onSelect, modifier, windStep, playing ->
                    GameBuilding3D(
                        level = level,
                        build = b,
                        selectedPartId = selected,
                        onSelect = onSelect,
                        description = "The building in 3D",
                        modifier = modifier,
                        run = run,
                        exaggeration = buildingExaggeration(run).toFloat(),
                        windStep = windStep,
                        finished = run?.outcome == RunOutcome.STANDS && !playing,
                        // A level's client lives in its finished room; the free site is finished by its use.
                        client = if (look == null) clientLookOf(level.id) else null,
                        look = look,
                    )
                },
            )
        }
        mainClock.autoAdvance = false
        mainClock.advanceTimeBy(SETTLE_MILLIS)
        script()
    }

    private fun ComposeUiTest.takeJob() {
        mainClock.advanceTimeBy(1500)
        onNode(hasText("Take the job")).performClick()
        mainClock.advanceTimeBy(800)
    }

    private fun ComposeUiTest.open3d() {
        onNode(hasTestTag(BUILDING_TAB_3D_TAG)).performClick()
        mainClock.advanceTimeBy(800)
    }

    private fun ComposeUiTest.press() = onNode(hasTestTag(GAME_TEST_TAG)).performClick()

    /** The corner shop in plan beside one of its frames, then beside its 3D view. */
    @Test
    fun plan() {
        if (folder == null) return
        building(shop, shopThatStands()) {
            takeJob()
            snap("game-3d")
            open3d()
            mainClock.advanceTimeBy(700)
            snap("game-editor")
        }
    }

    /** The corner shop's test while the ground shakes, with its strip of phases. */
    @Test
    fun test() {
        if (folder == null) return
        val build = shopThatStands()
        val run = simulateBuilding(shop, build)
        val shaking = run.steps.indices.filter { run.steps[it].phase == RunPhase.QUAKE }
        building(shop, build) {
            takeJob()
            press()
            mainClock.advanceTimeBy((shaking[shaking.size / 2] + 1) * BuildingPlayback.STEP_MILLIS.toLong())
            snap("game-test")
        }
    }

    /** A narrow tower in the wind, in 3D, while the test plays. */
    @Test
    fun wind() {
        if (folder == null) return
        val level = BuildingLevels.byId("narrow-tower")!!
        val build = BuildingFixtures.frame(level)
        val first = simulateBuilding(level, build).steps.indexOfFirst { it.phase == RunPhase.WIND }
        building(level, build) {
            takeJob()
            open3d()
            press()
            val step = BuildingPlayback.STEP_MILLIS.toLong()
            mainClock.advanceTimeBy(first * step + step * 3 / 2)
            snap("game-wind")
        }
    }

    /** The corner shop's plain frame fallen: in 3D, and in its frame with the result beside it. */
    @Test
    fun fall() {
        if (folder == null) return
        val build = BuildingFixtures.frame(shop)
        val steps = simulateBuilding(shop, build).steps.size
        for ((name, threeD, after) in listOf(Triple("game-fall", true, 7_000L), Triple("game-fallen", false, 9_800L))) {
            building(shop, build) {
                takeJob()
                if (threeD) open3d()
                press()
                mainClock.advanceTimeBy(steps * BuildingPlayback.STEP_MILLIS.toLong() + after)
                snap(name)
            }
        }
    }

    /**
     * Level 1's plain frame fallen, and two of the senior's hints asked for: the idea, and where it broke,
     * with that part lit and its line marked on the plan.
     */
    @Test
    fun hints() {
        if (folder == null) return
        val level = BuildingLevels.byId("first-beam")!!
        val build = BuildingFixtures.frame(level)
        val steps = simulateBuilding(level, build).steps.size
        building(level, build) {
            takeJob()
            press()
            mainClock.advanceTimeBy(steps * BuildingPlayback.STEP_MILLIS.toLong() + 9_800L)
            repeat(2) {
                onNode(hasTestTag(HINT_OFFER_TAG)).performScrollTo().performClick()
                mainClock.advanceTimeBy(1500)
            }
            snap("game-hints")
        }
    }

    /** Level 1 passed, upright: what it taught first, then Mrs. Petronila's finished room and the result. */
    @Test
    fun pass() {
        if (folder == null) return
        val level = BuildingLevels.byId("first-beam")!!
        building(level, passingBuild(level)!!, width = LOW, height = WIDE) {
            takeJob()
            open3d()
            press()
            repeat(LESSON_WAITS) {
                if (onAllNodes(
                        hasTestTag("lesson-got-it"),
                    ).fetchSemanticsNodes().isEmpty()
                ) {
                    mainClock.advanceTimeBy(500)
                }
            }
            mainClock.advanceTimeBy(1000)
            snap("game-lesson")
            onNode(hasTestTag("lesson-got-it")).performClick()
            mainClock.advanceTimeBy(6000)
            snap("game-result")
        }
    }

    // ---- The opening story ----

    /** Its fourth picture: Mrs. Petronila with her books, and the reading room she wants over her garden. */
    @Test
    fun story() {
        if (folder == null) return
        runDesktopComposeUiTest(WIDE, LOW, testTimeout = UI_TEST_TIMEOUT) {
            mainClock.autoAdvance = false
            showIn(WIDE, LOW) {
                GameStoryIntro(onDone = {}, onSkip = {}, reducedMotion = false, startAt = StoryScene.CLIENT)
            }
            mainClock.advanceTimeBy(5000)
            snap("game-story")
        }
    }

    // ---- The free site ----

    /** Step 2 of its set-up: a library, strong wind from the side, strong shaking both ways. */
    @Test
    fun freeSetup() {
        if (folder == null) return
        runDesktopComposeUiTest(LOW, WIDE, testTimeout = UI_TEST_TIMEOUT) {
            showIn(LOW, WIDE) { FreeBuildingScreen(onBack = {}, playerName = "Ana", reducedMotion = true) }
            waitForIdle()
            onNode(hasTestTag("free-use-LIBRARY")).performScrollTo().performClick()
            waitForIdle()
            onNode(hasTestTag("free-next")).performClick()
            waitForIdle()
            onNode(hasTestTag("free-wind-slider")).performScrollTo().performTouchInput {
                click(
                    Offset(
                        width * 0.62f,
                        height / 2f,
                    ),
                )
            }
            onNode(hasTestTag("free-quake-slider")).performScrollTo().performTouchInput {
                click(
                    Offset(
                        width * 0.4f,
                        height / 2f,
                    ),
                )
            }
            settle(500)
            snap("game-free-setup")
        }
    }

    /** A two-storey library that stood, finished as a library, its front open to show the inside. */
    @Test
    fun freeFinished() {
        if (folder == null) return
        val spec =
            FreeSiteSpec(
                baysAlongX = 2,
                baysAlongY = 1,
                spanAlongX = 4,
                spanAlongY = 4,
                storeys = 2,
                use = FreeSiteUse.LIBRARY,
                shake = 0.3,
            ).normalized()
        val level = BuildingLevels.freeSite(spec)
        val heavy = BuildingFixtures.frame(level, column = PartType.HEAVY_COLUMN, beam = PartType.HEAVY_BEAM)
        val back =
            (0 until 2).flatMap { bay ->
                (0 until 2).map { BuildingFixtures.wall(FrameLine(Axis.X, 1), bay, it) }
            }
        val ends =
            listOf(FrameLine(Axis.Y, 0), FrameLine(Axis.Y, 2)).flatMap { l ->
                (0 until 2).map { BuildingFixtures.wall(l, 0, it) }
            }
        building(
            level,
            BuildingBuild(heavy.parts + back + ends),
            width = LOW,
            height = WIDE,
            look = FreeSiteLooks.LIBRARY,
        ) {
            open3d()
            press()
            mainClock.advanceTimeBy(33_000)
            snap("game-free-finished")
        }
    }

    // ---- The app: its title, its town and professional mode ----

    /** Where the player stands when the app is opened: only the tutorial behind them, or a few levels on. */
    private enum class Progress { FRESH, MID }

    private fun app(
        progress: Progress,
        width: Int = WIDE,
        height: Int = LOW,
        script: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width, height, testTimeout = UI_TEST_TIMEOUT) {
        val root = Path(SystemTemporaryDirectory, "sl-readme-${Random.nextLong().toString(16)}")
        runBlocking {
            // The tutorial and the story seen, so Play leads into the town; in the middle, three levels passed
            // with three stars each.
            val store = GameProgressStore(Path(root, GameProgressStore.FILE_NAME))
            store.markTutorialDone()
            store.markStorySeen()
            if (progress == Progress.MID) {
                store.setPlayerName("Ana")
                for (level in BuildingLevels.all.take(3)) store.record(simulateBuilding(level, passingBuild(level)!!))
            }
        }
        val question =
            ScriptedVisionAgent.planQuestion(
                "How many columns hold up the front of the house?",
                PlanQuestionKind.COUNT,
            )
        val agent =
            ScriptedVisionAgent.interviewingAboutPlan(
                rounds = listOf(listOf(question)),
                proposal = PlanFixtures.proposal,
            )
        showIn(width, height) {
            App(
                Path(root, "assessments").toString(),
                AppSettings(AppLanguage.ENGLISH),
                agentOverride = agent,
                soundPlayer = SilentSoundPlayer,
            )
        }
        waitUntil("the title", 15_000L) { onAllNodes(hasTestTag("game-title-play")).fetchSemanticsNodes().isNotEmpty() }
        settle(1500)
        if (onAllNodes(hasTestTag("game-story-skip")).fetchSemanticsNodes().isNotEmpty()) {
            onNode(hasTestTag("game-story-skip")).performClick()
            settle(1000)
        }
        script()
    }

    @Test
    fun title() {
        if (folder == null) return
        app(Progress.MID) {
            settle(1000)
            snap("game-title")
        }
    }

    /** The town halfway through the campaign, upright: the plots passed show their buildings and lessons. */
    @Test
    fun town() {
        if (folder == null) return
        app(Progress.MID, LOW, WIDE) {
            onNode(hasTestTag("game-title-play")).performClick()
            settle(3000)
            // Nine stars open every level to the tenth, where the engineer starts. Walked back to level 4,
            // and the road dragged a little up, the plots passed are in sight below them.
            repeat(6) {
                onNode(hasTestTag("game-map-walk-back")).performClick()
                settle(1500)
            }
            onNode(hasTestTag("game-map")).performTouchInput {
                swipe(Offset(width / 2f, height * 0.75f), Offset(width / 2f, height * 0.3f), durationMillis = 600)
            }
            settle(1500)
            snap("game-map")
        }
    }

    /** The town on a fresh start, upright: the start of the road, with the real home and the free site. */
    @Test
    fun townStart() {
        if (folder == null) return
        app(Progress.FRESH, LOW, WIDE) {
            onNode(hasTestTag("game-title-play")).performClick()
            settle(3000)
            snap("game-town-start")
        }
    }

    private fun ComposeUiTest.draw(vararg points: Pair<Float, Float>) {
        onNode(hasTestTag("plan-whiteboard")).performTouchInput {
            fun at(q: Pair<Float, Float>) = Offset(width * q.first, height * q.second)
            down(at(points.first()))
            for (i in 1 until points.size) {
                val from = at(points[i - 1])
                val to = at(points[i])
                for (s in 1..8) {
                    advanceEventTime(16)
                    moveTo(from + (to - from) * (s / 8f))
                }
            }
            up()
        }
        waitForIdle()
    }

    private fun ComposeUiTest.touch(
        x: Float,
        y: Float,
    ) {
        onNode(hasTestTag("plan-whiteboard")).performTouchInput { click(Offset(width * x, height * y)) }
        waitForIdle()
    }

    /**
     * Into professional mode, as the player goes: Play into the town, and in at their real home. Its guide,
     * on the first visit, is pictured and then skipped.
     */
    private fun ComposeUiTest.enterPro() {
        onNode(hasTestTag("game-title-play")).performClick()
        settle(1000)
        onNode(hasTestTag("game-map-place-own-home")).performScrollTo().performClick()
        settle(2000)
        if (onAllNodes(hasTestTag("pro-guide-skip")).fetchSemanticsNodes().isNotEmpty()) {
            snap("pro-guide")
            onNode(hasTestTag("pro-guide-skip")).performClick()
            settle()
        }
    }

    /** The board, a plan drawn on it, and the scripted assistant's question about it. */
    @Test
    fun drawing() {
        if (folder == null) return
        app(Progress.MID) {
            enterPro()
            snap("start")
            tap("Rectangle")
            draw(0.3f to 0.35f, 0.7f to 0.62f)
            tap("Straight line")
            draw(0.5f to 0.35f, 0.5f to 0.62f)
            tap("Stamp:")
            touch(0.4f, 0.62f)
            tap("Window")
            touch(0.7f, 0.48f)
            tap("Stairs")
            touch(0.6f, 0.45f)
            tap("Pen:")
            settle()
            snap("board")
            tap("Have the AI read my drawing")
            settle(2500)
            snap("ai-question")
        }
    }

    /** A built-in example, synthetic and labelled so: its summary, model, findings and report. */
    @Test
    fun example() {
        if (folder == null) return
        app(Progress.MID) {
            enterPro()
            tap("My assessments")
            settle()
            tap("Two-storey family home")
            settle(2500)
            snap("summary")
            tap("Your model")
            settle(4000)
            snap("model")
            if (!tap("Back to the summary")) tap("Summary")
            tap("Findings")
            settle()
            snap("findings")
            if (!tap("Back to the summary")) tap("Summary")
            tap("Report")
            settle()
            snap("report")
        }
    }

    // ---- Builds that stand, as the level tests prove them ----

    /** A build of [level] that stands with three stars, for the first levels; null for the others. */
    private fun passingBuild(level: BuildingLevel): BuildingBuild? {
        val plain = BuildingFixtures.frame(level)
        return when (level.id) {
            "first-beam" -> plain.heavier { it.id == "b-A-0-1" || it.id == "b-B-0-1" }
            "two-storeys" -> plain.heavier { it is BuildingPart.Column && it.id.endsWith("-0") }
            "two-rooms" -> BuildingFixtures.twoRoomsThatStand(level)
            else -> null
        }
    }

    /** The corner shop with heavy parts on its middle line and walls at the back and at both ends. */
    private fun shopThatStands(): BuildingBuild {
        val middle = setOf("c-B-1-0", "c-B-2-0", "c-B-1-1", "c-B-2-1", "b-B-0-1", "b-B-0-2")
        val frame = BuildingFixtures.frame(shop).heavier { it.id in middle }
        val walls =
            listOf(
                FrameLine(Axis.X, 1) to 0,
                FrameLine(Axis.X, 1) to 1,
                FrameLine(Axis.Y, 0) to 0,
                FrameLine(Axis.Y, 2) to 0,
            ).flatMap { (line, bay) -> (0..1).map { BuildingFixtures.wall(line, bay, it) } }
        return BuildingBuild(frame.parts + walls)
    }

    /** This build with the columns and beams [pick] chooses made heavy. */
    private fun BuildingBuild.heavier(pick: (BuildingPart) -> Boolean): BuildingBuild =
        BuildingBuild(
            parts.map {
                when {
                    !pick(it) -> it
                    it is BuildingPart.Column -> it.copy(type = PartType.HEAVY_COLUMN)
                    it is BuildingPart.Beam -> it.copy(type = PartType.HEAVY_BEAM)
                    else -> it
                }
            },
        )

    private companion object {
        const val SHOT = "readme-shot"
        const val WIDE = 1280
        const val LOW = 800
        const val SETTLE_MILLIS = 600L
        const val WAIT_MILLIS = 6_000L
        const val LESSON_WAITS = 40
    }
}
