package io.github.jerrycode777.structlens.features.profile

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.building.BuildingSketch
import io.github.jerrycode777.structlens.features.building.SketchStyle
import io.github.jerrycode777.structlens.features.findings.label
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.answer_unknown
import io.github.jerrycode777.structlens.resources.cancel
import io.github.jerrycode777.structlens.resources.example_adobe_one
import io.github.jerrycode777.structlens.resources.example_brick_columns_added
import io.github.jerrycode777.structlens.resources.example_brick_columns_four
import io.github.jerrycode777.structlens.resources.example_brick_columns_one
import io.github.jerrycode777.structlens.resources.example_brick_columns_two
import io.github.jerrycode777.structlens.resources.example_brick_two
import io.github.jerrycode777.structlens.resources.example_concrete_five
import io.github.jerrycode777.structlens.resources.example_concrete_three
import io.github.jerrycode777.structlens.resources.example_none
import io.github.jerrycode777.structlens.resources.example_open_ground
import io.github.jerrycode777.structlens.resources.example_timber_one
import io.github.jerrycode777.structlens.resources.examples_caption
import io.github.jerrycode777.structlens.resources.examples_record
import io.github.jerrycode777.structlens.resources.examples_record_note
import io.github.jerrycode777.structlens.resources.examples_record_title
import io.github.jerrycode777.structlens.resources.examples_summary_added
import io.github.jerrycode777.structlens.resources.examples_summary_material
import io.github.jerrycode777.structlens.resources.examples_summary_open
import io.github.jerrycode777.structlens.resources.examples_summary_storeys
import io.github.jerrycode777.structlens.resources.examples_title
import io.github.jerrycode777.structlens.resources.profile_q_expansion
import io.github.jerrycode777.structlens.resources.profile_q_material
import io.github.jerrycode777.structlens.resources.profile_q_open_ground
import io.github.jerrycode777.structlens.resources.profile_q_storeys
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What the owner declares about their home by choosing an example and confirming it. Only the
 * facts an example really implies are part of it; everything else in the profile stays as it was.
 *
 * @param storeyAdded null when the example says nothing about storeys added later.
 */
data class HomeDeclaration(
    val material: ConstructionMaterial,
    val storeys: Int?,
    val storeyAdded: Answer? = null,
    /** Null when the example says nothing about an open ground floor. */
    val openGroundFloor: Answer? = null,
)

/** The profile with [declaration] recorded on it, and nothing else changed. */
fun BuildingProfile.declaring(declaration: HomeDeclaration): BuildingProfile =
    copy(
        primaryMaterial = declaration.material,
        storeys = declaration.storeys,
        hasVerticalExpansion = declaration.storeyAdded ?: hasVerticalExpansion,
        hasOpenGroundFloor = declaration.openGroundFloor ?: hasOpenGroundFloor,
    )

/**
 * Typical homes offered for orientation. Each one differs from the others in something the sketch
 * can draw (storeys, columns, a storey added later, an open ground floor); none of them carries a
 * finding or a priority.
 */
enum class HomeExample(
    internal val label: StringResource,
    val declaration: HomeDeclaration,
) {
    ADOBE_ONE(Res.string.example_adobe_one, HomeDeclaration(ConstructionMaterial.ADOBE, 1)),
    TIMBER_ONE(Res.string.example_timber_one, HomeDeclaration(ConstructionMaterial.TIMBER, 1)),
    BRICK_COLUMNS_ONE(
        Res.string.example_brick_columns_one,
        HomeDeclaration(ConstructionMaterial.CONFINED_MASONRY, 1),
    ),
    BRICK_COLUMNS_TWO(
        Res.string.example_brick_columns_two,
        HomeDeclaration(ConstructionMaterial.CONFINED_MASONRY, 2),
    ),
    BRICK_COLUMNS_ADDED(
        Res.string.example_brick_columns_added,
        HomeDeclaration(ConstructionMaterial.CONFINED_MASONRY, 2, storeyAdded = Answer.YES),
    ),
    OPEN_GROUND(
        Res.string.example_open_ground,
        HomeDeclaration(ConstructionMaterial.CONFINED_MASONRY, 2, openGroundFloor = Answer.YES),
    ),
    BRICK_TWO(Res.string.example_brick_two, HomeDeclaration(ConstructionMaterial.UNREINFORCED_MASONRY, 2)),
    CONCRETE_THREE(
        Res.string.example_concrete_three,
        HomeDeclaration(ConstructionMaterial.REINFORCED_CONCRETE, 3),
    ),
    BRICK_COLUMNS_FOUR_GROWN(
        Res.string.example_brick_columns_four,
        HomeDeclaration(ConstructionMaterial.CONFINED_MASONRY, 4, storeyAdded = Answer.YES),
    ),
    CONCRETE_FIVE_OPEN(
        Res.string.example_concrete_five,
        HomeDeclaration(ConstructionMaterial.REINFORCED_CONCRETE, 5, openGroundFloor = Answer.YES),
    ),
}

private val ExampleCardMinWidth = 150.dp
private const val MIN_COLUMNS = 2
private const val MAX_COLUMNS = 4
private val NO_FINDINGS = AssessmentResult(emptyList(), InspectionPriority.INSUFFICIENT_INFORMATION)

