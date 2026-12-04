package io.github.jerrycode777.structlens.features.report

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.PlanDeclarations
import io.github.jerrycode777.structlens.core.assessment.ReportDeclaredLength
import io.github.jerrycode777.structlens.core.assessment.ReportMemberSize
import io.github.jerrycode777.structlens.core.assessment.ReportPlanExchange
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.StructLensType.sectionTitle
import io.github.jerrycode777.structlens.features.findings.dashedBorder
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.report_plan_lengths
import io.github.jerrycode777.structlens.resources.report_plan_title
import org.jetbrains.compose.resources.stringResource

/** Tag of the plan block of the report, for tests. */
internal const val PLAN_DECLARATIONS_TAG = "report-plan-declarations"

/** Tag of an answer the owner did not know or did not give, for tests. */
internal const val PLAN_UNKNOWN_ANSWER_TAG = "report-plan-unknown-answer"

/** Tag of a typical size the owner did not know, for tests. */
internal const val PLAN_UNKNOWN_SIZE_TAG = "report-plan-unknown-size"

/** What marks an answer as unknown, on the screen and on the exported page. */
internal const val UNKNOWN_ANSWER_MARK = "?"

private val LineMaxWidth = 720.dp

/**
 * The plan block of the report: each question a model asked about the drawing with the owner's
 * reply under it, the lengths the owner declared with where each was given, the sentence that says
 * two of them do not fit when that is so, and the note that names the sources. It lays out
 * [declarations] as built by the report; nothing is worded or decided here.
 */
@Composable
internal fun PlanDeclarationsPanel(declarations: PlanDeclarations) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(PLAN_DECLARATIONS_TAG)
                .dashedBorder(StructLensTheme.palette.drawingUnknownLine)
                .padding(horizontal = Spacing.Lg, vertical = 14.dp),
    ) {
        Text(
            text = stringResource(Res.string.report_plan_title),
            style = MaterialTheme.typography.sectionTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        declarations.exchanges.forEach { Exchange(it) }
        if (declarations.lengths.isNotEmpty()) {
            MonoLabel(stringResource(Res.string.report_plan_lengths))
            declarations.lengths.forEach { Line(lengthLine(it), MaterialTheme.colorScheme.onSurface) }
        }
        declarations.beams?.let { Line(it, MaterialTheme.colorScheme.onSurface) }
        if (declarations.sizes.isNotEmpty()) {
            MonoLabel(declarations.sizesHeading.uppercase())
            declarations.sizes.forEach { size ->
                if (size.isUnknown) {
                    Text(
                        text = "$UNKNOWN_ANSWER_MARK ${sizeLine(size)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = StructLensTheme.palette.drawingUnknownLine,
                        modifier = Modifier.testTag(PLAN_UNKNOWN_SIZE_TAG),
                    )
                } else {
                    Line(sizeLine(size), MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        declarations.disagreement?.let { disagreement ->
            Text(
                text = disagreement,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.widthIn(max = LineMaxWidth),
            )
        }
        Line(declarations.note, MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A question with its reply under it. An unknown reply is marked and set apart from a given one. */
@Composable
private fun Exchange(exchange: ReportPlanExchange) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xxs)) {
        Line(exchange.question, MaterialTheme.colorScheme.onSurfaceVariant)
        if (exchange.isUnknown) {
            val unknown = StructLensTheme.palette.drawingUnknownLine
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                modifier = Modifier.testTag(PLAN_UNKNOWN_ANSWER_TAG),
            ) {
                Text(text = UNKNOWN_ANSWER_MARK, style = MaterialTheme.typography.bodyMedium, color = unknown)
                Text(
                    text = exchange.answer,
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = unknown,
                )
            }
        } else {
            Text(
                text = exchange.answer,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.widthIn(max = LineMaxWidth),
            )
        }
    }
}

@Composable
private fun Line(
    text: String,
    color: Color,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = color,
        modifier = Modifier.widthIn(max = LineMaxWidth),
    )
}

/** A declared length with where the owner gave it, as one line. */
internal fun lengthLine(length: ReportDeclaredLength): String = "${length.length} · ${length.origin}"

/** The typical size of one kind of member, as one line: "Columns: 25 × 25 cm". */
internal fun sizeLine(size: ReportMemberSize): String = "${size.member}: ${size.size}"

/**
 * The plan block of the exported page. Every text is escaped: the questions are a model's words and
 * the answers the owner's, and neither may add markup.
 */
internal fun StringBuilder.appendPlanDeclarations(
    declarations: PlanDeclarations,
    heading: String,
    lengthsHeading: String,
) {
    append("<section class=\"box\">\n")
    if (heading.isNotBlank()) append("<h4>${escapeHtml(heading)}</h4>\n")
    if (declarations.exchanges.isNotEmpty()) {
        append("<dl class=\"asked\">\n")
        declarations.exchanges.forEach { exchange ->
            append("<dt>${escapeHtml(exchange.question)}</dt>\n")
            if (exchange.isUnknown) {
                append("<dd class=\"unknown\">$UNKNOWN_ANSWER_MARK ${escapeHtml(exchange.answer)}</dd>\n")
            } else {
                append("<dd>${escapeHtml(exchange.answer)}</dd>\n")
            }
        }
        append("</dl>\n")
    }
    if (declarations.lengths.isNotEmpty()) {
        if (lengthsHeading.isNotBlank()) append("<p class=\"mono\">${escapeHtml(lengthsHeading)}</p>\n")
        append("<ul>\n")
        declarations.lengths.forEach { append("<li>${escapeHtml(lengthLine(it))}</li>\n") }
        append("</ul>\n")
    }
    declarations.beams?.let { append("<p>${escapeHtml(it)}</p>\n") }
    if (declarations.sizes.isNotEmpty()) {
        append("<p class=\"mono\">${escapeHtml(declarations.sizesHeading.uppercase())}</p>\n<ul>\n")
        declarations.sizes.forEach { size ->
            if (size.isUnknown) {
                append("<li class=\"unknown\">$UNKNOWN_ANSWER_MARK ${escapeHtml(sizeLine(size))}</li>\n")
            } else {
                append("<li>${escapeHtml(sizeLine(size))}</li>\n")
            }
        }
        append("</ul>\n")
    }
    declarations.disagreement?.let { append("<p class=\"differ\">${escapeHtml(it)}</p>\n") }
    append("<p class=\"muted\">${escapeHtml(declarations.note)}</p>\n</section>\n")
}
