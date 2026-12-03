package io.github.jerrycode777.structlens.features.drawings

import androidx.compose.runtime.Composable
import io.github.jerrycode777.structlens.core.assessment.ReportDrawing
import io.github.jerrycode777.structlens.core.domain.DrawingContent
import io.github.jerrycode777.structlens.core.domain.DrawingKind
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.features.findings.label
import io.github.jerrycode777.structlens.features.findings.reportLabel
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.drawings_content_columns
import io.github.jerrycode777.structlens.resources.drawings_content_dimensions
import io.github.jerrycode777.structlens.resources.drawings_content_foundation
import io.github.jerrycode777.structlens.resources.drawings_content_grid
import io.github.jerrycode777.structlens.resources.drawings_content_reinforcement
import io.github.jerrycode777.structlens.resources.drawings_content_title
import io.github.jerrycode777.structlens.resources.drawings_content_walls
import io.github.jerrycode777.structlens.resources.drawings_kind_architectural
import io.github.jerrycode777.structlens.resources.drawings_kind_other
import io.github.jerrycode777.structlens.resources.drawings_kind_structural
import io.github.jerrycode777.structlens.resources.drawings_kind_unknown
import io.github.jerrycode777.structlens.resources.report_drawing_illegible
import io.github.jerrycode777.structlens.resources.report_drawing_no_kind
import io.github.jerrycode777.structlens.resources.report_drawing_shows
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DrawingKind.label(): String =
    stringResource(
        when (this) {
            DrawingKind.ARCHITECTURAL -> Res.string.drawings_kind_architectural
            DrawingKind.STRUCTURAL -> Res.string.drawings_kind_structural
            DrawingKind.OTHER -> Res.string.drawings_kind_other
            DrawingKind.UNKNOWN -> Res.string.drawings_kind_unknown
        },
    )

@Composable
internal fun DrawingContent.label(): String =
    stringResource(
        when (this) {
            DrawingContent.GRID_AXES -> Res.string.drawings_content_grid
            DrawingContent.COLUMN_LAYOUT -> Res.string.drawings_content_columns
            DrawingContent.WALL_LAYOUT -> Res.string.drawings_content_walls
            DrawingContent.FOUNDATION_PLAN -> Res.string.drawings_content_foundation
            DrawingContent.REINFORCEMENT_DETAILS -> Res.string.drawings_content_reinforcement
            DrawingContent.DIMENSIONS -> Res.string.drawings_content_dimensions
            DrawingContent.PROFESSIONAL_TITLE_BLOCK -> Res.string.drawings_content_title
        },
    )

/** The listed things a reading saw, in the order of the list, as one comma-separated text. */
@Composable
internal fun contentsText(shows: Set<DrawingContent>): String {
    val labels = DrawingContent.entries.filter { it in shows }.map { it.label() }
    return labels.joinToString(", ")
}

/**
 * One sheet as a line of a report: its kind and who said so, then what the AI reading added, each
 * part attributed, then the owner's note in quotes.
 */
@Composable
internal fun reportLine(drawing: ReportDrawing): String {
    val aiLabel = InformationSource.AI_VISUAL_ANALYSIS.label()
    val kind =
        when (val source = drawing.kindSource) {
            null -> stringResource(Res.string.report_drawing_no_kind)
            else -> "${drawing.kind.label()} (${source.reportLabel()})"
        }
    val read =
        when {
            drawing.isLegible == false -> {
                "${stringResource(Res.string.report_drawing_illegible)} ($aiLabel)"
            }

            drawing.shows.isNotEmpty() -> {
                "${stringResource(Res.string.report_drawing_shows, contentsText(drawing.shows))} ($aiLabel)"
            }

            else -> {
                null
            }
        }
    val note = drawing.note?.let { "“$it”" }
    return listOfNotNull(kind, read, note).joinToString(" · ")
}
