package io.github.jerrycode777.structlens.features.game

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildEdit
import io.github.jerrycode777.structlens.core.game.CommissionText
import io.github.jerrycode777.structlens.core.game.EditRefusal
import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GameRun
import io.github.jerrycode777.structlens.core.game.GameStory
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartKind
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.RunPhase
import io.github.jerrycode777.structlens.core.game.checkPart
import io.github.jerrycode777.structlens.core.game.gameNotice
import io.github.jerrycode777.structlens.core.game.gapsOf
import io.github.jerrycode777.structlens.core.game.runSentence
import io.github.jerrycode777.structlens.core.game.simulate
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.building.systemPrefersReducedMotion
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.back
import io.github.jerrycode777.structlens.resources.board_clear
import io.github.jerrycode777.structlens.resources.board_fit
import io.github.jerrycode777.structlens.resources.board_redo
import io.github.jerrycode777.structlens.resources.board_undo
import io.github.jerrycode777.structlens.resources.board_zoom_in
import io.github.jerrycode777.structlens.resources.board_zoom_out
import io.github.jerrycode777.structlens.resources.game_budget
import io.github.jerrycode777.structlens.resources.game_exaggerated
import io.github.jerrycode777.structlens.resources.game_fall_note
import io.github.jerrycode777.structlens.resources.game_goal
import io.github.jerrycode777.structlens.resources.game_goal_furniture
import io.github.jerrycode777.structlens.resources.game_goal_open
import io.github.jerrycode777.structlens.resources.game_goal_people
import io.github.jerrycode777.structlens.resources.game_goal_quake
import io.github.jerrycode777.structlens.resources.game_goal_sway
import io.github.jerrycode777.structlens.resources.game_goal_wind
import io.github.jerrycode777.structlens.resources.game_hint_build
import io.github.jerrycode777.structlens.resources.game_hint_remove
import io.github.jerrycode777.structlens.resources.game_hint_title
import io.github.jerrycode777.structlens.resources.game_intro_start
import io.github.jerrycode777.structlens.resources.game_keep_building
import io.github.jerrycode777.structlens.resources.game_learned
import io.github.jerrycode777.structlens.resources.game_level_number
import io.github.jerrycode777.structlens.resources.game_levels
import io.github.jerrycode777.structlens.resources.game_next
import io.github.jerrycode777.structlens.resources.game_phase_live
import io.github.jerrycode777.structlens.resources.game_phase_shake
import io.github.jerrycode777.structlens.resources.game_phase_weight
import io.github.jerrycode777.structlens.resources.game_phase_wind
import io.github.jerrycode777.structlens.resources.game_price
import io.github.jerrycode777.structlens.resources.game_proposal_cost
import io.github.jerrycode777.structlens.resources.game_refusal_coins_short
import io.github.jerrycode777.structlens.resources.game_result_collapses
import io.github.jerrycode777.structlens.resources.game_result_stands
import io.github.jerrycode777.structlens.resources.game_result_sways
import io.github.jerrycode777.structlens.resources.game_skip
import io.github.jerrycode777.structlens.resources.game_stage_description
import io.github.jerrycode777.structlens.resources.game_stars
import io.github.jerrycode777.structlens.resources.game_suggestion
import io.github.jerrycode777.structlens.resources.game_suggestion_dismiss
import io.github.jerrycode777.structlens.resources.game_suggestion_make
import io.github.jerrycode777.structlens.resources.game_test
import io.github.jerrycode777.structlens.resources.game_tool_build
import io.github.jerrycode777.structlens.resources.game_tool_remove
import io.github.jerrycode777.structlens.resources.game_watch_again
import io.github.jerrycode777.structlens.resources.game_why
import io.github.jerrycode777.structlens.resources.game_why_close
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

internal const val GAME_TEST_TAG = "game-test"
internal const val GAME_RESULT_TAG = "game-result"
internal const val GAME_STATUS_TAG = "game-status"
internal const val GAME_BUDGET_TAG = "game-budget"
internal const val GAME_PHASES_TAG = "game-phases"
internal const val GAME_WHY_TAG = "game-why"

/** What the coach of the game adds to a result. Filled by the coach's own file; the screen only gives it room. */
typealias GameCoachSlot =
    @Composable (
        build: GameBuild,
        run: GameRun,
        onHighlight: (Set<String>) -> Unit,
        onPropose: (List<BuildEdit>) -> Unit,
    ) -> Unit

private enum class LevelPhase { INTRO, BUILD, TEST, RESULT }

/**
 * One level of the game, from its first empty site to the result of a test.
 *
 * The site fills the screen. Over it: the level and its budget, the parts to build with, undo and
 * zoom, and the one main action, "Test it", which stays off, saying why, until every floor has a
 * beam under it. A test is played as a film and then told as a result, from which the player goes
 * back to the same build, on to the next level, or to the list of levels.
 *
 * Every state of this screen carries the game's notice: it is a game, and says nothing about a
 * real building.
 *
 * @param title the name of the level, or null while it has none.
 * @param brief what the level asks, in a sentence or two, or null.
 * @param onResult called once for every test that was run, with its result, so progress can be kept.
 * @param onNext the way to the level that follows, or null when there is none or it is not open.
 * @param coach what the coach adds under a result, or null.
 * @param lesson what the level teaches, said on the result once it is won; null leaves it out.
 * @param hint the game's own hint for the level, offered after a test that did not pass; null leaves it out.
 * @param tutorial the steps a hand shows on this level, for the tutorial; null for a level played on one's own.
 * @param onSkipTutorial where the player goes who leaves the tutorial.
 * @param playerName the name the player gave, which the client says; null for "colleague".
 */
@Composable
internal fun GameLevelScreen(
    level: GameLevel,
    title: String?,
    brief: String?,
    onBack: () -> Unit,
    onResult: (GameRun) -> Unit,
    onNext: (() -> Unit)?,
    modifier: Modifier = Modifier,
    coach: GameCoachSlot? = null,
    lesson: String? = null,
    hint: String? = null,
    reducedMotion: Boolean = systemPrefersReducedMotion(),
    initialBuild: GameBuild = GameBuild(),
    tutorial: GameTutorial? = null,
    onSkipTutorial: () -> Unit = onBack,
    playerName: String? = null,
) {
    // The client of this level and their words, when the level is a commission of the story.
    val language = LocalAppLanguage.current.content
    val story = remember(level.id, language, playerName) { GameStory.commission(level.id)?.text(language, playerName) }
    ProvideTutorialTargets(active = tutorial != null) { targets ->
        LevelScreen(
            level,
            title,
            brief,
            onBack,
            onResult,
            onNext,
            modifier,
            coach,
            lesson,
            hint,
            reducedMotion,
            initialBuild,
            tutorial,
            onSkipTutorial,
            targets,
            story,
        )
    }
}

