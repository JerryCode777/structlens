package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.BuildEdit
import io.github.jerrycode777.structlens.core.game.EditRefusal
import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GameRun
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
import io.github.jerrycode777.structlens.designsystem.BackButton
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.QuietButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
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
import io.github.jerrycode777.structlens.resources.game_hint_build
import io.github.jerrycode777.structlens.resources.game_hint_remove
import io.github.jerrycode777.structlens.resources.game_hint_show
import io.github.jerrycode777.structlens.resources.game_hint_title
import io.github.jerrycode777.structlens.resources.game_intro_start
import io.github.jerrycode777.structlens.resources.game_keep_building
import io.github.jerrycode777.structlens.resources.game_lesson_title
import io.github.jerrycode777.structlens.resources.game_level_number
import io.github.jerrycode777.structlens.resources.game_levels
import io.github.jerrycode777.structlens.resources.game_next
import io.github.jerrycode777.structlens.resources.game_phase_shake
import io.github.jerrycode777.structlens.resources.game_phase_weight
import io.github.jerrycode777.structlens.resources.game_price
import io.github.jerrycode777.structlens.resources.game_proposal_cost
import io.github.jerrycode777.structlens.resources.game_result_collapses
import io.github.jerrycode777.structlens.resources.game_result_cost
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
import org.jetbrains.compose.resources.stringResource

internal const val GAME_TEST_TAG = "game-test"
internal const val GAME_RESULT_TAG = "game-result"
internal const val GAME_STATUS_TAG = "game-status"
internal const val GAME_BUDGET_TAG = "game-budget"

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
 */
@Composable
fun GameLevelScreen(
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
) {
    var editor by remember(level.id) { mutableStateOf(GameEditorState(initialBuild)) }
    var tool by remember(level.id) { mutableStateOf<GameTool>(GameTool.Build(level.firstTool())) }
    var phase by remember(level.id) {
        mutableStateOf(if (brief != null && initialBuild.parts.isEmpty()) LevelPhase.INTRO else LevelPhase.BUILD)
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

    BoxWithConstraints(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        val narrow = maxWidth < NARROW_SITE
        // While a result is told, the structure is shown in what the card leaves free, not under it.
        val cardRight = with(LocalDensity.current) { (RESULT_CARD + Spacing.Sm).toPx() }
        val cardBottom = with(LocalDensity.current) { (RESULT_SHEET + Spacing.Sm).toPx() }
        LaunchedEffect(phase == LevelPhase.RESULT, narrow) {
            if (phase == LevelPhase.RESULT) {
                view.fitBeside(level, if (narrow) 0f else cardRight, if (narrow) cardBottom else 0f)
            } else {
                view.fitBeside(level, 0f, 0f)
            }
        }
        Column(Modifier.fillMaxSize()) {
            LevelHeader(level, title, build.cost, onBack)
            Box(Modifier.weight(1f).fillMaxWidth()) {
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
                    suggested = suggestion.filterIsInstance<BuildEdit.Add>().map { it.part },
                )
                when (phase) {
                    LevelPhase.INTRO -> {
                        // Beside the site, never over it: the level is seen while its task is read.
                        val dock = if (narrow) Alignment.BottomCenter else Alignment.BottomStart
                        IntroCard(level, title, brief.orEmpty(), Modifier.align(dock)) { phase = LevelPhase.BUILD }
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
                                if (suggestion.isNotEmpty() && proposal == null && refused == null) {
                                    stringResource(Res.string.game_suggestion) to false
                                } else {
                                    statusOf(tool, proposal, refused, gaps.firstOrNull()?.kind?.sentence())
                                },
                            canTest = gaps.isEmpty(),
                            onTest = { testing++ },
                            hasSuggestion = suggestion.isNotEmpty(),
                            onMakeSuggestion = {
                                // The player's own tap makes the change, as the ordinary edits it is made of:
                                // each goes through the rules of the level and each can be undone.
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
                                    // Back on the site with the same build, and the change drawn over it.
                                    suggestion = edits
                                    playback = null
                                    highlighted = emptySet()
                                    phase = LevelPhase.BUILD
                                },
                                modifier = Modifier.align(if (narrow) Alignment.BottomCenter else Alignment.CenterEnd),
                            )
                        }
                    }
                }
            }
            GameNoticeLine()
        }
    }
}

