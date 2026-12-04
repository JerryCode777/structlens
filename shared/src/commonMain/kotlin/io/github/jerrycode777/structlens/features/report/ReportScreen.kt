package io.github.jerrycode777.structlens.features.report

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.AssessmentReport
import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.assessment.LocationContext
import io.github.jerrycode777.structlens.core.assessment.ReportAction
import io.github.jerrycode777.structlens.core.assessment.buildAssessmentReport
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.NumberBadge
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.StructLensType.screenTitle
import io.github.jerrycode777.structlens.designsystem.StructLensType.sectionTitle
import io.github.jerrycode777.structlens.features.building.BuildingModelPicture
import io.github.jerrycode777.structlens.features.drawings.reportLine
import io.github.jerrycode777.structlens.features.findings.DemoNotice
import io.github.jerrycode777.structlens.features.findings.Disclaimer
import io.github.jerrycode777.structlens.features.findings.UnclearPhotoMarker
import io.github.jerrycode777.structlens.features.findings.dashedBorder
import io.github.jerrycode777.structlens.features.findings.label
import io.github.jerrycode777.structlens.features.findings.ordinalCode
import io.github.jerrycode777.structlens.features.findings.reportLabel
import io.github.jerrycode777.structlens.features.findings.shortLabel
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.features.transfer.TransferNotice
import io.github.jerrycode777.structlens.features.transfer.TransferStatus
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.assessment_untitled
import io.github.jerrycode777.structlens.resources.count_storeys
import io.github.jerrycode777.structlens.resources.demo_data
import io.github.jerrycode777.structlens.resources.demo_notice
import io.github.jerrycode777.structlens.resources.disclaimer_full
import io.github.jerrycode777.structlens.resources.finding_based_on
import io.github.jerrycode777.structlens.resources.finding_code
import io.github.jerrycode777.structlens.resources.finding_explanations
import io.github.jerrycode777.structlens.resources.finding_limits
import io.github.jerrycode777.structlens.resources.finding_next
import io.github.jerrycode777.structlens.resources.finding_unclear_photo
import io.github.jerrycode777.structlens.resources.finding_unknown
import io.github.jerrycode777.structlens.resources.finding_why
import io.github.jerrycode777.structlens.resources.report_age
import io.github.jerrycode777.structlens.resources.report_drawings
import io.github.jerrycode777.structlens.resources.report_export
import io.github.jerrycode777.structlens.resources.report_export_note
import io.github.jerrycode777.structlens.resources.report_findings_heading
import io.github.jerrycode777.structlens.resources.report_generated_by
import io.github.jerrycode777.structlens.resources.report_limits
import io.github.jerrycode777.structlens.resources.report_location
import io.github.jerrycode777.structlens.resources.report_next_steps
import io.github.jerrycode777.structlens.resources.report_overall
import io.github.jerrycode777.structlens.resources.report_overline
import io.github.jerrycode777.structlens.resources.report_plan_lengths
import io.github.jerrycode777.structlens.resources.report_plan_title
import io.github.jerrycode777.structlens.resources.report_title
import io.github.jerrycode777.structlens.resources.report_unknowns
import io.github.jerrycode777.structlens.resources.transfer_export
import io.github.jerrycode777.structlens.resources.transfer_export_note
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val OverviewColumnWidth = 380.dp

/**
 * Preliminary screening report. It only lays out what `buildAssessmentReport` produced from the
 * rule engine result: counts, ordered next steps, unknowns and limits. Nothing is recomputed here.
 *
 * @param export saving the report as a page and the assessment as a portable file; null hides both.
 */
@Composable
fun ReportScreen(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    wide: Boolean,
    onBack: () -> Unit,
    export: ReportExport? = null,
) {
    val language = LocalAppLanguage.current.content
    val report = remember(assessment, result, language) { buildAssessmentReport(assessment, result, language) }
    val numberOfFinding =
        remember(result) {
            result.findings.withIndex().associate { (index, finding) ->
                finding.id to
                    index + 1
            }
        }
    val onUnclearPhotos =
        remember(result) { result.findings.filter { it.restsOnLowQualityEvidence }.mapTo(mutableSetOf()) { it.id } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        ReportPage(assessment, result, report, numberOfFinding, onUnclearPhotos, wide, onBack, export, maxWidth)
    }
}

/** True when a report page [pageWidth] wide has room for the body and the picture of the model side by side. */
internal fun pictureGoesBesideTheBody(pageWidth: Dp): Boolean =
    pageWidth - Spacing.Section * 2 - Spacing.Xxl - OverviewColumnWidth >= MinBodyBesidePicture

/** The least width at which the next steps of the report read as lines of text and not as a narrow strip. */
private val MinBodyBesidePicture = 480.dp

