package io.github.jerrycode777.structlens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import io.github.jerrycode777.structlens.core.assessment.ImmediateDangerRule
import io.github.jerrycode777.structlens.core.assessment.inspectionPlanFor
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.DrawingSheet
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.isConfirmedPlanStale
import io.github.jerrycode777.structlens.core.evidence.rememberPhotoPicker
import io.github.jerrycode777.structlens.features.drawings.DrawingsActions
import io.github.jerrycode777.structlens.features.drawings.DrawingsNotice
import io.github.jerrycode777.structlens.features.drawings.DrawingsScreen
import io.github.jerrycode777.structlens.features.findings.FindingsScreen
import io.github.jerrycode777.structlens.features.inspection.CaptureMode
import io.github.jerrycode777.structlens.features.inspection.EvidenceScreen
import io.github.jerrycode777.structlens.features.inspection.FindingQuestionsScreen
import io.github.jerrycode777.structlens.features.inspection.InspectionScreen
import io.github.jerrycode777.structlens.features.inspection.InspectionSession
import io.github.jerrycode777.structlens.features.inspection.SafetyInterruptScreen
import io.github.jerrycode777.structlens.features.inspection.rememberInspectionSession
import io.github.jerrycode777.structlens.features.path.OverviewScreen
import io.github.jerrycode777.structlens.features.path.PathStepId
import io.github.jerrycode777.structlens.features.path.PlanAndDrawingsScreen
import io.github.jerrycode777.structlens.features.path.assessmentPath
import io.github.jerrycode777.structlens.features.plan.PlanConfirmedPayoff
import io.github.jerrycode777.structlens.features.profile.PlanBoardScreen
import io.github.jerrycode777.structlens.features.profile.PlanScreen
import io.github.jerrycode777.structlens.features.profile.QuickProfile
import io.github.jerrycode777.structlens.features.profile.declaring
import io.github.jerrycode777.structlens.features.report.ReportExport
import io.github.jerrycode777.structlens.features.report.ReportScreen
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.assessment_untitled
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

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
internal fun Shown.result(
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
    compact: Boolean = false,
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
        // The details are step 2 of the path, with the summary underneath like any other step.
        onAddDetails = { shown.goToStep(PathStepId.DETAILS) },
        onOpenPlan = { state.navigator.open(Screen.Plan(assessment.id)) },
        compact = compact,
        onPlace = { place ->
            state.scope.launch {
                state.storage.guarded {
                    state.store.update(
                        assessment.id,
                    ) { latest -> latest.copy(profile = latest.profile.withPlace(place)) }
                }
            }
        },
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
    val language = shown.language.content
    val plan = remember(assessment, language) { inspectionPlanFor(assessment, language) }
    val result = remember(assessment, language) { state.store.evaluate(assessment, language) }
    val findings = result.findings
    val openFindings = { navigator.open(Screen.Findings(assessment.id)) }
    if (plan.isSuspendedForSafety) {
        SafetyInterruptScreen(
            finding = findings.firstOrNull { it.ruleId == ImmediateDangerRule.id },
            // Both lead to steps of the path, with the summary underneath like any other step.
            onSeeRecorded = { shown.goToStep(PathStepId.FINDINGS) },
            onOpenReport = { shown.goToStep(PathStepId.REPORT) },
            showBack = true,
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
        onOpenEvidence = { navigator.open(Screen.Evidence(assessment.id, it.id)) },
        onOpenFinding = { navigator.open(Screen.Findings(assessment.id, it.id)) },
        onOpenFindings = openFindings,
        quickProfile = quickProfile(shown, assessment),
        // Settings open on top of this inspection, so going back returns to the same assessment.
        onOpenSettings = { navigator.open(Screen.Settings) },
        onOpenPlan = { navigator.open(Screen.Plan(assessment.id)) }.takeUnless { assessment.isDemo },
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
        // Only where an assistant can answer: a saved assessment with a key set.
        onAskAboutFinding =
            { finding: AssessmentFinding ->
                navigator.open(Screen.FindingQuestions(assessment.id, finding.id))
            }.takeIf { !assessment.isDemo && shown.hasKey },
        // On the findings the card sits in the list of findings: it only leads to the details.
        quickProfile = quickProfile(shown, assessment, compact = true),
        imageLoader = shown.state.services.thumbnailImages(assessment.id),
        onOpenSettings = { navigator.open(Screen.Settings) },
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

/** How long the drawing rests before it is written: a drag reports every square it crosses. */
private const val PLAN_SAVE_DELAY_MILLIS = 600L

/**
 * The drawings of [assessment]. Every action is saved at once through the controller, one field of
 * one sheet at a time. Adding and removing run in the app scope so they finish even if the screen is
 * left; a reading by the AI belongs to the screen and stops with it, saving nothing. The demo case
 * has no drawings.
 */
@Composable
internal fun DrawingsDestination(
    shown: Shown,
    assessment: BuildingAssessment,
) {
    val state = shown.state
    if (assessment.isDemo) {
        LeaveIfGone(state)
        return
    }
    val controller = remember(state.services, shown.hasKey) { state.services.drawingsController(shown.hasKey) }
    val screenScope = rememberCoroutineScope()
    var notice by remember(assessment.id) { mutableStateOf<DrawingsNotice?>(null) }
    var pickerFailed by remember(assessment.id) { mutableStateOf(false) }
    var readingSheetId by remember(assessment.id) { mutableStateOf<String?>(null) }
    val latest by rememberUpdatedState(assessment)

    fun saving(action: suspend () -> DrawingsNotice?) {
        pickerFailed = false
        state.scope.launch { state.storage.guarded { notice = action() } }
    }
    val picker =
        rememberPhotoPicker(onFailure = { pickerFailed = true }) { photo -> saving { controller.add(latest, photo) } }
    val actions =
        DrawingsActions(
            onKind = { sheet, kind -> saving { controller.setKind(assessment.id, sheet.id, kind).let { null } } },
            onNote = { sheet, note -> saving { controller.setNote(assessment.id, sheet.id, note).let { null } } },
            onRemove = { sheet -> saving { controller.remove(assessment.id, sheet).let { null } } },
            onRead =
                { sheet: DrawingSheet ->
                    readingSheetId = sheet.id
                    notice = null
                    screenScope.launch {
                        try {
                            // Pressing the button on this sheet is the owner's agreement to send this sheet.
                            state.storage.guarded {
                                notice =
                                    controller.read(
                                        latest,
                                        sheet.id,
                                        ownerAgreedToSend = true,
                                    )
                            }
                        } finally {
                            readingSheetId = null
                        }
                    }
                    Unit
                }.takeIf { controller.hasAssistant },
        )
    DrawingsScreen(
        title = assessment.title.ifBlank { stringResource(Res.string.assessment_untitled) },
        sheets = assessment.drawings,
        picker = picker,
        actions = actions,
        thumbnailLoader = state.services.thumbnailImages(assessment.id),
        framedLoader = state.services.framedPhotos(assessment.id),
        showBack = !shown.wide,
        onBack = state.navigator::back,
        wide = shown.wide,
        notice = notice,
        pickerFailed = pickerFailed,
        readingSheetId = readingSheetId,
        sendsToProvider = controller.requiresConsent,
        enabled = !state.inspectionMemories.isBusy(assessment.id),
    )
}

/**
 * The floor plan sketch of [assessment]. The drawing is kept here while it is edited and written
 * onto the stored assessment a moment after the last stroke and again on leaving, always as that
 * one field, so nothing else recorded meanwhile is overwritten. An example shows its plan read-only.
 */
@Composable
internal fun PlanDestination(
    shown: Shown,
    assessment: BuildingAssessment,
) {
    val state = shown.state
    var sketch by remember(assessment.id) { mutableStateOf(assessment.planSketch ?: PlanSketch()) }
    val save: suspend (PlanSketch) -> Unit = { drawn ->
        // An example is only looked at: nothing of it is ever written.
        if (!assessment.isDemo) {
            state.storage.guarded {
                // An empty grid is no plan at all.
                state.store.update(assessment.id) { it.copy(planSketch = drawn.takeUnless(PlanSketch::isEmpty)) }
            }
        }
    }
    LaunchedEffect(sketch) {
        delay(PLAN_SAVE_DELAY_MILLIS)
        if (sketch != (assessment.planSketch ?: PlanSketch())) save(sketch)
    }
    val latest by rememberUpdatedState(sketch)
    DisposableEffect(assessment.id) {
        // Leaving within the delay must not lose the last strokes; the app scope outlives the screen.
        onDispose { state.scope.launch { save(latest) } }
    }
    PlanScreen(
        sketch = sketch,
        onSketchChange = { sketch = it },
        // It is opened from the step's two entries, so there is always something to go back to.
        showBack = true,
        onBack = state.navigator::back,
        wide = shown.wide,
        enabled = !assessment.isDemo && !state.inspectionMemories.isBusy(assessment.id),
        isExample = assessment.isDemo,
    )
}

/** Where an assessment opens: its steps and the one to do now. */
@Composable
internal fun OverviewDestination(
    shown: Shown,
    assessment: BuildingAssessment,
) {
    val state = shown.state
    val result = shown.result(assessment)
    OverviewScreen(
        assessment = assessment,
        result = result,
        path = assessmentPath(assessment, result, state.visitedSteps(assessment.id)),
        wide = shown.wide,
        showBack = !shown.wide,
        onBack = state.navigator::back,
        onStep = shown::goToStep,
    )
}

/** The optional third step of [assessment]: its floor plan sketch and its sheets of drawings. */
@Composable
internal fun PlanAndDrawingsDestination(
    shown: Shown,
    assessment: BuildingAssessment,
) {
    val navigator = shown.state.navigator
    PlanAndDrawingsScreen(
        hasSketch = assessment.planDrawing != null || assessment.planSketch?.isEmpty == false,
        sheets = assessment.drawings.size,
        wide = shown.wide,
        isExample = assessment.isDemo,
        onOpenPlan = { navigator.open(Screen.Plan(assessment.id)) },
        onOpenGrid = { navigator.open(Screen.PlanGrid(assessment.id)) }.takeUnless { assessment.isDemo },
        // An example has no drawings to attach.
        onOpenDrawings = { navigator.open(Screen.Drawings(assessment.id)) }.takeUnless { assessment.isDemo },
    )
}

/**
 * The floor plan of [assessment] as a whiteboard. Each finished action is written onto the stored
 * assessment at once, as that one field. An example shows its drawing and changes nothing.
 */
@Composable
internal fun PlanBoardDestination(
    shown: Shown,
    assessment: BuildingAssessment,
) {
    val state = shown.state
    val editable = !assessment.isDemo && !state.inspectionMemories.isBusy(assessment.id)
    val interpreter = remember(state.services, shown.hasKey) { state.services.planInterpreter(shown.hasKey) }
    val latest by rememberUpdatedState(assessment)
    // Right after the owner confirms a plan, the sketch built from it is shown once.
    var justConfirmed by remember(assessment.id) { mutableStateOf(false) }
    if (justConfirmed && assessment.confirmedPlan != null) {
        val result = remember(assessment, shown.language) { state.store.evaluate(assessment, shown.language.content) }
        PlanConfirmedPayoff(assessment, result, onContinue = { justConfirmed = false })
        return
    }
    PlanBoardScreen(
        drawing = assessment.planDrawing,
        onDrawingChange = { drawn ->
            if (editable) {
                state.scope.launch {
                    state.storage.guarded { state.store.update(assessment.id) { it.copy(planDrawing = drawn) } }
                }
            }
        },
        onBack = state.navigator::back,
        enabled = editable,
        isExample = assessment.isDemo,
        confirmed = assessment.confirmedPlan,
        stale = isConfirmedPlanStale(assessment),
        // Pressing the button is the owner's agreement to send this drawing.
        interpret =
            suspend {
                interpreter.interpret(
                    latest,
                    ownerAgreedToShare = true,
                )
            }.takeIf { interpreter.hasAssistant },
        tidy = interpreter::tidyLocally,
        onConfirm = { proposal, proposedBy ->
            if (editable) {
                state.scope.launch {
                    state.storage.guarded {
                        if (interpreter.confirm(assessment.id, proposal, proposedBy)) justConfirmed = true
                    }
                }
            }
        },
        sendsToProvider = interpreter.requiresConsent,
    )
}