/** The first tool in hand: the first column the level offers, or whatever it offers first. */
private fun GameLevel.firstTool(): PartType =
    PartType.entries.firstOrNull { it in allowed && it.kind == PartKind.COLUMN }
        ?: PartType.entries.first { it in allowed }

/** The one line under the site while building: why the last thing was refused, what a drag would cost, or what to do. */
@Composable
private fun statusOf(
    tool: GameTool,
    proposal: Proposal?,
    refused: Pair<EditRefusal, PartKind?>?,
    gap: String?,
): Pair<String, Boolean> {
    val dragging = proposal?.refusal
    return when {
        dragging != null -> dragging.sentence(proposal.part.type.kind) to true
        proposal != null -> stringResource(Res.string.game_proposal_cost, proposal.part.cost) to false
        refused != null -> refused.first.sentence(refused.second) to true
        gap != null -> gap to false
        tool == GameTool.Remove -> stringResource(Res.string.game_hint_remove) to false
        else -> stringResource(Res.string.game_hint_build) to false
    }
}

/** The sentence every screen of the game carries, in the language of the app. */
@Composable
internal fun GameNoticeLine(modifier: Modifier = Modifier) {
    Text(
        text = gameNotice(LocalAppLanguage.current.content),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Xs),
    )
}

@Composable
private fun LevelHeader(
    level: GameLevel,
    title: String?,
    cost: Int,
    onBack: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val over = cost > level.budget
    val budget = stringResource(Res.string.game_budget, cost, level.budget)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
    ) {
        BackButton(stringResource(Res.string.back), onBack)
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.game_level_number, level.number),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
            )
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // The budget as a bar that fills, and the same in words for whoever does not see the bar.
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
            modifier =
                Modifier.testTag(GAME_BUDGET_TAG).semantics(mergeDescendants = true) {
                    contentDescription =
                        budget
                },
        ) {
            Text(
                text = "$cost / ${level.budget}",
                style = MaterialTheme.typography.titleMedium,
                color = if (over) StructLensTheme.palette.attention.accent else scheme.onSurface,
            )
            val spent = (cost.toFloat() / level.budget.coerceAtLeast(1)).coerceIn(0f, 1f)
            Box(
                Modifier
                    .width(BUDGET_BAR)
                    .height(6.dp)
                    .clip(StructLensShapes.Control)
                    .background(scheme.surfaceVariant),
            ) {
                Box(Modifier.fillMaxWidth(spent).height(6.dp).background(scheme.primary))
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
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier =
            modifier
                .padding(Spacing.Xl)
                .widthIn(max = 440.dp)
                .panel()
                .padding(Spacing.Xl),
    ) {
        Text(
            text = stringResource(Res.string.game_level_number, level.number),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (title != null) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
        }
        Text(brief, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        PrimaryButton(stringResource(Res.string.game_intro_start), onStart, Modifier.fillMaxWidth())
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
    status: Pair<String, Boolean>,
    canTest: Boolean,
    onTest: () -> Unit,
    hasSuggestion: Boolean,
    onMakeSuggestion: () -> Unit,
    onDismissSuggestion: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().padding(Spacing.Sm)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            ToolRow(level, tool, onTool, roomy = !narrow)
            if (narrow) HistoryGroup(level, editor, onEditor, view)
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
        ) {
            Text(
                text = status.first,
                style = MaterialTheme.typography.bodyMedium,
                color = if (status.second) StructLensTheme.palette.attention.content else scheme.onSurface,
                modifier =
                    Modifier
                        .testTag(
                            GAME_STATUS_TAG,
                        ).panel()
                        .padding(horizontal = Spacing.Md, vertical = Spacing.Xs),
            )
            if (hasSuggestion) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = Modifier.panel()) {
                    QuietButton(stringResource(Res.string.game_suggestion_make), onMakeSuggestion)
                    QuietButton(stringResource(Res.string.game_suggestion_dismiss), onDismissSuggestion)
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                if (!narrow) HistoryGroup(level, editor, onEditor, view)
                Box(Modifier.weight(1f))
                PrimaryButton(
                    text = stringResource(Res.string.game_test),
                    onClick = onTest,
                    enabled = canTest,
                    modifier =
                        Modifier
                            .testTag(
                                GAME_TEST_TAG,
                            ).then(if (narrow) Modifier.fillMaxWidth() else Modifier.widthIn(min = 160.dp)),
                )
            }
        }
    }
}

