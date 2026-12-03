package io.github.jerrycode777.structlens.features.assessments

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.assessment.buildAssessmentReport
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.designsystem.BrandLockup
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.PriorityChip
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.SettingsButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.StructLensType.footnote
import io.github.jerrycode777.structlens.features.findings.dashedBorder
import io.github.jerrycode777.structlens.features.findings.label
import io.github.jerrycode777.structlens.features.findings.ordinalCode
import io.github.jerrycode777.structlens.features.inspection.EvidenceImage
import io.github.jerrycode777.structlens.features.inspection.EvidenceImageLoader
import io.github.jerrycode777.structlens.features.inspection.PhotoStart
import io.github.jerrycode777.structlens.features.inspection.PhotoStartLinks
import io.github.jerrycode777.structlens.features.inspection.photosOfTheBuilding
import io.github.jerrycode777.structlens.features.transfer.TransferNotice
import io.github.jerrycode777.structlens.features.transfer.TransferStatus
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.app_name
import io.github.jerrycode777.structlens.resources.assessment_code
import io.github.jerrycode777.structlens.resources.assessment_saved
import io.github.jerrycode777.structlens.resources.assessment_untitled
import io.github.jerrycode777.structlens.resources.assessments_count
import io.github.jerrycode777.structlens.resources.assessments_empty
import io.github.jerrycode777.structlens.resources.assessments_new
import io.github.jerrycode777.structlens.resources.assessments_no_photos
import io.github.jerrycode777.structlens.resources.assessments_see_example
import io.github.jerrycode777.structlens.resources.assessments_subtitle
import io.github.jerrycode777.structlens.resources.assessments_title
import io.github.jerrycode777.structlens.resources.count_findings
import io.github.jerrycode777.structlens.resources.count_photos
import io.github.jerrycode777.structlens.resources.count_unknowns
import io.github.jerrycode777.structlens.resources.demo_data
import io.github.jerrycode777.structlens.resources.disclaimer_short
import io.github.jerrycode777.structlens.resources.draw_start_new
import io.github.jerrycode777.structlens.resources.nav_settings
import io.github.jerrycode777.structlens.resources.transfer_import
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val CardPhotoHeight = 150.dp
private val CodeBadgeShape = RoundedCornerShape(6.dp)

