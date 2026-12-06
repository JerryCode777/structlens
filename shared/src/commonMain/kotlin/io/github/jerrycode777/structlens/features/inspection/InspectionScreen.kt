package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.assessment.InspectionPlan
import io.github.jerrycode777.structlens.core.assessment.PhotoRequest
import io.github.jerrycode777.structlens.core.assessment.PhotoRequestReason
import io.github.jerrycode777.structlens.core.assessment.plannedSubjectsFor
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.features.building.BuildingSketch
import io.github.jerrycode777.structlens.features.findings.DemoNotice
import io.github.jerrycode777.structlens.features.findings.Disclaimer
import io.github.jerrycode777.structlens.features.profile.PlanEntryCard
import io.github.jerrycode777.structlens.features.profile.QuickProfile
import io.github.jerrycode777.structlens.features.profile.QuickProfileCard
import io.github.jerrycode777.structlens.features.profile.lacksDecisiveFacts
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.consent_interview_agree
import io.github.jerrycode777.structlens.resources.consent_interview_body
import io.github.jerrycode777.structlens.resources.consent_photo_body
import io.github.jerrycode777.structlens.resources.consent_photo_send
import io.github.jerrycode777.structlens.resources.consent_photo_title
import io.github.jerrycode777.structlens.resources.failure_consent_required
import io.github.jerrycode777.structlens.resources.failure_demo_busy
import io.github.jerrycode777.structlens.resources.failure_demo_closed
import io.github.jerrycode777.structlens.resources.failure_invalid_response
import io.github.jerrycode777.structlens.resources.failure_network
import io.github.jerrycode777.structlens.resources.failure_not_configured
import io.github.jerrycode777.structlens.resources.failure_payment_required
import io.github.jerrycode777.structlens.resources.failure_photo_unavailable
import io.github.jerrycode777.structlens.resources.failure_provider_unavailable
import io.github.jerrycode777.structlens.resources.failure_rate_limited
import io.github.jerrycode777.structlens.resources.failure_request_rejected
import io.github.jerrycode777.structlens.resources.failure_unauthorized
import io.github.jerrycode777.structlens.resources.inspection_after_first_photo
import io.github.jerrycode777.structlens.resources.inspection_ask_next
import io.github.jerrycode777.structlens.resources.inspection_busy
import io.github.jerrycode777.structlens.resources.inspection_demo_read_only
import io.github.jerrycode777.structlens.resources.inspection_interview
import io.github.jerrycode777.structlens.resources.inspection_note_label
import io.github.jerrycode777.structlens.resources.inspection_photos_complete
import io.github.jerrycode777.structlens.resources.inspection_photos_label
import io.github.jerrycode777.structlens.resources.inspection_photos_progress
import io.github.jerrycode777.structlens.resources.inspection_synthetic
import io.github.jerrycode777.structlens.resources.notice_analysis_not_set_up
import io.github.jerrycode777.structlens.resources.notice_assessment_gone
import io.github.jerrycode777.structlens.resources.notice_photo_out_of_scope
import io.github.jerrycode777.structlens.resources.notice_photo_too_large
import io.github.jerrycode777.structlens.resources.notice_picker_failed
import io.github.jerrycode777.structlens.resources.notice_reply_withheld
import io.github.jerrycode777.structlens.resources.notice_storage_failed
import io.github.jerrycode777.structlens.resources.notice_unexpected_failure
import io.github.jerrycode777.structlens.resources.notice_unsupported_image
import org.jetbrains.compose.resources.stringResource

private val TwoPaneMinWidth = 820.dp
private val WorkspaceMinWidth = 1040.dp
private val InterviewPaneWidth = 380.dp

/**
 * Guided inspection: the photos taken so far, the next photo the plan asks for, and the interview.
 * Everything shown comes from [assessment] and [plan]; [session] carries the actions. A null
 * [session] makes the screen read-only, as for the synthetic demo case.
 *
 * The layout follows the room available: one column, photos beside the interview, or the full
 * workspace with the evidence list, the photo viewer and the interview side by side.
 *
 * @param thumbnailLoader small previews for strips and lists.
 * @param imageLoader full photos for the viewer of the workspace.
 */
