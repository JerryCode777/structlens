package io.github.jerrycode777.structlens.features.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.building.BuildingModel3d
import io.github.jerrycode777.structlens.features.building.ModelViewState
import io.github.jerrycode777.structlens.features.building.rememberModelViewState
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.free_payoff_body
import io.github.jerrycode777.structlens.resources.free_payoff_continue
import io.github.jerrycode777.structlens.resources.free_payoff_title
import org.jetbrains.compose.resources.stringResource

internal const val PLAN_PAYOFF_TAG = "plan-payoff"

/**
 * What the owner sees right after confirming their plan: their home as a 3D model, raised from the
 * shape they drew. It is the reason to have drawn it, with the way on. The model takes all the room
 * the page has, and the whole screen when asked.
 *
 * @param animated false to show the model at rest, for tests and still pictures.
 * @param onFindingClick opens a finding selected on the model; null leaves that button out.
 * @param viewState the camera and the views; a caller that keeps it shows the same model on the model step.
 * @param onOpenFindings opens the list of all findings.
 * @param onAppearanceChange receives the appearance with a colour the owner chose on the model, to
 * be saved; null leaves painting out, because a colour that is not saved would be gone on the next screen.
 */
@Composable
fun PlanConfirmedPayoff(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    onFindingClick: ((String) -> Unit)? = null,
    onAppearanceChange: ((BuildingAppearance) -> Unit)? = null,
    viewState: ModelViewState = rememberModelViewState(),
    onOpenFindings: (() -> Unit)? = null,
) {
    var fullScreen by rememberSaveable { mutableStateOf(false) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(if (fullScreen) 0.dp else Spacing.Lg)
                .testTag(PLAN_PAYOFF_TAG),
    ) {
        if (!fullScreen) {
            Text(
                text = stringResource(Res.string.free_payoff_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(Res.string.free_payoff_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        BuildingModel3d(
            assessment = assessment,
            result = result,
            animated = animated,
            state = viewState,
            onOpenFindings = onOpenFindings,
            fullScreen = fullScreen,
            onFullScreenChange = { fullScreen = it },
            onFindingClick = onFindingClick,
            onAppearanceChange = onAppearanceChange,
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(
                        if (fullScreen) {
                            Modifier
                        } else {
                            Modifier
                                .clip(StructLensShapes.Card)
                                .border(1.dp, StructLensTheme.palette.divider, StructLensShapes.Card)
                        },
                    ),
        )
        if (!fullScreen) {
            PrimaryButton(
                stringResource(Res.string.free_payoff_continue),
                onContinue,
                modifier = Modifier.widthIn(min = 240.dp),
            )
        }
    }
}
