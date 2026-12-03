package io.github.jerrycode777.structlens.features.findings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.NumberBadge
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.ScreenHeader
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.designsystem.StructLensColors
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.StructLensType.footnote
import io.github.jerrycode777.structlens.designsystem.StructLensType.priorityHeadline
import io.github.jerrycode777.structlens.features.building.BuildingSketch
import io.github.jerrycode777.structlens.features.inspection.EvidenceImageLoader
import io.github.jerrycode777.structlens.features.inspection.EvidencePhoto
import io.github.jerrycode777.structlens.features.inspection.StagePanels
import io.github.jerrycode777.structlens.features.inspection.WithReadAloud
import io.github.jerrycode777.structlens.features.inspection.photosOfTheBuilding
import io.github.jerrycode777.structlens.features.profile.QuickProfile
import io.github.jerrycode777.structlens.features.profile.QuickProfileCard
import io.github.jerrycode777.structlens.features.profile.lacksDecisiveFacts
import io.github.jerrycode777.structlens.features.shell.FlowStep
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.assessment_untitled
import io.github.jerrycode777.structlens.resources.back
import io.github.jerrycode777.structlens.resources.count_findings
import io.github.jerrycode777.structlens.resources.count_photos
import io.github.jerrycode777.structlens.resources.demo_notice
import io.github.jerrycode777.structlens.resources.disclaimer_full
import io.github.jerrycode777.structlens.resources.finding_code
import io.github.jerrycode777.structlens.resources.findings_none
import io.github.jerrycode777.structlens.resources.findings_overall
import io.github.jerrycode777.structlens.resources.findings_overall_note
import io.github.jerrycode777.structlens.resources.findings_select
import io.github.jerrycode777.structlens.resources.nav_findings
import io.github.jerrycode777.structlens.resources.nav_report
import io.github.jerrycode777.structlens.resources.step_findings
import io.github.jerrycode777.structlens.resources.step_label
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val ListPaneWidth = 360.dp
private val DetailPaneWidth = 400.dp
private val TwoPaneMinWidth = 760.dp
private val ThreePaneMinWidth = 1080.dp

/**
 * Findings of one assessment. The layout follows the space this screen actually gets: one column
 * where the selected card expands, or the list, the detail with its trace and (if there is room)
 * the building overview side by side.
 *
 * @param showBack false when a navigation rail is on screen and already offers the way back.
 * @param initialFindingId the finding to show first, when arriving from a photo.
 * @param onAskAboutFinding opens the assistant's explanation of a finding. When it is null on a real
 *   assessment the action is shown switched off with the reason (no provider key); the demo case has none.
 * @param onOpenSettings the way to Settings offered next to an action that is off for lack of a key.
 */
@Composable
fun FindingsScreen(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    showBack: Boolean,
    onBack: () -> Unit,
    onOpenReport: () -> Unit,
    initialFindingId: String? = null,
    onAskAboutFinding: ((AssessmentFinding) -> Unit)? = null,
    quickProfile: QuickProfile? = null,
    imageLoader: EvidenceImageLoader? = null,
    onOpenSettings: (() -> Unit)? = null,
) {
    // The demo case has nothing to ask about. Anywhere else, a missing ask action means a missing key:
    // the button is then shown switched off with the reason, not hidden.
    val ask =
        when {
            onAskAboutFinding != null -> AskAboutFinding.Available(onAskAboutFinding)
            assessment.isDemo -> AskAboutFinding.Hidden
            else -> AskAboutFinding.NeedsKey(onOpenSettings)
        }
    var selectedId by rememberSaveable(assessment.id, initialFindingId) {
        mutableStateOf(initialFindingId ?: result.findings.firstOrNull()?.id)
    }

    WithReadAloud {
        FindingsLayout(
            assessment,
            result,
            selectedId,
            { selectedId = it },
            showBack,
            onBack,
            onOpenReport,
            ask,
            quickProfile,
            imageLoader,
        )
    }
}