/**
 * Home screen: the owner's saved assessments as an adaptive grid, and apart from them the built-in
 * example assessments in one row that scrolls sideways, each labelled as demo data. On narrow
 * windows the ways to start (a photo first, the form-first "New assessment", an import) are pinned
 * under the list, so they are always in reach.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssessmentsScreen(
    assessments: List<BuildingAssessment>,
    resultOf: (BuildingAssessment) -> AssessmentResult,
    wide: Boolean,
    onOpen: (BuildingAssessment) -> Unit,
    photoStart: PhotoStart,
    onDraw: () -> Unit,
    onNew: () -> Unit,
    onOpenSettings: () -> Unit,
    onImport: () -> Unit,
    importNotice: TransferNotice?,
    isTransferring: Boolean,
    onOpenImported: (assessmentId: String) -> Unit = {},
    focusExamples: Boolean = false,
    onExamplesFocused: () -> Unit = {},
    thumbnailLoaderOf: (assessmentId: String) -> EvidenceImageLoader? = { null },
) {
    // The built-in examples and the owner's own assessments are two different things, shown apart.
    val examples = assessments.filter { it.isDemo }
    val saved = assessments.filterNot { it.isDemo }
    // The banner's sketch is a labelled demo case as the rule engine evaluates it, never an invented one.
    val demo = examples.firstOrNull()
    val demoResult = remember(demo) { demo?.let(resultOf) }
    val edge = if (wide) Spacing.Section else Spacing.Xl
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    // The owner's assessments come first once there are some; until then the examples lead.
    val savedFirst = saved.isNotEmpty()
    val examplesIndex = if (savedFirst) FIRST_SECTION_INDEX + 1 + saved.size else FIRST_SECTION_INDEX
    // Arriving to look at the examples: their row is brought into view, once.
    LaunchedEffect(focusExamples, examplesIndex) {
        if (focusExamples && examples.isNotEmpty()) {
            gridState.scrollToItem(examplesIndex)
            onExamplesFocused()
        }
    }
    val seeExample = { scope.launch { gridState.animateScrollToItem(examplesIndex) } }.takeIf { examples.isNotEmpty() }
    val list: @Composable (Modifier) -> Unit = { modifier ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 320.dp),
            state = gridState,
            modifier = modifier,
            contentPadding = PaddingValues(horizontal = edge, vertical = if (wide) 28.dp else Spacing.Xl),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xl),
            verticalArrangement = Arrangement.spacedBy(if (wide) Spacing.Lg else Spacing.Md),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                if (wide) {
                    AssessmentsHero(
                        demo,
                        demoResult,
                        photoStart,
                        onDraw,
                        onNew,
                        onImport,
                        importNotice,
                        isTransferring,
                        onSeeExample = seeExample?.let { see -> { see() } },
                        onOpenImported = onOpenImported,
                    )
                } else {
                    CompactHeader(onOpenSettings, onSeeExample = seeExample?.let { see -> { see() } })
                }
            }
            val exampleSection: LazyGridScope.() -> Unit = {
                if (examples.isNotEmpty()) {
                    item(key = "examples", span = { GridItemSpan(maxLineSpan) }) {
                        ExampleAssessments(examples, resultOf, onOpen, Modifier.padding(top = Spacing.Md))
                    }
                }
            }
            if (!savedFirst) exampleSection()
            item(key = "saved-heading", span = { GridItemSpan(maxLineSpan) }) {
                MonoLabel(
                    text = stringResource(Res.string.assessments_count, saved.size),
                    modifier = Modifier.padding(top = Spacing.Md),
                )
            }
            if (saved.isEmpty()) {
                item(key = "saved-empty", span = { GridItemSpan(maxLineSpan) }) { NoAssessmentsYet() }
            }
            itemsIndexed(saved, key = { _, assessment -> assessment.id }) { index, assessment ->
                AssessmentCard(
                    assessment = assessment,
                    position = index + 1,
                    result = remember(assessment) { resultOf(assessment) },
                    // Wide windows have room for the photo strip the design puts on top of each card.
                    photoHeader = wide,
                    // Each card loads only from its own assessment's folder.
                    thumbnailLoader = thumbnailLoaderOf(assessment.id),
                    onClick = { onOpen(assessment) },
                )
            }
            if (savedFirst) exampleSection()
        }
    }

    if (wide) {
        list(Modifier.fillMaxSize())
    } else {
        // The actions stay on screen however long the list is; only the cards scroll.
        Column(Modifier.fillMaxSize()) {
            list(Modifier.weight(1f))
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = edge,
                        ).padding(top = Spacing.Md, bottom = Spacing.Xl),
            ) {
                // Drawing is the way in; a photo, the form-first flow and the import stay beside it.
                PrimaryButton(
                    text = stringResource(Res.string.draw_start_new),
                    onClick = onDraw,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
                ) {
                    PhotoStartLinks(photoStart)
                    SecondaryButton(text = stringResource(Res.string.assessments_new), onClick = onNew)
                    SecondaryButton(
                        text = stringResource(Res.string.transfer_import),
                        onClick = onImport,
                        enabled = !isTransferring,
                    )
                }
                TransferStatus(importNotice, isTransferring, onOpenImported = onOpenImported)
                Text(
                    text = stringResource(Res.string.disclaimer_short),
                    style = MaterialTheme.typography.footnote,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Said in place of an empty list: what is missing and the one thing that fills it. */
@Composable
private fun NoAssessmentsYet() {
    Text(
        text = stringResource(Res.string.assessments_empty),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            Modifier
                .fillMaxWidth()
                .dashedBorder(StructLensTheme.palette.drawingUnknownLine)
                .padding(Spacing.Xl),
    )
}

/** Position of the first section in the grid: right after the banner or the header. */
private const val FIRST_SECTION_INDEX = 1

