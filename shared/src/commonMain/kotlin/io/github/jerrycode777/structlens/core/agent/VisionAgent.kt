package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.ElementType

/**
 * Port to an AI model. It is provider-agnostic: an implementation turns these typed requests into
 * one model call and returns what the model proposed. It never touches the assessment itself;
 * [InspectionAssistant] runs the proposals through an [AgentToolbox].
 */
interface VisionAgent {
    /** True for scripted implementations. Their output must be labelled as synthetic, never as AI analysis. */
    val isSynthetic: Boolean

    /** One model step of a photo turn. */
    suspend fun analysePhoto(request: PhotoAnalysisRequest): AgentReply

    /** One model step of an interview turn. */
    suspend fun continueInterview(request: InterviewRequest): AgentReply
}

/** A stored evidence photo, already stripped of metadata, ready to be shown to a model. */
class AgentPhoto(
    val evidenceId: String,
    val subject: ElementType,
    val mimeType: String,
    val bytes: ByteArray,
)

/** Everything a model needs for one step of a photo turn. */
data class PhotoAnalysisRequest(
    val photo: AgentPhoto,
    val tools: List<ToolDefinition>,
    /** Earlier steps of this same turn: what the model proposed and how each call was answered. */
    val steps: List<AgentStep> = emptyList(),
)

/** Everything a model needs for one step of an interview turn. */
data class InterviewRequest(
    val transcript: List<InterviewMessage>,
    val tools: List<ToolDefinition>,
    val steps: List<AgentStep> = emptyList(),
)

/** Who wrote a message of the interview. */
enum class Speaker { OWNER, ASSISTANT }

/** One message of the interview, as shown to a model. */
data class InterviewMessage(
    val speaker: Speaker,
    val text: String,
)

/** One round trip inside a turn. */
data class AgentStep(
    val proposal: AgentReply.Proposal,
    val outcomes: List<ToolOutcome>,
)

/** What an agent answered for one step: a proposal to validate, or a typed failure. */
sealed interface AgentReply {
    /** Tool calls to validate and, optionally, a message for the owner. No calls means the turn is over. */
    data class Proposal(
        val toolCalls: List<ToolCall> = emptyList(),
        val message: String? = null,
    ) : AgentReply

    /** The model could not be asked or its answer could not be used. Nothing was proposed. */
    data class Failure(
        val kind: AgentFailure,
        /** Technical detail for diagnostics. Must never contain the provider key. */
        val detail: String? = null,
    ) : AgentReply
}

/** Why an agent could not answer. The UI maps each value to a message for the owner. */
enum class AgentFailure {
    /** No provider key or model has been set up. */
    NOT_CONFIGURED,

    /** The owner has not agreed to send this photo, or their answers, to the provider. Nothing was sent. */
    CONSENT_REQUIRED,

    /** The photo file is missing or unreadable. */
    PHOTO_UNAVAILABLE,

    /** The provider did not accept the key. */
    UNAUTHORIZED,

    /** The provider account has no credit left. */
    PAYMENT_REQUIRED,

    /** The provider is limiting requests. Waiting helps. */
    RATE_LIMITED,

    /** The provider refused the request: unknown model, blocked content or invalid parameters. */
    REQUEST_REJECTED,

    /** The provider or the chosen model is down or timed out. Trying again later can help. */
    PROVIDER_UNAVAILABLE,

    /** The provider could not be reached. */
    NETWORK,

    /** The provider answered with something that is not a valid reply. */
    INVALID_RESPONSE,
}
