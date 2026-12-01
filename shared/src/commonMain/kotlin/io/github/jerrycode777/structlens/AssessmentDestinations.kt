package io.github.jerrycode777.structlens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import io.github.jerrycode777.structlens.core.assessment.ImmediateDangerRule
import io.github.jerrycode777.structlens.core.assessment.inspectionPlanFor
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.features.findings.FindingsScreen
import io.github.jerrycode777.structlens.features.inspection.CaptureMode
import io.github.jerrycode777.structlens.features.inspection.EvidenceScreen
import io.github.jerrycode777.structlens.features.inspection.FindingQuestionsScreen
import io.github.jerrycode777.structlens.features.inspection.InspectionScreen
import io.github.jerrycode777.structlens.features.inspection.InspectionSession
import io.github.jerrycode777.structlens.features.inspection.SafetyInterruptScreen
import io.github.jerrycode777.structlens.features.inspection.rememberInspectionSession
import io.github.jerrycode777.structlens.features.profile.QuickProfile
import io.github.jerrycode777.structlens.features.profile.declaring
import io.github.jerrycode777.structlens.features.report.ReportExport
import io.github.jerrycode777.structlens.features.report.ReportScreen
import kotlinx.coroutines.launch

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

/** What the rule engine produces for [assessment], written in the app language unless [language] says otherwise. */
@Composable
private fun Shown.result(
    assessment: BuildingAssessment,
    language: Language = this.language.content,
) = remember(assessment, language) { state.store.evaluate(assessment, language) }

@Composable
private fun Shown.findings(
    assessment: BuildingAssessment,
    language: Language = this.language.content,
): List<AssessmentFinding> = result(assessment, language).findings

/**
 * Lets the owner answer the two decisive profile questions where the result is shown. Each answer
 * is written onto the stored assessment at once, field by field, so it never overwrites what an
 * analysis running at the same time records. The synthetic demo case is read-only.
 */
private fun quickProfile(
    shown: Shown,
    assessment: BuildingAssessment,
): QuickProfile? {
    if (assessment.isDemo) return null
    val state = shown.state
    return QuickProfile(
        onChange = { answered ->
            state.scope.launch {
                state.storage.guarded {
                    state.store.update(assessment.id) { latest ->
                        // Only the answer just given: the other fact may have been recorded meanwhile.
                        val shownProfile = assessment.profile
                        var profile = latest.profile
                        if (answered.primaryMaterial != shownProfile.primaryMaterial) {
                            profile = profile.copy(primaryMaterial = answered.primaryMaterial)
                        }
                        if (answered.storeys != shownProfile.storeys) profile = profile.copy(storeys = answered.storeys)
                        latest.copy(profile = profile)
                    }
                }
            }
        },
        onDeclare = { declared ->
            state.scope.launch {
                state.storage.guarded {
                    state.store.update(
                        assessment.id,
                    ) { latest -> latest.copy(profile = latest.profile.declaring(declared)) }
                }
            }
        },
        onAddDetails = { state.openProfile(state.store.find(assessment.id) ?: assessment) },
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
    val language = shown.language.content
    val plan = remember(assessment, language) { inspectionPlanFor(assessment, language) }
    val result = remember(assessment, language) { state.store.evaluate(assessment, language) }
    val findings = result.findings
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
    val session = if (assessment.isDemo) null else inspectionSession(shown, assessment)
    // A photo-first start lands here and goes straight on to the camera or the library.
    LaunchedEffect(session, state.pendingCapture) {
        val mode = session?.let { state.takePendingCapture(assessment.id) } ?: return@LaunchedEffect
        val subject = plan.requests.firstOrNull()?.subject ?: ElementType.FACADE
        if (mode == CaptureMode.CAMERA &&
            session.canTakePhoto
        ) {
            session.takePhoto(subject)
        } else {
            session.choosePhoto(subject)
        }
    }
    InspectionScreen(
        assessment = assessment,
        plan = plan,
        result = result,
        session = session,
        thumbnailLoader = state.services.thumbnailImages(assessment.id),
        imageLoader = state.services.photoImages(assessment.id),
        showBack = showBack,
        onBack = navigator::back,
        onOpenEvidence = { navigator.open(Screen.Evidence(assessment.id, it.id)) },
        onOpenFinding = { navigator.open(Screen.Findings(assessment.id, it.id)) },
        onOpenFindings = openFindings,
        quickProfile = quickProfile(shown, assessment),
        // Settings open on top of this inspection, so going back returns to the same assessment.
        onOpenSettings = { navigator.open(Screen.Settings) },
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
        findings = shown.findings(assessment),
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
        result = shown.result(assessment),
        initialFindingId = current.findingId,
        showBack = !shown.wide,
        onBack = navigator::back,
        onOpenReport = { navigator.open(Screen.Report(assessment.id)) },
        // Only where an assistant can answer: a saved assessment with a key set.
        onAskAboutFinding =
            { finding: AssessmentFinding ->
                navigator.open(Screen.FindingQuestions(assessment.id, finding.id))
            }.takeIf { !assessment.isDemo && shown.hasKey },
        quickProfile = quickProfile(shown, assessment),
    )
}

/** The owner's questions about one finding of [assessment]. */
@Composable
internal fun FindingQuestionsDestination(
    shown: Shown,
    assessment: BuildingAssessment,
    current: Screen.FindingQuestions,
) {
    val findings = shown.findings(assessment)
    // The assistant is told about the finding in English whatever the app language; the engine
    // returns the same findings in the same order in both, so the index is the same.
    val findingsForAssistant = shown.findings(assessment, Language.ENGLISH)
    val index = findings.indexOfFirst { it.id == current.findingId }
    if (index < 0 || assessment.isDemo) {
        LeaveIfGone(shown.state)
        return
    }
    FindingQuestionsScreen(
        assessment = assessment,
        finding = findings[index],
        findingForAssistant = findingsForAssistant[index],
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
        result = shown.result(assessment),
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
