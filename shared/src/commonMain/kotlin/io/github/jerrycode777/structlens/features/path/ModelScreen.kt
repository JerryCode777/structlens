package io.github.jerrycode777.structlens.features.path

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.designsystem.ChoicePill
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.features.building.BuildingModel3d
import io.github.jerrycode777.structlens.features.building.ModelViewState
import io.github.jerrycode777.structlens.features.building.rememberModelViewState
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.model_body
import io.github.jerrycode777.structlens.resources.model_placeholder
import io.github.jerrycode777.structlens.resources.model_title
import io.github.jerrycode777.structlens.resources.roof_flat
import io.github.jerrycode777.structlens.resources.roof_question
import io.github.jerrycode777.structlens.resources.roof_sloped
import io.github.jerrycode777.structlens.resources.roof_unknown
import org.jetbrains.compose.resources.stringResource

/** What the model step offers while there is no plan to build the model from: one action, named. */
data class ModelStart(
    val label: String,
    val onStart: () -> Unit,
)

/**
 * The second step: the home as a 3D model that fills the step. Nothing around it scrolls, because
 * a finger on the model turns it. Above it is one slim header, which goes away when the model takes
 * the whole screen.
 *
 * While there is no plan to build it from, the model is a placeholder volume: a card over it says
 * so and offers [start], the one thing that changes that.
 *
 * @param fullScreen whether the caller shows this screen over everything else right now.
 * @param onFindingClick opens a finding whose pin was selected on the model.
 * @param onAppearanceChange stores a colour the owner chose; null for an example, which is never changed.
 * @param viewState the camera and the views; a caller that keeps it keeps the owner's view between visits.
 * @param onOpenFindings opens the list of all findings.
 * @param onRoofShape stores what the owner says the roof is like; null where it is not asked.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelScreen(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    wide: Boolean,
    fullScreen: Boolean = false,
    onFullScreenChange: ((Boolean) -> Unit)? = null,
    onFindingClick: ((String) -> Unit)? = null,
    onAppearanceChange: ((BuildingAppearance) -> Unit)? = null,
    start: ModelStart? = null,
    viewState: ModelViewState = rememberModelViewState(),
    onOpenFindings: (() -> Unit)? = null,
    onRoofShape: ((RoofShape) -> Unit)? = null,
) {
    // "Not sure" is an answer too: the question is not asked again on this visit.
    var roofAsked by rememberSaveable(assessment.id) { mutableStateOf(false) }
    val askRoof =
        onRoofShape != null && !roofAsked && !fullScreen &&
            assessment.profile.roofShape == RoofShape.UNKNOWN && assessment.hasPlanForTheModel
    val edge = if (wide) Spacing.Section else Spacing.Lg
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // On a tablet the words above the model are read from farther away.
        val roomy = maxWidth >= ROOMY_HEADER
        ModelStep(
            assessment,
            result,
            wide,
            roomy,
            edge,
            fullScreen,
            onFullScreenChange,
            onFindingClick,
            onAppearanceChange,
            start,
            viewState,
            onOpenFindings,
            onRoofShape,
            askRoof,
            { roofAsked = true },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelStep(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    wide: Boolean,
    roomy: Boolean,
    edge: Dp,
    fullScreen: Boolean,
    onFullScreenChange: ((Boolean) -> Unit)?,
    onFindingClick: ((String) -> Unit)?,
    onAppearanceChange: ((BuildingAppearance) -> Unit)?,
    start: ModelStart?,
    viewState: ModelViewState,
    onOpenFindings: (() -> Unit)?,
    onRoofShape: ((RoofShape) -> Unit)?,
    askRoof: Boolean,
    onRoofNotSure: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        if (!fullScreen) {
            Column(Modifier.padding(horizontal = edge).padding(top = Spacing.Md, bottom = Spacing.Sm)) {
                Text(
                    text = stringResource(Res.string.model_title),
                    style =
                        when {
                            roomy -> MaterialTheme.typography.headlineMedium
                            wide -> MaterialTheme.typography.headlineSmall
                            else -> MaterialTheme.typography.titleLarge
                        },
                    color = MaterialTheme.colorScheme.onSurface,
                )
                // On a phone the model needs the height, and its own caption says what it is.
                if (wide || roomy) {
                    Text(
                        text = stringResource(Res.string.model_body),
                        style = if (roomy) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (askRoof) {
                    // Asked where the answer is seen: the lid of the model becomes the roof at once.
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
                        itemVerticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = Spacing.Sm),
                    ) {
                        Text(
                            text = stringResource(Res.string.roof_question),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        ChoicePill(stringResource(Res.string.roof_flat), false, { onRoofShape?.invoke(RoofShape.FLAT) })
                        ChoicePill(
                            stringResource(Res.string.roof_sloped),
                            false,
                            { onRoofShape?.invoke(RoofShape.SLOPED) },
                        )
                        ChoicePill(stringResource(Res.string.roof_unknown), false, onRoofNotSure)
                    }
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            BuildingModel3d(
                assessment = assessment,
                result = result,
                state = viewState,
                onOpenFindings = onOpenFindings,
                fullScreen = fullScreen,
                onFullScreenChange = onFullScreenChange,
                onFindingClick = onFindingClick,
                onAppearanceChange = onAppearanceChange,
                modifier = Modifier.fillMaxSize(),
            )
            if (!assessment.hasPlanForTheModel && !fullScreen) {
                StructLensCard(
                    Modifier
                        .align(Alignment.Center)
                        .padding(Spacing.Lg)
                        .widthIn(max = 420.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
                        itemVerticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(Spacing.Lg),
                    ) {
                        Text(
                            text = stringResource(Res.string.model_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (start != null) PrimaryButton(text = start.label, onClick = start.onStart)
                    }
                }
            }
        }
    }
}

/** True when the model has a real ground plan to stand on: a confirmed plan, or the older grid sketch. */
val BuildingAssessment.hasPlanForTheModel: Boolean
    get() = confirmedPlan != null || planSketch?.isEmpty == false

/** From this width on the header of the model step is written for a tablet. */
private val ROOMY_HEADER = 700.dp
