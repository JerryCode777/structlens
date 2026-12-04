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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.agent.InspectionAssistant
import io.github.jerrycode777.structlens.core.assessment.PhotoRequest
import io.github.jerrycode777.structlens.core.assessment.PhotoRequestReason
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
import io.github.jerrycode777.structlens.resources.inspection_first_photo_title
import io.github.jerrycode777.structlens.resources.inspection_next_photo
import io.github.jerrycode777.structlens.resources.inspection_no_interview
import io.github.jerrycode777.structlens.resources.inspection_observation_saved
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

/**
 * The one line a step of the path keeps for itself under the step bar, where it counts something.
 * The step bar already names the assessment and the step.
 */
@Composable
internal fun StepCount(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/** Thumbnails of the photos taken so far. Tapping one opens it. */
@Composable
internal fun EvidenceStrip(
    evidence: List<Evidence>,
    imageLoader: EvidenceImageLoader?,
    onOpen: (Evidence) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    ) {
        evidence.forEach { photo -> EvidenceThumbnail(photo, imageLoader, onClick = { onOpen(photo) }) }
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

/**
 * The photo the plan asks for next: why it matters, how to take it safely, and the capture buttons.
 *
 * @param prominent true where this card is the whole step: it gets a headline and its buttons one
 *   under the other, the camera first.
 * @param wide true where a prominent card has room to put the buttons beside the words instead of
 *   under them. It says the same things; nothing is added to fill the room.
 */
@Composable
internal fun NextPhotoCard(
    request: PhotoRequest,
    session: InspectionSession?,
    modifier: Modifier = Modifier,
    prominent: Boolean = false,
    wide: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val subject = request.subject.label().uppercase()
    val title =
        when (request.reason) {
            PhotoRequestReason.NOT_PHOTOGRAPHED -> stringResource(Res.string.inspection_next_photo, subject)
            PhotoRequestReason.RETAKE_NEEDED -> stringResource(Res.string.inspection_retake, subject)
        }
    val words: @Composable () -> Unit = {
        MonoLabel(title, color = scheme.onPrimaryContainer)
        if (prominent) {
            Text(
                text = stringResource(Res.string.inspection_first_photo_title),
                style = MaterialTheme.typography.headlineSmall,
                color = scheme.onSurface,
            )
        }
        // Purpose and guidance are the rule engine's own words, shared with the AI agent.
        Text(text = request.purpose, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
        Text(text = request.guidance, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
    }
    val card =
        modifier
            .fillMaxWidth()
            .background(scheme.primaryContainer, StructLensShapes.Card)
            .padding(if (prominent) Spacing.Xl else 14.dp)
    if (prominent && wide && session != null) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Section),
            verticalAlignment = Alignment.CenterVertically,
            modifier = card.testTag(WIDE_FIRST_PHOTO_TAG),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md), modifier = Modifier.weight(1f)) { words() }
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
                modifier = Modifier.width(WideCaptureWidth),
            ) {
                StackedCaptureButtons(request, session)
            }
        }
        return
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(if (prominent) Spacing.Md else 10.dp),
        modifier = card,
    ) {
        words()
        if (session != null) {
            val take = { session.takePhoto(request.subject) }
            val choose = { session.choosePhoto(request.subject) }
            val takeText = stringResource(Res.string.inspection_take_photo)
            val chooseText = stringResource(Res.string.inspection_choose_photo)
            val enabled = !session.isBusy
            if (prominent) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm), modifier = Modifier.fillMaxWidth()) {
                    StackedCaptureButtons(request, session)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    val size = Modifier.weight(1f).height(Dimens.SecondaryButtonHeight)
                    if (session.canTakePhoto) {
                        PrimaryButton(takeText, take, size, enabled = enabled)
                        SecondaryButton(chooseText, choose, size, enabled = enabled)
                    } else {
                        PrimaryButton(chooseText, choose, size, enabled = enabled)
                    }
                }
            }
        }
    }
}

/** The capture buttons one under the other, the camera first where there is one. */
@Composable
private fun StackedCaptureButtons(
    request: PhotoRequest,
    session: InspectionSession,
) {
    val take = { session.takePhoto(request.subject) }
    val choose = { session.choosePhoto(request.subject) }
    val chooseText = stringResource(Res.string.inspection_choose_photo)
    val enabled = !session.isBusy
    if (session.canTakePhoto) {
        val takeText = stringResource(Res.string.inspection_take_photo)
        PrimaryButton(takeText, take, Modifier.fillMaxWidth(), enabled = enabled)
        SecondaryButton(chooseText, choose, Modifier.fillMaxWidth(), enabled = enabled)
    } else {
        PrimaryButton(chooseText, choose, Modifier.fillMaxWidth(), enabled = enabled)
    }
}

/** Tag of the first-photo card when it is laid out for a wide window, for tests. */
internal const val WIDE_FIRST_PHOTO_TAG = "first-photo-wide"

/** How wide the buttons are beside the words of a wide first-photo card. */
private val WideCaptureWidth = 300.dp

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
