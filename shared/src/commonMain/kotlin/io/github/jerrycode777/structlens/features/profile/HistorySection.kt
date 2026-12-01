package io.github.jerrycode777.structlens.features.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingHistory
import io.github.jerrycode777.structlens.core.domain.BuildingHistory.Companion.MAX_NOTE_LENGTH
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.history_damage_note
import io.github.jerrycode777.structlens.resources.history_note
import io.github.jerrycode777.structlens.resources.history_q_damage
import io.github.jerrycode777.structlens.resources.history_q_damage_event
import io.github.jerrycode777.structlens.resources.history_q_excavation
import io.github.jerrycode777.structlens.resources.history_q_load
import io.github.jerrycode777.structlens.resources.history_q_load_upper
import io.github.jerrycode777.structlens.resources.history_q_removed
import io.github.jerrycode777.structlens.resources.history_q_removed_above
import io.github.jerrycode777.structlens.resources.history_q_site
import io.github.jerrycode777.structlens.resources.history_removed_note
import org.jetbrains.compose.resources.stringResource

/**
 * Questions of the optional section about changes to the building and about its site. Every
 * question accepts "Not sure", and a follow-up is asked only after a "yes".
 */
@Composable
internal fun HistorySection(
    history: BuildingHistory,
    enabled: Boolean,
    onChange: (BuildingHistory) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        Text(
            text = stringResource(Res.string.history_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Question(stringResource(Res.string.history_q_damage)) {
            AnswerSelector(history.damageNewOrGrowing) { onChange(history.copy(damageNewOrGrowing = it)) }
        }
        if (history.damageNewOrGrowing == Answer.YES) {
            FollowUps {
                Question(stringResource(Res.string.history_q_damage_event)) {
                    AnswerSelector(history.damageFollowedAnEvent) { onChange(history.copy(damageFollowedAnEvent = it)) }
                }
                NoteField(stringResource(Res.string.history_damage_note), history.damageNote, enabled) {
                    onChange(history.copy(damageNote = it))
                }
            }
        }

        Question(stringResource(Res.string.history_q_removed)) {
            AnswerSelector(history.supportRemovedOrOpened) { onChange(history.copy(supportRemovedOrOpened = it)) }
        }
        if (history.supportRemovedOrOpened == Answer.YES) {
            FollowUps {
                Question(stringResource(Res.string.history_q_removed_above)) {
                    AnswerSelector(history.somethingAboveTheRemoval) {
                        onChange(history.copy(somethingAboveTheRemoval = it))
                    }
                }
                NoteField(stringResource(Res.string.history_removed_note), history.removalNote, enabled) {
                    onChange(history.copy(removalNote = it))
                }
            }
        }

        Question(stringResource(Res.string.history_q_site)) {
            AnswerSelector(history.onSlopeCutOrFill) { onChange(history.copy(onSlopeCutOrFill = it)) }
        }
        Question(stringResource(Res.string.history_q_excavation)) {
            AnswerSelector(history.excavationOrLostGroundBeside) {
                onChange(history.copy(excavationOrLostGroundBeside = it))
            }
        }

        Question(stringResource(Res.string.history_q_load)) {
            AnswerSelector(history.heavyLoadAdded) { onChange(history.copy(heavyLoadAdded = it)) }
        }
        if (history.heavyLoadAdded == Answer.YES) {
            FollowUps {
                Question(stringResource(Res.string.history_q_load_upper)) {
                    AnswerSelector(history.addedLoadIsOnAnUpperFloor) {
                        onChange(history.copy(addedLoadIsOnAnUpperFloor = it))
                    }
                }
            }
        }
    }
}

/** A short remark in the owner's own words. An empty field is stored as no note. */
@Composable
private fun NoteField(
    label: String,
    value: String?,
    enabled: Boolean,
    onChange: (String?) -> Unit,
) {
    OutlinedTextField(
        value = value.orEmpty(),
        onValueChange = { onChange(it.take(MAX_NOTE_LENGTH).ifEmpty { null }) },
        label = { Text(label) },
        enabled = enabled,
        shape = StructLensShapes.Control,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The questions asked whatever the answers are; follow-ups are details of these. */
internal const val HISTORY_QUESTIONS = 5

/** How many of the [HISTORY_QUESTIONS] have an answer other than "not sure". */
internal fun BuildingHistory.answeredQuestions(): Int =
    listOf(damageNewOrGrowing, supportRemovedOrOpened, onSlopeCutOrFill, excavationOrLostGroundBeside, heavyLoadAdded)
        .count { it != Answer.UNKNOWN }
