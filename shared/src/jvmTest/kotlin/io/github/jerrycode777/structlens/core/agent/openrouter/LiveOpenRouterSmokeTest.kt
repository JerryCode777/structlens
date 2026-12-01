package io.github.jerrycode777.structlens.core.agent.openrouter

import io.github.jerrycode777.structlens.core.agent.AgentPhoto
import io.github.jerrycode777.structlens.core.agent.InspectionAssistant
import io.github.jerrycode777.structlens.core.agent.InspectionToolbox
import io.github.jerrycode777.structlens.core.agent.PhotoConsent
import io.github.jerrycode777.structlens.core.agent.ToolOutcome
import io.github.jerrycode777.structlens.core.agent.TurnEnd
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import kotlinx.coroutines.test.runTest
import java.awt.BasicStroke
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * Talks to the real OpenRouter API. It runs only when OPENROUTER_API_KEY is set in the
 * environment and passes without doing anything otherwise, so normal builds never need a key.
 * OPENROUTER_MODEL optionally overrides the default model. The key is never printed.
 *
 * The photos are drawings made here (a wall with a dark diagonal line, and a landscape without any
 * construction), not real buildings. A model may therefore report the wall as out of scope too; the
 * first test prints what it did and accepts either.
 */
class LiveOpenRouterSmokeTest {
    @Test
    fun photoInterviewAndExplanationTurnsWorkAgainstTheRealApi() =
        runTest(timeout = 4.minutes) {
            val key = System.getenv("OPENROUTER_API_KEY")?.takeIf { it.isNotBlank() } ?: return@runTest
            val model =
                System.getenv("OPENROUTER_MODEL")?.takeIf { it.isNotBlank() } ?: OpenRouterSettings.DEFAULT_MODEL
            val http = OpenRouterAgent.createHttpClient()
            val assistant =
                InspectionAssistant(
                    agent = OpenRouterAgent(http) { OpenRouterSettings(apiKey = key, model = model) },
                    toolbox = InspectionToolbox(),
                    loadPhoto = { AgentPhoto(it.id, it.subject, "image/jpeg", drawnWall()) },
                )
            val photo = Evidence("photo-wall", ElementType.WALL, "live/photo-wall.jpg")
            val assessment = BuildingAssessment("live", "Live check", evidence = listOf(photo))

            val photoTurn = assistant.analysePhoto(assessment, "photo-wall", PhotoConsent.givenByOwnerFor("photo-wall"))
            report(
                "photo turn ($model)",
                photoTurn.end,
                photoTurn.outcomes,
                photoTurn.message,
                photoTurn.messageWithheld,
            )
            println("  out of scope: " + photoTurn.photoOutOfScope)
            println(
                "  observations: " +
                    photoTurn.assessment.observations.map { "${it.indicator}/${it.confidence}: ${it.description}" },
            )
            println("  rule engine priority: " + StructuralRuleEngine().evaluate(photoTurn.assessment).overallPriority)
            // Where the model pointed, in fractions of the image. The drawn crack runs from about
            // (0.60, 0.47) down to (0.21, 0.98); how close the answer is has to be judged by reading this.
            val locations = photoTurn.assessment.observations.flatMap { it.locations }
            println("  locations: " + locations.map { it.region })
            assertTrue(locations.all { it.evidenceId == "photo-wall" })

            val interviewTurn =
                assistant.continueInterview(
                    photoTurn.assessment,
                    ownerMessage = "The house has two storeys.",
                    ownerAgreedToShare = true,
                )
            report(
                "interview turn",
                interviewTurn.end,
                interviewTurn.outcomes,
                interviewTurn.message,
                interviewTurn.messageWithheld,
            )
            println("  storeys recorded: " + interviewTurn.assessment.profile.storeys)

            // A read-only explanation of the first finding the rule engine produced, answered in Spanish.
            val finding = StructuralRuleEngine().evaluate(interviewTurn.assessment).findings.first()
            val explanation =
                assistant.explainFinding(
                    interviewTurn.assessment,
                    finding,
                    ownerQuestion = "¿Qué significa esto y qué debería hacer?",
                    ownerAgreedToShare = true,
                    replyLanguage = "Spanish",
                )
            report(
                "explanation of '${finding.title}'",
                explanation.end,
                explanation.outcomes,
                explanation.message,
                explanation.messageWithheld,
            )
            http.close()

            assertEquals(TurnEnd.Completed, photoTurn.end)
            assertNotEquals(
                EvidenceQuality.NOT_REVIEWED,
                photoTurn.assessment.evidence
                    .single()
                    .quality,
            )
            assertEquals(TurnEnd.Completed, interviewTurn.end)
            assertEquals(2, interviewTurn.assessment.profile.storeys)
            assertEquals(TurnEnd.Completed, explanation.end)
            assertNotNull(explanation.message)
            assertTrue(explanation.outcomes.isEmpty(), "No tools are offered while explaining a finding")
            assertEquals(interviewTurn.assessment.observations, explanation.assessment.observations)
            assertEquals(interviewTurn.assessment.profile, explanation.assessment.profile)
        }

