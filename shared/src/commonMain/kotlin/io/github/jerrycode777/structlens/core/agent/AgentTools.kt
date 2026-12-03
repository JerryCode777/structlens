package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.PlanProposal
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

/** Why a tool call was refused. A refused call never changes the assessment. */
@Serializable
enum class ToolRejection {
    /** The tool name is not part of the tool set. */
    UNKNOWN_TOOL,

    /** The call carries a field the tool does not declare. */
    UNKNOWN_ARGUMENT,

    /** A required field is absent or blank. */
    MISSING_ARGUMENT,

    /** A value has the wrong type or is not one of the allowed values. */
    INVALID_VALUE,

    /** A number is outside its accepted range, or a text is too long. */
    OUT_OF_RANGE,

    /** The call refers to a photo that is not in the assessment. */
    UNKNOWN_EVIDENCE,

    /** The same observation is already registered. */
    DUPLICATE,

    /** The tool exists but may not be used in this kind of turn; see [TurnScope]. */
    NOT_ALLOWED_IN_THIS_TURN,

    /** The call tried to set a priority or to state a conclusion about the building's safety. */
    VERDICT_NOT_ALLOWED,

    /** A sign of possible immediate danger was reported, so no more photos may be requested. */
    SUSPENDED_FOR_SAFETY,

    /** Too many calls in one turn, or too many observations on the same evidence. */
    LIMIT_REACHED,
}

/** The answer to one [ToolCall]. Serializable so a turn can be recorded in the interview log. */
@Serializable
sealed interface ToolOutcome {
    val callId: String
    val toolName: String

    /** The call passed validation and was applied; [result] is what the model is told. */
    @Serializable
    @SerialName("accepted")
    data class Accepted(
        override val callId: String,
        override val toolName: String,
        val result: JsonObject = JsonObject(emptyMap()),
    ) : ToolOutcome

    /** The call was refused for [reason]; [detail] explains it to the model. */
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
    /**
     * The model is looking at one photo and may only describe that photo. [frameOrientation] is the
     * EXIF orientation (1..8) the image it was sent would still need to be upright; places it points
     * at are moved into the upright frame with it before they are stored.
     */
    data class PhotoAnalysis(
        val evidenceId: String,
        val frameOrientation: Int = 1,
    ) : TurnScope

    /**
     * The model is looking at one sheet of the building's drawings. It may only say what kind of
     * sheet it is, whether it can be read and which listed things it shows; every other tool is refused.
     */
    data class DrawingReading(
        val sheetId: String,
    ) : TurnScope

    /**
     * The model is looking at the plan the owner drew freehand. It may only propose what the drawing
     * shows, through one tool; nothing is stored by the turn, and the owner confirms or rejects it.
     */
    data object PlanInterpretation : TurnScope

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
    /** Set when the call proposed a plan. A proposal is handed back, never stored by the call. */
    val planProposal: PlanProposal? = null,
)

/** The only way a model can act on an assessment. Implementations validate every call. */
interface AgentToolbox {
    /** The tools a model is told about in an interview turn, and the ones a photo turn shares with it. */
    val definitions: List<ToolDefinition>

    /** The tools a model is told about while it analyses a photo: [definitions] unless a toolbox adds to them. */
    val photoDefinitions: List<ToolDefinition> get() = definitions

    /** The tools a model is told about while it looks at a sheet of drawings. None unless a toolbox offers them. */
    val drawingDefinitions: List<ToolDefinition> get() = emptyList()

    /** The tools a model is told about while it reads the owner's freehand plan. None unless a toolbox offers them. */
    val planDefinitions: List<ToolDefinition> get() = emptyList()

    /** Validates [call] and, if it is acceptable in [scope], applies it to [assessment]. Never throws. */
    fun execute(
        call: ToolCall,
        assessment: BuildingAssessment,
        scope: TurnScope,
    ): ToolExecution
}
