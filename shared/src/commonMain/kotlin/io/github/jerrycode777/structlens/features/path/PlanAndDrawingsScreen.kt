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
import io.github.jerrycode777.structlens.designsystem.ScreenHeader
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.drawings.DrawingsEntryCard
import io.github.jerrycode777.structlens.features.profile.PlanEntryCard
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.back
import io.github.jerrycode777.structlens.resources.path_documents_intro
import org.jetbrains.compose.resources.stringResource

/**
 * The optional third step: the two things about the building that only the owner can add. Each is
 * an entry of its own with where it stands, and each opens its own screen.
 *
 * @param onOpenPlan opens the floor plan sketch.
 * @param onOpenDrawings opens the sheets of drawings; null where there are none to open.
 */
@Composable
fun PlanAndDrawingsScreen(
    title: String,
    hasSketch: Boolean,
    sheets: Int,
    wide: Boolean,
    showBack: Boolean,
    onBack: () -> Unit,
    onOpenPlan: () -> Unit,
    onOpenDrawings: (() -> Unit)?,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
            modifier =
                Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(if (wide) Spacing.Section else Spacing.Xl),
        ) {
            ScreenHeader(
                overline = PathStepId.FLOOR_PLAN.label().uppercase(),
                title = title,
                backDescription = stringResource(Res.string.back),
                onBack = onBack.takeIf { showBack },
            )
            Text(
                text = stringResource(Res.string.path_documents_intro),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PlanEntryCard(hasSketch = hasSketch, onOpen = onOpenPlan)
            if (onOpenDrawings != null) DrawingsEntryCard(sheetCount = sheets, onOpen = onOpenDrawings)
        }
    }
}
