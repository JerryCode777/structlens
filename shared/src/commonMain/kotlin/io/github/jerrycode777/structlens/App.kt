package io.github.jerrycode777.structlens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.agent.VisionAgent
import io.github.jerrycode777.structlens.core.assessment.ImmediateDangerRule
import io.github.jerrycode777.structlens.core.assessment.inspectionPlanFor
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensColors
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.WideLayoutMinWidth
import io.github.jerrycode777.structlens.features.assessments.AssessmentsScreen
import io.github.jerrycode777.structlens.features.findings.FindingsScreen
import io.github.jerrycode777.structlens.features.inspection.EvidenceScreen
import io.github.jerrycode777.structlens.features.inspection.FindingQuestionsScreen
import io.github.jerrycode777.structlens.features.inspection.InspectionMemories
import io.github.jerrycode777.structlens.features.inspection.InspectionMemory
import io.github.jerrycode777.structlens.features.inspection.InspectionScreen
import io.github.jerrycode777.structlens.features.inspection.SafetyInterruptScreen
import io.github.jerrycode777.structlens.features.inspection.rememberInspectionSession
import io.github.jerrycode777.structlens.features.profile.ProfileScreen
import io.github.jerrycode777.structlens.features.profile.saveProfileForm
import io.github.jerrycode777.structlens.features.report.ReportExport
import io.github.jerrycode777.structlens.features.report.ReportScreen
import io.github.jerrycode777.structlens.features.settings.AppSettings
import io.github.jerrycode777.structlens.features.settings.LocalizedContent
import io.github.jerrycode777.structlens.features.settings.SettingsScreen
import io.github.jerrycode777.structlens.features.settings.rememberAppSettings
import io.github.jerrycode777.structlens.features.shell.NavigationRail
import io.github.jerrycode777.structlens.features.shell.SystemBackHandler
import io.github.jerrycode777.structlens.features.shell.SystemBarAppearance
import io.github.jerrycode777.structlens.features.transfer.AssessmentFileTransfer
import io.github.jerrycode777.structlens.features.transfer.rememberAssessmentFileTransfer
import io.github.jerrycode777.structlens.features.welcome.WelcomeScreen
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.dismiss
import io.github.jerrycode777.structlens.resources.notice_storage_failed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Single entry point shared by every platform. The platform says where files may be stored and, if
 * it has system bars, applies the icon color the current screen needs.
 *
 * [settings] holds the chosen language; pass a shared instance when another component (for example
 * the AI agent) must answer in the same language.
 *
 * [agentOverride] replaces the configured AI provider with another agent. It exists for tests, which
 * pass a scripted agent to drive screens that need a turn in progress; launchers leave it null.
 */
