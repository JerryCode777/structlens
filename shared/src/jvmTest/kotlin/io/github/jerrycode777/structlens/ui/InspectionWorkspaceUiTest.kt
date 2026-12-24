package io.github.jerrycode777.structlens.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import io.github.jerrycode777.structlens.App
import io.github.jerrycode777.structlens.core.agent.AgentReply
import io.github.jerrycode777.structlens.core.agent.FindingExplanationRequest
import io.github.jerrycode777.structlens.core.agent.InterviewRequest
import io.github.jerrycode777.structlens.core.agent.PhotoAnalysisRequest
import io.github.jerrycode777.structlens.core.agent.VisionAgent
import io.github.jerrycode777.structlens.core.assessment.KNOWN_BUILDING
import io.github.jerrycode777.structlens.core.assessment.fullCoverageEvidence
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.storage.FileAssessmentRepository
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.AppSettings
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The inspection workspace, which only exists on a window wide enough for the rail, the evidence
 * list, the stage and the interview together. It needs a larger surface than the shared tests
 * have, so it runs on the desktop JVM, at the size of a tablet held sideways.
 */
@OptIn(ExperimentalTestApi::class)
class InspectionWorkspaceUiTest {
    private val dataDirectory =
        Path(SystemTemporaryDirectory, "structlens-workspace-${Random.nextLong().toString(16)}", "assessments")

    private fun save(assessment: BuildingAssessment) {
        runTest { FileAssessmentRepository(dataDirectory).save(assessment) }
    }

    private fun ComposeUiTest.count(matcher: SemanticsMatcher): Int = onAllNodes(matcher).fetchSemanticsNodes().size

    private fun ComposeUiTest.await(matcher: SemanticsMatcher) {
        waitUntil("the workspace to show what is expected", TIMEOUT_MILLIS) { count(matcher) > 0 }
    }

    private fun ComposeUiTest.tap(text: String) {
        val matcher = hasText(text) and hasClickAction()
        await(matcher)
        onAllNodes(matcher).onFirst().performClick()
    }

    /**
     * The app opens on the title of the game; the screening is its professional mode, which begins at
     * the player's real home in the town: Play, and then the home.
     */
    private fun ComposeUiTest.enterProfessionalMode() {
        walkIntoTheRealHome(TIMEOUT_MILLIS)
        // The first visit opens on the guide to professional mode; these tests skip it. The folder is
        // shared by the tests of this class, so only the first one to get here sees it.
        runCatching { waitUntil("the guide", GUIDE_MILLIS) { count(hasTestTag("pro-guide-skip")) > 0 } }
        if (count(hasTestTag("pro-guide-skip")) > 0) onNodeWithTag("pro-guide-skip").performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.openInspection(
        language: AppLanguage,
        title: String,
        agent: VisionAgent? = null,
    ) {
        tutorialBehind(dataDirectory)
        setContentIn(language) {
            App(
                dataDirectory = dataDirectory.toString(),
                settings = AppSettings(language),
                agentOverride = agent,
                // Some of these tests have no agent and no key; nothing may go to the contest demo access.
                demoAccessByDefault = false,
            )
        }
        enterProfessionalMode()
        tap(if (language == AppLanguage.ENGLISH) "My assessments" else "Mis evaluaciones")
        tap(title)
        // Every assessment opens on its summary; the photos are its first step.
        tap(if (language == AppLanguage.ENGLISH) "Photos" else "Fotos")
    }

    private val complete =
        BuildingAssessment(
            id = "complete",
            title = "Complete house",
            profile = KNOWN_BUILDING.copy(hasVerticalExpansion = Answer.NO),
            evidence = fullCoverageEvidence().map { it.copy(uri = "complete/${it.id}.jpg") },
        )

    private val house = hasContentDescription("Sketch of what is known", substring = true)
    private val houseInSpanish = hasContentDescription("Esquema de lo que se sabe", substring = true)

    @Test
    fun theWorkspaceOpensOnTheOverviewAndTheOverviewCanAlwaysBeComeBackTo() =
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT, testTimeout = UI_TEST_TIMEOUT) {
            save(complete)
            openInspection(AppLanguage.ENGLISH, "Complete house")

            // Every part has its photo, and still no photo is selected for the owner: the house,
            // the way to add a photo and the plan card are all on the first view.
            await(hasText("Overview"))
            onNode(hasText("Overview") and isSelectable()).assertIsSelected()
            await(house)
            await(hasText("ADD ANOTHER PHOTO"))
            await(hasText("Floor plan sketch (optional)"))

            // Choosing a photo shows that photo with its own actions instead.
            onAllNodes(hasText("Facade") and isSelectable()).onFirst().performClick()
            await(hasText("Remove this photo"))
            assertEquals(0, count(house))
            assertEquals(0, count(hasText("ADD ANOTHER PHOTO")))

            // And the first row brings everything back.
            onNode(hasText("Overview") and isSelectable()).performClick()
            await(house)
            await(hasText("ADD ANOTHER PHOTO"))
            assertEquals(0, count(hasText("Remove this photo")))
        }

