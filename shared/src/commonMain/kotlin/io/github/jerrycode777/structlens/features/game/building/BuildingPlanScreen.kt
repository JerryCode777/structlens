package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingEdit
import io.github.jerrycode777.structlens.core.game.BuildingGrid
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.BuildingRun
import io.github.jerrycode777.structlens.core.game.BuildingRunStep
import io.github.jerrycode777.structlens.core.game.CommissionText
import io.github.jerrycode777.structlens.core.game.EditRefusal
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.GameStory
import io.github.jerrycode777.structlens.core.game.PartKind
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.RunOutcome.STANDS
import io.github.jerrycode777.structlens.core.game.RunPhase
import io.github.jerrycode777.structlens.core.game.SlabType
import io.github.jerrycode777.structlens.core.game.StudioSolutions
import io.github.jerrycode777.structlens.core.game.buildingGapSentence
import io.github.jerrycode777.structlens.core.game.buildingGapsOf
import io.github.jerrycode777.structlens.core.game.buildingRunSentence
import io.github.jerrycode777.structlens.core.game.cappedAfterStudioHint
import io.github.jerrycode777.structlens.core.game.costIn
import io.github.jerrycode777.structlens.core.game.firstStepHintOf
import io.github.jerrycode777.structlens.core.game.firstStepHintSentence
import io.github.jerrycode777.structlens.core.game.ideaHint
import io.github.jerrycode777.structlens.core.game.lineLabel
import io.github.jerrycode777.structlens.core.game.offersHints
import io.github.jerrycode777.structlens.core.game.partsOn
import io.github.jerrycode777.structlens.core.game.placeHintOf
import io.github.jerrycode777.structlens.core.game.placeHintSentence
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import io.github.jerrycode777.structlens.core.game.twistSentence
import io.github.jerrycode777.structlens.core.sound.SoundCue
import io.github.jerrycode777.structlens.designsystem.QuietButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.game.ButtonShape
import io.github.jerrycode777.structlens.features.game.ClientDialogue
import io.github.jerrycode777.structlens.features.game.ClientReaction
import io.github.jerrycode777.structlens.features.game.FALL_STEP_SECONDS
import io.github.jerrycode777.structlens.features.game.FAR_HILL
import io.github.jerrycode777.structlens.features.game.FAR_WAVE
import io.github.jerrycode777.structlens.features.game.FallSimulation
import io.github.jerrycode777.structlens.features.game.GAME_WHY_TAG
import io.github.jerrycode777.structlens.features.game.GameButton
import io.github.jerrycode777.structlens.features.game.GameButtonKind
import io.github.jerrycode777.structlens.features.game.GameColors
import io.github.jerrycode777.structlens.features.game.GameIcon
import io.github.jerrycode777.structlens.features.game.GameIconButton
import io.github.jerrycode777.structlens.features.game.GameNoticeLine
import io.github.jerrycode777.structlens.features.game.GameType
import io.github.jerrycode777.structlens.features.game.GoalStrip
import io.github.jerrycode777.structlens.features.game.HudTheme
import io.github.jerrycode777.structlens.features.game.LearnedRibbon
import io.github.jerrycode777.structlens.features.game.LessonCard
import io.github.jerrycode777.structlens.features.game.Mentor
import io.github.jerrycode777.structlens.features.game.NEAR_HILL
import io.github.jerrycode777.structlens.features.game.NEAR_WAVE
import io.github.jerrycode777.structlens.features.game.NoteCard
import io.github.jerrycode777.structlens.features.game.PhaseStrip
import io.github.jerrycode777.structlens.features.game.PriceTag
import io.github.jerrycode777.structlens.features.game.ProvideTutorialTargets
import io.github.jerrycode777.structlens.features.game.RoundShape
import io.github.jerrycode777.structlens.features.game.Stars
import io.github.jerrycode777.structlens.features.game.TUTORIAL_LINE_TAG
import io.github.jerrycode777.structlens.features.game.TUTORIAL_SKIP_TAG
import io.github.jerrycode777.structlens.features.game.TestButton
import io.github.jerrycode777.structlens.features.game.ToolButton
import io.github.jerrycode777.structlens.features.game.TutorialTarget
import io.github.jerrycode777.structlens.features.game.cell
import io.github.jerrycode777.structlens.features.game.drawHills
import io.github.jerrycode777.structlens.features.game.gameColors
import io.github.jerrycode777.structlens.features.game.label
import io.github.jerrycode777.structlens.features.game.partSign
import io.github.jerrycode777.structlens.features.game.rememberGameFeedback
import io.github.jerrycode777.structlens.features.game.sentence
import io.github.jerrycode777.structlens.features.game.signboard
import io.github.jerrycode777.structlens.features.game.tutorialTarget
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.board_redo
import io.github.jerrycode777.structlens.resources.board_undo
import io.github.jerrycode777.structlens.resources.free_change
import io.github.jerrycode777.structlens.resources.free_site_sign
import io.github.jerrycode777.structlens.resources.game_back
import io.github.jerrycode777.structlens.resources.game_budget
import io.github.jerrycode777.structlens.resources.game_building_along_x
import io.github.jerrycode777.structlens.resources.game_building_along_y
import io.github.jerrycode777.structlens.resources.game_building_beam_from
import io.github.jerrycode777.structlens.resources.game_building_brace_hint
import io.github.jerrycode777.structlens.resources.game_building_frame_description
import io.github.jerrycode777.structlens.resources.game_building_frame_hint
import io.github.jerrycode777.structlens.resources.game_building_frames
import io.github.jerrycode777.structlens.resources.game_building_plan_description
import io.github.jerrycode777.structlens.resources.game_building_plan_hint
import io.github.jerrycode777.structlens.resources.game_building_slab_hint
import io.github.jerrycode777.structlens.resources.game_building_slab_thick
import io.github.jerrycode777.structlens.resources.game_building_slab_thin
import io.github.jerrycode777.structlens.resources.game_building_storey
import io.github.jerrycode777.structlens.resources.game_building_storeys
import io.github.jerrycode777.structlens.resources.game_building_view_3d
import io.github.jerrycode777.structlens.resources.game_building_view_frame
import io.github.jerrycode777.structlens.resources.game_building_view_plan
import io.github.jerrycode777.structlens.resources.game_built_for
import io.github.jerrycode777.structlens.resources.game_coins_left
import io.github.jerrycode777.structlens.resources.game_exaggerated
import io.github.jerrycode777.structlens.resources.game_hint_title
import io.github.jerrycode777.structlens.resources.game_keep_building
import io.github.jerrycode777.structlens.resources.game_level_number
import io.github.jerrycode777.structlens.resources.game_next
import io.github.jerrycode777.structlens.resources.game_phase_live
import io.github.jerrycode777.structlens.resources.game_phase_shake
import io.github.jerrycode777.structlens.resources.game_phase_weight
import io.github.jerrycode777.structlens.resources.game_phase_wind
import io.github.jerrycode777.structlens.resources.game_price
import io.github.jerrycode777.structlens.resources.game_refusal_coins_short
import io.github.jerrycode777.structlens.resources.game_result_collapses
import io.github.jerrycode777.structlens.resources.game_result_stands
import io.github.jerrycode777.structlens.resources.game_result_sways
import io.github.jerrycode777.structlens.resources.game_skip
import io.github.jerrycode777.structlens.resources.game_story_start
import io.github.jerrycode777.structlens.resources.game_studio_ghost_hide
import io.github.jerrycode777.structlens.resources.game_studio_ghost_show
import io.github.jerrycode777.structlens.resources.game_test
import io.github.jerrycode777.structlens.resources.game_tool_build
import io.github.jerrycode777.structlens.resources.game_tool_remove
import io.github.jerrycode777.structlens.resources.game_tutorial_skip
import io.github.jerrycode777.structlens.resources.game_tutorial_try_this
import io.github.jerrycode777.structlens.resources.game_why
import io.github.jerrycode777.structlens.resources.game_why_close
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

internal const val BUILDING_STATUS_TAG = "building-status"
internal const val BUILDING_STOREY_TAG = "building-storey-"
internal const val BUILDING_LINE_TAG = "building-line-"
internal const val BUILDING_TAB_PLAN_TAG = "building-tab-plan"
internal const val BUILDING_TAB_FRAME_TAG = "building-tab-frame"
internal const val BUILDING_TAB_3D_TAG = "building-tab-3d"
internal const val BUILDING_TWIST_TAG = "building-twist"
internal const val BUILDING_SKIP_TAG = "building-skip"
internal const val BUILDING_RESULT_TAG = "building-result"

/** Which view a phone shows; a wide screen shows both side by side. */
private enum class BuildingPane { PLAN, FRAME, THREE_D }

/**
 * A building level, built in plan and in the elevation of one line at once: one build, one
 * selection, one tray. The client's job comes first. On a wide screen the plan and the frame stand
 * side by side, and [view3d] can take the frame's place; on a phone they are tabs. Every part goes
 * through core's checks; Test runs core's solver on the press and tells its outcome as the elevation
 * levels do, with the client's reaction and, on a scored level, its stars. [onResult] hears every
 * outcome, for the progress to record; [coach] waits behind "Why?" on the result.
 */
