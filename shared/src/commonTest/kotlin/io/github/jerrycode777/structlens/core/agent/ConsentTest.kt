package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.agent.openrouter.OpenRouterAgent
import io.github.jerrycode777.structlens.core.agent.openrouter.OpenRouterSettings
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Nothing is sent to a provider until the owner has agreed for that photo. */
class ConsentTest {
    private val wall = Evidence("photo-wall", ElementType.WALL, "a/photo-wall.jpg")
    private val column = Evidence("photo-column", ElementType.COLUMN, "a/photo-column.jpg")
    private val assessment = BuildingAssessment("a", "Home", evidence = listOf(wall, column))
    private var httpRequests = 0
    private val photosRead = mutableListOf<String>()

    /** The real adapter on a mock engine, so "nothing was sent" means no HTTP request was made. */
    private val liveAssistant =
        InspectionAssistant(
            agent =
                OpenRouterAgent(
                    HttpClient(
                        MockEngine {
                            httpRequests++
                            respond(
                                NOTED_REPLY,
                                HttpStatusCode.OK,
                                headersOf(HttpHeaders.ContentType, "application/json"),
                            )
                        },
                    ),
                ) { OpenRouterSettings(apiKey = "sk-or-v1-not-real") },
            toolbox = InspectionToolbox(),
            loadPhoto = { evidence ->
                photosRead += evidence.id
                AgentPhoto(evidence.id, evidence.subject, "image/jpeg", byteArrayOf(1))
            },
        )

    @Test
    fun withoutConsentThePhotoIsNeitherReadNorSent() =
        runTest {
            val turn = liveAssistant.analysePhoto(assessment, "photo-wall")

            assertEquals(TurnEnd.Failed(AgentFailure.CONSENT_REQUIRED), turn.end)
            assertEquals(assessment, turn.assessment)
            assertEquals(0, httpRequests)
            assertTrue(photosRead.isEmpty())
        }

    @Test
    fun consentForOnePhotoDoesNotCoverAnother() =
        runTest {
            val consentForWall = PhotoConsent.givenByOwnerFor("photo-wall")

            val other = liveAssistant.analysePhoto(assessment, "photo-column", consentForWall)

            assertEquals(TurnEnd.Failed(AgentFailure.CONSENT_REQUIRED), other.end)
            assertEquals(0, httpRequests)
            assertTrue(photosRead.isEmpty())
        }

    @Test
    fun withConsentExactlyThatPhotoIsSent() =
        runTest {
            val turn = liveAssistant.analysePhoto(assessment, "photo-wall", PhotoConsent.givenByOwnerFor("photo-wall"))

            assertEquals(TurnEnd.Completed, turn.end)
            assertEquals(1, httpRequests)
            assertEquals(listOf("photo-wall"), photosRead)
        }

    @Test
    fun interviewAnswersAreSentOnlyAfterTheOwnerAgreed() =
        runTest {
            val refused = liveAssistant.continueInterview(assessment, ownerMessage = "Two storeys")

            assertEquals(TurnEnd.Failed(AgentFailure.CONSENT_REQUIRED), refused.end)
            assertEquals(assessment, refused.assessment)
            assertEquals(0, httpRequests)

            val agreed =
                liveAssistant.continueInterview(
                    assessment,
                    ownerMessage = "Two storeys",
                    ownerAgreedToShare = true,
                )

            assertEquals(TurnEnd.Completed, agreed.end)
            assertEquals(1, httpRequests)
        }

    @Test
    fun theScriptedDemoAgentSendsNothingAndNeedsNoConsent() =
        runTest {
            val demo = InspectionAssistant(ScriptedVisionAgent(), InspectionToolbox(), loadPhoto = { null })

            val turn = demo.continueInterview(assessment, ownerMessage = "Two storeys")

            assertEquals(TurnEnd.Completed, turn.end)
            assertTrue(turn.isSynthetic)
        }
}

private const val NOTED_REPLY =
    """{"choices":[{"finish_reason":"stop","message":{"role":"assistant","content":"Noted."}}]}"""
