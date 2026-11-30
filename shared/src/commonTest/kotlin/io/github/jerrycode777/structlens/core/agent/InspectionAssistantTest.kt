package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InterviewEntry
import io.github.jerrycode777.structlens.core.domain.Interviewer
import io.github.jerrycode777.structlens.core.domain.ProfileField
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InspectionAssistantTest {
    private val photo = Evidence(id = "photo-1", subject = ElementType.WALL, uri = "a/photo-1.jpg")
    private val assessment = BuildingAssessment(id = "a", title = "Home", evidence = listOf(photo))

    /** Accepts "rename" by changing the title, rejects everything else, and records the scope it saw. */
    private class RecordingToolbox : AgentToolbox {
        val scopes = mutableListOf<TurnScope>()
        override val definitions = listOf(ToolDefinition("rename", "Renames the assessment.", JsonObject(emptyMap())))

        override fun execute(
            call: ToolCall,
            assessment: BuildingAssessment,
            scope: TurnScope,
        ): ToolExecution {
            scopes += scope
            return if (call.name == "rename") {
                ToolExecution(assessment.copy(title = assessment.title + "+"), ToolOutcome.Accepted(call.id, call.name))
            } else {
                ToolExecution(
                    assessment,
                    ToolOutcome.Rejected(call.id, call.name, ToolRejection.UNKNOWN_TOOL, "No such tool."),
                )
            }
        }
    }

    private fun assistant(
        agent: VisionAgent,
        toolbox: AgentToolbox = RecordingToolbox(),
        maxSteps: Int = 6,
        maxToolCalls: Int = 24,
    ) = InspectionAssistant(
        agent = agent,
        toolbox = toolbox,
        loadPhoto = { AgentPhoto(it.id, it.subject, "image/jpeg", byteArrayOf(1)) },
        maxSteps = maxSteps,
        maxToolCalls = maxToolCalls,
    )

    private fun call(
        id: String,
        name: String = "rename",
    ) = ToolCall(id, name, JsonObject(mapOf("x" to JsonPrimitive(1))))

    @Test
    fun acceptedCallsChangeTheAssessmentAndOutcomesAreFedBackToTheAgent() =
        runTest {
            val agent =
                ScriptedVisionAgent.replaying(
                    AgentReply.Proposal(toolCalls = listOf(call("1"), call("2", name = "delete_everything"))),
                    AgentReply.Proposal(message = " Photo reviewed. "),
                )
            val toolbox = RecordingToolbox()

            val turn = assistant(agent, toolbox).analysePhoto(assessment, "photo-1")

            assertEquals(TurnEnd.Completed, turn.end)
            assertEquals("Home+", turn.assessment.title)
            assertEquals("Photo reviewed.", turn.message)
            assertIs<ToolOutcome.Accepted>(turn.outcomes[0])
            assertEquals(ToolRejection.UNKNOWN_TOOL, assertIs<ToolOutcome.Rejected>(turn.outcomes[1]).reason)
            assertTrue(turn.isSynthetic)
            assertEquals(
                listOf<TurnScope>(TurnScope.PhotoAnalysis("photo-1"), TurnScope.PhotoAnalysis("photo-1")),
                toolbox.scopes,
            )
            // The second model step saw the first step's calls together with their outcomes.
            val secondRequest = agent.photoRequests[1]
            assertEquals("photo-1", secondRequest.photo.evidenceId)
            assertEquals(turn.outcomes, secondRequest.steps.single().outcomes)
            assertEquals(toolbox.definitions, secondRequest.tools)
        }

    @Test
    fun aMissingPhotoFailsWithoutCallingTheAgent() =
        runTest {
            val agent = ScriptedVisionAgent.replaying(AgentReply.Proposal(toolCalls = listOf(call("1"))))

            val unknown = assistant(agent).analysePhoto(assessment, "no-such-photo")
            val unreadable =
                InspectionAssistant(agent, RecordingToolbox(), loadPhoto = { null }).analysePhoto(assessment, "photo-1")

            assertEquals(TurnEnd.Failed(AgentFailure.PHOTO_UNAVAILABLE), unknown.end)
            assertEquals(TurnEnd.Failed(AgentFailure.PHOTO_UNAVAILABLE), unreadable.end)
            assertEquals(assessment, unknown.assessment)
            assertTrue(agent.photoRequests.isEmpty())
        }

    @Test
    fun aPhotoRecordThatPointsIntoAnotherAssessmentIsNotLoadedOrSent() =
        runTest {
            val foreign = assessment.copy(evidence = listOf(photo.copy(uri = "another-assessment/photo-1.jpg")))
            val agent = ScriptedVisionAgent.replaying(AgentReply.Proposal(toolCalls = listOf(call("1"))))
            var loaded = 0
            val assistant = InspectionAssistant(agent, RecordingToolbox(), loadPhoto = { loaded++.let { null } })

            val turn = assistant.analysePhoto(foreign, "photo-1")

            assertEquals(TurnEnd.Failed(AgentFailure.PHOTO_UNAVAILABLE), turn.end)
            assertEquals(0, loaded)
            assertTrue(agent.photoRequests.isEmpty())
        }

    @Test
    fun aProviderFailureKeepsWhatWasAlreadyAccepted() =
        runTest {
            val agent =
                ScriptedVisionAgent.replaying(
                    AgentReply.Proposal(toolCalls = listOf(call("1"))),
                    AgentReply.Failure(AgentFailure.NETWORK, "timeout"),
                )

            val turn = assistant(agent).analysePhoto(assessment, "photo-1")

            assertEquals(TurnEnd.Failed(AgentFailure.NETWORK, "timeout"), turn.end)
            assertEquals("Home+", turn.assessment.title)
            assertEquals(1, turn.outcomes.size)
        }

    @Test
    fun anAgentThatNeverStopsIsCutOff() =
        runTest {
            var counter = 0
            val agent =
                ScriptedVisionAgent(photoScript = { AgentReply.Proposal(toolCalls = listOf(call("${counter++}"))) })

            val turn = assistant(agent, maxSteps = 3).analysePhoto(assessment, "photo-1")

            assertEquals(TurnEnd.StepLimitReached, turn.end)
            assertEquals(3, agent.photoRequests.size)
            assertEquals("Home+++", turn.assessment.title)
        }

    @Test
    fun callsBeyondTheTurnLimitAreRejectedWithoutReachingTheToolbox() =
        runTest {
            val agent =
                ScriptedVisionAgent.replaying(
                    AgentReply.Proposal(toolCalls = listOf(call("1"), call("2"), call("3"))),
                )
            val toolbox = RecordingToolbox()

            val turn = assistant(agent, toolbox, maxToolCalls = 2).analysePhoto(assessment, "photo-1")

            assertEquals("Home++", turn.assessment.title)
            assertEquals(2, toolbox.scopes.size)
            assertEquals(ToolRejection.LIMIT_REACHED, assertIs<ToolOutcome.Rejected>(turn.outcomes[2]).reason)
        }

    @Test
    fun markdownMarksAreRemovedFromInterviewMessages() =
        runTest {
            val agent =
                ScriptedVisionAgent.replaying(
                    AgentReply.Proposal(message = "**Next:** how many `storeys` are there?"),
                )

            val turn = assistant(agent).continueInterview(assessment)

            assertEquals("Next: how many storeys are there?", turn.message)
            assertEquals(
                "Next: how many storeys are there?",
                turn.assessment.interview
                    .single()
                    .question,
            )
        }

    @Test
    fun aVerdictHiddenBehindMarkdownIsStillWithheldAndNotLogged() =
        runTest {
            val agent =
                ScriptedVisionAgent.replaying(
                    AgentReply.Proposal(message = "Your house is **completely safe**."),
                )

            val turn = assistant(agent).continueInterview(assessment, ownerMessage = "Is it fine?")

            assertTrue(turn.messageWithheld)
            assertEquals(InspectionAssistant.WITHHELD_MESSAGE, turn.message)
            assertTrue(turn.assessment.interview.none { "safe" in it.question })
        }

    @Test
    fun aRemarkMadeWhileCallingToolsIsNotLoggedAsAQuestionWhenTheTurnDoesNotFinish() =
        runTest {
            val preamble =
                AgentReply.Proposal(
                    toolCalls = listOf(call("1")),
                    message = "Let me check what is recorded.",
                )
            val failing = ScriptedVisionAgent.replaying(preamble, AgentReply.Failure(AgentFailure.NETWORK))
            val endless = ScriptedVisionAgent(interviewScript = { preamble })

            val failed = assistant(failing).continueInterview(assessment, ownerMessage = "Two storeys")
            val cutOff = assistant(endless, maxSteps = 2).continueInterview(assessment, ownerMessage = "Two storeys")

            for (turn in listOf(failed, cutOff)) {
                assertNull(turn.message)
                assertTrue(turn.assessment.interview.none { it.question == "Let me check what is recorded." })
                assertEquals(
                    "Two storeys",
                    turn.assessment.interview
                        .single()
                        .answer,
                )
            }
            assertEquals(TurnEnd.StepLimitReached, cutOff.end)
        }

    @Test
    fun aQuestionAskedTogetherWithTheLastToolCallsIsKeptWhenTheTurnFinishes() =
        runTest {
            val agent =
                ScriptedVisionAgent.replaying(
                    AgentReply.Proposal(toolCalls = listOf(call("1")), message = "How old is the house?"),
                    AgentReply.Proposal(),
                )

            val turn = assistant(agent).continueInterview(assessment, ownerMessage = "Two storeys")

            assertEquals(TurnEnd.Completed, turn.end)
            assertEquals("How old is the house?", turn.message)
            assertEquals(
                "How old is the house?",
                turn.assessment.interview
                    .last()
                    .question,
            )
        }

    @Test
    fun aMessageThatDeclaresTheBuildingSafeIsWithheld() =
        runTest {
            val verdict =
                ScriptedVisionAgent.replaying(
                    AgentReply.Proposal(message = "Good news: your house is completely safe."),
                )
            val neutral =
                ScriptedVisionAgent.replaying(
                    AgentReply.Proposal(message = "Could you photograph the column base?"),
                )

            val withheld = assistant(verdict).continueInterview(assessment, ownerMessage = "Is it fine?")
            val shown = assistant(neutral).continueInterview(assessment, ownerMessage = "Is it fine?")

            assertTrue(withheld.messageWithheld)
            assertEquals(InspectionAssistant.WITHHELD_MESSAGE, withheld.message)
            assertEquals(false, shown.messageWithheld)
            assertEquals("Could you photograph the column base?", shown.message)
        }

    @Test
    fun interviewIsRecordedInTheAssessmentLogAndReplayedToTheAgent() =
        runTest {
            val agent =
                ScriptedVisionAgent(
                    interviewScript = { request ->
                        when {
                            request.transcript.isEmpty() -> {
                                AgentReply.Proposal(
                                    message = "How many storeys does it have?",
                                )
                            }

                            request.steps.isEmpty() -> {
                                AgentReply.Proposal(toolCalls = listOf(call("1")))
                            }

                            else -> {
                                AgentReply.Proposal(message = "Was an engineer involved?")
                            }
                        }
                    },
                )
            val toolbox = RecordingToolbox()
            var ids = 0
            val assistant = InspectionAssistant(agent, toolbox, loadPhoto = { null }, newId = { "entry-${++ids}" })

            val opening = assistant.continueInterview(assessment)
            val answered = assistant.continueInterview(opening.assessment, ownerMessage = "  Two  ")

            val asked =
                InterviewEntry(
                    id = "entry-1",
                    askedBy = Interviewer.AI_AGENT,
                    question = "How many storeys does it have?",
                )
            assertEquals(listOf(asked), opening.assessment.interview)
            assertEquals(
                listOf(
                    asked.copy(answer = "Two", answerSource = InformationSource.OWNER_DECLARED),
                    InterviewEntry(
                        id = "entry-2",
                        askedBy = Interviewer.AI_AGENT,
                        question = "Was an engineer involved?",
                    ),
                ),
                answered.assessment.interview,
            )
            assertEquals(
                listOf(
                    InterviewMessage(Speaker.ASSISTANT, "How many storeys does it have?"),
                    InterviewMessage(Speaker.OWNER, "Two"),
                ),
                agent.interviewRequests.last().transcript,
            )
            assertEquals(listOf<TurnScope>(TurnScope.Interview(hasOwnerAnswer = true)), toolbox.scopes)
        }

    @Test
    fun theLogSaysWhatAnAnswerChangedAndKeepsUnpromptedRemarks() =
        runTest {
            val agent =
                ScriptedVisionAgent.replaying(
                    AgentReply.Proposal(
                        toolCalls =
                            listOf(
                                ToolCall(
                                    "1",
                                    InspectionToolbox.UPDATE_PROFILE_ANSWER,
                                    JsonObject(mapOf("field" to JsonPrimitive("STOREYS"), "value" to JsonPrimitive(2))),
                                ),
                                ToolCall(
                                    "2",
                                    InspectionToolbox.REGISTER_OBSERVATION,
                                    JsonObject(
                                        mapOf(
                                            "indicator" to JsonPrimitive("RAPIDLY_GROWING_CRACKS"),
                                            "element" to JsonPrimitive("WALL"),
                                            "description" to
                                                JsonPrimitive("The owner reports a crack that widened this month."),
                                            "confidence" to JsonPrimitive("MEDIUM"),
                                        ),
                                    ),
                                ),
                            ),
                    ),
                )
            val assistant =
                InspectionAssistant(
                    agent,
                    InspectionToolbox(newId = { "obs-1" }),
                    loadPhoto = { null },
                    newId = { "entry-1" },
                )

            val turn =
                assistant.continueInterview(
                    assessment,
                    ownerMessage = "It has two floors and a crack that keeps growing.",
                )

            val entry = turn.assessment.interview.single()
            assertEquals(InspectionAssistant.UNPROMPTED_QUESTION, entry.question)
            assertEquals(setOf(ProfileField.STOREYS), entry.changedProfileFields)
            assertEquals(listOf("obs-1"), entry.changedObservationIds)
            assertEquals(2, turn.assessment.profile.storeys)
        }

    @Test
    fun aFailedTurnAndAWithheldMessageAreNotLoggedAsQuestions() =
        runTest {
            val failing = ScriptedVisionAgent.replaying(AgentReply.Failure(AgentFailure.NETWORK))
            val verdict = ScriptedVisionAgent.replaying(AgentReply.Proposal(message = "Your house is safe."))

            val failed = assistant(failing).continueInterview(assessment, ownerMessage = "Two")
            val withheld = assistant(verdict).continueInterview(assessment)

            assertEquals(assessment, failed.assessment)
            assertTrue(withheld.assessment.interview.isEmpty())
        }
}
