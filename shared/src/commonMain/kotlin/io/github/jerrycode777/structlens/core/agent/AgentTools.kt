package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.ProfileField
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** A tool the model may call, described in a provider-neutral way. [parameters] is a JSON Schema object. */
data class ToolDefinition(
    val name: String,
    val description: String,
    val parameters: JsonObject,
)

/** What the model asked for, exactly as received. Nothing in it is trusted until a toolbox validates it. */
@Serializable
data class ToolCall(
    val id: String,
    val name: String,
    val arguments: JsonObject = JsonObject(emptyMap()),
)

@Serializable
enum class ToolRejection {
    UNKNOWN_TOOL,
    UNKNOWN_ARGUMENT,
    MISSING_ARGUMENT,
    INVALID_VALUE,
    OUT_OF_RANGE,
    UNKNOWN_EVIDENCE,
    DUPLICATE,
    NOT_ALLOWED_IN_THIS_TURN,
    VERDICT_NOT_ALLOWED,
    SUSPENDED_FOR_SAFETY,
    LIMIT_REACHED,
}

/** The answer to one [ToolCall]. Serializable so a turn can be recorded in the interview log. */
@Serializable
sealed interface ToolOutcome {
    val callId: String
    val toolName: String

    @Serializable
    @SerialName("accepted")
    data class Accepted(
        override val callId: String,
        override val toolName: String,
        val result: JsonObject = JsonObject(emptyMap()),
    ) : ToolOutcome

    @Serializable
    @SerialName("rejected")
    data class Rejected(
        override val callId: String,
        override val toolName: String,
        val reason: ToolRejection,
        val detail: String,
    ) : ToolOutcome
}

/** What a turn is about. Tools use it to decide what the model is allowed to change. */
sealed interface TurnScope {
    /** The model is looking at one photo and may only describe that photo. */
    data class PhotoAnalysis(
        val evidenceId: String,
    ) : TurnScope

    /** The model is talking with the owner. Profile answers are accepted only after the owner spoke. */
    data class Interview(
        val hasOwnerAnswer: Boolean,
    ) : TurnScope
}

/** The model wants one more photo. The owner decides whether to take it; nothing is stored. */
@Serializable
data class AdditionalPhotoRequest(
    val subject: ElementType,
    val reason: String,
)

/** Result of running one tool call: the (possibly unchanged) assessment and what to tell the model. */
data class ToolExecution(
    val assessment: BuildingAssessment,
    val outcome: ToolOutcome,
    val photoRequest: AdditionalPhotoRequest? = null,
    /** Set when the call changed a profile answer, so the interview log can say which one. */
    val changedProfileField: ProfileField? = null,
    /** Set when the call added an observation. */
    val addedObservationId: String? = null,
)

/** The only way a model can act on an assessment. Implementations validate every call. */
interface AgentToolbox {
    val definitions: List<ToolDefinition>

    fun execute(
        call: ToolCall,
        assessment: BuildingAssessment,
        scope: TurnScope,
    ): ToolExecution
}
