package io.github.jerrycode777.structlens.features.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.jerrycode777.structlens.core.assessment.structuralSystemQuestion
import io.github.jerrycode777.structlens.core.domain.MemberKind
import io.github.jerrycode777.structlens.core.domain.MemberSizes
import io.github.jerrycode777.structlens.core.domain.SectionCm
import io.github.jerrycode777.structlens.core.domain.StructuralSystem
import io.github.jerrycode777.structlens.designsystem.ChoicePill
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.answer_unknown
import io.github.jerrycode777.structlens.resources.ask_structure_bearing_walls
import io.github.jerrycode777.structlens.resources.ask_structure_both
import io.github.jerrycode777.structlens.resources.ask_structure_columns_and_beams
import io.github.jerrycode777.structlens.resources.sizes_beams
import io.github.jerrycode777.structlens.resources.sizes_columns
import io.github.jerrycode777.structlens.resources.sizes_note
import io.github.jerrycode777.structlens.resources.sizes_section_not_understood
import io.github.jerrycode777.structlens.resources.sizes_title
import io.github.jerrycode777.structlens.resources.sizes_wall_not_understood
import io.github.jerrycode777.structlens.resources.sizes_walls
import org.jetbrains.compose.resources.stringResource

internal const val SIZE_FIELD_TAG = "member-size-"

/** The longest a size is as an owner types it: "200 cm x 200 cm". */
private const val MAX_SIZE_LENGTH = 16

/**
 * What holds the building up, in the plain words the rest of the app uses for it. "Not sure" is an
 * answer like the others and is what a new assessment holds: nothing is chosen for the owner.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StructuralSystemQuestion(
    selected: StructuralSystem,
    enabled: Boolean,
    onSelect: (StructuralSystem) -> Unit,
) {
    Question(structuralSystemQuestion(LocalAppLanguage.current.content)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            modifier = Modifier.selectableGroup(),
        ) {
            StructuralSystem.entries.forEach { system ->
                ChoicePill(
                    label = system.label(),
                    selected = system == selected,
                    onClick = { if (enabled) onSelect(system) },
                )
            }
        }
    }
}

@Composable
private fun StructuralSystem.label(): String =
    stringResource(
        when (this) {
            StructuralSystem.COLUMNS_AND_BEAMS -> Res.string.ask_structure_columns_and_beams
            StructuralSystem.BEARING_WALLS -> Res.string.ask_structure_bearing_walls
            StructuralSystem.BOTH -> Res.string.ask_structure_both
            StructuralSystem.UNKNOWN -> Res.string.answer_unknown
        },
    )

/**
 * The typical sizes of the columns, the beams and the walls, each in a field of its own. An empty
 * field is "not declared", and so is one whose text is not a size: what was typed stays on screen
 * with a line saying it is not recorded, and nothing is put in its place.
 */
@Composable
internal fun MemberSizesQuestion(
    assessmentId: String,
    sizes: MemberSizes,
    enabled: Boolean,
    onChange: (MemberSizes) -> Unit,
) {
    Question(stringResource(Res.string.sizes_title)) {
        Text(
            text = stringResource(Res.string.sizes_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            MemberKind.entries.forEach { member ->
                SizeField(assessmentId, member, sizes, enabled, onChange)
            }
        }
    }
}

@Composable
private fun SizeField(
    assessmentId: String,
    member: MemberKind,
    sizes: MemberSizes,
    enabled: Boolean,
    onChange: (MemberSizes) -> Unit,
) {
    var text by rememberSaveable(assessmentId, member) { mutableStateOf(sizes.stored(member).orEmpty()) }
    val understood = text.isBlank() || MemberSizes.canonical(member, text) != null
    OutlinedTextField(
        value = text,
        onValueChange = { typed ->
            text = typed.take(MAX_SIZE_LENGTH)
            // A text that is not a size declares nothing: the size is cleared, never guessed.
            onChange(sizes.with(member, null).with(member, text.takeIf { it.isNotBlank() }))
        },
        label = { Text(member.fieldLabel()) },
        isError = !understood,
        supportingText = if (understood) null else ({ Text(member.notUnderstood()) }),
        singleLine = true,
        enabled = enabled,
        shape = StructLensShapes.Control,
        modifier = Modifier.fillMaxWidth().testTag(SIZE_FIELD_TAG + member.name),
    )
}

@Composable
private fun MemberKind.fieldLabel(): String =
    stringResource(
        when (this) {
            MemberKind.COLUMN -> Res.string.sizes_columns
            MemberKind.BEAM -> Res.string.sizes_beams
            MemberKind.WALL -> Res.string.sizes_walls
        },
    )

@Composable
private fun MemberKind.notUnderstood(): String =
    when (this) {
        MemberKind.COLUMN, MemberKind.BEAM -> {
            stringResource(
                Res.string.sizes_section_not_understood,
                SectionCm.SIDE_RANGE_CM.first,
                SectionCm.SIDE_RANGE_CM.last,
            )
        }

        MemberKind.WALL -> {
            stringResource(
                Res.string.sizes_wall_not_understood,
                MemberSizes.WALL_THICKNESS_RANGE_CM.first,
                MemberSizes.WALL_THICKNESS_RANGE_CM.last,
            )
        }
    }