@Composable
private fun LevelScreen(
    level: GameLevel,
    title: String?,
    brief: String?,
    onBack: () -> Unit,
    onResult: (GameRun) -> Unit,
    onNext: (() -> Unit)?,
    modifier: Modifier,
    coach: GameCoachSlot?,
    lesson: String?,
    hint: String?,
    reducedMotion: Boolean,
    initialBuild: GameBuild,
    tutorial: GameTutorial?,
    onSkipTutorial: () -> Unit,
    targets: Map<TutorialTarget, androidx.compose.ui.geometry.Rect>?,
    story: CommissionText?,
) {
    var editor by remember(level.id) { mutableStateOf(GameEditorState(initialBuild)) }
    var tool by remember(level.id) { mutableStateOf<GameTool>(GameTool.Build(level.firstTool())) }
    var phase by remember(level.id) {
        // A level opens on its client, or on its brief, until the player starts; a build brought along skips that.
        val opens = (brief != null || story != null) && initialBuild.parts.isEmpty()
        mutableStateOf(if (opens) LevelPhase.INTRO else LevelPhase.BUILD)
    }
    var proposal by remember(level.id) { mutableStateOf<Proposal?>(null) }
    var refused by remember(level.id) { mutableStateOf<Pair<EditRefusal, PartKind?>?>(null) }
    var run by remember(level.id) { mutableStateOf<GameRun?>(null) }
    var playback by remember(level.id) { mutableStateOf<GamePlayback?>(null) }
    var frame by remember { mutableIntStateOf(0) }
    var testing by remember(level.id) { mutableIntStateOf(0) }
    var highlighted by remember(level.id) { mutableStateOf(emptySet<String>()) }
    // A change the coach put forward: shown on the site for the player to make or not, never made for them.
    var suggestion by remember(level.id) { mutableStateOf(emptyList<BuildEdit>()) }
    val view = remember(level.id) { StageViewState() }
    val build = editor.build
    // The tutorial moves on only when the player has done what its step asks.
    var tutorialStep by remember(level.id, tutorial) { mutableIntStateOf(0) }
    val tutorialPhase =
        when (phase) {
            LevelPhase.INTRO, LevelPhase.BUILD -> TutorialPhase.BUILDING
            LevelPhase.TEST -> TutorialPhase.TESTING
            LevelPhase.RESULT -> TutorialPhase.TOLD
        }
    if (tutorial != null) {
        val next = tutorial.advanced(tutorialStep, tutorialPhase, build, tool, run?.outcome)
        if (next != tutorialStep) tutorialStep = next
    }
    var origin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val parts = remember(level, build) { level.given + build.parts }
    val gaps = remember(level, build) { gapsOf(level, build) }

    // A press on "Test it": the test is worked out, then played as a film. It is worked out here, on
    // the main thread, between two frames: GameSimulationCostTest measures it at a few milliseconds
    // for the largest level and for a full free-build site on a desktop JVM, and fails if that grows.
    // It has not been measured on a phone or a tablet.
    LaunchedEffect(testing) {
        if (testing == 0) return@LaunchedEffect
        val tested = build
        val result = simulate(level, tested)
        val film = GamePlayback(level, level.given + tested.parts, result, calm = reducedMotion)
        run = result
        playback = film
        suggestion = emptyList()
        highlighted = emptySet()
        phase = LevelPhase.TEST
        var last = 0L
        while (!film.finished) {
            withFrameNanos { now ->
                if (last != 0L) film.advance(((now - last) / NANOS_IN_MILLI).coerceAtMost(LONGEST_FRAME_MILLIS))
                last = now
                frame++
            }
        }
        frame++
        phase = LevelPhase.RESULT
        onResult(result)
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val narrow = maxWidth < NARROW_SITE
        val resultPlace = if (narrow) Alignment.BottomCenter else Alignment.CenterEnd
        // While a result is told, the structure is shown in what the card leaves free, not under it.
        val cardRight = with(LocalDensity.current) { (RESULT_CARD + Spacing.Sm).toPx() }
        val cardBottom = with(LocalDensity.current) { (RESULT_SHEET + Spacing.Sm).toPx() }
        val hudTop = with(LocalDensity.current) { HUD_TOP.toPx() }
        val trayBottom = with(LocalDensity.current) { (if (narrow) TRAY_NARROW else TRAY_WIDE).toPx() }
        val filmBottom = with(LocalDensity.current) { FILM_BOTTOM.toPx() }
        LaunchedEffect(phase, narrow) {
            when (phase) {
                LevelPhase.RESULT -> {
                    val right = if (narrow) 0f else cardRight
                    val bottom = if (narrow) cardBottom else filmBottom
                    view.fitBeside(level, right, bottom, hudTop)
                }

                LevelPhase.TEST -> {
                    view.fitBeside(level, 0f, filmBottom, hudTop)
                }

                else -> {
                    view.fitBeside(level, 0f, trayBottom, hudTop)
                }
            }
        }
        // The site is the whole screen; everything else stands on it as signs.
        Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.boundsInRoot().topLeft }) {
            Box(Modifier.fillMaxSize()) {
                GameStage(
                    level = level,
                    parts = parts,
                    tool = tool,
                    viewState = view,
                    gaps = if (phase == LevelPhase.BUILD) gaps else emptyList(),
                    check = { checkPart(level, build, it) },
                    onAdd = { from: GridPoint, to: GridPoint ->
                        val type = (tool as? GameTool.Build)?.type
                        if (type != null) {
                            val (next, refusal) = editor.adding(level, type, from, to)
                            editor = next
                            suggestion = emptyList()
                            refused = refusal?.let { it to type.kind }
                        }
                    },
                    onRemove = { id ->
                        val (next, refusal) = editor.removing(level, id)
                        editor = next
                        suggestion = emptyList()
                        refused = refusal?.let { it to null }
                    },
                    onProposal = {
                        proposal = it
                        if (it != null) refused = null
                    },
                    description = stringResource(Res.string.game_stage_description, build.parts.size),
                    playback = playback.takeIf { phase == LevelPhase.TEST || phase == LevelPhase.RESULT },
                    frame = frame,
                    highlighted = highlighted,
                    crossed = suggestion.filterIsInstance<BuildEdit.Remove>().mapTo(HashSet()) { it.partId },
                    still = reducedMotion,
                    suggested = suggestion.filterIsInstance<BuildEdit.Add>().map { it.part },
                )
                HudTheme {
                    // One state gives way to the next: what was there fades and sinks, what comes rises in.
                    AnimatedContent(
                        targetState = phase,
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = { phaseMotion(reducedMotion) },
                        label = "phase",
                    ) { shown ->
                        Box(Modifier.fillMaxSize()) {
                            when (shown) {
                                LevelPhase.INTRO -> {
                                    // Beside the site, never over it: the level is seen while its task is read.
                                    val dock = if (narrow) Alignment.BottomCenter else Alignment.BottomStart
                                    if (story != null) {
                                        ClientDialogue(
                                            story = story,
                                            seed = level.id,
                                            onStart = { phase = LevelPhase.BUILD },
                                            modifier =
                                                Modifier
                                                    .align(dock)
                                                    .padding(
                                                        start = Spacing.Sm,
                                                        end = Spacing.Sm,
                                                        bottom = NOTICE_ROOM,
                                                    ),
                                        )
                                    } else {
                                        IntroCard(
                                            level = level,
                                            title = title,
                                            brief = brief.orEmpty(),
                                            modifier = Modifier.align(dock),
                                            onStart = { phase = LevelPhase.BUILD },
                                        )
                                    }
                                }

                                LevelPhase.BUILD -> {
                                    BuildControls(
                                        level = level,
                                        tool = tool,
                                        onTool = {
                                            tool = it
                                            refused = null
                                        },
                                        editor = editor,
                                        onEditor = {
                                            editor = it
                                            refused = null
                                        },
                                        view = view,
                                        narrow = narrow,
                                        status =
                                            when {
                                                // In the tutorial its own line speaks; this one only for what a drag does.
                                                tutorial != null && proposal == null && refused == null -> {
                                                    null
                                                }

                                                suggestion.isNotEmpty() && proposal == null && refused == null -> {
                                                    stringResource(Res.string.game_suggestion) to false
                                                }

                                                else -> {
                                                    statusOf(
                                                        tool,
                                                        proposal,
                                                        refused,
                                                        gaps.firstOrNull()?.kind?.sentence(),
                                                        left = level.budget - build.cost,
                                                    )
                                                }
                                            },
                                        canTest = gaps.isEmpty(),
                                        onTest = { testing++ },
                                        hasSuggestion = suggestion.isNotEmpty(),
                                        onMakeSuggestion = {
                                            // The player's own tap makes the change, as ordinary edits:
// each passes the rules of the level, each can be undone.
                                            var next = editor
                                            var refusal: EditRefusal? = null
                                            for (edit in suggestion) {
                                                val (after, why) =
                                                    when (edit) {
                                                        is BuildEdit.Remove -> {
                                                            next.removing(level, edit.partId)
                                                        }

                                                        is BuildEdit.Add -> {
                                                            next.adding(
                                                                level,
                                                                edit.part.type,
                                                                edit.part.a,
                                                                edit.part.b,
                                                            )
                                                        }
                                                    }
                                                next = after
                                                refusal = refusal ?: why
                                            }
                                            editor = next
                                            refused = refusal?.let { it to null }
                                            suggestion = emptyList()
                                        },
                                        onDismissSuggestion = { suggestion = emptyList() },
                                        training = tutorial != null,
                                    )
                                }

                                LevelPhase.TEST -> {
                                    playback?.let { film ->
                                        TestOverlay(level, film, frame) {
                                            film.skipToEnd()
                                            frame++
                                        }
                                    }
                                }

                                LevelPhase.RESULT -> {
                                    val result = run
                                    if (result != null) {
                                        ResultCard(
                                            level = level,
                                            build = build,
                                            run = result,
                                            fell = playback?.fall != null,
                                            story = story,
                                            training = tutorial != null,
                                            pop = !reducedMotion,
                                            lesson = lesson,
                                            hint = hint,
                                            narrow = narrow,
                                            onKeepBuilding = {
                                                suggestion = emptyList()
                                                playback = null
                                                highlighted = emptySet()
                                                phase = LevelPhase.BUILD
                                            },
                                            onWatchAgain = { testing++ },
                                            onNext = onNext,
                                            onLevels = onBack,
                                            coach = coach,
                                            onHighlight = {
                                                highlighted = it
                                                frame++
                                            },
                                            onPropose = { edits ->
                                                // Back on the site, with the change drawn over the build.
                                                suggestion = edits
                                                playback = null
                                                highlighted = emptySet()
                                                phase = LevelPhase.BUILD
                                            },
                                            modifier = Modifier.align(resultPlace),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            HudTheme { LevelHeader(level, title, build.cost, onBack, narrow, Modifier.align(Alignment.TopCenter)) }
            // The tutorial's hand waits until its first day has been read.
            if (tutorial != null && phase != LevelPhase.INTRO) {
                val step = tutorial.steps.getOrNull(tutorialStep)
                val stood = run?.outcome == RunOutcome.STANDS
                val line =
                    when {
                        step == null -> null
                        tutorialPhase == TutorialPhase.TESTING -> tutorial.watchingBefore(tutorialStep)
                        step is GuideStep.Finish && !stood -> step.again
                        else -> step.line
                    }
                val pointer =
                    when {
                        tutorialPhase == TutorialPhase.TESTING -> null
                        step is GuideStep.Finish && !stood -> GuideStep.AfterFall(step.again)
                        else -> step
                    }
                HudTheme {
                    TutorialLayer(
                        step = pointer,
                        line = line,
                        targets = targets.orEmpty(),
                        view = view,
                        origin = origin,
                        still = reducedMotion,
                        onSkip = onSkipTutorial,
                        // While a test plays its own sign stands at the top: the line goes under it.
                        top = if (tutorialPhase == TutorialPhase.TESTING) HUD_TOP + TEST_SIGN else HUD_TOP,
                    )
                }
            }
            GameNoticeLine(Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** How one state of the level gives way to the next: nothing at all when less motion was asked for. */
private fun phaseMotion(still: Boolean): ContentTransform {
    if (still) return EnterTransition.None togetherWith ExitTransition.None
    val coming = fadeIn(tween(PHASE_MILLIS)) + slideInVertically(tween(PHASE_MILLIS)) { it / PHASE_SLIDE }
    val going = fadeOut(tween(PHASE_MILLIS / 2)) + slideOutVertically(tween(PHASE_MILLIS / 2)) { it / PHASE_SLIDE }
    return coming togetherWith going
}

/** The first tool in hand: the first column the level offers, or whatever it offers first. */
internal fun GameLevel.firstTool(): PartType =
    PartType.entries.firstOrNull { it in allowed && it.kind == PartKind.COLUMN }
        ?: PartType.entries.first { it in allowed }

/**
 * The one line under the site while building: why the last thing was refused, what a drag would cost, or what to do.
 */
@Composable
private fun statusOf(
    tool: GameTool,
    proposal: Proposal?,
    refused: Pair<EditRefusal, PartKind?>?,
    gap: String?,
    left: Int,
): Pair<String, Boolean> {
    val dragging = proposal?.refusal
    return when {
        // A part that costs more than is left says how many coins it lacks.
        dragging == EditRefusal.OVER_BUDGET -> {
            stringResource(Res.string.game_refusal_coins_short, proposal.part.cost - left.coerceAtLeast(0)) to true
        }

        dragging != null -> {
            dragging.sentence(proposal.part.type.kind) to true
        }

        proposal != null -> {
            stringResource(Res.string.game_proposal_cost, proposal.part.cost) to false
        }

        refused != null -> {
            refused.first.sentence(refused.second) to true
        }

        gap != null -> {
            gap to false
        }

        tool == GameTool.Remove -> {
            stringResource(Res.string.game_hint_remove) to false
        }

        else -> {
            stringResource(Res.string.game_hint_build) to false
        }
    }
}

/**
 * What stands on the site is written dark on cream,
 * whatever the theme of the app: the signs are the same by day and at dusk.
 */
@Composable
internal fun HudTheme(content: @Composable () -> Unit) {
    StructLensTheme(darkTheme = false, content = content)
}

/** The sentence every screen of the game carries, in the language of the app: small, and always there. */
@Composable
internal fun GameNoticeLine(modifier: Modifier = Modifier) {
    val colors = gameColors()
    Text(
        text = gameNotice(LocalAppLanguage.current.content),
        style = MaterialTheme.typography.labelSmall,
        color = colors.sign,
        modifier =
            modifier
                .fillMaxWidth()
                .background(colors.ink.copy(alpha = NOTICE_ALPHA))
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Xxs),
    )
}

/** The level on a sign at the left, with the way back; the budget as coins spent on a sign at the right. */
@Composable
private fun LevelHeader(
    level: GameLevel,
    title: String?,
    cost: Int,
    onBack: () -> Unit,
    narrow: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val over = cost > level.budget
    val budget = stringResource(Res.string.game_budget, cost, level.budget)
    val back = stringResource(Res.string.back)
    Row(
        verticalAlignment = Alignment.Top,
        // The level at one end and the budget at the other, and the name of the level gets what room is left.
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth().padding(Spacing.Sm),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            modifier = Modifier.weight(1f, fill = false).signboard().padding(end = Spacing.Md),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(Dimens.TouchTarget)
                        .clickable(role = Role.Button, onClickLabel = back, onClick = onBack)
                        .semantics { contentDescription = back },
            ) {
                Canvas(Modifier.size(18.dp)) {
                    val line = size.minDimension * BACK_LINE
                    val mid = Offset(size.width * BACK_TIP, size.height / 2)
                    drawLine(
                        colors.signText,
                        Offset(size.width * BACK_END, size.height * BACK_TIP),
                        mid,
                        line,
                        StrokeCap.Round,
                    )
                    drawLine(
                        colors.signText,
                        Offset(size.width * BACK_END, size.height * (1 - BACK_TIP)),
                        mid,
                        line,
                        StrokeCap.Round,
                    )
                }
            }
            Column(Modifier.padding(vertical = Spacing.Xxs)) {
                // A site outside the numbered levels (training, a free site) has no number to show.
                if (level.number > 0) {
                    Text(
                        text = stringResource(Res.string.game_level_number, level.number),
                        style = GameType.label(),
                        color = colors.signTextSoft,
                    )
                }
                if (title != null) {
                    // On a phone the name takes two lines at a smaller size rather than being cut.
                    Text(
                        title,
                        style = if (narrow) GameType.number() else GameType.title(),
                        color = colors.signText,
                        maxLines = if (narrow) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                GoalStrip(level)
            }
        }
        // The budget as coins spent, with a bar that fills, and the same in words for whoever does not see it.
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
            modifier =
                Modifier
                    .testTag(GAME_BUDGET_TAG)
                    .tutorialTarget(TutorialTarget.Coins)
                    .semantics(mergeDescendants = true) { contentDescription = budget }
                    .signboard()
                    .padding(horizontal = Spacing.Md, vertical = Spacing.Xs),
        ) {
            // The coins spent count up and down to their new number rather than jumping to it.
            val shown by animateIntAsState(cost, tween(COIN_TICK_MILLIS))
            PriceTag(
                text = "$shown / ${level.budget}",
                color = if (over) colors.refused else colors.signText,
                style = GameType.number(),
                coin = 18.dp,
            )
            val spent = (cost.toFloat() / level.budget.coerceAtLeast(1)).coerceIn(0f, 1f)
            Box(
                Modifier
                    .width(BUDGET_BAR)
                    .height(8.dp)
                    .clip(RoundShape)
                    .background(colors.signTextSoft.copy(alpha = BAR_BACK)),
            ) {
                Box(Modifier.fillMaxWidth(spent).height(8.dp).background(if (over) colors.refused else colors.coin))
            }
        }
    }
}

@Composable
private fun IntroCard(
    level: GameLevel,
    title: String?,
    brief: String,
    modifier: Modifier,
    onStart: () -> Unit,
) {
    val colors = gameColors()
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier =
            modifier
                .padding(start = Spacing.Sm, end = Spacing.Sm, bottom = NOTICE_ROOM)
                .widthIn(max = 420.dp)
                .signboard()
                .padding(Spacing.Lg),
    ) {
        if (level.number > 0) {
            Text(
                stringResource(Res.string.game_level_number, level.number),
                style = GameType.label(),
                color = colors.signTextSoft,
            )
        }
        if (title != null) Text(title, style = GameType.title(), color = colors.signText)
        Text(brief, style = GameType.body(), color = colors.signText)
        GameButton(stringResource(Res.string.game_intro_start), onStart, Modifier.fillMaxWidth(), GameButtonKind.ACTION)
    }
}

@Composable
private fun BuildControls(
    level: GameLevel,
    tool: GameTool,
    onTool: (GameTool) -> Unit,
    editor: GameEditorState,
    onEditor: (GameEditorState) -> Unit,
    view: StageViewState,
    narrow: Boolean,
    status: Pair<String, Boolean>?,
    canTest: Boolean,
    onTest: () -> Unit,
    hasSuggestion: Boolean,
    onMakeSuggestion: () -> Unit,
    onDismissSuggestion: () -> Unit,
    training: Boolean,
) {
    val colors = gameColors()
    Box(Modifier.fillMaxSize().padding(start = Spacing.Sm, end = Spacing.Sm, top = HUD_TOP, bottom = NOTICE_ROOM)) {
        // Undo and the view of the site, small, out of the way of the hand that builds.
        // In the tutorial the line of the step stands there instead.
        if (!training) {
            HistoryGroup(
                level,
                editor,
                onEditor,
                view,
                Modifier.align(if (narrow) Alignment.TopCenter else Alignment.TopEnd),
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
        ) {
            if (status != null) {
                Text(
                    text = status.first,
                    style = GameType.body(),
                    color = if (status.second) colors.refused else colors.signText,
                    modifier =
                        Modifier
                            .testTag(GAME_STATUS_TAG)
                            .signboard()
                            .padding(horizontal = Spacing.Md, vertical = Spacing.Xs),
                )
            }
            if (hasSuggestion) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    GameButton(stringResource(Res.string.game_suggestion_make), onMakeSuggestion)
                    GameButton(stringResource(Res.string.game_suggestion_dismiss), onDismissSuggestion)
                }
            }
            // The tray of parts, and beside it the one big thing to press.
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                Box(Modifier.weight(1f)) {
                    ToolRow(level, tool, onTool, roomy = !narrow, left = level.budget - editor.build.cost)
                }
                TestButton(
                    stringResource(Res.string.game_test),
                    canTest,
                    onTest,
                    big = !narrow,
                    modifier = Modifier.tutorialTarget(TutorialTarget.Test),
                )
            }
        }
    }
}

/** The one big round button of a level: test what was built. */
@Composable
internal fun TestButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    big: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val sunk by animateDpAsState(if (pressed && enabled) TEST_DEPTH else 0.dp)
    val side = if (big) TEST_BIG else TEST_SMALL
    val off = if (enabled) 1f else TEST_OFF
    Box(modifier.padding(top = TEST_DEPTH).size(side).background(colors.actionSide.copy(alpha = off), RoundShape)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier =
                Modifier
                    .offset(y = sunk - TEST_DEPTH)
                    .size(side)
                    .clip(RoundShape)
                    .background(if (enabled) colors.action else lerp(colors.action, colors.sign, TEST_FADED))
                    .border(TEST_EDGE, colors.ink.copy(alpha = off), RoundShape)
                    .testTag(GAME_TEST_TAG)
                    .clickable(
                        interaction,
                        indication = null,
                        enabled = enabled,
                        role = Role.Button,
                        onClick = onClick,
                    ),
        ) {
            Canvas(Modifier.size(side * PLAY_SIZE)) {
                // A triangle that points on: go.
                val path = Path()
                path.moveTo(size.width * PLAY_LEFT, 0f)
                path.lineTo(size.width, size.height / 2)
                path.lineTo(size.width * PLAY_LEFT, size.height)
                path.close()
                drawPath(path, colors.actionText.copy(alpha = off))
            }
            Text(text, style = GameType.label(), color = colors.actionText.copy(alpha = off), maxLines = 1)
        }
    }
}

/**
 * The tray of parts the level offers, each a piece with its name and its price tag, and the tool that takes parts
 * away.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolRow(
    level: GameLevel,
    tool: GameTool,
    onTool: (GameTool) -> Unit,
    roomy: Boolean,
    left: Int,
) {
    val colors = gameColors()
    val types = PartType.entries.filter { it in level.allowed }
    val pieces: @Composable (Dp) -> Unit = { width ->
        for (type in types) {
            val name = type.label()
            val price = stringResource(Res.string.game_price, type.costPerUnit)
            ToolButton(
                name = name,
                price = type.costPerUnit.toString(),
                // Not even one cell of it fits what is left: its price says so in red.
                dear = type.costPerUnit > left,
                description = stringResource(Res.string.game_tool_build, name) + ". " + price,
                selected = tool == GameTool.Build(type),
                width = width,
                roomy = roomy,
                onClick = { onTool(GameTool.Build(type)) },
                target = TutorialTarget.Tray(type),
            ) { partSign(type, colors) }
        }
        val remove = stringResource(Res.string.game_tool_remove)
        ToolButton(remove, null, remove, tool == GameTool.Remove, width, roomy, { onTool(GameTool.Remove) }) {
            val inset = size.minDimension * SIGN_INSET
            val line = size.minDimension * SIGN_LINE
            val far = Offset(size.width - inset, size.height - inset)
            drawLine(colors.refused, Offset(inset, inset), far, line, StrokeCap.Round)
            drawLine(colors.refused, Offset(far.x, inset), Offset(inset, far.y), line, StrokeCap.Round)
        }
    }
    if (roomy) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
            modifier =
                Modifier
                    .signboard()
                    .horizontalScroll(
                        rememberScrollState(),
                    ).selectableGroup()
                    .padding(Spacing.Xs),
        ) { pieces(ROOMY_TOOL) }
    } else {
        // On a phone every piece is on the tray at once: in one row while they fit, in two when they do not.
        BoxWithConstraints(Modifier.fillMaxWidth().signboard().padding(Spacing.Xs)) {
            val count = types.size + 1
            val perRow = if (maxWidth / count >= LEAST_TOOL) count else (count + 1) / 2
            // A hair narrower than its share, so that rounding never pushes the last piece of a row to the next.
            val width = (maxWidth - Spacing.Xxs * (perRow - 1)) / perRow - 1.dp
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
                verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
                maxItemsInEachRow = perRow,
                modifier = Modifier.selectableGroup(),
            ) { pieces(width) }
        }
    }
}

@Composable
internal fun ToolButton(
    name: String,
    price: String?,
    description: String,
    selected: Boolean,
    width: Dp,
    roomy: Boolean,
    onClick: () -> Unit,
    target: TutorialTarget? = null,
    dear: Boolean = false,
    sign: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit,
) {
    val colors = gameColors()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Xxs, Alignment.CenterVertically),
        modifier =
            Modifier
                .width(width)
                .heightIn(min = if (roomy) ROOMY_TOOL else TOOL)
                .clip(ButtonShape)
                // The piece in hand lies on a lit plate with a thick edge; the others lie flat on the tray.
                .background(if (selected) colors.button else Color.Transparent)
                .border(if (selected) 2.5.dp else 0.dp, if (selected) colors.accent else Color.Transparent, ButtonShape)
                .then(if (target != null) Modifier.tutorialTarget(target) else Modifier)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .semantics { contentDescription = description }
                .padding(vertical = Spacing.Xs, horizontal = Spacing.Xxs),
    ) {
        Canvas(Modifier.size(if (roomy) 34.dp else 26.dp)) { sign() }
        Text(
            text = name,
            style = GameType.label(),
            color = colors.signText,
            maxLines = 2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (price != null) PriceTag(price, coin = 11.dp, color = if (dear) colors.refused else colors.signText)
    }
}

/** A small picture of a part of [type], in its own material, for its place on the tray. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.partSign(
    type: PartType,
    colors: GameColors,
) {
    val side = size.minDimension
    val inset = side * SIGN_INSET
    when (type.kind) {
        PartKind.COLUMN -> {
            drawBar(type, Offset(side / 2, side - inset / 2), Offset(side / 2, inset / 2), side, colors.part, colors)
        }

        PartKind.BEAM -> {
            drawBar(type, Offset(inset / 2, side / 2), Offset(side - inset / 2, side / 2), side, colors.part, colors)
        }

        PartKind.BRACE -> {
            drawBar(
                type,
                Offset(inset, side - inset),
                Offset(side - inset, inset),
                side * SIGN_BRACE,
                colors.part,
                colors,
            )
        }

        PartKind.WALL -> {
            drawPanel(
                Path(),
                listOf(
                    Offset(inset, side - inset),
                    Offset(side - inset, side - inset),
                    Offset(side - inset, inset),
                    Offset(inset, inset),
                ),
                side * SIGN_WALL,
                colors.part,
                colors,
            )
        }
    }
}

/** Undo, redo, the zoom of the site, fit, and clear: the same group, in the same order, as on the drawing board. */
@Composable
private fun HistoryGroup(
    level: GameLevel,
    editor: GameEditorState,
    onEditor: (GameEditorState) -> Unit,
    view: StageViewState,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier = modifier.signboard().padding(horizontal = Spacing.Xs, vertical = Spacing.Xxs),
    ) {
        GameIconButton(
            stringResource(Res.string.board_undo),
            GameIcon.UNDO,
            { onEditor(editor.undone()) },
            editor.canUndo,
        )
        GameIconButton(
            stringResource(Res.string.board_redo),
            GameIcon.REDO,
            { onEditor(editor.redone()) },
            editor.canRedo,
        )
        GameIconButton(stringResource(Res.string.board_zoom_out), GameIcon.ZOOM_OUT, { view.zoom(1 / ZOOM_STEP) })
        Text("${view.zoomPercent}%", style = GameType.label(), color = colors.signTextSoft)
        GameIconButton(stringResource(Res.string.board_zoom_in), GameIcon.ZOOM_IN, { view.zoom(ZOOM_STEP) })
        GameIconButton(stringResource(Res.string.board_fit), GameIcon.FIT, { view.fit(level) })
        GameIconButton(
            stringResource(Res.string.board_clear),
            GameIcon.CLEAR,
            { onEditor(editor.cleared()) },
            editor.build.parts.isNotEmpty(),
        )
    }
}

/**
 * While the film runs: what is being tested now, how much larger than solved the movement is drawn, and the way to its
 * end.
 */
@Composable
private fun TestOverlay(
    level: GameLevel,
    film: GamePlayback,
    frame: Int,
    onSkip: () -> Unit,
) {
    // Read so that the words follow the film.
    @Suppress("UNUSED_EXPRESSION")
    frame
    val colors = gameColors()
    val step = film.run.steps.getOrNull(film.step)
    val now = step?.phase ?: RunPhase.DEAD
    val phase =
        when (now) {
            RunPhase.DEAD -> stringResource(Res.string.game_phase_weight)
            RunPhase.LIVE -> stringResource(Res.string.game_phase_live, step?.phaseStep ?: 0, step?.phaseSteps ?: 0)
            RunPhase.WIND -> stringResource(Res.string.game_phase_wind, step?.phaseStep ?: 0, step?.phaseSteps ?: 0)
            RunPhase.QUAKE -> stringResource(Res.string.game_phase_shake, step?.phaseStep ?: 0, step?.phaseSteps ?: 0)
        }
    // The phases this level's test has, in their order: furniture always, then what the level adds.
    val phases =
        remember(film.run) {
            film.run.steps
                .map { it.phase }
                .distinct()
                .sortedBy { it.ordinal }
        }
    Box(Modifier.fillMaxSize().padding(start = Spacing.Sm, end = Spacing.Sm, top = HUD_TOP, bottom = NOTICE_ROOM)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
            modifier =
                Modifier
                    .align(
                        Alignment.TopStart,
                    ).signboard()
                    .padding(horizontal = Spacing.Md, vertical = Spacing.Xs),
        ) {
            PhaseStrip(phases.map { PhaseMark(it) }, phases.indexOf(now), phase)
            Text(phase, style = GameType.label(), color = colors.signTextSoft)
            // Said only when it is so: at 1 the movement is drawn as the test found it.
            if (film.exaggeration > 1) {
                Text(
                    text = stringResource(Res.string.game_exaggerated, film.exaggeration),
                    style = GameType.label(),
                    color = colors.signTextSoft,
                )
            }
        }
        GameButton(stringResource(Res.string.game_skip), onSkip, Modifier.align(Alignment.BottomEnd))
    }
}

/** One picture of a [PhaseStrip]: a load of the test and, for a building's sideways load, the way it comes [along]. */
internal data class PhaseMark(
    val phase: RunPhase,
    val along: Axis? = null,
)

/**
 * The loads of a test as a row of pictures, lit in turn: furniture, people, wind, quake, and in a
 * building each sideways load once along each way, with a small plan that shows which. Those
 * already applied stay lit, the one under way ([now], an index in [marks]) is ringed, and those to
 * come are faint. [words], the phase on screen in words, is what a screen reader hears.
 */
@Composable
internal fun PhaseStrip(
    marks: List<PhaseMark>,
    now: Int,
    words: String,
) {
    val colors = gameColors()
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
        modifier = Modifier.testTag(GAME_PHASES_TAG).semantics(mergeDescendants = true) { contentDescription = words },
    ) {
        marks.forEachIndexed { index, mark ->
            val done = index < now
            val here = index == now
            val ink = colors.signText.copy(alpha = if (done || here) 1f else PHASE_FAINT)
            val fill =
                when {
                    here -> colors.coin
                    done -> colors.coin.copy(alpha = PHASE_DONE)
                    else -> Color.Transparent
                }
            Box(Modifier.size(PHASE_ICON + if (mark.along != null) PHASE_BADGE_OUT else 0.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .size(PHASE_ICON)
                            .clip(RoundShape)
                            .background(fill)
                            .border(if (here) 2.5.dp else 1.5.dp, ink, RoundShape),
                ) {
                    Canvas(Modifier.size(PHASE_ICON * PHASE_PICTURE)) { phaseIcon(mark.phase, ink) }
                }
                mark.along?.let { along ->
                    Canvas(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .size(PHASE_BADGE)
                            .clip(RoundShape)
                            .background(colors.sign)
                            .border(1.dp, ink, RoundShape),
                    ) { wayIcon(along, ink) }
                }
            }
        }
    }
}

