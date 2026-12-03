package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.assessment.tidy
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.DrawingSheet
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InterviewEntry
import io.github.jerrycode777.structlens.core.domain.Interviewer
import io.github.jerrycode777.structlens.core.domain.PhotoScopeIssue
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.evidence.storedImage
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** How a turn ended. */
sealed interface TurnEnd {
    /** The model finished by itself. */
    data object Completed : TurnEnd

    /** The model kept calling tools; the turn was cut off. Accepted calls up to that point still count. */
    data object StepLimitReached : TurnEnd

    /** The turn stopped because of [kind]. */
    data class Failed(
        val kind: AgentFailure,
        val detail: String? = null,
    ) : TurnEnd
}

/** Everything one turn produced. [assessment] is the new state to save; findings come from the rule engine. */
data class AgentTurn(
    val assessment: BuildingAssessment,
    val message: String?,
    /** True when the model's message read as a safety verdict and was replaced by a fixed notice. */
    val messageWithheld: Boolean,
    val photoRequests: List<AdditionalPhotoRequest>,
    val outcomes: List<ToolOutcome>,
    val end: TurnEnd,
    /** True when a scripted agent produced this turn: show it as demo output, not as AI analysis. */
    val isSynthetic: Boolean,
    /**
     * Set by a plan turn: what the model takes the owner's drawing to show. It is a proposal for the
     * owner to confirm or correct; the turn stores nothing.
     */
    val planProposal: PlanProposal? = null,
    /**
     * Set by a plan turn: the questions and answers about the drawing so far. While a question waits
     * for the owner there is no [planProposal]; with a proposal, every question is tied to the wall
     * of the proposal it was about (see [matchedTo]). The turn stores nothing: the caller keeps it.
     */
    val planInterview: PlanInterview? = null,
    /**
     * Set by a photo turn when the photo does not show a home. The photo was not described;
     * [message] is then [InspectionAssistant.OUT_OF_SCOPE_MESSAGE], whatever the model wrote.
     */
    val photoOutOfScope: PhotoScopeIssue? = null,
)

/**
 * The owner's agreement to send one specific photo to the AI provider. Create it only in response
 * to an explicit action of the owner for that photo; it is valid for no other photo.
 */
class PhotoConsent private constructor(
    val evidenceId: String,
) {
    companion object {
        /** Records that the owner agreed to send the photo with this id. */
        fun givenByOwnerFor(evidenceId: String): PhotoConsent = PhotoConsent(evidenceId)
    }
}

/**
 * Runs a turn with a [VisionAgent]: asks the model, passes every proposed call through the
 * [toolbox], reports the outcomes back and repeats until the model stops calling tools.
 *
 * The model never receives the assessment to edit. The only state changes are the ones the
 * toolbox accepted, so a failing or misbehaving model leaves a valid assessment behind.
 *
 * Nothing leaves the device without the owner's agreement: a live agent is not called, and the
 * photo is not even read, unless consent for that photo (or for sharing interview answers) is
 * passed in. Scripted agents send nothing anywhere and need no consent.
 */
