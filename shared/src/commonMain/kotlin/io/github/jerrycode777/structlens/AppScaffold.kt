package io.github.jerrycode777.structlens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.inspectionPlanFor
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensColors
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.WideLayoutMinWidth
import io.github.jerrycode777.structlens.features.inspection.CaptureMode
import io.github.jerrycode777.structlens.features.inspection.PhotoStart
import io.github.jerrycode777.structlens.features.inspection.rememberCanTakePhoto
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.shell.NavigationRail
import io.github.jerrycode777.structlens.features.shell.SectionBar
import io.github.jerrycode777.structlens.features.shell.SystemBarAppearance
import io.github.jerrycode777.structlens.features.transfer.rememberAssessmentFileTransfer
import io.github.jerrycode777.structlens.features.welcome.WelcomeScreen
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.demo_read_only_note
import io.github.jerrycode777.structlens.resources.dismiss
import io.github.jerrycode777.structlens.resources.inspection_choose_photo
import io.github.jerrycode777.structlens.resources.notice_storage_failed
import io.github.jerrycode777.structlens.resources.photo_take
import org.jetbrains.compose.resources.stringResource

/**
 * The window: the current destination full-bleed (welcome), beside the navigation rail (wide) or on
 * its own (narrow), with the system bar treatment and the storage-failure banner on top.
 */
@Composable
internal fun AppScaffold(
    state: AppState,
    language: AppLanguage,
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

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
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

        SystemBarIcons(current, onSystemBarAppearanceChange)

        when {
            current == Screen.Welcome -> {
                val demo = DemoAssessments.unverifiedExpansion(language.content)
                WelcomeScreen(
                    demo = demo,
                    demoResult = remember(demo, language) { state.store.evaluate(demo, language.content) },
                    language = language,
                    wide = wide,
                    onLanguageChange = state.settings::selectLanguage,
                    photoStart = shown.photoStart,
                    onOpenAssessments = { navigator.open(Screen.Assessments) },
                    onOpenSettings = { navigator.open(Screen.Settings) },
                    onOpenDemo = { navigator.openFindings(demo.id) },
                )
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
        FullColourBars(current, assessment)
    }
}

/** The wide layout: the ink navigation rail and the destination beside it. */
@Composable
private fun RailLayout(shown: Shown) {
    val state = shown.state
    val navigator = state.navigator
    val assessment = shown.assessment
    val insets = WindowInsets.safeDrawing
    Row(Modifier.fillMaxSize()) {
        val findingCount =
            assessment?.let {
                remember(it) {
                    state.store
                        .evaluate(it)
                        .findings.size
                }
            }
        NavigationRail(
            items = railItems(assessment, findingCount),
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
            ExampleNote(shown)
            Box(Modifier.weight(1f)) { Destination(shown) }
        }
    }
}

/** Goes to [section] of the open assessment, the same way from the rail and from the bottom bar. */
private fun Shown.select(section: RailSection) {
    val navigator = state.navigator
    if (section == RailSection.PROFILE) {
        // Already there: reopening would replace unsaved edits with the stored profile.
        if (current !is Screen.Profile) assessment?.let(state::openProfile)
    } else {
        val go = { navigator.jumpToSection(section, assessment?.id) }
        // Leaving the profile form with unsaved changes asks first.
        if (current is Screen.Profile) state.profileForm.leave(go) else go()
    }
}

/**
 * The narrow layout: the destination, and under it the sections of the open assessment. Without a
 * rail this bar is what keeps every section, and the settings, one tap away at any width.
 */
@Composable
private fun NarrowLayout(shown: Shown) {
    val state = shown.state
    val assessment = shown.assessment
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        ExampleNote(shown)
        Box(Modifier.weight(1f)) { Destination(shown) }
        if (assessment != null && shown.current.showsSectionBar(assessment)) {
            val findingCount =
                remember(assessment) {
                    state.store
                        .evaluate(assessment)
                        .findings.size
                }
            // The list of assessments is where Back leads; the bar holds what belongs to this one.
            val items = railItems(assessment, findingCount).filter { it.key != RailSection.ASSESSMENTS.name }
            SectionBar(
                items = items,
                selectedKey = shown.current.railSection?.name,
                onSelect = { item -> shown.select(RailSection.valueOf(item.key)) },
            )
        }
    }
}

/**
 * False on the screens that are one thing from edge to edge: a photo in its viewer, a conversation
 * about one finding, and the safety screen that replaces the inspection.
 */
private fun Screen.showsSectionBar(assessment: BuildingAssessment): Boolean =
    when (this) {
        is Screen.Evidence, is Screen.FindingQuestions -> false
        is Screen.Inspection -> !inspectionPlanFor(assessment).isSuspendedForSafety
        else -> true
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
 * Tells the platform which icon color its bars need. Welcome and the evidence viewer are ink in
 * every theme; elsewhere the bars sit on a light or dark page according to the theme.
 */
@Composable
private fun SystemBarIcons(
    current: Screen,
    onSystemBarAppearanceChange: (SystemBarAppearance) -> Unit,
) {
    val appearance =
        if (current == Screen.Welcome || current is Screen.Evidence || isSystemInDarkTheme()) {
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
private fun BoxScope.FullColourBars(
    current: Screen,
    assessment: BuildingAssessment?,
) {
    val color =
        when {
            current is Screen.Evidence -> {
                StructLensColors.Ink
            }

            current is Screen.Inspection && assessment != null &&
                remember(assessment) { inspectionPlanFor(assessment).isSuspendedForSafety } -> {
                StructLensTheme.palette.attention.container
            }

            else -> {
                return
            }
        }
    Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.safeDrawing).background(color))
    if (current is Screen.Inspection) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsBottomHeight(WindowInsets.safeDrawing)
                .background(color),
        )
    }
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
