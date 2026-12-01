package io.github.jerrycode777.structlens.features.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.section_hide
import io.github.jerrycode777.structlens.resources.section_show
import io.github.jerrycode777.structlens.resources.section_summary_count
import io.github.jerrycode777.structlens.resources.section_summary_none
import org.jetbrains.compose.resources.stringResource

/** The optional parts of the profile form. Each one is closed until the owner opens it. */
enum class ProfileSection { HISTORY, }

/**
 * An optional part of the form, closed by default so the form stays short. Closed, it shows its
 * title and how much of it was answered; the whole header opens and closes it.
 *
 * @param answered how many of its [questions] have an answer other than "not sure".
 */
@Composable
internal fun OptionalSection(
    title: String,
    answered: Int,
    questions: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    val action = stringResource(if (expanded) Res.string.section_hide else Res.string.section_show)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .border(Dimens.Hairline, StructLensTheme.palette.controlBorder, StructLensShapes.Card)
                .clip(StructLensShapes.Card),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = action, onClick = onToggle)
                    .heightIn(min = Dimens.TouchTarget)
                    .padding(Spacing.Lg),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xxs), modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text =
                        if (answered == 0) {
                            stringResource(Res.string.section_summary_none)
                        } else {
                            stringResource(Res.string.section_summary_count, answered, questions)
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MonoLabel(action.uppercase(), color = MaterialTheme.colorScheme.primary)
        }
        if (expanded) {
            Column(
                verticalArrangement = Arrangement.spacedBy(22.dp),
                modifier = Modifier.padding(start = Spacing.Lg, end = Spacing.Lg, bottom = Spacing.Lg),
            ) { content() }
        }
    }
}

/**
 * Questions asked only because of the answer just above them. The bar on the left ties them to
 * that question, so a long form still reads as a few questions with their details.
 */
@Composable
internal fun FollowUps(content: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Md), modifier = Modifier.height(IntrinsicSize.Min)) {
        Box(Modifier.width(2.dp).fillMaxHeight().background(StructLensTheme.palette.controlBorder))
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Lg), modifier = Modifier.weight(1f)) { content() }
    }
}
