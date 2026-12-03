package io.github.jerrycode777.structlens.features.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.designsystem.BrandLockup
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.SettingsButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensColors
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.gridBackground
import io.github.jerrycode777.structlens.features.building.BuildingSketch
import io.github.jerrycode777.structlens.features.inspection.PhotoStart
import io.github.jerrycode777.structlens.features.inspection.PhotoStartButtons
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.shell.LanguageToggle
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.app_name
import io.github.jerrycode777.structlens.resources.disclaimer_short
import io.github.jerrycode777.structlens.resources.nav_settings
import io.github.jerrycode777.structlens.resources.tagline
import io.github.jerrycode777.structlens.resources.welcome_demo
import io.github.jerrycode777.structlens.resources.welcome_my_assessments
import io.github.jerrycode777.structlens.resources.welcome_sketch_caption
import io.github.jerrycode777.structlens.resources.welcome_step_1
import io.github.jerrycode777.structlens.resources.welcome_step_2
import io.github.jerrycode777.structlens.resources.welcome_step_3
import io.github.jerrycode777.structlens.resources.welcome_title
import org.jetbrains.compose.resources.stringResource

/**
 * First screen. The building shown is the synthetic demo case evaluated by the real rule engine,
 * and it is labelled as such: nothing here pretends to be an analysis of the user's home.
 */
@Composable
fun WelcomeScreen(
    demo: BuildingAssessment,
    demoResult: AssessmentResult,
    language: AppLanguage,
    wide: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    photoStart: PhotoStart,
    onOpenAssessments: () -> Unit,
    onOpenExamples: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
) {
    // The welcome screen is always ink, whatever the system theme.
    StructLensTheme(darkTheme = true) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(StructLensColors.Ink)
                .gridBackground(StructLensColors.InkGridLine)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            val viewportHeight = maxHeight
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = viewportHeight)
                        .padding(Spacing.Xxl),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    BrandLockup(
                        name = stringResource(Res.string.app_name),
                        ringColor = StructLensColors.OnInk,
                        frameColor = StructLensColors.InkAccent,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                    ) {
                        LanguageToggle(language = language, onLanguageChange = onLanguageChange)
                        // The provider key lives in the settings: reachable before anything else is done.
                        if (onOpenSettings != null) {
                            SettingsButton(stringResource(Res.string.nav_settings), onOpenSettings)
                        }
                    }
                }
                if (wide) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(48.dp),
                        modifier = Modifier.widthIn(max = 1040.dp).padding(vertical = Spacing.Section),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(Spacing.Section),
                            modifier = Modifier.weight(1f),
                        ) {
                            Pitch(large = true)
                            Actions(photoStart, onOpenAssessments, onOpenExamples, Modifier.widthIn(max = 420.dp))
                        }
                        DemoSketch(demo, demoResult, Modifier.widthIn(max = 440.dp).weight(0.9f))
                    }
                    Box(Modifier)
                } else {
                    // One group, balanced between the top bar and the bottom: the sketch as large as the
                    // window allows, and the words and the actions right under it.
                    Column(
                        verticalArrangement = Arrangement.spacedBy(Spacing.Xl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.widthIn(max = 560.dp).padding(vertical = Spacing.Xl),
                    ) {
                        DemoSketch(demo, demoResult, Modifier.fillMaxWidth())
                        Pitch(large = false, modifier = Modifier.fillMaxWidth())
                        Actions(photoStart, onOpenAssessments, onOpenExamples, Modifier.fillMaxWidth())
                    }
                    Box(Modifier)
                }
            }
        }
    }
}

/**
 * The first thing anyone sees: the demo case assembling itself, and it can be turned. Its pins are
 * the real findings of the rule engine for the synthetic case, and the caption says it is one.
 */
@Composable
private fun DemoSketch(
    demo: BuildingAssessment,
    result: AssessmentResult,
    modifier: Modifier = Modifier,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        BuildingSketch(
            assessment = demo,
            result = result,
            showCaption = false,
            showLegend = false,
            showControls = false,
            modifier = Modifier.fillMaxWidth(),
        )
        MonoLabel(
            text = stringResource(Res.string.welcome_sketch_caption),
            color = StructLensColors.OnInkSubtle,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Pitch(
    large: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier) {
        MonoLabel(stringResource(Res.string.tagline), color = StructLensColors.OnInkSubtle)
        Text(
            text = stringResource(Res.string.welcome_title),
            style = if (large) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium,
            color = StructLensColors.OnInk,
        )
        // What happens and what comes back, before anything is asked.
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = Modifier.padding(top = Spacing.Xs)) {
            listOf(Res.string.welcome_step_1, Res.string.welcome_step_2, Res.string.welcome_step_3)
                .forEachIndexed { index, step ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Md)) {
                        Text(
                            text = (index + 1).toString(),
                            style = MaterialTheme.typography.titleMedium,
                            color = StructLensColors.InkAccent,
                        )
                        Text(
                            text = stringResource(step),
                            style = MaterialTheme.typography.bodyLarge,
                            color = StructLensColors.OnInkMuted,
                        )
                    }
                }
        }
    }
}

/** The photo is the way in. The saved assessments and the demo case stay one tap away. */
@Composable
private fun Actions(
    photoStart: PhotoStart,
    onOpenAssessments: () -> Unit,
    onOpenExamples: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier.fillMaxWidth()) {
        PhotoStartButtons(
            start = photoStart,
            primaryContainer = StructLensColors.OnInk,
            primaryContent = StructLensColors.Ink,
            secondaryContent = StructLensColors.OnInk,
            secondaryBorder = StructLensColors.InkBorder,
        )
        SecondaryButton(
            text = stringResource(Res.string.welcome_demo),
            onClick = onOpenExamples,
            contentColor = StructLensColors.OnInk,
            borderColor = StructLensColors.InkBorder,
            modifier = Modifier.fillMaxWidth(),
        )
        SecondaryButton(
            text = stringResource(Res.string.welcome_my_assessments),
            onClick = onOpenAssessments,
            contentColor = StructLensColors.OnInk,
            borderColor = StructLensColors.InkBorder,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = stringResource(Res.string.disclaimer_short),
            style = MaterialTheme.typography.bodySmall,
            color = StructLensColors.OnInkSubtle,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.Xxs),
        )
    }
}