@Composable
fun InspectionScreen(
    assessment: BuildingAssessment,
    plan: InspectionPlan,
    result: AssessmentResult,
    session: InspectionSession?,
    thumbnailLoader: EvidenceImageLoader?,
    imageLoader: EvidenceImageLoader?,
    onOpenEvidence: (Evidence) -> Unit,
    onOpenFinding: (AssessmentFinding) -> Unit,
    onOpenFindings: () -> Unit,
    quickProfile: QuickProfile? = null,
    onOpenSettings: (() -> Unit)? = null,
    onOpenPlan: (() -> Unit)? = null,
) {
    val findings = result.findings
    var selectedSubject by rememberSaveable(assessment.id) { mutableStateOf<ElementType?>(null) }
    val nextRequest = plan.requests.firstOrNull { it.subject == selectedSubject } ?: plan.requests.firstOrNull()

    val photos: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) {
            if (assessment.evidence.isNotEmpty()) {
                EvidenceStrip(assessment.evidence, thumbnailLoader, onOpenEvidence)
            }
            if (assessment.isDemo) {
                DemoNotice()
                Note(stringResource(Res.string.inspection_demo_read_only))
            }
            session?.let { PhotoConsentCard(assessment.firstUnreviewed(), it) }
            InspectionStage(
                assessment,
                plan,
                result,
                session,
                thumbnailLoader,
                onOpenFindings,
                quickProfile,
                onOpenFinding,
            )
            if (nextRequest != null) {
                NextPhotoCard(nextRequest, session)
                StillNeeded(plan.requests - nextRequest, onSelect = { selectedSubject = it.subject })
            } else if (plan.isComplete) {
                Note(stringResource(Res.string.inspection_photos_complete))
                // Every requested part has its photo; one more can still be added.
                session?.let { AddAnotherPhotoCard(plannedSubjectsFor(assessment.profile), it) }
            }
            // Something the owner knows and no photo shows; it needs no photo to be drawn.
            if (onOpenPlan != null) {
                PlanEntryCard(
                    hasSketch = assessment.planDrawing != null || assessment.planSketch != null,
                    onOpen = onOpenPlan,
                )
            }
            // These layouts have no photo pane, so each photo's actions are listed here.
            session?.let { ManagePhotosCard(assessment, it, thumbnailLoader) }
            session?.let { SessionStatus(it, onOpenSettings) }
        }
    }
    val interview: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md)) {
            MonoLabel(stringResource(Res.string.inspection_interview))
            if (session?.isSynthetic == true) MonoLabel(stringResource(Res.string.inspection_synthetic))
            // Explanations of findings are a separate conversation, shown with their finding.
            InterviewLog(assessment.interview.filter { it.findingId == null })
        }
    }
    // The step bar above this screen says which step this is and leads everywhere else, so the
    // screen keeps one line for itself: how many of the photos there are. The name is in the bar.
    val header: @Composable () -> Unit = {
        val missing = plan.requests.count { it.reason == PhotoRequestReason.NOT_PHOTOGRAPHED }
        val taken = assessment.photosOfTheBuilding
        StepCount(
            stringResource(Res.string.inspection_photos_progress, taken, taken + missing) + " " +
                stringResource(Res.string.inspection_photos_label),
        )
    }
    // Before the first photo there is one thing to do, and the screen is only that.
    // An interview that was started without a photo has a conversation to show, so it gets the full screen.
    val nothingYet = assessment.evidence.isEmpty() && assessment.interview.none { it.findingId == null }
    val firstRequest = plan.requests.firstOrNull().takeIf { session != null && nothingYet }

    WithReadAloud {
        BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
            if (firstRequest != null && session != null) {
                FirstPhotoStep(assessment, firstRequest, session, header)
            } else if (maxWidth >= WorkspaceMinWidth) {
                InspectionWorkspace(
                    assessment = assessment,
                    plan = plan,
                    result = result,
                    session = session,
                    thumbnailLoader = thumbnailLoader,
                    imageLoader = imageLoader,
                    header = header,
                    interview = interview,
                    onOpenFinding = onOpenFinding,
                    onOpenFindings = onOpenFindings,
                    quickProfile = quickProfile,
                    onOpenSettings = onOpenSettings,
                    onOpenPlan = onOpenPlan,
                )
            } else if (maxWidth >= TwoPaneMinWidth) {
                Row(Modifier.fillMaxSize()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(Spacing.Xl),
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = Spacing.Section, vertical = 28.dp),
                    ) {
                        header()
                        photos()
                        Disclaimer()
                    }
                    val divider = MaterialTheme.colorScheme.outlineVariant
                    Box(Modifier.width(Dimens.Hairline).fillMaxHeight().background(divider))
                    Column(
                        Modifier
                            .width(InterviewPaneWidth)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surface),
                    ) {
                        Box(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(Spacing.Xl)) {
                            interview()
                        }
                        InterviewControls(assessment, session, onOpenSettings)
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(Spacing.Xl),
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(Spacing.Xl),
                    ) {
                        header()
                        photos()
                        interview()
                        Disclaimer()
                    }
                    InterviewControls(assessment, session, onOpenSettings)
                }
            }
        }
    }
}