/** The parts the level offers and the tool that takes parts away, each with a drawn sign, its name and its price. */
@Composable
private fun ToolRow(
    level: GameLevel,
    tool: GameTool,
    onTool: (GameTool) -> Unit,
    roomy: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    Row(
        modifier =
            Modifier
                .panel()
                // Where a level offers more parts than fit, the end of the row fades: it slides.
                .drawWithCache {
                    val fade =
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, scheme.surface),
                            size.width - TOOL_FADE.toPx(),
                            size.width,
                        )
                    onDrawWithContent {
                        drawContent()
                        if (scroll.canScrollForward) drawRect(fade)
                    }
                }.horizontalScroll(scroll)
                .selectableGroup()
                .padding(Spacing.Xxs),
    ) {
        for (type in PartType.entries.filter { it in level.allowed }) {
            val name = type.label()
            ToolButton(
                name = name,
                // Where the tools are small the price is its number alone; the words are in the description.
                detail =
                    if (roomy) {
                        stringResource(
                            Res.string.game_price,
                            type.costPerUnit,
                        )
                    } else {
                        type.costPerUnit.toString()
                    },
                description =
                    stringResource(Res.string.game_tool_build, name) + ". " +
                        stringResource(Res.string.game_price, type.costPerUnit),
                selected = tool == GameTool.Build(type),
                roomy = roomy,
                onClick = { onTool(GameTool.Build(type)) },
            ) { colour -> partSign(type, colour, scheme.surface) }
        }
        val remove = stringResource(Res.string.game_tool_remove)
        ToolButton(remove, "", remove, tool == GameTool.Remove, roomy, { onTool(GameTool.Remove) }) { colour ->
            val inset = size.minDimension * SIGN_INSET
            drawLine(
                colour,
                Offset(inset, inset),
                Offset(size.width - inset, size.height - inset),
                size.minDimension * SIGN_LINE,
            )
            drawLine(
                colour,
                Offset(size.width - inset, inset),
                Offset(inset, size.height - inset),
                size.minDimension * SIGN_LINE,
            )
        }
    }
}

@Composable
private fun ToolButton(
    name: String,
    detail: String,
    description: String,
    selected: Boolean,
    roomy: Boolean,
    onClick: () -> Unit,
    sign: androidx.compose.ui.graphics.drawscope.DrawScope.(Color) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val colour = if (selected) scheme.onPrimaryContainer else scheme.onSurface
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Xxs, Alignment.CenterVertically),
        modifier =
            Modifier
                .width(if (roomy) ROOMY_TOOL else TOOL)
                .heightIn(min = if (roomy) ROOMY_TOOL else TOOL)
                .clip(StructLensShapes.Control)
                .background(if (selected) scheme.primaryContainer else Color.Transparent)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .semantics { contentDescription = description }
                .padding(vertical = Spacing.Xs, horizontal = Spacing.Xxs),
    ) {
        Canvas(Modifier.size(if (roomy) 28.dp else 22.dp)) { sign(colour) }
        Text(
            text = name,
            style = if (roomy) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelSmall,
            color = colour,
            maxLines = 2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (detail.isNotEmpty()) {
            Text(
                detail,
                style = MaterialTheme.typography.labelSmall,
                color = colour.copy(alpha = DETAIL_ALPHA),
                maxLines = 1,
            )
        }
    }
}