    @Test
    fun theOverviewIsThereInSpanishToo() =
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT, testTimeout = UI_TEST_TIMEOUT) {
            save(complete)
            openInspection(AppLanguage.SPANISH, "Complete house")

            await(hasText("Vista general"))
            onNode(hasText("Vista general") and isSelectable()).assertIsSelected()
            await(houseInSpanish)
            await(hasText("AGREGAR OTRA FOTO"))
            await(hasText("Boceto de la planta (opcional)"))
            assertEquals(0, count(hasText("Overview")))
        }

    @Test
    fun beforeTheFirstPhotoEvenAWideWindowShowsOnlyThePhotoToTake() {
        for (language in AppLanguage.entries) {
            runDesktopComposeUiTest(width = WIDTH, height = HEIGHT, testTimeout = UI_TEST_TIMEOUT) {
                save(BuildingAssessment(id = "empty", title = "Empty house"))
                val english = language == AppLanguage.ENGLISH
                openInspection(language, "Empty house")

                await(hasText(if (english) "Take the first photo" else "Toma la primera foto"))
                await(hasText(if (english) "NEXT PHOTO · FACADE" else "PRÓXIMA FOTO · FACHADA"))
                await(hasText(if (english) "0 / 7 photos" else "0 / 7 fotos"))
                // No evidence list, no interview pane and nothing about a key: there is nothing to list yet.
                for (later in listOf(
                    if (english) "Overview" else "Vista general",
                    if (english) "STILL NEEDED" else "AÚN FALTA",
                    if (english) "INTERVIEW" else "ENTREVISTA",
                    if (english) "Floor plan sketch (optional)" else "Boceto de la planta (opcional)",
                    if (english) "Ask me the next question" else "Hazme la siguiente pregunta",
                    if (english) "Open settings" else "Abrir ajustes",
                )) {
                    assertEquals(0, count(hasText(later, substring = true)), "$language: $later")
                }
            }
        }
    }

    @Test
    fun withAPhotoTheWorkspaceIsBackWithOneQuietLineAboutTheKey() =
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT, testTimeout = UI_TEST_TIMEOUT) {
            save(complete)
            openInspection(AppLanguage.ENGLISH, "Complete house")

            await(hasText("Overview"))
            await(hasText("7 / 7 photos"))
            await(hasText("No AI provider key is saved", substring = true))
            assertEquals(0, count(hasText("Ask me the next question")))
            assertEquals(0, count(hasContentDescription("Back")))
        }

    /** A live provider as far as the app can tell: it is not synthetic, so sending a photo needs the owner's consent. */
    private class LiveAgentDouble : VisionAgent {
        override val isSynthetic: Boolean = false

        override suspend fun analysePhoto(request: PhotoAnalysisRequest): AgentReply = AgentReply.Proposal()

        override suspend fun continueInterview(request: InterviewRequest): AgentReply = AgentReply.Proposal()

        override suspend fun explainFinding(request: FindingExplanationRequest): AgentReply = AgentReply.Proposal()
    }

    @Test
    fun aPhotoWaitingToBeSentIsOfferedDirectlyUnderTheHeader() {
        for (language in AppLanguage.entries) {
            runDesktopComposeUiTest(width = WIDTH, height = HEIGHT, testTimeout = UI_TEST_TIMEOUT) {
                save(
                    BuildingAssessment(
                        id = "waiting",
                        title = "Waiting house",
                        profile = KNOWN_BUILDING,
                        evidence = listOf(Evidence("p-facade", ElementType.FACADE, "waiting/p-facade.jpg")),
                    ),
                )
                openInspection(language, "Waiting house", agent = LiveAgentDouble())

                val send =
                    hasText(
                        if (language ==
                            AppLanguage.ENGLISH
                        ) {
                            "Send this photo for analysis"
                        } else {
                            "Enviar esta foto para análisis"
                        },
                    )
                await(send)
                onNode(send).assertIsDisplayed()
                // Above the house and above the next photo to take, not at the end of the column.
                val sendTop = onNode(send).fetchSemanticsNode().boundsInRoot.top
                val houseTop =
                    onAllNodes(
                        if (language ==
                            AppLanguage.ENGLISH
                        ) {
                            house
                        } else {
                            houseInSpanish
                        },
                    ).onFirst().fetchSemanticsNode().boundsInRoot.top
                assertTrue(sendTop < houseTop, "the consent card is at $sendTop, the house at $houseTop")
            }
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val GUIDE_MILLIS = 2_000L

        /** A tablet held sideways: room for the 220 dp rail and the 1040 dp the workspace needs. */
        const val WIDTH = 1400
        const val HEIGHT = 900
    }
}
