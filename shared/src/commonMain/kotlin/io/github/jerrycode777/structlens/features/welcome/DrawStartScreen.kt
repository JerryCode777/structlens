package io.github.jerrycode777.structlens.features.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.designsystem.BrandLockup
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.QuietButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.SettingsButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.features.inspection.PhotoStart
import io.github.jerrycode777.structlens.features.inspection.PhotoStartLinks
import io.github.jerrycode777.structlens.features.plan.freehand.FreehandPlanEditor
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.shell.LanguageToggle
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.app_name
import io.github.jerrycode777.structlens.resources.disclaimer_short
import io.github.jerrycode777.structlens.resources.draw_start_example_read
import io.github.jerrycode777.structlens.resources.draw_start_hint
import io.github.jerrycode777.structlens.resources.draw_start_read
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
 * drawn, the one main action is [onRead]: the AI reads the drawing, asks what it cannot see and
 * proposes the plan. Everything else is quiet beside it.
 *
 * @param modelLabel the name of the model step, for the quiet way straight to it.
 * @param onSeeExampleRead opens an example whose drawing is read step by step; null when the AI is
 *   set up and the owner's own drawing can be read.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrawStartScreen(
    drawing: PlanDrawing?,
    onDrawingChange: (PlanDrawing?) -> Unit,
    onRead: () -> Unit,
    modelLabel: String,
    onOpenModel: () -> Unit,
    onSeeExampleRead: (() -> Unit)?,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    photoStart: PhotoStart,
    onOpenAssessments: () -> Unit,
    onOpenExamples: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(scheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            // The keyboard of the word tool must not cover its entry row.
            .imePadding(),
    ) {
        // A tablet held upright is a tablet too: the board is framed and the words are larger there.
        val wide = maxWidth >= TABLET_WIDTH
        DrawStartContent(
            drawing,
            onDrawingChange,
            onRead,
            modelLabel,
            onOpenModel,
            onSeeExampleRead,
            wide,
            language,
            onLanguageChange,
            photoStart,
            onOpenAssessments,
            onOpenExamples,
            onOpenSettings,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawStartContent(
    drawing: PlanDrawing?,
    onDrawingChange: (PlanDrawing?) -> Unit,
    onRead: () -> Unit,
    modelLabel: String,
    onOpenModel: () -> Unit,
    onSeeExampleRead: (() -> Unit)?,
    wide: Boolean,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    photoStart: PhotoStart,
    onOpenAssessments: () -> Unit,
    onOpenExamples: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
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
            LanguageToggle(language = language, onLanguageChange = onLanguageChange, onInk = false)
            SettingsButton(stringResource(Res.string.nav_settings), onOpenSettings)
        }
        val edge = if (wide) Spacing.Section else Spacing.Lg
        Column(Modifier.padding(horizontal = edge).padding(bottom = Spacing.Sm)) {
            Text(
                text = stringResource(Res.string.draw_start_title),
                style = if (wide) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium,
                color = scheme.onBackground,
            )
            // Once the hand is drawing, the board needs the room more than the explanation does.
            if (drawing == null) {
                Text(
                    text = stringResource(Res.string.draw_start_subtitle),
                    style = if (wide) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        // On a tablet the board is a sheet with its own edge; on a phone it runs to the sides.
        val board =
            if (wide) {
                Modifier
                    .padding(horizontal = edge)
                    .clip(StructLensShapes.Card)
                    .border(Dimens.Hairline, scheme.outlineVariant, StructLensShapes.Card)
            } else {
                Modifier
            }
        FreehandPlanEditor(
            drawing = drawing,
            onDrawingChange = onDrawingChange,
            hint = stringResource(Res.string.draw_start_hint),
            ghost = true,
            modifier = Modifier.weight(1f).fillMaxWidth().then(board),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
            modifier = Modifier.fillMaxWidth().padding(horizontal = edge, vertical = Spacing.Sm),
        ) {
            if (drawing != null) {
                // One main action: have the drawing read. The rest is quiet, in one group beside it.
                val quiet: @Composable () -> Unit = {
                    QuietButton(stringResource(Res.string.welcome_my_assessments), onOpenAssessments)
                    QuietButton(modelLabel, onOpenModel)
                    if (onSeeExampleRead != null) {
                        QuietButton(stringResource(Res.string.draw_start_example_read), onSeeExampleRead)
                    }
                }
                if (wide) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // One line or nothing: where the actions leave it no room it is cut, never stacked.
                        Text(
                            text = stringResource(Res.string.draw_start_saved),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.weight(1f),
                        )
                        quiet()
                        PrimaryButton(
                            text = stringResource(Res.string.draw_start_read),
                            onClick = onRead,
                            modifier = Modifier.padding(start = Spacing.Md),
                        )
                    }
                } else {
                    PrimaryButton(
                        text = stringResource(Res.string.draw_start_read),
                        onClick = onRead,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow { quiet() }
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

/** From this width on the start gets the tablet treatment, upright or on its side. */
private val TABLET_WIDTH = 600.dp
