package io.github.jerrycode777.structlens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.jerrycode777.structlens.core.assessment.ImmediateDangerRule
import io.github.jerrycode777.structlens.core.assessment.inspectionPlanFor
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.features.findings.FindingsScreen
import io.github.jerrycode777.structlens.features.inspection.EvidenceScreen
import io.github.jerrycode777.structlens.features.inspection.FindingQuestionsScreen
import io.github.jerrycode777.structlens.features.inspection.InspectionScreen
import io.github.jerrycode777.structlens.features.inspection.InspectionSession
import io.github.jerrycode777.structlens.features.inspection.SafetyInterruptScreen
import io.github.jerrycode777.structlens.features.inspection.rememberInspectionSession
import io.github.jerrycode777.structlens.features.report.ReportExport
import io.github.jerrycode777.structlens.features.report.ReportScreen

/** The inspection session of [assessment]: its actions run in the app scope and read the stored state. */
@Composable
private fun inspectionSession(
    shown: Shown,
    assessment: BuildingAssessment,
): InspectionSession {
    val state = shown.state
    val controller = remember(state.services, shown.hasKey) { state.services.inspectionController(shown.hasKey) }
    return rememberInspectionSession(
        assessmentId = assessment.id,
        controller = controller,
        memory = state.inspectionMemories.of(assessment.id),
        scope = state.scope,
        replyLanguage = shown.language.englishName,
        currentAssessment = { state.store.find(assessment.id) ?: assessment },
    )
}

/**
 * The inspection of one assessment: the safety interrupt when the engine reports possible immediate
 * danger, otherwise the guided inspection. The synthetic demo case is shown read-only.
 */
@Composable
internal fun InspectionDestination(
    shown: Shown,
    assessment: BuildingAssessment,
) {
    val state = shown.state
    val navigator = state.navigator
    val showBack = !shown.wide
    val plan = remember(assessment) { inspectionPlanFor(assessment) }
    val findings = remember(assessment) { state.store.evaluate(assessment).findings }
    val openFindings = { navigator.open(Screen.Findings(assessment.id)) }
    if (plan.isSuspendedForSafety) {
        SafetyInterruptScreen(
            finding = findings.firstOrNull { it.ruleId == ImmediateDangerRule.id },
            onSeeRecorded = openFindings,
            showBack = showBack,
            onBack = navigator::back,
        )
        return
    }
    InspectionScreen(
        assessment = assessment,
        plan = plan,
        findings = findings,
        session = if (assessment.isDemo) null else inspectionSession(shown, assessment),
        thumbnailLoader = state.services.thumbnailImages(assessment.id),
        imageLoader = state.services.photoImages(assessment.id),
        showBack = showBack,
        onBack = navigator::back,
        onOpenEvidence = { navigator.open(Screen.Evidence(assessment.id, it.id)) },
        onOpenFinding = { navigator.open(Screen.Findings(assessment.id, it.id)) },
        onOpenFindings = openFindings,
    )
}

/** One photo of [assessment] with what was observed in it. */
@Composable
internal fun EvidenceDestination(
    shown: Shown,
    assessment: BuildingAssessment,
    current: Screen.Evidence,
) {
    val state = shown.state
    val navigator = state.navigator
    val evidence = assessment.evidence.firstOrNull { it.id == current.evidenceId }
    if (evidence == null) {
        LeaveIfGone(state)
        return
    }
    EvidenceScreen(
        assessment = assessment,
        evidence = evidence,
        findings = remember(assessment) { state.store.evaluate(assessment).findings },
        thumbnailLoader = state.services.thumbnailImages(assessment.id),
        imageLoader = state.services.photoImages(assessment.id),
        showBack = true,
        onBack = navigator::back,
        onSelectEvidence = { navigator.replace(Screen.Evidence(assessment.id, it.id)) },
        onOpenFinding = { navigator.open(Screen.Findings(assessment.id, it.id)) },
    )
}

/** The findings the rule engine produced for [assessment]. */
@Composable
internal fun FindingsDestination(
    shown: Shown,
    assessment: BuildingAssessment,
    current: Screen.Findings,
) {
    val navigator = shown.state.navigator
    FindingsScreen(
        assessment = assessment,
        result = remember(assessment) { shown.state.store.evaluate(assessment) },
        initialFindingId = current.findingId,
        showBack = !shown.wide,
        onBack = navigator::back,
        onOpenReport = { navigator.open(Screen.Report(assessment.id)) },
        // Only where an assistant can answer: a saved assessment with a key set.
        onAskAboutFinding =
            { finding: AssessmentFinding ->
                navigator.open(Screen.FindingQuestions(assessment.id, finding.id))
            }.takeIf { !assessment.isDemo && shown.hasKey },
    )
}

/** The owner's questions about one finding of [assessment]. */
@Composable
internal fun FindingQuestionsDestination(
    shown: Shown,
    assessment: BuildingAssessment,
    current: Screen.FindingQuestions,
) {
    val findings =
        remember(assessment) {
            shown.state.store
                .evaluate(assessment)
                .findings
        }
    val index = findings.indexOfFirst { it.id == current.findingId }
    if (index < 0 || assessment.isDemo) {
        LeaveIfGone(shown.state)
        return
    }
    FindingQuestionsScreen(
        assessment = assessment,
        finding = findings[index],
        number = index + 1,
        session = inspectionSession(shown, assessment),
        onBack = shown.state.navigator::back,
    )
}

/** The report of [assessment], with its two ways out: the page and the portable file. */
@Composable
internal fun ReportDestination(
    shown: Shown,
    assessment: BuildingAssessment,
) {
    val fileTransfer = shown.fileTransfer
    val saveAssessmentFile = { fileTransfer.exportAssessment(assessment) }
    ReportScreen(
        assessment = assessment,
        result = remember(assessment) { shown.state.store.evaluate(assessment) },
        wide = shown.wide,
        onBack = shown.state.navigator::back,
        export =
            ReportExport(
                onExportReport = fileTransfer::exportReport,
                // The built-in demo case has no assessment file to carry to another device.
                onSaveAssessmentFile = saveAssessmentFile.takeUnless { assessment.isDemo },
                notice = fileTransfer.exportNotice,
                isBusy = fileTransfer.isBusy,
            ),
    )
}
