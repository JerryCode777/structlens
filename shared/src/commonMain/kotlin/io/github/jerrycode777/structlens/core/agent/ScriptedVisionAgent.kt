package io.github.jerrycode777.structlens.core.agent

/**
 * A [VisionAgent] that replays prepared replies instead of calling a model. Used by tests and by
 * the offline demo. Its proposals go through the same toolbox validation as a real model's.
 */
class ScriptedVisionAgent(
    private val photoScript: (PhotoAnalysisRequest) -> AgentReply = { AgentReply.Proposal() },
    private val interviewScript: (InterviewRequest) -> AgentReply = { AgentReply.Proposal() },
) : VisionAgent {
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

    companion object {
        /**
         * Replays [replies] in order, one per model step, for both kinds of request. When the list
         * runs out the agent stops calling tools, which ends the turn.
         */
        fun replaying(vararg replies: AgentReply): ScriptedVisionAgent {
            val remaining = ArrayDeque(replies.toList())
            val next = { remaining.removeFirstOrNull() ?: AgentReply.Proposal() }
            return ScriptedVisionAgent(photoScript = { next() }, interviewScript = { next() })
        }
    }
}
