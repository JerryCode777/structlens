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
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.designsystem.BrandLockup
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensColors
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.gridBackground
import io.github.jerrycode777.structlens.features.building.IsoBuilding
import io.github.jerrycode777.structlens.features.building.buildingDescription
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.shell.LanguageToggle
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.app_name
import io.github.jerrycode777.structlens.resources.disclaimer_short
import io.github.jerrycode777.structlens.resources.tagline
import io.github.jerrycode777.structlens.resources.welcome_body
import io.github.jerrycode777.structlens.resources.welcome_demo
import io.github.jerrycode777.structlens.resources.welcome_sketch_caption
import io.github.jerrycode777.structlens.resources.welcome_start
import io.github.jerrycode777.structlens.resources.welcome_title
import org.jetbrains.compose.resources.stringResource

/**
 * First screen. The building shown is the synthetic demo case evaluated by the real rule engine,
 * and it is labelled as such: nothing here pretends to be an analysis of the user's home.
 */
@Composable
fun WelcomeScreen(
    demo: BuildingAssessment,
    demoFindings: List<AssessmentFinding>,
    language: AppLanguage,
    wide: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onStart: () -> Unit,
    onOpenDemo: () -> Unit,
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
                    LanguageToggle(language = language, onLanguageChange = onLanguageChange)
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
                            Actions(onStart, onOpenDemo, Modifier.widthIn(max = 360.dp))
                        }
                        DemoSketch(demo, demoFindings, Modifier.widthIn(max = 400.dp).weight(0.8f))
                    }
                    Box(Modifier)
                } else {
                    DemoSketch(demo, demoFindings, Modifier.widthIn(max = 280.dp).padding(vertical = Spacing.Sm))
                    Pitch(large = false, modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.Xxl))
                    Actions(onStart, onOpenDemo, Modifier.widthIn(max = 480.dp))
                }
            }
        }
    }
}

@Composable
private fun DemoSketch(
    demo: BuildingAssessment,
    findings: List<AssessmentFinding>,
    modifier: Modifier = Modifier,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        IsoBuilding(
            profile = demo.profile,
            findings = findings,
            contentDescription = buildingDescription(demo.profile, findings),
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
        Text(
            text = stringResource(Res.string.welcome_body),
            style = MaterialTheme.typography.bodyLarge,
            color = StructLensColors.OnInkMuted,
        )
    }
}

@Composable
private fun Actions(
    onStart: () -> Unit,
    onOpenDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier.fillMaxWidth()) {
        PrimaryButton(
            text = stringResource(Res.string.welcome_start),
            onClick = onStart,
            containerColor = StructLensColors.OnInk,
            contentColor = StructLensColors.Ink,
            modifier = Modifier.fillMaxWidth(),
        )
        SecondaryButton(
            text = stringResource(Res.string.welcome_demo),
            onClick = onOpenDemo,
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
