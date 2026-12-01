package io.github.jerrycode777.structlens.features.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.BuildingProfile.Companion.STOREYS_RANGE
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.designsystem.ChoicePill
import io.github.jerrycode777.structlens.designsystem.NumberStepper
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.ScreenHeader
import io.github.jerrycode777.structlens.designsystem.SegmentedAnswer
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StepProgress
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.features.findings.label
import io.github.jerrycode777.structlens.features.shell.FlowStep
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.answer_unknown
import io.github.jerrycode777.structlens.resources.back
import io.github.jerrycode777.structlens.resources.profile_busy
import io.github.jerrycode777.structlens.resources.profile_continue
import io.github.jerrycode777.structlens.resources.profile_foundation_unknown
import io.github.jerrycode777.structlens.resources.profile_name
import io.github.jerrycode777.structlens.resources.profile_q_engineer
import io.github.jerrycode777.structlens.resources.profile_q_expansion
import io.github.jerrycode777.structlens.resources.profile_q_foundation
import io.github.jerrycode777.structlens.resources.profile_q_material
import io.github.jerrycode777.structlens.resources.profile_q_storeys
import io.github.jerrycode777.structlens.resources.profile_storey_less
import io.github.jerrycode777.structlens.resources.profile_storey_more
import io.github.jerrycode777.structlens.resources.profile_subtitle
import io.github.jerrycode777.structlens.resources.profile_title
import io.github.jerrycode777.structlens.resources.step_label
import io.github.jerrycode777.structlens.resources.step_profile
import org.jetbrains.compose.resources.stringResource

/** Longest name kept for a building; it is shown on one or two lines everywhere. */
private const val MAX_TITLE_LENGTH = 80

/** Materials offered in the form; the rarer ones can still be recorded by the interview. */
private val MATERIAL_CHOICES =
    listOf(
        ConstructionMaterial.CONFINED_MASONRY,
        ConstructionMaterial.REINFORCED_CONCRETE,
        ConstructionMaterial.ADOBE,
        ConstructionMaterial.UNKNOWN,
    )

/**
 * Building profile form. Every question accepts "Not sure", which is stored as unknown.
 *
 * The form is stateless: [draft] lives in the caller so it survives a language switch, which
 * recreates the whole screen.
 *
 * @param readOnly true while an analysis of this assessment is running; nothing can be changed or saved.
 */
@Composable
fun ProfileScreen(
    draft: BuildingAssessment,
    wide: Boolean,
    onDraftChange: (BuildingAssessment) -> Unit,
    onBack: () -> Unit,
    onSave: (BuildingAssessment) -> Unit,
    readOnly: Boolean = false,
) {
    val profile = draft.profile
    // While an analysis of this assessment runs, nothing here changes: its result is about to be saved.
    val onDraftChange: (BuildingAssessment) -> Unit = { if (!readOnly) onDraftChange(it) }

    fun update(change: BuildingProfile.() -> BuildingProfile) = onDraftChange(draft.copy(profile = profile.change()))

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(22.dp),
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(if (wide) Spacing.Section else Spacing.Xl),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md)) {
                ScreenHeader(
                    overline =
                        stringResource(
                            Res.string.step_label,
                            FlowStep.PROFILE.number,
                            FlowStep.COUNT,
                            stringResource(Res.string.step_profile),
                        ),
                    backDescription = stringResource(Res.string.back),
                    onBack = onBack.takeUnless { wide },
                )
                StepProgress(current = FlowStep.PROFILE.number, total = FlowStep.COUNT)
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                Text(
                    text = stringResource(Res.string.profile_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(Res.string.profile_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedTextField(
                value = draft.title,
                onValueChange = { onDraftChange(draft.copy(title = it.take(MAX_TITLE_LENGTH))) },
                label = { Text(stringResource(Res.string.profile_name)) },
                singleLine = true,
                shape = StructLensShapes.Control,
                modifier = Modifier.fillMaxWidth(),
            )

            Question(stringResource(Res.string.profile_q_storeys)) {
                NumberStepper(
                    value = profile.storeys,
                    unknownLabel = stringResource(Res.string.answer_unknown),
                    decreaseDescription = stringResource(Res.string.profile_storey_less),
                    increaseDescription = stringResource(Res.string.profile_storey_more),
                    // Going below the range returns to "not sure" rather than inventing a value.
                    onDecrease = { update { copy(storeys = storeys?.minus(1)?.takeIf { it in STOREYS_RANGE }) } },
                    onIncrease = {
                        update {
                            copy(
                                storeys =
                                    storeys?.plus(1)?.coerceAtMost(STOREYS_RANGE.last) ?: STOREYS_RANGE.first,
                            )
                        }
                    },
                )
            }
            Question(stringResource(Res.string.profile_q_material)) {
                MaterialChoices(profile.primaryMaterial) { update { copy(primaryMaterial = it) } }
            }
            Question(stringResource(Res.string.profile_q_expansion)) {
                AnswerSelector(profile.hasVerticalExpansion) { update { copy(hasVerticalExpansion = it) } }
            }
            if (profile.hasVerticalExpansion == Answer.YES) {
                Question(stringResource(Res.string.profile_q_engineer)) {
                    AnswerSelector(profile.expansionAssessedByEngineer) {
                        update { copy(expansionAssessedByEngineer = it) }
                    }
                }
            }
            Question(stringResource(Res.string.profile_q_foundation)) {
                AnswerSelector(profile.hasFoundationInformation) { update { copy(hasFoundationInformation = it) } }
                if (profile.hasFoundationInformation == Answer.UNKNOWN) {
                    Text(
                        text = stringResource(Res.string.profile_foundation_unknown),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HistorySection(profile.history, enabled = !readOnly) { update { copy(history = it) } }

            if (readOnly) {
                Text(
                    text = stringResource(Res.string.profile_busy),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            PrimaryButton(
                text = stringResource(Res.string.profile_continue),
                onClick = { onSave(draft.copy(title = draft.title.trim(), profile = profile.normalized())) },
                enabled = !readOnly,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * What is saved from the form: an answer about the expansion review is meaningless once the
 * expansion itself is not a "yes", and the same goes for the follow-ups of the history questions.
 */
private fun BuildingProfile.normalized(): BuildingProfile =
    copy(
        expansionAssessedByEngineer =
            if (hasVerticalExpansion == Answer.YES) expansionAssessedByEngineer else Answer.UNKNOWN,
        history = history.normalized(),
    )

@Composable
internal fun Question(
    text: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MaterialChoices(
    selected: ConstructionMaterial,
    onSelect: (ConstructionMaterial) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier = Modifier.selectableGroup(),
    ) {
        MATERIAL_CHOICES.forEach { material ->
            ChoicePill(label = material.label(), selected = material == selected, onClick = { onSelect(material) })
        }
    }
}

@Composable
internal fun AnswerSelector(
    selected: Answer,
    onSelect: (Answer) -> Unit,
) {
    val labels = Answer.entries.associateWith { it.label() }
    SegmentedAnswer(
        options = Answer.entries,
        selected = selected,
        labelOf = { labels.getValue(it) },
        onSelect = onSelect,
    )
}
