package io.github.jerrycode777.structlens.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.App
import io.github.jerrycode777.structlens.core.assessment.KNOWN_BUILDING
import io.github.jerrycode777.structlens.core.assessment.fullCoverageEvidence
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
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
 * Things inside the inspection and the findings that could not be reached: each test opens the
 * real app at the width where the way was missing and checks that it is there now.
 */
@OptIn(ExperimentalTestApi::class)
class InspectionActionsUiTest {
    private val dataDirectory =
        Path(SystemTemporaryDirectory, "structlens-reach-${Random.nextLong().toString(16)}", "assessments")

    private fun ComposeUiTest.launch(
        width: Dp,
        language: AppLanguage = AppLanguage.ENGLISH,
    ) {
        setContentIn(language) {
            Box(Modifier.requiredSize(width, HEIGHT)) {
                App(dataDirectory = dataDirectory.toString(), settings = AppSettings(language))
            }
        }
    }

    private fun save(assessment: BuildingAssessment) {
        runTest { FileAssessmentRepository(dataDirectory).save(assessment) }
    }

    private fun saved(): BuildingAssessment =
        buildList { runTest { addAll(FileAssessmentRepository(dataDirectory).loadAll()) } }.single()

    private fun ComposeUiTest.count(matcher: SemanticsMatcher): Int = onAllNodes(matcher).fetchSemanticsNodes().size

    /** Waits for [text], scrolling whatever scrolls until it is composed and on screen. */
    private fun ComposeUiTest.find(
        text: String,
        clickable: Boolean = false,
    ) = run {
        val matcher =
            if (clickable) {
                hasText(
                    text,
                    substring = true,
                ) and hasClickAction()
            } else {
                hasText(text, substring = true)
            }
        waitUntil("\"$text\" to appear", TIMEOUT_MILLIS) {
            repeat(count(hasScrollToNodeAction())) { index ->
                runCatching { onAllNodes(hasScrollToNodeAction())[index].performScrollToNode(matcher) }
            }
            count(matcher) > 0
        }
        onAllNodes(matcher).onFirst().also { node -> runCatching { node.performScrollTo() } }
    }

    private fun ComposeUiTest.tap(text: String) = find(text, clickable = true).performClick()

    /** Presses the back arrow of the screen, scrolling up to it when the list has moved it out of sight. */
    private fun ComposeUiTest.goBack(language: AppLanguage) {
        val back = hasContentDescription(if (language == AppLanguage.ENGLISH) "Back" else "Atrás")
        waitUntil("the back arrow", TIMEOUT_MILLIS) {
            repeat(count(hasScrollToNodeAction())) { index ->
                runCatching { onAllNodes(hasScrollToNodeAction())[index].performScrollToNode(back) }
            }
            count(back) > 0
        }
        onAllNodes(back).onFirst().performClick()
    }

    /** A home with its facts known and a usable photo of every part the plan asks for, one of them with a crack. */
    private val complete =
        BuildingAssessment(
            id = "complete",
            title = "Complete house",
            profile = KNOWN_BUILDING.copy(hasVerticalExpansion = Answer.NO),
            evidence = fullCoverageEvidence().map { it.copy(uri = "complete/${it.id}.jpg") },
            observations =
                listOf(
                    StructuralObservation(
                        id = "o-crack",
                        indicator = StructuralIndicator.DIAGONAL_CRACK,
                        element = ElementType.WALL,
                        description = "A diagonal crack runs from the window corner.",
                        source = InformationSource.AI_VISUAL_ANALYSIS,
                        confidence = EvidenceConfidence.MEDIUM,
                        evidenceIds = listOf("p1"),
                    ),
                ),
        )

    private class Words(
        val myAssessments: String,
        val addAnother: String,
        val yourPhotos: String,
        val planCard: String,
        val quickCard: String,
        val askNext: String,
        val askAboutFinding: String,
        val needsKey: String,
        val openSettings: String,
        val settingsTitle: String,
        val report: String,
        val overallPriority: String,
        val newAssessment: String,
        val photosStep: String,
        val findingsStep: String,
    )

    private val words =
        mapOf(
            AppLanguage.ENGLISH to
                Words(
                    myAssessments = "My assessments",
                    addAnother = "ADD ANOTHER PHOTO",
                    yourPhotos = "YOUR PHOTOS",
                    planCard = "Floor plan sketch (optional)",
                    quickCard = "Tell us two things to complete this",
                    askNext = "Ask me the next question",
                    askAboutFinding = "Ask about this finding",
                    needsKey = "This needs an AI provider key. Add one in Settings to use it.",
                    openSettings = "Open settings",
                    settingsTitle = "Your AI provider key",
                    report = "Report",
                    overallPriority = "OVERALL REVIEW PRIORITY",
                    newAssessment = "New assessment",
                    photosStep = "Photos",
                    findingsStep = "Findings",
                ),
            AppLanguage.SPANISH to
                Words(
                    myAssessments = "Mis evaluaciones",
                    addAnother = "AGREGAR OTRA FOTO",
                    yourPhotos = "TUS FOTOS",
                    planCard = "Boceto de la planta (opcional)",
                    quickCard = "",
                    askNext = "Hazme la siguiente pregunta",
                    askAboutFinding = "Preguntar sobre este hallazgo",
                    needsKey = "Esto necesita una clave de proveedor de IA. Agrega una en Ajustes para usarlo.",
                    openSettings = "",
                    settingsTitle = "",
                    report = "Informe",
                    overallPriority = "PRIORIDAD GENERAL DE REVISIÓN",
                    newAssessment = "",
                    photosStep = "Fotos",
                    findingsStep = "Hallazgos",
                ),
        )

