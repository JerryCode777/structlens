package io.github.jerrycode777.structlens.features.path

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.features.building.BuildingSketch
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.model_body
import io.github.jerrycode777.structlens.resources.model_title
import org.jetbrains.compose.resources.stringResource

/**
 * The second step: the home as a model, made of the drawing and of whatever else is known. The
 * owner turns it and looks; nothing is asked here.
 */
@Composable
fun ModelScreen(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    wide: Boolean,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Md),
            modifier =
                Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .padding(if (wide) Spacing.Section else Spacing.Lg),
        ) {
            Text(
                text = stringResource(Res.string.model_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(Res.string.model_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StructLensCard(Modifier.fillMaxWidth()) {
                BuildingModel(assessment, result, Modifier.fillMaxWidth().padding(Spacing.Lg))
            }
        }
    }
}

/**
 * The one place that decides what draws the model of a home. Today it is the sketch; the 3D view
 * takes its place here, in this one call.
 */
@Composable
private fun BuildingModel(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    modifier: Modifier = Modifier,
) {
    BuildingSketch(assessment = assessment, result = result, modifier = modifier)
}
