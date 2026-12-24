package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingRun
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.StudioComparison
import io.github.jerrycode777.structlens.core.game.compareWithStudio
import io.github.jerrycode777.structlens.core.game.costIn
import io.github.jerrycode777.structlens.core.game.ideaHint
import io.github.jerrycode777.structlens.core.game.placeHintOf
import io.github.jerrycode777.structlens.core.game.placeHintSentence
import io.github.jerrycode777.structlens.core.sound.SoundCue
import io.github.jerrycode777.structlens.designsystem.QuietButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.game.ButtonShape
import io.github.jerrycode777.structlens.features.game.GameButton
import io.github.jerrycode777.structlens.features.game.GameButtonKind
import io.github.jerrycode777.structlens.features.game.GameType
import io.github.jerrycode777.structlens.features.game.LocalGameSounds
import io.github.jerrycode777.structlens.features.game.Mentor
import io.github.jerrycode777.structlens.features.game.PriceTag
import io.github.jerrycode777.structlens.features.game.RoundShape
import io.github.jerrycode777.structlens.features.game.Stars
import io.github.jerrycode777.structlens.features.game.gameColors
import io.github.jerrycode777.structlens.features.game.signboard
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.game_help_ask_why
import io.github.jerrycode777.structlens.resources.game_help_ask_why_note
import io.github.jerrycode777.structlens.resources.game_help_button
import io.github.jerrycode777.structlens.resources.game_help_close
import io.github.jerrycode777.structlens.resources.game_help_idle
import io.github.jerrycode777.structlens.resources.game_help_idle_dismiss
import io.github.jerrycode777.structlens.resources.game_help_idle_open
import io.github.jerrycode777.structlens.resources.game_help_title
import io.github.jerrycode777.structlens.resources.game_hint_capped
import io.github.jerrycode777.structlens.resources.game_hint_copy
import io.github.jerrycode777.structlens.resources.game_hint_first_step
import io.github.jerrycode777.structlens.resources.game_hint_idea
import io.github.jerrycode777.structlens.resources.game_hint_more
import io.github.jerrycode777.structlens.resources.game_hint_offer
import io.github.jerrycode777.structlens.resources.game_hint_place
import io.github.jerrycode777.structlens.resources.game_hint_see_studio
import io.github.jerrycode777.structlens.resources.game_hint_studio
import io.github.jerrycode777.structlens.resources.game_hint_studio_body
import io.github.jerrycode777.structlens.resources.game_studio_cap_note
import io.github.jerrycode777.structlens.resources.game_studio_cheaper
import io.github.jerrycode777.structlens.resources.game_studio_costs
import io.github.jerrycode777.structlens.resources.game_studio_ghost_description
import io.github.jerrycode777.structlens.resources.game_studio_same
import io.github.jerrycode777.structlens.resources.game_studio_see
import io.github.jerrycode777.structlens.resources.game_studio_yours_cheaper
import org.jetbrains.compose.resources.stringResource

internal const val HINT_OFFER_TAG = "building-hint-offer"
internal const val HINT_IDEA_TAG = "building-hint-idea"
internal const val HINT_PLACE_TAG = "building-hint-place"
internal const val HINT_FIRST_STEP_TAG = "building-hint-first-step"
internal const val HELP_BUTTON_TAG = "building-help-button"
internal const val HELP_PANEL_TAG = "building-help-panel"
internal const val HELP_CLOSE_TAG = "building-help-close"
internal const val HELP_ASK_WHY_TAG = "building-help-ask-why"
internal const val HELP_IDLE_TAG = "building-help-idle"
internal const val HELP_IDLE_OPEN_TAG = "building-help-idle-open"
internal const val HELP_IDLE_DISMISS_TAG = "building-help-idle-dismiss"
internal const val HINT_STUDIO_TAG = "building-hint-studio"
internal const val HINT_COPY_TAG = "building-hint-copy"
internal const val HINT_CAPPED_TAG = "building-hint-capped"
internal const val STUDIO_SEE_TAG = "building-studio-see"
internal const val STUDIO_COMPARE_TAG = "building-studio-compare"
internal const val STUDIO_GHOST_TAG = "building-studio-ghost"