@Composable
fun App(
    dataDirectory: String,
    settings: AppSettings = rememberAppSettings(dataDirectory),
    onSystemBarAppearanceChange: (SystemBarAppearance) -> Unit = {},
    agentOverride: VisionAgent? = null,
) {
    val services = remember(dataDirectory, agentOverride) { AppServices(dataDirectory, agentOverride) }
    val store = services.store
    val agentConfiguration by services.agentSettings.configuration.collectAsState()
    val assessments by store.assessments.collectAsState()
    val language by settings.language.collectAsState()
    val scope = rememberCoroutineScope()
    // These three live above LocalizedContent, so they survive a language switch, and are saveable,
    // so they survive Android recreating the activity (rotation, or the camera taking over).
    val navigator = rememberSaveable(saver = Navigator.Saver) { Navigator() }
    var profileDraft by rememberSaveable(stateSaver = AssessmentDraftSaver) { mutableStateOf(null) }
    // The stored assessment as it was when the profile form opened; null while the form creates a new one.
    var profileOpened by rememberSaveable(stateSaver = AssessmentDraftSaver) { mutableStateOf(null) }
    // Owned here so an import or export, and what it reported, survive a language switch.
    val fileTransferState = remember { AssessmentFileTransfer() }
    val inspectionMemories = rememberSaveable(saver = InspectionMemories.Saver) { InspectionMemories() }

    // Saved assessments arrive a moment after start; until then a restored screen must wait for its
    // assessment instead of concluding that it was deleted.
    var storeLoaded by remember(services) { mutableStateOf(false) }
    // A full disk or an unreadable file must not take the app down: it is reported in a banner.
    var storageFailed by remember { mutableStateOf(false) }

    /** Runs [block]; returns false, and raises the banner, when the device storage failed. */
    suspend fun guarded(block: suspend () -> Unit): Boolean =
        try {
            block()
            true
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            storageFailed = true
            false
        }
    LaunchedEffect(services) {
        guarded { store.load() }
        storeLoaded = true
        guarded { services.agentSettings.load() }
    }
    val leaveIfGone: @Composable () -> Unit = {
        LaunchedEffect(navigator.current, storeLoaded) { if (storeLoaded) navigator.back() }
    }

    fun openProfile(
        assessment: BuildingAssessment,
        isNew: Boolean = false,
    ) {
        profileDraft = assessment
        profileOpened = assessment.takeUnless { isNew }
        navigator.open(Screen.Profile(assessment.id))
    }

    StructLensTheme {
        LocalizedContent(language) {
            SystemBackHandler(enabled = navigator.canGoBack, onBack = navigator::back)
            val fileTransfer =
                rememberAssessmentFileTransfer(
                    state = fileTransferState,
                    scope = scope,
                    transfer = services.transfer,
                    staging = services.exportStaging,
                    save = store::save,
                    discardPhotos = services.photoStore::deleteAll,
                )

            BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                val wide = maxWidth >= WideLayoutMinWidth
                val current = navigator.current

                // Welcome and the evidence viewer are ink in every theme; elsewhere the bars sit on a light or
                // dark page according to the theme.
                val appearance =
                    if (current == Screen.Welcome || current is Screen.Evidence || isSystemInDarkTheme()) {
                        SystemBarAppearance.LIGHT_ICONS
                    } else {
                        SystemBarAppearance.DARK_ICONS
                    }
                val currentOnAppearanceChange by rememberUpdatedState(onSystemBarAppearanceChange)
                LaunchedEffect(appearance) { currentOnAppearanceChange(appearance) }
                val assessment = current.assessmentId?.let { id -> assessments.firstOrNull { it.id == id } }

                @Composable
                fun Destination() {
                    when (current) {
                        Screen.Welcome -> {
                            // Drawn full-bleed below, outside the rail layout.
                        }

                        Screen.Assessments -> {
                            AssessmentsScreen(
                                assessments = assessments,
                                resultOf = store::evaluate,
                                wide = wide,
                                onOpen = { navigator.openFindings(it.id) },
                                onNew = { openProfile(store.newAssessment(), isNew = true) },
                                onOpenSettings = { navigator.open(Screen.Settings) },
                                onImport = fileTransfer::importAssessment,
                                importNotice = fileTransfer.importNotice,
                                isTransferring = fileTransfer.isBusy,
                                thumbnailLoaderOf = services::thumbnailImages,
                            )
                        }

                        Screen.Settings -> {
                            SettingsScreen(
                                language = language,
                                agentSettings = services.agentSettings,
                                // The owner agreed to share answers under the earlier key, model and data policy.
                                onAgentSettingsChange = inspectionMemories::withdrawAgreements,
                                savedAssessments = assessments.count { !it.isDemo },
                                deletingBlocked = inspectionMemories.isAnyBusy,
                                wide = wide,
                                onLanguageChange = settings::selectLanguage,
                                onDeleteAll = {
                                    // One file that cannot be deleted does not stop the others.
                                    scope.launch {
                                        assessments.filterNot { it.isDemo }.forEach { guarded { store.delete(it.id) } }
                                        // A staged export holds the same answers and photos.
                                        guarded { services.exportStaging.clear() }
                                    }
                                },
                                onBack = navigator::back,
                            )
                        }

                        is Screen.Profile -> {
                            val draft = profileDraft?.takeIf { it.id == current.assessmentId }
                            if (draft == null) {
                                LaunchedEffect(current) { navigator.back() }
                            } else {
                                val busy = inspectionMemories.isBusy(draft.id)
                                // When a running action ends, the form starts again from what is stored
                                // now. Nothing typed is lost: the form was read-only while it ran.
                                var wasBusy by remember(draft.id) { mutableStateOf(busy) }
                                LaunchedEffect(busy) {
                                    if (wasBusy && !busy) {
                                        store.find(draft.id)?.let { stored ->
                                            profileDraft = stored
                                            profileOpened = stored
                                        }
                                    }
                                    wasBusy = busy
                                }
                                ProfileScreen(
                                    draft = draft,
                                    wide = wide,
                                    onDraftChange = { profileDraft = it },
                                    readOnly = busy,
                                    onBack = navigator::back,
                                    onSave = { saved ->
                                        scope.launch {
                                            var stored: BuildingAssessment? = null
                                            val written =
                                                guarded { stored = saveProfileForm(store, profileOpened, saved) }
                                            when {
                                                !written -> {
                                                    // The form stays open with everything typed.
                                                }

                                                // Deleted while the form was open: it is not brought back.
                                                stored == null -> {
                                                    navigator.jumpTo(Screen.Assessments)
                                                }

                                                else -> {
                                                    navigator.jumpTo(
                                                        Screen.Assessments,
                                                        Screen.Inspection(saved.id),
                                                    )
                                                }
                                            }
                                        }
                                    },
                                )
                            }
                        }

                        is Screen.Inspection -> {
                            if (assessment == null) {
                                leaveIfGone()
                            } else {
                                InspectionDestination(
                                    assessment = assessment,
                                    services = services,
                                    memory = inspectionMemories.of(assessment.id),
                                    hasKey = agentConfiguration.hasKey,
                                    scope = scope,
                                    replyLanguage = language.englishName,
                                    showBack = !wide,
                                    navigator = navigator,
                                )
                            }
                        }

                        is Screen.Evidence -> {
                            val evidence = assessment?.evidence?.firstOrNull { it.id == current.evidenceId }
                            if (assessment == null || evidence == null) {
                                leaveIfGone()
                            } else {
                                EvidenceScreen(
                                    assessment = assessment,
                                    evidence = evidence,
                                    findings = remember(assessment) { store.evaluate(assessment).findings },
                                    thumbnailLoader = services.thumbnailImages(assessment.id),
                                    imageLoader = services.photoImages(assessment.id),
                                    showBack = true,
                                    onBack = navigator::back,
                                    onSelectEvidence = { navigator.replace(Screen.Evidence(assessment.id, it.id)) },
                                    onOpenFinding = { navigator.open(Screen.Findings(assessment.id, it.id)) },
                                )
                            }
                        }

                        is Screen.Findings -> {
                            if (assessment == null) {
                                leaveIfGone()
                            } else {
                                FindingsScreen(
                                    assessment = assessment,
                                    result = remember(assessment) { store.evaluate(assessment) },
                                    initialFindingId = current.findingId,
                                    showBack = !wide,
                                    onBack = navigator::back,
                                    onOpenReport = { navigator.open(Screen.Report(assessment.id)) },
                                    // Only where an assistant can answer: a saved assessment with a key set.
                                    onAskAboutFinding =
                                        { finding: AssessmentFinding ->
                                            navigator.open(Screen.FindingQuestions(assessment.id, finding.id))
                                        }.takeIf { !assessment.isDemo && agentConfiguration.hasKey },
                                )
                            }
                        }

                        is Screen.FindingQuestions -> {
                            val findings = assessment?.let { remember(it) { store.evaluate(it).findings } }.orEmpty()
                            val index = findings.indexOfFirst { it.id == current.findingId }
                            if (assessment == null || index < 0 || assessment.isDemo) {
                                leaveIfGone()
                            } else {
                                val controller =
                                    remember(services, agentConfiguration.hasKey) {
                                        services.inspectionController(agentConfiguration.hasKey)
                                    }
                                FindingQuestionsScreen(
                                    assessment = assessment,
                                    finding = findings[index],
                                    number = index + 1,
                                    session =
                                        rememberInspectionSession(
                                            assessmentId = assessment.id,
                                            controller = controller,
                                            memory = inspectionMemories.of(assessment.id),
                                            scope = scope,
                                            replyLanguage = language.englishName,
                                            currentAssessment = { store.find(assessment.id) ?: assessment },
                                        ),
                                    onBack = navigator::back,
                                )
                            }
                        }

                        is Screen.Report -> {
                            if (assessment == null) {
                                leaveIfGone()
                            } else {
                                val saveAssessmentFile = { fileTransfer.exportAssessment(assessment) }
                                ReportScreen(
                                    assessment = assessment,
                                    result = remember(assessment) { store.evaluate(assessment) },
                                    wide = wide,
                                    onBack = navigator::back,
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
                        }
                    }
                }

                // Full-colour screens continue under the status bar instead of leaving a band of page color.
                val statusBarColor =
                    when {
                        current is Screen.Evidence -> {
                            StructLensColors.Ink
                        }

                        current is Screen.Inspection && assessment != null &&
                            remember(assessment) { inspectionPlanFor(assessment).isSuspendedForSafety } -> {
                            StructLensTheme.palette.attention.container
                        }

                        else -> {
                            null
                        }
                    }

                when {
                    current == Screen.Welcome -> {
                        val demo = DemoAssessments.unverifiedExpansion
                        WelcomeScreen(
                            demo = demo,
                            demoFindings = remember(demo) { store.evaluate(demo).findings },
                            language = language,
                            wide = wide,
                            onLanguageChange = settings::selectLanguage,
                            onStart = { navigator.open(Screen.Assessments) },
                            onOpenDemo = { navigator.openFindings(demo.id) },
                        )
                    }

                    wide -> {
                        val insets = WindowInsets.safeDrawing
                        Row(Modifier.fillMaxSize()) {
                            val findingCount = assessment?.let { remember(it) { store.evaluate(it).findings.size } }
                            val items = railItems(assessment, findingCount)
                            NavigationRail(
                                items = items,
                                selectedKey = current.railSection?.name,
                                language = language,
                                onSelect = { item ->
                                    val section = RailSection.valueOf(item.key)
                                    if (section == RailSection.PROFILE) {
                                        // Already there: reopening would replace unsaved edits with the stored profile.
                                        if (current !is Screen.Profile) assessment?.let(::openProfile)
                                    } else {
                                        navigator.jumpToSection(section, assessment?.id)
                                    }
                                },
                                onLanguageChange = settings::selectLanguage,
                                // Ink runs to the side and bottom edges. The strip under the status bar stays
                                // light, so the dark status icons remain readable above the rail too.
                                modifier =
                                    Modifier
                                        .windowInsetsPadding(insets.only(WindowInsetsSides.Top))
                                        .background(StructLensColors.Ink)
                                        .windowInsetsPadding(
                                            insets.only(WindowInsetsSides.Start + WindowInsetsSides.Bottom),
                                        ),
                            )
                            Box(
                                Modifier
                                    .weight(1f)
                                    .windowInsetsPadding(
                                        insets.only(WindowInsetsSides.End + WindowInsetsSides.Vertical),
                                    ),
                            ) { Destination() }
                        }
                    }

                    else -> {
                        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) { Destination() }
                    }
                }
                if (storageFailed) {
                    StorageFailureBanner(
                        onDismiss = { storageFailed = false },
                        modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing),
                    )
                }
                if (statusBarColor != null) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .windowInsetsTopHeight(WindowInsets.safeDrawing)
                            .background(statusBarColor),
                    )
                }
                // The safety screen is one color top to bottom, so it also fills the navigation bar area.
                if (statusBarColor != null && current is Screen.Inspection) {
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .windowInsetsBottomHeight(WindowInsets.safeDrawing)
                            .background(statusBarColor),
                    )
                }
            }
        }
    }
}

