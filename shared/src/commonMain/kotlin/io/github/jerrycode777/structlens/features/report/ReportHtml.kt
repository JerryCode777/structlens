package io.github.jerrycode777.structlens.features.report

import io.github.jerrycode777.structlens.core.assessment.AssessmentReport
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority

/**
 * Every fixed text of the exported report, already in the owner's language. Passing them in keeps
 * [renderReportHtml] a pure function that needs no resources and can be tested anywhere.
 */
data class ReportHtmlLabels(
    val languageTag: String,
    val overline: String,
    val heading: String,
    val untitled: String,
    val demoLabel: String,
    val demoNotice: String,
    val overallPriority: String,
    val findings: String,
    val whyItMatters: String,
    val possibleExplanations: String,
    val whatWeDoNotKnow: String,
    val whatToDoNext: String,
    val limitsOfScreening: String,
    val basedOn: String,
    /** Marks a finding that rests on a photo that could not be read well. */
    val basedOnUnclearPhoto: String,
    val nextSteps: String,
    val stillUnknown: String,
    val limitsOfReport: String,
    val disclaimer: String,
    val generatedBy: String,
    val findingCode: (Int) -> String,
    val priority: (InspectionPriority) -> String,
    val source: (InformationSource) -> String,
    /** Heading of the list of attached drawings. */
    val drawings: String = "",
    /** One line per attached sheet, already worded: its kind, who said so and what an AI reading added. */
    val drawingLines: List<String> = emptyList(),
    /** Heading and lines of the location block; no lines, no block. */
    val location: String = "",
    val locationLines: List<String> = emptyList(),
    /** Heading of the block about the drawn plan: what was asked, what was answered, declared lengths. */
    val planDeclarations: String = "",
    /** Heading of the declared lengths inside that block. */
    val declaredLengths: String = "",
)

/**
 * The report as one self-contained HTML page: inline styles, no scripts and no external resources,
 * so it opens offline in any browser and prints or saves as PDF from there.
 *
 * It only lays out what the rule engine and [AssessmentReport] already hold. Every text that came
 * from the owner, a model or the engine is escaped, so nothing in an assessment can add markup.
 *
 * @param declaredFacts one line with what the owner declared about the building, or blank.
 * @param findingsOnUnclearPhotos ids of the findings to mark as resting on an unclear photo.
 */
fun renderReportHtml(
    report: AssessmentReport,
    findings: List<AssessmentFinding>,
    declaredFacts: String,
    labels: ReportHtmlLabels,
    findingsOnUnclearPhotos: Set<String> = emptySet(),
): String {
    val title = report.title.ifBlank { labels.untitled }
    val numberOf = findings.withIndex().associate { (index, finding) -> finding.id to index + 1 }
    return buildString {
        append("<!DOCTYPE html>\n<html lang=\"${escapeHtml(labels.languageTag)}\">\n<head>\n")
        append("<meta charset=\"utf-8\">\n<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
        append("<title>${escapeHtml(title)}</title>\n<style>$STYLE</style>\n</head>\n<body>\n<main>\n")

        val overline = listOfNotNull(labels.overline, labels.demoLabel.takeIf { report.isDemo }).joinToString(" · ")
        append("<p class=\"mono\">${escapeHtml(overline)}</p>\n")
        append("<h1>${escapeHtml(labels.heading)}</h1>\n")
        append("<p class=\"lead\">${escapeHtml(title)}</p>\n")
        if (declaredFacts.isNotBlank()) append("<p class=\"muted\">${escapeHtml(declaredFacts)}</p>\n")
        if (report.isDemo) append("<p class=\"notice\">${escapeHtml(labels.demoNotice)}</p>\n")

        append("<section class=\"overall\">\n<p class=\"mono\">${escapeHtml(labels.overallPriority)}</p>\n")
        append("<p class=\"priority\">${escapeHtml(labels.priority(report.overallPriority))}</p>\n</section>\n")

        append("<table class=\"counts\"><tr>")
        report.findingCounts.forEach { (priority, count) ->
            append("<td><strong>$count</strong><br>${escapeHtml(labels.priority(priority))}</td>")
        }
        append("</tr></table>\n")

        if (report.actions.isNotEmpty()) {
            append("<h2>${escapeHtml(labels.nextSteps)}</h2>\n<ol class=\"steps\">\n")
            report.actions.forEach { action ->
                val codes = action.findingIds.mapNotNull { numberOf[it] }.joinToString(" ") { labels.findingCode(it) }
                append("<li>${escapeHtml(action.action)}<br>")
                append(
                    "<span class=\"mono\">${escapeHtml(
                        labels.priority(action.priority),
                    )} · ${escapeHtml(codes)}</span></li>\n",
                )
            }
            append("</ol>\n")
        }

        if (findings.isNotEmpty()) {
            append("<h2>${escapeHtml(labels.findings)}</h2>\n")
            findings.forEachIndexed { index, finding ->
                appendFinding(finding, index + 1, labels, finding.id in findingsOnUnclearPhotos)
            }
        }

        appendList(labels.location, labels.locationLines, boxed = true)
        report.planDeclarations?.let { appendPlanDeclarations(it, labels.planDeclarations, labels.declaredLengths) }
        if (labels.drawingLines.isNotEmpty()) {
            appendList(labels.drawings, labels.drawingLines + listOfNotNull(report.drawingsNote), boxed = true)
        }
        appendList(labels.stillUnknown, report.unknowns, boxed = true)
        appendList(labels.limitsOfReport, report.limitations, boxed = true)
        append("<footer>\n<p>${escapeHtml(labels.disclaimer)}</p>\n")
        append("<p class=\"mono\">${escapeHtml(labels.generatedBy)}</p>\n</footer>\n</main>\n</body>\n</html>\n")
    }
}

