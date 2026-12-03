package io.github.jerrycode777.structlens.features.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.designsystem.BrandLockup
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.SettingsButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.inspection.PhotoStart
import io.github.jerrycode777.structlens.features.inspection.PhotoStartLinks
import io.github.jerrycode777.structlens.features.plan.freehand.FreehandPlanEditor
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.shell.LanguageToggle
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.app_name
import io.github.jerrycode777.structlens.resources.disclaimer_short
import io.github.jerrycode777.structlens.resources.draw_start_hint
import io.github.jerrycode777.structlens.resources.draw_start_saved
import io.github.jerrycode777.structlens.resources.draw_start_subtitle
import io.github.jerrycode777.structlens.resources.draw_start_title
import io.github.jerrycode777.structlens.resources.nav_settings
import io.github.jerrycode777.structlens.resources.welcome_demo
import io.github.jerrycode777.structlens.resources.welcome_my_assessments
import org.jetbrains.compose.resources.stringResource

/**
 * Where the app starts: a board that says "draw your house", and nothing to fill in before
 * drawing. The board has the screen; around it are only the invitation above and, below, the other
 * ways in (a photo, the examples, the saved assessments) and the line that says what this is not.
 *
 * The screen keeps nothing: [drawing] is what is shown and every finished action goes to
 * [onDrawingChange], whose first call is where the caller creates the assessment. Once something is
 * drawn, [onContinue] leads on along its path.
 *
 * @param continueLabel what the button that leads on says, naming the step it goes to.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrawStartScreen(
    drawing: PlanDrawing?,
    onDrawingChange: (PlanDrawing?) -> Unit,
    continueLabel: String,
    onContinue: () -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    photoStart: PhotoStart,
    onOpenAssessments: () -> Unit,
    onOpenExamples: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxSize()
            .background(scheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            // The keyboard of the word tool must not cover its entry row.
            .imePadding(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
        ) {
            BrandLockup(
                name = stringResource(Res.string.app_name),
                ringColor = scheme.onBackground,
                frameColor = scheme.primary,
                modifier = Modifier.weight(1f),
            )
            LanguageToggle(language = language, onLanguageChange = onLanguageChange)
            SettingsButton(stringResource(Res.string.nav_settings), onOpenSettings)
        }
        Column(Modifier.padding(horizontal = Spacing.Lg).padding(bottom = Spacing.Sm)) {
            Text(
                text = stringResource(Res.string.draw_start_title),
                style = MaterialTheme.typography.headlineMedium,
                color = scheme.onBackground,
            )
            // Once the hand is drawing, the board needs the room more than the explanation does.
            if (drawing == null) {
                Text(
                    text = stringResource(Res.string.draw_start_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        FreehandPlanEditor(
            drawing = drawing,
            onDrawingChange = onDrawingChange,
            hint = stringResource(Res.string.draw_start_hint),
            ghost = true,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
        ) {
            if (drawing != null) {
                // While drawing: what was saved, then the way to the other assessments and the way on.
                Text(
                    text = stringResource(Res.string.draw_start_saved),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                ) {
                    SecondaryButton(
                        text = stringResource(Res.string.welcome_my_assessments),
                        onClick = onOpenAssessments,
                    )
                    // As wide as a phone allows, and no wider than a button should be on a tablet.
                    PrimaryButton(
                        text = continueLabel,
                        onClick = onContinue,
                        modifier = Modifier.weight(1f).widthIn(max = 360.dp),
                    )
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
                ) {
                    // For someone who would rather start with a photo, or look before doing anything.
                    PhotoStartLinks(photoStart)
                    SecondaryButton(text = stringResource(Res.string.welcome_demo), onClick = onOpenExamples)
                    SecondaryButton(
                        text = stringResource(Res.string.welcome_my_assessments),
                        onClick = onOpenAssessments,
                    )
                }
            }
            Text(
                text = stringResource(Res.string.disclaimer_short),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}
