package io.github.jerrycode777.structlens.features.game.coach

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.coach.CoachTest
import io.github.jerrycode777.structlens.core.coach.GameChange
import io.github.jerrycode777.structlens.core.coach.GameCoach
import io.github.jerrycode777.structlens.core.coach.GameCoachOutcome
import io.github.jerrycode777.structlens.core.coach.GameHintKind
import io.github.jerrycode777.structlens.core.coach.coachTestOf
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildEdit
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingRun
import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GameRun
import io.github.jerrycode777.structlens.core.game.partName
import io.github.jerrycode777.structlens.designsystem.QuietButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.game.GameButton
import io.github.jerrycode777.structlens.features.game.GameButtonKind
import io.github.jerrycode777.structlens.features.game.GameType
import io.github.jerrycode777.structlens.features.game.SignShape
import io.github.jerrycode777.structlens.features.game.gameColors
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.free_open_settings
import io.github.jerrycode777.structlens.resources.game_coach_ask
import io.github.jerrycode777.structlens.resources.game_coach_ask_again
import io.github.jerrycode777.structlens.resources.game_coach_asking
import io.github.jerrycode777.structlens.resources.game_coach_change_add
import io.github.jerrycode777.structlens.resources.game_coach_change_remove
import io.github.jerrycode777.structlens.resources.game_coach_change_show
import io.github.jerrycode777.structlens.resources.game_coach_change_title
import io.github.jerrycode777.structlens.resources.game_coach_change_unknown
import io.github.jerrycode777.structlens.resources.game_coach_consent
import io.github.jerrycode777.structlens.resources.game_coach_consent_short
import io.github.jerrycode777.structlens.resources.game_coach_failed
import io.github.jerrycode777.structlens.resources.game_coach_from_ai
import io.github.jerrycode777.structlens.resources.game_coach_from_ai_note
import io.github.jerrycode777.structlens.resources.game_coach_from_test
import io.github.jerrycode777.structlens.resources.game_coach_from_test_note
import io.github.jerrycode777.structlens.resources.game_coach_kind_happened
import io.github.jerrycode777.structlens.resources.game_coach_kind_look
import io.github.jerrycode777.structlens.resources.game_coach_kind_try
import io.github.jerrycode777.structlens.resources.game_coach_limit
import io.github.jerrycode777.structlens.resources.game_coach_more
import io.github.jerrycode777.structlens.resources.game_coach_no_key
import io.github.jerrycode777.structlens.resources.game_coach_scripted
import io.github.jerrycode777.structlens.resources.game_coach_shows_parts
import io.github.jerrycode777.structlens.resources.game_coach_story
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

internal const val GAME_COACH_TAG = "game-coach"
internal const val GAME_COACH_MORE_TAG = "game-coach-more"

/** The tag of a sentence card: "game-coach-test-0", "game-coach-ai-1", "game-coach-story-0". */
internal const val GAME_COACH_CARD_TAG = "game-coach-"

/**
 * What the game says about one test, for the result screen to place where it likes.
 *
 * First the game's own reading of the test, written from the engine's record with no model: it is
 * there at once and whether or not an AI is set up. Under it, when the player asks, the AI coach's
 * hints and its story of the test, each checked against that same record before it is shown. The two
 * are headed for what they are, so nothing written by the game reads as an AI's answer and nothing
 * from a scripted agent reads as a live one. Neither decides anything: the engine tested the
 * structure, and the next test decides about the next one.
 *
 * Tapping a sentence hands the ids of the parts it is about to [onHighlight]; tapping it again, or a
 * new test, hands back an empty set.
 *
 * With [onPropose] the coach may also put one change to the build before the player. The panel says
 * what the change is in the game's own words, that the coach does not know whether it will hold, and
 * offers to show it on the board. It applies nothing: the player makes the change, or not, with an
 * ordinary edit, and the next test decides.
 *
 * Asking sends the level, the structure and the test to the provider, and nothing else; the line
 * beside the button says so, and pressing it is the player's agreement. The coach may be asked
 * [MAX_ASKS] times about one test.
 *
 * @param coach asks the model; null when no AI is set up. The panel then says an AI coach exists,
 *   offers the way to the settings when [onOpenSettings] is given, and is complete without it.
 * @param onPropose shows a change the coach puts forward on the board, as the ordinary edits it is
 *   made of (a swap is a removal and then an addition), for the player to make or not. Null where
 *   the board cannot show one: the coach is then not asked for a change, and none is shown.
 * @param headed false to leave out the heading of the game's own reading, where the screen around
 *   the panel already shows who is talking. The AI coach's part keeps its heading always, so that
 *   nothing written by the game, or by a scripted agent, reads as a live AI answer.
 * @param collapsed true to show only the first sentence of the game's own reading, with "More" for
 *   the rest, where the panel shares a small card. The AI coach's part is not folded.
 * @param startWith what the coach is taken to have answered already, for tests and still pictures.
 */
