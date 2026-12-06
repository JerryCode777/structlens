package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanQuestionSubject
import kotlinx.serialization.json.JsonObject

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

    /** Explains one finding of the rule engine in plain words. No tools are offered in this turn. */
    suspend fun explainFinding(request: FindingExplanationRequest): AgentReply

    /**
     * Proposes the next step in looking at one sheet of the building's drawings. An agent that does
     * not read drawings answers with a failure, which is what this default does.
     */
    suspend fun readDrawing(request: DrawingReadingRequest): AgentReply =
        AgentReply.Failure(AgentFailure.REQUEST_REJECTED, "This agent does not read drawings.")

    /**
     * Proposes the next step in reading the plan the owner drew freehand. An agent that does not
     * read plans answers with a failure, which is what this default does.
     */
    suspend fun interpretPlan(request: PlanInterpretationRequest): AgentReply =
        AgentReply.Failure(AgentFailure.REQUEST_REJECTED, "This agent does not read plans.")

    /**
     * One step of a turn whose rules, data and tools all come from the caller: see [ToolTurnRequest].
     * An agent that does not offer such turns answers with a failure, which is what this default does.
     */
    suspend fun runToolTurn(request: ToolTurnRequest): AgentReply =
        AgentReply.Failure(AgentFailure.REQUEST_REJECTED, "This agent does not run tool turns.")
}

/**
 * Everything a model needs for one step of a turn that is not about an assessment: the caller's own
 * [instructions], its [data] as text, and the [tools] it validates itself. The agent only carries
 * them to the model and the proposal back; it adds the language the owner reads and nothing else.
 */
data class ToolTurnRequest(
    /** The system message of the turn. It replaces the rules of the screening: none of them is added. */
    val instructions: String,
    /** What the turn is about, already written as text for the model. Words only: no picture goes with it. */
    val data: String,
    val tools: List<ToolDefinition>,
    /** Earlier steps of this same turn. */
    val steps: List<AgentStep> = emptyList(),
    /** True when the model already answered once in words, calling no tool: it is told only a tool counts. */
    val remindToUseTools: Boolean = false,
    /** The most the model may write in its reply, in tokens. */
    val maxOutputTokens: Int = DEFAULT_OUTPUT_TOKENS,
) {
    companion object {
        const val DEFAULT_OUTPUT_TOKENS = 700
    }
}

/**
 * Everything a model needs for one step of reading the owner's freehand plan: the drawing as numbers
 * ([brief], see `PlanDrawing.briefForModel`) and, when it could be made, a picture of it.
 */
data class PlanInterpretationRequest(
    val brief: JsonObject,
    /** The drawing as an image, or null where one could not be made; the numbers are then all there is. */
    val picture: AgentPhoto?,
    val tools: List<ToolDefinition>,
    /** Earlier steps of this same turn. */
    val steps: List<AgentStep> = emptyList(),
    /** What was already asked about this drawing and what the owner answered. Empty on the first round. */
    val interview: PlanInterview = PlanInterview(),
    /** How many more questions may be asked now; 0 when the plan has to be proposed with what is known. */
    val questionsLeft: Int = 0,
    /**
     * True when the model was already asked once and answered in words, calling no tool: it is
     * asked again and told that only a tool call counts.
     */
    val remindToUseTools: Boolean = false,
    /**
     * What the owner's details already say about the facts a question can settle (see
     * `knownPlanSubjects`). The model is told them so that it does not ask them again.
     */
    val profileKnows: Map<PlanQuestionSubject, String> = emptyMap(),
    /** True when the owner declared a single storey, so asking about the other storeys does not apply. */
    val singleStorey: Boolean = false,
)

/** Everything a model needs for one step of looking at a sheet of drawings. [sheet] is the stored image. */
data class DrawingReadingRequest(
    val sheet: AgentPhoto,
    val tools: List<ToolDefinition>,
    /** Earlier steps of this same turn. */
    val steps: List<AgentStep> = emptyList(),
)

/**
 * A stored evidence photo, already stripped of metadata, ready to be shown to a model.
 * [orientation] is the EXIF orientation (1..8) these bytes would still need to be upright; 1 means
 * the model sees the photo upright. Places the model points at are converted with it.
 */
class AgentPhoto(
    val evidenceId: String,
    val subject: ElementType,
    val mimeType: String,
    val bytes: ByteArray,
    val orientation: Int = 1,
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

/**
 * What a model is shown to explain one finding. It carries the finding's recorded text only: the
 * priority is left out on purpose, so the model has nothing to restate, soften or change.
 */
data class FindingExplanationRequest(
    val title: String,
    val technicalBasis: String,
    val hypotheses: List<String>,
    val missingInformation: List<String>,
    val limitations: List<String>,
    val recommendedVerification: String,
    /** What the owner asked about it, or null for a general explanation. */
    val ownerQuestion: String?,
    /** Language to answer in, such as "Spanish"; null lets the model follow the owner's question. */
    val replyLanguage: String?,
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

    /** The contest demo access is closed, or its spending limit is spent. The user's own key still works. */
    DEMO_CLOSED,

    /** Too many requests from this device on the contest demo access. Waiting a minute helps. */
    DEMO_BUSY,
}