/**
 * The Photos step of an assessment that has no photo yet: the one photo to take, large, and one
 * line about what follows. Everything else the step can show (the other parts still needed, the
 * two questions about the home, the plan, the conversation) arrives with the first photo, so that
 * taking it is the one obvious thing to do here. It says the same at every width; in a wide window the
 * column is wider and the card puts its buttons beside its words, so the step does not sit as a narrow
 * strip in the middle of an empty page.
 */
@Composable
private fun FirstPhotoStep(
    assessment: BuildingAssessment,
    request: PhotoRequest,
    session: InspectionSession,
    header: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= FirstPhotoWideMinWidth
        FirstPhotoColumn(assessment, request, session, header, wide)
    }
}

@Composable
private fun FirstPhotoColumn(
    assessment: BuildingAssessment,
    request: PhotoRequest,
    session: InspectionSession,
    header: @Composable () -> Unit,
    wide: Boolean,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Xl),
            modifier =
                Modifier
                    .widthIn(max = if (wide) FirstPhotoWideMaxWidth else FirstPhotoMaxWidth)
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(if (wide) Spacing.Section else Spacing.Xl),
        ) {
            header()
            NextPhotoCard(request, session, prominent = true, wide = wide)
            Note(stringResource(Res.string.inspection_after_first_photo))
            // What went wrong with a photo that was just tried is said here, where it happened.
            if (session.isBusy && session.stage == null) {
                MonoLabel(stringResource(Res.string.inspection_busy).uppercase())
            }
            session.notice?.takeUnless { it == InspectionNotice.NoAssistant }?.let { Note(it.text()) }
            Disclaimer()
        }
        // Where an assistant is set up the owner may prefer to start by answering; without one this is nothing.
        InterviewControls(assessment, session)
    }
}

private val FirstPhotoMaxWidth = 560.dp
private val FirstPhotoWideMaxWidth = 960.dp

// Beside the step rail a window of 1000 dp leaves this step about 780 dp, which is room for the wide card.
private val FirstPhotoWideMinWidth = 760.dp

/**
 * The photo and the house together. With a session it is the outcome of the last photo; the
 * read-only demo case shows its marked illustration instead, so the two panels are always a pair.
 *
 * @param showHouse false where the house would repeat what is already on screen.
 */
@Composable
internal fun InspectionStage(
    assessment: BuildingAssessment,
    plan: InspectionPlan,
    result: AssessmentResult,
    session: InspectionSession?,
    imageLoader: EvidenceImageLoader?,
    onOpenFindings: () -> Unit,
    quickProfile: QuickProfile?,
    onOpenFinding: (AssessmentFinding) -> Unit,
    showHouse: Boolean = true,
) {
    val findings = result.findings
    // Without a session nothing is analysed here: the photo shown is the last one with marks on it.
    val markedPhoto =
        assessment.evidence
            .lastOrNull { photo ->
                assessment.observations.any {
                    it.locations.any { place ->
                        place.evidenceId ==
                            photo.id
                    }
                }
            }.takeIf { session == null }
    val hasOutcome =
        if (session == null) {
            markedPhoto != null
        } else {
            session.stage != null ||
                assessment.latestReviewedPhoto() != null ||
                (quickProfile != null && assessment.evidence.isNotEmpty() && assessment.profile.lacksDecisiveFacts)
        }
    // The photo first: it is what the owner just did.
    StagePanels(
        first =
            if (!hasOutcome) {
                null
            } else {
                { panel ->
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Lg), modifier = panel) {
                        if (session != null) {
                            PhotoOutcome(
                                assessment,
                                plan,
                                findings,
                                session,
                                imageLoader,
                                onOpenFindings,
                                quickProfile,
                                onOpenFinding,
                            )
                        } else if (markedPhoto != null) {
                            StructLensCard(Modifier.fillMaxWidth()) {
                                EvidencePhoto(
                                    assessment = assessment,
                                    evidence = markedPhoto,
                                    imageLoader = imageLoader,
                                    findings = findings,
                                    onOpenFinding = onOpenFinding,
                                    zoomable = false,
                                    modifier = Modifier.padding(Spacing.Lg),
                                )
                            }
                        }
                    }
                }
            },
        second =
            if (showHouse && assessment.showsHouseOnInspection) {
                { panel -> HouseCard(assessment, result, onOpenFinding, panel) }
            } else {
                null
            },
    )
}