/** How many hints make the second one, the place, and the third one, the studio's solution, given. */
internal const val PLACE_HINT = 2
internal const val STUDIO_HINT = 3

/**
 * What the result of a test in a level of the campaign offers beside its buttons: after a failure the
 * senior's hints ([HintPanel]), after a pass the studio's solution to compare with ([StudioPanel]), and,
 * when [capped], the word that this visit gives at most one star.
 */
@Composable
internal fun BuildingHelp(
    level: BuildingLevel,
    build: BuildingBuild,
    run: BuildingRun,
    solution: BuildingBuild,
    hints: Int,
    studioOpen: Boolean,
    capped: Boolean,
    onMore: () -> Unit,
    onCopy: () -> Unit,
    onSee: () -> Unit,
) {
    val colors = gameColors()
    val language = LocalAppLanguage.current.content
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = Modifier.fillMaxWidth()) {
        if (run.outcome == RunOutcome.STANDS) {
            if (capped) {
                Text(
                    stringResource(Res.string.game_hint_capped),
                    style = GameType.label(),
                    color = colors.signTextSoft,
                    modifier = Modifier.testTag(HINT_CAPPED_TAG),
                )
            }
            StudioPanel(yours = run.cost, studio = solution.costIn(level.grid), open = studioOpen, onSee = onSee)
        } else {
            val place =
                remember(level, build, run, language) {
                    placeHintOf(level, build, run)?.let { placeHintSentence(it, level, build, language) }
                }
            HintPanel(
                shown = hints,
                idea = remember(level, language) { ideaHint(level, language) },
                place = place,
                studio = true,
                onMore = onMore,
                onCopy = onCopy,
            )
        }
    }
}

/** The words a view's description gains while the studio's solution is drawn over it; empty otherwise. */
@Composable
internal fun ghostWords(shown: Boolean): String =
    if (shown) " " + stringResource(Res.string.game_studio_ghost_description) else ""

/**
 * The senior's hints after a failed test, each more concrete than the one before: the button offers
 * the next one, and every hint given so far stays in view, the newest last. [shown] is how many have
 * been given on this visit; [place] is hint 2 for this test, null when there is none; [studio] tells
 * whether the level has a studio solution for hint 3, which [onCopy] puts in place of the build.
 */
@Composable
internal fun HintPanel(
    shown: Int,
    idea: String,
    place: String?,
    studio: Boolean,
    onMore: () -> Unit,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
    // True when hint 2 says what to build first, before any failed test, rather than where a test broke.
    firstStep: Boolean = false,
) {
    val most = if (studio) HINTS_WITH_STUDIO else HINTS_WITH_STUDIO - 1
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = modifier.fillMaxWidth()) {
        if (shown > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                Mentor()
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = Modifier.weight(1f)) {
                    HintNote(stringResource(Res.string.game_hint_idea), idea, HINT_IDEA_TAG, newest = shown == 1)
                    if (shown >= PLACE_HINT && place != null) {
                        HintNote(
                            stringResource(
                                if (firstStep) Res.string.game_hint_first_step else Res.string.game_hint_place,
                            ),
                            place,
                            if (firstStep) HINT_FIRST_STEP_TAG else HINT_PLACE_TAG,
                            shown == PLACE_HINT,
                        )
                    }
                    if (shown >= HINTS_WITH_STUDIO && studio) {
                        HintNote(
                            stringResource(Res.string.game_hint_studio),
                            stringResource(Res.string.game_hint_studio_body),
                            HINT_STUDIO_TAG,
                        )
                        GameButton(
                            stringResource(Res.string.game_hint_copy),
                            onCopy,
                            Modifier.fillMaxWidth().then(inViewWhen(true)).testTag(HINT_COPY_TAG),
                        )
                    }
                }
            }
        }
        if (shown < most) {
            GameButton(
                stringResource(
                    when (shown) {
                        0 -> Res.string.game_hint_offer
                        1 -> Res.string.game_hint_more
                        else -> if (studio) Res.string.game_hint_see_studio else Res.string.game_hint_more
                    },
                ),
                onMore,
                Modifier.fillMaxWidth().testTag(HINT_OFFER_TAG),
            )
        }
    }
}