@Composable
private fun FindingsLayout(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    selectedId: String?,
    onSelected: (String?) -> Unit,
    showBack: Boolean,
    onBack: () -> Unit,
    onOpenReport: () -> Unit,
    ask: AskAboutFinding,
    quickProfile: QuickProfile?,
    imageLoader: EvidenceImageLoader?,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= TwoPaneMinWidth) {
            WideFindings(
                assessment = assessment,
                result = result,
                selectedId = selectedId,
                showDetailPane = maxWidth >= ThreePaneMinWidth,
                // A window can be wide enough for two panes and still have no rail to go back with.
                onBack = onBack.takeIf { showBack },
                onSelect = { onSelected(it) },
                onOpenReport = onOpenReport,
                ask = ask,
                quickProfile = quickProfile,
                imageLoader = imageLoader,
            )
        } else {
            CompactFindings(
                assessment = assessment,
                result = result,
                selectedId = selectedId,
                onSelect = { onSelected(if (selectedId == it) null else it) },
                onBack = onBack.takeIf { showBack },
                onOpenReport = onOpenReport,
                ask = ask,
                quickProfile = quickProfile,
                imageLoader = imageLoader,
            )
        }
    }
}

@Composable
private fun CompactFindings(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onBack: (() -> Unit)?,
    onOpenReport: () -> Unit,
    ask: AskAboutFinding,
    quickProfile: QuickProfile?,
    imageLoader: EvidenceImageLoader?,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.Xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
    ) {
        item {
            ScreenHeader(
                overline =
                    stringResource(
                        Res.string.step_label,
                        FlowStep.FINDINGS.number,
                        FlowStep.COUNT,
                        stringResource(Res.string.step_findings),
                    ),
                title = assessment.title.ifBlank { stringResource(Res.string.assessment_untitled) },
                backDescription = stringResource(Res.string.back),
                onBack = onBack,
                trailing = { ReportButton(onOpenReport) },
            )
        }
        item { OverallPriorityCard(assessment, result) }
        // The house leads: each finding is a numbered pin on it, and a pin opens its finding below.
        item {
            StructLensCard(Modifier.fillMaxWidth()) {
                BuildingSketch(
                    assessment = assessment,
                    result = result,
                    selectedFindingId = selectedId,
                    onFindingClick = onSelect,
                    modifier = Modifier.fillMaxWidth().padding(Spacing.Lg),
                )
            }
        }
        // The photo behind the open finding follows the house, with the same finding marked on it.
        assessment.photoBehind(result.findings.firstOrNull { it.id == selectedId })?.let { photo ->
            item(key = "photo-of-selected") {
                StructLensCard(Modifier.fillMaxWidth()) {
                    FindingPhoto(
                        assessment,
                        photo,
                        result.findings,
                        imageLoader,
                        selectedId,
                        onSelect,
                        Modifier.padding(Spacing.Lg),
                    )
                }
            }
        }
        // "Insufficient information" is the next step, not the end: the two facts are asked right here.
        if (quickProfile != null && assessment.profile.lacksDecisiveFacts) {
            item { QuickProfileCard(assessment.profile, quickProfile, hasPlan = assessment.planSketch != null) }
        }
        if (assessment.isDemo) item { DemoNotice() }
        findingCards(assessment, result.findings, selectedId, expandSelected = true, onSelect = onSelect, ask = ask)
        item { Disclaimer() }
    }
}