@Composable
fun GameCoachPanel(
    level: GameLevel,
    build: GameBuild,
    run: GameRun,
    coach: GameCoach?,
    onHighlight: (Set<String>) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: (() -> Unit)? = null,
    startWith: GameCoachOutcome? = null,
    onPropose: ((List<BuildEdit>) -> Unit)? = null,
    collapsed: Boolean = false,
    headed: Boolean = true,
) {
    val test = remember(level, build, run) { coachTestOf(level, build, run) }
    val language = LocalAppLanguage.current.content
    CoachPanel(
        run = run,
        test = test,
        coach = coach,
        ask = { offerChange ->
            // A change is asked for only where the board can show one.
            coach?.advise(level, build, run, ownerAgreedToShare = true, offerChange = offerChange && onPropose != null)
        },
        changeCard =
            onPropose?.let { propose ->
                { change -> ChangeCard(level, build, change, language) { propose(change.edits) } }
            },
        onHighlight = onHighlight,
        modifier = modifier,
        onOpenSettings = onOpenSettings,
        startWith = startWith,
        collapsed = collapsed,
        headed = headed,
    )
}

/**
 * The coach's panel for a test of a whole building: the same panel, with the building's own reading
 * and the building's words in the model's data. The coach proposes no change here: a building's
 * changes are made in its plan and elevations.
 */
@Composable
fun GameBuildingCoachPanel(
    level: BuildingLevel,
    build: BuildingBuild,
    run: BuildingRun,
    coach: GameCoach?,
    onHighlight: (Set<String>) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: (() -> Unit)? = null,
    startWith: GameCoachOutcome? = null,
    collapsed: Boolean = false,
    headed: Boolean = true,
) {
    val test = remember(level, build, run) { coachTestOf(level, build, run) }
    CoachPanel(
        run = run,
        test = test,
        coach = coach,
        ask = { coach?.advise(level, build, run, ownerAgreedToShare = true) },
        changeCard = null,
        onHighlight = onHighlight,
        modifier = modifier,
        onOpenSettings = onOpenSettings,
        startWith = startWith,
        collapsed = collapsed,
        headed = headed,
    )
}

