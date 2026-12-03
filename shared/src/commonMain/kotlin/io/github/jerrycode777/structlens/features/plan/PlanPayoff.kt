package io.github.jerrycode777.structlens.features.plan

import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.building.BuildingSketch
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.free_payoff_body
import io.github.jerrycode777.structlens.resources.free_payoff_continue
import io.github.jerrycode777.structlens.resources.free_payoff_title
import org.jetbrains.compose.resources.stringResource

internal const val PLAN_PAYOFF_TAG = "plan-payoff"

/**
 * What the owner sees right after confirming their plan: the sketch of the home, now standing on
 * the shape they drew. It is the reason to have drawn it, shown once, with the way on.
 *
 * @param animated false to show the sketch at rest, for tests and still pictures.
 */
@Composable
fun PlanConfirmedPayoff(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        // Centred on a tall screen: the sketch is the point of this page, not a header above a void.
        verticalArrangement = Arrangement.spacedBy(Spacing.Lg, Alignment.CenterVertically),
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.Lg)
                .testTag(PLAN_PAYOFF_TAG),
    ) {
        Text(stringResource(Res.string.free_payoff_title), style = MaterialTheme.typography.headlineSmall)
        Text(
            text = stringResource(Res.string.free_payoff_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BuildingSketch(
            assessment = assessment,
            result = result,
            animated = animated,
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
        )
        PrimaryButton(stringResource(Res.string.free_payoff_continue), onContinue)
    }
}