@Composable
internal fun BuildingPlanScreen(
    level: BuildingLevel,
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    brief: String? = null,
    lesson: String? = null,
    hint: String? = null,
    onResult: (BuildingRun) -> Unit = {},
    onNext: (() -> Unit)? = null,
    // What the way on after a pass says: "Next level" unless told otherwise, as after the last level.
    nextLabel: String? = null,
    coach: (@Composable (BuildingBuild, BuildingRun, (Set<String>) -> Unit) -> Unit)? = null,
    // True when [coach] has an AI model to ask: the senior's help then offers to ask him why a test failed.
    coachAnswers: Boolean = false,
    initialBuild: BuildingBuild = BuildingBuild(),
    reducedMotion: Boolean = false,
    playerName: String? = null,
    // Hears the build after every change, for a screen that keeps it while the player is elsewhere.
    onBuildChange: (BuildingBuild) -> Unit = {},
    // On the free site: the way back to choosing the building and its test, shown in the header.
    onChangeSetup: (() -> Unit)? = null,
    // The tutorial, when this building is it: its hand and its line, and where the player goes when it is done or left.
    guide: BuildingGuide? = null,
    onGuideDone: () -> Unit = {},
    onSkipGuide: () -> Unit = onBack,
    // The building in 3D: the build, its test, the part chosen, how to choose one, its size, the wind step that
    // plays now, and whether a test is being played back.
    view3d: (
        @Composable (
            BuildingBuild,
            BuildingRun?,
            String?,
            (String?) -> Unit,
            Modifier,
            BuildingRunStep?,
            Boolean,
        ) -> Unit
    )? = null,
) {
    // The colours of the site, taken before the signs set their own light theme.
    val colors = gameColors()
    val language = LocalAppLanguage.current.content
    // The client's job, read before building.
    val story = remember(level.id, language, playerName) { GameStory.commission(level.id)?.text(language, playerName) }
    // The tutorial has no client: the first day is its own story.
    var taken by remember(level.id) { mutableStateOf(story == null || guide != null) }
    var welcomed by remember(level.id) { mutableStateOf(guide == null) }
    // Parts the coach points at, lit in both views.
    var lit by remember(level.id) { mutableStateOf(emptySet<String>()) }
    val grid = level.grid
    var build by remember(level.id) { mutableStateOf(initialBuild) }
    val currentOnBuildChange by rememberUpdatedState(onBuildChange)
    LaunchedEffect(build) { currentOnBuildChange(build) }
    var undone by remember(level.id) { mutableStateOf(listOf<BuildingBuild>()) }
    var redone by remember(level.id) { mutableStateOf(listOf<BuildingBuild>()) }
    var storey by remember(level.id) { mutableStateOf(0) }
    var line by remember(level.id) { mutableStateOf(grid.lines.first()) }
    var pane by remember(level.id) { mutableStateOf(BuildingPane.PLAN) }
    var tool by remember(level.id) { mutableStateOf(guide?.startTool ?: firstTool(level)) }
    var anchor by remember(level.id) { mutableStateOf<PlanNode?>(null) }
    var selected by remember(level.id) { mutableStateOf<String?>(null) }
    var refusal by remember(level.id) { mutableStateOf<EditRefusal?>(null) }
    // For a part the coins do not reach: what it costs against the coins left.
    var dear by remember(level.id) { mutableStateOf<CoinCheck?>(null) }
    var wrongView by remember(level.id) { mutableStateOf<BuildingTool?>(null) }
    // The marks of what is missing show once the player has asked for a test, and follow the build after.
    var asked by remember(level.id) { mutableStateOf(false) }
    var run by remember(level.id) { mutableStateOf<BuildingRun?>(null) }
    // The pass whose lesson the player has read: each pass tells its lesson once, before its result.
    var learnedOn by remember(level.id) { mutableStateOf<BuildingRun?>(null) }
    // The senior's hints on this visit, for a level of the campaign (see HintPanel): how many were given, the
    // studio's solution once shown after a pass, whether it is drawn faint, and the line hint 2 points at.
    // Once the studio's solution was seen, a test on this visit gives at most one star.
    val helps = guide == null && level.offersHints()
    val studio = remember(level.id) { StudioSolutions.of(level.id) }?.takeIf { helps }
    var hints by remember(level.id) { mutableStateOf(0) }
    var studioOpen by remember(level.id) { mutableStateOf(false) }
    var ghostOn by remember(level.id) { mutableStateOf(false) }
    var marked by remember(level.id) { mutableStateOf<FrameLine?>(null) }
    val studioSeen = studio != null && (hints >= STUDIO_HINT || studioOpen)
    // The test that was capped so, to say why on its result.
    var cappedRun by remember(level.id) { mutableStateOf<BuildingRun?>(null) }
    // The senior's help behind "?", open at any time; the last failed test and the build it was made on, for its
    // hint 2 and its "why"; and the senior's offer to a player who has not built or tested for a while, once a visit.
    var helpOpen by remember(level.id) { mutableStateOf(false) }
    var lastFailed by remember(level.id) { mutableStateOf<Pair<BuildingBuild, BuildingRun>?>(null) }
    var idleOffered by remember(level.id) { mutableStateOf(false) }
    var idleShown by remember(level.id) { mutableStateOf(false) }
    // A test is played back step by step before its result is told; with less motion it is told at once.
    var playing by remember(level.id) { mutableStateOf(false) }
    val clock = remember(level.id) { Animatable(0f) }
    val feedback = rememberGameFeedback()
    // Whether this run's ending was already heard: a fall is heard as it starts, a stand when it is told.
    var ended by remember(run) { mutableStateOf(false) }
    val playback =
        remember(run) {
            run?.takeIf { it.outcome != RunOutcome.NOT_READY && it.steps.isNotEmpty() }?.let { BuildingPlayback(it) }
        }
    // The step shown, derived from the clock: the screen is composed again when it changes, every step of the
    // test, not every frame the clock moves. Only the frame, which moves between steps, reads the clock itself.
    val step by remember(playback, clock) {
        derivedStateOf {
            when {
                playback == null -> 0
                playing -> clock.value.toInt().coerceAtMost(playback.steps.lastIndex)
                else -> playback.steps.lastIndex
            }
        }
    }
    // While a sideways load plays, the frame shown is one along it, where the movement is seen.
    val way = if (playing) playback?.directionAt(step) else null
    // The wind step that plays now, for the 3D view to show the wind blowing; null at any other time.
    val windStep = if (playing) playback?.step(step)?.takeIf { it.phase == RunPhase.WIND } else null
    val shownLine =
        if (way == null || line.axis == way) {
            line
        } else {
            playback?.run?.hardestLines?.firstOrNull { it.axis == way } ?: FrameLine(way, 0)
        }
    var guideAt by remember(level.id) { mutableStateOf(0) }
    // Whether the plan and the frame stand side by side, as the layout found it.
    var wideLayout by remember { mutableStateOf(true) }
    val guideStep = guide?.steps?.getOrNull(guideAt)?.takeIf { welcomed }
    // The tutorial's line: what to do now, or, while a test plays, what to watch.
    val guideLine =
        if (playing) {
            guide
                ?.steps
                ?.take(guideAt + 1)
                ?.filterIsInstance<BuildingGuideStep.Test>()
                ?.lastOrNull()
                ?.watching
        } else {
            guideStep?.line
        }
    LaunchedEffect(guide, tool, build, run, pane, line) {
        if (guide != null) {
            guideAt =
                guide.advanced(
                    guideAt,
                    BuildingGuideState(
                        tool,
                        build,
                        tested = run != null,
                        shown3d = pane == BuildingPane.THREE_D,
                        frame = shownLine.takeIf { wideLayout || pane == BuildingPane.FRAME },
                    ),
                )
        }
    }
    // The senior offers help when nothing was built or tested for a while, and no card or test is in the way.
    val idleWatch =
        helps && taken && !idleOffered && !helpOpen && !playing && (run == null || run?.outcome == RunOutcome.NOT_READY)
    LaunchedEffect(idleWatch, build, run) {
        if (idleWatch) {
            delay(IDLE_HELP_MILLIS)
            idleOffered = true
            idleShown = true
        }
    }
    // Any change or test puts the offer away.
    LaunchedEffect(build, run) { idleShown = false }
    // In the tutorial, a step that waits too long is shown again, the hand ringed and its line marked.
    var nudged by remember(level.id) { mutableStateOf(false) }
    val waitsForBuilding =
        guideStep is BuildingGuideStep.Place ||
            guideStep is BuildingGuideStep.Pick ||
            guideStep is BuildingGuideStep.Take ||
            guideStep is BuildingGuideStep.OpenFrame
    LaunchedEffect(guideStep, build, tool, pane, line, playing) {
        nudged = false
        if (waitsForBuilding && !playing) {
            delay(TUTORIAL_NUDGE_MILLIS)
            nudged = true
        }
    }
    // After a test that ends in a collapse: the people leave, then the frame that matters comes down. Decoration.
    var fleeing by remember(level.id) { mutableStateOf(0f) }
    var fall by remember(level.id) { mutableStateOf<FallSimulation?>(null) }
    var fallFrame by remember(level.id) { mutableStateOf<FrameAsLevel?>(null) }
    var fallSeconds by remember(level.id) { mutableStateOf(0f) }
    // While a test plays, a gust or a rumble now and then: every other step of the wind and of the shaking.
    LaunchedEffect(step, playing) {
        val now = playback?.step(step)
        if (playing && playback != null && now != null) {
            val inPhase = playback.steps.take(step).count { it.phase == now.phase }
            if (inPhase % 2 == 0) {
                when (now.phase) {
                    RunPhase.WIND -> feedback(SoundCue.WIND)
                    RunPhase.QUAKE -> feedback(SoundCue.SHAKE)
                    else -> Unit
                }
            }
        }
    }
    // The ending, heard once: the chime of a building that stood, or the thud of one that did not.
    LaunchedEffect(run, playing) {
        val done = run
        if (!playing && !ended && done != null && done.outcome != RunOutcome.NOT_READY) {
            ended = true
            feedback(if (done.outcome == RunOutcome.STANDS) SoundCue.STANDS else SoundCue.COLLAPSE)
        }
    }
    LaunchedEffect(run, playing) {
        if (playing && playback != null) {
            fall = null
            fleeing = 0f
            clock.snapTo(0f)
            clock.animateTo(
                playback.steps.size.toFloat(),
                tween(playback.steps.size * BuildingPlayback.STEP_MILLIS, easing = LinearEasing),
            )
            // The frame shown when the test ended is the one that falls, and stays shown.
            val lastWay = playback.directionAt(playback.steps.lastIndex)
            val endLine =
                if (lastWay == null ||
                    line.axis == lastWay
                ) {
                    line
                } else {
                    playback.run.hardestLines.firstOrNull { it.axis == lastWay }
                        ?: FrameLine(lastWay, 0)
                }
            val frame = FrameAsLevel(level, level.given + build.parts, endLine)
            val falling = frame.fallOf(playback)
            if (falling != null) {
                // The thud comes as the frame starts to fall.
                ended = true
                feedback(SoundCue.COLLAPSE)
                line = endLine
                animate(0f, 1f, animationSpec = tween(FLEE_MILLIS)) { value, _ -> fleeing = value }
                fallFrame = frame
                fall = falling
                fallSeconds = 0f
                var last = withFrameNanos { it }
                var owed = 0f
                while (!falling.finished && fallSeconds < FALL_MOST_SECONDS) {
                    val now = withFrameNanos { it }
                    val passed = (now - last) / NANOS
                    last = now
                    fallSeconds += passed
                    owed += passed
                    while (owed >= FALL_STEP_SECONDS) {
                        falling.step()
                        owed -= FALL_STEP_SECONDS
                    }
                }
            }
            playing = false
        }
    }

    fun commit(next: BuildingBuild) {
        // A part put in place knocks; taking one away only ticks.
        feedback(if (next.parts.size > build.parts.size) SoundCue.PLACE else SoundCue.TAP)
        undone = undone + build
        redone = emptyList()
        build = next
        run = null
        playing = false
        fall = null
        fleeing = 0f
        lit = emptySet()
        marked = null
    }

    fun tryEdits(edits: List<BuildingEdit>) {
        val (next, why) = applyAll(level, build, edits)
        refusal = why
        dear = if (why == EditRefusal.OVER_BUDGET) coinCheck(level, build, edits).takeIf { it.short > 0 } else null
        wrongView = null
        if (next != null) commit(next)
    }

    // A part chosen in one view is found in the other: the plan goes to its storey, the frame to its line.
    fun choose(part: BuildingPart?) {
        selected = part?.id
        refusal = null
        wrongView = null
        if (part != null) {
            val (s, l) = whereToShow(grid, part, line)
            storey = s
            line = l
        }
    }

    // Hint 2, once given, follows every failed test told after it: the part that broke first is lit, its
    // line marked on the plan, and the plan and the frame turn to them.
    val failed = run?.takeIf { !playing && it.outcome != STANDS && it.outcome != RunOutcome.NOT_READY }
    val place = remember(failed, build) { failed?.takeIf { helps }?.let { placeHintOf(level, build, it) } }
    LaunchedEffect(place, hints) {
        if (place != null && hints >= PLACE_HINT) {
            lit = setOfNotNull(place.partId)
            marked = place.line
            place.storey?.let { storey = it }
            place.line?.let { line = it }
        }
    }
    val ghost = if (ghostOn && studio != null) studio.parts else emptyList()

    val parts = level.given + build.parts
    val gaps = if (asked) remember(level, build) { buildingGapsOf(level, build) } else emptyList()
    val planPlaces = remember(level, build, tool, storey) { placesFor(level, build, tool, storey) }
    val framePlaces = remember(level, build, tool, line) { framePlacesFor(level, build, line, tool) }
    val beamTool = tool as? BuildingTool.Beam
    val ends =
        remember(level, build, anchor, storey, beamTool) {
            val start = anchor
            if (start != null &&
                beamTool != null
            ) {
                beamEndsFrom(level, build, start, storey, beamTool.type)
            } else {
                emptyList()
            }
        }
    val cost = build.costIn(grid)

    // In the tutorial a win leads out of it; elsewhere to the next level.
    fun guideNext(done: BuildingRun): (() -> Unit)? = onGuideDone.takeIf { done.outcome == STANDS }

    val onPlanTap: (PlanTarget) -> Unit = tap@{ target ->
        // Nothing is built while a test plays.
        if (playing) return@tap
        val there = partAt(parts, target, storey)
        val beam = tool as? BuildingTool.Beam
        when {
            tool == BuildingTool.Remove -> {
                if (there != null) {
                    tryEdits(listOf(BuildingEdit.Remove(there.id)))
                    if (refusal == null && selected == there.id) selected = null
                }
            }

            beam != null && target is PlanTarget.Node -> {
                val start = anchor
                when {
                    start == null -> {
                        anchor = target.at
                        refusal = null
                    }

                    start == target.at -> {
                        anchor = null
                    }

                    else -> {
                        val beams = beamsBetween(start, target.at, ceilingOf(storey), beam.type)
                        if (beams.isEmpty()) {
                            anchor = target.at
                        } else {
                            tryEdits(replacing(parts, beams))
                            if (refusal == null) anchor = null
                        }
                    }
                }
            }

            // A part already there is chosen, not built over.
            there != null && partFor(tool, target, storey)?.let { swaps(there, it) } == true -> {
                tryEdits(listOf(BuildingEdit.Remove(there.id), BuildingEdit.Add(partFor(tool, target, storey)!!)))
            }

            there != null && partFor(tool, target, storey)?.let { it::class == there::class } != false -> {
                choose(if (selected == there.id) null else there)
            }

            else -> {
                partFor(tool, target, storey)?.let { tryEdits(listOf(BuildingEdit.Add(it))) }
            }
        }
    }
    val onFrameTap: (FrameTarget) -> Unit = tap@{ target ->
        if (playing) return@tap
        val there = framePartAt(grid, parts, line, target)
        when {
            tool == BuildingTool.Remove -> {
                if (there != null) {
                    tryEdits(listOf(BuildingEdit.Remove(there.id)))
                    if (refusal == null && selected == there.id) selected = null
                }
            }

            // A beam or a column of another type takes the place of the one there.
            there != null && framePartFor(grid, line, tool, target)?.let { swaps(there, it) } == true -> {
                tryEdits(
                    listOf(BuildingEdit.Remove(there.id), BuildingEdit.Add(framePartFor(grid, line, tool, target)!!)),
                )
            }

            there != null && framePartFor(grid, line, tool, target).let { it == null || it::class == there::class } -> {
                choose(if (selected == there.id) null else there)
            }

            else -> {
                framePartFor(grid, line, tool, target)?.let { tryEdits(listOf(BuildingEdit.Add(it))) }
            }
        }
    }

    ProvideTutorialTargets(active = guide != null) { targets ->
        HudTheme {
            var rootAt by remember { mutableStateOf(Offset.Zero) }
            var groundAt by remember { mutableStateOf(0f) }
            BoxWithConstraints(
                modifier
                    .fillMaxSize()
                    // The game's world behind the whole screen: sky, hills and the ground the tray stands on.
                    .drawBehind {
                        drawRect(Brush.verticalGradient(listOf(colors.skyTop, colors.skyBottom)))
                        val groundTop = if (groundAt > 0f) groundAt else size.height * GROUND_SHARE
                        val unit = size.minDimension / SCENE_CELLS
                        drawHills(groundTop, unit, colors.hillFar, FAR_HILL, FAR_WAVE, 0f)
                        drawHills(groundTop, unit, colors.hillNear, NEAR_HILL, NEAR_WAVE, HILL_SHIFT)
                        drawRect(colors.ground, Offset(0f, groundTop), Size(size.width, size.height - groundTop))
                        drawRect(
                            colors.grass,
                            Offset(0f, groundTop - unit * GRASS_BAND),
                            Size(
                                size.width,
                                unit * GRASS_BAND,
                            ),
                        )
                    }.onGloballyPositioned { rootAt = it.boundsInRoot().topLeft },
            ) {
                val narrow = maxWidth < NARROW
                val split = maxWidth >= SPLIT
                LaunchedEffect(split) { wideLayout = split }
                val plan: @Composable (Modifier) -> Unit = { m ->
                    Row(m) {
                        PlanStage(
                            level = level,
                            parts = parts,
                            storey = storey,
                            tool = tool,
                            places = planPlaces,
                            anchor = anchor,
                            beamEnds = ends,
                            selected = selected,
                            lit = lit,
                            gaps = gaps,
                            description =
                                stringResource(
                                    Res.string.game_building_plan_description,
                                    storeyName(storey),
                                    parts.count { it.isOnStorey(storey) },
                                ) + ghostWords(ghost.isNotEmpty()),
                            still = reducedMotion,
                            onTap = onPlanTap,
                            onBeam = { a, b ->
                                (tool as? BuildingTool.Beam)?.let { beam ->
                                    val beams = beamsBetween(a, b, ceilingOf(storey), beam.type)
                                    tryEdits(replacing(parts, beams))
                                }
                                anchor = null
                            },
                            onLine = {
                                line = it
                                if (!split) pane = BuildingPane.FRAME
                            },
                            onMissed = { if (tool == BuildingTool.Brace) wrongView = tool },
                            modifier = Modifier.weight(1f).fillMaxHeight().tutorialTarget(TutorialTarget.Plan),
                            colors = colors,
                            playback = playback,
                            step = step,
                            ghost = ghost,
                            marked = marked,
                        )
                        StoreyPicker(
                            storeys = grid.levels,
                            storey = storey,
                            onStorey = {
                                storey = it
                                anchor = null
                            },
                            modifier = Modifier.align(Alignment.CenterVertically).padding(Spacing.Xs),
                        )
                    }
                }
                val frame: @Composable (Modifier) -> Unit = { m ->
                    Column(m) {
                        LinePicker(grid.lines, shownLine, { line = it }, Modifier.padding(horizontal = Spacing.Sm))
                        ElevationStage(
                            level = level,
                            parts = parts,
                            line = shownLine,
                            tool = tool,
                            places = framePlaces,
                            selected = selected,
                            lit = lit,
                            gaps = gaps,
                            description =
                                stringResource(
                                    Res.string.game_building_frame_description,
                                    lineLabel(shownLine),
                                    parts.partsOn(shownLine, grid).size,
                                ) + ghostWords(ghost.isNotEmpty() && !playing),
                            onTap = onFrameTap,
                            onMissed = { if (tool is BuildingTool.Slab) wrongView = tool },
                            still = reducedMotion,
                            modifier = Modifier.weight(1f).fillMaxWidth().tutorialTarget(TutorialTarget.Frame),
                            colors = colors,
                            playback = playback,
                            step = step,
                            fleeing = fleeing,
                            // The rubble lies there with the result, and goes when the player builds again.
                            fall = fall?.takeIf { run != null },
                            fallFrame = fallFrame,
                            fallSeconds = fallSeconds,
                            seconds = clock.value * BuildingPlayback.STEP_MILLIS / MILLIS,
                            ghost = if (playing) emptyList() else ghost,
                        )
                    }
                }
                Column(Modifier.fillMaxSize()) {
                    Header(
                        level,
                        numbered = guide == null,
                        title,
                        cost,
                        level.budget,
                        narrow,
                        onBack,
                        onChangeSetup,
                        undone.isNotEmpty(),
                        redone.isNotEmpty(),
                        {
                            redone = listOf(build) + redone
                            build = undone.last()
                            undone = undone.dropLast(1)
                            refusal = null
                            run = null
                        },
                        {
                            undone = undone + build
                            build = redone.first()
                            redone = redone.drop(1)
                            refusal = null
                            run = null
                        },
                        // The senior's "?", on every level of the campaign.
                        onHelp =
                            if (studio != null) {
                                {
                                    helpOpen = !helpOpen
                                    idleShown = false
                                }
                            } else {
                                null
                            },
                        helpEnabled = !playing && taken,
                    )
                    if (!split) {
                        PaneTabs(
                            pane,
                            lineLabel(shownLine),
                            view3d != null,
                            { pane = it },
                            Modifier.padding(horizontal = Spacing.Sm),
                        )
                    }
                    // Under the header the job comes first, over plan and tray; the way back stays free.
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        Column(Modifier.fillMaxSize()) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    // Where the scene's ground starts: under the panes, where the tray stands.
                                    .onGloballyPositioned { groundAt = it.boundsInRoot().bottom - rootAt.y },
                            ) {
                                val solid: @Composable (Modifier) -> Unit = { m ->
                                    val pick: (String?) -> Unit = { id -> choose(parts.firstOrNull { it.id == id }) }
                                    view3d?.invoke(build, run, selected, pick, m, windStep, playing)
                                }
                                if (split) {
                                    Row(Modifier.fillMaxSize()) {
                                        plan(Modifier.weight(PLAN_SHARE).fillMaxHeight())
                                        // The frame, or the building in 3D in its place.
                                        Column(Modifier.weight(1f - PLAN_SHARE).fillMaxHeight()) {
                                            if (view3d != null) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
                                                    modifier =
                                                        Modifier.padding(horizontal = Spacing.Sm).selectableGroup(),
                                                ) {
                                                    val frameLabel = lineLabel(shownLine)
                                                    val frameName =
                                                        stringResource(Res.string.game_building_view_frame, frameLabel)
                                                    Chip(
                                                        frameName,
                                                        pane != BuildingPane.THREE_D,
                                                        BUILDING_TAB_FRAME_TAG,
                                                        small = true,
                                                    ) {
                                                        pane = BuildingPane.FRAME
                                                    }
                                                    Chip(
                                                        stringResource(Res.string.game_building_view_3d),
                                                        pane == BuildingPane.THREE_D,
                                                        BUILDING_TAB_3D_TAG,
                                                        small = true,
                                                        target = TutorialTarget.ThreeD,
                                                    ) {
                                                        pane = BuildingPane.THREE_D
                                                    }
                                                }
                                            }
                                            if (pane == BuildingPane.THREE_D &&
                                                view3d != null
                                            ) {
                                                solid(Modifier.weight(1f).fillMaxWidth())
                                            } else {
                                                frame(Modifier.weight(1f).fillMaxWidth())
                                            }
                                        }
                                    }
                                } else {
                                    when (pane) {
                                        BuildingPane.PLAN -> plan(Modifier.fillMaxSize())
                                        BuildingPane.FRAME -> frame(Modifier.fillMaxSize())
                                        BuildingPane.THREE_D -> solid(Modifier.fillMaxSize())
                                    }
                                }
                                // In the tutorial the result waits while the player looks at the building in 3D.
                                val looking = guideStep is BuildingGuideStep.Look3d
                                val told = run?.takeIf { it.outcome != RunOutcome.NOT_READY && !playing && !looking }
                                val unread =
                                    told?.takeIf {
                                        it.outcome == RunOutcome.STANDS && lesson != null && learnedOn !== it
                                    }
                                if (unread != null && lesson != null && !helpOpen) {
                                    LessonCard(
                                        lesson = lesson,
                                        onGotIt = { learnedOn = unread },
                                        modifier = Modifier.align(Alignment.TopEnd).padding(Spacing.Sm),
                                    )
                                }
                                told?.takeIf { unread == null && !helpOpen }?.let { done ->
                                    ResultCard(
                                        run = done,
                                        words = buildingRunSentence(level, build, done, language),
                                        twists = done.twist.map { twistSentence(it, language) },
                                        budget = level.budget,
                                        scored = level.scored,
                                        story = story,
                                        seed = level.id,
                                        lesson = lesson,
                                        hint = hint,
                                        onNext = if (guide == null) onNext else guideNext(done),
                                        nextLabel = nextLabel,
                                        pop = !reducedMotion,
                                        coach = coach?.let { slot -> { slot(build, done) { lit = it } } },
                                        help =
                                            studio?.let { solution ->
                                                {
                                                    BuildingHelp(
                                                        level = level,
                                                        build = build,
                                                        run = done,
                                                        solution = solution,
                                                        hints = hints,
                                                        studioOpen = studioOpen,
                                                        capped = cappedRun === done,
                                                        onMore = {
                                                            hints++
                                                            if (hints >= STUDIO_HINT) ghostOn = true
                                                        },
                                                        onCopy = {
                                                            commit(solution)
                                                            ghostOn = false
                                                        },
                                                        onSee = {
                                                            studioOpen = true
                                                            ghostOn = true
                                                        },
                                                    )
                                                }
                                            },
                                        onKeepBuilding = {
                                            if (guideStep is BuildingGuideStep.KeepBuilding) guideAt++
                                            run = null
                                            lit = emptySet()
                                        },
                                        modifier = Modifier.align(Alignment.TopEnd).padding(Spacing.Sm),
                                    )
                                }
                                if (helpOpen && studio != null) {
                                    val failedNow = lastFailed
                                    SeniorHelpCard(
                                        idea = remember(level, language) { ideaHint(level, language) },
                                        place =
                                            remember(failedNow, language) {
                                                failedNow?.let { (tried, test) ->
                                                    placeHintOf(level, tried, test)?.let {
                                                        placeHintSentence(it, level, tried, language)
                                                    }
                                                }
                                            },
                                        firstStep =
                                            remember(level, build, language) {
                                                firstStepHintSentence(
                                                    firstStepHintOf(level, build),
                                                    level,
                                                    build,
                                                    language,
                                                )
                                            },
                                        studio = true,
                                        shown = hints,
                                        onMore = {
                                            hints++
                                            if (hints >= STUDIO_HINT) ghostOn = true
                                        },
                                        onCopy = {
                                            commit(studio)
                                            ghostOn = false
                                            helpOpen = false
                                        },
                                        onClose = { helpOpen = false },
                                        askWhy =
                                            coach?.takeIf { coachAnswers }?.let { slot ->
                                                failedNow?.let { (tried, test) -> { slot(tried, test) { lit = it } } }
                                            },
                                        modifier = Modifier.align(Alignment.TopEnd).padding(Spacing.Sm),
                                    )
                                }
                                if (idleShown && !helpOpen && !playing) {
                                    SeniorIdleBubble(
                                        onOpen = {
                                            idleShown = false
                                            helpOpen = true
                                        },
                                        onDismiss = { idleShown = false },
                                        still = reducedMotion,
                                        modifier = Modifier.align(Alignment.TopEnd).padding(Spacing.Sm),
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                                modifier =
                                    Modifier.fillMaxWidth().padding(
                                        start = Spacing.Sm,
                                        end = Spacing.Sm,
                                        bottom = Spacing.Xs,
                                    ),
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    val playedStep = playback?.step(step)
                                    if (guideLine != null) {
                                        // In the tutorial its line stands for the how-to, with the way out beside it.
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
                                            modifier =
                                                Modifier
                                                    .widthIn(max = STATUS_WIDTH)
                                                    .signboard()
                                                    .padding(
                                                        start = Spacing.Sm,
                                                        end = Spacing.Xxs,
                                                        top = Spacing.Xxs,
                                                        bottom = Spacing.Xxs,
                                                    ),
                                        ) {
                                            // A step that waited too long says so: "Try this:", marked like a coin.
                                            if (nudged && !playing) {
                                                Text(
                                                    stringResource(Res.string.game_tutorial_try_this),
                                                    style = GameType.button(),
                                                    color = colors.ink,
                                                    modifier =
                                                        Modifier
                                                            .testTag(TUTORIAL_NUDGE_TAG)
                                                            .clip(ButtonShape)
                                                            .background(colors.coin)
                                                            .padding(horizontal = Spacing.Xs, vertical = Spacing.Xxs),
                                                )
                                            }
                                            Text(
                                                guideLine,
                                                style = GameType.body(),
                                                color = colors.signText,
                                                modifier = Modifier.weight(1f, fill = false).testTag(TUTORIAL_LINE_TAG),
                                            )
                                            QuietButton(
                                                text = stringResource(Res.string.game_tutorial_skip),
                                                onClick = onSkipGuide,
                                                contentColor = colors.signTextSoft,
                                                modifier = Modifier.testTag(TUTORIAL_SKIP_TAG),
                                            )
                                        }
                                    }
                                    val told = refusal != null || gaps.isNotEmpty() || wrongView != null
                                    val words =
                                        when {
                                            playing && playedStep != null -> {
                                                phaseWords(playedStep)
                                            }

                                            refusal == EditRefusal.OVER_BUDGET && dear != null -> {
                                                val check = dear!!
                                                stringResource(
                                                    Res.string.game_refusal_coins_short,
                                                    check.price,
                                                    check.left,
                                                )
                                            }

                                            refusal != null -> {
                                                refusal!!.sentence(kindOf(tool))
                                            }

                                            gaps.isNotEmpty() -> {
                                                buildingGapSentence(gaps.first(), level, build, language)
                                            }

                                            wrongView == BuildingTool.Brace -> {
                                                stringResource(Res.string.game_building_brace_hint)
                                            }

                                            wrongView is BuildingTool.Slab -> {
                                                stringResource(Res.string.game_building_slab_hint)
                                            }

                                            anchor != null -> {
                                                stringResource(Res.string.game_building_beam_from)
                                            }

                                            tool == BuildingTool.Brace || (!split && pane == BuildingPane.FRAME) -> {
                                                stringResource(Res.string.game_building_frame_hint)
                                            }

                                            // Before anything is built, the goal of the level; then how to build.
                                            guide == null && brief != null && build.parts.isEmpty() && !asked -> {
                                                brief
                                            }

                                            else -> {
                                                stringResource(Res.string.game_building_plan_hint)
                                            }
                                        }
                                    if (playing && playback != null && playedStep != null) {
                                        // While it plays: the loads as pictures, the one under way lit, and in words
                                        // unless the tutorial's line is already saying what to watch.
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
                                            modifier =
                                                Modifier
                                                    .widthIn(max = STATUS_WIDTH)
                                                    .signboard()
                                                    .padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
                                        ) {
                                            PhaseStrip(playback.marks, playback.markAt(step), words)
                                            if (guideLine == null) {
                                                Text(
                                                    words,
                                                    style = GameType.body(),
                                                    color = colors.signText,
                                                    modifier = Modifier.testTag(BUILDING_STATUS_TAG),
                                                )
                                            }
                                        }
                                    } else if (guideLine == null || told) {
                                        Text(
                                            words,
                                            style = GameType.body(),
                                            color = if (refusal != null) colors.refused else colors.signText,
                                            modifier =
                                                Modifier
                                                    .widthIn(max = STATUS_WIDTH)
                                                    .testTag(BUILDING_STATUS_TAG)
                                                    .signboard()
                                                    .padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
                                        )
                                    }
                                    if (playing && playback != null) {
                                        // While it plays: how much larger it is drawn, and the way to the end.
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                                        ) {
                                            // Said only when it is so: at 1 the movement is drawn as the test found it.
                                            if (playback.exaggeration > 1) {
                                                Text(
                                                    stringResource(Res.string.game_exaggerated, playback.exaggeration),
                                                    style = GameType.label(),
                                                    color = colors.signTextSoft,
                                                    modifier =
                                                        Modifier.weight(1f, fill = false).signboard().padding(
                                                            horizontal = Spacing.Sm,
                                                            vertical = Spacing.Xs,
                                                        ),
                                                )
                                            }
                                            GameButton(
                                                stringResource(Res.string.game_skip),
                                                { playing = false },
                                                Modifier.testTag(BUILDING_SKIP_TAG),
                                            )
                                        }
                                    } else {
                                        // Once the studio's solution was seen, it can be drawn faint or put away.
                                        if (studioSeen) {
                                            GameButton(
                                                stringResource(
                                                    if (ghostOn) {
                                                        Res.string.game_studio_ghost_hide
                                                    } else {
                                                        Res.string.game_studio_ghost_show
                                                    },
                                                ),
                                                { ghostOn = !ghostOn },
                                                Modifier.testTag(STUDIO_GHOST_TAG),
                                            )
                                        }
                                        BuildingToolRow(level, tool, cost, narrow) {
                                            tool = it
                                            anchor = null
                                            refusal = null
                                            wrongView = null
                                        }
                                    }
                                }
                                TestButton(
                                    stringResource(Res.string.game_test),
                                    enabled = !playing,
                                    onClick = {
                                        asked = true
                                        refusal = null
                                        // The result takes the help's place; "?" opens it again.
                                        helpOpen = false
                                        // Core's solver runs here, on the press, never while building.
                                        val tested = simulateBuilding(level, build).cappedAfterStudioHint(studioSeen)
                                        cappedRun = tested.takeIf { studioSeen }
                                        run = tested
                                        when (tested.outcome) {
                                            STANDS -> lastFailed = null
                                            RunOutcome.NOT_READY -> Unit
                                            else -> lastFailed = build to tested
                                        }
                                        if (tested.outcome != RunOutcome.NOT_READY) {
                                            feedback(SoundCue.TEST_START)
                                            onResult(tested)
                                            // The frame that worked hardest is shown, its hardest part chosen.
                                            tested.hardestLines.firstOrNull()?.let { line = it }
                                            selected = tested.hardestPartId
                                            // The test plays in the frame that matters; on a phone that is its tab.
                                            playing = !reducedMotion && tested.steps.isNotEmpty()
                                            if (!split && pane == BuildingPane.PLAN) pane = BuildingPane.FRAME
                                        }
                                    },
                                    big = !narrow,
                                    modifier = Modifier.tutorialTarget(TutorialTarget.Test),
                                )
                            }
                        }
                        if (!taken && story != null) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(colors.ink.copy(alpha = SCRIM))
                                    .verticalScroll(rememberScrollState())
                                    .padding(Spacing.Md),
                                contentAlignment = Alignment.Center,
                            ) {
                                ClientDialogue(story, level.id, { taken = true })
                            }
                        }
                        if (!welcomed && brief != null) {
                            // The tutorial's welcome: the firm's senior greets the player by name before the first step.
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(colors.ink.copy(alpha = SCRIM))
                                    .verticalScroll(rememberScrollState())
                                    .padding(Spacing.Md),
                                contentAlignment = Alignment.Center,
                            ) {
                                Welcome(title, brief) { welcomed = true }
                            }
                        }
                    }
                    GameNoticeLine()
                }
                if (guide != null && targets != null) {
                    // On a phone the hand works on the plan; the 3D step brings its own tab.
                    LaunchedEffect(guideStep) {
                        val inFrame =
                            guideStep is BuildingGuideStep.OpenFrame ||
                                (guideStep as? BuildingGuideStep.Place)?.inFrame == true
                        val onPlan = guideStep is BuildingGuideStep.Place || guideStep is BuildingGuideStep.Take
                        if (!split && inFrame) {
                            pane = BuildingPane.FRAME
                        } else if (!split && onPlan) {
                            pane = BuildingPane.PLAN
                        }
                    }
                    // A beam on the plan not yet begun is shown as a drag from column to column.
                    val drag = if (playing) null else guideDrag(guideStep, targets, grid, anchor)
                    val at =
                        when {
                            playing -> null
                            drag != null -> drag.second
                            else -> guidePoint(guideStep, targets, grid, anchor, shownLine)
                        }?.minus(rootAt)
                    BuildingGuideLayer(
                        line = null,
                        at = at,
                        still = reducedMotion,
                        onSkip = onSkipGuide,
                        top = GUIDE_TOP,
                        from = drag?.first?.minus(rootAt),
                        nudge = nudged,
                    )
                }
            }
        }
    }
}