/**
 * True once there is something for the house to show. A brand-new assessment keeps the "take a
 * photo" card on top instead of an empty outline.
 */
internal val BuildingAssessment.showsHouseOnInspection: Boolean
    get() = isDemo || evidence.isNotEmpty() || !profile.lacksDecisiveFacts

/** The sketch of what is known about the home. It changes as photos and answers arrive; a pin opens its finding. */
@Composable
internal fun HouseCard(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    onOpenFinding: (AssessmentFinding) -> Unit,
    modifier: Modifier = Modifier,
) {
    StructLensCard(modifier) {
        BuildingSketch(
            assessment = assessment,
            result = result,
            onFindingClick = { id -> result.findings.firstOrNull { it.id == id }?.let(onOpenFinding) },
            modifier = Modifier.fillMaxWidth().padding(Spacing.Lg),
        )
    }
}

/**
 * The payoff of a photo, in the order it happens: the named steps while it is analysed, then its
 * result in plain words, then the two facts still missing for the screening to say more.
 */
@Composable
internal fun PhotoOutcome(
    assessment: BuildingAssessment,
    plan: InspectionPlan,
    findings: List<AssessmentFinding>,
    session: InspectionSession,
    imageLoader: EvidenceImageLoader?,
    onOpenFindings: () -> Unit,
    quickProfile: QuickProfile?,
    onOpenFinding: (AssessmentFinding) -> Unit,
) {
    val stage = session.stage
    val latest = assessment.latestReviewedPhoto()
    if (stage != null) {
        // The photo being read is shown while it is read; its marks arrive when the reading ends.
        val reading = assessment.firstUnreviewed()
        AnalysisProgressCard(
            stage = stage,
            photo =
                reading?.let {
                    {
                        EvidencePhoto(
                            assessment = assessment,
                            evidence = it,
                            imageLoader = imageLoader,
                            isReading = stage == InspectionStage.READING_PHOTO,
                            zoomable = false,
                        )
                    }
                },
        )
    } else if (latest != null) {
        PhotoResultCard(assessment, latest, plan, findings, imageLoader, onOpenFindings, onOpenFinding)
    }
    // Asked after the first photo, never before it.
    if (quickProfile != null && assessment.evidence.isNotEmpty()) {
        // The examples have their full place in the Details step; here they wait behind one button.
        QuickProfileCard(
            assessment.profile,
            quickProfile,
            hasPlan = assessment.planSketch != null,
            examplesFirst = false,
        )
    }
}

/** The first photo nobody has reviewed yet, if any. */
internal fun BuildingAssessment.firstUnreviewed(): Evidence? =
    evidence.firstOrNull { it.quality == EvidenceQuality.NOT_REVIEWED }

/**
 * Per-photo consent for a live provider: one photo nobody has reviewed yet, what would be sent, and
 * the one button that sends it. Not shown for scripted agents, which send nothing.
 */
