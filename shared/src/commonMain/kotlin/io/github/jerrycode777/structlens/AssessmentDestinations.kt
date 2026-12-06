package io.github.jerrycode777.structlens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import io.github.jerrycode777.structlens.core.assessment.ImmediateDangerRule
import io.github.jerrycode777.structlens.core.assessment.inspectionPlanFor
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.DrawingSheet
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.RoofShape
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
import io.github.jerrycode777.structlens.features.path.ModelScreen
import io.github.jerrycode777.structlens.features.path.ModelStart
import io.github.jerrycode777.structlens.features.path.OverviewScreen
import io.github.jerrycode777.structlens.features.path.PathStepId
import io.github.jerrycode777.structlens.features.path.assessmentPath
import io.github.jerrycode777.structlens.features.plan.PlanConfirmedPayoff
import io.github.jerrycode777.structlens.features.plan.freehand.withPlanDrawing
import io.github.jerrycode777.structlens.features.profile.PlanBoardScreen
import io.github.jerrycode777.structlens.features.profile.QuickProfile
import io.github.jerrycode777.structlens.features.profile.declaring
import io.github.jerrycode777.structlens.features.report.ReportExport
import io.github.jerrycode777.structlens.features.report.ReportScreen
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.assessment_untitled
import io.github.jerrycode777.structlens.resources.draw_start_read
import io.github.jerrycode777.structlens.resources.draw_start_title
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** The inspection session of [assessment]: its actions run in the app scope and read the stored state. */
@Composable
private fun inspectionSession(
    shown: Shown,
    assessment: BuildingAssessment,
): InspectionSession {
    val state = shown.state
    val controller =
        remember(state.services, shown.aiAvailable) { state.services.inspectionController(shown.aiAvailable) }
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
            }.takeIf { !assessment.isDemo && shown.aiAvailable },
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
    val controller =
        remember(state.services, shown.aiAvailable) { state.services.drawingsController(shown.aiAvailable) }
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
        showBack = true,
        onBack = state.navigator::back,
        wide = shown.wide,
        notice = notice,
        pickerFailed = pickerFailed,
        readingSheetId = readingSheetId,
        sendsToProvider = controller.requiresConsent,
        enabled = !state.inspectionMemories.isBusy(assessment.id),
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
        showBack = true,
        onBack = state.navigator::back,
        onStep = shown::goToStep,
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
    val interpreter = remember(state.services, shown.aiAvailable) { state.services.planInterpreter(shown.aiAvailable) }
    val latest by rememberUpdatedState(assessment)
    // Right after the owner confirms a plan, the sketch built from it is shown once.
    var justConfirmed by remember(assessment.id) { mutableStateOf(false) }
    if (justConfirmed && assessment.confirmedPlan != null) {
        val result = remember(assessment, shown.language) { state.store.evaluate(assessment, shown.language.content) }
        PlanConfirmedPayoff(
            assessment,
            result,
            // From the plan the owner confirmed straight on to the model made of it.
            onContinue = {
                justConfirmed = false
                shown.goToStep(PathStepId.MODEL)
            },
            onFindingClick = { shown.openFinding(assessment.id, it) },
            onAppearanceChange = shown.appearanceSaver(assessment),
            // The same model the next step shows: it is built up here, once, and stays as it was turned.
            viewState = state.modelViewOf(assessment.id),
            onOpenFindings = { shown.goToStep(PathStepId.FINDINGS) },
        )
        return
    }
    // Taken once: only the visit that "have the AI read my drawing" opened starts a reading by itself.
    val startReading = remember(assessment.id) { state.takeReadOnArrival(assessment.id) }
    PlanBoardScreen(
        drawing = assessment.planDrawing,
        startReading = startReading && editable,
        // The step bar above already has the way back and the name.
        showBar = false,
        // Without an AI the board cannot read the drawing: an example shows a reading step by step.
        onSeeExample =
            { state.navigator.openStep(READING_EXAMPLE_ID, PathStepId.FLOOR_PLAN) }.takeUnless { assessment.isDemo },
        // What the owner already declared: the review says when an answer about the drawing disagrees.
        profile = assessment.profile,
        onDrawingChange = { drawn ->
            if (editable) {
                state.scope.launch {
                    // Questions asked about a drawing that has changed are dropped with the change.
                    state.storage.guarded { state.store.update(assessment.id) { it.withPlanDrawing(drawn) } }
                }
            }
        },
        onBack = state.navigator::back,
        enabled = editable,
        isExample = assessment.isDemo,
        confirmed = assessment.confirmedPlan,
        stale = isConfirmedPlanStale(assessment),
        // A plan from before the whiteboard is shown as it is, with the way to draw it again.
        oldGrid = assessment.planSketch?.takeUnless { it.isEmpty },
        // Pressing the button is the owner's agreement to send this drawing.
        // The assessment is read from the store, so a reply stored a moment ago is part of the request.
        interpret =
            suspend { interpreter.interpretStored(assessment.id, ownerAgreedToShare = true) }
                .takeIf { interpreter.hasAssistant },
        interview = assessment.planInterview,
        onAnswer = { questionId, raw ->
            var answered: PlanInterview? = null
            if (editable) state.storage.guarded { answered = interpreter.answer(assessment.id, questionId, raw) }
            answered
        },
        onStartOver = {
            if (editable) state.scope.launch { state.storage.guarded { interpreter.startOver(assessment.id) } }
        },
        onOpenSettings = { state.navigator.open(Screen.Settings) },
        onConfirm = { proposal, proposedBy, interview, readFrom ->
            if (editable) {
                state.scope.launch {
                    state.storage.guarded {
                        if (interpreter.confirm(assessment.id, proposal, proposedBy, interview, readFrom)) {
                            // A new plan is a new model: it is built up in front of the owner again.
                            state.forgetModelView(assessment.id)
                            justConfirmed = true
                        }
                    }
                }
            }
        },
        sendsToProvider = interpreter.requiresConsent,
    )
}