/**
 * The way a sideways load comes, as on the plan: a small square, and an arrow across it from side
 * to side along X, or from front to back (up the sheet) along Y.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.wayIcon(
    along: Axis,
    ink: Color,
) {
    val w = size.width
    val h = size.height
    val line = w * PHASE_LINE
    drawRect(
        ink.copy(alpha = PHASE_FAINT),
        Offset(w * 0.3f, h * 0.3f),
        androidx.compose.ui.geometry
            .Size(w * 0.4f, h * 0.4f),
        style = Stroke(line * 0.8f),
    )
    val (from, to) =
        if (along == Axis.X) {
            Offset(w * 0.18f, h / 2) to Offset(w * 0.82f, h / 2)
        } else {
            Offset(w / 2, h * 0.82f) to Offset(w / 2, h * 0.18f)
        }
    drawLine(ink, from, to, line, StrokeCap.Round)
    val back = (from - to) / (from - to).getDistance() * (w * 0.2f)
    val side = Offset(-back.y, back.x)
    drawLine(ink, to, to + back + side, line, StrokeCap.Round)
    drawLine(ink, to, to + back - side, line, StrokeCap.Round)
}

/** What a level asks of its building, as a row of small pictures, so the goal is seen without being read. */
@Composable
private fun GoalStrip(level: GameLevel) {
    GoalStrip(
        people = level.floors.any { it.peoplePerCell > 0.0 },
        wind = level.wind > 0.0,
        quake = level.shake > 0.0,
        open = level.keepOpen.isNotEmpty(),
        sway = level.swayLimit != null,
    )
}

