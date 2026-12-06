package io.github.jerrycode777.structlens.video

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.LocalSystemTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.SystemTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.App
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.GameProgressStore
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.SlabType
import io.github.jerrycode777.structlens.core.game.StudioSolutions
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import io.github.jerrycode777.structlens.core.sound.SilentSoundPlayer
import io.github.jerrycode777.structlens.features.game.GAME_MAP_ENGINEER_TAG
import io.github.jerrycode777.structlens.features.game.GAME_MAP_ENTER_TAG
import io.github.jerrycode777.structlens.features.game.GAME_MAP_GO_TO_CHOICE_TAG
import io.github.jerrycode777.structlens.features.game.GAME_MAP_GO_TO_MENU_TAG
import io.github.jerrycode777.structlens.features.game.GAME_MAP_GO_TO_TAG
import io.github.jerrycode777.structlens.features.game.GAME_MAP_LOCKED_TAG
import io.github.jerrycode777.structlens.features.game.GAME_MAP_WALK_BACK_TAG
import io.github.jerrycode777.structlens.features.game.GAME_MAP_WALK_FORWARD_TAG
import io.github.jerrycode777.structlens.features.game.GAME_TEST_TAG
import io.github.jerrycode777.structlens.features.game.LESSON_GOT_IT_TAG
import io.github.jerrycode777.structlens.features.game.LESSON_HIDE_TAG
import io.github.jerrycode777.structlens.features.game.LESSON_PILL_TAG
import io.github.jerrycode777.structlens.features.game.NEXT_PROJECT_CHOICE
import io.github.jerrycode777.structlens.features.game.building.BUILDING_LINE_TAG
import io.github.jerrycode777.structlens.features.game.building.BUILDING_TAB_3D_TAG
import io.github.jerrycode777.structlens.features.game.building.BuildingGuide
import io.github.jerrycode777.structlens.features.game.building.BuildingGuideStep
import io.github.jerrycode777.structlens.features.game.building.BuildingTool
import io.github.jerrycode777.structlens.features.game.building.ELEVATION_STAGE_TAG
import io.github.jerrycode777.structlens.features.game.building.ElevationViewKey
import io.github.jerrycode777.structlens.features.game.building.HELP_BUTTON_TAG
import io.github.jerrycode777.structlens.features.game.building.HELP_CLOSE_TAG
import io.github.jerrycode777.structlens.features.game.building.HINT_OFFER_TAG
import io.github.jerrycode777.structlens.features.game.building.PLAN_STAGE_TAG
import io.github.jerrycode777.structlens.features.game.building.PlanViewKey
import io.github.jerrycode777.structlens.features.game.building.beamEnds
import io.github.jerrycode777.structlens.features.game.building.pointOf
import io.github.jerrycode777.structlens.features.game.cell
import io.github.jerrycode777.structlens.features.game.scene3d.GAME_VIEW_3D_TAG
import io.github.jerrycode777.structlens.features.plan.freehand.PLAN_QUESTION_TAG
import io.github.jerrycode777.structlens.features.plan.freehand.PLAN_SIZE_TAG
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.AppSettings
import io.github.jerrycode777.structlens.ui.setContentIn
import io.github.jerrycode777.structlens.video.DemoFilm.Pause
import kotlinx.coroutines.runBlocking
import kotlinx.io.files.Path
import kotlinx.io.files.SystemTemporaryDirectory
import java.awt.Color
import java.awt.Font
import java.awt.GradientPaint
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours

/**
 * Films the contest's demo video from the real app, scene by scene, as MP4 clips of 1280 by 800 at 30
 * frames a second: the app is launched as it launches, on a data folder of its own, in English, and driven
 * as a person would drive it, with a pause before each tap and the tap shown. Animations play at their own
 * speed. It runs only when STRUCTLENS_VIDEO_DIR names a folder; otherwise every test does nothing.
 * STRUCTLENS_VIDEO_SCENES (for example "4,6") films only those scenes; the scenes before them in the same run
 * are played through without being filmed.
 *
 * Scene 6 has the drawing read by the real AI, through the contest demo access, as the app does by default:
 * it makes real network calls, and nothing in it is scripted.
 */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class DemoVideoRecordTest {
    private val folder = System.getenv("STRUCTLENS_VIDEO_DIR")?.takeIf { it.isNotBlank() }?.let(::File)
    private val wanted: Set<Int> =
        System
            .getenv("STRUCTLENS_VIDEO_SCENES")
            ?.split(',')
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: (1..8).toSet()

    /** A player the app has never seen, or one with [seed] written into their progress first. */
    private fun shoot(
        scenes: IntRange,
        width: Int = DemoFilm.WIDTH,
        height: Int = DemoFilm.HEIGHT,
        seed: suspend GameProgressStore.() -> Unit = {},
        script: DemoFilm.(DesktopComposeUiTest) -> Unit,
    ) {
        val out = folder ?: return
        if (scenes.none { it in wanted }) return
        // A film runs for minutes of wall time: longer than the minute runTest allows a test body by default,
        // which runDesktopComposeUiTest does not let its caller change. Read the first time runTest runs.
        System.setProperty("kotlinx.coroutines.test.default_timeout", "2h")
        runDesktopComposeUiTest(width, height, testTimeout = 2.hours) {
            // Before anything is composed: with the clock moved by hand, endless animations keep playing.
            mainClock.autoAdvance = false
            val root = Path(SystemTemporaryDirectory, "sl-video-${Random.nextLong().toString(16)}")
            runBlocking { GameProgressStore(Path(root, GameProgressStore.FILE_NAME)).seed() }
            setContentIn(AppLanguage.ENGLISH) {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f),
                    LocalSystemTheme provides SystemTheme.Light,
                ) {
                    Box(Modifier.requiredSize(width.dp, height.dp)) {
                        App(
                            Path(root, "assessments").toString(),
                            AppSettings(AppLanguage.ENGLISH),
                            soundPlayer = SilentSoundPlayer,
                        )
                    }
                }
            }
            // Only this launch's own scenes: one wanted from another launch must not play these to their end.
            DemoFilm(this, out, wanted.filter { it in scenes }.toSet(), width, height).script(this)
        }
    }

    /** Scenes 1 and 2: the title, the opening story, the player's name and the first day beginning. */
    @Test
    fun opening() =
        shoot(1..3, seed = { markStorySeen() }) {
            scene(1) {
                waitFor(hasTestTag("game-title-play"))
                seconds(12.0)
                tap(hasTestTag("game-title-story"))
                waitFor(hasTestTag("game-story"))
                seconds(17.0)
            }
            if (!anyAfter(1)) return@shoot
            scene(2) {
                repeat(4) {
                    tap(hasTestTag("game-story-tap"))
                    seconds(2.5)
                }
                tap(hasTestTag("game-story-begin"))
                waitFor(hasTestTag("game-title-play"))
                seconds(1.0)
                tap(hasTestTag("game-title-play"))
                waitFor(hasTestTag("game-name-field"))
                beat()
                tap(hasTestTag("game-name-field"))
                type(hasTestTag("game-name-field"), "Ana")
                tap(hasText("Start"))
                // Into the town, where the senior asks about the training site.
                waitFor(hasText(TRAINING_QUESTION, substring = true), maxSeconds = 30.0)
                seconds(4.0)
            }
            if (!anyAfter(2)) return@shoot
            scene(3) {
                tap(labelled("Yes, show me"))
                waitFor(hasTestTag(PLAN_STAGE_TAG), maxSeconds = 30.0)
                seconds(1.5)
                tap(labelled("Start"))
                seconds(0.8)
                playTheTutorial(BuildingGuide.fromCore(Language.ENGLISH, ""))
                // Its last way on leads through the town, from the training site to level 1, which opens.
                seconds(1.0)
                tap(hasText("Next level") and hasClickAction())
                waitFor(hasText("Take the job"), maxSeconds = 30.0)
                seconds(2.0)
            }
        }

    /**
     * Plays the first day's tutorial as a player would, as the test helper TutorialPlay does, at a pace a
     * viewer can follow: quick taps through the repeated placements, and every test played at its own speed
     * until its result is told.
     */
    private fun DemoFilm.playTheTutorial(guide: BuildingGuide) {
        val grid = guide.level.grid
        val plan = hasTestTag(PLAN_STAGE_TAG)
        val elevation = hasTestTag(ELEVATION_STAGE_TAG)

        fun planAt(
            x: Float,
            y: Float,
        ) = node(plan).fetchSemanticsNode().config[PlanViewKey].cell(x, y)

        fun frameAt(
            x: Float,
            y: Float,
        ) = node(elevation).fetchSemanticsNode().config[ElevationViewKey].cell(x, y)
        var last: BuildingGuideStep? = null
        for (step in guide.steps) {
            // Each step waits until the senior says it: after a test, that is once the test has played.
            val said = hasText(step.line.take(SAID_CHARS), substring = true)
            if (!exists(said)) {
                waitFor(said, maxSeconds = 60.0)
                if (last is BuildingGuideStep.Test) seconds(1.5)
            }
            // Placements follow each other quickly; anything else is waited for.
            val pause = if (step is BuildingGuideStep.Place) Pause.QUICK else Pause.FULL
            when (step) {
                is BuildingGuideStep.Pick -> {
                    tap(hasContentDescription("Build with: ${toolName(step.tool)}", substring = true), Pause.QUICK)
                }

                is BuildingGuideStep.OpenFrame -> {
                    tap(hasTestTag(BUILDING_LINE_TAG + step.frame.id), pause)
                }

                is BuildingGuideStep.Place -> {
                    val part = step.part
                    if (part is BuildingPart.Beam && step.inFrame) {
                        val along = grid.along(part.line)
                        tapIn(
                            elevation,
                            frameAt((along[part.bay] + along[part.bay + 1]) / 2f, grid.heightOf(part.level).toFloat()),
                            pause,
                        )
                    } else if (step.inFrame && (part is BuildingPart.Wall || part is BuildingPart.Brace)) {
                        val (line, bay, storey) =
                            when (part) {
                                is BuildingPart.Wall -> Triple(part.line, part.bay, part.storey)
                                else -> (part as BuildingPart.Brace).let { Triple(it.line, it.bay, it.storey) }
                            }
                        val along = grid.along(line)
                        tapIn(
                            elevation,
                            frameAt(
                                (along[bay] + along[bay + 1]) / 2f,
                                grid.heightOf(storey) + grid.storeys[storey] / 2f,
                            ),
                            pause,
                        )
                    } else if (part is BuildingPart.Beam) {
                        val (from, to) = grid.beamEnds(part)
                        dragIn(plan, planAt(from.x, from.y), planAt(to.x, to.y), seconds = 0.35, pause = pause)
                    } else {
                        val at = grid.pointOf(part)
                        tapIn(plan, planAt(at.x, at.y), pause)
                    }
                }

                is BuildingGuideStep.Test -> {
                    // It plays at its own speed; the next step waits for it.
                    tap(hasTestTag(GAME_TEST_TAG))
                }

                is BuildingGuideStep.KeepBuilding -> {
                    tap(hasText("Keep building") and hasClickAction(), Pause.QUICK)
                }

                is BuildingGuideStep.Look3d -> {
                    tap(hasTestTag(BUILDING_TAB_3D_TAG))
                    seconds(2.5)
                }

                is BuildingGuideStep.Finish -> {
                    Unit
                }

                is BuildingGuideStep.Take -> {
                    error("The tutorial swaps, it does not take")
                }
            }
            last = step
        }
    }

    private fun toolName(tool: BuildingTool): String =
        when (tool) {
            is BuildingTool.Column -> if (tool.type == PartType.LIGHT_COLUMN) "Light column" else "Heavy column"
            is BuildingTool.Beam -> if (tool.type == PartType.LIGHT_BEAM) "Light beam" else "Heavy beam"
            is BuildingTool.Slab -> if (tool.type == SlabType.THIN_SLAB) "Thin slab" else "Thick slab"
            BuildingTool.Brace -> "Brace"
            BuildingTool.Wall -> "Wall"
            else -> error("Not in the tutorial: $tool")
        }

    /**
     * Scenes 4, 5 and 6, in one run of the app by a player who has seen the story and the first day: level 1
     * built, fallen, helped by the senior and passed; the town after it; and the player's real home, its
     * drawing read by the real AI.
     */
    @Test
    fun campaign() =
        shoot(4..6, seed = {
            markStorySeen()
            markTutorialDone()
            setPlayerName("Ana")
        }) {
            // Before the clip: into the town and in at level 1, where the first day ends too.
            waitFor(hasTestTag("game-title-play"))
            tap(hasTestTag("game-title-play"), pause = Pause.NONE)
            waitFor(hasTestTag(GAME_MAP_ENTER_TAG))
            tap(hasTestTag(GAME_MAP_ENTER_TAG), pause = Pause.NONE)
            waitFor(hasText("Take the job"))
            scene(4) {
                seconds(2.5)
                tap(hasText("Take the job"))
                seconds(0.5)
                buildPlainRoom()
                test()
                // The plain frame falls; the senior's hint is offered once the result is told.
                waitFor(hasTestTag(HINT_OFFER_TAG), maxSeconds = 30.0)
                seconds(1.0)
                repeat(2) {
                    tap(hasTestTag(HINT_OFFER_TAG))
                    seconds(2.5)
                }
                pick("Heavy beam")
                dragIn(hasTestTag(PLAN_STAGE_TAG), planPoint(0, 0), planPoint(0, 1))
                dragIn(hasTestTag(PLAN_STAGE_TAG), planPoint(1, 0), planPoint(1, 1), pause = Pause.QUICK)
                seconds(0.5)
                tap(hasTestTag(BUILDING_TAB_3D_TAG))
                seconds(0.5)
                test()
                waitFor(hasTestTag(LESSON_GOT_IT_TAG), maxSeconds = 40.0)
                // The lesson read, then folded away: the finished room with its client, the whole of it, turned
                // a little, before the lesson is opened again and the result card comes.
                seconds(3.0)
                tap(hasTestTag(LESSON_HIDE_TAG))
                seconds(1.0)
                tap(hasContentDescription("Show the whole building"))
                seconds(1.0)
                val view = bounds(hasTestTag(GAME_VIEW_3D_TAG))
                val from = Offset(view.width * 0.25f, view.height * 0.65f)
                dragIn(hasTestTag(GAME_VIEW_3D_TAG), from, from - Offset(view.width * 0.08f, 0f), seconds = 1.8)
                seconds(3.0)
                tap(hasTestTag(LESSON_PILL_TAG))
                seconds(1.0)
                tap(hasTestTag(LESSON_GOT_IT_TAG))
                seconds(2.5)
            }
            if (!anyAfter(4)) return@shoot
            scene(5) {
                // On to level 2 through the town: the room just passed builds up, the engineer walks on.
                tap(hasText("Next level") and hasClickAction())
                waitFor(hasText("Take the job"), maxSeconds = 30.0)
                seconds(2.0)
                tap(hasText("Take the job"))
                seconds(1.0)
                tap(hasTestTag(HELP_BUTTON_TAG))
                seconds(3.5)
                tap(hasTestTag(HELP_CLOSE_TAG))
                seconds(0.5)
                tap(hasContentDescription("Back") and hasClickAction())
                waitFor(hasTestTag(GAME_MAP_ENTER_TAG))
                // The experience earned, in the header.
                seconds(2.0)
                // On along the road to a plot that is still locked.
                while (!exists(hasTestTag(GAME_MAP_LOCKED_TAG))) {
                    walk(GAME_MAP_WALK_FORWARD_TAG, Pause.QUICK)
                }
                seconds(2.5)
                // And back to the next project in a moment, with Go to.
                goTo(hasTestTag(GAME_MAP_GO_TO_CHOICE_TAG + NEXT_PROJECT_CHOICE))
                seconds(2.0)
            }
            if (!anyAfter(5)) return@shoot
            scene(6) {
                seconds(1.0)
                // To the player's real home with Go to, and in.
                goTo(hasText("Your real home · AI Vision") and hasClickAction())
                waitFor(hasText("Enter: Your real home", substring = true))
                seconds(1.5)
                tap(hasText("Enter: Your real home", substring = true))
                seconds(2.0)
                if (exists(hasTestTag("pro-guide-skip"))) {
                    seconds(2.5)
                    tap(hasTestTag("pro-guide-skip"))
                    seconds(1.0)
                }
                drawTwoRooms()
                seconds(1.5)
                // Read by the real AI, through the contest demo access: the app's default, nothing scripted.
                tap(labelled("Have the AI read my drawing"))
                seconds(2.5)
                readByTheAi()
                seconds(3.0)
                tap(labelled("This is my plan"))
                waitFor(hasText("Your home now has the shape you drew", substring = true))
                seconds(2.5)
                tap(labelled("Continue"))
                seconds(3.5)
                tap(labelled("Findings"))
                seconds(4.0)
                tap(labelled("Report"))
                seconds(4.0)
            }
        }

    /**
     * Waits, unfilmed, while the AI reads the drawing, and answers what it asks as the owner would: what the
     * drawing shows plainly, and "I don't know" to anything it does not. Stops the scene if the reading fails
     * or comes from anywhere but the AI.
     */
    private fun DemoFilm.readByTheAi() {
        val question = hasTestTag(PLAN_QUESTION_TAG)
        val size = hasTestTag(PLAN_SIZE_TAG)
        val proposal = hasText("Proposed by the AI from your drawing", substring = true)
        val tidied = hasText("Tidied by the app from your drawing", substring = true)
        repeat(MAX_AI_STEPS) {
            cutUntil("the AI to read the drawing", AI_WAIT_SECONDS) {
                exists(question) || exists(size) || exists(proposal) || exists(tidied) || problem() != null
            }
            problem()?.let { error("The live AI reading failed, so scene 6 stops here: $it") }
            check(!exists(tidied)) { "The plan came from the app's own tidying, not from the AI: scene 6 stops here" }
            seconds(1.0)
            when {
                exists(proposal) -> {
                    note("the AI's proposal shown at %.1f s".format(clipSeconds))
                    return
                }

                exists(question) -> {
                    answer(textsIn(question))
                }

                else -> {
                    // The app's own question about sizes: the owner of a drawn house does not know them.
                    seconds(1.5)
                    tap(labelled("I don't know"))
                }
            }
            seconds(0.8)
        }
        error("The AI asked more than $MAX_AI_STEPS times; scene 6 stops here")
    }

    /** The owner's answer to one of the AI's questions about the drawing of [texts]. */
    private fun DemoFilm.answer(texts: List<String>) {
        val asked = texts.joinToString(" ")
        note("the AI asked: $asked")
        val q = asked.lowercase()
        seconds(2.0)
        val choices = listOf("Flat", "Columns and beams", "Wall")
        when {
            exists(labelled("One more")) && Regex("storey|floor").containsMatchIn(q) -> {
                tap(labelled("Confirm"))
            }

            exists(labelled("One more")) && "room" in q -> {
                repeat(2) { tap(labelled("One more"), Pause.QUICK) }
                tap(labelled("Confirm"))
            }

            exists(hasText("Yes") and hasClickAction()) -> {
                val no = Regex("second|upper|another|basement|crack|more than one|garage|balcony").containsMatchIn(q)
                tap(hasText(if (no) "No" else "Yes") and hasClickAction())
            }

            choices.any { exists(hasText(it) and hasClickAction()) } -> {
                tap(hasText(choices.first { exists(hasText(it) and hasClickAction()) }) and hasClickAction())
            }

            else -> {
                tap(labelled("I don't know"))
            }
        }
    }

    private fun DemoFilm.textsIn(matcher: SemanticsMatcher): List<String> {
        fun texts(node: SemanticsNode): List<String> =
            node.config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .map { it.text } + node.children.flatMap(::texts)
        return texts(node(matcher).fetchSemanticsNode())
    }

    /** What the board says went wrong with a reading, or null. */
    private fun DemoFilm.problem(): String? =
        PROBLEMS.firstNotNullOfOrNull { words ->
            hasText(words, substring = true).takeIf { exists(it) }?.let { words }
        }

    /**
     * A player a few levels on: the story and the first day behind them, and the first [levels] levels passed
     * with the studio's solution of each, as the engine tests it and the progress records it.
     */
    private suspend fun GameProgressStore.fewLevelsOn(levels: Int) {
        markStorySeen()
        markTutorialDone()
        setPlayerName("Ana")
        for (level in BuildingLevels.all.take(levels)) {
            val run = simulateBuilding(level, checkNotNull(StudioSolutions.of(level.id)))
            check(run.outcome == RunOutcome.STANDS) { "The studio's ${level.id} did not stand" }
            record(run)
        }
    }

    /**
     * Scene 7: the desktop app in a wide window, on the town. The app is laid out at 1680 by 1050 and shown
     * scaled in a plain window frame drawn by the film over a desktop, never by the app.
     */
    @Test
    fun desktop() =
        shoot(7..7, width = WIDE_W, height = WIDE_H, seed = { fewLevelsOn(FINISHED_LEVELS) }) {
            val scale = WINDOW_W / WIDE_W.toFloat()
            val windowH = (WIDE_H * scale).toInt()
            val left = (DemoFilm.WIDTH - WINDOW_W) / 2
            val top = (DemoFilm.HEIGHT - windowH - TITLE_BAR) / 2
            compose = { shot -> desktopFrame(shot, left, top, windowH) }
            touchTransform = { at -> Offset(left + at.x * scale, top + TITLE_BAR + at.y * scale) }
            scene(7) {
                waitFor(hasTestTag("game-title-play"))
                seconds(3.0)
                tap(hasTestTag("game-title-play"))
                waitFor(hasTestTag(GAME_MAP_ENTER_TAG))
                seconds(1.5)
                repeat(2) { walk(GAME_MAP_WALK_BACK_TAG, Pause.FULL) }
                seconds(1.5)
                // And to the real home with Go to, as on the phones.
                goTo(hasText("Your real home · AI Vision") and hasClickAction())
                seconds(4.0)
            }
        }

    /** Scene 8: the town with several buildings finished, then back to the title. */
    @Test
    fun finale() =
        shoot(8..8, seed = { fewLevelsOn(FINISHED_LEVELS) }) {
            // Before the clip: into the town, and back along the road to the buildings finished so far.
            waitFor(hasTestTag("game-title-play"))
            tap(hasTestTag("game-title-play"), Pause.NONE)
            waitFor(hasTestTag(GAME_MAP_ENTER_TAG))
            while (!exists(hasText("Enter: Two rooms", substring = true))) walk(GAME_MAP_WALK_BACK_TAG, Pause.NONE)
            scene(8) {
                seconds(2.5)
                repeat(2) { walk(GAME_MAP_WALK_BACK_TAG, Pause.FULL) }
                seconds(2.5)
                tap(hasContentDescription("Back") and hasClickAction())
                waitFor(hasTestTag("game-title-play"))
                seconds(4.5)
            }
        }

    /** The window of the desktop app, its title bar and the scene in it, over a plain desktop. */
    private fun desktopFrame(
        shot: BufferedImage,
        left: Int,
        top: Int,
        windowH: Int,
    ): BufferedImage {
        val out = BufferedImage(DemoFilm.WIDTH, DemoFilm.HEIGHT, BufferedImage.TYPE_INT_RGB)
        val g = out.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        g.paint = GradientPaint(0f, 0f, Color(0x1E, 0x2A, 0x3A), 0f, DemoFilm.HEIGHT.toFloat(), Color(0x3A, 0x4E, 0x66))
        g.fillRect(0, 0, DemoFilm.WIDTH, DemoFilm.HEIGHT)
        g.color = Color(0, 0, 0, 90)
        g.fillRoundRect(left - 6, top - 2, WINDOW_W + 12, windowH + TITLE_BAR + 14, 22, 22)
        g.color = Color(0xEC, 0xEC, 0xEC)
        g.fillRoundRect(left, top, WINDOW_W, TITLE_BAR + 12, 14, 14)
        listOf(Color(0xFF, 0x5F, 0x57), Color(0xFE, 0xBC, 0x2E), Color(0x28, 0xC8, 0x40)).forEachIndexed { i, c ->
            g.color = c
            g.fillOval(left + 12 + i * 20, top + 8, 12, 12)
        }
        g.color = Color(0x40, 0x40, 0x40)
        g.font = Font(Font.SANS_SERIF, Font.BOLD, 13)
        val title = "StructLens"
        g.drawString(title, left + (WINDOW_W - g.fontMetrics.stringWidth(title)) / 2, top + 19)
        g.drawImage(shot, left, top + TITLE_BAR, WINDOW_W, windowH, null)
        g.dispose()
        return out
    }

    /** Opens Go to in the town's header, picks [choice] on its board, and waits until the engineer stands there. */
    private fun DemoFilm.goTo(choice: SemanticsMatcher) {
        tap(hasTestTag(GAME_MAP_GO_TO_TAG))
        waitFor(hasTestTag(GAME_MAP_GO_TO_MENU_TAG))
        seconds(1.5)
        tap(choice)
        waitUntilStill()
    }

    /** Walks the engineer one stop the way [tag] points, and waits until they stand. */
    private fun DemoFilm.walk(
        tag: String,
        pause: Pause,
    ) {
        tap(hasTestTag(tag), pause)
        waitUntilStill()
    }

    private fun DemoFilm.waitUntilStill() {
        // A walk is over when the engineer has stood still for a few frames.
        seconds(0.3)
        var last = bounds(hasTestTag(GAME_MAP_ENGINEER_TAG))
        var still = 0
        until("the engineer to stop", 6.0) {
            val now = bounds(hasTestTag(GAME_MAP_ENGINEER_TAG))
            if (now == last) still++ else still = 0
            last = now
            still >= 4
        }
    }

    /** A simple house of two rooms on the drawing board: its outline, a wall between, a door and a window. */
    private fun DemoFilm.drawTwoRooms() {
        val board = hasTestTag("plan-whiteboard")
        waitFor(board)
        val size = bounds(board).size

        fun at(
            x: Float,
            y: Float,
        ) = Offset(size.width * x, size.height * y)
        tap(labelled("Rectangle"))
        dragIn(board, at(0.32f, 0.3f), at(0.68f, 0.72f), seconds = 1.0)
        tap(labelled("Straight line"))
        dragIn(board, at(0.5f, 0.3f), at(0.5f, 0.72f), seconds = 0.8)
        tap(labelled("Stamp:"))
        tapIn(board, at(0.41f, 0.72f))
        tap(labelled("Window"))
        tapIn(board, at(0.68f, 0.5f))
        tap(labelled("Pen:"))
    }

    private fun DemoFilm.pick(tool: String) = tap(hasContentDescription("Build with: $tool", substring = true))

    private fun DemoFilm.test() = tap(hasTestTag(GAME_TEST_TAG))

    /** Where node ([i], [j]) of the plan is drawn, in the plan's own pixels. */
    private fun DemoFilm.planPoint(
        i: Int,
        j: Int,
    ): Offset {
        val stage = node(hasTestTag(PLAN_STAGE_TAG)).fetchSemanticsNode()
        val grid = currentLevel.grid
        return stage.config[PlanViewKey].cell(grid.xs[i].toFloat(), grid.ys[j].toFloat())
    }

    /** Where bay ([i], [j]) of the plan is drawn, its middle, in the plan's own pixels. */
    private fun DemoFilm.bayPoint(
        i: Int,
        j: Int,
    ): Offset = (planPoint(i, j) + planPoint(i + 1, j + 1)) / 2f

    private var currentLevel = BuildingLevels.all.first()

    private companion object {
        const val FINISHED_LEVELS = 3
        const val SAID_CHARS = 32
        const val TRAINING_QUESTION = "Your first day! Want to learn the basics on the training site?"
        const val WIDE_W = 1680
        const val WIDE_H = 1050
        const val WINDOW_W = 1180
        const val TITLE_BAR = 28
        const val MAX_AI_STEPS = 8
        const val AI_WAIT_SECONDS = 240.0

        // The beginnings of what the board says when a reading fails (free_problem_* and free_unreadable).
        val PROBLEMS =
            listOf(
                "could not be read as a floor plan",
                "could not be prepared for the AI",
                "has no credit left",
                "cannot look at pictures",
                "cannot use tools",
                "provider refused the request",
                "took too long to answer",
                "answered in words instead",
                "did not pass the app's checks",
                "kept sending answers",
                "sent a reply that could not be used",
                "was cut off before it finished",
                "needs the AI, which is not set up",
            )
    }

    /** Level 1's plain room, as a player builds it: four columns, four beams dragged along the sides, the slab. */
    private fun DemoFilm.buildPlainRoom() {
        currentLevel = BuildingLevels.byId("first-beam")!!
        pick("Light column")
        for ((n, at) in listOf(0 to 0, 1 to 0, 1 to 1, 0 to 1).withIndex()) {
            tapIn(hasTestTag(PLAN_STAGE_TAG), planPoint(at.first, at.second), if (n == 0) Pause.FULL else Pause.QUICK)
        }
        pick("Light beam")
        val sides = listOf((0 to 0) to (1 to 0), (1 to 0) to (1 to 1), (1 to 1) to (0 to 1), (0 to 1) to (0 to 0))
        for ((n, side) in sides.withIndex()) {
            val (from, to) = side
            dragIn(
                hasTestTag(PLAN_STAGE_TAG),
                planPoint(from.first, from.second),
                planPoint(to.first, to.second),
                pause = if (n == 0) Pause.FULL else Pause.QUICK,
            )
        }
        pick("Thin slab")
        tapIn(hasTestTag(PLAN_STAGE_TAG), bayPoint(0, 0))
        seconds(1.0)
    }
}