/**
 * The sign at the top: the way back, the level's number and name with its goal as pictures under it,
 * and, on its own sign, the coins left counting to their new number over a bar of the budget; undo
 * and redo at the right.
 */
@Composable
private fun Header(
    level: BuildingLevel,
    numbered: Boolean,
    title: String,
    cost: Int,
    budget: Int,
    narrow: Boolean,
    onBack: () -> Unit,
    onChangeSetup: (() -> Unit)?,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onHelp: (() -> Unit)? = null,
    helpEnabled: Boolean = true,
) {
    val colors = gameColors()
    val over = cost > budget
    // The counter shows the coins left, as the line under the plan counts them when a part costs more.
    val leftWords = stringResource(Res.string.game_budget, budget - cost, budget)
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier = Modifier.fillMaxWidth().padding(Spacing.Sm),
    ) {
        Box(Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                modifier = Modifier.signboard().padding(horizontal = Spacing.Xs, vertical = Spacing.Xxs),
            ) {
                GameIconButton(stringResource(Res.string.game_back), GameIcon.BACK, onBack)
                Column(Modifier.weight(1f, fill = false).padding(end = Spacing.Xs)) {
                    if (numbered && level.number > 0) {
                        Text(
                            stringResource(Res.string.game_level_number, level.number),
                            style = GameType.label(),
                            color = colors.signTextSoft,
                        )
                    }
                    Text(
                        title,
                        style = if (narrow) GameType.number() else GameType.title(),
                        color = colors.signText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    GoalStrip(
                        people = level.loads.any { it.people > 0.0 },
                        wind = level.wind > 0.0,
                        quake = level.shake > 0.0,
                        open = level.keepOpen.isNotEmpty(),
                        sway = level.swayLimit != null,
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
            // A free site counts no coins: it says what it is, and offers to change the building or its test.
            if (!level.scored) {
                Text(
                    stringResource(Res.string.free_site_sign),
                    style = GameType.label(),
                    color = colors.signText,
                    modifier =
                        Modifier
                            .testTag(BUILDING_FREE_TAG)
                            .signboard()
                            .padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
                )
                onChangeSetup?.let {
                    GameButton(
                        stringResource(Res.string.free_change),
                        it,
                        Modifier.testTag(BUILDING_CHANGE_SETUP_TAG),
                    )
                }
            }
            // The coins left count down and up to their new number, over a purse bar that empties as they go.
            if (level.scored) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
                    modifier =
                        Modifier
                            .testTag(BUILDING_BUDGET_TAG)
                            .semantics(mergeDescendants = true) { contentDescription = leftWords }
                            .signboard()
                            .padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
                ) {
                    val shown by animateIntAsState(budget - cost, tween(COIN_TICK_MILLIS))
                    PriceTag(
                        stringResource(Res.string.game_coins_left, shown),
                        color = if (over) colors.refused else colors.signText,
                        style = GameType.number(),
                        coin = 16.dp,
                    )
                    val left = ((budget - cost).toFloat() / budget.coerceAtLeast(1)).coerceIn(0f, 1f)
                    Box(
                        Modifier
                            .width(if (narrow) BUDGET_BAR_NARROW else BUDGET_BAR)
                            .height(6.dp)
                            .clip(RoundShape)
                            .background(if (over) colors.refused else colors.signTextSoft.copy(alpha = BAR_BACK)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(left)
                                .height(6.dp)
                                .background(colors.coin),
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
            ) {
                // The senior's "?" beside undo and redo, where the hands already go.
                onHelp?.let { SeniorHelpButton(it, enabled = helpEnabled) }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
                    modifier = Modifier.testTag(BUILDING_HISTORY_TAG).signboard().padding(Spacing.Xxs),
                ) {
                    GameIconButton(stringResource(Res.string.board_undo), GameIcon.UNDO, onUndo, canUndo)
                    GameIconButton(stringResource(Res.string.board_redo), GameIcon.REDO, onRedo, canRedo)
                }
            }
        }
    }
}

internal const val BUILDING_BUDGET_TAG = "building-budget"
internal const val BUILDING_FREE_TAG = "building-free"
internal const val BUILDING_CHANGE_SETUP_TAG = "building-change-setup"
internal const val BUILDING_HISTORY_TAG = "building-history"
private const val COIN_TICK_MILLIS = 500
private const val SCRIM = 0.35f
private const val BAR_BACK = 0.25f
private val BUDGET_BAR = 120.dp
private val BUDGET_BAR_NARROW = 84.dp

/** On a phone: the plan, the frame of the chosen line, or the building in 3D when there is such a view. */
@Composable
private fun PaneTabs(
    pane: BuildingPane,
    lineName: String,
    solid: Boolean,
    onPane: (BuildingPane) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = modifier.selectableGroup()) {
        Chip(stringResource(Res.string.game_building_view_plan), pane == BuildingPane.PLAN, BUILDING_TAB_PLAN_TAG) {
            onPane(BuildingPane.PLAN)
        }
        Chip(
            stringResource(Res.string.game_building_view_frame, lineName),
            pane == BuildingPane.FRAME,
            BUILDING_TAB_FRAME_TAG,
        ) {
            onPane(BuildingPane.FRAME)
        }
        if (solid) {
            Chip(
                stringResource(Res.string.game_building_view_3d),
                pane == BuildingPane.THREE_D,
                BUILDING_TAB_3D_TAG,
                target = TutorialTarget.ThreeD,
            ) {
                onPane(BuildingPane.THREE_D)
            }
        }
    }
}

/** The lines of the plan, as on a drawing: numbers across, letters front to back. The chosen one's frame is shown. */
@Composable
private fun LinePicker(
    lines: List<FrameLine>,
    line: FrameLine,
    onLine: (FrameLine) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier =
            modifier
                .padding(vertical = Spacing.Xxs)
                .signboard()
                .selectableGroup()
                .padding(Spacing.Xxs),
    ) {
        Text(
            stringResource(Res.string.game_building_frames),
            style = GameType.label(),
            color = colors.signTextSoft,
            modifier = Modifier.padding(horizontal = Spacing.Xs),
        )
        // Letters first, as a drawing reads them, then numbers.
        for (each in lines.sortedBy { if (it.axis == Axis.Y) 0 else 1 }) {
            Chip(
                lineLabel(each),
                each == line,
                BUILDING_LINE_TAG + each.id,
                small = true,
                target = TutorialTarget.Line(each.id),
            ) {
                onLine(each)
            }
        }
    }
}