/**
 * The panel itself, for a [test] of either kind. [run] is the run it is about, so that a new test
 * starts afresh; [ask] asks the coach, offering a change when the caller can show one ([changeCard]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoachPanel(
    run: Any,
    test: CoachTest,
    coach: GameCoach?,
    ask: suspend (offerChange: Boolean) -> GameCoachOutcome?,
    changeCard: (@Composable (GameChange) -> Unit)?,
    onHighlight: (Set<String>) -> Unit,
    modifier: Modifier,
    onOpenSettings: (() -> Unit)?,
    startWith: GameCoachOutcome?,
    collapsed: Boolean,
    headed: Boolean,
) {
    // The long sentence of what is sent, shown when the player asks for it.
    var consentOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Folded, only the first sentence of the game's own reading shows until the player asks for more.
    var unfolded by remember(run) { mutableStateOf(false) }
    val language = LocalAppLanguage.current.content
    var outcome by remember(run) { mutableStateOf(startWith) }
    var busy by remember(run) { mutableStateOf(false) }
    var asked by remember(run) { mutableStateOf(0) }
    var selected by remember(run) { mutableStateOf<String?>(null) }
    // A new test starts with nothing lit up.
    LaunchedEffect(run) { onHighlight(emptySet()) }

    fun select(
        key: String,
        parts: List<String>,
    ) {
        selected = if (selected == key) null else key
        onHighlight(if (selected == null) emptySet() else parts.toSet())
    }

    val reading = remember(test, language) { test.reading(language) }
    val advice = outcome as? GameCoachOutcome.Advice
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier = modifier.fillMaxWidth().testTag(GAME_COACH_TAG),
    ) {
        Section(
            title = stringResource(Res.string.game_coach_from_test).takeIf { headed },
            note = stringResource(Res.string.game_coach_from_test_note).takeIf { headed },
        ) {
            val shownHints = if (collapsed && !unfolded) reading.hints.take(1) else reading.hints
            shownHints.forEachIndexed { index, hint ->
                val key = "test-$index"
                Sentence(key, hint.kind.label(), hint.text, hint.partIds, selected == key) { select(key, hint.partIds) }
            }
            if (shownHints.size < reading.hints.size) {
                QuietButton(
                    text = stringResource(Res.string.game_coach_more),
                    onClick = { unfolded = true },
                    modifier = Modifier.testTag(GAME_COACH_MORE_TAG),
                )
            }
        }
        if (advice != null) {
            Section(
                title = stringResource(Res.string.game_coach_from_ai),
                note = stringResource(Res.string.game_coach_from_ai_note),
                // A scripted agent's words are never shown as a live answer.
                label = if (advice.isSynthetic) stringResource(Res.string.game_coach_scripted) else null,
            ) {
                advice.coaching.hints.forEachIndexed { index, hint ->
                    val key = "ai-$index"
                    Sentence(key, hint.kind.label(), hint.text, hint.partIds, selected == key) {
                        select(key, hint.partIds)
                    }
                }
                if (advice.coaching.story.isNotEmpty()) {
                    Text(
                        text = stringResource(Res.string.game_coach_story),
                        style = GameType.button(),
                        color = gameColors().signText,
                        modifier = Modifier.padding(top = Spacing.Sm),
                    )
                    advice.coaching.story.forEachIndexed { index, step ->
                        val key = "story-$index"
                        Sentence(key, null, step.text, step.partIds, selected == key) { select(key, step.partIds) }
                    }
                }
                val change = advice.change
                if (change != null && changeCard != null) changeCard(change)
            }
        }
        if (outcome is GameCoachOutcome.Failed && !busy) {
            Text(
                text = stringResource(Res.string.game_coach_failed),
                style = GameType.body(),
                color = gameColors().refused,
            )
        }
        // A build that was not tested has no record to read: what is missing is said by the game.
        val testable = test.tested
        if (coach == null) {
            Text(
                text = stringResource(Res.string.game_coach_no_key),
                style = GameType.label(),
                color = gameColors().signTextSoft,
            )
            if (onOpenSettings != null) GameButton(stringResource(Res.string.free_open_settings), onOpenSettings)
        } else if (testable) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                val ask = {
                    busy = true
                    asked++
                    scope.launch {
                        try {
                            // Pressing the button, with the line beside it, is the agreement to send this test.
                            outcome = ask(changeCard != null) ?: outcome
                            selected = null
                            onHighlight(emptySet())
                        } finally {
                            busy = false
                        }
                    }
                    Unit
                }
                val canAsk = !busy && asked < MAX_ASKS
                // The game's own slab buttons: coral for the first question, plain after it.
                if (advice == null) {
                    GameButton(
                        stringResource(Res.string.game_coach_ask),
                        ask,
                        enabled = canAsk,
                        kind = GameButtonKind.ACTION,
                    )
                } else {
                    GameButton(stringResource(Res.string.game_coach_ask_again), ask, enabled = canAsk)
                }
                if (busy) {
                    Text(
                        stringResource(Res.string.game_coach_asking),
                        style = GameType.body(),
                        color = gameColors().signText,
                    )
                }
            }
            if (asked >= MAX_ASKS && !busy) {
                Line(stringResource(Res.string.game_coach_limit, MAX_ASKS))
            } else if (coach.isLive) {
                // What is sent, in one short sentence; the whole of it on "More". Pressing the button is the agreement.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
                ) {
                    Line(
                        stringResource(
                            if (consentOpen) Res.string.game_coach_consent else Res.string.game_coach_consent_short,
                        ),
                        Modifier.weight(1f, fill = false),
                    )
                    if (!consentOpen) {
                        QuietButton(
                            text = stringResource(Res.string.game_coach_more),
                            onClick = { consentOpen = true },
                            modifier = Modifier.testTag(GAME_COACH_CONSENT_MORE_TAG),
                        )
                    }
                }
            } else {
                Line(stringResource(Res.string.game_coach_scripted))
            }
        }
    }
}

/** A small line under the coach's button. */
@Composable
private fun Line(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = GameType.label(),
        color = gameColors().signTextSoft,
        modifier = modifier,
    )
}

