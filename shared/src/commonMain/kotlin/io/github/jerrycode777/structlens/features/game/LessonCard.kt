package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.game_lesson_got_it
import io.github.jerrycode777.structlens.resources.game_lesson_title
import org.jetbrains.compose.resources.stringResource

internal const val LESSON_CARD_TAG = "lesson-card"
internal const val LESSON_GOT_IT_TAG = "lesson-got-it"

/**
 * What a level taught, told the moment it is passed and before its stars: the firm's senior under a
 * heading, the level's lesson in large words, and one button that leads on to the result.
 */
@Composable
internal fun LessonCard(
    lesson: String,
    onGotIt: () -> Unit,
    modifier: Modifier = Modifier,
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

private val LESSON_WIDTH = 380.dp
private const val LESSON_FILL = 0.22f
