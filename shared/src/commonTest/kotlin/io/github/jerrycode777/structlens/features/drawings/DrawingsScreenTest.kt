package io.github.jerrycode777.structlens.features.drawings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.DrawingContent
import io.github.jerrycode777.structlens.core.domain.DrawingKind
import io.github.jerrycode777.structlens.core.domain.DrawingReading
import io.github.jerrycode777.structlens.core.domain.DrawingSheet
import io.github.jerrycode777.structlens.core.evidence.PhotoPicker
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DrawingsScreenTest {
    private val structural =
        DrawingSheet(
            id = "s1",
            uri = "a/s1.jpg",
            kind = DrawingKind.STRUCTURAL,
            note = "Foundation",
            reading =
                DrawingReading(
                    DrawingKind.STRUCTURAL,
                    true,
                    setOf(DrawingContent.COLUMN_LAYOUT, DrawingContent.DIMENSIONS),
                ),
        )
    private val unread = DrawingSheet(id = "s2", uri = "a/s2.jpg")
    private var sheets by mutableStateOf(listOf(structural, unread))
    private val events = mutableListOf<String>()

    private class FakePicker(
        override val canTakePhoto: Boolean,
        private val events: MutableList<String>,
    ) : PhotoPicker {
        override fun pickImage() {
            events += "pick"
        }

        override fun takePhoto() {
            events += "camera"
        }
    }

    private fun ComposeUiTest.show(
        language: AppLanguage = AppLanguage.ENGLISH,
        canRead: Boolean = true,
        sendsToProvider: Boolean = false,
        canTakePhoto: Boolean = true,
        notice: DrawingsNotice? = null,
        readingSheetId: String? = null,
    ) {
        val actions =
            DrawingsActions(
                onKind = { sheet, kind -> events += "kind ${sheet.id} $kind" },
                onNote = { sheet, note -> events += "note ${sheet.id} $note" },
                onRemove = { sheet -> events += "remove ${sheet.id}" },
                onRead = if (canRead) ({ sheet -> events += "read ${sheet.id}" }) else null,
            )
        setContentIn(language) {
            StructLensTheme {
                Box(Modifier.requiredSize(420.dp, 760.dp)) {
                    DrawingsScreen(
                        title = "Home",
                        sheets = sheets,
                        picker = FakePicker(canTakePhoto, events),
                        actions = actions,
                        thumbnailLoader = null,
                        framedLoader = null,
                        showBack = true,
                        onBack = { events += "back" },
                        wide = false,
                        notice = notice,
                        readingSheetId = readingSheetId,
                        sendsToProvider = sendsToProvider,
                    )
                }
            }
        }
    }

    private fun ComposeUiTest.count(matcher: SemanticsMatcher): Int = onAllNodes(matcher).fetchSemanticsNodes().size

    private fun ComposeUiTest.assertShown(vararg texts: String) {
        for (text in texts) assertTrue(count(hasText(text, substring = true)) > 0, "Not shown: $text")
    }

    private fun ComposeUiTest.click(
        text: String,
        index: Int = 0,
    ) {
        onAllNodes(hasText(text) and hasClickAction())[index].performScrollTo().performClick()
        waitForIdle()
    }

    @Test
    fun theScreenSaysWhatDrawingsAreAndThatPdfIsNotAccepted() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()

            assertShown(
                "DRAWINGS",
                "Drawings are documents about the building, not photos of it.",
                "does not compare the building with them",
                "Photograph each sheet flat, whole and in good light, one photo per sheet.",
                "PDF files cannot be added yet.",
                "Sheet 1",
                "Sheet 2",
            )
        }

    @Test
    fun theSameScreenInSpanish() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(language = AppLanguage.SPANISH, sendsToProvider = true)

            assertShown(
                "PLANOS",
                "Los planos son documentos sobre el edificio, no fotos de él.",
                "Todavía no se pueden agregar archivos PDF.",
                "Lámina 1",
                "¿Qué tipo de lámina es?",
                "Estructuras",
                "Parece ser: Estructuras",
                "Muestra: distribución de columnas, cotas",
                "No se leen medidas ni valores, y no se juzga el diseño.",
                "Enviar esta lámina a la IA",
                "La imagen de esta lámina se enviará a la IA para leerla: mediante el acceso de demostración del concurso, o a tu propio proveedor si guardaste una clave.",
                "Fotografiar una lámina",
            )
            click("Quitar", index = 1)
            assertEquals(listOf("remove s2"), events)
        }

    @Test
    fun aSheetIsAddedWithTheCameraOrThePickerWhicheverTheDeviceHas() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            click("Photograph a sheet")
            click("Choose an image")

            assertEquals(listOf("camera", "pick"), events)
        }

    @Test
    fun withoutACameraOnlyThePickerIsOffered() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(canTakePhoto = false)

            assertEquals(0, count(hasText("Photograph a sheet")))
            click("Choose an image")
            assertEquals(listOf("pick"), events)
        }

    @Test
    fun theOwnerChoosesTheKindWritesANoteAndRemovesASheet() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()

            // The second sheet has no kind yet: its "Architectural" pill is the second one on screen.
            click("Architectural", index = 1)
            assertEquals(listOf("kind s2 ARCHITECTURAL"), events)

            onAllNodes(hasSetTextAction())[1].performScrollTo().performTextInput("Ground floor")
            waitUntil("the note to be handed over", 5_000) { events.any { it.startsWith("note s2") } }
            assertEquals("note s2 Ground floor", events.last())

            click("Remove", index = 0)
            assertEquals("remove s1", events.last())
        }

    @Test
    fun aReadingIsShownAsAiVisualAnalysisWithWhatItDoesNotDo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()

            assertShown(
                "AI VISUAL ANALYSIS",
                "Appears to be: Structural",
                "Shows: column layout, dimensions",
                "No sizes or values are read, and the design is not judged.",
            )
            assertEquals(1, count(hasText("AI VISUAL ANALYSIS")), "Only the sheet that was read carries a reading")
        }

    @Test
    fun anIllegibleReadingAsksForTheSheetToBePhotographedAgain() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            sheets = listOf(unread.copy(reading = DrawingReading(DrawingKind.UNKNOWN, isLegible = false)))
            show()

            assertShown("The image could not be read. Photograph the sheet again, flat and in good light.")
            assertEquals(0, count(hasText("Appears to be", substring = true)))
        }

    @Test
    fun askingTheAiIsOfferedOnlyWhenThereIsOneAndSaysWhenItSendsTheImage() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(canRead = true, sendsToProvider = false)
            click("Have the AI look at this sheet", index = 1)
            assertEquals(listOf("read s2"), events)
            assertEquals(0, count(hasText("will be sent to the AI to be read", substring = true)))
        }

    @Test
    fun withoutAnAiThereIsNoButtonToAskIt() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(canRead = false)

            assertEquals(0, count(hasText("Have the AI look at this sheet")))
            assertEquals(0, count(hasText("Send this sheet to the AI")))
            assertEquals(2, count(hasText("Remove")))
        }

    @Test
    fun whileASheetIsBeingReadItSaysSo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(readingSheetId = "s2")

            assertShown("Looking at the sheet…")
        }

    @Test
    fun aRefusedFileIsExplainedWithTheWayToAddTheSheet() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(notice = DrawingsNotice.UnsupportedImage)

            assertShown("That file is not a JPEG, PNG or WebP image. Photograph the sheet instead")
        }

    @Test
    fun tappingASheetOpensItInTheViewerAndBackReturnsToTheList() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()

            onNode(hasContentDescription("Open sheet 2") and hasClickAction()).performScrollTo().performClick()
            waitForIdle()

            assertEquals(1, count(hasTestTag(DRAWING_VIEWER_TAG)))
            assertShown("Sheet 2")
            assertEquals(0, count(hasText("What kind of sheet is it?")))

            onNode(hasContentDescription("Back")).performClick()
            waitForIdle()
            assertEquals(0, count(hasTestTag(DRAWING_VIEWER_TAG)))
            assertShown("What kind of sheet is it?")
            assertTrue("back" !in events, "Leaving the viewer does not leave the screen")
        }
}
