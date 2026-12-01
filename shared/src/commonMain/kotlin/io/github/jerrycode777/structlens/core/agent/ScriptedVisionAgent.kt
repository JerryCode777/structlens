package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.PhotoScopeIssue
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/**
 * A [VisionAgent] that replays prepared replies instead of calling a model. Used by tests and by
 * the offline demo. Its proposals go through the same toolbox validation as a real model's.
 */
class ScriptedVisionAgent(
    private val photoScript: (PhotoAnalysisRequest) -> AgentReply = { AgentReply.Proposal() },
    private val interviewScript: (InterviewRequest) -> AgentReply = { AgentReply.Proposal() },
    private val explanationScript: (FindingExplanationRequest) -> AgentReply = { AgentReply.Proposal() },
) : VisionAgent {
    private val explanationLog = mutableListOf<FindingExplanationRequest>()

    /** Every finding explanation request received so far. */
    val explanationRequests: List<FindingExplanationRequest> get() = explanationLog

    private val photoLog = mutableListOf<PhotoAnalysisRequest>()
    private val interviewLog = mutableListOf<InterviewRequest>()

    /** Every request received so far, so tests can check what the agent was shown. */
    val photoRequests: List<PhotoAnalysisRequest> get() = photoLog

    /** Every interview request received so far. */
    val interviewRequests: List<InterviewRequest> get() = interviewLog

    override val isSynthetic: Boolean = true

    override suspend fun analysePhoto(request: PhotoAnalysisRequest): AgentReply {
        photoLog += request
        return photoScript(request)
    }

    override suspend fun continueInterview(request: InterviewRequest): AgentReply {
        interviewLog += request
        return interviewScript(request)
    }

    override suspend fun explainFinding(request: FindingExplanationRequest): AgentReply {
        explanationLog += request
        return explanationScript(request)
    }

    companion object {
        /**
         * Replays [replies] in order, one per model step, for every kind of request. When the list
         * runs out the agent stops calling tools, which ends the turn.
         */
        fun replaying(vararg replies: AgentReply): ScriptedVisionAgent {
            val remaining = ArrayDeque(replies.toList())
            val next = { remaining.removeFirstOrNull() ?: AgentReply.Proposal() }
            return ScriptedVisionAgent({ next() }, { next() }, { next() })
        }

        /**
         * Behaves like a model shown a photo that is not of a home: it reports [reason] for every
         * photo and describes nothing.
         */
        fun reportingOutOfScope(reason: PhotoScopeIssue): ScriptedVisionAgent =
            ScriptedVisionAgent(photoScript = { request ->
                if (request.steps.isEmpty()) {
                    val arguments = buildJsonObject { put("reason", JsonPrimitive(reason.name)) }
                    val call = ToolCall("out-of-scope", InspectionToolbox.REPORT_PHOTO_OUT_OF_SCOPE, arguments)
                    AgentReply.Proposal(toolCalls = listOf(call))
                } else {
                    AgentReply.Proposal()
                }
            })
    }
}