/**
 * "Which one looks like your home?": generic sketches to choose from, then what choosing one would
 * record, where every value can still be changed or set to "not sure". [onDeclare] is called only
 * when the owner confirms; [onNone] when no example fits.
 */
@Composable
internal fun HomeExampleGallery(
    onDeclare: (HomeDeclaration) -> Unit,
    onNone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var chosen by remember { mutableStateOf<HomeExample?>(null) }
    // What would be recorded: starts as what the example implies, then follows the owner's changes.
    var declaration by remember { mutableStateOf<HomeDeclaration?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md), modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
            Text(
                text = stringResource(Res.string.examples_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(Res.string.examples_caption),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // A grid, not a sideways-scrolling row: a sideways drag on a sketch turns it.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = (maxWidth / ExampleCardMinWidth).toInt().coerceIn(MIN_COLUMNS, MAX_COLUMNS)
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm), modifier = Modifier.selectableGroup()) {
                HomeExample.entries.chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                        row.forEach { example ->
                            ExampleCard(
                                example = example,
                                selected = example == chosen,
                                onClick = {
                                    chosen = example
                                    declaration = example.declaration
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        // An incomplete last row keeps its cards the same width as the others.
                        repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
        }
        val pending = declaration
        if (pending == null) {
            SecondaryButton(text = stringResource(Res.string.example_none), onClick = onNone)
        } else {
            DeclarationReview(
                declaration = pending,
                onChange = { declaration = it },
                onConfirm = {
                    onDeclare(pending)
                    chosen = null
                    declaration = null
                },
                onCancel = {
                    chosen = null
                    declaration = null
                },
            )
        }
    }
}

@Composable
private fun ExampleCard(
    example: HomeExample,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val border = if (selected) scheme.primary else StructLensTheme.palette.controlBorder
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        modifier =
            modifier
                .clip(StructLensShapes.Card)
                .border(if (selected) 2.dp else Dimens.Hairline, border, StructLensShapes.Card)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .defaultMinSize(minHeight = Dimens.TouchTarget)
                .padding(Spacing.Sm),
    ) {
        // Not interactive: a tap anywhere on the card, the drawing included, chooses the card.
        ExampleSketch(example.declaration)
        Text(
            text = stringResource(example.label),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurface,
        )
    }
}

/**
 * The sketch of an example home: a kind of home, drawn solid and neutral by the same code as a
 * real one, with nothing about evidence in it. The card's name describes it, so the drawing itself
 * stays out of the accessibility tree.
 */
@Composable
private fun ExampleSketch(declaration: HomeDeclaration) {
    BuildingSketch(
        assessment = BuildingAssessment(id = "example", title = "", profile = BuildingProfile().declaring(declaration)),
        result = NO_FINDINGS,
        animated = false,
        style = SketchStyle.ILLUSTRATION,
        contentDescription = "",
        showCaption = false,
        showLegend = false,
        showControls = false,
        interactive = false,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** What will be recorded, in one line and as editable answers, with the confirm step. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeclarationReview(
    declaration: HomeDeclaration,
    onChange: (HomeDeclaration) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val summary =
        listOfNotNull(
            stringResource(Res.string.examples_summary_material, declaration.material.label()),
            stringResource(
                Res.string.examples_summary_storeys,
                declaration.storeys?.toString() ?: stringResource(Res.string.answer_unknown),
            ),
            declaration.storeyAdded?.let { stringResource(Res.string.examples_summary_added, it.label()) },
            declaration.openGroundFloor?.let { stringResource(Res.string.examples_summary_open, it.label()) },
        ).joinToString(" · ")
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
        modifier =
            Modifier
                .fillMaxWidth()
                .border(Dimens.Hairline, StructLensTheme.palette.controlBorder, StructLensShapes.Card)
                .padding(Spacing.Lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
            Text(
                text = stringResource(Res.string.examples_record_title),
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
            )
            Text(text = summary, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
            Text(
                text = stringResource(Res.string.examples_record_note),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        Question(stringResource(Res.string.profile_q_material)) {
            // The form's usual choices, plus the example's own material when it is a rarer one.
            MaterialChoices(declaration.material, also = declaration.material) {
                onChange(declaration.copy(material = it))
            }
        }
        Question(stringResource(Res.string.profile_q_storeys)) {
            StoreysStepper(declaration.storeys) { onChange(declaration.copy(storeys = it)) }
        }
        declaration.storeyAdded?.let { added ->
            Question(stringResource(Res.string.profile_q_expansion)) {
                AnswerSelector(added) { onChange(declaration.copy(storeyAdded = it)) }
            }
        }
        declaration.openGroundFloor?.let { open ->
            Question(stringResource(Res.string.profile_q_open_ground)) {
                AnswerSelector(open) { onChange(declaration.copy(openGroundFloor = it)) }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            PrimaryButton(text = stringResource(Res.string.examples_record), onClick = onConfirm)
            SecondaryButton(text = stringResource(Res.string.cancel), onClick = onCancel)
        }
    }
}
