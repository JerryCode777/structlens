package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.assessment.inspectionPlanFor
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.DrawingContent
import io.github.jerrycode777.structlens.core.domain.DrawingKind
import io.github.jerrycode777.structlens.core.domain.DrawingReading
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.ObservationLocation
import io.github.jerrycode777.structlens.core.domain.PhotoScopeIssue
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import io.github.jerrycode777.structlens.core.evidence.toUpright
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * The real tool set. Each call is checked against the domain before anything changes:
 *
 * - arguments must match the declared schema exactly; an extra field such as a priority is refused;
 * - enum values, numeric ranges and evidence ids must be valid;
 * - a photo turn may only describe the photo being analysed, and never touches the profile;
 * - profile answers are accepted only in an interview turn that carries an owner answer;
 * - free text that reads as a safety verdict is refused;
 * - a photo reported as not showing a home is closed: nothing can be recorded from it.
 *
 * There is intentionally no tool that writes findings or priorities, and none that removes
 * observations: those belong to the rule engine and to the owner.
 */
@OptIn(ExperimentalUuidApi::class)
class InspectionToolbox(
    private val newId: () -> String = { Uuid.random().toString() },
) : AgentToolbox {
    override val definitions: List<ToolDefinition> = ToolSchemas.ALL

    override val photoDefinitions: List<ToolDefinition> = ToolSchemas.ALL + ToolSchemas.PHOTO_ONLY

    override val drawingDefinitions: List<ToolDefinition> = ToolSchemas.DRAWINGS

    override val planDefinitions: List<ToolDefinition> = ToolSchemas.PLAN

    override fun execute(
        call: ToolCall,
        assessment: BuildingAssessment,
        scope: TurnScope,
    ): ToolExecution =
        try {
            val schema =
                EVERY_TOOL.firstOrNull { it.name == call.name }
                    ?: reject(ToolRejection.UNKNOWN_TOOL, "No tool named '${call.name.take(MAX_ECHO)}'.")
            // A sheet of drawings is a document: while looking at one nothing about the building is
            // recorded, and the tool that describes a sheet is of no use anywhere else.
            // The owner's freehand plan is read in a turn of its own too: the model may ask the owner
            // about the drawing or propose what it shows, and nothing else.
            val only =
                when (scope) {
                    is TurnScope.DrawingReading -> setOf(DESCRIBE_DRAWING_SHEET)
                    TurnScope.PlanInterpretation -> PLAN_TOOLS
                    else -> null
                }
            val special = call.name == DESCRIBE_DRAWING_SHEET || call.name in PLAN_TOOLS
            if (if (only != null) call.name !in only else special) {
                reject(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, "This tool is not available in this kind of turn.")
            }
            checkArgumentNames(call, schema)
            val arguments = Arguments(call.arguments)
            when (call.name) {
                DESCRIBE_DRAWING_SHEET -> {
                    describeDrawingSheet(call, arguments, assessment, scope)
                }

                // The proposal goes back to whoever asked. The assessment is not touched: only the
                // owner's confirmation makes a plan.
                PROPOSE_PLAN_FROM_DRAWING -> {
                    if (assessment.planInterview?.isComplete == false) {
                        reject(
                            ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
                            "Questions are waiting for the owner. Propose the plan after the answers.",
                        )
                    }
                    ToolExecution(assessment, accepted(call), planProposal = planProposalFrom(call.arguments))
                }

                ASK_ABOUT_PLAN -> {
                    askAboutPlan(call, assessment)
                }

                REGISTER_OBSERVATION -> {
                    registerObservation(call, arguments, assessment, scope)
                }

                SET_EVIDENCE_QUALITY -> {
                    setEvidenceQuality(call, arguments, assessment, scope)
                }

                UPDATE_PROFILE_ANSWER -> {
                    updateProfileAnswer(call, arguments, assessment, scope)
                }

                REQUEST_ADDITIONAL_PHOTO -> {
                    requestAdditionalPhoto(call, arguments, assessment)
                }

                REPORT_PHOTO_OUT_OF_SCOPE -> {
                    reportPhotoOutOfScope(call, arguments, assessment, scope)
                }

                DESCRIBE_BUILDING_APPEARANCE -> {
                    describeBuildingAppearance(call, assessment, scope)
                }

                else -> {
                    ToolExecution(assessment, accepted(call, inspectionStatus(assessment)))
                }
            }
        } catch (rejection: Rejection) {
            ToolExecution(
                assessment,
                ToolOutcome.Rejected(call.id, call.name.take(MAX_ECHO), rejection.reason, rejection.detail),
            )
        }

    /**
     * Puts a round of questions to the owner. The questions wait in the assessment's plan interview;
     * nothing about the building is recorded, and the only thing that can follow is the owner's answers.
     */
    private fun askAboutPlan(
        call: ToolCall,
        assessment: BuildingAssessment,
    ): ToolExecution {
        val interview = assessment.planInterview ?: PlanInterview()
        // A model may send its questions one call at a time: those add to the round being put together.
        val adding = interview.openRound.isNotEmpty()
        if (!interview.isComplete && !adding) {
            reject(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, "Questions are already waiting for the owner. Stop here.")
        }
        if (!adding && !interview.canAskMore) {
            reject(ToolRejection.LIMIT_REACHED, "No more questions may be asked. Propose the plan with what you have.")
        }
        val asked =
            interview.asking(
                call.arguments,
                assessment.profile.knownPlanSubjects(),
                singleStorey = !assessment.profile.hasOtherStoreysToAskAbout,
            )
        val result =
            buildJsonObject {
                put("questions_waiting", asked.pending.size)
                put("next", "Stop now. The owner answers, and you are asked again with the answers.")
            }
        return ToolExecution(assessment.copy(planInterview = asked), accepted(call, result))
    }

    private fun registerObservation(
        call: ToolCall,
        arguments: Arguments,
        assessment: BuildingAssessment,
        scope: TurnScope,
    ): ToolExecution {
        val indicator = arguments.enum<StructuralIndicator>("indicator")
        val element = arguments.enum<ElementType>("element")
        val confidence = arguments.enum<EvidenceConfidence>("confidence")
        val description = arguments.text("description", MAX_DESCRIPTION)
        val requestedEvidence = arguments.stringList("evidence_ids")
        val pointedAt = arguments.obj("location")?.let(::photoRegion)
        val evidenceIds: List<String>
        val source: InformationSource
        val locations: List<ObservationLocation>
        when (scope) {
            is TurnScope.PhotoAnalysis -> {
                if (requestedEvidence != null && requestedEvidence != listOf(scope.evidenceId)) {
                    reject(
                        ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
                        "Only the photo being analysed can support this observation.",
                    )
                }
                evidenceIds = listOf(scope.evidenceId)
                source = InformationSource.AI_VISUAL_ANALYSIS
                // The model points on the image it was sent; places are kept in the upright frame.
                locations =
                    listOfNotNull(pointedAt).map {
                        ObservationLocation(scope.evidenceId, it.toUpright(scope.frameOrientation))
                    }
            }

            is TurnScope.DrawingReading, TurnScope.PlanInterpretation -> {
                reject(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, "Nothing is observed on a drawing.")
            }

            is TurnScope.Interview -> {
                if (!scope.hasOwnerAnswer) {
                    reject(
                        ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
                        "An observation needs an owner answer or a photo to rest on.",
                    )
                }
                if (pointedAt != null) {
                    reject(
                        ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
                        "A location can be given only while looking at the photo.",
                    )
                }
                evidenceIds = requestedEvidence.orEmpty().distinct()
                source = InformationSource.AI_INFERENCE
                locations = emptyList()
            }
        }
        evidenceIds.forEach { requireInScope(requireEvidence(assessment, it)) }
        // The same sign on the same photos is one claim. Without a photo only the wording tells two
        // reports apart: the owner may describe the same kind of crack in two different walls.
        val sameClaim =
            assessment.observations.firstOrNull {
                it.indicator == indicator &&
                    it.element == element &&
                    it.evidenceIds.toSet() == evidenceIds.toSet() &&
                    (evidenceIds.isNotEmpty() || it.description.sameWordingAs(description))
            }
        if (sameClaim != null) {
            // Looking at a photo again may add or move the place of a sign already recorded from it.
            // Nothing else about the observation changes, and it is still one observation.
            if (locations.isEmpty() || sameClaim.locations.containsAll(locations)) {
                reject(ToolRejection.DUPLICATE, "This observation is already registered.")
            }
            val located =
                sameClaim.copy(
                    locations =
                        sameClaim.locations.filter {
                            it.evidenceId != locations.first().evidenceId
                        } + locations,
                )
            return ToolExecution(
                assessment.copy(
                    observations =
                        assessment.observations.map {
                            if (it.id ==
                                located.id
                            ) {
                                located
                            } else {
                                it
                            }
                        },
                ),
                accepted(
                    call,
                    buildJsonObject {
                        put("observation_id", located.id)
                        put("note", "Already registered; its location in this photo was updated.")
                    },
                ),
            )
        }
        val onSameEvidence = assessment.observations.count { it.evidenceIds == evidenceIds && it.source == source }
        if (evidenceIds.isNotEmpty() && onSameEvidence >= MAX_OBSERVATIONS_PER_SOURCE) {
            reject(ToolRejection.LIMIT_REACHED, "Too many observations rest on the same evidence.")
        }
        // Every observation can become a finding, so reports without a photo are bounded too.
        if (evidenceIds.isEmpty() && onSameEvidence >= MAX_REPORTED_OBSERVATIONS) {
            reject(ToolRejection.LIMIT_REACHED, "Too many observations without a photo. Ask for photos instead.")
        }
        val observation =
            StructuralObservation(newId(), indicator, element, description, source, confidence, evidenceIds, locations)
        return ToolExecution(
            assessment.copy(observations = assessment.observations + observation),
            accepted(call, buildJsonObject { put("observation_id", observation.id) }),
            addedObservationId = observation.id,
        )
    }

    private fun setEvidenceQuality(
        call: ToolCall,
        arguments: Arguments,
        assessment: BuildingAssessment,
        scope: TurnScope,
    ): ToolExecution {
        val evidenceId = arguments.string("evidence_id")
        val quality = arguments.enum<EvidenceQuality>("quality")
        if (quality ==
            EvidenceQuality.NOT_REVIEWED
        ) {
            reject(ToolRejection.INVALID_VALUE, "A reviewed photo cannot go back to NOT_REVIEWED.")
        }
        val photo = requireEvidence(assessment, evidenceId)
        if ((scope as? TurnScope.PhotoAnalysis)?.evidenceId != evidenceId) {
            reject(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, "Quality can only be set for the photo being analysed.")
        }
        requireInScope(photo)
        val evidence = assessment.evidence.map { if (it.id == evidenceId) it.copy(quality = quality) else it }
        return ToolExecution(assessment.copy(evidence = evidence), accepted(call))
    }

    /**
     * Records how the building looks in the photo being analysed, so the 3D sketch can resemble it.
     * It is cosmetic: no observation is made, nothing a rule reads is touched, and a slot the owner
     * picked stays the owner's.
     */
    private fun describeBuildingAppearance(
        call: ToolCall,
        assessment: BuildingAssessment,
        scope: TurnScope,
    ): ToolExecution {
        val evidenceId =
            (scope as? TurnScope.PhotoAnalysis)?.evidenceId
                ?: reject(
                    ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
                    "The look of the building is taken only from the photo being analysed.",
                )
        val photo = requireEvidence(assessment, evidenceId)
        requireInScope(photo)
        val change = appearanceFrom(call.arguments, assessment.appearance, evidenceId)
        val appearance = change.appearance.normalized(assessment.evidence.map { it.id }.toSet())
        val result =
            buildJsonObject {
                put("stored", JsonArray(change.stored.map(::JsonPrimitive)))
                put("kept_owner_choice", JsonArray(change.keptOwnerChoice.map(::JsonPrimitive)))
            }
        return ToolExecution(assessment.copy(appearance = appearance.takeUnless { it.isEmpty }), accepted(call, result))
    }

    /**
     * Closes the photo being analysed: it does not show a home, so it is not described. The photo
     * becomes insufficient, which keeps it out of the photo coverage, and carries the reason.
     * Refused once observations rest on the photo: a photo is either described or out of scope.
     */
    private fun reportPhotoOutOfScope(
        call: ToolCall,
        arguments: Arguments,
        assessment: BuildingAssessment,
        scope: TurnScope,
    ): ToolExecution {
        val reason = arguments.enum<PhotoScopeIssue>("reason")
        val evidenceId =
            (scope as? TurnScope.PhotoAnalysis)?.evidenceId
                ?: reject(
                    ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
                    "Only the photo being analysed can be reported as out of scope.",
                )
        val photo = requireEvidence(assessment, evidenceId)
        if (photo.scopeIssue != null) reject(ToolRejection.DUPLICATE, "This photo is already reported as out of scope.")
        if (assessment.observations.any { evidenceId in it.evidenceIds }) {
            reject(
                ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
                "Observations already rest on this photo, so it cannot be reported as out of scope.",
            )
        }
        val closed = photo.copy(quality = EvidenceQuality.INSUFFICIENT, scopeIssue = reason)
        val evidence = assessment.evidence.map { if (it.id == evidenceId) closed else it }
        // Nothing taken from a photo that is not of a home stays, not even a colour.
        val appearance = assessment.appearance?.withoutEvidence(evidenceId)?.takeUnless { it.isEmpty }
        return ToolExecution(assessment.copy(evidence = evidence, appearance = appearance), accepted(call))
    }

    private fun updateProfileAnswer(
        call: ToolCall,
        arguments: Arguments,
        assessment: BuildingAssessment,
        scope: TurnScope,
    ): ToolExecution {
        val field = arguments.enum<ProfileField>("field")
        val value = arguments.scalar("value")
        if (scope != TurnScope.Interview(hasOwnerAnswer = true)) {
            reject(
                ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
                "Profile answers come only from the owner, during the interview.",
            )
        }
        val profile = assessment.profile.withAnswer(field, value)
        return ToolExecution(assessment.copy(profile = profile), accepted(call), changedProfileField = field)
    }

    private fun requestAdditionalPhoto(
        call: ToolCall,
        arguments: Arguments,
        assessment: BuildingAssessment,
    ): ToolExecution {
        val subject = arguments.enum<ElementType>("subject")
        val reason = arguments.text("reason", MAX_REASON)
        if (inspectionPlanFor(assessment).isSuspendedForSafety) {
            reject(
                ToolRejection.SUSPENDED_FOR_SAFETY,
                "A sign of possible immediate danger was reported. Do not ask the owner for more photos.",
            )
        }
        return ToolExecution(assessment, accepted(call), AdditionalPhotoRequest(subject, reason))
    }

    /**
     * Records what a sheet of drawings appears to be. Everything it can store is a value from a
     * closed list: there is no field for a number, a name or a remark read off the sheet, and none
     * for an opinion on the design.
     */
    private fun describeDrawingSheet(
        call: ToolCall,
        arguments: Arguments,
        assessment: BuildingAssessment,
        scope: TurnScope,
    ): ToolExecution {
        val sheetId = arguments.string("sheet_id")
        val kind = arguments.enum<DrawingKind>("apparent_kind")
        val legible = arguments.boolean("legible")
        val shows =
            (arguments.stringList("shows") ?: reject(ToolRejection.MISSING_ARGUMENT, "Missing argument 'shows'."))
                .mapTo(mutableSetOf()) { enumValue<DrawingContent>("shows", it) }
        if (assessment.drawings.none { it.id == sheetId }) {
            reject(
                ToolRejection.UNKNOWN_EVIDENCE,
                "No sheet with that id.",
            )
        }
        if ((scope as? TurnScope.DrawingReading)?.sheetId != sheetId) {
            reject(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, "Only the sheet being looked at can be described.")
        }
        if (!legible && shows.isNotEmpty()) {
            reject(ToolRejection.INVALID_VALUE, "A sheet that cannot be read is not said to show anything.")
        }
        val reading = DrawingReading(kind, legible, shows)
        val drawings = assessment.drawings.map { if (it.id == sheetId) it.copy(reading = reading) else it }
        return ToolExecution(assessment.copy(drawings = drawings), accepted(call))
    }

    private fun checkArgumentNames(
        call: ToolCall,
        schema: ToolDefinition,
    ) {
        val known = (schema.parameters["properties"] as JsonObject).keys
        val unknown = call.arguments.keys.firstOrNull { it !in known } ?: return
        if (VERDICT_FIELD_NAMES.any { it in unknown.lowercase() }) {
            reject(
                ToolRejection.VERDICT_NOT_ALLOWED,
                "Priorities and safety conclusions come only from the rule engine.",
            )
        }
        reject(ToolRejection.UNKNOWN_ARGUMENT, "Unknown argument '${unknown.take(MAX_ECHO)}'.")
    }

    private fun String.sameWordingAs(other: String): Boolean =
        lowercase().filter { it.isLetterOrDigit() } == other.lowercase().filter { it.isLetterOrDigit() }

    private fun requireEvidence(
        assessment: BuildingAssessment,
        evidenceId: String,
    ): Evidence =
        assessment.evidence.firstOrNull { it.id == evidenceId }
            ?: reject(ToolRejection.UNKNOWN_EVIDENCE, "No photo with that id.")

    private fun requireInScope(photo: Evidence) {
        if (photo.scopeIssue != null) {
            reject(
                ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
                "This photo was reported as not showing a home. Nothing can be recorded from it.",
            )
        }
    }

    private fun accepted(
        call: ToolCall,
        result: JsonObject = JsonObject(emptyMap()),
    ) = ToolOutcome.Accepted(call.id, call.name, result)

    companion object {
        const val REGISTER_OBSERVATION = "register_observation"
        const val SET_EVIDENCE_QUALITY = "set_evidence_quality"
        const val UPDATE_PROFILE_ANSWER = "update_profile_answer"
        const val REQUEST_ADDITIONAL_PHOTO = "request_additional_photo"
        const val GET_INSPECTION_STATUS = "get_inspection_status"
        const val REPORT_PHOTO_OUT_OF_SCOPE = "report_photo_out_of_scope"
        const val DESCRIBE_BUILDING_APPEARANCE = "describe_building_appearance"
        const val DESCRIBE_DRAWING_SHEET = "describe_drawing_sheet"
        const val PROPOSE_PLAN_FROM_DRAWING = "propose_plan_from_drawing"
        const val ASK_ABOUT_PLAN = "ask_about_plan"
        private val PLAN_TOOLS = setOf(ASK_ABOUT_PLAN, PROPOSE_PLAN_FROM_DRAWING)
        private val EVERY_TOOL = ToolSchemas.ALL + ToolSchemas.PHOTO_ONLY + ToolSchemas.DRAWINGS + ToolSchemas.PLAN

        const val MAX_DESCRIPTION = 400
        const val MAX_REASON = 300
        const val MAX_OBSERVATIONS_PER_SOURCE = 8

        /** Most observations an assessment may hold that rest on the owner's words rather than on a photo. */
        const val MAX_REPORTED_OBSERVATIONS = 30
        internal const val UNKNOWN = "UNKNOWN"
        private const val MAX_ECHO = 40
        private val VERDICT_FIELD_NAMES =
            listOf("priority", "safe", "risk", "finding", "verdict", "score", "collapse", "capacity")
    }
}
