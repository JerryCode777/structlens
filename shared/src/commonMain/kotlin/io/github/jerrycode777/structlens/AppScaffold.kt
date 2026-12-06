package io.github.jerrycode777.structlens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.QuietButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensColors
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.WideLayoutMinWidth
import io.github.jerrycode777.structlens.designsystem.skyBackdrop
import io.github.jerrycode777.structlens.features.game.LocalGameSounds
import io.github.jerrycode777.structlens.features.game.SilentGameSounds
import io.github.jerrycode777.structlens.features.inspection.CaptureMode
import io.github.jerrycode777.structlens.features.inspection.PhotoStart
import io.github.jerrycode777.structlens.features.inspection.rememberCanTakePhoto
import io.github.jerrycode777.structlens.features.path.NextStepFooter
import io.github.jerrycode777.structlens.features.path.PathStepId
import io.github.jerrycode777.structlens.features.path.StepBar
import io.github.jerrycode777.structlens.features.path.StepState
import io.github.jerrycode777.structlens.features.path.assessmentPath
import io.github.jerrycode777.structlens.features.path.hasPhotoColours
import io.github.jerrycode777.structlens.features.path.label
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.shell.NavigationRail
import io.github.jerrycode777.structlens.features.shell.SystemBarAppearance
import io.github.jerrycode777.structlens.features.transfer.rememberAssessmentFileTransfer
import io.github.jerrycode777.structlens.features.welcome.DrawStartScreen
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.assessment_untitled
import io.github.jerrycode777.structlens.resources.demo_read_only_note
import io.github.jerrycode777.structlens.resources.dismiss
import io.github.jerrycode777.structlens.resources.drawings_entry_count
import io.github.jerrycode777.structlens.resources.drawings_entry_edit
import io.github.jerrycode777.structlens.resources.drawings_entry_open
import io.github.jerrycode777.structlens.resources.inspection_choose_photo
import io.github.jerrycode777.structlens.resources.notice_storage_failed
import io.github.jerrycode777.structlens.resources.photo_take
import io.github.jerrycode777.structlens.resources.photos_model_action
import io.github.jerrycode777.structlens.resources.photos_model_note
import io.github.jerrycode777.structlens.resources.plan_sheets_none
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The window: the current destination full-bleed (welcome), beside the navigation rail (wide) or on
 * its own (narrow), with the system bar treatment and the storage-failure banner on top.
 *
 * Only the game's own screens turn to dusk with the system's dark setting. Professional mode and the
 * settings are the firm's desk inside the same game: cream signboards and ink words by day, whatever
 * the system says, so going from the title to them never feels like another app.
 */
@Composable
internal fun AppScaffold(
    state: AppState,
    language: AppLanguage,
    onSystemBarAppearanceChange: (SystemBarAppearance) -> Unit,
) {
    val dusk = duskIn(isSystemInDarkTheme(), state.navigator.current)
    // Only the game's own screens make sounds: professional mode and the settings are always silent.
    val sounds = if (state.navigator.current.isOfTheGame()) LocalGameSounds.current else SilentGameSounds
    StructLensTheme(darkTheme = dusk) {
        CompositionLocalProvider(LocalGameSounds provides sounds) {
            ThemedScaffold(state, language, dusk, onSystemBarAppearanceChange)
        }
    }
}

/** Whether [screen] is drawn at dusk: on a screen of the game only, and only when the system is dark. */
internal fun duskIn(
    systemDark: Boolean,
    screen: Screen?,
): Boolean = systemDark && screen.isOfTheGame()