    /** Opens the saved assessment on a phone: the list, then its summary, then the photos step. */
    private fun ComposeUiTest.openInspectionOnAPhone(
        language: AppLanguage,
        title: String,
    ) {
        val w = words.getValue(language)
        launch(NARROW_WIDTH, language)
        tap(w.myAssessments)
        tap(title)
        // Every assessment opens on its summary; the photos are its first step.
        tap(w.photosStep)
    }

    @Test
    fun withEveryPartPhotographedAPhoneStillOffersToAddAPhotoAndToManageTheOnesThere() {
        for (language in AppLanguage.entries) {
            runComposeUiTest {
                save(complete)
                val w = words.getValue(language)
                openInspectionOnAPhone(language, "Complete house")

                find(w.addAnother)
                find(w.yourPhotos)
                find(w.planCard)
            }
        }
    }

    @Test
    fun aPhotoIsRemovedOnlyAfterConfirmingAndWhatWasSeenOnlyInItGoesWithIt() =
        runComposeUiTest {
            save(complete)
            openInspectionOnAPhone(AppLanguage.ENGLISH, "Complete house")
            find("YOUR PHOTOS")

            // The wall photo is the fourth of the seven; cancelling the question keeps everything.
            val wallIndex = complete.evidence.indexOfFirst { it.id == "p1" }
            val remove = hasText("Remove this photo") and hasClickAction()
            waitUntil("the remove buttons", TIMEOUT_MILLIS) { count(remove) == complete.evidence.size }
            onAllNodes(remove)[wallIndex].performScrollTo().performClick()
            find("What was observed only in it will be removed too", clickable = false)
            tap("Cancel")
            waitUntil("the question to close", TIMEOUT_MILLIS) { count(hasText("Yes, remove it")) == 0 }
            assertEquals(complete.evidence, saved().evidence)

            onAllNodes(remove)[wallIndex].performScrollTo().performClick()
            tap("Yes, remove it")
            waitUntil("the photo to be removed", TIMEOUT_MILLIS) { saved().evidence.size == complete.evidence.size - 1 }

            val after = saved()
            assertTrue(after.evidence.none { it.id == "p1" })
            assertTrue(after.observations.isEmpty())
            // The wall is asked for again, as the next photo.
            find("NEXT PHOTO · WALL")
        }

    @Test
    fun beforeAnyPhotoAPhoneOffersMoreThanTheCamera() =
        runComposeUiTest {
            // What is left on screen when the camera was opened and cancelled: an assessment without photos.
            save(BuildingAssessment(id = "empty", title = "Empty house"))
            openInspectionOnAPhone(AppLanguage.ENGLISH, "Empty house")

            find("NEXT PHOTO · FACADE")
            find("Tell us two things to complete this")
            find("Floor plan sketch (optional)")
        }

    @Test
    fun withoutAKeyTheInterviewAndTheAskActionAreShownSwitchedOffWithTheReason() {
        for (language in AppLanguage.entries) {
            runComposeUiTest {
                save(complete)
                val w = words.getValue(language)
                launch(NARROW_WIDTH, language)
                tap(w.myAssessments)
                tap("Complete house")
                tap(w.findingsStep)
                find(w.overallPriority)

                // Findings: the action is there, cannot be pressed, and says why.
                find(w.askAboutFinding)
                assertEquals(0, count(hasText(w.askAboutFinding) and hasClickAction() and isEnabled()))
                assertTrue(count(hasText(w.askAboutFinding) and isNotEnabled()) > 0)
                find(w.needsKey)

                // Inspection: the same for the interview.
                goBack(language)
                tap(w.photosStep)
                waitUntil("the interview control", TIMEOUT_MILLIS) { count(hasText(w.askNext) and isNotEnabled()) == 1 }
                onNode(hasText(w.askNext)).assertIsDisplayed()
                assertTrue(count(hasText(w.needsKey)) > 0)
            }
        }
    }

    @Test
    fun theReportCanBeOpenedFromTheTopOfTheFindingsOnAWindowWithoutARail() {
        for (language in AppLanguage.entries) {
            runComposeUiTest {
                save(complete)
                val w = words.getValue(language)
                // Wide enough for the findings' two panes, too narrow for the app's rail.
                launch(TWO_PANE_WIDTH, language)
                tap(w.myAssessments)
                tap("Complete house")
                tap(w.findingsStep)
                find(w.overallPriority)

                val report = hasText(w.report) and hasClickAction()
                waitUntil("the report button", TIMEOUT_MILLIS) { count(report) > 0 }
                // The first one is in the header, on screen without scrolling.
                onAllNodes(report).onFirst().assertIsDisplayed()
            }
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        val NARROW_WIDTH = 400.dp
        val TWO_PANE_WIDTH = 800.dp
        val HEIGHT = 740.dp
    }
}