/** A small picture of a part of [type], for its tool. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.partSign(
    type: PartType,
    colour: Color,
    joint: Color,
) {
    val side = size.minDimension
    val inset = side * SIGN_INSET
    when (type.kind) {
        PartKind.COLUMN -> {
            drawBar(type, Offset(side / 2, side - inset), Offset(side / 2, inset), side, colour, joint)
        }

        PartKind.BEAM -> {
            drawBar(type, Offset(inset, side / 2), Offset(side - inset, side / 2), side, colour, joint)
        }

        PartKind.BRACE -> {
            drawBar(type, Offset(inset, side - inset), Offset(side - inset, inset), side * SIGN_BRACE, colour, joint)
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
                side,
                colour,
            )
        }
    }
}

/** Undo, redo, the zoom of the site, fit, and clear: the same quiet group, in the same order, as on the drawing board. */
@Composable
private fun HistoryGroup(
    level: GameLevel,
    editor: GameEditorState,
    onEditor: (GameEditorState) -> Unit,
    view: StageViewState,
) {
    val zoomOut = stringResource(Res.string.board_zoom_out)
    val zoomIn = stringResource(Res.string.board_zoom_in)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.panel().horizontalScroll(rememberScrollState()),
    ) {
        QuietButton(stringResource(Res.string.board_undo), { onEditor(editor.undone()) }, enabled = editor.canUndo)
        QuietButton(stringResource(Res.string.board_redo), { onEditor(editor.redone()) }, enabled = editor.canRedo)
        QuietButton(
            text = "−",
            onClick = { view.zoom(1 / ZOOM_STEP) },
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { contentDescription = zoomOut },
        )
        Text(
            text = "${view.zoomPercent}%",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        QuietButton(
            text = "+",
            onClick = { view.zoom(ZOOM_STEP) },
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { contentDescription = zoomIn },
        )
        QuietButton(stringResource(Res.string.board_fit), { view.fit(level) })
        QuietButton(
            stringResource(Res.string.board_clear),
            { onEditor(editor.cleared()) },
            enabled = editor.build.parts.isNotEmpty(),
        )
    }
}

