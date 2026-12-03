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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.designsystem.BackButton
import io.github.jerrycode777.structlens.designsystem.ScreenHeader
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.features.plan.PlanSketchEditor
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
import io.github.jerrycode777.structlens.resources.plan_entry_grid
import io.github.jerrycode777.structlens.resources.plan_entry_open
import io.github.jerrycode777.structlens.resources.plan_entry_see
import io.github.jerrycode777.structlens.resources.plan_entry_title
import io.github.jerrycode777.structlens.resources.plan_screen_busy
import io.github.jerrycode777.structlens.resources.plan_screen_overline
import io.github.jerrycode777.structlens.resources.plan_screen_saved
import org.jetbrains.compose.resources.stringResource

/**
 * The floor plan sketch of one home: the editor on a page of its own, which scrolls so the grid,
 * its tools and what was understood from the drawing all fit on a phone.
 *
 * The screen is stateless: [sketch] and how it is saved belong to the caller.
 *
 * @param showBack false when a navigation rail is on screen and already offers the way back.
 * @param enabled false while an analysis of this assessment is running; the drawing is then read-only.
 * @param isExample true for a built-in example, which is shown and never changed.
 */
@Composable
fun PlanScreen(
    sketch: PlanSketch,
    onSketchChange: (PlanSketch) -> Unit,
    showBack: Boolean,
    onBack: () -> Unit,
    wide: Boolean,
    enabled: Boolean = true,
    isExample: Boolean = false,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
            modifier =
                Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    // Narrow margins on a phone: every dp of width goes to the squares of the grid.
                    .padding(if (wide) Spacing.Section else Spacing.Lg),
        ) {
            ScreenHeader(
                overline = stringResource(Res.string.plan_screen_overline),
                backDescription = stringResource(Res.string.back),
                onBack = onBack.takeIf { showBack },
            )
            Text(
                text =
                    stringResource(
                        when {
                            isExample -> Res.string.inspection_demo_read_only
                            enabled -> Res.string.plan_screen_saved
                            else -> Res.string.plan_screen_busy
                        },
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PlanSketchEditor(
                sketch = sketch,
                onSketchChange = onSketchChange,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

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
 * @param tidy reads the drawing with the app's own geometry, without AI.
 * @param onConfirm stores the plan the owner confirmed, with who proposed it.
 * @param sendsToProvider true when asking the AI sends the drawing to a live provider.
 * @param enabled false while an analysis of this assessment is running, and for an example.
 * @param isExample true for a built-in example, which is shown and never changed.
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
    tidy: (PlanDrawing?) -> PlanReadOutcome = { PlanReadOutcome.NothingDrawn },
    onConfirm: (PlanProposal, PlanProposer) -> Unit = { _, _ -> },
    sendsToProvider: Boolean = false,
) {
    // The keyboard of the word tool must not cover its entry row at the bottom.
    Column(Modifier.fillMaxSize().imePadding()) {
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
                    text =
                        stringResource(
                            when {
                                isExample -> Res.string.inspection_demo_read_only
                                enabled -> Res.string.plan_board_saved
                                else -> Res.string.plan_screen_busy
                            },
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        FreehandPlan(
            drawing = drawing,
            confirmed = confirmed,
            stale = stale,
            onDrawingChange = onDrawingChange,
            interpret = interpret,
            tidy = tidy,
            onConfirm = onConfirm,
            sendsToProvider = sendsToProvider,
            enabled = enabled,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }
}

/**
 * The way to the floor plan, saying what it is for and whether one is already drawn.
 *
 * @param isExample true for a built-in example: its plan is only looked at.
 * @param onOpenGrid opens the older grid editor, kept while the rules still read the grid.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlanEntryCard(
    hasSketch: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    isExample: Boolean = false,
    onOpenGrid: (() -> Unit)? = null,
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
                if (onOpenGrid != null) {
                    SecondaryButton(text = stringResource(Res.string.plan_entry_grid), onClick = onOpenGrid)
                }
            }
        }
    }
}
