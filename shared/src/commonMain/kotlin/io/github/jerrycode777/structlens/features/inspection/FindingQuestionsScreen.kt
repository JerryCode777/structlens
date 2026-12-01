package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.agent.InspectionAssistant
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.InterviewEntry
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.PriorityChip
import io.github.jerrycode777.structlens.designsystem.ScreenHeader
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.findings.Disclaimer
import io.github.jerrycode777.structlens.features.findings.label
import io.github.jerrycode777.structlens.features.findings.ordinalCode
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.ask_empty
import io.github.jerrycode777.structlens.resources.ask_explain
import io.github.jerrycode777.structlens.resources.ask_general_question
import io.github.jerrycode777.structlens.resources.ask_hint
import io.github.jerrycode777.structlens.resources.ask_intro
import io.github.jerrycode777.structlens.resources.ask_overline
import io.github.jerrycode777.structlens.resources.ask_you
import io.github.jerrycode777.structlens.resources.back
import io.github.jerrycode777.structlens.resources.consent_agree_continue
import io.github.jerrycode777.structlens.resources.consent_interview_body
import io.github.jerrycode777.structlens.resources.finding_code
import io.github.jerrycode777.structlens.resources.inspection_asked_by_agent
import io.github.jerrycode777.structlens.resources.inspection_busy
import io.github.jerrycode777.structlens.resources.inspection_synthetic
import org.jetbrains.compose.resources.stringResource

private val OwnerBubble = RoundedCornerShape(topStart = 14.dp, topEnd = 4.dp, bottomEnd = 14.dp, bottomStart = 14.dp)
private val AssistantBubble =
    RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 14.dp)
private val ContentMaxWidth = 720.dp
private val BubbleMaxWidth = 560.dp

/**
 * "Ask about this finding": the owner's questions about one finding and the assistant's
 * explanations. The assistant is shown only what the rule engine recorded for this finding and has
 * no way to change it; the finding and its priority stay exactly as the engine produced them.
 *
 * @param findingForAssistant the same finding as the assistant is told about it. It is in English
 *   whatever language [finding] is shown in, so what reaches the model does not depend on the app language.
 * @param number the finding's position in the engine's list, as on the sketch and in the report.
 */
@Composable
fun FindingQuestionsScreen(
    assessment: BuildingAssessment,
    finding: AssessmentFinding,
    number: Int,
    session: InspectionSession,
    findingForAssistant: AssessmentFinding = finding,
    onBack: () -> Unit,
) {
    val exchanges = assessment.interview.filter { it.findingId == finding.id }
    val scheme = MaterialTheme.colorScheme

    WithReadAloud {
        Column(Modifier.fillMaxSize().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
                modifier =
                    Modifier
                        .weight(1f)
                        .widthIn(max = ContentMaxWidth)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(Spacing.Xl),
            ) {
                ScreenHeader(
                    overline =
                        stringResource(
                            Res.string.ask_overline,
                            stringResource(Res.string.finding_code, ordinalCode(number)),
                        ),
                    title = finding.title,
                    backDescription = stringResource(Res.string.back),
                    onBack = onBack,
                )
                PriorityChip(finding.priority, finding.priority.label())
                Note(stringResource(Res.string.ask_intro))
                if (session.isSynthetic) MonoLabel(stringResource(Res.string.inspection_synthetic))

                if (exchanges.isEmpty()) Note(stringResource(Res.string.ask_empty))
                exchanges.forEach { Exchange(it) }

                if (session.isBusy) MonoLabel(stringResource(Res.string.inspection_busy).uppercase())
                session.notice?.let { Note(it.text()) }
                Disclaimer()
            }

            Column(
                modifier = Modifier.fillMaxWidth().background(scheme.surface),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.fillMaxWidth().height(Dimens.Hairline).background(scheme.outlineVariant))
                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
                    modifier =
                        Modifier
                            .widthIn(max = ContentMaxWidth)
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.Xl, vertical = Spacing.Md),
                ) {
                    if (!session.canInterview) {
                        // Same agreement as the interview: the question and the finding's text go to the provider.
                        Note(stringResource(Res.string.consent_interview_body))
                        PrimaryButton(
                            text = stringResource(Res.string.consent_agree_continue),
                            onClick = session::agreeToShareAnswers,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        if (exchanges.isEmpty()) {
                            PrimaryButton(
                                text = stringResource(Res.string.ask_explain),
                                onClick = { session.explainFinding(findingForAssistant) },
                                enabled = !session.isBusy,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        AnswerField(
                            value = session.questionDraft(finding),
                            onValueChange = { session.updateQuestionDraft(finding, it) },
                            enabled = !session.isBusy,
                            onSend = { session.sendQuestion(findingForAssistant) },
                            hint = stringResource(Res.string.ask_hint),
                        )
                    }
                }
            }
        }
    }
}

/** One question of the owner and the assistant's explanation under it. */
@Composable
private fun Exchange(entry: InterviewEntry) {
    val scheme = MaterialTheme.colorScheme
    // The general request is logged in English by the core; it is shown in the app language.
    val question =
        if (entry.question == InspectionAssistant.GENERAL_EXPLANATION_QUESTION) {
            stringResource(Res.string.ask_general_question)
        } else {
            entry.question
        }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm), modifier = Modifier.fillMaxWidth()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
            horizontalAlignment = Alignment.End,
            modifier = Modifier.fillMaxWidth(),
        ) {
            MonoLabel(stringResource(Res.string.ask_you))
            Text(
                text = question,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSecondary,
                modifier =
                    Modifier
                        .widthIn(max = BubbleMaxWidth)
                        .background(scheme.secondary, OwnerBubble)
                        .padding(horizontal = 14.dp, vertical = Spacing.Md),
            )
        }
        entry.answer?.let { answer ->
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                MonoLabel(stringResource(Res.string.inspection_asked_by_agent))
                Text(
                    text = answer,
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurface,
                    modifier =
                        Modifier
                            .widthIn(max = BubbleMaxWidth)
                            .background(scheme.surface, AssistantBubble)
                            .border(Dimens.Hairline, scheme.outlineVariant, AssistantBubble)
                            .padding(horizontal = 14.dp, vertical = Spacing.Md),
                )
                ReadAloudButton(answer)
            }
        }
    }
}