/**
 * After a pass: the way to see a 3-star solution from the studio, and once open, its stars and cost
 * beside the player's, and which was cheaper. [onSee] also draws it faint on the plan and the frames.
 */
@Composable
internal fun StudioPanel(
    yours: Int,
    studio: Int,
    open: Boolean,
    onSee: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    if (!open) {
        GameButton(stringResource(Res.string.game_studio_see), onSee, modifier.fillMaxWidth().testTag(STUDIO_SEE_TAG))
        return
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier = modifier.fillMaxWidth().then(inViewWhen(true)).testTag(STUDIO_COMPARE_TAG),
    ) {
        Mentor()
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
            modifier =
                Modifier
                    .weight(1f)
                    .clip(ButtonShape)
                    .background(colors.steel.copy(alpha = STUDIO_FILL))
                    .border(1.5.dp, colors.steel, ButtonShape)
                    .padding(Spacing.Sm),
        ) {
            Text(
                stringResource(Res.string.game_hint_studio),
                style = GameType.label(),
                color = colors.signText,
                modifier = Modifier.semantics { heading() },
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                Stars(3, size = 20.dp)
                PriceTag("$studio")
            }
            Text(
                stringResource(Res.string.game_studio_costs, studio, yours),
                style = GameType.label(),
                color = colors.signText,
            )
            Text(
                stringResource(
                    when (compareWithStudio(yours, studio)) {
                        StudioComparison.YOURS_CHEAPER -> Res.string.game_studio_yours_cheaper
                        StudioComparison.SAME -> Res.string.game_studio_same
                        StudioComparison.STUDIO_CHEAPER -> Res.string.game_studio_cheaper
                    },
                ),
                style = GameType.body(),
                color = colors.signText,
            )
            Text(stringResource(Res.string.game_studio_cap_note), style = GameType.label(), color = colors.signTextSoft)
        }
    }
}

/** A modifier that scrolls what it is on into view on the result once laid out, when [now]; nothing otherwise. */
@Composable
private fun inViewWhen(now: Boolean): Modifier {
    val requester = remember { BringIntoViewRequester() }
    if (now) {
        LaunchedEffect(Unit) {
            // Once it has been laid out, a frame later.
            withFrameNanos {}
            requester.bringIntoView()
        }
    }
    return Modifier.bringIntoViewRequester(requester)
}

/** One hint: its heading and its words, on the senior's note paper. */
@Composable
private fun HintNote(
    heading: String,
    text: String,
    tag: String,
    newest: Boolean = false,
) {
    val colors = gameColors()
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier =
            Modifier
                .fillMaxWidth()
                .then(inViewWhen(newest))
                .testTag(tag)
                // Read as one: its heading, then its words.
                .semantics(mergeDescendants = true) {}
                .clip(ButtonShape)
                .background(colors.coin.copy(alpha = NOTE_FILL))
                .border(1.5.dp, colors.coinEdge, ButtonShape)
                .padding(Spacing.Sm),
    ) {
        Text(heading, style = GameType.label(), color = colors.coinEdge, modifier = Modifier.semantics { heading() })
        Text(text, style = GameType.body(), color = colors.signText)
    }
}

/**
 * The senior's "?" by the coins and undo: a round coin-coloured button that opens [SeniorHelpCard] at
 * any time on a level of the campaign, before the first test as well as after one.
 */
@Composable
internal fun SeniorHelpButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = gameColors()
    val sounds = LocalGameSounds.current
    val description = stringResource(Res.string.game_help_button)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(HELP_BUTTON)
                .clip(RoundShape)
                .background(if (enabled) colors.coin else colors.coin.copy(alpha = OFF))
                .border(2.dp, colors.ink, RoundShape)
                .testTag(HELP_BUTTON_TAG)
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = description) {
                    sounds.play(SoundCue.TAP)
                    onClick()
                }.semantics { contentDescription = description },
    ) {
        Text("?", style = GameType.title(), color = colors.ink)
    }
}