    @Test
    fun aPictureWithoutAnyConstructionIsReportedOutOfScopeByTheRealApi() =
        runTest(timeout = 2.minutes) {
            val key = System.getenv("OPENROUTER_API_KEY")?.takeIf { it.isNotBlank() } ?: return@runTest
            val model =
                System.getenv("OPENROUTER_MODEL")?.takeIf { it.isNotBlank() } ?: OpenRouterSettings.DEFAULT_MODEL
            val http = OpenRouterAgent.createHttpClient()
            val assistant =
                InspectionAssistant(
                    agent = OpenRouterAgent(http) { OpenRouterSettings(apiKey = key, model = model) },
                    toolbox = InspectionToolbox(),
                    loadPhoto = { AgentPhoto(it.id, it.subject, "image/jpeg", drawnLandscape()) },
                )
            val photo = Evidence("photo-facade", ElementType.FACADE, "live/photo-facade.jpg")
            val assessment = BuildingAssessment("live", "Live check", evidence = listOf(photo))

            val turn = assistant.analysePhoto(assessment, "photo-facade", PhotoConsent.givenByOwnerFor("photo-facade"))
            http.close()
            report("out-of-scope photo turn ($model)", turn.end, turn.outcomes, turn.message, turn.messageWithheld)
            println("  out of scope: " + turn.photoOutOfScope)

            assertEquals(TurnEnd.Completed, turn.end)
            assertNotNull(turn.photoOutOfScope, "A landscape without any construction is not a home")
            assertTrue(turn.assessment.observations.isEmpty())
            assertEquals(InspectionAssistant.OUT_OF_SCOPE_MESSAGE, turn.message)
        }

    private fun report(
        title: String,
        end: TurnEnd,
        outcomes: List<ToolOutcome>,
        message: String?,
        withheld: Boolean,
    ) {
        println("== $title: $end")
        outcomes.forEach { outcome ->
            val result =
                when (outcome) {
                    is ToolOutcome.Accepted -> "accepted"
                    is ToolOutcome.Rejected -> "REJECTED ${outcome.reason}: ${outcome.detail}"
                }
            println("  ${outcome.toolName} -> $result")
        }
        println("  message${if (withheld) " (withheld)" else ""}: $message")
    }

    private fun drawnWall(): ByteArray {
        val image = BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB)
        val graphics = image.createGraphics()
        graphics.color = Color(214, 205, 190)
        graphics.fillRect(0, 0, 800, 600)
        graphics.color = Color(120, 150, 180)
        graphics.fillRect(480, 120, 180, 160)
        graphics.color = Color(35, 30, 28)
        graphics.stroke = BasicStroke(5f)
        graphics.drawPolyline(intArrayOf(480, 420, 380, 300, 250, 170), intArrayOf(280, 330, 390, 450, 520, 590), 6)
        graphics.dispose()
        return ByteArrayOutputStream().also { ImageIO.write(image, "jpg", it) }.toByteArray()
    }

    private fun drawnLandscape(): ByteArray {
        val image = BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB)
        val graphics = image.createGraphics()
        graphics.color = Color(140, 190, 235)
        graphics.fillRect(0, 0, 800, 600)
        graphics.color = Color(250, 215, 90)
        graphics.fillOval(600, 60, 110, 110)
        graphics.color = Color(95, 160, 85)
        graphics.fillOval(-200, 380, 800, 500)
        graphics.fillOval(300, 420, 800, 500)
        graphics.dispose()
        return ByteArrayOutputStream().also { ImageIO.write(image, "jpg", it) }.toByteArray()
    }
}