private fun StringBuilder.appendFinding(
    finding: AssessmentFinding,
    number: Int,
    labels: ReportHtmlLabels,
    basedOnUnclearPhoto: Boolean,
) {
    append("<article>\n<p class=\"mono\">${escapeHtml(labels.findingCode(number))} · ")
    append("${escapeHtml(labels.priority(finding.priority))}</p>\n")
    append("<h3>${escapeHtml(finding.title)}</h3>\n")
    if (basedOnUnclearPhoto) append("<p class=\"mark\">${escapeHtml(labels.basedOnUnclearPhoto)}</p>\n")
    append("<p>${escapeHtml(finding.description)}</p>\n")
    appendList(labels.whyItMatters, listOf(finding.technicalBasis))
    appendList(labels.possibleExplanations, finding.hypotheses)
    appendList(labels.whatWeDoNotKnow, finding.missingInformation)
    appendList(labels.whatToDoNext, listOf(finding.recommendedVerification))
    appendList(labels.limitsOfScreening, finding.limitations)
    val sources = finding.sources.joinToString(" · ") { labels.source(it) }
    append("<p class=\"mono\">${escapeHtml(labels.basedOn)} · ${escapeHtml(sources)}</p>\n</article>\n")
}

private fun StringBuilder.appendList(
    heading: String,
    lines: List<String>,
    boxed: Boolean = false,
) {
    if (lines.isEmpty()) return
    append(if (boxed) "<section class=\"box\">\n" else "<section>\n")
    append("<h4>${escapeHtml(heading)}</h4>\n<ul>\n")
    lines.forEach { append("<li>${escapeHtml(it)}</li>\n") }
    append("</ul>\n</section>\n")
}

/** Replaces the five characters that have a meaning in HTML text and attribute values. */
internal fun escapeHtml(text: String): String =
    buildString(text.length) {
        text.forEach { character ->
            when (character) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(character)
            }
        }
    }

// System fonts only: the page must not fetch anything. Colors follow the app palette, without green.
private const val STYLE =
    "body{margin:0;background:#F4F6F9;color:#0B1B33;font:15px/1.5 system-ui,-apple-system,'Segoe UI',sans-serif}" +
        "main{max-width:760px;margin:0 auto;padding:32px 20px}" +
        "h1{font-size:28px;line-height:1.2;margin:4px 0 8px}h2{font-size:18px;margin:28px 0 10px}" +
        "h3{font-size:17px;margin:4px 0}h4{font-size:13px;margin:12px 0 4px}" +
        "p{margin:6px 0}ul,ol{margin:4px 0;padding-left:20px}li{margin:4px 0}" +
        ".mono{font:11px/1.4 ui-monospace,Menlo,Consolas,monospace;letter-spacing:.6px;color:#475467}" +
        ".lead{font-size:17px;font-weight:600}.muted{color:#475467}" +
        ".mark{display:inline-block;padding:2px 8px;border:1px solid #8A5A00;border-radius:6px}" +
        ".mark{color:#5F3D00;font-size:12px}" +
        ".notice{padding:10px 12px;border:1px dashed #8A96A8;border-radius:10px;color:#475467}" +
        ".overall{margin:16px 0;padding:16px;border-radius:14px;background:#0B1B33;color:#FFFFFF}" +
        ".overall .mono{color:#B8C7E0}.priority{font-size:20px;font-weight:600;margin:4px 0 0}" +
        ".counts{width:100%;border-collapse:separate;border-spacing:8px 0;margin:0 -8px}" +
        ".counts td{padding:12px;border:1px solid #D9DFE8;border-radius:12px;background:#FFFFFF;font-size:12px;" +
        "vertical-align:top}.counts strong{font-size:22px}" +
        "article{margin:12px 0;padding:16px;border:1px solid #D9DFE8;border-radius:14px;background:#FFFFFF;" +
        "break-inside:avoid}.steps li{margin:10px 0}" +
        ".box{margin:16px 0;padding:10px 16px;border:1px dashed #8A96A8;border-radius:14px}" +
        ".asked{margin:6px 0}.asked dt{margin-top:8px;color:#475467;font-size:13px}" +
        ".asked dd{margin:2px 0 0;font-weight:600}.asked dd.unknown{font-weight:400;font-style:italic;color:#6B7A90}" +
        ".differ{font-weight:600}" +
        "footer{margin-top:28px;padding-top:12px;border-top:1px solid #D9DFE8;color:#475467;font-size:13px}" +
        "@media print{body{background:#FFFFFF}main{padding:0}}"
