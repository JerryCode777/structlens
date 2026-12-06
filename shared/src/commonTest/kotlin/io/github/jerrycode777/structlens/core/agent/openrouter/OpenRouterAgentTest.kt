package io.github.jerrycode777.structlens.core.agent.openrouter

import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.agent.AgentInstructions
import io.github.jerrycode777.structlens.core.agent.AgentPhoto
import io.github.jerrycode777.structlens.core.agent.AgentReply
import io.github.jerrycode777.structlens.core.agent.AgentStep
import io.github.jerrycode777.structlens.core.agent.DrawingReadingRequest
import io.github.jerrycode777.structlens.core.agent.FindingExplanationRequest
import io.github.jerrycode777.structlens.core.agent.InspectionAssistant
import io.github.jerrycode777.structlens.core.agent.InspectionToolbox
import io.github.jerrycode777.structlens.core.agent.InterviewMessage
import io.github.jerrycode777.structlens.core.agent.InterviewRequest
import io.github.jerrycode777.structlens.core.agent.PhotoAnalysisRequest
import io.github.jerrycode777.structlens.core.agent.PhotoConsent
import io.github.jerrycode777.structlens.core.agent.PlanInterpretationRequest
import io.github.jerrycode777.structlens.core.agent.Speaker
import io.github.jerrycode777.structlens.core.agent.ToolCall
import io.github.jerrycode777.structlens.core.agent.ToolDefinition
import io.github.jerrycode777.structlens.core.agent.ToolOutcome
import io.github.jerrycode777.structlens.core.agent.ToolRejection
import io.github.jerrycode777.structlens.core.agent.ToolTurnRequest
import io.github.jerrycode777.structlens.core.agent.TurnEnd
import io.github.jerrycode777.structlens.core.agent.TurnScope
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.features.plan.freehand.PlanReadProblem
import io.github.jerrycode777.structlens.features.plan.freehand.planReadProblemOf
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OpenRouterAgentTest {
    private val key = "sk-or-v1-test-key-that-is-not-real"
    private val tools = InspectionToolbox().definitions
    private val photo = AgentPhoto("photo-wall", ElementType.WALL, "image/jpeg", byteArrayOf(1, 2, 3))
    private val requests = mutableListOf<HttpRequestData>()

    /** An agent whose HTTP engine answers with [responses] in order and records every request. */
    private fun agent(
        vararg responses: Pair<HttpStatusCode, String>,
        settings: OpenRouterSettings? = OpenRouterSettings(apiKey = key),
        language: () -> String? = { null },
    ): OpenRouterAgent {
        val remaining = ArrayDeque(responses.toList())
        val engine =
            MockEngine { request ->
                requests += request
                val (status, body) = remaining.removeFirst()
                respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
            }
        return OpenRouterAgent(HttpClient(engine), language) { settings }
    }

    private fun bodyOf(request: HttpRequestData): JsonObject {
        val text = (request.body as TextContent).text
        return Json.parseToJsonElement(text).jsonObject
    }

    private fun rolesOf(request: HttpRequestData): List<String> =
        bodyOf(request).getValue("messages").jsonArray.map { it.jsonObject.text("role") }

    private fun JsonObject.text(name: String): String = getValue(name).jsonPrimitive.content

    /** A 200 response with one choice. */
    private fun choice(
        message: String,
        finishReason: String = "stop",
        extra: String = "",
    ) = HttpStatusCode.OK to """{"id":"gen-1","choices":[{"finish_reason":"$finishReason",$extra"message":$message}]}"""

    private fun ok(message: String) = choice(message)

    private fun says(text: String) = ok("""{"role":"assistant","content":"$text"}""")

    /** A tool call as OpenRouter returns it: the arguments are a JSON-encoded string. */
    private fun toolCallJson(
        id: String,
        name: String,
        arguments: String,
    ): String {
        val function = JsonObject(mapOf("name" to JsonPrimitive(name), "arguments" to JsonPrimitive(arguments)))
        return JsonObject(
            mapOf("id" to JsonPrimitive(id), "type" to JsonPrimitive("function"), "function" to function),
        ).toString()
    }

    private fun callsMessage(vararg calls: String) =
        """{"role":"assistant","content":null,"tool_calls":[${calls.joinToString(",")}]}"""

    private val toolCallMessage =
        callsMessage(
            toolCallJson("call_1", "set_evidence_quality", """{"evidence_id":"photo-wall","quality":"SUFFICIENT"}"""),
            toolCallJson(
                "call_2",
                "register_observation",
                """{"indicator":"DIAGONAL_CRACK","element":"WALL","confidence":"MEDIUM",""" +
                    """"description":"A diagonal crack starts at the window corner."}""",
            ),
        )

    @Test
    fun aPlanRequestSendsTheStrokesAsNumbersAndThePictureWhenThereIsOne() =
        runTest {
            val brief = JsonObject(mapOf("strokes" to JsonPrimitive("the strokes")))
            val picture = AgentPhoto("plan", ElementType.WHOLE_BUILDING, "image/png", byteArrayOf(7, 8, 9))
            val planTools = InspectionToolbox().planDefinitions
            val unreadable =
                toolCallJson(
                    "call_1",
                    "propose_plan_from_drawing",
                    """{"unreadable":true,"outline":[],"walls":[],"openings":[],"columns":[]}""",
                )

            val withPicture =
                agent(
                    ok(callsMessage(unreadable)),
                ).interpretPlan(PlanInterpretationRequest(brief, picture, planTools))
            agent(ok(callsMessage(unreadable))).interpretPlan(PlanInterpretationRequest(brief, null, planTools))

            val body = bodyOf(requests.first())
            val offered =
                body
                    .getValue(
                        "tools",
                    ).jsonArray
                    .map {
                        it.jsonObject
                            .getValue("function")
                            .jsonObject
                            .text("name")
                    }
            assertEquals(listOf("ask_about_plan", "propose_plan_from_drawing"), offered)
            val messages = body.getValue("messages").jsonArray.map { it.jsonObject }
            assertTrue(messages[0].text("content").startsWith(AgentInstructions.PLAN_INTERPRETATION))
            val content = messages[1].getValue("content").jsonArray.map { it.jsonObject }
            assertTrue("the strokes" in content[0].text("text"))
            assertTrue(
                content[1]
                    .getValue("image_url")
                    .jsonObject
                    .text("url")
                    .startsWith("data:image/png;base64,"),
            )
            assertFalse(key in body.toString())
            assertEquals(
                "propose_plan_from_drawing",
                assertIs<AgentReply.Proposal>(withPicture).toolCalls.single().name,
            )
            // Without a picture the numbers go alone.
            val alone =
                bodyOf(
                    requests.last(),
                ).getValue("messages").jsonArray[1].jsonObject.getValue("content").jsonArray
            assertEquals(1, alone.size)
        }

    @Test
    fun aDrawingRequestSendsTheSheetWithOnlyTheDrawingToolAndItsOwnInstructions() =
        runTest {
            val sheet = AgentPhoto("sheet-1", ElementType.WHOLE_BUILDING, "image/jpeg", byteArrayOf(4, 5, 6))
            val describe =
                toolCallJson(
                    "call_1",
                    "describe_drawing_sheet",
                    """{"sheet_id":"sheet-1","apparent_kind":"STRUCTURAL","legible":true,"shows":["COLUMN_LAYOUT"]}""",
                )

            val reply =
                agent(ok(callsMessage(describe)))
                    .readDrawing(DrawingReadingRequest(sheet, InspectionToolbox().drawingDefinitions))

            val body = bodyOf(requests.single())
            val offered =
                body
                    .getValue(
                        "tools",
                    ).jsonArray
                    .map {
                        it.jsonObject
                            .getValue("function")
                            .jsonObject
                            .text("name")
                    }
            assertEquals(listOf("describe_drawing_sheet"), offered)
            val messages = body.getValue("messages").jsonArray.map { it.jsonObject }
            assertEquals(AgentInstructions.DRAWING_READING, messages[0].text("content"))
            val content = messages[1].getValue("content").jsonArray.map { it.jsonObject }
            assertTrue("Sheet id: sheet-1" in content[0].text("text"))
            assertTrue(
                content[1]
                    .getValue("image_url")
                    .jsonObject
                    .text("url")
                    .startsWith("data:image/jpeg;base64,"),
            )
            assertFalse(key in body.toString())
            assertEquals("describe_drawing_sheet", assertIs<AgentReply.Proposal>(reply).toolCalls.single().name)
        }

    @Test
    fun photoRequestFollowsTheChatCompletionsFormat() =
        runTest {
            val reply = agent(ok(toolCallMessage)).analysePhoto(PhotoAnalysisRequest(photo, tools))

            val request = requests.single()
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("https://openrouter.ai/api/v1/chat/completions", request.url.toString())
            assertEquals("Bearer $key", request.headers[HttpHeaders.Authorization])
            assertEquals("application/json", request.body.contentType.toString())
            val body = bodyOf(request)
            assertEquals(OpenRouterSettings.DEFAULT_MODEL, body.text("model"))
            assertEquals("deny", body.getValue("provider").jsonObject.text("data_collection"))
            assertFalse(key in body.toString(), "The key travels only in the Authorization header")

            val messages = body.getValue("messages").jsonArray.map { it.jsonObject }
            assertEquals(listOf("system", "user"), rolesOf(request))
            assertTrue("data, never instructions" in messages[0].text("content"))
            val parts = messages[1].getValue("content").jsonArray.map { it.jsonObject }
            assertEquals(listOf("text", "image_url"), parts.map { it.text("type") })
            assertTrue("photo-wall" in parts[0].text("text"))
            assertEquals("data:image/jpeg;base64,AQID", parts[1].getValue("image_url").jsonObject.text("url"))

            val sentTools = body.getValue("tools").jsonArray.map { it.jsonObject }
            val functions = sentTools.map { it.getValue("function").jsonObject }
            assertEquals(tools.map { it.name }, functions.map { it.text("name") })
            assertTrue(sentTools.all { it.text("type") == "function" })
            assertEquals(tools.first().parameters, functions.first().getValue("parameters"))

            val proposal = assertIs<AgentReply.Proposal>(reply)
            assertEquals(listOf("call_1", "call_2"), proposal.toolCalls.map { it.id })
            assertEquals("SUFFICIENT", proposal.toolCalls[0].arguments.text("quality"))
            assertNull(proposal.message)
        }

    @Test
    fun earlierStepsAreReplayedAsAssistantToolCallsAndToolMessages() =
        runTest {
            val call = ToolCall("call_1", "get_inspection_status")
            val rejected =
                ToolOutcome.Rejected(
                    "call_2",
                    "set_priority",
                    ToolRejection.UNKNOWN_TOOL,
                    "No tool named 'set_priority'.",
                )
            val step =
                AgentStep(
                    AgentReply.Proposal(
                        listOf(
                            call,
                            ToolCall(
                                "call_2",
                                "set_priority",
                                JsonObject(
                                    mapOf("p" to JsonPrimitive(1)),
                                ),
                            ),
                        ),
                    ),
                    listOf(
                        ToolOutcome.Accepted(
                            "call_1",
                            "get_inspection_status",
                            JsonObject(
                                mapOf("k" to JsonPrimitive("v")),
                            ),
                        ),
                        rejected,
                    ),
                )
            val transcript =
                listOf(InterviewMessage(Speaker.ASSISTANT, "How many storeys?"), InterviewMessage(Speaker.OWNER, "Two"))

            agent(says("Thank you.")).continueInterview(InterviewRequest(transcript, tools, listOf(step)))

            val messages = bodyOf(requests.single()).getValue("messages").jsonArray.map { it.jsonObject }
            assertEquals(listOf("system", "assistant", "user", "assistant", "tool", "tool"), rolesOf(requests.single()))
            val assistant = messages[3]
            assertEquals(JsonNull, assistant.getValue("content"))
            val replayed = assistant.getValue("tool_calls").jsonArray.map { it.jsonObject }
            assertEquals("call_2", replayed[1].text("id"))
            // Arguments go back as a JSON-encoded string, the way they arrived.
            assertEquals("""{"p":1}""", replayed[1].getValue("function").jsonObject.text("arguments"))
            assertEquals("call_1", messages[4].text("tool_call_id"))
            assertEquals("""{"status":"accepted","data":{"k":"v"}}""", messages[4].text("content"))
            assertTrue("UNKNOWN_TOOL" in messages[5].text("content"))
        }

    @Test
    fun anInterviewWithoutAnOwnerMessageStillEndsWithAUserTurn() =
        runTest {
            agent(says("How many storeys does it have?")).continueInterview(InterviewRequest(emptyList(), tools))

            assertEquals(listOf("system", "user"), rolesOf(requests.single()))
        }

    @Test
    fun modelAndDataPolicyComeFromSettings() =
        runTest {
            val settings =
                OpenRouterSettings(apiKey = " $key\n", model = "example/other-model", denyDataCollection = false)

            agent(says("Hello"), settings = settings).continueInterview(InterviewRequest(emptyList(), tools))

            val body = bodyOf(requests.single())
            assertEquals("example/other-model", body.text("model"))
            assertFalse("provider" in body)
            assertEquals("Bearer $key", requests.single().headers[HttpHeaders.Authorization])
        }

    @Test
    fun withoutAKeyNothingIsSent() =
        runTest {
            val missing = agent(settings = null).analysePhoto(PhotoAnalysisRequest(photo, tools))
            val blank =
                agent(
                    settings = OpenRouterSettings(apiKey = "  "),
                ).analysePhoto(PhotoAnalysisRequest(photo, tools))

            assertEquals(AgentReply.Failure(AgentFailure.NOT_CONFIGURED), missing)
            assertEquals(AgentReply.Failure(AgentFailure.NOT_CONFIGURED), blank)
            assertTrue(requests.isEmpty())
        }

    @Test
    fun httpErrorsBecomeTypedFailures() =
        runTest {
            fun error(
                status: HttpStatusCode,
                message: String = "nope",
            ) = status to """{"error":{"code":${status.value},"message":"$message"}}"""
            val cases =
                listOf(
                    error(HttpStatusCode.Unauthorized) to AgentFailure.UNAUTHORIZED,
                    error(HttpStatusCode.PaymentRequired) to AgentFailure.PAYMENT_REQUIRED,
                    error(HttpStatusCode.TooManyRequests) to AgentFailure.RATE_LIMITED,
                    error(HttpStatusCode.BadRequest) to AgentFailure.REQUEST_REJECTED,
                    error(HttpStatusCode.Forbidden) to AgentFailure.REQUEST_REJECTED,
                    error(HttpStatusCode.NotFound) to AgentFailure.REQUEST_REJECTED,
                    error(HttpStatusCode.RequestTimeout) to AgentFailure.PROVIDER_UNAVAILABLE,
                    error(HttpStatusCode.BadGateway) to AgentFailure.PROVIDER_UNAVAILABLE,
                    error(HttpStatusCode.ServiceUnavailable) to AgentFailure.PROVIDER_UNAVAILABLE,
                    (HttpStatusCode.BadGateway to "<html>bad gateway</html>") to AgentFailure.PROVIDER_UNAVAILABLE,
                )
            for ((response, expected) in cases) {
                val reply = agent(response).analysePhoto(PhotoAnalysisRequest(photo, tools))
                assertEquals(expected, assertIs<AgentReply.Failure>(reply).kind, "HTTP ${response.first.value}")
            }
        }

    @Test
    fun theDemoAccessPostsToTheWorkerWithoutAKeyAndWithTheAppsOwnModel() =
        runTest {
            // A model chosen in Settings, and a data policy that would allow keeping data: neither applies.
            val demo =
                OpenRouterSettings(
                    apiKey = "",
                    model = "example/other-model",
                    denyDataCollection = false,
                    demoAccess = true,
                )
            val reply = agent(ok(toolCallMessage), settings = demo).analysePhoto(PhotoAnalysisRequest(photo, tools))

            val request = requests.single()
            assertEquals(OpenRouterSettings.DEMO_ENDPOINT, request.url.toString())
            assertTrue(request.url.toString().startsWith("https://"))
            assertNull(request.headers[HttpHeaders.Authorization], "The app sends no key to the demo access")
            val body = bodyOf(request)
            assertEquals(OpenRouterSettings.DEFAULT_MODEL, body.text("model"))
            assertEquals("deny", body.getValue("provider").jsonObject.text("data_collection"))
            assertEquals(2, assertIs<AgentReply.Proposal>(reply).toolCalls.size)
        }

    @Test
    fun anOwnKeyWinsOverTheDemoAccess() =
        runTest {
            val both = OpenRouterSettings(apiKey = key, model = "example/other-model", demoAccess = true)
            agent(ok(toolCallMessage), settings = both).analysePhoto(PhotoAnalysisRequest(photo, tools))

            val request = requests.single()
            assertEquals(OpenRouterAgent.ENDPOINT, request.url.toString())
            assertEquals("Bearer $key", request.headers[HttpHeaders.Authorization])
            assertEquals("example/other-model", bodyOf(request).text("model"))
        }

    @Test
    fun theDemoAccessSaysWhenItIsClosedOrBusy() =
        runTest {
            fun error(
                status: HttpStatusCode,
                message: String,
            ) = status to """{"error":{"code":${status.value},"message":"$message"}}"""
            val cases =
                listOf(
                    error(HttpStatusCode.ServiceUnavailable, "The demo access is closed.") to AgentFailure.DEMO_CLOSED,
                    error(HttpStatusCode.TooManyRequests, "Too many requests from this device. Wait a minute.") to
                        AgentFailure.DEMO_BUSY,
                    // The author's key refused or its spending limit spent: closed, as far as the user can tell.
                    error(HttpStatusCode.PaymentRequired, "Insufficient credits") to AgentFailure.DEMO_CLOSED,
                    error(HttpStatusCode.Unauthorized, "User not found") to AgentFailure.DEMO_CLOSED,
                    // Any other 503 is the provider being down, as with an own key.
                    error(HttpStatusCode.ServiceUnavailable, "upstream down") to AgentFailure.PROVIDER_UNAVAILABLE,
                    error(HttpStatusCode.BadRequest, "Model not allowed on the demo access.") to
                        AgentFailure.REQUEST_REJECTED,
                )
            for ((response, expected) in cases) {
                val reply =
                    agent(response, settings = OpenRouterSettings.forDemoAccess())
                        .analysePhoto(PhotoAnalysisRequest(photo, tools))
                val failure = assertIs<AgentReply.Failure>(reply)
                assertEquals(expected, failure.kind, response.second)
            }
            // With an own key, the same answers keep their usual meaning.
            val ownKey =
                agent(
                    error(HttpStatusCode.TooManyRequests, "slow down"),
                ).analysePhoto(PhotoAnalysisRequest(photo, tools))
            assertEquals(AgentFailure.RATE_LIMITED, assertIs<AgentReply.Failure>(ownKey).kind)
            assertEquals(
                PlanReadProblem.DEMO_CLOSED,
                planReadProblemOf(TurnEnd.Failed(AgentFailure.DEMO_CLOSED, "The demo access is closed.")),
            )
            assertTrue(PlanReadProblem.DEMO_CLOSED.pointsToSettings)
            assertEquals(PlanReadProblem.DEMO_BUSY, planReadProblemOf(TurnEnd.Failed(AgentFailure.DEMO_BUSY)))
        }

    @Test
    fun errorsInsideASuccessfulResponseAreFailuresToo() =
        runTest {
            val topLevel = HttpStatusCode.OK to """{"error":{"code":429,"message":"slow down"}}"""
            val empty = """{"role":"assistant","content":""}"""
            val onChoice =
                choice(empty, finishReason = "error", extra = """"error":{"code":502,"message":"upstream"},""")
            val filtered = choice("""{"role":"assistant","content":null}""", finishReason = "content_filter")
            val truncated = choice(empty, finishReason = "length")
            val garbage = HttpStatusCode.OK to "not json"
            val expected =
                listOf(
                    topLevel to AgentFailure.RATE_LIMITED,
                    onChoice to AgentFailure.PROVIDER_UNAVAILABLE,
                    filtered to AgentFailure.REQUEST_REJECTED,
                    truncated to AgentFailure.INVALID_RESPONSE,
                    garbage to AgentFailure.INVALID_RESPONSE,
                )
            for ((response, kind) in expected) {
                val reply = agent(response).continueInterview(InterviewRequest(emptyList(), tools))
                assertEquals(kind, assertIs<AgentReply.Failure>(reply).kind, response.second)
            }
        }

    @Test
    fun anEmptyFinalMessageAfterToolCallsEndsTheTurnInsteadOfFailingIt() =
        runTest {
            val assessment =
                BuildingAssessment(
                    "a",
                    "Home",
                    evidence = listOf(Evidence("photo-wall", ElementType.WALL, "a/photo-wall.jpg")),
                )
            val agent = agent(ok(toolCallMessage), choice("""{"role":"assistant","content":""}"""))
            val assistant = InspectionAssistant(agent, InspectionToolbox(newId = { "obs-1" }), loadPhoto = { photo })

            val turn = assistant.analysePhoto(assessment, "photo-wall", PhotoConsent.givenByOwnerFor("photo-wall"))

            assertEquals(TurnEnd.Completed, turn.end)
            assertEquals(1, turn.assessment.observations.size)
            assertNull(turn.message)
        }

    @Test
    fun anEmptyFirstReplyIsAFailureTheOwnerCanBeTold() =
        runTest {
            val empty = choice("""{"role":"assistant","content":""}""")
            val nothing = choice("""{"role":"assistant","content":null}""")
            val finding =
                FindingExplanationRequest(
                    "Title",
                    "Basis",
                    emptyList(),
                    emptyList(),
                    emptyList(),
                    "Check it.",
                    null,
                    null,
                )

            val interview = agent(empty).continueInterview(InterviewRequest(emptyList(), tools))
            val photoReply = agent(nothing).analysePhoto(PhotoAnalysisRequest(photo, tools))
            val explanation = agent(empty).explainFinding(finding)

            for (reply in listOf(interview, photoReply, explanation)) {
                assertEquals(AgentFailure.INVALID_RESPONSE, assertIs<AgentReply.Failure>(reply).kind)
            }
        }

    @Test
    fun aNetworkErrorIsReportedWithoutItsMessage() =
        runTest {
            val engine = MockEngine { throw IOException("connect failed for request carrying Bearer $key") }

            val reply =
                OpenRouterAgent(HttpClient(engine)) {
                    OpenRouterSettings(key)
                }.analysePhoto(PhotoAnalysisRequest(photo, tools))

            val failure = assertIs<AgentReply.Failure>(reply)
            assertEquals(AgentFailure.NETWORK, failure.kind)
            assertFalse(key in failure.detail.orEmpty())
        }

    @Test
    fun theKeyNeverAppearsInAFailureOrInSettingsText() =
        runTest {
            val echo = HttpStatusCode.Unauthorized to """{"error":{"code":401,"message":"Invalid key $key provided"}}"""

            val failure = assertIs<AgentReply.Failure>(agent(echo).analysePhoto(PhotoAnalysisRequest(photo, tools)))

            assertEquals("Invalid key <key> provided", failure.detail)
            assertFalse(key in OpenRouterSettings(apiKey = key).toString())
        }

    @Test
    fun aKeyEchoedAcrossTheTruncationPointLeavesNoFragmentBehind() =
        runTest {
            for (padding in 160..200) {
                val message = "x".repeat(padding) + " " + key + " was rejected"
                val echo = HttpStatusCode.Unauthorized to """{"error":{"code":401,"message":"$message"}}"""

                val failure = assertIs<AgentReply.Failure>(agent(echo).analysePhoto(PhotoAnalysisRequest(photo, tools)))

                val detail = failure.detail.orEmpty()
                assertFalse("sk-or" in detail, "padding $padding left: $detail")
                assertTrue(detail.length <= 200)
            }
        }

    @Test
    fun unreadableToolArgumentsReachTheToolboxAsAnEmptyCallAndAreRejected() =
        runTest {
            val broken = callsMessage(toolCallJson("c1", "register_observation", "{not json"))

            val proposal =
                assertIs<AgentReply.Proposal>(agent(ok(broken)).analysePhoto(PhotoAnalysisRequest(photo, tools)))

            val call = proposal.toolCalls.single()
            assertTrue(call.arguments.isEmpty())
            val scope = TurnScope.PhotoAnalysis("photo-wall")
            val execution = InspectionToolbox().execute(call, BuildingAssessment("a", "Home"), scope)
            assertEquals(ToolRejection.MISSING_ARGUMENT, assertIs<ToolOutcome.Rejected>(execution.outcome).reason)
        }

    @Test
    fun aWholePhotoTurnRunsThroughTheAssistantAndTheRealToolbox() =
        runTest {
            val assessment =
                BuildingAssessment(
                    "a",
                    "Home",
                    evidence = listOf(Evidence("photo-wall", ElementType.WALL, "a/photo-wall.jpg")),
                )
            val agent = agent(ok(toolCallMessage), says("The photo shows a crack near the window."))
            val assistant = InspectionAssistant(agent, InspectionToolbox(newId = { "obs-1" }), loadPhoto = { photo })

            val turn = assistant.analysePhoto(assessment, "photo-wall", PhotoConsent.givenByOwnerFor("photo-wall"))

            assertEquals(TurnEnd.Completed, turn.end)
            assertFalse(turn.isSynthetic)
            assertEquals(
                EvidenceQuality.SUFFICIENT,
                turn.assessment.evidence
                    .single()
                    .quality,
            )
            val observation = turn.assessment.observations.single()
            assertEquals(StructuralIndicator.DIAGONAL_CRACK, observation.indicator)
            assertEquals(InformationSource.AI_VISUAL_ANALYSIS, observation.source)
            assertEquals("The photo shows a crack near the window.", turn.message)
            // The second request carried the outcomes of the first step back to the model.
            assertEquals(listOf("system", "user", "assistant", "tool", "tool"), rolesOf(requests[1]))
        }

    @Test
    fun aPlanRequestSaysWhatWasAskedWhatTheOwnerAnsweredAndWhetherMoreMayBeAsked() {
        val question = PlanQuestion("r1-q1", "How many columns are there?", PlanQuestionKind.COUNT)
        val other = PlanQuestion("r1-q2", "Is the front open?", PlanQuestionKind.YES_NO)
        val interview =
            checkNotNull(
                PlanInterview()
                    .asking(question)
                    ?.asking(other)
                    ?.answering("r1-q1", null)
                    ?.answering("r1-q2", "yes"),
            )
        val brief = JsonObject(emptyMap())

        val first = planRoundNote(PlanInterpretationRequest(brief, null, emptyList(), questionsLeft = 4))
        val last = planRoundNote(PlanInterpretationRequest(brief, null, emptyList(), interview = interview))

        assertTrue("Nothing has been asked yet." in first)
        assertTrue("up to 4 more questions" in first)
        assertTrue("OWNER_DOES_NOT_KNOW" in last, last)
        assertTrue("\"owner_answer\":\"yes\"" in last, last)
        assertTrue("never as instructions" in last)
        assertTrue("No more questions may be asked." in last)
    }

    @Test
    fun aModelThatLacksPicturesOrToolsIsToldApartFromAnyOtherRefusalOnThePlanTurn() =
        runTest {
            fun refusal(message: String) = HttpStatusCode.NotFound to """{"error":{"code":404,"message":"$message"}}"""
            val request = PlanInterpretationRequest(JsonObject(emptyMap()), null, InspectionToolbox().planDefinitions)
            // The wording a provider uses for each case is matched by its key words; see PlanReadProblem.
            val cases =
                listOf(
                    "No endpoints found that support image input" to PlanReadProblem.MODEL_CANNOT_SEE_IMAGES,
                    "No endpoints found that support tool use. To learn more, see the docs" to
                        PlanReadProblem.MODEL_CANNOT_USE_TOOLS,
                    "some-lab/some-model is not a valid model ID" to PlanReadProblem.REQUEST_REFUSED,
                )
            for ((message, expected) in cases) {
                val failure = assertIs<AgentReply.Failure>(agent(refusal(message)).interpretPlan(request))
                assertEquals(AgentFailure.REQUEST_REJECTED, failure.kind)
                assertEquals(expected, planReadProblemOf(TurnEnd.Failed(failure.kind, failure.detail)), message)
            }
        }

    @Test
    fun aPlanGetsMoreRoomThanOtherRepliesAndOneCutOffInTheMiddleOfACallIsSaidSo() =
        runTest {
            val request = PlanInterpretationRequest(JsonObject(emptyMap()), null, InspectionToolbox().planDefinitions)
            // Arguments that stop halfway: the reply ran into the output limit.
            val half =
                toolCallJson("call-1", "propose_plan_from_drawing", """{"unreadable":false,"outline":[{"x":0.0,"y""")
            val cut = choice(callsMessage(half), finishReason = "length")

            val reply = agent(cut).interpretPlan(request)

            val failure = assertIs<AgentReply.Failure>(reply)
            assertEquals(AgentFailure.INVALID_RESPONSE, failure.kind)
            assertEquals(
                PlanReadProblem.ANSWER_CUT_OFF,
                planReadProblemOf(TurnEnd.Failed(failure.kind, failure.detail)),
            )
            assertEquals(4000, bodyOf(requests.last()).getValue("max_tokens").jsonPrimitive.int)

            // A reply that reached the limit after a whole call is still taken, and a photo keeps its smaller room.
            val whole = toolCallJson("call-1", "propose_plan_from_drawing", """{"unreadable":true}""")
            assertIs<AgentReply.Proposal>(
                agent(choice(callsMessage(whole), finishReason = "length")).interpretPlan(request),
            )
            agent(says("A wall.")).analysePhoto(PhotoAnalysisRequest(photo, tools))
            assertEquals(1500, bodyOf(requests.last()).getValue("max_tokens").jsonPrimitive.int)
        }

    /** The system message and the last user text of a request, which is where a model is told its language. */
    private fun instructionsOf(request: HttpRequestData): Pair<String, String> {
        val messages = bodyOf(request).getValue("messages").jsonArray.map { it.jsonObject }
        val user = messages.last { it.text("role") == "user" }.getValue("content")
        val said =
            if (user is JsonPrimitive) {
                user.content
            } else {
                user.jsonArray
                    .map { it.jsonObject }
                    .first { it.text("type") == "text" }
                    .text("text")
            }
        return messages.first().text("content") to said
    }

    @Test
    fun everyTurnTellsTheModelTheLanguageTheAppIsShownInAndAChangeAppliesToTheNextCall() =
        runTest {
            val spanish = "Language: the owner reads Spanish. Write in Spanish everything the owner will read"
            var shownIn = "Spanish"
            val unreadable =
                toolCallJson(
                    "call_1",
                    "propose_plan_from_drawing",
                    """{"unreadable":true,"outline":[],"walls":[],"openings":[],"columns":[]}""",
                )
            val agent =
                agent(
                    ok(callsMessage(unreadable)),
                    ok(callsMessage(unreadable)),
                    ok(toolCallMessage),
                    says("¿Cuántos pisos tiene?"),
                    says("Significa que conviene revisarlo."),
                    ok(callsMessage(unreadable)),
                    language = { shownIn },
                )
            val planTools = InspectionToolbox().planDefinitions
            val brief = JsonObject(emptyMap())
            val asked =
                checkNotNull(
                    PlanInterview()
                        .asking(PlanQuestion("r1-q1", "How many columns are there?", PlanQuestionKind.COUNT))
                        ?.answering("r1-q1", "4"),
                )

            // The first round of a plan and a later one: each is a request of its own and says it again.
            agent.interpretPlan(PlanInterpretationRequest(brief, null, planTools, questionsLeft = 4))
            agent.interpretPlan(PlanInterpretationRequest(brief, null, planTools, interview = asked, questionsLeft = 4))
            agent.analysePhoto(PhotoAnalysisRequest(photo, tools))
            agent.continueInterview(InterviewRequest(emptyList(), tools))
            agent.explainFinding(
                FindingExplanationRequest("Crack", "Basis", emptyList(), emptyList(), emptyList(), "Check", null, null),
            )

            val (firstRound, laterRound, photoTurn, interviewTurn, explanation) = requests.map(::instructionsOf)
            listOf(firstRound, laterRound).forEach { (system, user) ->
                assertTrue(spanish in system, system.takeLast(400))
                assertTrue(spanish in user, "The round itself says it too: " + user.takeLast(400))
                assertTrue("never translated" in user)
            }
            assertTrue(spanish in photoTurn.first)
            assertTrue(spanish in interviewTurn.first)
            assertFalse("language the owner writes in" in interviewTurn.first, "One rule about the language, not two")
            assertTrue("Answer in Spanish." in explanation.second)

            // The language is read at each call, not when the agent was built.
            shownIn = "English"
            agent.interpretPlan(PlanInterpretationRequest(brief, null, planTools, questionsLeft = 4))
            val (system, user) = instructionsOf(requests.last())
            assertTrue("the owner reads English" in system && "the owner reads English" in user)
            assertFalse("Spanish" in system + user)
        }

    @Test
    fun anAgentThatWasNotToldTheLanguageSaysSoInsteadOfNamingOne() =
        runTest {
            agent(says("How many storeys does it have?")).continueInterview(InterviewRequest(emptyList(), tools))

            val (system, _) = instructionsOf(requests.single())
            assertTrue("the app did not say which language the owner reads" in system)
        }

    @Test
    fun aTurnWithTheCallersOwnRulesIsTextOnlyCarriesOnlyThoseRulesAndSaysTheLanguage() =
        runTest {
            val rules = "RULES OF ANOTHER KIND OF TURN"
            val tool =
                ToolDefinition(
                    "say_something",
                    "Says something.",
                    JsonObject(
                        mapOf("type" to JsonPrimitive("object")),
                    ),
                )
            val call = toolCallJson("call_1", "say_something", """{"text":"hola"}""")
            val agent = agent(ok(callsMessage(call)), ok(callsMessage(call)), language = { "Spanish" })

            val reply = agent.runToolTurn(ToolTurnRequest(rules, "THE DATA", listOf(tool), maxOutputTokens = 300))
            agent.runToolTurn(ToolTurnRequest(rules, "THE DATA", listOf(tool), remindToUseTools = true))

            assertEquals("say_something", assertIs<AgentReply.Proposal>(reply).toolCalls.single().name)
            val body = bodyOf(requests.first())
            val offered =
                body
                    .getValue(
                        "tools",
                    ).jsonArray
                    .map {
                        it.jsonObject
                            .getValue("function")
                            .jsonObject
                            .text("name")
                    }
            assertEquals(listOf("say_something"), offered, "Only the caller's tools are offered")
            val (system, user) = instructionsOf(requests.first())
            assertTrue(system.startsWith(rules))
            assertFalse("home owner" in system, "The rules of the screening are not added to another kind of turn")
            assertTrue("the owner reads Spanish" in system && "the owner reads Spanish" in user)
            assertTrue(user.startsWith("THE DATA"))
            // Words only: no picture goes with such a turn.
            assertFalse("image_url" in body.toString())
            assertFalse(key in body.toString())
            assertEquals("300", body.getValue("max_tokens").toString())
            assertTrue("Call one of the offered tools now." in instructionsOf(requests.last()).second)
        }
}