@Composable
private fun Chip(
    text: String,
    on: Boolean,
    tag: String,
    small: Boolean = false,
    target: TutorialTarget? = null,
    onClick: () -> Unit,
) {
    val colors = gameColors()
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .heightIn(min = if (small) SMALL_CHIP else CHIP)
                .widthIn(min = if (small) SMALL_CHIP else CHIP)
                .clip(ButtonShape)
                .background(if (on) colors.action else colors.button, ButtonShape)
                .border(if (on) 2.5.dp else 1.5.dp, colors.ink, ButtonShape)
                .testTag(tag)
                .then(if (target != null) Modifier.tutorialTarget(target) else Modifier)
                .selectable(selected = on, role = Role.Tab, onClick = onClick)
                .padding(horizontal = Spacing.Sm, vertical = Spacing.Xxs),
    ) {
        Text(text, style = GameType.button(), color = if (on) colors.actionText else colors.signText, maxLines = 1)
    }
}

/**
 * The outcome of a test, as a game tells it: a banner, the client's reaction (or core's sentence
 * where there is no client), the stars of a scored level, any twist core noticed, what the level
 * showed, and big buttons. Core's sentence, the hint and the coach wait behind "Why?".
 */
@Composable
private fun ResultCard(
    run: BuildingRun,
    words: String,
    twists: List<String>,
    budget: Int,
    scored: Boolean,
    story: CommissionText?,
    seed: String,
    lesson: String?,
    hint: String?,
    onNext: (() -> Unit)?,
    nextLabel: String?,
    pop: Boolean,
    coach: (@Composable () -> Unit)?,
    onKeepBuilding: () -> Unit,
    modifier: Modifier = Modifier,
    // The senior's hints after a failure, or the studio's solution after a pass (see BuildingHelp).
    help: (@Composable () -> Unit)? = null,
) {
    val colors = gameColors()
    val won = run.outcome == RunOutcome.STANDS
    var why by remember(run) { mutableStateOf(false) }
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier =
            modifier
                .widthIn(max = RESULT_WIDTH)
                .testTag(BUILDING_RESULT_TAG)
                .signboard()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.Md),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(ButtonShape)
                    .background(if (won) colors.coin else colors.ink)
                    .padding(vertical = Spacing.Xs),
        ) {
            Text(
                stringResource(
                    when (run.outcome) {
                        RunOutcome.STANDS -> Res.string.game_result_stands
                        RunOutcome.SWAYS_TOO_FAR -> Res.string.game_result_sways
                        RunOutcome.COLLAPSES, RunOutcome.NOT_READY -> Res.string.game_result_collapses
                    },
                ),
                style = GameType.title(),
                color = if (won) colors.signText else colors.sign,
            )
        }
        if (story !=
            null
        ) {
            ClientReaction(story, seed, stood = won)
        } else {
            Text(words, style = GameType.body(), color = colors.signText)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md, Alignment.CenterHorizontally),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (won && scored) Stars(run.stars, size = 36.dp, pop = pop)
            // A free site counts no coins.
            if (scored) {
                PriceTag(
                    stringResource(Res.string.game_built_for, run.cost, budget),
                    color = colors.signTextSoft,
                )
            }
        }
        if (won && lesson != null) LearnedRibbon(lesson)
        if (won && onNext != null) {
            GameButton(
                nextLabel ?: stringResource(Res.string.game_next),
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
        help?.invoke()
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            GameButton(
                stringResource(if (why) Res.string.game_why_close else Res.string.game_why),
                { why = !why },
                Modifier.weight(1f).testTag(GAME_WHY_TAG),
            )
            if (won && onNext != null) {
                GameButton(stringResource(Res.string.game_keep_building), onKeepBuilding, Modifier.weight(1f))
            }
        }
        // A twist is only ever told, never tested: core's own words, the first under the buttons, the rest behind Why.
        twists.firstOrNull()?.let {
            Text(
                it,
                style = GameType.label(),
                color = colors.signTextSoft,
                modifier = Modifier.testTag(BUILDING_TWIST_TAG),
            )
        }
        if (why) {
            for (twist in twists.drop(1)) Text(twist, style = GameType.label(), color = colors.signTextSoft)
            if (story != null) Text(words, style = GameType.body(), color = colors.signText)
            if (!won && hint != null) NoteCard(stringResource(Res.string.game_hint_title), hint)
            if (coach != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    Mentor()
                    Column(Modifier.weight(1f)) { coach() }
                }
            }
        }
    }
}

