package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.DrawingContent
import io.github.jerrycode777.structlens.core.domain.DrawingKind
import io.github.jerrycode777.structlens.core.domain.PhotoScopeIssue
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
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
    private val drawingScript: (DrawingReadingRequest) -> AgentReply = { AgentReply.Proposal() },
    private val planScript: (PlanInterpretationRequest) -> AgentReply = { AgentReply.Proposal() },
) : VisionAgent {
    private val planLog = mutableListOf<PlanInterpretationRequest>()

    /** Every plan request received so far. */
    val planRequests: List<PlanInterpretationRequest> get() = planLog

    private val drawingLog = mutableListOf<DrawingReadingRequest>()

    /** Every drawing request received so far. */
    val drawingRequests: List<DrawingReadingRequest> get() = drawingLog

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

    override suspend fun interpretPlan(request: PlanInterpretationRequest): AgentReply {
        planLog += request
        return planScript(request)
    }

    override suspend fun readDrawing(request: DrawingReadingRequest): AgentReply {
        drawingLog += request
        return drawingScript(request)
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
            return ScriptedVisionAgent({ next() }, { next() }, { next() }, { next() }, { next() })
        }

        /** Behaves like a model that reads every freehand plan as [proposal]. */
        fun proposingPlan(proposal: PlanProposal): ScriptedVisionAgent =
            ScriptedVisionAgent(planScript = { request ->
                if (request.steps.isEmpty()) {
                    val call =
                        ToolCall("propose-plan", InspectionToolbox.PROPOSE_PLAN_FROM_DRAWING, planArguments(proposal))
                    AgentReply.Proposal(toolCalls = listOf(call))
                } else {
                    AgentReply.Proposal()
                }
            })

        /** [proposal] as the arguments of the plan tool, the way a model would send it. */
        fun planArguments(proposal: PlanProposal): JsonObject {
            fun point(point: PlanPoint) =
                buildJsonObject {
                    put("x", JsonPrimitive(point.x))
                    put("y", JsonPrimitive(point.y))
                }
            return buildJsonObject {
                put("unreadable", JsonPrimitive(proposal.unreadable))
                put("outline", JsonArray(proposal.outline.map(::point)))
                put(
                    "walls",
                    JsonArray(
                        proposal.walls.map { wall ->
                            buildJsonObject {
                                put("a", point(wall.a))
                                put("b", point(wall.b))
                                put("kind", JsonPrimitive(wall.kind.name))
                            }
                        },
                    ),
                )
                put(
                    "openings",
                    JsonArray(
                        proposal.openings.map { opening ->
                            buildJsonObject {
                                put("wall_index", JsonPrimitive(opening.wallIndex))
                                put("from", JsonPrimitive(opening.from))
                                put("to", JsonPrimitive(opening.to))
                                put("kind", JsonPrimitive(opening.kind.name))
                            }
                        },
                    ),
                )
                put("columns", JsonArray(proposal.columns.map(::point)))
                proposal.storey?.let { put("storey", JsonPrimitive(it)) }
            }
        }

        /**
         * Behaves like a model shown a sheet of drawings: it describes every sheet as [kind],
         * readable or not as [legible] says, showing [shows].
         */
        fun describingDrawings(
            kind: DrawingKind,
            legible: Boolean = true,
            shows: Set<DrawingContent> = emptySet(),
        ): ScriptedVisionAgent =
            ScriptedVisionAgent(drawingScript = { request ->
                if (request.steps.isEmpty()) {
                    val arguments =
                        buildJsonObject {
                            put("sheet_id", JsonPrimitive(request.sheet.evidenceId))
                            put("apparent_kind", JsonPrimitive(kind.name))
                            put("legible", JsonPrimitive(legible))
                            put("shows", JsonArray(shows.map { JsonPrimitive(it.name) }))
                        }
                    val call = ToolCall("describe-sheet", InspectionToolbox.DESCRIBE_DRAWING_SHEET, arguments)
                    AgentReply.Proposal(toolCalls = listOf(call))
                } else {
                    AgentReply.Proposal()
                }
            })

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