/**
 * The inspection of one assessment: the safety interrupt when the engine reports possible immediate
 * danger, otherwise the guided inspection. The synthetic demo case is shown read-only.
 */
@Composable
private fun InspectionDestination(
    assessment: BuildingAssessment,
    services: AppServices,
    memory: InspectionMemory,
    hasKey: Boolean,
    scope: CoroutineScope,
    replyLanguage: String,
    showBack: Boolean,
    navigator: Navigator,
) {
    val plan = remember(assessment) { inspectionPlanFor(assessment) }
    val openFindings = { navigator.open(Screen.Findings(assessment.id)) }
    if (plan.isSuspendedForSafety) {
        val findings = remember(assessment) { services.store.evaluate(assessment).findings }
        SafetyInterruptScreen(
            finding = findings.firstOrNull { it.ruleId == ImmediateDangerRule.id },
            onSeeRecorded = openFindings,
            showBack = showBack,
            onBack = navigator::back,
        )
        return
    }
    val controller = remember(services, hasKey) { services.inspectionController(hasKey) }
    InspectionScreen(
        assessment = assessment,
        plan = plan,
        findings = remember(assessment) { services.store.evaluate(assessment).findings },
        session =
            if (assessment.isDemo) {
                null
            } else {
                rememberInspectionSession(
                    assessmentId = assessment.id,
                    controller = controller,
                    memory = memory,
                    scope = scope,
                    replyLanguage = replyLanguage,
                    currentAssessment = { services.store.find(assessment.id) ?: assessment },
                )
            },
        thumbnailLoader = services.thumbnailImages(assessment.id),
        imageLoader = services.photoImages(assessment.id),
        showBack = showBack,
        onBack = navigator::back,
        onOpenEvidence = { navigator.open(Screen.Evidence(assessment.id, it.id)) },
        onOpenFinding = { navigator.open(Screen.Findings(assessment.id, it.id)) },
        onOpenFindings = openFindings,
    )
}

/** Saves a half-filled profile as the same JSON the repository writes. */
private val AssessmentDraftSaver: Saver<BuildingAssessment?, String> =
    Saver(
        save = { draft -> draft?.let(AssessmentCodec::encode).orEmpty() },
        restore = { text -> AssessmentCodec.decodeOrNull(text) },
    )

/** Tells the owner that something could not be saved or deleted. It stays until dismissed. */
@Composable
private fun StorageFailureBanner(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tone = StructLensTheme.palette.attention
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier =
            modifier
                .padding(Spacing.Lg)
                .widthIn(max = 560.dp)
                .background(tone.container, StructLensShapes.Card)
                .border(Dimens.Hairline, tone.accent, StructLensShapes.Card)
                .padding(Spacing.Md),
    ) {
        Text(
            text = stringResource(Res.string.notice_storage_failed),
            style = MaterialTheme.typography.bodyMedium,
            color = tone.content,
            modifier = Modifier.weight(1f),
        )
        SecondaryButton(text = stringResource(Res.string.dismiss), onClick = onDismiss)
    }
}