/** The storeys on a column of chips, the top one highest, the ground at the bottom. */
@Composable
private fun StoreyPicker(
    storeys: Int,
    storey: Int,
    onStorey: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier =
            modifier
                .width(IntrinsicSize.Max)
                .signboard()
                .selectableGroup()
                .padding(Spacing.Xs),
    ) {
        Text(stringResource(Res.string.game_building_storeys), style = GameType.label(), color = colors.signTextSoft)
        for (s in (0 until storeys).reversed()) {
            val on = s == storey
            val name = storeyName(s)
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = CHIP)
                        .background(if (on) colors.action else colors.button, ButtonShape)
                        .border(if (on) 2.5.dp else 1.5.dp, colors.ink, ButtonShape)
                        .testTag(BUILDING_STOREY_TAG + s)
                        .semantics { contentDescription = name }
                        .selectable(selected = on, role = Role.RadioButton) { onStorey(s) },
            ) {
                // The storey by its number from the ground, as on the result and in the coach's words.
                Text(
                    name,
                    style = GameType.label(),
                    color = if (on) colors.actionText else colors.signText,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = Spacing.Xs),
                )
            }
        }
    }
}

/** [storey], counted from 0 at the ground, by its name: "Storey 1" for the ground storey. */
@Composable
private fun storeyName(storey: Int): String = stringResource(Res.string.game_building_storey, storey + 1)

