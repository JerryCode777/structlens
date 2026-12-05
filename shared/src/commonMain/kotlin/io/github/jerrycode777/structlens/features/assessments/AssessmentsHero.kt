package io.github.jerrycode777.structlens.features.assessments

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensColors
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.gridBackground
import io.github.jerrycode777.structlens.features.building.BuildingSketch
import io.github.jerrycode777.structlens.features.inspection.PhotoStart
import io.github.jerrycode777.structlens.features.inspection.PhotoStartLinks
import io.github.jerrycode777.structlens.features.transfer.TransferNotice
import io.github.jerrycode777.structlens.features.transfer.TransferStatus
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.assessments_hero_body
import io.github.jerrycode777.structlens.resources.assessments_hero_title
import io.github.jerrycode777.structlens.resources.assessments_new
import io.github.jerrycode777.structlens.resources.assessments_see_example
import io.github.jerrycode777.structlens.resources.draw_start_new
import io.github.jerrycode777.structlens.resources.tagline
import io.github.jerrycode777.structlens.resources.transfer_import
import io.github.jerrycode777.structlens.resources.welcome_sketch_caption
import org.jetbrains.compose.resources.stringResource

private val HeroShape = RoundedCornerShape(20.dp)
private val SketchMinHeroWidth = 760.dp
private val SketchWidth = 260.dp

/**
 * Ink banner of the wide dashboard: what you get, the ways to start (a photo first, then the
 * form-first flow and the import), and the sketch of the demo case with its real findings, labelled
 * as synthetic.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AssessmentsHero(
    demo: BuildingAssessment?,
    demoResult: AssessmentResult?,
    photoStart: PhotoStart,
    onDraw: () -> Unit,
    onNew: () -> Unit,
    onImport: () -> Unit,
    importNotice: TransferNotice?,
    isTransferring: Boolean,
    onSeeExample: (() -> Unit)? = null,
    onOpenImported: (assessmentId: String) -> Unit = {},
) {
    // Read outside the ink wrapper below, where the theme is always dark.
    val panel = StructLensTheme.inkPanel
    StructLensTheme(darkTheme = true) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .clip(HeroShape)
                .background(panel)
                .gridBackground(StructLensColors.InkGridLine)
                // Low enough that the assessments under it are on screen without scrolling.
                .padding(horizontal = 36.dp, vertical = 28.dp),
        ) {
            val roomForSketch = maxWidth >= SketchMinHeroWidth
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Xxl),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.weight(1f)) {
                    MonoLabel(stringResource(Res.string.tagline), color = StructLensColors.OnInkSubtle)
                    Text(
                        text = stringResource(Res.string.assessments_hero_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = StructLensColors.OnInk,
                        modifier = Modifier.widthIn(max = 620.dp),
                    )
                    Text(
                        text = stringResource(Res.string.assessments_hero_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = StructLensColors.OnInkMuted,
                        modifier = Modifier.widthIn(max = 620.dp),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = Spacing.Xs),
                    ) {
                        // Drawing is the way in; a photo and the form stay beside it.
                        PrimaryButton(
                            text = stringResource(Res.string.draw_start_new),
                            onClick = onDraw,
                        )
                        PhotoStartLinks(
                            photoStart,
                            StructLensColors.OnInk,
                            StructLensColors.InkBorder,
                            StructLensColors.InkRaised,
                        )
                        // For someone who would rather look first than start with a photo.
                        if (onSeeExample != null) {
                            SecondaryButton(
                                text = stringResource(Res.string.assessments_see_example),
                                onClick = onSeeExample,
                                contentColor = StructLensColors.OnInk,
                                borderColor = StructLensColors.InkBorder,
                                containerColor = StructLensColors.InkRaised,
                            )
                        }
                        SecondaryButton(
                            text = stringResource(Res.string.assessments_new),
                            onClick = onNew,
                            contentColor = StructLensColors.OnInk,
                            borderColor = StructLensColors.InkBorder,
                            containerColor = StructLensColors.InkRaised,
                        )
                        SecondaryButton(
                            text = stringResource(Res.string.transfer_import),
                            onClick = onImport,
                            enabled = !isTransferring,
                            contentColor = StructLensColors.OnInk,
                            borderColor = StructLensColors.InkBorder,
                            containerColor = StructLensColors.InkRaised,
                        )
                    }
                    TransferStatus(importNotice, isTransferring, onOpenImported = onOpenImported)
                }
                if (demo != null && demoResult != null && roomForSketch) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(SketchWidth)) {
                        BuildingSketch(
                            assessment = demo,
                            result = demoResult,
                            showCaption = false,
                            showLegend = false,
                            showControls = false,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        MonoLabel(
                            stringResource(Res.string.welcome_sketch_caption),
                            color = StructLensColors.OnInkSubtle,
                        )
                    }
                }
            }
        }
    }
}
