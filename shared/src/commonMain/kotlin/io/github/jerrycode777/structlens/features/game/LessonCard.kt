package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.game_lesson_got_it
import io.github.jerrycode777.structlens.resources.game_lesson_hide
import io.github.jerrycode777.structlens.resources.game_lesson_hide_label
import io.github.jerrycode777.structlens.resources.game_lesson_show_label
import io.github.jerrycode777.structlens.resources.game_lesson_title
import org.jetbrains.compose.resources.stringResource

internal const val LESSON_CARD_TAG = "lesson-card"
internal const val LESSON_GOT_IT_TAG = "lesson-got-it"
internal const val LESSON_HIDE_TAG = "lesson-hide"
internal const val LESSON_PILL_TAG = "lesson-pill"

/**
 * What a level taught, told the moment it is passed and before its stars: the firm's senior under a
 * heading, the level's lesson in large words, and one button that leads on to the result. Hide folds it
 * into a small pill at the bottom corner, so the finished building can be seen whole; a tap on the pill brings
 * it back. Hidden, nothing is skipped: the result still waits for Got it.
 */
@Composable
internal fun BoxScope.LessonCard(
    lesson: String,
    onGotIt: () -> Unit,
) {
    var hidden by remember { mutableStateOf(false) }
    if (hidden) {
        LessonPill(
            onShow = { hidden = false },
            // At the bottom, beside the 3D view's zoom buttons rather than over them.
            modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.Sm).padding(end = ZOOM_ROOM),
        )
    } else {
        OpenLesson(
            lesson = lesson,
            onGotIt = onGotIt,
            onHide = { hidden = true },
            modifier = Modifier.align(Alignment.TopEnd).padding(Spacing.Sm),
        )
    }
}

@Composable
private fun OpenLesson(
    lesson: String,
    onGotIt: () -> Unit,
    onHide: () -> Unit,
    modifier: Modifier,
) {
    val colors = gameColors()
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier =
            modifier
                .widthIn(max = LESSON_WIDTH)
                .testTag(LESSON_CARD_TAG)
                .signboard()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.Md),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            Mentor(size = 56.dp)
            Text(
                stringResource(Res.string.game_lesson_title),
                style = GameType.title(),
                color = colors.signText,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            val hideLabel = stringResource(Res.string.game_lesson_hide_label)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
                modifier =
                    Modifier
                        .heightIn(min = TOUCH)
                        .clip(ButtonShape)
                        .clickable(role = Role.Button, onClickLabel = hideLabel, onClick = onHide)
                        .testTag(LESSON_HIDE_TAG)
                        .padding(horizontal = Spacing.Sm),
            ) {
                Chevron(up = false, color = colors.signText)
                Text(stringResource(Res.string.game_lesson_hide), style = GameType.label(), color = colors.signText)
            }
        }
        Text(
            lesson,
            style = GameType.title().copy(fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 28.sp),
            color = colors.signText,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(ButtonShape)
                    .background(colors.coin.copy(alpha = LESSON_FILL))
                    .border(2.dp, colors.coinEdge, ButtonShape)
                    .padding(Spacing.Md),
        )
        GameButton(
            stringResource(Res.string.game_lesson_got_it),
            onGotIt,
            Modifier.fillMaxWidth().testTag(LESSON_GOT_IT_TAG),
            GameButtonKind.ACTION,
        )
    }
}

/** The lesson folded away: its heading on a small sign, which opens it again. */
@Composable
private fun LessonPill(
    onShow: () -> Unit,
    modifier: Modifier,
) {
    val colors = gameColors()
    val showLabel = stringResource(Res.string.game_lesson_show_label)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier =
            modifier
                .testTag(LESSON_PILL_TAG)
                .signboard()
                .clickable(role = Role.Button, onClickLabel = showLabel, onClick = onShow)
                .heightIn(min = TOUCH)
                .padding(horizontal = Spacing.Md, vertical = Spacing.Xs),
    ) {
        Text(
            stringResource(Res.string.game_lesson_title),
            style = GameType.body().copy(fontWeight = FontWeight.Bold),
            color = colors.signText,
        )
        Chevron(up = true, color = colors.signText)
    }
}

/** A small chevron: up to open the lesson again, down to fold it away. */
@Composable
private fun Chevron(
    up: Boolean,
    color: Color,
) {
    Canvas(Modifier.size(CHEVRON)) {
        val w = size.width
        val h = size.height
        val tip = if (up) h * CHEVRON_NEAR else h * CHEVRON_FAR
        val ends = if (up) h * CHEVRON_FAR else h * CHEVRON_NEAR
        val stroke = w * CHEVRON_LINE
        drawLine(color, Offset(w * CHEVRON_NEAR, ends), Offset(w / 2, tip), stroke, StrokeCap.Round)
        drawLine(color, Offset(w / 2, tip), Offset(w * CHEVRON_FAR, ends), stroke, StrokeCap.Round)
    }
}

private val LESSON_WIDTH = 380.dp
private val TOUCH = 48.dp
private val ZOOM_ROOM = 56.dp
private val CHEVRON = 16.dp
private const val CHEVRON_NEAR = 0.25f
private const val CHEVRON_FAR = 0.7f
private const val CHEVRON_LINE = 0.16f
private const val LESSON_FILL = 0.22f
