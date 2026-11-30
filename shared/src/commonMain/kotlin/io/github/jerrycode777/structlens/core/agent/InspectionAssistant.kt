package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.Evidence

/** How a turn ended. */
sealed interface TurnEnd {
    data object Completed : TurnEnd

    /** The model kept calling tools; the turn was cut off. Accepted calls up to that point still count. */
    data object StepLimitReached : TurnEnd

    data class Failed(
        val kind: AgentFailure,
        val detail: String? = null,
    ) : TurnEnd
}

/** Everything one turn produced. [assessment] is the new state to save; findings come from the rule engine. */
data class AgentTurn(
    val assessment: BuildingAssessment,
    val message: String?,
    /** True when the model's message read as a safety verdict and was replaced by [WITHHELD_MESSAGE]. */
    val messageWithheld: Boolean,
    val photoRequests: List<AdditionalPhotoRequest>,
    val outcomes: List<ToolOutcome>,
    val end: TurnEnd,
    /** True when a scripted agent produced this turn: show it as demo output, not as AI analysis. */
    val isSynthetic: Boolean,
)

/**
 * Runs a turn with a [VisionAgent]: asks the model, passes every proposed call through the
 * [toolbox], reports the outcomes back and repeats until the model stops calling tools.
 *
 * The model never receives the assessment to edit. The only state changes are the ones the
 * toolbox accepted, so a failing or misbehaving model leaves a valid assessment behind.
 */
class InspectionAssistant(
    private val agent: VisionAgent,
    private val toolbox: AgentToolbox,
    private val loadPhoto: suspend (Evidence) -> AgentPhoto?,
    private val maxSteps: Int = DEFAULT_MAX_STEPS,
    private val maxToolCalls: Int = DEFAULT_MAX_TOOL_CALLS,
) {
    suspend fun analysePhoto(
        assessment: BuildingAssessment,
        evidenceId: String,
    ): AgentTurn {
        val evidence = assessment.evidence.firstOrNull { it.id == evidenceId }
        val photo =
            evidence?.let { loadPhoto(it) }
                ?: return failed(assessment, AgentFailure.PHOTO_UNAVAILABLE)
        return runTurn(assessment, TurnScope.PhotoAnalysis(evidenceId)) { steps ->
            agent.analysePhoto(PhotoAnalysisRequest(photo, toolbox.definitions, steps))
        }
    }

    /**
     * Continues the interview. Pass the owner's latest answer as [ownerMessage]; leave it null to let
     * the assistant open the conversation or ask its next question.
     */
    suspend fun continueInterview(
        assessment: BuildingAssessment,
        transcript: List<InterviewMessage>,
        ownerMessage: String? = null,
    ): AgentTurn {
        val messages = transcript + listOfNotNull(ownerMessage?.let { InterviewMessage(Speaker.OWNER, it) })
        return runTurn(assessment, TurnScope.Interview(hasOwnerAnswer = ownerMessage != null)) { steps ->
            agent.continueInterview(InterviewRequest(messages, toolbox.definitions, steps))
        }
    }

    private suspend fun runTurn(
        initial: BuildingAssessment,
        scope: TurnScope,
        ask: suspend (List<AgentStep>) -> AgentReply,
    ): AgentTurn {
        var assessment = initial
        var message: String? = null
        var withheld = false
        val steps = mutableListOf<AgentStep>()
        val photoRequests = mutableListOf<AdditionalPhotoRequest>()

        fun turn(end: TurnEnd) =
            AgentTurn(
                assessment = assessment,
                message = message,
                messageWithheld = withheld,
                photoRequests = photoRequests.toList(),
                outcomes = steps.flatMap { it.outcomes },
                end = end,
                isSynthetic = agent.isSynthetic,
            )

        repeat(maxSteps) {
            val proposal =
                when (val reply = ask(steps.toList())) {
                    is AgentReply.Failure -> return turn(TurnEnd.Failed(reply.kind, reply.detail))
                    is AgentReply.Proposal -> reply
                }
            proposal.message?.takeIf { it.isNotBlank() }?.let { text ->
                withheld = VerdictLanguage.containsVerdict(text)
                message = if (withheld) WITHHELD_MESSAGE else text.trim()
            }
            if (proposal.toolCalls.isEmpty()) return turn(TurnEnd.Completed)

            var callsSoFar = steps.sumOf { it.outcomes.size }
            val outcomes =
                proposal.toolCalls.map { call ->
                    if (callsSoFar++ >= maxToolCalls) {
                        ToolOutcome.Rejected(
                            call.id,
                            call.name,
                            ToolRejection.LIMIT_REACHED,
                            "Too many tool calls in one turn.",
                        )
                    } else {
                        val execution = toolbox.execute(call, assessment, scope)
                        assessment = execution.assessment
                        execution.photoRequest?.let(photoRequests::add)
                        execution.outcome
                    }
                }
            steps += AgentStep(proposal, outcomes)
        }
        return turn(TurnEnd.StepLimitReached)
    }

    private fun failed(
        assessment: BuildingAssessment,
        kind: AgentFailure,
    ) = AgentTurn(assessment, null, false, emptyList(), emptyList(), TurnEnd.Failed(kind), agent.isSynthetic)

    companion object {
        /** Shown instead of a model message that stated a conclusion about the building. */
        const val WITHHELD_MESSAGE =
            "The assistant's reply was withheld because it stated a conclusion about the building. " +
                "Conclusions come only from the rule-based findings and from a qualified professional."
        const val DEFAULT_MAX_STEPS = 6
        const val DEFAULT_MAX_TOOL_CALLS = 24
    }
}