/** The tray: every part the level offers, in plan or in a frame, and the tool that takes parts away. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuildingToolRow(
    level: BuildingLevel,
    tool: BuildingTool,
    spent: Int,
    narrow: Boolean,
    onTool: (BuildingTool) -> Unit,
) {
    val colors = gameColors()
    val left = level.budget - spent
    val tools =
        level.typesOf(PartKind.COLUMN).map { BuildingTool.Column(it) } +
            level.typesOf(PartKind.BEAM).map { BuildingTool.Beam(it) } +
            listOfNotNull(
                BuildingTool.Wall.takeIf { PartType.WALL in level.allowed },
                BuildingTool.Brace.takeIf { PartType.BRACE in level.allowed },
            ) +
            SlabType.entries.filter { it in level.slabs }.map { BuildingTool.Slab(it) }
    val pieces: @Composable (Dp) -> Unit = { width ->
        for (each in tools) {
            val name = each.name()
            val unit = each.unitPrice()
            ToolButton(
                name = name,
                // A free site counts no coins, so its parts show no price. The price is for each cell the part
                // covers, and says so: a long beam costs more than its number.
                price = stringResource(Res.string.game_price, unit).takeIf { level.scored },
                description =
                    stringResource(Res.string.game_tool_build, name) +
                        if (level.scored) ". " + stringResource(Res.string.game_price, unit) else "",
                selected = tool == each,
                width = width,
                roomy = !narrow,
                onClick = { onTool(each) },
                dear = unit > left,
                target = TutorialTarget.Tool(each.toString()),
            ) { toolSign(each, colors) }
        }
        val remove = stringResource(Res.string.game_tool_remove)
        ToolButton(
            remove,
            null,
            remove,
            tool == BuildingTool.Remove,
            width,
            !narrow,
            { onTool(BuildingTool.Remove) },
            target = TutorialTarget.Tool(BuildingTool.Remove.toString()),
        ) {
            val inset = size.minDimension * SIGN_INSET
            val far = Offset(size.width - inset, size.height - inset)
            drawLine(colors.refused, Offset(inset, inset), far, size.minDimension * SIGN_LINE, StrokeCap.Round)
            drawLine(
                colors.refused,
                Offset(far.x, inset),
                Offset(inset, far.y),
                size.minDimension * SIGN_LINE,
                StrokeCap.Round,
            )
        }
    }
    if (narrow) {
        // On a phone every piece is on the tray at once, in two rows.
        BoxWithConstraints(Modifier.fillMaxWidth().signboard().padding(Spacing.Xs)) {
            // As many to a row as fit without breaking their names, in as few rows as that allows.
            val count = tools.size + 1
            val fit = (maxWidth / LEAST_TOOL).toInt().coerceIn(1, count)
            val rows = (count + fit - 1) / fit
            val perRow = (count + rows - 1) / rows
            val width = (maxWidth - Spacing.Xxs * (perRow - 1)) / perRow - 1.dp
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
                verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
                maxItemsInEachRow = perRow,
                modifier = Modifier.selectableGroup(),
            ) { pieces(width) }
        }
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
            modifier =
                Modifier
                    .signboard()
                    .horizontalScroll(
                        rememberScrollState(),
                    ).selectableGroup()
                    .padding(Spacing.Xs),
        ) { pieces(TOOL) }
    }
}

@Composable
private fun BuildingTool.name(): String =
    when (this) {
        is BuildingTool.Column -> {
            type.label()
        }

        is BuildingTool.Beam -> {
            type.label()
        }

        BuildingTool.Wall -> {
            PartType.WALL.label()
        }

        BuildingTool.Brace -> {
            PartType.BRACE.label()
        }

        is BuildingTool.Slab -> {
            stringResource(
                if (type ==
                    SlabType.THIN_SLAB
                ) {
                    Res.string.game_building_slab_thin
                } else {
                    Res.string.game_building_slab_thick
                },
            )
        }

        BuildingTool.Remove -> {
            stringResource(Res.string.game_tool_remove)
        }
    }

private fun BuildingTool.unitPrice(): Int =
    when (this) {
        is BuildingTool.Column -> type.costPerUnit
        is BuildingTool.Beam -> type.costPerUnit
        BuildingTool.Wall -> PartType.WALL.costPerUnit
        BuildingTool.Brace -> PartType.BRACE.costPerUnit
        is BuildingTool.Slab -> type.costPerCell
        BuildingTool.Remove -> 0
    }

private fun kindOf(tool: BuildingTool): PartKind? =
    when (tool) {
        is BuildingTool.Column -> PartKind.COLUMN
        is BuildingTool.Beam -> PartKind.BEAM
        BuildingTool.Wall -> PartKind.WALL
        BuildingTool.Brace -> PartKind.BRACE
        is BuildingTool.Slab, BuildingTool.Remove -> null
    }

private fun DrawScope.toolSign(
    tool: BuildingTool,
    colors: GameColors,
) {
    when (tool) {
        is BuildingTool.Column -> {
            partSign(tool.type, colors)
        }

        is BuildingTool.Beam -> {
            partSign(tool.type, colors)
        }

        BuildingTool.Wall -> {
            partSign(PartType.WALL, colors)
        }

        BuildingTool.Brace -> {
            partSign(PartType.BRACE, colors)
        }

        is BuildingTool.Slab -> {
            // A slab seen from above, thicker for the thick one.
            val inset = size.minDimension * SLAB_INSET
            val drop = size.minDimension * if (tool.type == SlabType.THICK_SLAB) THICK_DROP else THIN_DROP
            val side = Size(size.width - inset * 2, size.height - inset * 2 - drop)
            drawRect(colors.ink, Offset(inset, inset + drop), side)
            drawRect(colors.slab, Offset(inset, inset), side)
            drawRect(colors.ink, Offset(inset, inset), side, style = Stroke(SLAB_EDGE))
        }

        BuildingTool.Remove -> {}
    }
}

private fun firstTool(level: BuildingLevel): BuildingTool =
    level.typesOf(PartKind.COLUMN).firstOrNull()?.let { BuildingTool.Column(it) }
        ?: level.typesOf(PartKind.BEAM).firstOrNull()?.let { BuildingTool.Beam(it) }
        ?: BuildingTool.Remove

private val NARROW = 600.dp
private val SPLIT = 900.dp
private const val PLAN_SHARE = 0.45f
private val TOOL = 82.dp
private val LEAST_TOOL = 76.dp
private val CHIP = 44.dp
private val SMALL_CHIP = 36.dp
private val STATUS_WIDTH = 520.dp
private val RESULT_WIDTH = 340.dp
private const val SIGN_INSET = 0.2f
private const val SIGN_LINE = 0.12f
private const val SLAB_INSET = 0.12f
private const val THICK_DROP = 0.14f
private const val THIN_DROP = 0.07f
private const val SLAB_EDGE = 1.5f

/** What loads the building at [step], and from which way a sideways load comes. */
@Composable
private fun phaseWords(step: BuildingRunStep): String {
    val phase =
        when (step.phase) {
            RunPhase.DEAD -> stringResource(Res.string.game_phase_weight)
            RunPhase.LIVE -> stringResource(Res.string.game_phase_live, step.phaseStep, step.phaseSteps)
            RunPhase.WIND -> stringResource(Res.string.game_phase_wind, step.phaseStep, step.phaseSteps)
            RunPhase.QUAKE -> stringResource(Res.string.game_phase_shake, step.phaseStep, step.phaseSteps)
        }
    val way =
        when (step.direction) {
            Axis.X -> stringResource(Res.string.game_building_along_x)
            Axis.Y -> stringResource(Res.string.game_building_along_y)
            null -> null
        }
    return if (way == null) phase else "$phase. $way"
}

