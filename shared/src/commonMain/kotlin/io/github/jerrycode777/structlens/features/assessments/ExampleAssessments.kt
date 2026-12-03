package io.github.jerrycode777.structlens.features.assessments

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.PriorityChip
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.features.building.BuildingSketch
import io.github.jerrycode777.structlens.features.building.SketchStyle
import io.github.jerrycode777.structlens.features.findings.label
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.count_storeys
import io.github.jerrycode777.structlens.resources.demo_data
import io.github.jerrycode777.structlens.resources.demo_section
import io.github.jerrycode777.structlens.resources.demo_section_note
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val ExampleCardWidth = 248.dp
private val ExampleCoverHeight = 150.dp

/** The sketch is drawn at a fixed aspect; this width gives it the height of the cover. */
private val ExampleSketchWidth = 168.dp
private val BadgeShape = RoundedCornerShape(6.dp)

/**
 * The built-in example assessments, kept apart from the owner's own: a heading that says they are
 * synthetic, and one row of cards that scrolls sideways. One row however many there are, so the
 * examples never push the owner's assessments off the screen.
 */
@Composable
internal fun ExampleAssessments(
    examples: List<BuildingAssessment>,
    resultOf: (BuildingAssessment) -> AssessmentResult,
    onOpen: (BuildingAssessment) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md), modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xxs)) {
            MonoLabel(stringResource(Res.string.demo_section, examples.size))
            Text(
                text = stringResource(Res.string.demo_section_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        ) {
            examples.forEach { example ->
                ExampleAssessmentCard(
                    assessment = example,
                    result = remember(example) { resultOf(example) },
                    onClick = { onOpen(example) },
                )
            }
        }
    }
}

/**
 * One example: the sketch of its kind of home as a cover, its name, what is declared about it and
 * the priority the rule engine gives it. It always carries the demo-data label.
 */
@Composable
private fun ExampleAssessmentCard(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    StructLensCard(modifier = Modifier.width(ExampleCardWidth), onClick = onClick) {
        Column {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth().height(ExampleCoverHeight).background(scheme.surfaceVariant),
            ) {
                // A cover to look at: the card is what is pressed, and the row is what is dragged.
                BuildingSketch(
                    assessment = assessment,
                    result = result,
                    animated = false,
                    style = SketchStyle.ILLUSTRATION,
                    contentDescription = "",
                    showCaption = false,
                    showLegend = false,
                    showControls = false,
                    interactive = false,
                    modifier = Modifier.width(ExampleSketchWidth),
                )
                MonoLabel(
                    text = stringResource(Res.string.demo_data),
                    color = scheme.onSecondary,
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(Spacing.Md)
                            .background(scheme.secondary, BadgeShape)
                            .padding(horizontal = Spacing.Sm, vertical = Spacing.Xxs),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm), modifier = Modifier.padding(Spacing.Lg)) {
                Text(
                    text = assessment.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    // Always two lines tall, so every card in the row has the same height.
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = declaredFactsOf(assessment),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                PriorityChip(result.overallPriority, result.overallPriority.label())
            }
        }
    }
}

/** The declared material and storeys, each only when it is known. */
@Composable
private fun declaredFactsOf(assessment: BuildingAssessment): String {
    val profile = assessment.profile
    val material = profile.primaryMaterial.takeIf { it != ConstructionMaterial.UNKNOWN }?.label()
    val storeys = profile.storeys?.let { pluralStringResource(Res.plurals.count_storeys, it, it) }
    return listOfNotNull(material, storeys).joinToString(" · ")
}
