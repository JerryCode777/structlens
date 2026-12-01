package io.github.jerrycode777.structlens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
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
import io.github.jerrycode777.structlens.features.inspection.PhotoStart
import io.github.jerrycode777.structlens.features.inspection.rememberCanTakePhoto
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.shell.NavigationRail
import io.github.jerrycode777.structlens.features.shell.SystemBarAppearance
import io.github.jerrycode777.structlens.features.transfer.rememberAssessmentFileTransfer
import io.github.jerrycode777.structlens.features.welcome.WelcomeScreen
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.dismiss
import io.github.jerrycode777.structlens.resources.notice_storage_failed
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
                    demoFindings = remember(demo) { state.store.evaluate(demo, language.content).findings },
                    language = language,
                    wide = wide,
                    onLanguageChange = state.settings::selectLanguage,
                    photoStart = shown.photoStart,
                    onOpenAssessments = { navigator.open(Screen.Assessments) },
                    onOpenDemo = { navigator.openFindings(demo.id) },
                )
            }

            wide -> {
                RailLayout(shown)
            }

            else -> {
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) { Destination(shown) }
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
            onSelect = { item ->
                val section = RailSection.valueOf(item.key)
                if (section == RailSection.PROFILE) {
                    // Already there: reopening would replace unsaved edits with the stored profile.
                    if (shown.current !is Screen.Profile) assessment?.let(state::openProfile)
                } else {
                    val go = { navigator.jumpToSection(section, assessment?.id) }
                    // Leaving the profile form with unsaved changes asks first.
                    if (shown.current is Screen.Profile) state.profileForm.leave(go) else go()
                }
            },
            onLanguageChange = state.settings::selectLanguage,
            // Ink runs to the side and bottom edges. The strip under the status bar stays
            // light, so the dark status icons remain readable above the rail too.
            modifier =
                Modifier
                    .windowInsetsPadding(insets.only(WindowInsetsSides.Top))
                    .background(StructLensColors.Ink)
                    .windowInsetsPadding(insets.only(WindowInsetsSides.Start + WindowInsetsSides.Bottom)),
        )
        Box(
            Modifier
                .weight(1f)
                .windowInsetsPadding(insets.only(WindowInsetsSides.End + WindowInsetsSides.Vertical)),
        ) { Destination(shown) }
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