/** Where [cell] of the plan is on the screen, or null while the plan is not shown. */
private fun planPoint(
    targets: Map<TutorialTarget, Rect>,
    grid: BuildingGrid,
    cell: Offset,
): Offset? {
    val plan = targets[TutorialTarget.Plan] ?: return null
    return plan.topLeft + planView(grid, plan.width, plan.height).cell(cell.x, cell.y)
}

/**
 * Where the hand of the tutorial drags for [step], on the screen: from one end of a beam to be drawn on
 * the plan to the other, while neither end is tapped yet. Null for any other step: it taps there.
 */
private fun guideDrag(
    step: BuildingGuideStep?,
    targets: Map<TutorialTarget, Rect>,
    grid: BuildingGrid,
    anchor: PlanNode?,
): Pair<Offset, Offset>? {
    val place = step as? BuildingGuideStep.Place ?: return null
    val beam = place.part as? BuildingPart.Beam ?: return null
    if (place.inFrame || anchor != null) return null
    val (a, b) = grid.beamEnds(beam)
    return (planPoint(targets, grid, a) ?: return null) to (planPoint(targets, grid, b) ?: return null)
}

/** Where the hand of the tutorial points for [step], on the screen, or null when it points at nothing. */
private fun guidePoint(
    step: BuildingGuideStep?,
    targets: Map<TutorialTarget, Rect>,
    grid: BuildingGrid,
    anchor: PlanNode?,
    frame: FrameLine,
): Offset? {
    fun onPlan(cell: Offset): Offset? = planPoint(targets, grid, cell)

    // A part in the frame of its line: a beam at the middle of its bay, at its floor; a wall or a brace
    // at the middle of its panel, where a tap puts a brace rising.
    fun onFrame(part: BuildingPart): Offset? {
        val stage = targets[TutorialTarget.Frame] ?: return null
        val along = grid.along(frame)
        val (bay, y) =
            when (part) {
                is BuildingPart.Beam -> part.bay to grid.heightOf(part.level).toFloat()
                is BuildingPart.Wall -> part.bay to (grid.heightOf(part.storey) + grid.storeys[part.storey] / 2f)
                is BuildingPart.Brace -> part.bay to (grid.heightOf(part.storey) + grid.storeys[part.storey] / 2f)
                else -> return null
            }
        val x = (along[bay] + along[bay + 1]) / 2f
        return stage.topLeft + elevationView(grid, frame, stage.width, stage.height).cell(x, y)
    }
    return when (step) {
        null -> {
            null
        }

        is BuildingGuideStep.Pick -> {
            targets[TutorialTarget.Tool(step.tool.toString())]?.center
        }

        is BuildingGuideStep.OpenFrame -> {
            targets[TutorialTarget.Line(step.frame.id)]?.center
        }

        is BuildingGuideStep.Place -> {
            val beam = step.part as? BuildingPart.Beam
            when {
                step.inFrame -> onFrame(step.part)
                beam != null -> onPlan(grid.beamPoint(beam, anchor))
                else -> onPlan(grid.pointOf(step.part))
            }
        }

        is BuildingGuideStep.Take -> {
            onPlan(grid.pointOf(step.part))
        }

        is BuildingGuideStep.Test -> {
            targets[TutorialTarget.Test]?.center
        }

        is BuildingGuideStep.KeepBuilding -> {
            targets[TutorialTarget.KeepBuilding]?.center
        }

        is BuildingGuideStep.Look3d -> {
            targets[TutorialTarget.ThreeD]?.center
        }

        is BuildingGuideStep.Finish -> {
            targets[TutorialTarget.Next]?.center
        }
    }
}