@Composable
private fun ReportPage(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    report: AssessmentReport,
    numberOfFinding: Map<String, Int>,
    onUnclearPhotos: Set<String>,
    wide: Boolean,
    onBack: () -> Unit,
    export: ReportExport?,
    pageWidth: Dp,
) {
    val besideThePicture = pictureGoesBesideTheBody(pageWidth)
    Column(
        verticalArrangement = Arrangement.spacedBy(if (wide) Spacing.Xxl else Spacing.Lg),
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = if (wide) Spacing.Section else Spacing.Xl,
                    vertical = if (wide) 28.dp else Spacing.Xl,
                ),
    ) {
        ReportHeading(assessment, report, wide, onBack)
        if (wide && besideThePicture) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xxl), verticalAlignment = Alignment.Top) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xl), modifier = Modifier.weight(1f)) {
                    ReportBody(report, numberOfFinding, onUnclearPhotos, largeTiles = true)
                }
                StructLensCard(Modifier.width(OverviewColumnWidth)) {
                    ReportSketch(assessment, result, Modifier.padding(Spacing.Xl))
                }
            }
        } else {
            // What to do comes first; the sketch, already seen on the summary, follows.
            ReportBody(report, numberOfFinding, onUnclearPhotos, largeTiles = wide)
            // On a wide page without room for both side by side the picture keeps the size it has beside the body.
            StructLensCard(if (wide) Modifier.width(OverviewColumnWidth) else Modifier.fillMaxWidth()) {
                ReportSketch(assessment, result, Modifier.padding(if (wide) Spacing.Xl else Spacing.Lg))
            }
        }
        if (export != null) ExportSection(export, report, result.findings, onUnclearPhotos, declaredFacts(assessment))
        Disclaimer()
    }
}

@Composable
private fun ReportHeading(
    assessment: BuildingAssessment,
    report: AssessmentReport,
    wide: Boolean,
    onBack: () -> Unit,
) {
    val overline =
        listOfNotNull(
            stringResource(Res.string.report_overline),
            stringResource(Res.string.demo_data).takeIf { report.isDemo },
        ).joinToString(" · ")
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) {
        // The step bar above names the assessment and leads back; here only what this page is.
        MonoLabel(overline)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
            Text(
                text = stringResource(Res.string.report_title),
                style = if (wide) MaterialTheme.typography.displaySmall else MaterialTheme.typography.screenTitle,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val facts = declaredFacts(assessment)
            if (facts.isNotEmpty()) {
                Text(
                    text = facts,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (report.isDemo) DemoNotice()
        }
    }
}

/** Only facts the owner declared. Unknown ones are listed under "what is still unknown" instead. */
@Composable
private fun declaredFacts(assessment: BuildingAssessment): String {
    val profile = assessment.profile
    return listOfNotNull(
        // Only what reads as a place name: a sentence stored in those fields is never printed.
        profile.location,
        profile.storeys?.let { pluralStringResource(Res.plurals.count_storeys, it, it) },
        profile.primaryMaterial.takeIf { it != ConstructionMaterial.UNKNOWN }?.label(),
        profile.approximateAgeYears?.let { stringResource(Res.string.report_age, it) },
    ).joinToString(" · ")
}

@Composable
private fun ReportBody(
    report: AssessmentReport,
    numberOfFinding: Map<String, Int>,
    onUnclearPhotos: Set<String>,
    largeTiles: Boolean,
) {
    val tileGap = if (largeTiles) Spacing.Md else Spacing.Sm
    val counts = report.findingCounts.entries.toList()
    val labels = counts.map { it.key.shortLabel() }
    val labelStyle = MaterialTheme.typography.bodySmall
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // The widest word of any label, with the room a tile keeps around it: what one tile needs
        // so that no label is broken inside a word.
        val tileNeeds =
            with(LocalDensity.current) {
                labels
                    .flatMap { it.split(' ') }
                    .maxOf { measurer.measure(it, labelStyle, softWrap = false).size.width }
                    .toDp()
            } + (if (largeTiles) Spacing.Lg else 10.dp) * 2 + TILE_SLACK
        // As many across as fit whole: four on a wide page, two by two or one by one where it is narrow.
        val perRow = tilesPerRow(maxWidth.value, tileNeeds.value, tileGap.value, counts.size)
        Column(verticalArrangement = Arrangement.spacedBy(tileGap)) {
            counts.chunked(perRow).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(tileGap)) {
                    row.forEach { (priority, count) -> CountTile(priority, count, largeTiles, Modifier.weight(1f)) }
                    // A last row with fewer tiles keeps them the size of the others.
                    repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }

    if (report.actions.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md)) {
            MonoLabel(stringResource(Res.string.report_next_steps))
            StructLensCard(Modifier.fillMaxWidth()) {
                Column {
                    report.actions.forEachIndexed { index, action ->
                        if (index > 0) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(
                                        Dimens.Hairline,
                                    ).background(StructLensTheme.palette.divider),
                            )
                        }
                        ActionRow(
                            action,
                            numberOfFinding,
                            basedOnUnclearPhoto = action.findingIds.any(onUnclearPhotos::contains),
                        )
                    }
                }
            }
        }
    }

    report.locationContext?.let { context ->
        DashedPanel(stringResource(Res.string.report_location), locationLines(context), marker = null)
    }
    report.planDeclarations?.let { PlanDeclarationsPanel(it) }
    if (report.drawings.isNotEmpty()) {
        val lines = report.drawings.map { reportLine(it) } + listOfNotNull(report.drawingsNote)
        DashedPanel(stringResource(Res.string.report_drawings), lines, marker = null)
    }
    if (report.unknowns.isNotEmpty()) {
        DashedPanel(stringResource(Res.string.report_unknowns), report.unknowns, marker = "?")
    }
    DashedPanel(stringResource(Res.string.report_limits), report.limitations, marker = null)
}