@OptIn(ExperimentalUuidApi::class)
class InspectionAssistant(
    private val agent: VisionAgent,
    private val toolbox: AgentToolbox,
    private val loadPhoto: suspend (Evidence) -> AgentPhoto?,
    private val maxSteps: Int = DEFAULT_MAX_STEPS,
    private val maxToolCalls: Int = DEFAULT_MAX_TOOL_CALLS,
    private val newId: () -> String = { Uuid.random().toString() },
) {
    /**
     * Analyses one photo. With a live agent this sends the photo, and the recorded profile,
     * captions and observations the model asks for, to the provider, so [consent] for exactly this
     * photo is required.
     *
     * A photo that does not show a home is not described: the turn comes back with
     * [AgentTurn.photoOutOfScope] set, and the photo is marked with the reason and as insufficient,
     * so it does not count as a photograph of its subject. Analysing the photo again starts afresh:
     * that mark is cleared, and the places pointed at in this photo are replaced by the new ones.
     */
    suspend fun analysePhoto(
        assessment: BuildingAssessment,
        evidenceId: String,
        consent: PhotoConsent? = null,
    ): AgentTurn {
        if (!agent.isSynthetic &&
            consent?.evidenceId != evidenceId
        ) {
            return notStarted(assessment, AgentFailure.CONSENT_REQUIRED)
        }
        // A record that points into another assessment's folder is not this assessment's photo.
        val evidence = assessment.evidence.firstOrNull { it.id == evidenceId && it.uri.startsWith("${assessment.id}/") }
        val photo = evidence?.let { loadPhoto(it) } ?: return notStarted(assessment, AgentFailure.PHOTO_UNAVAILABLE)
        // A new look at the same photo starts afresh: an earlier out-of-scope mark does not bind it,
        // and the places pointed at last time are replaced by the ones pointed at now.
        val fresh =
            assessment.copy(
                evidence = assessment.evidence.map { if (it.id == evidenceId) it.copy(scopeIssue = null) else it },
                observations =
                    assessment.observations.map { observation ->
                        if (observation.locations.none { it.evidenceId == evidenceId }) {
                            observation
                        } else {
                            observation.copy(locations = observation.locations.filter { it.evidenceId != evidenceId })
                        }
                    },
            )
        val turn =
            runTurn(fresh, TurnScope.PhotoAnalysis(evidenceId, photo.orientation)) { steps ->
                agent.analysePhoto(PhotoAnalysisRequest(photo, toolbox.photoDefinitions, steps))
            }.turn
        // A turn that changed nothing leaves the earlier mark in place.
        if (turn.assessment == fresh) return turn.copy(assessment = assessment)
        val issue =
            turn.assessment.evidence
                .firstOrNull { it.id == evidenceId }
                ?.scopeIssue ?: return turn
        return turn.copy(message = OUT_OF_SCOPE_MESSAGE, messageWithheld = false, photoOutOfScope = issue)
    }

    /**
     * Has the model read the plan the owner drew freehand. With a live agent the drawing goes to the
     * provider, as numbers and, when [picture] is given, as an image, so the owner must have agreed:
     * pass [ownerAgreedToShare] as true only after they did.
     *
     * The turn changes nothing. The model is offered one tool whose every field is a number, a true
     * or false or a value from a closed list; a valid proposal comes back in [AgentTurn.planProposal]
     * for the owner to confirm, correct or reject, and whatever the model writes as a message is dropped.
     */
    suspend fun interpretPlan(
        assessment: BuildingAssessment,
        picture: AgentPhoto? = null,
        ownerAgreedToShare: Boolean = false,
    ): AgentTurn {
        if (!agent.isSynthetic && !ownerAgreedToShare) return notStarted(assessment, AgentFailure.CONSENT_REQUIRED)
        val drawing = assessment.planDrawing ?: return notStarted(assessment, AgentFailure.PHOTO_UNAVAILABLE)
        val interview = assessment.planInterview ?: PlanInterview()
        // Questions the owner has not answered are not asked again, and nothing is sent for them.
        if (!interview.isComplete) return waitingForTheOwner(assessment, interview)
        // The app's own geometry gives the model a first guess of the outline. It is a hint that may
        // be wrong, left out when the geometry cannot tell; it never becomes a plan by itself.
        val guess = tidy(drawing).takeUnless { it.unreadable }?.outline
        val brief = drawing.briefForModel(guess) ?: return notStarted(assessment, AgentFailure.PHOTO_UNAVAILABLE)
        val questionsLeft =
            if (interview.canAskMore) {
                minOf(PlanQuestionLimits.MAX_PER_ROUND, PlanInterview.MAX_EXCHANGES - interview.exchanges.size)
            } else {
                0
            }
        // Once no more may be asked, the question tool is not even offered.
        val tools =
            toolbox.planDefinitions.filter { questionsLeft > 0 || it.name != InspectionToolbox.ASK_ABOUT_PLAN }

        suspend fun turn(remind: Boolean) =
            runTurn(assessment, TurnScope.PlanInterpretation) { steps ->
                agent.interpretPlan(
                    PlanInterpretationRequest(
                        brief,
                        picture,
                        tools,
                        steps,
                        interview,
                        questionsLeft,
                        remind,
                        assessment.profile.knownPlanSubjects(),
                        singleStorey = !assessment.profile.hasOtherStoreysToAskAbout,
                    ),
                )
            }
        val first = turn(remind = false)
        // Some models describe the drawing in words instead of calling a tool. Words are dropped, so
        // nothing came of that reply: the model is asked once more and told that only a tool counts.
        val wordsOnly = first.turn.end == TurnEnd.Completed && first.turn.outcomes.isEmpty()
        val result = if (wordsOnly) turn(remind = true) else first
        val asked = result.turn.assessment.planInterview ?: interview
        // A question put in this turn waits for the owner; a plan proposed beside it is not looked at.
        val proposal = result.planProposal.takeIf { asked.isComplete }
        // Whatever happened, the assessment is the one that came in: the caller stores the interview.
        return result.turn.copy(
            assessment = assessment,
            message = null,
            messageWithheld = false,
            photoRequests = emptyList(),
            planProposal = proposal,
            planInterview = if (proposal != null && !proposal.unreadable) asked.matchedTo(proposal) else asked,
        )
    }

    /**
     * Has the model look at one sheet of the building's drawings. With a live agent this sends the
     * image of the sheet to the provider, so [consent] for exactly this sheet is required.
     *
     * The only thing this turn can change is the sheet's [DrawingSheet.reading]: the model is offered
     * one tool whose every field is a value from a closed list, every other tool is refused, and
     * whatever the model writes as a message is dropped, so nothing read off the sheet is shown or kept.
     */
    suspend fun readDrawing(
        assessment: BuildingAssessment,
        sheetId: String,
        consent: PhotoConsent? = null,
    ): AgentTurn {
        if (!agent.isSynthetic && consent?.evidenceId != sheetId) {
            return notStarted(assessment, AgentFailure.CONSENT_REQUIRED)
        }
        val sheet = assessment.drawings.firstOrNull { it.id == sheetId && it.uri.startsWith("${assessment.id}/") }
        val image =
            sheet?.let { loadPhoto(it.storedImage()) } ?: return notStarted(assessment, AgentFailure.PHOTO_UNAVAILABLE)
        val turn =
            runTurn(assessment, TurnScope.DrawingReading(sheetId)) { steps ->
                agent.readDrawing(DrawingReadingRequest(image, toolbox.drawingDefinitions, steps))
            }.turn
        return turn.copy(message = null, messageWithheld = false, photoRequests = emptyList())
    }

    /**
     * Continues the interview kept in [BuildingAssessment.interview]. Pass the owner's latest answer
     * as [ownerMessage]; leave it null to let the assistant open the conversation or ask again.
     *
     * The returned assessment has the log updated: the owner's answer is stored on the question it
     * answers, together with what it changed, and the assistant's next question is appended.
     *
     * With a live agent the owner's answers and the recorded data go to the provider, so the owner
     * must have agreed: pass [ownerAgreedToShare] as true only after they did.
     */
    suspend fun continueInterview(
        assessment: BuildingAssessment,
        ownerMessage: String? = null,
        ownerAgreedToShare: Boolean = false,
    ): AgentTurn {
        if (!agent.isSynthetic && !ownerAgreedToShare) return notStarted(assessment, AgentFailure.CONSENT_REQUIRED)
        val answer = ownerMessage?.trim()?.take(MAX_OWNER_MESSAGE)?.takeIf { it.isNotEmpty() }
        val transcript =
            transcriptOf(assessment.interview) + listOfNotNull(answer?.let { InterviewMessage(Speaker.OWNER, it) })
        val result =
            runTurn(assessment, TurnScope.Interview(hasOwnerAnswer = answer != null)) { steps ->
                agent.continueInterview(InterviewRequest(transcript, toolbox.definitions, steps))
            }
        val turn = result.turn
        // A turn that failed before anything happened leaves the log alone, so the owner can resend.
        if (turn.end is TurnEnd.Failed && turn.outcomes.isEmpty()) return turn

        var log = turn.assessment.interview
        if (answer != null) log = log.withAnswer(answer, result.changedProfileFields, result.addedObservationIds)
        if (turn.message != null && !turn.messageWithheld) {
            log = log + InterviewEntry(id = newId(), askedBy = Interviewer.AI_AGENT, question = turn.message)
        }
        return turn.copy(assessment = turn.assessment.copy(interview = log))
    }

    /**
     * Explains one [finding] in plain words, optionally answering [ownerQuestion] about it.
     *
     * This turn is read-only. The model is shown the finding's text without its priority and is
     * offered no tools; anything it tries to call is refused without reaching the toolbox, so
     * seeing a finding can never change the assessment the rule engine works from. The only change
     * to the returned assessment is the log entry holding the question and the explanation.
     * Consent works as in the interview.
     */
    suspend fun explainFinding(
        assessment: BuildingAssessment,
        finding: AssessmentFinding,
        ownerQuestion: String? = null,
        ownerAgreedToShare: Boolean = false,
        replyLanguage: String? = null,
    ): AgentTurn {
        if (!agent.isSynthetic && !ownerAgreedToShare) return notStarted(assessment, AgentFailure.CONSENT_REQUIRED)
        val question = ownerQuestion?.trim()?.take(MAX_OWNER_MESSAGE)?.takeIf { it.isNotEmpty() }
        val request =
            FindingExplanationRequest(
                title = finding.title,
                technicalBasis = finding.technicalBasis,
                hypotheses = finding.hypotheses,
                missingInformation = finding.missingInformation,
                limitations = finding.limitations,
                recommendedVerification = finding.recommendedVerification,
                ownerQuestion = question,
                replyLanguage = replyLanguage,
            )
        val proposal =
            when (val reply = agent.explainFinding(request)) {
                is AgentReply.Failure -> return notStarted(assessment, reply.kind, reply.detail)
                is AgentReply.Proposal -> reply
            }
        val outcomes =
            proposal.toolCalls.map { call ->
                ToolOutcome.Rejected(
                    call.id,
                    call.name,
                    ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
                    "No tools are available here.",
                )
            }
        val text = proposal.message?.let(::plainText)?.takeIf { it.isNotEmpty() }
        val withheld = text != null && VerdictLanguage.containsVerdict(text)
        val entry =
            text?.takeIf { !withheld }?.let {
                InterviewEntry(
                    id = newId(),
                    askedBy = Interviewer.APP,
                    question = question ?: GENERAL_EXPLANATION_QUESTION,
                    answer = it,
                    answerSource = InformationSource.AI_INFERENCE,
                    findingId = finding.id,
                )
            }
        return AgentTurn(
            assessment = assessment.copy(interview = assessment.interview + listOfNotNull(entry)),
            message = if (withheld) WITHHELD_MESSAGE else text,
            messageWithheld = withheld,
            photoRequests = emptyList(),
            outcomes = outcomes,
            end = TurnEnd.Completed,
            isSynthetic = agent.isSynthetic,
        )
    }

    /**
     * Messages are shown as plain text. Models are told not to use Markdown; this removes the marks
     * of the most common kinds (bold, code, headings) when one does it anyway.
     */
    private fun plainText(text: String): String = text.replace(MARKDOWN_MARKS, "").replace(MARKDOWN_HEADING, "").trim()

    private fun waitingForTheOwner(
        assessment: BuildingAssessment,
        interview: PlanInterview,
    ) = AgentTurn(
        assessment = assessment,
        message = null,
        messageWithheld = false,
        photoRequests = emptyList(),
        outcomes = emptyList(),
        end = TurnEnd.Completed,
        isSynthetic = agent.isSynthetic,
        planInterview = interview,
    )

    private fun notStarted(
        assessment: BuildingAssessment,
        failure: AgentFailure,
        detail: String? = null,
    ) = AgentTurn(
        assessment = assessment,
        message = null,
        messageWithheld = false,
        photoRequests = emptyList(),
        outcomes = emptyList(),
        end = TurnEnd.Failed(failure, detail),
        isSynthetic = agent.isSynthetic,
    )

    /** The interview as a model sees it. Explanations of findings are left out: see [explainFinding]. */
    private fun transcriptOf(log: List<InterviewEntry>): List<InterviewMessage> =
        log.filter { it.findingId == null }.flatMap { entry ->
            listOfNotNull(
                InterviewMessage(Speaker.ASSISTANT, entry.question),
                entry.answer?.let { InterviewMessage(Speaker.OWNER, it) },
            )
        }

    /** Stores [answer] on the assistant's last open question, or as an unprompted remark. */
    private fun List<InterviewEntry>.withAnswer(
        answer: String,
        profileFields: Set<ProfileField>,
        observationIds: List<String>,
    ): List<InterviewEntry> {
        val open =
            lastOrNull { it.findingId == null }?.takeIf { it.askedBy == Interviewer.AI_AGENT && !it.isAnswered }
        val answered =
            (open ?: InterviewEntry(id = newId(), askedBy = Interviewer.AI_AGENT, question = UNPROMPTED_QUESTION)).copy(
                answer = answer,
                answerSource = InformationSource.OWNER_DECLARED,
                changedProfileFields = profileFields,
                changedObservationIds = observationIds,
            )
        return if (open == null) this + answered else map { if (it.id == open.id) answered else it }
    }

    private class TurnResult(
        val turn: AgentTurn,
        val changedProfileFields: Set<ProfileField>,
        val addedObservationIds: List<String>,
        /** The last plan the toolbox accepted in this turn, if any. */
        val planProposal: PlanProposal? = null,
    )

    private suspend fun runTurn(
        initial: BuildingAssessment,
        scope: TurnScope,
        ask: suspend (List<AgentStep>) -> AgentReply,
    ): TurnResult {
        var assessment = initial
        var message: String? = null
        var withheld = false
        val steps = mutableListOf<AgentStep>()
        val photoRequests = mutableListOf<AdditionalPhotoRequest>()
        val profileFields = mutableSetOf<ProfileField>()
        val observationIds = mutableListOf<String>()
        var planProposal: PlanProposal? = null

        // A remark made while calling tools is not an answer. It counts only when the turn finishes.
        fun result(end: TurnEnd) =
            TurnResult(
                AgentTurn(
                    assessment = assessment,
                    message = message.takeIf { end == TurnEnd.Completed },
                    messageWithheld = withheld && end == TurnEnd.Completed,
                    photoRequests = photoRequests.toList(),
                    outcomes = steps.flatMap { it.outcomes },
                    end = end,
                    isSynthetic = agent.isSynthetic,
                ),
                profileFields,
                observationIds,
                planProposal,
            )

        repeat(maxSteps) {
            val proposal =
                when (val reply = ask(steps.toList())) {
                    is AgentReply.Failure -> return result(TurnEnd.Failed(reply.kind, reply.detail))
                    is AgentReply.Proposal -> reply
                }
            // Strip Markdown first: the check must see the text exactly as the owner would.
            proposal.message?.let(::plainText)?.takeIf { it.isNotEmpty() }?.let { text ->
                withheld = VerdictLanguage.containsVerdict(text)
                message = if (withheld) WITHHELD_MESSAGE else text
            }
            if (proposal.toolCalls.isEmpty()) return result(TurnEnd.Completed)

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
                        execution.changedProfileField?.let(profileFields::add)
                        execution.addedObservationId?.let(observationIds::add)
                        execution.planProposal?.let { planProposal = it }
                        execution.outcome
                    }
                }
            steps += AgentStep(proposal, outcomes)
        }
        return result(TurnEnd.StepLimitReached)
    }

    companion object {
        /** Shown instead of a model message that stated a conclusion about the building. */
        const val WITHHELD_MESSAGE =
            "The assistant's reply was withheld because it stated a conclusion about the building. " +
                "Conclusions come only from the rule-based findings and from a qualified professional."

        /** Shown instead of the model's words when a photo does not show a home. */
        const val OUT_OF_SCOPE_MESSAGE =
            "StructLens screens homes only. This photo does not appear to show a home, so it was not analysed."

        /** Logged as the question when the owner asks for an explanation without typing one. */
        const val GENERAL_EXPLANATION_QUESTION = "What does this finding mean?"

        /** Logged as the question when the owner writes something the assistant did not ask for. */
        const val UNPROMPTED_QUESTION = "(The owner added this without being asked.)"
        const val DEFAULT_MAX_STEPS = 6
        private val MARKDOWN_MARKS = Regex("""\*\*|`""")
        private val MARKDOWN_HEADING = Regex("""(?m)^[ \t]{0,3}#{1,6}[ \t]+""")
        const val DEFAULT_MAX_TOOL_CALLS = 24
        const val MAX_OWNER_MESSAGE = 2000
    }
}