@Composable
private fun WideFindings(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    selectedId: String?,
    showDetailPane: Boolean,
    onBack: (() -> Unit)?,
    onSelect: (String) -> Unit,
    onOpenReport: () -> Unit,
    ask: AskAboutFinding,
    quickProfile: QuickProfile?,
    imageLoader: EvidenceImageLoader?,
) {
    val selectedIndex = result.findings.indexOfFirst { it.id == selectedId }
    val selected = result.findings.getOrNull(selectedIndex)
    val hairline = MaterialTheme.colorScheme.outlineVariant

    Row(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.width(ListPaneWidth).fillMaxHeight(),
            contentPadding = PaddingValues(horizontal = Spacing.Xl, vertical = Spacing.Xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            item {
                ScreenHeader(
                    overline = stringResource(Res.string.nav_findings).uppercase(),
                    title = assessment.title.ifBlank { stringResource(Res.string.assessment_untitled) },
                    backDescription = stringResource(Res.string.back),
                    onBack = onBack,
                    // On top as well as at the end of the list: the end is a long scroll away.
                    trailing = { ReportButton(onOpenReport) },
                )
            }
            item { OverallPriorityCard(assessment, result) }
            // "Insufficient information" is the next step, not the end: the two facts are asked right here.
            if (quickProfile != null && assessment.profile.lacksDecisiveFacts) {
                item { QuickProfileCard(assessment.profile, quickProfile, hasPlan = assessment.planSketch != null) }
            }
            if (assessment.isDemo) item { DemoNotice() }
            findingCards(
                assessment,
                result.findings,
                selectedId,
                expandSelected = false,
                onSelect = onSelect,
                ask = ask,
            )
            item { PrimaryButton(stringResource(Res.string.nav_report), onOpenReport, Modifier.fillMaxWidth()) }
            item { Disclaimer() }
        }
        Box(Modifier.width(Dimens.Hairline).fillMaxHeight().background(hairline))
        val detail: @Composable () -> Unit = {
            if (selected == null) {
                Text(
                    text =
                        stringResource(
                            if (result.findings.isEmpty()) Res.string.findings_none else Res.string.findings_select,
                        ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing.Xl),
                    modifier = Modifier.widthIn(max = 760.dp),
                ) {
                    FindingTitleBlock(selected, selectedIndex + 1, large = showDetailPane.not())
                    FindingDetail(
                        finding = selected,
                        number = selectedIndex + 1,
                        sideBySide = !showDetailPane,
                        ask = ask,
                    )
                }
            }
        }
        // The house is the centre of the screen: its pins and the list select the same finding.
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Xl),
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.Section, vertical = 28.dp),
        ) {
            // The house and the photo behind the selected finding, side by side where both fit. The
            // list, the pins of the house and the marks on the photo all select the same finding.
            val photo = assessment.photoBehind(selected)
            StagePanels(
                first = { panel ->
                    BuildingSketch(
                        assessment = assessment,
                        result = result,
                        selectedFindingId = selectedId,
                        onFindingClick = onSelect,
                        modifier = panel,
                    )
                },
                second =
                    photo?.let {
                        { panel ->
                            FindingPhoto(assessment, it, result.findings, imageLoader, selectedId, onSelect, panel)
                        }
                    },
                spacing = Spacing.Xl,
            )
            // Without room for a third pane, the selected finding follows the house.
            if (!showDetailPane) detail()
        }
        if (showDetailPane) {
            Box(Modifier.width(Dimens.Hairline).fillMaxHeight().background(hairline))
            Column(
                Modifier
                    .width(DetailPaneWidth)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surface)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.Xl, vertical = Spacing.Xxl),
            ) { detail() }
        }
    }
}

