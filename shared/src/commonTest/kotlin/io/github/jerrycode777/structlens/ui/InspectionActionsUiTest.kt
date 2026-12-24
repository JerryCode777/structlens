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
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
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
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import io.github.jerrycode777.structlens.core.storage.FileAssessmentRepository
import io.github.jerrycode777.structlens.features.inspection.WIDE_FIRST_PHOTO_TAG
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
        tutorialBehind(dataDirectory)
        setContentIn(language) {
            Box(Modifier.requiredSize(width, HEIGHT)) {
                // Without a key, and with nothing sent to the contest demo access.
                App(
                    dataDirectory = dataDirectory.toString(),
                    settings = AppSettings(language),
                    demoAccessByDefault = false,
                )
            }
        }
        enterProfessionalMode()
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
        val findingsStepInBar: String,
        val noKeyLine: String,
        val back: String,
        val nextReport: String,
        val reportHeading: String,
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
                    needsKey =
                        "This needs an AI provider key or the contest demo access. Set one up in Settings to use it.",
                    openSettings = "Open settings",
                    settingsTitle = "Advanced: use your own AI key",
                    report = "Report",
                    overallPriority = "OVERALL REVIEW PRIORITY",
                    newAssessment = "New assessment",
                    photosStep = "Photos",
                    findingsStep = "Findings",
                    findingsStepInBar = "Step 5 of 6 · Findings",
                    noKeyLine = "No AI provider key is saved",
                    back = "Back",
                    nextReport = "Next: Report",
                    reportHeading = "What to verify with a professional",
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
                    needsKey =
                        "Esto necesita una clave de proveedor de IA o el acceso de demostración del concurso. " +
                            "Configura uno en Ajustes para usarlo.",
                    openSettings = "Abrir ajustes",
                    settingsTitle = "Avanzado: usar tu propia clave de IA",
                    report = "Informe",
                    overallPriority = "PRIORIDAD GENERAL DE REVISIÓN",
                    newAssessment = "",
                    photosStep = "Fotos",
                    findingsStep = "Hallazgos",
                    findingsStepInBar = "Paso 5 de 6 · Hallazgos",
                    noKeyLine = "No hay una clave de proveedor de IA guardada",
                    back = "Atrás",
                    nextReport = "Siguiente: Informe",
                    reportHeading = "Qué verificar con un profesional",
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
            runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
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
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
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

    /** What the Photos step holds back until there is a first photo, in both languages. */
    private val afterTheFirstPhoto =
        mapOf(
            AppLanguage.ENGLISH to
                listOf(
                    "STILL NEEDED",
                    "Tell us two things",
                    "Floor plan sketch (optional)",
                    "YOUR PHOTOS",
                    "INTERVIEW",
                    "Ask me the next question",
                    "No AI provider key is saved",
                    "Open settings",
                    "Findings",
                ),
            AppLanguage.SPANISH to
                listOf(
                    "AÚN FALTA",
                    "Cuéntanos dos cosas",
                    "Boceto de la planta (opcional)",
                    "TUS FOTOS",
                    "ENTREVISTA",
                    "Hazme la siguiente pregunta",
                    "No hay una clave de proveedor de IA guardada",
                    "Abrir ajustes",
                    "Hallazgos",
                ),
        )

    @Test
    fun beforeTheFirstPhotoThePhotosStepIsOnlyThePhotoToTake() {
        for (language in AppLanguage.entries) {
            for (width in listOf(NARROW_WIDTH, TWO_PANE_WIDTH, 1000.dp, 1280.dp)) {
                runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
                    save(BuildingAssessment(id = "empty", title = "Empty house"))
                    val english = language == AppLanguage.ENGLISH
                    launch(width, language)
                    tap(words.getValue(language).myAssessments)
                    tap("Empty house")
                    tap(words.getValue(language).photosStep)

                    find(if (english) "Take the first photo" else "Toma la primera foto")
                    find(if (english) "NEXT PHOTO · FACADE" else "PRÓXIMA FOTO · FACHADA")
                    find(if (english) "0 / 7 photos" else "0 / 7 fotos")
                    find(if (english) "After it you will see" else "Después verás")
                    // The test platform has no camera, so choosing a photo is the one button of the card.
                    val choose = hasText(if (english) "Choose a photo" else "Elegir una foto") and hasClickAction()
                    assertEquals(1, count(choose), "$language $width")
                    onNode(choose).assertIsDisplayed()
                    // A wide window gets a wide card with the button beside the words, not a narrow strip
                    // in the middle of the page; a phone keeps the card it had.
                    val wideCards = onAllNodes(hasTestTag(WIDE_FIRST_PHOTO_TAG)).fetchSemanticsNodes()
                    if (width > NARROW_WIDTH) {
                        val card = wideCards.single().boundsInRoot
                        val cardWidth = with(density) { card.width.toDp() }
                        assertTrue(cardWidth >= 640.dp, "$language $width: the card is $cardWidth wide")
                        val button = onNode(choose).fetchSemanticsNode().boundsInRoot
                        val words = onNode(hasText(if (english) "Take the first photo" else "Toma la primera foto"))
                        assertTrue(button.left > words.fetchSemanticsNode().boundsInRoot.right, "$language $width")
                    } else {
                        assertEquals(0, wideCards.size, "$language $width")
                    }
                    // The screen has no header of its own under the step bar.
                    assertEquals(0, count(hasContentDescription(words.getValue(language).back)))
                    // Everything else waits for the first photo. On a narrow window the step bar has no
                    // step names, so the word for the findings appears nowhere either.
                    val waiting =
                        afterTheFirstPhoto.getValue(language).let {
                            if (width ==
                                NARROW_WIDTH
                            ) {
                                it
                            } else {
                                it.dropLast(1)
                            }
                        }
                    for (later in waiting) {
                        assertEquals(0, count(hasText(later, substring = true)), "$language $width: $later")
                    }
                }
            }
        }
    }

    @Test
    fun afterTheFirstPhotoTheRestOfThePhotosStepAppears() {
        for (language in AppLanguage.entries) {
            for (width in listOf(NARROW_WIDTH, TWO_PANE_WIDTH)) {
                runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
                    save(
                        BuildingAssessment(
                            id = "one",
                            title = "One photo house",
                            evidence = listOf(Evidence("p-facade", ElementType.FACADE, "one/p-facade.jpg")),
                        ),
                    )
                    val english = language == AppLanguage.ENGLISH
                    openInspectionOnAPhone(language, "One photo house")

                    find(if (english) "1 / 7 photos" else "1 / 7 fotos")
                    assertEquals(0, count(hasText(if (english) "Take the first photo" else "Toma la primera foto")))
                    for (now in afterTheFirstPhoto.getValue(language).take(4)) find(now)
                    // The two questions are shown; the gallery of examples waits behind its button.
                    find(if (english) "What is it mainly built of?" else "¿De qué está construido principalmente?")
                    find(if (english) "See the examples" else "Ver los ejemplos", clickable = true)
                    assertEquals(
                        0,
                        count(hasText(if (english) "Which one looks like" else "¿Cuál se parece", substring = true)),
                    )
                    // No key: one line says so, and nothing is pinned under the screen for it.
                    find(words.getValue(language).noKeyLine)
                    assertEquals(0, count(hasText(words.getValue(language).askNext)))
                    assertEquals(0, count(hasContentDescription(words.getValue(language).back)))
                }
            }
        }
    }

    @Test
    fun withoutAKeyTheAskActionIsShownSwitchedOffAndThePhotosSayItInOneLine() {
        for (language in AppLanguage.entries) {
            runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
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

                // Photos: one quiet line with the way to Settings, and no switched-off bar under the screen.
                tap(w.findingsStepInBar)
                tap(w.photosStep)
                find(w.noKeyLine)
                assertEquals(0, count(hasText(w.askNext)))
                tap(w.openSettings)
                find(w.settingsTitle)
            }
        }
    }

    @Test
    fun theFindingsLeaveTheWayToTheReportToTheStepThatFollows() {
        for (language in AppLanguage.entries) {
            for (width in listOf(NARROW_WIDTH, TWO_PANE_WIDTH)) {
                runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
                    save(complete)
                    val w = words.getValue(language)
                    launch(width, language)
                    tap(w.myAssessments)
                    tap("Complete house")
                    tap(w.findingsStep)
                    find(w.overallPriority)

                    // No header of their own: no back arrow, no step line, no report button.
                    assertEquals(0, count(hasContentDescription(w.back)), "$language $width")
                    assertEquals(0, count(hasText(w.report) and hasClickAction()), "$language $width")
                    // The one way on is the footer of the path.
                    onNode(hasText(w.nextReport) and hasClickAction()).assertIsDisplayed()
                    tap(w.nextReport)
                    find(w.reportHeading)
                }
            }
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val GUIDE_MILLIS = 2_000L
        val NARROW_WIDTH = 400.dp
        val TWO_PANE_WIDTH = 800.dp
        val HEIGHT = 740.dp
    }
}
