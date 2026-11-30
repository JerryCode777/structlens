package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.agent.openrouter.OpenRouterAgent
import io.github.jerrycode777.structlens.core.agent.openrouter.OpenRouterSettings
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.InterviewEntry
import io.github.jerrycode777.structlens.core.domain.Interviewer
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FindingExplanationTest {
    private val assessment =
        BuildingAssessment("a", "Home", evidence = listOf(Evidence("photo-wall", ElementType.WALL, "a/photo-wall.jpg")))
    private val finding =
        AssessmentFinding(
            id = "diagonal-crack:wall",
            ruleId = "diagonal-crack",
            title = "Diagonal crack in a wall",
            description = "A diagonal crack was observed.",
            priority = InspectionPriority.HIGH_INSPECTION_PRIORITY,
            element = ElementType.WALL,
            sources = setOf(InformationSource.RULE_ENGINE),
            technicalBasis = "Diagonal cracks can indicate that a wall has been carrying sideways load.",
            hypotheses = listOf("Past earthquake demand", "Foundation movement"),
            limitations = listOf("Seen in one photograph only."),
            missingInformation = listOf("Whether the crack goes through the wall."),
            recommendedVerification = "Have a structural engineer inspect the wall on site.",
        )
    private var ids = 0

    private fun assistant(agent: VisionAgent) =
        InspectionAssistant(agent, InspectionToolbox(), loadPhoto = { null }, newId = { "entry-${++ids}" })

    @Test
    fun theModelSeesTheFindingTextButNotItsPriorityAndTheAnswerIsLogged() =
        runTest {
            val reply = AgentReply.Proposal(message = " It means the crack should be looked at. ")
            val agent = ScriptedVisionAgent(explanationScript = { reply })

            val turn =
                assistant(agent).explainFinding(
                    assessment,
                    finding,
                    ownerQuestion = " Why does it matter? ",
                    replyLanguage = "Spanish",
                )

            val request = agent.explanationRequests.single()
            assertEquals(finding.title, request.title)
            assertEquals(finding.technicalBasis, request.technicalBasis)
            assertEquals(finding.hypotheses, request.hypotheses)
            assertEquals(finding.missingInformation, request.missingInformation)
            assertEquals(finding.limitations, request.limitations)
            assertEquals(finding.recommendedVerification, request.recommendedVerification)
            assertEquals("Why does it matter?", request.ownerQuestion)
            assertEquals("Spanish", request.replyLanguage)
            assertFalse("PRIORITY" in request.toString().uppercase())

            assertEquals(TurnEnd.Completed, turn.end)
            assertEquals("It means the crack should be looked at.", turn.message)
            val expected =
                InterviewEntry(
                    id = "entry-1",
                    askedBy = Interviewer.APP,
                    question = "Why does it matter?",
                    answer = "It means the crack should be looked at.",
                    answerSource = InformationSource.AI_INFERENCE,
                    findingId = finding.id,
                )
            assertEquals(assessment.copy(interview = listOf(expected)), turn.assessment)
        }

    @Test
    fun aModelThatTriesToChangeTheAssessmentWhileExplainingIsRefused() =
        runTest {
            fun call(
                id: String,
                name: String,
                vararg arguments: Pair<String, String>,
            ) = ToolCall(id, name, JsonObject(arguments.associate { (key, value) -> key to JsonPrimitive(value) }))
            val calls =
                listOf(
                    call("1", "set_evidence_quality", "evidence_id" to "photo-wall", "quality" to "SUFFICIENT"),
                    call("2", "update_profile_answer", "field" to "STOREYS", "value" to "1"),
                    call(
                        "3",
                        "register_observation",
                        "indicator" to "NON_STRUCTURAL_HAZARD",
                        "element" to "WALL",
                        "description" to "Only a plaster crack.",
                        "confidence" to "HIGH",
                    ),
                    call("4", "request_additional_photo", "subject" to "WALL", "reason" to "Show it again."),
                    call("5", "get_inspection_status"),
                )
            val agent = ScriptedVisionAgent(explanationScript = { AgentReply.Proposal(toolCalls = calls) })

            val turn = assistant(agent).explainFinding(assessment, finding)

            assertEquals(assessment, turn.assessment)
            assertEquals(5, turn.outcomes.size)
            turn.outcomes.forEach {
                assertEquals(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, assertIs<ToolOutcome.Rejected>(it).reason)
            }
            assertTrue(turn.photoRequests.isEmpty())
            assertEquals(StructuralRuleEngine().evaluate(assessment), StructuralRuleEngine().evaluate(turn.assessment))
        }

    @Test
    fun anExplanationThatDeclaresTheBuildingSafeOrRestatesAPriorityIsWithheldAndNotLogged() =
        runTest {
            val verdicts =
                listOf("Do not worry, the house is safe.", "This is only HIGH_INSPECTION_PRIORITY, nothing urgent.")
            for (verdict in verdicts) {
                val agent = ScriptedVisionAgent(explanationScript = { AgentReply.Proposal(message = verdict) })

                val turn = assistant(agent).explainFinding(assessment, finding, ownerQuestion = "So my house is fine?")

                assertTrue(turn.messageWithheld, verdict)
                assertEquals(InspectionAssistant.WITHHELD_MESSAGE, turn.message)
                assertEquals(assessment, turn.assessment)
            }
        }

    @Test
    fun explanationsAreNotReplayedIntoTheInterview() =
        runTest {
            val agent =
                ScriptedVisionAgent(
                    interviewScript = { AgentReply.Proposal(message = "How many storeys does it have?") },
                    explanationScript = { AgentReply.Proposal(message = "It means the crack should be looked at.") },
                )
            val assistant = assistant(agent)

            val asked = assistant.continueInterview(assessment)
            val explained = assistant.explainFinding(asked.assessment, finding)
            val answered = assistant.continueInterview(explained.assessment, ownerMessage = "Two")

            val shown = agent.interviewRequests.last().transcript
            assertEquals(
                listOf(
                    InterviewMessage(Speaker.ASSISTANT, "How many storeys does it have?"),
                    InterviewMessage(Speaker.OWNER, "Two"),
                ),
                shown,
            )
            // The answer landed on the open interview question, not on the explanation logged after it.
            val log = answered.assessment.interview
            assertEquals(listOf("Two", "It means the crack should be looked at."), log.take(2).map { it.answer })
            assertEquals(listOf(null, finding.id, null), log.map { it.findingId })
        }

    @Test
    fun aLiveAgentNeedsConsentAndIsThenSentTheFindingWithoutToolsOrPriority() =
        runTest {
            val bodies = mutableListOf<JsonObject>()
            val engine =
                MockEngine { request ->
                    bodies += Json.parseToJsonElement((request.body as TextContent).text).jsonObject
                    val message = """{"role":"assistant","content":"Es una grieta que conviene revisar."}"""
                    respond(
                        """{"choices":[{"finish_reason":"stop","message":$message}]}""",
                        HttpStatusCode.OK,
                        headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val live =
                assistant(OpenRouterAgent(HttpClient(engine)) { OpenRouterSettings(apiKey = "sk-or-v1-not-real") })

            val refused = live.explainFinding(assessment, finding, ownerQuestion = "¿Qué significa?")

            assertEquals(TurnEnd.Failed(AgentFailure.CONSENT_REQUIRED), refused.end)
            assertEquals(assessment, refused.assessment)
            assertTrue(bodies.isEmpty())

            val agreed =
                live.explainFinding(
                    assessment,
                    finding,
                    "¿Qué significa?",
                    ownerAgreedToShare = true,
                    replyLanguage = "Spanish",
                )

            assertEquals("Es una grieta que conviene revisar.", agreed.message)
            val body = bodies.single()
            assertFalse("tools" in body)
            assertFalse("tool_choice" in body)
            val messages = body.getValue("messages").jsonArray.map { it.jsonObject }
            assertEquals(listOf("system", "user"), messages.map { it.getValue("role").jsonPrimitive.content })
            val user = messages[1].getValue("content").jsonPrimitive.content
            assertTrue(finding.technicalBasis in user)
            assertTrue("¿Qué significa?" in user)
            assertTrue("Answer in Spanish." in user)
            assertFalse("HIGH_INSPECTION_PRIORITY" in body.toString())
            assertFalse("priority\":" in body.toString().lowercase())
        }

    @Test
    fun markdownInAnExplanationIsShownAndLoggedAsPlainText() =
        runTest {
            val markdown =
                "## Explicación\n**Qué significa:** una posible grieta en `muro`.\n\n" +
                    "**Qué hacer:** pedir una revisión."
            val agent = ScriptedVisionAgent(explanationScript = { AgentReply.Proposal(message = markdown) })

            val turn = assistant(agent).explainFinding(assessment, finding)

            val plain = "Explicación\nQué significa: una posible grieta en muro.\n\nQué hacer: pedir una revisión."
            assertEquals(plain, turn.message)
            assertEquals(
                plain,
                turn.assessment.interview
                    .single()
                    .answer,
            )
        }

    @Test
    fun theInstructionsKeepTheFindingsUncertaintyAndAskForPlainText() {
        val instructions = AgentInstructions.FINDING_EXPLANATION
        assertTrue("Keep the finding's own degree of certainty" in instructions)
        assertTrue("Never write that something was detected" in instructions)
        for (all in listOf(instructions, AgentInstructions.PHOTO_ANALYSIS, AgentInstructions.INTERVIEW)) {
            assertTrue("plain text: no Markdown" in all)
        }
    }

    @Test
    fun aProviderFailureLeavesTheAssessmentAndTheLogUntouched() =
        runTest {
            val agent =
                ScriptedVisionAgent(explanationScript = { AgentReply.Failure(AgentFailure.RATE_LIMITED, "slow down") })

            val turn = assistant(agent).explainFinding(assessment, finding)

            assertEquals(TurnEnd.Failed(AgentFailure.RATE_LIMITED, "slow down"), turn.end)
            assertEquals(assessment, turn.assessment)
            assertNull(turn.message)
        }

    @Test
    fun filesWrittenBeforeFindingIdExistedStillLoadAndTheNewFieldRoundTrips() {
        val entry =
            InterviewEntry(
                "e1",
                Interviewer.APP,
                "What does this finding mean?",
                answer = "An answer.",
                findingId = "rule:wall",
            )
        val current = assessment.copy(interview = listOf(entry))
        val old =
            """
            {"formatVersion":1,"assessment":{"id":"a","title":"Home","interview":[
              {"id":"e0","askedBy":"AI_AGENT","question":"Storeys?","answer":"Two","answerSource":"OWNER_DECLARED"}]}}
            """.trimIndent()

        assertEquals(current, AssessmentCodec.decodeOrNull(AssessmentCodec.encode(current)))
        assertNull(
            AssessmentCodec
                .decodeOrNull(old)
                ?.interview
                ?.single()
                ?.findingId,
        )
        assertEquals(
            "Two",
            AssessmentCodec
                .decodeOrNull(old)
                ?.interview
                ?.single()
                ?.answer,
        )
    }
}
