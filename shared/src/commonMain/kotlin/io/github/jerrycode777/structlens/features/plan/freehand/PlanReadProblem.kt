package io.github.jerrycode777.structlens.features.plan.freehand

import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.agent.AgentTurn
import io.github.jerrycode777.structlens.core.agent.PlanQuestionLimits
import io.github.jerrycode777.structlens.core.agent.ToolOutcome
import io.github.jerrycode777.structlens.core.agent.TurnEnd
import io.github.jerrycode777.structlens.core.agent.roundsAsked
import io.github.jerrycode777.structlens.core.domain.PlanInterview

/**
 * Why a reading of the drawing came to nothing, as the owner needs to hear it: each one has a plain
 * sentence on the board that says what happened and what to do. It is worked out from how the turn
 * ended and what happened to the model's calls, never from anything the model wrote.
 */
enum class PlanReadProblem(
    /** True when the way out is in the settings: the key or the model. */
    val pointsToSettings: Boolean = false,
) {
    /** No key is set up. */
    NOT_SET_UP(pointsToSettings = true),

    /** The owner has not agreed to send the drawing. Nothing was sent. */
    AGREEMENT_NEEDED,

    /** The drawing could not be prepared for sending. */
    DRAWING_UNAVAILABLE,

    /** The provider did not accept the key. */
    KEY_REFUSED(pointsToSettings = true),

    /** The provider account has no credit. */
    NO_CREDIT,

    /** The provider is limiting requests. */
    TOO_MANY_REQUESTS,

    /** The chosen model does not take pictures. */
    MODEL_CANNOT_SEE_IMAGES(pointsToSettings = true),

    /** The chosen model cannot call tools, which is the only way it can answer here. */
    MODEL_CANNOT_USE_TOOLS(pointsToSettings = true),

    /** The provider refused the request for another reason, often an unknown model id. */
    REQUEST_REFUSED(pointsToSettings = true),

    /** The provider or the model is down. */
    NOT_RESPONDING,

    /** The answer took too long. */
    TIMED_OUT,

    /** The provider could not be reached. */
    NO_CONNECTION,

    /** The model wrote words and called no tool, twice. */
    ANSWERED_IN_WORDS(pointsToSettings = true),

    /** The model answered through a tool, but what it sent did not pass the app's checks, and it stopped. */
    ANSWER_NOT_USABLE,

    /** The model kept sending answers that did not pass until the turn was cut off. */
    GAVE_UP_AFTER_RETRIES,

    /** The model's answer ran into the limit on how long an answer may be, in the middle of it. */
    ANSWER_CUT_OFF,

    /** The provider sent something that is not a reply at all. */
    UNUSABLE_REPLY,

    /** The contest demo access is closed; the owner's own key is the way on. */
    DEMO_CLOSED(pointsToSettings = true),

    /** Too many requests from this device on the contest demo access. */
    DEMO_BUSY,
}

/** The problem behind a reading that ended with [end] after the model's calls had the given [outcomes]. */
fun planReadProblemOf(
    end: TurnEnd,
    outcomes: List<ToolOutcome> = emptyList(),
): PlanReadProblem =
    when (end) {
        is TurnEnd.Failed -> {
            problemOf(end.kind, end.detail.orEmpty().lowercase())
        }

        TurnEnd.StepLimitReached -> {
            PlanReadProblem.GAVE_UP_AFTER_RETRIES
        }

        TurnEnd.Completed -> {
            when {
                outcomes.isEmpty() -> PlanReadProblem.ANSWERED_IN_WORDS
                outcomes.any { it is ToolOutcome.Rejected } -> PlanReadProblem.ANSWER_NOT_USABLE
                else -> PlanReadProblem.UNUSABLE_REPLY
            }
        }
    }

/**
 * A provider says why it refused a request in its own words. Two refusals matter enough to be told
 * apart, because the owner can fix them by choosing another model: a model that takes no pictures,
 * and a model that cannot call tools. They are recognised by the words a provider uses for them; a
 * refusal worded another way is reported as a refusal, with the provider's words in the details.
 */