@Composable
internal fun PhotoConsentCard(
    unreviewed: Evidence?,
    session: InspectionSession,
) {
    if (!session.requiresConsent || unreviewed == null) return
    StructLensCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
            MonoLabel(stringResource(Res.string.consent_photo_title, unreviewed.subject.label().uppercase()))
            Note(stringResource(Res.string.consent_photo_body))
            PrimaryButton(
                text = stringResource(Res.string.consent_photo_send),
                onClick = { session.sendPhotoForAnalysis(unreviewed.id) },
                enabled = !session.isBusy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Progress, the assistant's remark on the last photo and the result of the last action. */
@Composable
internal fun SessionStatus(
    session: InspectionSession,
    onOpenSettings: (() -> Unit)? = null,
) {
    // A photo being analysed has its own card with the steps; this is for everything else.
    if (session.isBusy && session.stage == null) MonoLabel(stringResource(Res.string.inspection_busy).uppercase())
    session.note?.let { note ->
        StructLensCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = Modifier.padding(14.dp)) {
                MonoLabel(stringResource(Res.string.inspection_note_label))
                if (note.isSynthetic) MonoLabel(stringResource(Res.string.inspection_synthetic))
                Text(
                    text = note.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                ReadAloudButton(note.text)
            }
        }
    }
    session.notice?.let { Note(it.text()) }
    // Without a key nothing reviews a photo or asks a question. One quiet line says so, with the way
    // to add one inside it; nothing is pinned to the screen for a feature that is switched off.
    if (!session.hasAssistant) NeedsKeyLine(onOpenSettings)
}

/** The bottom bar of the interview, only where an assistant is set up: agreement first if needed, then "ask me" or the answer field. */
@Composable
internal fun InterviewControls(
    assessment: BuildingAssessment,
    session: InspectionSession?,
    onOpenSettings: (() -> Unit)? = null,
) {
    // The read-only demo case has no interview to continue.
    if (session == null) return
    val scheme = MaterialTheme.colorScheme
    // Without a key there is no interview to continue. The stage says so in one line; a bar pinned
    // to the bottom of the screen for something that cannot be used would only compete with the photo.
    if (!session.hasAssistant) return
    val openQuestion = assessment.interview.lastOrNull { it.findingId == null }?.takeUnless { it.isAnswered }
    Column(Modifier.fillMaxWidth().background(scheme.surface)) {
        Box(Modifier.fillMaxWidth().height(Dimens.Hairline).background(scheme.outlineVariant))
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            modifier = Modifier.padding(horizontal = Spacing.Xl, vertical = Spacing.Md),
        ) {
            when {
                !session.canInterview -> {
                    Note(stringResource(Res.string.consent_interview_body))
                    PrimaryButton(
                        text = stringResource(Res.string.consent_interview_agree),
                        onClick = session::agreeToShareAnswersAndStart,
                        enabled = !session.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                openQuestion == null -> {
                    PrimaryButton(
                        text = stringResource(Res.string.inspection_ask_next),
                        onClick = session::askNextQuestion,
                        enabled = !session.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                else -> {
                    AnswerField(
                        value = session.answerDraft,
                        onValueChange = session::updateAnswerDraft,
                        enabled = !session.isBusy,
                        onSend = session::sendAnswer,
                    )
                }
            }
        }
    }
}

@Composable
internal fun Note(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Plain words for what went wrong, without provider jargon or anything that sounds like a verdict. */
@Composable
internal fun InspectionNotice.text(): String =
    stringResource(
        when (this) {
            is InspectionNotice.PhotoOutOfScope -> {
                return "${stringResource(Res.string.notice_photo_out_of_scope)} ${issue.text()}"
            }

            InspectionNotice.UnsupportedImage -> {
                Res.string.notice_unsupported_image
            }

            InspectionNotice.PhotoTooLarge -> {
                Res.string.notice_photo_too_large
            }

            InspectionNotice.PickerFailed -> {
                Res.string.notice_picker_failed
            }

            InspectionNotice.NoAssistant -> {
                Res.string.notice_analysis_not_set_up
            }

            InspectionNotice.StorageFailed -> {
                Res.string.notice_storage_failed
            }

            InspectionNotice.UnexpectedFailure -> {
                Res.string.notice_unexpected_failure
            }

            InspectionNotice.AssessmentGone -> {
                Res.string.notice_assessment_gone
            }

            InspectionNotice.ReplyWithheld -> {
                Res.string.notice_reply_withheld
            }

            is InspectionNotice.AssistantFailed -> {
                when (failure) {
                    AgentFailure.NOT_CONFIGURED -> Res.string.failure_not_configured
                    AgentFailure.CONSENT_REQUIRED -> Res.string.failure_consent_required
                    AgentFailure.PHOTO_UNAVAILABLE -> Res.string.failure_photo_unavailable
                    AgentFailure.UNAUTHORIZED -> Res.string.failure_unauthorized
                    AgentFailure.PAYMENT_REQUIRED -> Res.string.failure_payment_required
                    AgentFailure.RATE_LIMITED -> Res.string.failure_rate_limited
                    AgentFailure.REQUEST_REJECTED -> Res.string.failure_request_rejected
                    AgentFailure.PROVIDER_UNAVAILABLE -> Res.string.failure_provider_unavailable
                    AgentFailure.NETWORK -> Res.string.failure_network
                    AgentFailure.INVALID_RESPONSE -> Res.string.failure_invalid_response
                    AgentFailure.DEMO_CLOSED -> Res.string.failure_demo_closed
                    AgentFailure.DEMO_BUSY -> Res.string.failure_demo_busy
                }
            }
        },
    )