/** The second step: the model of [assessment], with its colours stored and its pins leading to their findings. */
@Composable
internal fun ModelDestination(
    shown: Shown,
    assessment: BuildingAssessment,
) {
    val state = shown.state
    val drawn = assessment.planDrawing != null
    val startLabel = stringResource(if (drawn) Res.string.draw_start_read else Res.string.draw_start_title)
    ModelScreen(
        assessment = assessment,
        result = shown.result(assessment),
        wide = shown.wide,
        fullScreen = state.modelFullScreen,
        onFullScreenChange = { state.modelFullScreen = it },
        viewState = state.modelViewOf(assessment.id),
        onOpenFindings = { shown.goToStep(PathStepId.FINDINGS) },
        // Cosmetic: it shapes the model and nothing else, so it is written at once, as that one answer.
        onRoofShape =
            { shape: RoofShape ->
                state.scope.launch {
                    state.storage.guarded {
                        state.store.update(assessment.id) { it.copy(profile = it.profile.copy(roofShape = shape)) }
                    }
                }
                Unit
            }.takeUnless { assessment.isDemo },
        onFindingClick = { shown.openFinding(assessment.id, it) },
        onAppearanceChange = shown.appearanceSaver(assessment),
        onStoreysAlike =
            { alike: Answer ->
                state.scope.launch {
                    state.storage.guarded {
                        state.store.update(assessment.id) { it.copy(profile = it.profile.copy(storeysAlike = alike)) }
                    }
                }
                Unit
            }.takeUnless { assessment.isDemo },
        // With a drawing, the one thing missing is to have it read; without one, to draw.
        start =
            ModelStart(
                label = startLabel,
                onStart = {
                    if (drawn) state.readDrawingOf(assessment.id) else shown.goToStep(PathStepId.FLOOR_PLAN)
                },
                onSeeExample =
                    { state.navigator.openStep(MODEL_EXAMPLE_ID, PathStepId.MODEL) }
                        .takeUnless { state.services.planInterpreter(shown.aiAvailable).hasAssistant },
            ).takeUnless { assessment.isDemo },
    )
}

/** Opens the findings step on the finding [findingId], with the summary underneath. */
internal fun Shown.openFinding(
    assessmentId: String,
    findingId: String,
) {
    state.navigator.openStep(assessmentId, PathStepId.FINDINGS)
    state.navigator.replace(Screen.Findings(assessmentId, findingId))
}

/**
 * Stores a colour the owner chose on the model, as that one field and only what the domain accepts:
 * invalid slots and colours from photographs that are gone are dropped. Null for an example.
 */
internal fun Shown.appearanceSaver(assessment: BuildingAssessment): ((BuildingAppearance) -> Unit)? {
    if (assessment.isDemo) return null
    return { chosen ->
        state.scope.launch {
            state.storage.guarded {
                state.store.update(assessment.id) { stored ->
                    val known = stored.evidence.map { it.id }.toSet()
                    stored.copy(appearance = chosen.normalized(known).takeUnless { it.isEmpty })
                }
            }
        }
    }
}

/** The example whose model shows the most: storeys repeated as declared, stairs and a roof. */
private const val MODEL_EXAMPLE_ID = "demo-unverified-expansion"
