package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.agent.InspectionAssistant
import io.github.jerrycode777.structlens.core.assessment.InspectionPlan
import io.github.jerrycode777.structlens.core.assessment.PhotoRequest
import io.github.jerrycode777.structlens.core.assessment.PhotoRequestReason
import io.github.jerrycode777.structlens.core.assessment.showsTheBuilding
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.InterviewEntry
import io.github.jerrycode777.structlens.core.domain.Interviewer
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.findings.dashedBorder
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.evidence_open
import io.github.jerrycode777.structlens.resources.inspection_asked_by_agent
import io.github.jerrycode777.structlens.resources.inspection_asked_by_app
import io.github.jerrycode777.structlens.resources.inspection_choose_photo
import io.github.jerrycode777.structlens.resources.inspection_next_photo
import io.github.jerrycode777.structlens.resources.inspection_no_interview
import io.github.jerrycode777.structlens.resources.inspection_observation_saved
import io.github.jerrycode777.structlens.resources.inspection_photos_label
import io.github.jerrycode777.structlens.resources.inspection_photos_progress
import io.github.jerrycode777.structlens.resources.inspection_profile_updated
import io.github.jerrycode777.structlens.resources.inspection_retake
import io.github.jerrycode777.structlens.resources.inspection_still_needed
import io.github.jerrycode777.structlens.resources.inspection_take_photo
import io.github.jerrycode777.structlens.resources.inspection_waiting_answer
import org.jetbrains.compose.resources.stringResource

private val ThumbnailSize = 88.dp
private val QuestionBubble = RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 14.dp)
private val AnswerBubble = RoundedCornerShape(topStart = 14.dp, topEnd = 4.dp, bottomEnd = 14.dp, bottomStart = 14.dp)
private val BubbleMaxWidth = 320.dp