private fun LazyListScope.findingCards(
    assessment: BuildingAssessment,
    findings: List<AssessmentFinding>,
    selectedId: String?,
    expandSelected: Boolean,
    onSelect: (String) -> Unit,
    ask: AskAboutFinding,
) {
    if (findings.isEmpty()) {
        item {
            Text(
                text = stringResource(Res.string.findings_none),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    itemsIndexed(findings, key = { _, finding -> finding.id }) { index, finding ->
        val isSelected = finding.id == selectedId
        StructLensCard(
            modifier = Modifier.fillMaxWidth(),
            highlighted = isSelected,
            onClick = { onSelect(finding.id) },
        ) {
            if (isSelected && expandSelected) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
                    modifier = Modifier.padding(Spacing.Lg),
                ) {
                    FindingTitleBlock(finding, index + 1, large = false)
                    FindingDetail(
                        finding = finding,
                        number = index + 1,
                        sideBySide = false,
                        ask = ask,
                    )
                }
            } else {
                FindingRow(finding, index + 1, basedOnUnclearPhoto = finding.restsOnLowQualityEvidence)
            }
        }
    }
}

/** Collapsed finding: the same numbered marker as on the sketch, short priority, code and title. */
@Composable
private fun FindingRow(
    finding: AssessmentFinding,
    number: Int,
    basedOnUnclearPhoto: Boolean,
) {
    val tone = StructLensTheme.palette.toneOf(finding.priority)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Md), modifier = Modifier.padding(14.dp)) {
        NumberBadge(number, finding.priority)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = finding.priority.shortLabel(),
                    style = MaterialTheme.typography.labelMedium,
                    color = tone.content,
                )
                MonoLabel(stringResource(Res.string.finding_code, ordinalCode(number)))
            }
            Text(
                text = finding.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (basedOnUnclearPhoto) UnclearPhotoMarker()
            val sources = finding.sources.map { it.label() }
            Text(
                text = sources.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Ink card with the overall priority. It states what the result is not, right where it is read. */
@Composable
private fun OverallPriorityCard(
    assessment: BuildingAssessment,
    result: AssessmentResult,
) {
    val accent = overallAccent(result.overallPriority)
    val counts =
        listOf(
            pluralStringResource(Res.plurals.count_findings, result.findings.size, result.findings.size),
            pluralStringResource(
                Res.plurals.count_photos,
                assessment.photosOfTheBuilding,
                assessment.photosOfTheBuilding,
            ),
        ).joinToString(" · ")
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(StructLensShapes.Card)
                .background(StructLensTheme.inkPanel)
                .padding(Spacing.Lg),
    ) {
        MonoLabel(stringResource(Res.string.findings_overall), color = StructLensColors.OnInkSubtle)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(10.dp).background(accent, CircleShape))
            Text(
                text = result.overallPriority.label(),
                style = MaterialTheme.typography.priorityHeadline,
                color = StructLensColors.OnInk,
            )
        }
        Text(
            text = "$counts. ${stringResource(Res.string.findings_overall_note)}",
            style = MaterialTheme.typography.bodyMedium,
            color = StructLensColors.OnInkMuted,
        )
    }
}

/** Dot colors that stay visible on ink. Still no green: a favourable result is gray. */
private fun overallAccent(priority: InspectionPriority) =
    when (priority) {
        InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION -> StructLensColors.InkAlert

        InspectionPriority.HIGH_INSPECTION_PRIORITY -> StructLensColors.AmberOnInk

        InspectionPriority.FURTHER_INVESTIGATION_REQUIRED -> StructLensColors.InkAccent

        InspectionPriority.INSUFFICIENT_INFORMATION,
        InspectionPriority.NO_CONCERNING_INDICATORS,
        -> StructLensColors.OnInkSubtle
    }

@Composable
private fun ReportButton(onClick: () -> Unit) {
    PrimaryButton(
        text = stringResource(Res.string.nav_report),
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.secondary,
        contentColor = MaterialTheme.colorScheme.onSecondary,
        modifier = Modifier.height(Dimens.TouchTarget),
    )
}

@Composable
internal fun DemoNotice(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.demo_notice),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
internal fun Disclaimer(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.disclaimer_full),
        style = MaterialTheme.typography.footnote,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/** The first photo [finding] rests on, if it rests on one that is still stored with the assessment. */
private fun BuildingAssessment.photoBehind(finding: AssessmentFinding?): Evidence? =
    finding?.let { evidence.firstOrNull { photo -> photo.id in it.evidenceIds } }

/** A photo behind the selected finding. Its marks select findings, as the list and the house do. */
@Composable
private fun FindingPhoto(
    assessment: BuildingAssessment,
    photo: Evidence,
    findings: List<AssessmentFinding>,
    imageLoader: EvidenceImageLoader?,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    EvidencePhoto(
        assessment = assessment,
        evidence = photo,
        imageLoader = imageLoader,
        findings = findings,
        onOpenFinding = { onSelect(it.id) },
        selectedFindingId = selectedId,
        // In a scrolling page a drag over the photo scrolls the page.
        zoomable = false,
        modifier = modifier,
    )
}
