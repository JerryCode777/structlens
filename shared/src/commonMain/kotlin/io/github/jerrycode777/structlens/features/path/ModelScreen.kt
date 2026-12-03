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
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.designsystem.ChoicePill
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.features.building.BuildingModel3d
import io.github.jerrycode777.structlens.features.building.ModelViewState
import io.github.jerrycode777.structlens.features.building.rememberModelViewState
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.answer_no
import io.github.jerrycode777.structlens.resources.answer_yes
import io.github.jerrycode777.structlens.resources.model_body
import io.github.jerrycode777.structlens.resources.model_placeholder
import io.github.jerrycode777.structlens.resources.model_see_example
import io.github.jerrycode777.structlens.resources.model_title
import io.github.jerrycode777.structlens.resources.roof_flat
import io.github.jerrycode777.structlens.resources.roof_question
import io.github.jerrycode777.structlens.resources.roof_sloped
import io.github.jerrycode777.structlens.resources.roof_unknown
import io.github.jerrycode777.structlens.resources.storeys_alike_question
import org.jetbrains.compose.resources.stringResource

/** What the model step offers while there is no plan to build the model from: one action, named. */
data class ModelStart(
    val label: String,
    val onStart: () -> Unit,
    /** Opens an example whose model is complete, for someone who cannot have a drawing read yet; null where that is not needed. */
    val onSeeExample: (() -> Unit)? = null,
)

/** One thing the model step asks because the answer shows on the model at once. */
private class ModelQuestion(
    val text: String,
    val answers: List<Pair<String, () -> Unit>>,
    val onNotSure: () -> Unit,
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
 * @param onStoreysAlike stores whether the other storeys have the same walls as the drawn one; null where it is not asked.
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
    onStoreysAlike: ((Answer) -> Unit)? = null,
) {
    // "Not sure" is an answer too: a question is not asked again on this visit.
    var roofAsked by rememberSaveable(assessment.id) { mutableStateOf(false) }
    var storeysAsked by rememberSaveable(assessment.id) { mutableStateOf(false) }
    val profile = assessment.profile
    val wallsDrawn =
        assessment.confirmedPlan
            ?.proposal
            ?.walls
            ?.isNotEmpty() == true
    val roofWords = stringResource(Res.string.roof_question)
    val flat = stringResource(Res.string.roof_flat)
    val sloped = stringResource(Res.string.roof_sloped)
    val storeysWords = stringResource(Res.string.storeys_alike_question)
    val yes = stringResource(Res.string.answer_yes)
    val no = stringResource(Res.string.answer_no)
    // One question at a time, each asked where its answer is seen.
    val question =
        when {
            fullScreen || !assessment.hasPlanForTheModel -> {
                null
            }

            onStoreysAlike != null && !storeysAsked && wallsDrawn && (profile.storeys ?: 1) > 1 &&
                profile.storeysAlike == Answer.UNKNOWN -> {
                ModelQuestion(
                    storeysWords,
                    listOf(yes to { onStoreysAlike(Answer.YES) }, no to { onStoreysAlike(Answer.NO) }),
                ) { storeysAsked = true }
            }

            onRoofShape != null && !roofAsked && profile.roofShape == RoofShape.UNKNOWN -> {
                ModelQuestion(
                    roofWords,
                    listOf(flat to { onRoofShape(RoofShape.FLAT) }, sloped to { onRoofShape(RoofShape.SLOPED) }),
                ) { roofAsked = true }
            }

            else -> {
                null
            }
        }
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
            question,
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
    question: ModelQuestion?,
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
                if (question != null) {
                    // Asked where the answer is seen: the model changes at once.
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
                        itemVerticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = Spacing.Sm),
                    ) {
                        Text(
                            text = question.text,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        for ((label, onAnswer) in question.answers) ChoicePill(label, false, onAnswer)
                        ChoicePill(stringResource(Res.string.roof_unknown), false, question.onNotSure)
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
                        if (start != null) {
                            PrimaryButton(text = start.label, onClick = start.onStart)
                            // Without an assistant nothing can read the drawing yet: an example shows what comes of it.
                            start.onSeeExample?.let {
                                SecondaryButton(text = stringResource(Res.string.model_see_example), onClick = it)
                            }
                        }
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