/** Thumbnails of the photos taken so far and how many of the planned ones exist. */
@Composable
internal fun EvidenceStrip(
    evidence: List<Evidence>,
    plan: InspectionPlan,
    imageLoader: EvidenceImageLoader?,
    onOpen: (Evidence) -> Unit,
    modifier: Modifier = Modifier,
) {
    val missing = plan.requests.count { it.reason == PhotoRequestReason.NOT_PHOTOGRAPHED }
    // A photo that does not show a home is in the strip, but it is not one of the photos taken.
    val taken = evidence.count { it.showsTheBuilding }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
        ) {
            evidence.forEach { photo -> EvidenceThumbnail(photo, imageLoader, onClick = { onOpen(photo) }) }
        }
        Column {
            Text(
                text = stringResource(Res.string.inspection_photos_progress, taken, taken + missing),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(Res.string.inspection_photos_label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EvidenceThumbnail(
    evidence: Evidence,
    imageLoader: EvidenceImageLoader?,
    onClick: () -> Unit,
) {
    val caution = StructLensTheme.palette.caution
    val retake = evidence.quality.needsRetake
    val subject = evidence.subject.label()
    // The label sits under the picture and may wrap, so it is never cut at large font sizes.
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier =
            Modifier
                .width(ThumbnailSize)
                .clip(StructLensShapes.Inset)
                .clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(Res.string.evidence_open, subject),
                    onClick = onClick,
                ),
    ) {
        EvidenceImage(
            evidence = evidence,
            imageLoader = imageLoader,
            contentDescription = subject,
            modifier =
                Modifier
                    .size(ThumbnailSize)
                    .clip(StructLensShapes.Inset)
                    .then(if (retake) Modifier.border(1.5.dp, caution.accent, StructLensShapes.Inset) else Modifier),
        )
        Text(
            text =
                when {
                    // The subject is what the owner chose, and this photo does not show it.
                    evidence.scopeIssue != null -> evidence.statusLabel()

                    retake -> "$subject · ${evidence.quality.label()}"

                    else -> subject
                },
            style = MaterialTheme.typography.labelSmall,
            color = if (retake) caution.content else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The photo the plan asks for next: why it matters, how to take it safely, and the capture buttons. */
@Composable
internal fun NextPhotoCard(
    request: PhotoRequest,
    session: InspectionSession?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val subject = request.subject.label().uppercase()
    val title =
        when (request.reason) {
            PhotoRequestReason.NOT_PHOTOGRAPHED -> stringResource(Res.string.inspection_next_photo, subject)
            PhotoRequestReason.RETAKE_NEEDED -> stringResource(Res.string.inspection_retake, subject)
        }
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier =
            modifier
                .fillMaxWidth()
                .background(scheme.primaryContainer, StructLensShapes.Card)
                .padding(14.dp),
    ) {
        MonoLabel(title, color = scheme.onPrimaryContainer)
        // Purpose and guidance are the rule engine's own words, shared with the AI agent.
        Text(text = request.purpose, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
        Text(text = request.guidance, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
        if (session != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                if (session.canTakePhoto) {
                    PrimaryButton(
                        text = stringResource(Res.string.inspection_take_photo),
                        onClick = { session.takePhoto(request.subject) },
                        enabled = !session.isBusy,
                        modifier = Modifier.weight(1f).height(Dimens.SecondaryButtonHeight),
                    )
                    SecondaryButton(
                        text = stringResource(Res.string.inspection_choose_photo),
                        onClick = { session.choosePhoto(request.subject) },
                        enabled = !session.isBusy,
                        modifier = Modifier.weight(1f).height(Dimens.SecondaryButtonHeight),
                    )
                } else {
                    PrimaryButton(
                        text = stringResource(Res.string.inspection_choose_photo),
                        onClick = { session.choosePhoto(request.subject) },
                        enabled = !session.isBusy,
                        modifier = Modifier.weight(1f).height(Dimens.SecondaryButtonHeight),
                    )
                }
            }
        }
    }
}

/** The other photos still missing, as dashed rows. Tapping one makes it the next photo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StillNeeded(
    requests: List<PhotoRequest>,
    onSelect: (PhotoRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (requests.isEmpty()) return
    val unknownLine = StructLensTheme.palette.drawingUnknownLine
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier) {
        MonoLabel(stringResource(Res.string.inspection_still_needed))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            requests.forEach { request ->
                Text(
                    text = request.subject.label(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier
                            .clip(StructLensShapes.Control)
                            .dashedBorder(unknownLine, cornerRadius = 12f)
                            .clickable(role = Role.Button) { onSelect(request) }
                            .defaultMinSize(minHeight = Dimens.TouchTarget)
                            .wrapContentHeight(Alignment.CenterVertically)
                            .padding(horizontal = Spacing.Md),
                )
            }
        }
    }
}

/** The interview log as a conversation: each question, the owner's answer and what the answer changed. */
@Composable
internal fun InterviewLog(
    interview: List<InterviewEntry>,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md), modifier = modifier.fillMaxWidth()) {
        if (interview.isEmpty()) {
            Text(
                text = stringResource(Res.string.inspection_no_interview),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        interview.forEach { entry -> InterviewTurn(entry) }
    }
}

@Composable
private fun InterviewTurn(entry: InterviewEntry) {
    val scheme = MaterialTheme.colorScheme
    // An answer the owner volunteered has no question to show.
    if (entry.question != InspectionAssistant.UNPROMPTED_QUESTION) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
            MonoLabel(
                stringResource(
                    when (entry.askedBy) {
                        Interviewer.APP -> Res.string.inspection_asked_by_app
                        Interviewer.AI_AGENT -> Res.string.inspection_asked_by_agent
                    },
                ),
            )
            Text(
                text = entry.question,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                modifier =
                    Modifier
                        .widthIn(max = BubbleMaxWidth)
                        .background(scheme.surface, QuestionBubble)
                        .border(Dimens.Hairline, scheme.outlineVariant, QuestionBubble)
                        .padding(horizontal = 14.dp, vertical = Spacing.Md),
            )
            ReadAloudButton(entry.question)
        }
    }
    val answer = entry.answer
    if (answer == null) {
        MonoLabel(stringResource(Res.string.inspection_waiting_answer).uppercase())
        return
    }
    Box(contentAlignment = Alignment.CenterEnd, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = answer,
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSecondary,
            modifier =
                Modifier
                    .widthIn(max = BubbleMaxWidth)
                    .background(scheme.secondary, AnswerBubble)
                    .padding(horizontal = 14.dp, vertical = Spacing.Md),
        )
    }
    if (entry.changedProfileFields.isNotEmpty()) {
        val fields = entry.changedProfileFields.map { it.label() }
        ChangeChip(stringResource(Res.string.inspection_profile_updated, fields.joinToString(", ")))
    }
    if (entry.changedObservationIds.isNotEmpty()) ChangeChip(stringResource(Res.string.inspection_observation_saved))
}

/** Dashed chip saying what an answer changed in the assessment. */
@Composable
private fun ChangeChip(text: String) {
    MonoLabel(
        text = text,
        color = MaterialTheme.colorScheme.onSurface,
        modifier =
            Modifier
                .dashedBorder(StructLensTheme.palette.drawingUnknownLine, cornerRadius = 10f)
                .padding(horizontal = 10.dp, vertical = Spacing.Sm),
    )
}