private fun problemOf(
    kind: AgentFailure,
    detail: String,
): PlanReadProblem =
    when (kind) {
        AgentFailure.NOT_CONFIGURED -> {
            PlanReadProblem.NOT_SET_UP
        }

        AgentFailure.CONSENT_REQUIRED -> {
            PlanReadProblem.AGREEMENT_NEEDED
        }

        AgentFailure.PHOTO_UNAVAILABLE -> {
            PlanReadProblem.DRAWING_UNAVAILABLE
        }

        AgentFailure.UNAUTHORIZED -> {
            PlanReadProblem.KEY_REFUSED
        }

        AgentFailure.PAYMENT_REQUIRED -> {
            PlanReadProblem.NO_CREDIT
        }

        AgentFailure.RATE_LIMITED -> {
            PlanReadProblem.TOO_MANY_REQUESTS
        }

        AgentFailure.REQUEST_REJECTED -> {
            when {
                NO_TOOLS.any { it in detail } -> PlanReadProblem.MODEL_CANNOT_USE_TOOLS
                NO_IMAGES.any { it in detail } -> PlanReadProblem.MODEL_CANNOT_SEE_IMAGES
                else -> PlanReadProblem.REQUEST_REFUSED
            }
        }

        AgentFailure.PROVIDER_UNAVAILABLE -> {
            if (TIMEOUT.any { it in detail }) PlanReadProblem.TIMED_OUT else PlanReadProblem.NOT_RESPONDING
        }

        AgentFailure.NETWORK -> {
            if (TIMEOUT.any { it in detail }) PlanReadProblem.TIMED_OUT else PlanReadProblem.NO_CONNECTION
        }

        AgentFailure.INVALID_RESPONSE -> {
            if (CUT_OFF.any { it in detail }) PlanReadProblem.ANSWER_CUT_OFF else PlanReadProblem.UNUSABLE_REPLY
        }

        AgentFailure.DEMO_CLOSED -> {
            PlanReadProblem.DEMO_CLOSED
        }

        AgentFailure.DEMO_BUSY -> {
            PlanReadProblem.DEMO_BUSY
        }
    }

private val NO_TOOLS =
    listOf("tool use", "tool_use", "tool calling", "tool call", "function calling", "support tools", "tools are not")
private val NO_IMAGES = listOf("image input", "image_url", "images are not", "support image", "vision", "multimodal")
private val TIMEOUT = listOf("timeout", "timed out")
private val CUT_OFF = listOf("cut off", "(length)")

/**
 * A short technical record of a reading that came to nothing, for the owner to copy and pass on:
 * the model's id, the round, how the turn ended, what the provider said and what happened to each
 * of the model's calls. It never holds the key, the picture, the drawing or the owner's answers.
 */
internal fun planReadDetails(
    problem: PlanReadProblem,
    turn: AgentTurn,
    model: String?,
    interview: PlanInterview?,
    pictureSent: Boolean,
): String =
    buildString {
        appendLine("StructLens plan reading: details")
        appendLine("problem: ${problem.name}")
        appendLine("model: ${model ?: if (turn.isSynthetic) "scripted (no provider)" else "unknown"}")
        val asked = interview?.exchanges.orEmpty()
        val round = (interview?.roundsAsked ?: 0) + 1
        appendLine(
            "round: $round of ${PlanQuestionLimits.MAX_ROUNDS + 1}; " +
                "questions asked: ${asked.size}; answered: ${asked.count { it.answer != null }}",
        )
        appendLine("picture sent: ${if (pictureSent) "yes" else "no"}")
        when (val end = turn.end) {
            is TurnEnd.Failed -> {
                appendLine("turn ended: failed, ${end.kind.name}")
                end.detail?.takeIf { it.isNotBlank() }?.let {
                    appendLine(
                        "provider said: ${it.oneLine(MAX_PROVIDER_WORDS)}",
                    )
                }
            }

            TurnEnd.StepLimitReached -> {
                appendLine("turn ended: cut off after too many steps")
            }

            TurnEnd.Completed -> {
                appendLine("turn ended: the model stopped")
            }
        }
        appendLine("tool calls: ${turn.outcomes.size}")
        turn.outcomes.take(MAX_CALLS_LISTED).forEachIndexed { index, outcome ->
            val line =
                when (outcome) {
                    is ToolOutcome.Accepted -> "accepted"

                    is ToolOutcome.Rejected -> "refused, ${outcome.reason.name}: ${outcome.detail.oneLine(
                        MAX_REFUSAL_WORDS,
                    )}"
                }
            appendLine(" ${index + 1}. ${outcome.toolName.oneLine(MAX_TOOL_NAME)}: $line")
        }
        append("Not in this record: the key, the picture, the drawing and your answers.")
    }

private fun String.oneLine(limit: Int): String = replace(Regex("\\s+"), " ").trim().take(limit)

private const val MAX_PROVIDER_WORDS = 300
private const val MAX_REFUSAL_WORDS = 240
private const val MAX_TOOL_NAME = 40
private const val MAX_CALLS_LISTED = 12