@Composable
private fun ThemedScaffold(
    state: AppState,
    language: AppLanguage,
    dusk: Boolean,
    onSystemBarAppearanceChange: (SystemBarAppearance) -> Unit,
) {
    val navigator = state.navigator
    val stored by state.store.assessments.collectAsState()
    // The demo case is built in, not stored, so it is shown in the language the app is in right now.
    val assessments = remember(stored, language) { stored.map { DemoAssessments.inLanguage(it, language.content) } }
    val agentConfiguration by state.services.agentSettings.configuration
        .collectAsState()
    val fileTransfer =
        rememberAssessmentFileTransfer(
            state = state.fileTransfer,
            scope = state.scope,
            transfer = state.services.transfer,
            staging = state.services.exportStaging,
            save = state.store::save,
            discardPhotos = state.services.photoStore::deleteAll,
        )

    val canTakePhoto = rememberCanTakePhoto()

    BoxWithConstraints(
        Modifier.fillMaxSize().skyBackdrop(MaterialTheme.colorScheme.background, StructLensTheme.palette.sky),
    ) {
        val wide = maxWidth >= WideLayoutMinWidth
        val current = navigator.current
        val assessment = current.assessmentId?.let { id -> assessments.firstOrNull { it.id == id } }
        val shown =
            Shown(
                state = state,
                current = current,
                assessment = assessment,
                assessments = assessments,
                wide = wide,
                language = language,
                hasKey = agentConfiguration.hasKey,
                fileTransfer = fileTransfer,
                photoStart = PhotoStart(canTakePhoto, state::startWithPhoto),
            )

        SystemBarIcons(current, dusk, onSystemBarAppearanceChange)

        when {
            // The front door: the title of the game, with the way to the screening of a real house on it.
            current == Screen.Welcome -> {
                GameTitleDestination(shown)
            }

            current == Screen.Start -> {
                // The guide to professional mode, the first time and whenever it is asked for again.
                ProfessionalStart(state) { onOpenGuide ->
                    DrawStartScreen(
                        drawing = state.startDrawing,
                        onDrawingChange = state::drawOnStart,
                        // The board of the assessment is where the drawing is read, asked about and confirmed.
                        onRead = { state.continueFromStartDrawing(PathStepId.FLOOR_PLAN) },
                        modelLabel = PathStepId.MODEL.label(),
                        onOpenModel = { state.continueFromStartDrawing(PathStepId.MODEL) },
                        // Without an AI set up, an example shows what reading a drawing is.
                        onSeeExampleRead =
                            { navigator.openStep(READING_EXAMPLE_ID, PathStepId.FLOOR_PLAN) }
                                .takeUnless { state.services.planInterpreter(agentConfiguration.hasKey).hasAssistant },
                        language = language,
                        onLanguageChange = state.settings::selectLanguage,
                        photoStart = shown.photoStart,
                        onOpenAssessments = { navigator.open(Screen.Assessments) },
                        onOpenSettings = { navigator.open(Screen.Settings) },
                        // The game stands on the title, not on this board: "back" from its map leads to the title.
                        onPlay = { navigator.jumpTo(Screen.Game) },
                        onOpenGuide = onOpenGuide,
                        // To the list with the row of examples in view, not into one of them.
                        onOpenExamples = {
                            state.showExamplesOnList = true
                            navigator.open(Screen.Assessments)
                        },
                    )
                }
            }

            // A level of the game takes the whole screen: its site needs it, and it has its own way back.
            current is Screen.GameLevel || current is Screen.GameBuilding -> {
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    if (current is Screen.GameLevel) GameLevelDestination(shown, current) else Destination(shown)
                }
            }

            // The map is the game's too: no rail of the screening around it.
            current == Screen.Game -> {
                Box(Modifier.fillMaxSize()) { GameMapDestination(shown) }
            }

            // The settings opened from the game: on their own, with their own way back to it.
            current == Screen.Settings && navigator.previous.isOfTheGame() -> {
                NarrowLayout(shown.withoutRail())
            }

            wide -> {
                RailLayout(shown)
            }

            else -> {
                NarrowLayout(shown)
            }
        }
        if (state.storage.failed) {
            StorageFailureBanner(
                onDismiss = state.storage::dismiss,
                modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing),
            )
        }
        FullColourBars(current)
    }
}

/** True for the screens of the game: its title, its map and its levels. */
private fun Screen?.isOfTheGame(): Boolean =
    this == Screen.Welcome || this == Screen.Game || this is Screen.GameLevel || this is Screen.GameBuilding

/** What is shown, laid out as on a phone: no rail, and each screen with its own way back. */
private fun Shown.withoutRail(): Shown =
    Shown(state, current, assessment, assessments, wide = false, language, hasKey, fileTransfer, photoStart)

/** The wide layout: the ink navigation rail and the destination beside it. */
@Composable
private fun RailLayout(shown: Shown) {
    val state = shown.state
    val navigator = state.navigator
    val assessment = shown.assessment
    val insets = WindowInsets.safeDrawing
    Row(Modifier.fillMaxSize()) {
        NavigationRail(
            items = railItems(),
            selectedKey = shown.current.railSection?.name,
            language = shown.language,
            onSelect = { item -> shown.select(RailSection.valueOf(item.key)) },
            onLanguageChange = state.settings::selectLanguage,
            // Ink runs to the side and bottom edges. The strip under the status bar stays
            // light, so the dark status icons remain readable above the rail too.
            modifier =
                Modifier
                    .windowInsetsPadding(insets.only(WindowInsetsSides.Top))
                    .background(StructLensColors.Ink)
                    .windowInsetsPadding(insets.only(WindowInsetsSides.Start + WindowInsetsSides.Bottom)),
        )
        Column(
            Modifier
                .weight(1f)
                .windowInsetsPadding(insets.only(WindowInsetsSides.End + WindowInsetsSides.Vertical)),
        ) {
            AssessmentFrame(shown)
        }
    }
}

