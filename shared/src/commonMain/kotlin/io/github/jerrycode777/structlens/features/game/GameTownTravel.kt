package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jerrycode777.structlens.core.sound.SoundCue
import io.github.jerrycode777.structlens.designsystem.QuietButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.game_map_go_to
import io.github.jerrycode777.structlens.resources.game_map_go_to_stay
import io.github.jerrycode777.structlens.resources.game_map_go_to_where
import org.jetbrains.compose.resources.stringResource

/*
 * Going somewhere in the town at once: a signpost in the header opens a board of the places worth going
 * to, and the engineer runs there in a moment. They are not taken in: the way in shows, and the player
 * goes in when they like.
 */

internal const val GAME_MAP_GO_TO_TAG = "game-map-go-to"
internal const val GAME_MAP_GO_TO_MENU_TAG = "game-map-go-to-menu"
internal const val GAME_MAP_GO_TO_CHOICE_TAG = "game-map-go-to-choice-"

/** The key of the choice that goes to the next project, after [GAME_MAP_GO_TO_CHOICE_TAG]. */
internal const val NEXT_PROJECT_CHOICE = "next"

/**
 * A place the engineer can be sent to at once: what the board calls it, a [line] under that, whether it
 * is still [locked] (gone to all the same, not gone into), and what choosing it does.
 */
internal class TravelChoice(
    val key: String,
    val title: String,
    val line: String?,
    val locked: Boolean,
    val onChoose: () -> Unit,
)

/**
 * The header's way to go somewhere at once: a slab with a signpost on it and its words beside it; in a
 * narrow window, [compact], the words go small under the signpost.
 */
@Composable
internal fun GoToButton(
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val sounds = LocalGameSounds.current
    val words = stringResource(Res.string.game_map_go_to)
    val shape = RoundedCornerShape(GO_TO_CORNER)
    val content: @Composable () -> Unit = {
        Signpost(Modifier.size(if (compact) SIGNPOST_SMALL else SIGNPOST_ICON))
        Text(
            text = words,
            style = if (compact) GameType.label().copy(fontSize = COMPACT_WORDS) else GameType.button(),
            color = colors.signText,
            maxLines = 1,
        )
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .testTag(GAME_MAP_GO_TO_TAG)
                .clip(shape)
                .background(colors.button)
                .border(2.dp, colors.ink, shape)
                .clickable(role = Role.Button) {
                    sounds.play(SoundCue.TAP)
                    onClick()
                }.semantics(mergeDescendants = true) { contentDescription = words }
                .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
                .padding(
                    horizontal = if (compact) Spacing.Xs else Spacing.Md,
                    vertical = if (compact) Spacing.Xxs else Spacing.Xs,
                ),
    ) {
        if (compact) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) { content() }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
            ) { content() }
        }
    }
}

/**
 * The board of places to go to, over the map, from its top corner: each a slab to press, with [choices]
 * in order. A tap beside the board, or [onClose], puts it away and leaves the engineer where they stand.
 */
@Composable
internal fun BoxScope.GoToBoard(
    choices: List<TravelChoice>,
    onClose: () -> Unit,
) {
    val colors = gameColors()
    // The town dims under the board; a tap on it puts the board away.
    Box(
        Modifier
            .matchParentSize()
            .background(colors.ink.copy(alpha = SCRIM))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClose)
            .clearAndSetSemantics { },
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier =
            Modifier
                .align(Alignment.TopEnd)
                .padding(Spacing.Md)
                .widthIn(max = BOARD_WIDTH)
                .testTag(GAME_MAP_GO_TO_MENU_TAG)
                .signboard()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.Md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            Signpost(Modifier.size(SIGNPOST_ICON))
            Text(stringResource(Res.string.game_map_go_to_where), style = GameType.title(), color = colors.signText)
        }
        for (choice in choices) ChoiceSlab(choice)
        QuietButton(
            text = stringResource(Res.string.game_map_go_to_stay),
            onClick = onClose,
            contentColor = colors.signTextSoft,
            modifier = Modifier.align(Alignment.End),
        )
    }
}

/** One place on the board: a slab with its name, and under it its line; faded a little while still locked. */
@Composable
private fun ChoiceSlab(choice: TravelChoice) {
    val colors = gameColors()
    val sounds = LocalGameSounds.current
    val shape = RoundedCornerShape(GO_TO_CORNER)
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(GAME_MAP_GO_TO_CHOICE_TAG + choice.key)
                .clip(shape)
                .background(if (choice.locked) colors.sign else colors.button)
                .border(2.dp, colors.ink, shape)
                .clickable(role = Role.Button) {
                    sounds.play(SoundCue.TAP)
                    choice.onChoose()
                }.semantics(mergeDescendants = true) {}
                .padding(horizontal = Spacing.Md, vertical = Spacing.Sm),
    ) {
        Text(
            text = choice.title,
            style = GameType.button(),
            color = colors.signText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (choice.line != null) {
            Text(
                text = choice.line,
                style = GameType.label(),
                color = colors.signTextSoft,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A signpost: a post, an arm pointing right and one pointing left under it. A picture of what its words say. */
@Composable
private fun Signpost(modifier: Modifier) {
    val colors = gameColors()
    Canvas(modifier.clearAndSetSemantics { }) {
        val w = size.width
        val h = size.height
        val line = (w * 0.08f).coerceAtLeast(1.5f)
        drawLine(colors.ink, Offset(w / 2, h * 0.1f), Offset(w / 2, h * 0.96f), line * 1.4f, StrokeCap.Round)

        fun arm(
            top: Float,
            right: Boolean,
        ) {
            val near = if (right) w * 0.2f else w * 0.8f
            val far = if (right) w * 0.78f else w * 0.22f
            val tip = if (right) w * 0.96f else w * 0.04f
            val bottom = top + h * 0.24f
            val board =
                Path().apply {
                    moveTo(near, top)
                    lineTo(far, top)
                    lineTo(tip, (top + bottom) / 2)
                    lineTo(far, bottom)
                    lineTo(near, bottom)
                    close()
                }
            drawPath(board, if (right) colors.action else colors.coin)
            drawPath(board, colors.ink, style = Stroke(line))
        }
        arm(h * 0.14f, right = true)
        arm(h * 0.46f, right = false)
    }
}

private const val SCRIM = 0.28f
private val BOARD_WIDTH = 340.dp
private val GO_TO_CORNER = 14.dp
private val SIGNPOST_ICON = 24.dp
private val SIGNPOST_SMALL = 22.dp
private val COMPACT_WORDS = 11.sp