/** The goal of a level as small pictures: what it will carry and face, a space kept open, a sway limit; and the same in words. */
@Composable
internal fun GoalStrip(
    people: Boolean,
    wind: Boolean,
    quake: Boolean,
    open: Boolean,
    sway: Boolean,
) {
    val colors = gameColors()
    val phases =
        buildList {
            add(RunPhase.DEAD)
            if (people) add(RunPhase.LIVE)
            if (wind) add(RunPhase.WIND)
            if (quake) add(RunPhase.QUAKE)
        }
    val names =
        phases.map {
            when (it) {
                RunPhase.DEAD -> stringResource(Res.string.game_goal_furniture)
                RunPhase.LIVE -> stringResource(Res.string.game_goal_people)
                RunPhase.WIND -> stringResource(Res.string.game_goal_wind)
                RunPhase.QUAKE -> stringResource(Res.string.game_goal_quake)
            }
        } +
            listOfNotNull(
                stringResource(Res.string.game_goal_open).takeIf { open },
                stringResource(Res.string.game_goal_sway).takeIf { sway },
            )
    val words = stringResource(Res.string.game_goal, names.joinToString(", "))
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier =
            Modifier
                .padding(
                    top = Spacing.Xxs,
                ).semantics(mergeDescendants = true) { contentDescription = words },
    ) {
        for (phase in phases) Canvas(Modifier.size(GOAL_ICON)) { phaseIcon(phase, colors.signTextSoft) }
        if (open) {
            Canvas(Modifier.size(GOAL_ICON)) {
                // A dashed box: a space that stays open.
                drawRect(
                    colors.open,
                    style =
                        Stroke(
                            size.minDimension * PHASE_LINE,
                            pathEffect =
                                androidx.compose.ui.graphics.PathEffect
                                    .dashPathEffect(floatArrayOf(3f, 2f)),
                        ),
                )
            }
        }
        if (sway) {
            Canvas(Modifier.size(GOAL_ICON)) {
                // A double arrow held short: it may move only so far.
                val y = size.height / 2
                val line = size.minDimension * PHASE_LINE
                val ink = colors.signTextSoft
                drawLine(ink, Offset(size.width * 0.15f, y), Offset(size.width * 0.85f, y), line, StrokeCap.Round)
                for (end in listOf(0.15f to 1f, 0.85f to -1f)) {
                    val x = size.width * end.first
                    drawLine(
                        ink,
                        Offset(x, y),
                        Offset(x + size.width * 0.18f * end.second, y - size.height * 0.2f),
                        line,
                        StrokeCap.Round,
                    )
                    drawLine(
                        ink,
                        Offset(x, y),
                        Offset(x + size.width * 0.18f * end.second, y + size.height * 0.2f),
                        line,
                        StrokeCap.Round,
                    )
                }
                drawLine(
                    ink,
                    Offset(size.width * 0.5f, size.height * 0.15f),
                    Offset(
                        size.width * 0.5f,
                        size.height * 0.85f,
                    ),
                    line,
                    StrokeCap.Round,
                )
            }
        }
    }
}

