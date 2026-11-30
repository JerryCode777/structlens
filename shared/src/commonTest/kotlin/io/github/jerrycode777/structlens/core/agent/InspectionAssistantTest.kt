package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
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
                ToolExecution(assessment.copy(title = assessment.title + "!"), ToolOutcome.Accepted(call.id, call.name))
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
            assertEquals("Home!", turn.assessment.title)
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
    fun aProviderFailureKeepsWhatWasAlreadyAccepted() =
        runTest {
            val agent =
                ScriptedVisionAgent.replaying(
                    AgentReply.Proposal(toolCalls = listOf(call("1"))),
                    AgentReply.Failure(AgentFailure.NETWORK, "timeout"),
                )

            val turn = assistant(agent).analysePhoto(assessment, "photo-1")

            assertEquals(TurnEnd.Failed(AgentFailure.NETWORK, "timeout"), turn.end)
            assertEquals("Home!", turn.assessment.title)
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
            assertEquals("Home!!!", turn.assessment.title)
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

            assertEquals("Home!!", turn.assessment.title)
            assertEquals(2, toolbox.scopes.size)
            assertEquals(ToolRejection.LIMIT_REACHED, assertIs<ToolOutcome.Rejected>(turn.outcomes[2]).reason)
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

            val withheld = assistant(verdict).continueInterview(assessment, emptyList(), ownerMessage = "Is it fine?")
            val shown = assistant(neutral).continueInterview(assessment, emptyList(), ownerMessage = "Is it fine?")

            assertTrue(withheld.messageWithheld)
            assertEquals(InspectionAssistant.WITHHELD_MESSAGE, withheld.message)
            assertEquals(false, shown.messageWithheld)
            assertEquals("Could you photograph the column base?", shown.message)
        }

    @Test
    fun interviewPassesTheTranscriptAndMarksWhetherTheOwnerAnswered() =
        runTest {
            val agent =
                ScriptedVisionAgent(
                    interviewScript = { request ->
                        if (request.steps.isEmpty()) {
                            AgentReply.Proposal(
                                toolCalls = listOf(call("1")),
                            )
                        } else {
                            AgentReply.Proposal(message = "Next question?")
                        }
                    },
                )
            val toolbox = RecordingToolbox()
            val earlier = listOf(InterviewMessage(Speaker.ASSISTANT, "How many storeys?"))

            val opening = assistant(agent, toolbox).continueInterview(assessment, emptyList())
            val answered = assistant(agent, toolbox).continueInterview(assessment, earlier, ownerMessage = "Two")

            assertEquals("Next question?", opening.message)
            assertNull(opening.photoRequests.firstOrNull())
            assertEquals(earlier + InterviewMessage(Speaker.OWNER, "Two"), agent.interviewRequests.last().transcript)
            assertEquals(
                listOf<TurnScope>(
                    TurnScope.Interview(hasOwnerAnswer = false),
                    TurnScope.Interview(hasOwnerAnswer = true),
                ),
                toolbox.scopes,
            )
            assertEquals(TurnEnd.Completed, answered.end)
        }
}
