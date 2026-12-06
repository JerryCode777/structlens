package io.github.jerrycode777.structlens.features.welcome

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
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
import io.github.jerrycode777.structlens.resources.back_to_town
import io.github.jerrycode777.structlens.resources.demo_access_drawing_note
import io.github.jerrycode777.structlens.resources.disclaimer_short
import io.github.jerrycode777.structlens.resources.draw_start_example_read
import io.github.jerrycode777.structlens.resources.draw_start_hint
import io.github.jerrycode777.structlens.resources.draw_start_read
import io.github.jerrycode777.structlens.resources.draw_start_saved
import io.github.jerrycode777.structlens.resources.draw_start_subtitle
import io.github.jerrycode777.structlens.resources.draw_start_title
import io.github.jerrycode777.structlens.resources.nav_settings
import io.github.jerrycode777.structlens.resources.pro_guide_open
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
 * @param throughDemoAccess the drawing would be read through the contest demo access; one small line
 *   then says so, since what is sent passes through the author's server.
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
    onPlay: () -> Unit,
    onOpenGuide: () -> Unit = {},
    throughDemoAccess: Boolean = false,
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
            onPlay,
            onOpenGuide,
            throughDemoAccess,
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
    onPlay: () -> Unit,
    onOpenGuide: () -> Unit,
    throughDemoAccess: Boolean,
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
            SettingsButton(
                stringResource(Res.string.nav_settings),
                onOpenSettings,
                Modifier.guideSpot(GuideSpot.SETTINGS),
            )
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
                    GuideButton(onOpenGuide)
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
                        PlayButton(onPlay, Modifier.padding(start = Spacing.Md))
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
                    PlayButton(onPlay, Modifier.fillMaxWidth())
                    FlowRow { quiet() }
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
                ) {
                    // The game is a way in of its own, as plain to see as the others and not above the board.
                    PlayButton(onPlay)
                    // For someone who would rather start with a photo, or look before doing anything.
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                        modifier = Modifier.guideSpot(GuideSpot.PHOTO),
                    ) { PhotoStartLinks(photoStart) }
                    SecondaryButton(
                        text = stringResource(Res.string.welcome_demo),
                        onClick = onOpenExamples,
                        modifier = Modifier.guideSpot(GuideSpot.EXAMPLES),
                    )
                    SecondaryButton(
                        text = stringResource(Res.string.welcome_my_assessments),
                        onClick = onOpenAssessments,
                        modifier = Modifier.guideSpot(GuideSpot.ASSESSMENTS),
                    )
                    GuideButton(onOpenGuide)
                }
            }
            // Where the drawing will go when it is read: said once, small, beside the disclaimer.
            if (throughDemoAccess) {
                Text(
                    text = stringResource(Res.string.demo_access_drawing_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.testTag(DEMO_ACCESS_NOTE_TAG),
                )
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

/**
 * The way into the building game: a button as solid as the one that has a drawing read, with a
 * small frame drawn on it, so that it is seen as its own thing and not as one more link.
 */
@Composable
private fun PlayButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm, Alignment.CenterHorizontally),
        modifier =
            modifier
                .heightIn(min = Dimens.TouchTarget)
                .clip(StructLensShapes.Control)
                .background(scheme.primaryContainer)
                .clickable(role = Role.Button, onClick = onClick)
                .testTag(PLAY_TAG)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
    ) {
        Canvas(Modifier.size(PlayMark)) {
            // A frame of the game: two columns, a beam and a brace, with a joint at every end.
            val line = size.minDimension * MARK_LINE
            val left = size.width * MARK_INSET
            val right = size.width * (1 - MARK_INSET)
            val top = size.height * MARK_TOP
            val ground = size.height * (1 - MARK_INSET / 2)
            val colour = scheme.onPrimaryContainer
            drawLine(colour, Offset(left, ground), Offset(left, top), line, StrokeCap.Round)
            drawLine(colour, Offset(right, ground), Offset(right, top), line, StrokeCap.Round)
            drawLine(colour, Offset(left, top), Offset(right, top), line, StrokeCap.Round)
            drawLine(colour, Offset(left, ground), Offset(right, top), line / 2, StrokeCap.Round)
            for (joint in listOf(Offset(left, top), Offset(right, top))) {
                drawCircle(scheme.primaryContainer, line, joint)
                drawCircle(colour, line, joint, style = Stroke(line / 2))
            }
        }
        Text(
            text = stringResource(Res.string.back_to_town),
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onPrimaryContainer,
        )
    }
}

/** The guide to this mode, told the first time, to be seen again from here. */
@Composable
private fun GuideButton(onClick: () -> Unit) {
    QuietButton(
        stringResource(Res.string.pro_guide_open),
        onClick,
        modifier = Modifier.testTag(PRO_GUIDE_OPEN_TAG),
    )
}

internal const val PLAY_TAG = "start-play"
internal const val PRO_GUIDE_OPEN_TAG = "pro-guide-open"
internal const val DEMO_ACCESS_NOTE_TAG = "start-demo-access-note"
private val PlayMark = 22.dp
private const val MARK_LINE = 0.12f
private const val MARK_INSET = 0.16f
private const val MARK_TOP = 0.24f