/** Goes to a rail section. Leaving the profile form with unsaved changes asks first. */
private fun Shown.select(section: RailSection) {
    val go = { state.navigator.jumpToSection(section) }
    if (current is Screen.Profile) state.profileForm.leave(go) else go()
}

/**
 * Goes to [step] of the open assessment, with its overview underneath, so Back from any step
 * returns to the overview. Leaving the details with unsaved changes asks first.
 */
internal fun Shown.goToStep(step: PathStepId) {
    val open = assessment ?: return
    if (current.pathStep == step && current !is Screen.Evidence && current !is Screen.FindingQuestions) return
    val go = {
        // The details are edited on a working copy, started from what is stored now.
        // An example is the copy written in the app language; one's own is what is stored now.
        if (step == PathStepId.DETAILS) {
            val current = if (open.isDemo) open else state.store.find(open.id) ?: open
            state.profileForm.open(current, isNew = false)
        }
        state.navigator.openStep(open.id, step)
    }
    if (current is Screen.Profile && !open.isDemo) state.profileForm.leave(go) else go()
}

/** Goes to the overview of the open assessment, asking first when the details have unsaved changes. */
internal fun Shown.goToOverview() {
    val open = assessment ?: return
    val go = { state.navigator.openOverview(open.id) }
    if (current is Screen.Profile && !open.isDemo) state.profileForm.leave(go) else go()
}

/** The narrow layout: no rail, so the step bar of an assessment also carries the settings. */
@Composable
private fun NarrowLayout(shown: Shown) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) { AssessmentFrame(shown) }
}

/**
 * What surrounds every step of an assessment, at any width: the step bar above, the screen of the
 * step, and the button to the step that follows below. The screens themselves are not changed; an
 * assessment is one path because of what stands around them.
 */
@Composable
private fun ColumnScope.AssessmentFrame(shown: Shown) {
    val state = shown.state
    val assessment = shown.assessment
    val step = shown.current.pathStep
    // The whole-screen view belongs to the model step: any other screen ends it.
    val onModel = shown.current is Screen.Model
    LaunchedEffect(onModel) { if (!onModel) state.modelFullScreen = false }
    val modelAlone = onModel && state.modelFullScreen
    if (assessment == null || step == null || !shown.current.isFramed() || modelAlone) {
        Box(Modifier.weight(1f)) { Destination(shown) }
        return
    }
    // Findings and report are done once they have been opened.
    LaunchedEffect(assessment.id, step) { state.markVisited(assessment.id, step) }
    val result = shown.result(assessment)
    val path = assessmentPath(assessment, result, state.visitedSteps(assessment.id))
    // With an assistant the inspection ends in its own bar for the interview. A second bar under it
    // would crowd a phone, so there the way to the next step sits in the step bar.
    // The board is the first step and needs the height, so its way on is in the step bar too.
    val nextInBar =
        shown.current is Screen.Plan || (shown.current is Screen.Inspection && shown.hasKey && !assessment.isDemo)
    // The details of one's own assessment end with their own button, which saves and goes on.
    val ownDetails = shown.current is Screen.Profile && !assessment.isDemo
    StepBar(
        title = assessment.title.ifBlank { stringResource(Res.string.assessment_untitled) },
        path = path,
        current = step,
        wide = shown.wide,
        onStep = shown::goToStep,
        onOverview = shown::goToOverview,
        onOpenSettings = { state.navigator.open(Screen.Settings) }.takeUnless { shown.wide },
        showNext = nextInBar,
    )
    ExampleNote(shown)
    DrawingSheetsNote(shown, assessment)
    ModelColoursNote(shown, assessment)
    Box(Modifier.weight(1f)) { Destination(shown) }
    if (!nextInBar && !ownDetails) {
        NextStepFooter(
            current = step,
            onStep = shown::goToStep,
            onOverview = shown::goToOverview,
            currentDone = path.first { it.id == step }.state == StepState.DONE,
        )
    }
}

/**
 * False on the screens that are one thing from edge to edge: a photo in its viewer and a
 * conversation about one finding. Both are left with Back.
 */