/**
 * How many of [count] tiles go side by side in [available] dp when each needs [tileNeeds] dp and
 * [gap] dp lie between them: all of them, half of them, or one, whichever is the most that fits.
 */
internal fun tilesPerRow(
    available: Float,
    tileNeeds: Float,
    gap: Float,
    count: Int,
): Int =
    listOf(count, (count + 1) / 2, 1)
        .filter { it >= 1 }
        .firstOrNull { perRow -> perRow * tileNeeds + (perRow - 1) * gap <= available } ?: 1

/** Room for the rounding of a measured width. */
private val TILE_SLACK = 2.dp

@Composable
private fun CountTile(
    priority: InspectionPriority,
    count: Int,
    large: Boolean,
    modifier: Modifier = Modifier,
) {
    val tone = StructLensTheme.palette.toneOf(priority)
    // A priority without findings is shown plain, so only what exists draws the eye.
    val active = count > 0
    val shape = if (large) StructLensShapes.Card else StructLensShapes.Control
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier =
            modifier
                .background(if (active) tone.container else MaterialTheme.colorScheme.surface, shape)
                .border(
                    Dimens.Hairline,
                    if (active) tone.accent.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant,
                    shape,
                ).padding(
                    horizontal = if (large) Spacing.Lg else 10.dp,
                    vertical = if (large) Spacing.Lg else Spacing.Md,
                ),
    ) {
        Text(
            text = count.toString(),
            style = if (large) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleLarge,
            color = if (active) tone.content else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = priority.shortLabel(),
            style = MaterialTheme.typography.bodySmall,
            color = if (active) tone.content else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One next step, marked with the number of the finding it comes from so it can be found on the sketch. */
@Composable
private fun ActionRow(
    action: ReportAction,
    numberOfFinding: Map<String, Int>,
    basedOnUnclearPhoto: Boolean,
) {
    val numbers = action.findingIds.mapNotNull { numberOfFinding[it] }
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = 14.dp),
    ) {
        numbers.firstOrNull()?.let { NumberBadge(it, action.priority) }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xxs), modifier = Modifier.weight(1f)) {
            Text(
                text = action.action,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val codes = numbers.map { stringResource(Res.string.finding_code, ordinalCode(it)) }
            MonoLabel("${action.priority.shortLabel().uppercase()} · ${codes.joinToString(" ")}")
            if (basedOnUnclearPhoto) UnclearPhotoMarker()
        }
    }
}

@Composable
private fun DashedPanel(
    title: String,
    lines: List<String>,
    marker: String?,
) {
    val unknownLine = StructLensTheme.palette.drawingUnknownLine
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        modifier = Modifier.fillMaxWidth().dashedBorder(unknownLine).padding(horizontal = Spacing.Lg, vertical = 14.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.sectionTitle, color = MaterialTheme.colorScheme.onSurface)
        lines.forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                if (marker != null) Text(text = marker, style = MaterialTheme.typography.bodySmall, color = unknownLine)
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.widthIn(max = 720.dp),
                )
            }
        }
    }
}

/**
 * The two ways out of the report and the state to show for them.
 *
 * @property onExportReport receives the report as a self-contained HTML page to save.
 * @property onSaveAssessmentFile saves the portable assessment file; null for the built-in demo case.
 */
class ReportExport(
    val onExportReport: (String) -> Unit,
    val onSaveAssessmentFile: (() -> Unit)?,
    val notice: TransferNotice?,
    val isBusy: Boolean,
)