/** While the film runs: what is being tested now, how much larger than solved the movement is drawn, and the way to its end. */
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
    val step = film.run.steps.getOrNull(film.step)
    val phase =
        if (step == null || step.phase == RunPhase.WEIGHT) {
            stringResource(Res.string.game_phase_weight)
        } else {
            stringResource(Res.string.game_phase_shake, step.loadStep, level.shakeSteps)
        }
    Box(Modifier.fillMaxSize().padding(Spacing.Sm)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
            modifier =
                Modifier
                    .align(
                        Alignment.TopStart,
                    ).panel()
                    .padding(horizontal = Spacing.Md, vertical = Spacing.Xs),
        ) {
            Text(phase, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            // Said only when it is so: at 1 the movement is drawn as the test found it.
            if (film.exaggeration > 1) {
                Text(
                    text = stringResource(Res.string.game_exaggerated, film.exaggeration),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        SecondaryButton(stringResource(Res.string.game_skip), onSkip, Modifier.align(Alignment.BottomEnd))
    }
}

@Composable
private fun ResultCard(
    level: GameLevel,
    build: GameBuild,
    run: GameRun,
    fell: Boolean,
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
) {
    val scheme = MaterialTheme.colorScheme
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
                .padding(Spacing.Sm)
                .then(if (narrow) Modifier.fillMaxWidth().heightIn(max = RESULT_SHEET) else Modifier.width(RESULT_CARD))
                .testTag(GAME_RESULT_TAG)
                .panel()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.Lg),
    ) {
        Text(headline, style = MaterialTheme.typography.headlineSmall, color = scheme.onSurface)
        if (run.outcome == RunOutcome.STANDS) Stars(run.stars)
        // How the test went, in the game's own words: what broke first, how, and how it ended.
        Text(
            text = runSentence(level, build, run, LocalAppLanguage.current.content),
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurface,
        )
        Text(
            text = stringResource(Res.string.game_result_cost, run.cost, level.budget),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
        )
        if (fell) {
            Text(
                text = stringResource(Res.string.game_fall_note),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        val won = run.outcome == RunOutcome.STANDS
        if (won && lesson != null) {
            // What the level was about, once the player has done it.
            NoteCard(stringResource(Res.string.game_lesson_title), lesson)
        }
        if (!won && hint != null) {
            // The game's own hint comes before any coach: it is offered, and shown when asked for.
            var shown by remember(run) { mutableStateOf(false) }
            if (shown) {
                NoteCard(stringResource(Res.string.game_hint_title), hint)
            } else {
                SecondaryButton(stringResource(Res.string.game_hint_show), { shown = true }, Modifier.fillMaxWidth())
            }
        }
        coach?.invoke(build, run, onHighlight, onPropose)
        if (won && onNext != null) PrimaryButton(stringResource(Res.string.game_next), onNext, Modifier.fillMaxWidth())
        if (won && onNext != null) {
            SecondaryButton(stringResource(Res.string.game_keep_building), onKeepBuilding, Modifier.fillMaxWidth())
        } else {
            PrimaryButton(stringResource(Res.string.game_keep_building), onKeepBuilding, Modifier.fillMaxWidth())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            QuietButton(stringResource(Res.string.game_watch_again), onWatchAgain)
            QuietButton(stringResource(Res.string.game_levels), onLevels)
        }
    }
}

/** A short text of the game under its own heading, set apart from what the test and the coach say. */
@Composable
private fun NoteCard(
    heading: String,
    text: String,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(StructLensShapes.Control)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(Spacing.Md),
    ) {
        Text(heading, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Three stars, [earned] of them filled, and the same in words. */
@Composable
internal fun Stars(
    earned: Int,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
) {
    val words = stringResource(Res.string.game_stars, earned)
    val filled = StructLensTheme.palette.caution.accent
    val empty = MaterialTheme.colorScheme.outlineVariant
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = words },
    ) {
        repeat(MOST_STARS) { index ->
            Canvas(Modifier.size(size)) {
                drawPath(
                    starPath(this.size.minDimension),
                    if (index <
                        earned
                    ) {
                        filled
                    } else {
                        empty
                    },
                )
            }
        }
    }
}

private fun starPath(side: Float): Path {
    val path = Path()
    val centre = side / 2
    for (i in 0 until STAR_POINTS * 2) {
        val radius = if (i % 2 == 0) centre else centre * STAR_INNER
        val angle = kotlin.math.PI * i / STAR_POINTS - kotlin.math.PI / 2
        val x = centre + radius * kotlin.math.cos(angle).toFloat()
        val y = centre + radius * kotlin.math.sin(angle).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

@Composable
internal fun Modifier.panel(): Modifier =
    this
        .clip(StructLensShapes.Card)
        .background(MaterialTheme.colorScheme.surface.copy(alpha = PANEL_ALPHA))
        .border(Dimens.Hairline, MaterialTheme.colorScheme.outlineVariant, StructLensShapes.Card)

private val NARROW_SITE = 520.dp
private val TOOL = 68.dp
private val TOOL_FADE = 28.dp
private val ROOMY_TOOL = 84.dp
private val BUDGET_BAR = 96.dp
private val RESULT_CARD = 340.dp
private val RESULT_SHEET = 360.dp
private const val ZOOM_STEP = 1.26f
private const val PANEL_ALPHA = 0.94f
private const val DETAIL_ALPHA = 0.7f
private const val SIGN_INSET = 0.16f
private const val SIGN_LINE = 0.1f
private const val SIGN_BRACE = 1.6f
private const val NANOS_IN_MILLI = 1_000_000f
private const val LONGEST_FRAME_MILLIS = 50f
private const val MOST_STARS = 3
private const val STAR_POINTS = 5
private const val STAR_INNER = 0.42f