/**
 * The senior's help, opened by [SeniorHelpButton]: the same hints as after a failed test ([HintPanel]),
 * one by one and counted together with them. Hint 2 is where the last failed test broke when there is
 * one ([place]), and otherwise what to build first ([firstStep]). After a failed test, when an AI coach
 * is there ([askWhy] not null), the player may also ask the senior why: the same coach as behind "Why?".
 */
@Composable
internal fun SeniorHelpCard(
    idea: String,
    place: String?,
    firstStep: String,
    studio: Boolean,
    shown: Int,
    onMore: () -> Unit,
    onCopy: () -> Unit,
    onClose: () -> Unit,
    askWhy: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    var asking by remember { mutableStateOf(false) }
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier =
            modifier
                .widthIn(max = HELP_WIDTH)
                .testTag(HELP_PANEL_TAG)
                .signboard()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.Md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.game_help_title),
                style = GameType.title(),
                color = colors.signText,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            QuietButton(
                text = stringResource(Res.string.game_help_close),
                onClick = onClose,
                contentColor = colors.signTextSoft,
                modifier = Modifier.testTag(HELP_CLOSE_TAG),
            )
        }
        HintPanel(
            shown = shown,
            idea = idea,
            place = place ?: firstStep,
            studio = studio,
            onMore = onMore,
            onCopy = onCopy,
            firstStep = place == null,
        )
        if (askWhy != null) {
            GameButton(
                stringResource(Res.string.game_help_ask_why),
                { asking = !asking },
                Modifier.fillMaxWidth().testTag(HELP_ASK_WHY_TAG),
            )
            Text(
                stringResource(Res.string.game_help_ask_why_note),
                style = GameType.label(),
                color = colors.signTextSoft,
            )
            if (asking) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), modifier = inViewWhen(true)) {
                    Mentor()
                    Column(Modifier.weight(1f)) { askWhy() }
                }
            }
        }
    }
}

/**
 * The senior offering help by himself to a player who has not built or tested for a while: a small
 * bubble with his face, which opens the help on [onOpen] or goes on [onDismiss]. With [still] it
 * appears without moving.
 */
@Composable
internal fun SeniorIdleBubble(
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    still: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val appear = remember { MutableTransitionState(still).apply { targetState = true } }
    AnimatedVisibility(appear, modifier, enter = fadeIn() + scaleIn(initialScale = BUBBLE_START)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            modifier =
                Modifier
                    .widthIn(max = BUBBLE_WIDTH)
                    .testTag(HELP_IDLE_TAG)
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .signboard()
                    .padding(Spacing.Sm),
        ) {
            Mentor(size = 36.dp)
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xxs)) {
                Text(stringResource(Res.string.game_help_idle), style = GameType.body(), color = colors.signText)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
                ) {
                    GameButton(
                        stringResource(Res.string.game_help_idle_open),
                        onOpen,
                        Modifier.testTag(HELP_IDLE_OPEN_TAG),
                        GameButtonKind.ACTION,
                    )
                    QuietButton(
                        text = stringResource(Res.string.game_help_idle_dismiss),
                        onClick = onDismiss,
                        contentColor = colors.signTextSoft,
                        modifier = Modifier.testTag(HELP_IDLE_DISMISS_TAG),
                    )
                }
            }
        }
    }
}

/** How long a player may go without building or testing before the senior offers help, once a visit. */
internal const val IDLE_HELP_MILLIS = 45_000L

/**
 * How long the senior and the tutorial wait for a player who does nothing. The game uses the defaults;
 * a test provides shorter waits, so that it does not have to play a minute of frames to see them.
 */
internal data class HelpWaits(
    val idleHelpMillis: Long = IDLE_HELP_MILLIS,
    val tutorialNudgeMillis: Long = TUTORIAL_NUDGE_MILLIS,
)

internal val LocalHelpWaits = staticCompositionLocalOf { HelpWaits() }

private val HELP_BUTTON = 40.dp
private val HELP_WIDTH = 420.dp
private val BUBBLE_WIDTH = 340.dp
private const val BUBBLE_START = 0.8f
private const val OFF = 0.4f

/** How many hints there are when the level has a studio solution: the idea, the place, the studio's build. */
private const val HINTS_WITH_STUDIO = 3
private const val NOTE_FILL = 0.18f
private const val STUDIO_FILL = 0.12f