@Composable
private fun CompactHeader(
    onOpenSettings: () -> Unit,
    onSeeExample: (() -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xl), modifier = Modifier.padding(bottom = Spacing.Sm)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            BrandLockup(
                name = stringResource(Res.string.app_name),
                ringColor = MaterialTheme.colorScheme.onSurface,
                frameColor = MaterialTheme.colorScheme.primary,
            )
            SettingsButton(contentDescription = stringResource(Res.string.nav_settings), onClick = onOpenSettings)
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
            Text(
                text = stringResource(Res.string.assessments_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(Res.string.assessments_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (onSeeExample != null) {
                SecondaryButton(text = stringResource(Res.string.assessments_see_example), onClick = onSeeExample)
            }
        }
    }
}

@Composable
private fun AssessmentCard(
    assessment: BuildingAssessment,
    position: Int,
    result: AssessmentResult,
    photoHeader: Boolean,
    thumbnailLoader: EvidenceImageLoader?,
    onClick: () -> Unit,
) {
    val unknowns = remember(assessment, result) { buildAssessmentReport(assessment, result).unknowns.size }
    val status = stringResource(if (assessment.isDemo) Res.string.demo_data else Res.string.assessment_saved)
    val code = "${stringResource(Res.string.assessment_code, ordinalCode(position).padStart(3, '0'))} · $status"
    StructLensCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Column {
            if (photoHeader) CardPhotoHeader(assessment, code, thumbnailLoader)
            CardBody(assessment, result, unknowns, code.takeUnless { photoHeader })
        }
    }
}

/** Top of a wide card: the first photo, or a dashed empty strip, with the code badge over it. */
@Composable
private fun CardPhotoHeader(
    assessment: BuildingAssessment,
    code: String,
    thumbnailLoader: EvidenceImageLoader?,
) {
    val scheme = MaterialTheme.colorScheme
    val photo = assessment.evidence.firstOrNull()
    Box(Modifier.fillMaxWidth().height(CardPhotoHeight)) {
        if (photo != null) {
            EvidenceImage(
                evidence = photo,
                imageLoader = thumbnailLoader,
                contentDescription = assessment.title,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Dashed: there is nothing here yet, and the card says so instead of showing a stand-in.
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier.fillMaxSize().dashedBorder(
                        StructLensTheme.palette.drawingUnknownLine,
                        cornerRadius = 0f,
                    ),
            ) {
                Text(
                    text = stringResource(Res.string.assessments_no_photos),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        MonoLabel(
            text = code,
            color = if (assessment.isDemo) scheme.onSecondary else scheme.onSurface,
            modifier =
                Modifier
                    .padding(Spacing.Md)
                    .background(if (assessment.isDemo) scheme.secondary else scheme.surfaceVariant, CodeBadgeShape)
                    .padding(horizontal = Spacing.Sm, vertical = Spacing.Xxs),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardBody(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    unknowns: Int,
    code: String?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md), modifier = Modifier.padding(Spacing.Lg)) {
        if (code != null) MonoLabel(code)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xxs)) {
            Text(
                text = assessment.title.ifBlank { stringResource(Res.string.assessment_untitled) },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val summary = summaryOf(assessment)
            if (summary.isNotEmpty()) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        PriorityChip(result.overallPriority, result.overallPriority.label())
        Box(Modifier.fillMaxWidth().height(Dimens.Hairline).background(StructLensTheme.palette.divider))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Lg)) {
            listOf(
                pluralStringResource(
                    Res.plurals.count_photos,
                    assessment.photosOfTheBuilding,
                    assessment.photosOfTheBuilding,
                ),
                pluralStringResource(Res.plurals.count_findings, result.findings.size, result.findings.size),
                pluralStringResource(Res.plurals.count_unknowns, unknowns, unknowns),
            ).forEach { stat ->
                Text(
                    text = stat,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Only what the owner declared: an unknown place or material is left out, never filled in. */
@Composable
private fun summaryOf(assessment: BuildingAssessment): String {
    val profile = assessment.profile
    // Only what reads as a place name: a sentence stored in those fields is never shown.
    val place = profile.location.orEmpty()
    val material =
        profile.primaryMaterial
            .takeIf { it != ConstructionMaterial.UNKNOWN }
            ?.label()
            .orEmpty()
    return listOf(place, material).filter { it.isNotBlank() }.joinToString(" · ")
}
