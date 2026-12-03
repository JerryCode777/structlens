package io.github.jerrycode777.structlens.features.profile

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
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.designsystem.ScreenHeader
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.features.plan.PlanSketchEditor
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.back
import io.github.jerrycode777.structlens.resources.inspection_demo_read_only
import io.github.jerrycode777.structlens.resources.plan_entry_body
import io.github.jerrycode777.structlens.resources.plan_entry_drawn
import io.github.jerrycode777.structlens.resources.plan_entry_edit
import io.github.jerrycode777.structlens.resources.plan_entry_open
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
    title: String,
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
                title = title,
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

/** The way to the floor plan sketch, saying what it is for and whether one is already drawn. */
@Composable
internal fun PlanEntryCard(
    hasSketch: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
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
            SecondaryButton(
                text = stringResource(if (hasSketch) Res.string.plan_entry_edit else Res.string.plan_entry_open),
                onClick = onOpen,
            )
        }
    }
}