/** The small picture of a phase: a sofa, a person, the wind, the ground shaking. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.phaseIcon(
    phase: RunPhase,
    ink: Color,
) {
    val w = size.width
    val h = size.height
    val line = w * PHASE_LINE
    when (phase) {
        RunPhase.DEAD -> {
            drawRect(
                ink,
                Offset(w * 0.1f, h * 0.45f),
                androidx.compose.ui.geometry
                    .Size(w * 0.8f, h * 0.25f),
                style = Stroke(line),
            )
            drawRect(
                ink,
                Offset(w * 0.1f, h * 0.25f),
                androidx.compose.ui.geometry
                    .Size(w * 0.8f, h * 0.2f),
                style = Stroke(line),
            )
            drawLine(ink, Offset(w * 0.2f, h * 0.7f), Offset(w * 0.2f, h * 0.85f), line)
            drawLine(ink, Offset(w * 0.8f, h * 0.7f), Offset(w * 0.8f, h * 0.85f), line)
        }

        RunPhase.LIVE -> {
            drawCircle(ink, w * 0.14f, Offset(w / 2, h * 0.22f), style = Stroke(line))
            drawLine(ink, Offset(w / 2, h * 0.38f), Offset(w / 2, h * 0.65f), line, StrokeCap.Round)
            drawLine(ink, Offset(w / 2, h * 0.65f), Offset(w * 0.3f, h * 0.92f), line, StrokeCap.Round)
            drawLine(ink, Offset(w / 2, h * 0.65f), Offset(w * 0.7f, h * 0.92f), line, StrokeCap.Round)
            drawLine(ink, Offset(w * 0.25f, h * 0.48f), Offset(w * 0.75f, h * 0.48f), line, StrokeCap.Round)
        }

        RunPhase.WIND -> {
            for ((y, long) in listOf(0.28f to 0.75f, 0.5f to 0.9f, 0.72f to 0.6f)) {
                drawLine(ink, Offset(w * 0.08f, h * y), Offset(w * long, h * y), line, StrokeCap.Round)
            }
        }

        RunPhase.QUAKE -> {
            val path = Path()
            path.moveTo(0f, h * 0.55f)
            for (i in 1..6) path.lineTo(w * i / 6f, h * if (i % 2 == 0) 0.55f else 0.3f)
            drawPath(path, ink, style = Stroke(line, cap = StrokeCap.Round))
            drawLine(ink, Offset(0f, h * 0.8f), Offset(w, h * 0.8f), line, StrokeCap.Round)
        }
    }
}

@Composable
private fun ResultCard(
    level: GameLevel,
    build: GameBuild,
    run: GameRun,
    fell: Boolean,
    pop: Boolean,
    lesson: String?,
    hint: String?,
    narrow: Boolean,
    onKeepBuilding: () -> Unit,
    onWatchAgain: () -> Unit,
    onNext: (() -> Unit)?,
    onLevels: () -> Unit,
    coach: GameCoachSlot?,
    onHighlight: (Set<String>) -> Unit,
    onPropose: (List<BuildEdit>) -> Unit,
    modifier: Modifier,
    story: CommissionText?,
    training: Boolean,
) {
    val colors = gameColors()
    val headline =
        stringResource(
            when (run.outcome) {
                RunOutcome.STANDS -> Res.string.game_result_stands
                RunOutcome.SWAYS_TOO_FAR -> Res.string.game_result_sways
                RunOutcome.COLLAPSES, RunOutcome.NOT_READY -> Res.string.game_result_collapses
            },
        )
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier =
            modifier
                .padding(start = Spacing.Sm, end = Spacing.Sm, top = HUD_TOP, bottom = NOTICE_ROOM)
                .then(if (narrow) Modifier.fillMaxWidth().heightIn(max = RESULT_SHEET) else Modifier.width(RESULT_CARD))
                .testTag(GAME_RESULT_TAG)
                .signboard()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.Lg),
    ) {
        val won = run.outcome == RunOutcome.STANDS
        // The banner: gold for a structure that stood, dark for one that did not. The words say which.
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(ButtonShape)
                    .background(if (won) colors.coin else colors.ink)
                    .padding(vertical = Spacing.Sm),
        ) {
            Text(headline, style = GameType.title(), color = if (won) colors.signText else colors.sign)
        }
        if (story != null) ClientReaction(story, seed = level.id, stood = won)
        // One line, when there is no client to say it: how the test went, in the game's words.
        if (story == null && !training && coach == null) {
            Text(
                runSentence(level, build, run, LocalAppLanguage.current.content),
                style = GameType.body(),
                color = colors.signText,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md, Alignment.CenterHorizontally),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (won && level.scored) Stars(run.stars, size = 40.dp, pop = pop)
            PriceTag("${run.cost} / ${level.budget}", color = colors.signTextSoft)
        }
        if (won && lesson != null) LearnedRibbon(lesson)
        // The main way on, big; everything about why waits behind one button.
        if (won && onNext != null) {
            GameButton(
                stringResource(Res.string.game_next),
                onNext,
                Modifier.fillMaxWidth().tutorialTarget(TutorialTarget.Next),
                GameButtonKind.ACTION,
            )
        } else {
            GameButton(
                stringResource(Res.string.game_keep_building),
                onKeepBuilding,
                Modifier.fillMaxWidth().tutorialTarget(TutorialTarget.KeepBuilding),
                GameButtonKind.ACTION,
            )
        }
        val hasWhy = coach != null || (!won && hint != null) || fell
        var why by remember(run) { mutableStateOf(false) }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            if (hasWhy) {
                GameButton(
                    stringResource(if (why) Res.string.game_why_close else Res.string.game_why),
                    { why = !why },
                    Modifier.weight(1f).testTag(GAME_WHY_TAG),
                )
            }
            if (won && onNext != null) {
                GameButton(
                    stringResource(Res.string.game_keep_building),
                    onKeepBuilding,
                    Modifier.weight(1f).tutorialTarget(TutorialTarget.KeepBuilding),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            GameButton(stringResource(Res.string.game_watch_again), onWatchAgain, Modifier.weight(1f))
            GameButton(stringResource(Res.string.game_levels), onLevels, Modifier.weight(1f))
        }
        if (why) {
            if (!won && hint != null) NoteCard(stringResource(Res.string.game_hint_title), hint)
            if (fell) {
                Text(
                    stringResource(Res.string.game_fall_note),
                    style = GameType.label(),
                    color = colors.signTextSoft,
                )
            }
            if (coach != null) {
                // The firm's senior beside the game's own reading of the test; an AI's words keep their own heading.
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    Mentor()
                    Column(Modifier.weight(1f)) { coach(build, run, onHighlight, onPropose) }
                }
            }
        }
    }
}

/** What the level showed, on a narrow ribbon: learned, in a line or two. */
@Composable
internal fun LearnedRibbon(lesson: String) {
    val colors = gameColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(ButtonShape)
                .background(colors.coin.copy(alpha = NOTE_FILL))
                .border(1.5.dp, colors.coinEdge, ButtonShape)
                .padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
    ) {
        Text(stringResource(Res.string.game_learned), style = GameType.label(), color = colors.coinEdge)
        Text(lesson, style = GameType.label(), color = colors.signText)
    }
}