private fun Screen.isFramed(): Boolean =
    when (this) {
        is Screen.Evidence, is Screen.FindingQuestions -> false
        else -> true
    }

/**
 * On the photos, once a photo has given the model colours: the way back to see them on it.
 */
@Composable
private fun ModelColoursNote(
    shown: Shown,
    assessment: BuildingAssessment,
) {
    if (shown.current !is Screen.Inspection || assessment.appearance?.hasPhotoColours != true) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = Spacing.Xl, vertical = Spacing.Sm),
    ) {
        Text(
            text = stringResource(Res.string.photos_model_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        SecondaryButton(
            text = stringResource(Res.string.photos_model_action),
            onClick = { shown.goToStep(PathStepId.MODEL) },
        )
    }
}

/**
 * On the board of one's own assessment: the way to the sheets of the building's drawings, the second
 * and smaller half of the first step. One slim line, so the board keeps the height.
 */
@Composable
private fun DrawingSheetsNote(
    shown: Shown,
    assessment: BuildingAssessment,
) {
    if (shown.current !is Screen.Plan || assessment.isDemo) return
    val sheets = assessment.drawings.size
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg),
    ) {
        Text(
            text =
                if (sheets == 0) {
                    stringResource(Res.string.plan_sheets_none)
                } else {
                    pluralStringResource(Res.plurals.drawings_entry_count, sheets, sheets)
                },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        QuietButton(
            text = stringResource(if (sheets == 0) Res.string.drawings_entry_open else Res.string.drawings_entry_edit),
            onClick = { shown.state.navigator.open(Screen.Drawings(assessment.id)) },
        )
    }
}

/**
 * Says on an example's findings and report that it is read-only, and offers the way to one's own.
 * The inspection of an example already says so itself.
 */
@Composable
private fun ExampleNote(shown: Shown) {
    val isExample = shown.assessment?.isDemo == true
    if (!isExample || (shown.current !is Screen.Findings && shown.current !is Screen.Report)) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = Spacing.Xl, vertical = Spacing.Sm),
    ) {
        Text(
            text = stringResource(Res.string.demo_read_only_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        val start = shown.photoStart
        SecondaryButton(
            text =
                stringResource(
                    if (start.canTakePhoto) Res.string.photo_take else Res.string.inspection_choose_photo,
                ),
            onClick = { start.onStart(if (start.canTakePhoto) CaptureMode.CAMERA else CaptureMode.LIBRARY) },
        )
    }
}

/**
 * Tells the platform which icon color its bars need. The evidence viewer is ink in every theme;
 * elsewhere the bars sit on a light or dark page according to the screen's theme.
 */
@Composable
private fun SystemBarIcons(
    current: Screen,
    dusk: Boolean,
    onSystemBarAppearanceChange: (SystemBarAppearance) -> Unit,
) {
    // The icons follow the screen's theme: dark ones over the day sky, light ones at dusk. Only the
    // evidence viewer is ink in every theme.
    val appearance =
        if (current is Screen.Evidence || dusk) {
            SystemBarAppearance.LIGHT_ICONS
        } else {
            SystemBarAppearance.DARK_ICONS
        }
    val currentOnAppearanceChange by rememberUpdatedState(onSystemBarAppearanceChange)
    LaunchedEffect(appearance) { currentOnAppearanceChange(appearance) }
}

/**
 * Full-colour screens continue under the status bar instead of leaving a band of page color. The
 * safety screen is one color top to bottom, so it also fills the navigation bar area.
 */
@Composable
private fun BoxScope.FullColourBars(current: Screen) {
    val color =
        when {
            current is Screen.Evidence -> {
                StructLensColors.Ink
            }

            else -> {
                return
            }
        }
    Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.safeDrawing).background(color))
}

/** Tells the owner that something could not be saved or deleted. It stays until dismissed. */
@Composable
private fun StorageFailureBanner(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tone = StructLensTheme.palette.attention
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier =
            modifier
                .padding(Spacing.Lg)
                .widthIn(max = 560.dp)
                .background(tone.container, StructLensShapes.Card)
                .border(Dimens.Hairline, tone.accent, StructLensShapes.Card)
                .padding(Spacing.Md),
    ) {
        Text(
            text = stringResource(Res.string.notice_storage_failed),
            style = MaterialTheme.typography.bodyMedium,
            color = tone.content,
            modifier = Modifier.weight(1f),
        )
        SecondaryButton(text = stringResource(Res.string.dismiss), onClick = onDismiss)
    }
}

/** The example whose drawing is read step by step: the home over a shop. */
internal const val READING_EXAMPLE_ID = "demo-open-ground-floor"
