package io.github.jerrycode777.structlens.features.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.designsystem.BackButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.features.plan.OldGridPlan
import io.github.jerrycode777.structlens.features.plan.freehand.FreehandPlan
import io.github.jerrycode777.structlens.features.plan.freehand.PlanReadOutcome
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.back
import io.github.jerrycode777.structlens.resources.inspection_demo_read_only
import io.github.jerrycode777.structlens.resources.plan_board_saved
import io.github.jerrycode777.structlens.resources.plan_board_title
import io.github.jerrycode777.structlens.resources.plan_entry_body
import io.github.jerrycode777.structlens.resources.plan_entry_drawn
import io.github.jerrycode777.structlens.resources.plan_entry_edit
import io.github.jerrycode777.structlens.resources.plan_entry_open
import io.github.jerrycode777.structlens.resources.plan_entry_see
import io.github.jerrycode777.structlens.resources.plan_entry_title
import io.github.jerrycode777.structlens.resources.plan_screen_busy
import org.jetbrains.compose.resources.stringResource

/**
 * The floor plan as a whiteboard: the drawing takes the whole screen, because one finger draws on
 * it, under a slim bar with the way back, its name and one line about saving. Nothing here scrolls.
 *
 * From the drawing the owner asks what it shows, corrects the answer and confirms it: see
 * [FreehandPlan], which this screen hosts.
 *
 * @param confirmed the plan the owner confirmed, shown over the drawing while the drawing is unchanged.
 * @param stale true when the drawing changed after [confirmed] was made from it.
 * @param interpret asks the AI what the drawing shows; null when none is set up.
 * @param onOpenSettings opens the settings, where the AI that reads the drawing is set up.
 * @param interview the questions the AI asked about this drawing and the replies so far.
 * @param onAnswer stores one reply; null as the reply is "I don't know".
 * @param onStartOver forgets the questions asked so far.
 * @param onConfirm stores the plan the owner confirmed, with who proposed it, what was asked on the way
 *   and the fingerprint of the drawing it was read from, to be confirmed against.
 * @param sendsToProvider true when asking the AI sends the drawing to a live provider.
 * @param enabled false while an analysis of this assessment is running, and for an example.
 * @param isExample true for a built-in example, which is shown and never changed.
 * @param oldGrid the plan drawn on the old grid of squares, shown read-only while nothing is drawn by hand.
 * @param profile what the owner already declared, so the review can say when an answer disagrees with it.
 * @param onSeeExample opens a built-in example whose reading is replayed; offered while no AI is set up.
 * @param startReading true to have the AI read the drawing at once on entry, once; see [FreehandPlan].
 * @param showBar false where something above this screen already shows the way back and its name:
 *   the top row is then left out, and only the line that says how the drawing is kept stays, small.
 */
@Composable
fun PlanBoardScreen(
    drawing: PlanDrawing?,
    onDrawingChange: (PlanDrawing?) -> Unit,
    onBack: () -> Unit,
    enabled: Boolean = true,
    isExample: Boolean = false,
    confirmed: ConfirmedPlan? = null,
    stale: Boolean = false,
    interpret: (suspend () -> PlanReadOutcome)? = null,
    onOpenSettings: (() -> Unit)? = null,
    interview: PlanInterview? = null,
    onAnswer: suspend (questionId: String, raw: String?) -> PlanInterview? = { _, _ -> null },
    onStartOver: (() -> Unit)? = null,
    onConfirm: (PlanProposal, PlanProposer, PlanInterview?, readFrom: Long?) -> Unit = { _, _, _, _ -> },
    sendsToProvider: Boolean = false,
    oldGrid: PlanSketch? = null,
    startReading: Boolean = false,
    showBar: Boolean = true,
    profile: BuildingProfile? = null,
    onSeeExample: (() -> Unit)? = null,
) {
    // A plan from before the whiteboard stays on screen until the owner chooses to draw it again.
    var drawingAgain by rememberSaveable { mutableStateOf(false) }
    // The keyboard of the word tool must not cover its entry row at the bottom.
    Column(Modifier.fillMaxSize().imePadding()) {
        val state =
            stringResource(
                when {
                    isExample -> Res.string.inspection_demo_read_only
                    enabled -> Res.string.plan_board_saved
                    else -> Res.string.plan_screen_busy
                },
            )
        if (showBar) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
            ) {
                BackButton(stringResource(Res.string.back), onBack)
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(Res.string.plan_board_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = state,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            Text(
                text = state,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Md, vertical = Spacing.Xxs),
            )
        }
        if (drawing == null && oldGrid != null && !drawingAgain) {
            OldGridPlan(
                oldGrid,
                onDrawAgain = { drawingAgain = true }.takeIf { enabled },
                modifier = Modifier.weight(1f),
            )
            return@Column
        }
        FreehandPlan(
            drawing = drawing,
            confirmed = confirmed,
            stale = stale,
            onDrawingChange = onDrawingChange,
            interpret = interpret,
            onOpenSettings = onOpenSettings,
            interview = interview,
            onAnswer = onAnswer,
            onStartOver = onStartOver,
            isExample = isExample,
            onConfirm = onConfirm,
            sendsToProvider = sendsToProvider,
            enabled = enabled,
            startReading = startReading,
            profile = profile,
            onSeeExample = onSeeExample,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }
}

/**
 * The way to the floor plan, saying what it is for and whether one is already drawn.
 *
 * @param isExample true for a built-in example: its plan is only looked at.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlanEntryCard(
    hasSketch: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    isExample: Boolean = false,
) {
    StructLensCard(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm), modifier = Modifier.padding(Spacing.Lg)) {
            Text(
                text = stringResource(Res.string.plan_entry_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(if (hasSketch) Res.string.plan_entry_drawn else Res.string.plan_entry_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                SecondaryButton(
                    text =
                        stringResource(
                            when {
                                isExample -> Res.string.plan_entry_see
                                hasSketch -> Res.string.plan_entry_edit
                                else -> Res.string.plan_entry_open
                            },
                        ),
                    onClick = onOpen,
                )
            }
        }
    }
}