/** A short text of the game under its own heading, set apart from what the test and the coach say. */
@Composable
internal fun NoteCard(
    heading: String,
    text: String,
) {
    val colors = gameColors()
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(ButtonShape)
                .background(colors.coin.copy(alpha = NOTE_FILL))
                .border(1.5.dp, colors.coinEdge, ButtonShape)
                .padding(Spacing.Md),
    ) {
        Text(heading, style = GameType.label(), color = colors.signTextSoft)
        Text(text, style = GameType.body(), color = colors.signText)
    }
}

/**
 * Three stars, [earned] of them filled, and the same in words. With [pop] each earned star lands
 * in its place with a small bounce, one after the other; without it they are simply there.
 */
@Composable
internal fun Stars(
    earned: Int,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    pop: Boolean = false,
) {
    val colors = gameColors()
    val words = stringResource(Res.string.game_stars, earned)
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = words },
    ) {
        repeat(MOST_STARS) { index ->
            val grown = remember(earned, pop) { Animatable(if (pop && index < earned) 0f else 1f) }
            if (pop && index < earned) {
                LaunchedEffect(earned) {
                    delay(STAR_WAIT * index)
                    grown.animateTo(1f, spring(dampingRatio = STAR_BOUNCE, stiffness = Spring.StiffnessMediumLow))
                }
            }
            Canvas(Modifier.size(size)) {
                val star = starPath(this.size.minDimension)
                // An empty star is its outline alone, so the count reads without colour.
                drawPath(star, colors.ink, style = Stroke(this.size.minDimension * STAR_EDGE))
                if (index < earned) {
                    scale(grown.value.coerceAtLeast(0f)) {
                        drawPath(star, colors.star)
                        drawPath(star, colors.ink, style = Stroke(this.size.minDimension * STAR_EDGE))
                    }
                }
            }
        }
    }
}