private val GUIDE_TOP = 64.dp

/** How long a step of the tutorial waits for the player before it is shown again, marked. */
internal const val TUTORIAL_NUDGE_MILLIS = 15_000L
internal const val TUTORIAL_NUDGE_TAG = "building-tutorial-nudge"

/** The tutorial's welcome card: the firm's senior, the day's title and its greeting, and the way in. */
@Composable
private fun Welcome(
    title: String,
    line: String,
    onStart: () -> Unit,
) {
    val colors = gameColors()
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier =
            Modifier
                .widthIn(max = WELCOME_WIDTH)
                .testTag(BUILDING_WELCOME_TAG)
                .signboard()
                .padding(Spacing.Lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            Mentor()
            Text(title, style = GameType.title(), color = colors.signText)
        }
        Text(line, style = GameType.body(), color = colors.signText)
        GameButton(stringResource(Res.string.game_story_start), onStart, Modifier.fillMaxWidth(), GameButtonKind.ACTION)
    }
}

internal const val BUILDING_WELCOME_TAG = "building-welcome"
private val WELCOME_WIDTH = 440.dp

/** True when [new] would take the place of [old]: the same kind in the same place, of another type. */
private fun swaps(
    old: BuildingPart,
    new: BuildingPart,
): Boolean =
    when {
        old is BuildingPart.Beam && new is BuildingPart.Beam -> {
            old.line == new.line && old.bay == new.bay &&
                old.level == new.level &&
                old.type != new.type
        }

        old is BuildingPart.Column && new is BuildingPart.Column -> {
            old.at == new.at && old.storey == new.storey &&
                old.type != new.type
        }

        else -> {
            false
        }
    }

/** The edits that add [beams], each taking the place of a beam of another type where there is one. */
private fun replacing(
    parts: List<BuildingPart>,
    beams: List<BuildingPart.Beam>,
): List<BuildingEdit> =
    beams.flatMap { beam ->
        val old = parts.firstOrNull { swaps(it, beam) }
        listOfNotNull(old?.let { BuildingEdit.Remove(it.id) }, BuildingEdit.Add(beam))
    }

private const val FLEE_MILLIS = 700
private const val FALL_MOST_SECONDS = 7f
private const val NANOS = 1_000_000_000f
private const val MILLIS = 1_000f

private const val GROUND_SHARE = 0.78f
private const val SCENE_CELLS = 12f
private const val GRASS_BAND = 0.12f
private const val HILL_SHIFT = 1.7f