@Composable
private fun ExportSection(
    export: ReportExport,
    report: AssessmentReport,
    findings: List<AssessmentFinding>,
    onUnclearPhotos: Set<String>,
    declaredFacts: String,
) {
    val labels =
        reportHtmlLabels().copy(
            drawings = stringResource(Res.string.report_drawings),
            drawingLines = report.drawings.map { reportLine(it) },
            location = stringResource(Res.string.report_location),
            locationLines = report.locationContext?.let { locationLines(it) }.orEmpty(),
            planDeclarations = stringResource(Res.string.report_plan_title),
            declaredLengths = stringResource(Res.string.report_plan_lengths),
        )
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm), modifier = Modifier.widthIn(max = 480.dp)) {
        PrimaryButton(
            text = stringResource(Res.string.report_export),
            // Built on demand, from the same report and findings the screen shows.
            onClick = {
                export.onExportReport(
                    renderReportHtml(report, findings, declaredFacts, labels, onUnclearPhotos),
                )
            },
            enabled = !export.isBusy,
            modifier = Modifier.fillMaxWidth(),
        )
        Note(stringResource(Res.string.report_export_note))
        if (export.onSaveAssessmentFile != null) {
            SecondaryButton(
                text = stringResource(Res.string.transfer_export),
                onClick = export.onSaveAssessmentFile,
                enabled = !export.isBusy,
                modifier = Modifier.fillMaxWidth(),
            )
            Note(stringResource(Res.string.transfer_export_note))
        }
        TransferStatus(export.notice, export.isBusy)
    }
}

@Composable
private fun Note(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The fixed texts of the exported page, in the language the app is shown in. */
@Composable
private fun reportHtmlLabels(): ReportHtmlLabels {
    val priorities = InspectionPriority.entries.associateWith { it.label() }
    val sources = InformationSource.entries.associateWith { it.reportLabel() }
    val codePattern = stringResource(Res.string.finding_code, CODE_PLACEHOLDER)
    return ReportHtmlLabels(
        languageTag = LocalAppLanguage.current.tag,
        overline = stringResource(Res.string.report_overline),
        heading = stringResource(Res.string.report_title),
        untitled = stringResource(Res.string.assessment_untitled),
        demoLabel = stringResource(Res.string.demo_data),
        demoNotice = stringResource(Res.string.demo_notice),
        overallPriority = stringResource(Res.string.report_overall),
        findings = stringResource(Res.string.report_findings_heading),
        whyItMatters = stringResource(Res.string.finding_why),
        possibleExplanations = stringResource(Res.string.finding_explanations),
        whatWeDoNotKnow = stringResource(Res.string.finding_unknown),
        whatToDoNext = stringResource(Res.string.finding_next),
        limitsOfScreening = stringResource(Res.string.finding_limits),
        basedOn = stringResource(Res.string.finding_based_on),
        basedOnUnclearPhoto = stringResource(Res.string.finding_unclear_photo),
        nextSteps = stringResource(Res.string.report_next_steps),
        stillUnknown = stringResource(Res.string.report_unknowns),
        limitsOfReport = stringResource(Res.string.report_limits),
        disclaimer = stringResource(Res.string.disclaimer_full),
        generatedBy = stringResource(Res.string.report_generated_by),
        findingCode = { number -> codePattern.replace(CODE_PLACEHOLDER, ordinalCode(number)) },
        priority = priorities::getValue,
        source = sources::getValue,
    )
}

// Stands in for the number while the localized code pattern ("F-%s", "H-%s") is resolved once.
private const val CODE_PLACEHOLDER = "{n}"

/** The sketch as the report shows it: the finished state at once, with its legend and caption. */
@Composable
private fun ReportSketch(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    modifier: Modifier = Modifier,
) {
    // On screen the report shows the model; the exported page keeps its own drawing of the sketch.
    BuildingModelPicture(assessment = assessment, result = result, modifier = modifier.fillMaxWidth())
}

/**
 * The location block of a report as lines: the place, what was declared about it, the answers to
 * the context questions, what is said about the seismic zone, and who all of it comes from. A
 * professional reads this, so the owner is named as the source.
 */
@Composable
internal fun locationLines(context: LocationContext): List<String> {
    val basedOn = stringResource(Res.string.finding_based_on)
    val sources = context.sources.map { it.reportLabel() }.joinToString(" · ")
    val zone =
        context.seismicZone?.let { zone ->
            listOfNotNull(zone, context.seismicZoneSource?.let { "${it.title} · ${it.publisher}" }).joinToString(" · ")
        }
    return (context.declared + context.answers).map { "${it.label}: ${it.value}" } +
        listOfNotNull(zone, context.seismicZoneNote, "$basedOn · $sources")
}