private fun starPath(side: Float): Path {
    val path = Path()
    val centre = side / 2
    for (i in 0 until STAR_POINTS * 2) {
        val radius = (if (i % 2 == 0) centre else centre * STAR_INNER) * STAR_FIT
        val angle = kotlin.math.PI * i / STAR_POINTS - kotlin.math.PI / 2
        val x = centre + radius * kotlin.math.cos(angle).toFloat()
        val y = centre + radius * kotlin.math.sin(angle).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private val NARROW_SITE = 520.dp
private val HUD_TOP = 72.dp
private val TEST_SIGN = 64.dp
private const val COIN_TICK_MILLIS = 450
private val PHASE_ICON = 34.dp
private val PHASE_BADGE = 18.dp
private val PHASE_BADGE_OUT = 6.dp
private val GOAL_ICON = 18.dp
private const val PHASE_PICTURE = 0.62f
private const val PHASE_FAINT = 0.35f
private const val PHASE_DONE = 0.45f
private const val PHASE_LINE = 0.1f
private val NOTICE_ROOM = 26.dp
private val TRAY_WIDE = 150.dp
private val TRAY_NARROW = 250.dp
private val FILM_BOTTOM = 40.dp
private val TOOL = 64.dp
private val LEAST_TOOL = 60.dp
private val ROOMY_TOOL = 88.dp
private val BUDGET_BAR = 110.dp
private val RESULT_CARD = 360.dp
private val RESULT_SHEET = 380.dp
private val TEST_BIG = 96.dp
private val TEST_SMALL = 76.dp
private val TEST_DEPTH = 6.dp
private val TEST_EDGE = 3.dp
private const val TEST_OFF = 0.45f
private const val TEST_FADED = 0.55f
private const val PLAY_SIZE = 0.3f
private const val PLAY_LEFT = 0.15f
private const val ZOOM_STEP = 1.26f
private const val NOTICE_ALPHA = 0.72f
private const val BAR_BACK = 0.25f
private const val NOTE_FILL = 0.18f
private const val BACK_LINE = 0.16f
private const val BACK_TIP = 0.2f
private const val BACK_END = 0.7f
private const val SIGN_INSET = 0.16f
private const val SIGN_LINE = 0.14f
private const val SIGN_BRACE = 1.6f
private const val SIGN_WALL = 0.45f
private const val NANOS_IN_MILLI = 1_000_000f
private const val LONGEST_FRAME_MILLIS = 50f
private const val MOST_STARS = 3
private const val STAR_POINTS = 5
private const val STAR_INNER = 0.45f
private const val STAR_FIT = 0.9f
private const val STAR_EDGE = 0.07f
private const val STAR_WAIT = 220L
private const val STAR_BOUNCE = 0.42f
private const val PHASE_MILLIS = 260
private const val PHASE_SLIDE = 8