internal const val GAME_COACH_CONSENT_MORE_TAG = "game-coach-consent-more"

/** How many times the coach may be asked about one test. Each is a request the player pays for. */
const val MAX_ASKS = 3

@Composable
private fun Section(
    title: String?,
    note: String?,
    label: String? = null,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        if (label != null) {
            Text(label, style = GameType.label(), color = gameColors().actionSide)
        }
        if (title != null || note != null) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                if (title != null) Text(title, style = GameType.button(), color = gameColors().signText)
                if (note != null) {
                    Text(
                        note,
                        style = GameType.label(),
                        color = gameColors().signTextSoft,
                    )
                }
            }
        }
        content()
    }
}

/**
 * A card of the coach's panel in the game's look: white on the cream sign it stands on, outlined in
 * the game's ink. The one that is selected is outlined in coral, thicker, so it reads without colour too.
 */
@Composable
private fun GamePanelCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = gameColors()
    Box(
        modifier
            .clip(SignShape)
            .background(colors.button)
            .border(
                if (highlighted) SELECTED_EDGE else CARD_EDGE,
                if (highlighted) colors.action else colors.ink,
                SignShape,
            ).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) { content() }
}

private val CARD_EDGE = 2.dp
private val SELECTED_EDGE = 3.5.dp

/** One sentence. With parts to point at it can be tapped, and it says so. */
@Composable
private fun Sentence(
    key: String,
    kind: String?,
    text: String,
    parts: List<String>,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val hint = stringResource(Res.string.game_coach_shows_parts)
    GamePanelCard(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(GAME_COACH_CARD_TAG + key)
                .semantics { this.selected = selected },
        highlighted = selected,
        onClick = onClick.takeIf { parts.isNotEmpty() },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
            modifier = Modifier.padding(Spacing.Md),
        ) {
            if (kind != null) {
                Text(kind, style = GameType.label(), color = gameColors().actionSide)
            }
            Text(text, style = GameType.body(), color = gameColors().signText)
            if (parts.isNotEmpty()) {
                Text(
                    hint,
                    style = GameType.label(),
                    color = gameColors().signTextSoft,
                )
            }
        }
    }
}

/**
 * A change the coach puts forward. What it is, is said by the app from the edits themselves; why, by
 * the coach; and that nobody knows yet whether it holds, by the app again.
 */
@Composable
private fun ChangeCard(
    level: GameLevel,
    build: GameBuild,
    change: GameChange,
    language: Language,
    onShow: () -> Unit,
) {
    GamePanelCard(modifier = Modifier.fillMaxWidth().testTag(GAME_COACH_CARD_TAG + "change")) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
            modifier = Modifier.padding(Spacing.Md),
        ) {
            Text(
                text = stringResource(Res.string.game_coach_change_title),
                style = GameType.label(),
                color = gameColors().actionSide,
            )
            change.edits.forEach { edit ->
                val words =
                    when (edit) {
                        is BuildEdit.Add -> {
                            stringResource(Res.string.game_coach_change_add, partName(level, edit.part, language))
                        }

                        is BuildEdit.Remove -> {
                            val part = build.parts.firstOrNull { it.id == edit.partId }
                            stringResource(
                                Res.string.game_coach_change_remove,
                                part?.let { partName(level, it, language) } ?: edit.partId,
                            )
                        }
                    }
                Text(words, style = GameType.body(), color = gameColors().signText)
            }
            Text(change.text, style = GameType.body(), color = gameColors().signText)
            Text(
                text = stringResource(Res.string.game_coach_change_unknown),
                style = GameType.label(),
                color = gameColors().signTextSoft,
            )
            GameButton(stringResource(Res.string.game_coach_change_show), onShow)
        }
    }
}

@Composable
private fun GameHintKind.label(): String =
    stringResource(
        when (this) {
            GameHintKind.WHAT_HAPPENED -> Res.string.game_coach_kind_happened
            GameHintKind.WHERE_TO_LOOK -> Res.string.game_coach_kind_look
            GameHintKind.WHAT_TO_TRY -> Res.string.game_coach_kind_try
        },
    )
