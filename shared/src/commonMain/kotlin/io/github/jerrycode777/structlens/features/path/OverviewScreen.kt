package io.github.jerrycode777.structlens.features.path

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.ScreenHeader
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.features.building.BuildingModel3d
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.assessment_untitled
import io.github.jerrycode777.structlens.resources.back
import io.github.jerrycode777.structlens.resources.demo_data
import io.github.jerrycode777.structlens.resources.path_continue
import io.github.jerrycode777.structlens.resources.path_overview_overline
import org.jetbrains.compose.resources.stringResource

/**
 * Where an assessment opens: the sketch of the building, then its steps in order with where each
 * stands, and one button to the step to do now. From here every step is one tap away, and every
 * step leads back here.
 *
 * @param showBack false when a navigation rail already offers the way back to the list.
 */
@Composable
fun OverviewScreen(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    path: List<PathStep>,
    wide: Boolean,
    showBack: Boolean,
    onBack: () -> Unit,
    onStep: (PathStepId) -> Unit,
) {
    val toContinue = path.stepToContinue
    val overline =
        listOfNotNull(
            stringResource(Res.string.path_overview_overline),
            stringResource(Res.string.demo_data).takeIf { assessment.isDemo },
        ).joinToString(" · ")
    val sketch: @Composable (Modifier) -> Unit = { modifier ->
        StructLensCard(modifier) {
            // The model as a picture: it takes no touch here, so the page scrolls over it.
            BuildingModel3d(
                assessment = assessment,
                result = result,
                animated = false,
                interactive = false,
                showControls = false,
                modifier = Modifier.fillMaxWidth().aspectRatio(SUMMARY_MODEL_RATIO),
            )
        }
    }
    val steps: @Composable (Modifier) -> Unit = { modifier ->
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md), modifier = modifier) {
            PrimaryButton(
                text = stringResource(Res.string.path_continue, toContinue.id.label()),
                onClick = { onStep(toContinue.id) },
                modifier = Modifier.fillMaxWidth(),
            )
            path.forEach { step -> StepCard(step, isNext = step.id == toContinue.id, onClick = { onStep(step.id) }) }
        }
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Xl),
            modifier =
                Modifier
                    .widthIn(max = if (wide) 1040.dp else 640.dp)
                    .fillMaxWidth()
                    .padding(if (wide) Spacing.Section else Spacing.Xl),
        ) {
            ScreenHeader(
                overline = overline,
                title = assessment.title.ifBlank { stringResource(Res.string.assessment_untitled) },
                backDescription = stringResource(Res.string.back),
                onBack = onBack.takeIf { showBack },
            )
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xl)) {
                    sketch(Modifier.weight(1f))
                    steps(Modifier.weight(1f))
                }
            } else {
                sketch(Modifier.fillMaxWidth())
                steps(Modifier.fillMaxWidth())
            }
        }
    }
}

/** One step as a large card: its number, its name, where it stands in words, and why. */
@Composable
private fun StepCard(
    step: PathStep,
    isNext: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    StructLensCard(modifier = Modifier.fillMaxWidth(), highlighted = isNext, onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Lg),
            modifier = Modifier.fillMaxWidth().padding(Spacing.Lg),
        ) {
            StepBadge(step, emphasized = isNext)
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xxs), modifier = Modifier.weight(1f)) {
                Text(text = step.id.label(), style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                Text(
                    text = step.reason.text(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
            MonoLabel(
                text = step.state.label().uppercase(),
                color = if (step.state == StepState.NEXT) scheme.primary else scheme.onSurfaceVariant,
            )
        }
    }
}

/** Width over height of the model on the summary. */
private const val SUMMARY_MODEL_RATIO = 4f / 3f
