package io.github.jerrycode777.structlens.features.path

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The step bar of a wide window, where every step has a name beside its number. */
@OptIn(ExperimentalTestApi::class)
class StepBarTest {
    @Test
    fun namesAreDrawnCloseBeforeTheyAreDroppedAndNeverGivenLessThanTheirWidestWord() {
        val words = List(6) { 50f }
        val fits = (100..1000 step 4).map { stepBarFit(words, available = it.toFloat()) }
        // As the bar widens: numbers, then names drawn close, then names with room, and never back.
        assertEquals(listOf(StepBarFit.NUMBERS, StepBarFit.TIGHT, StepBarFit.ROOMY), fits.distinct())
        // With names shown, the room is never less than the names alone need.
        assertEquals(StepBarFit.NUMBERS, stepBarFit(words, available = words.sum()))
    }

    @Test
    fun aNameOfSeveralWordsIsFoldedBetweenWordsOnly() {
        assertEquals(listOf(listOf("Findings")), twoLineSplits("Findings"))
        assertEquals(
            listOf(listOf("Place", "and details"), listOf("Place and", "details")),
            twoLineSplits("Place and details"),
        )
    }

    private fun showBar(
        test: ComposeUiTest,
        language: AppLanguage,
        width: Int,
    ) {
        val assessment = BuildingAssessment(id = "a", title = "House")
        val path = assessmentPath(assessment, StructuralRuleEngine().evaluate(assessment))
        test.setContentIn(language) {
            StructLensTheme {
                Box(Modifier.requiredWidth(width.dp)) {
                    StepBar(
                        "House",
                        path,
                        PathStepId.FINDINGS,
                        wide = true,
                        onStep = {},
                        onOverview = {},
                        showNext = true,
                    )
                }
            }
        }
        test.waitForIdle()
    }

    /** Every name on screen, checked: whole words on each line and nothing cut. */
    private fun ComposeUiTest.assertNoNameIsBroken(names: List<String>): Int {
        var shown = 0
        for (name in names) {
            // Unmerged: the text of the name itself, not the step that holds it and its number.
            val nodes = onAllNodes(hasText(name), useUnmergedTree = true).fetchSemanticsNodes()
            for (node in nodes) {
                val layouts = mutableListOf<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
                val layout = layouts.first()
                val lines =
                    (0 until layout.lineCount).map {
                        name
                            .substring(
                                layout.getLineStart(it),
                                layout.getLineEnd(it),
                            ).trim()
                    }
                assertEquals(
                    name.split(' ').size,
                    lines.sumOf { it.split(' ').size },
                    "$name is broken inside a word: $lines",
                )
                assertEquals(false, layout.didOverflowHeight, "$name is cut")
                shown++
            }
        }
        return shown
    }

    @Test
    fun noStepNameIsBrokenInsideAWordAtAnyWidthOfAWideWindow() {
        for (language in AppLanguage.entries) {
            val names = if (language == AppLanguage.SPANISH) SPANISH_NAMES else ENGLISH_NAMES
            // From the window of 840 dp less its rail up to a desktop.
            for (width in listOf(620, 700, 780, 900, 1060, 1300)) {
                runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
                    showBar(this, language, width)
                    val shown = assertNoNameIsBroken(names)
                    if (width >= 700) assertTrue(shown >= 1, "The step on screen keeps its name at $width dp")
                    if (width >= 1060) assertEquals(names.size, shown, "Every name fits at $width dp")
                }
            }
        }
    }

    @Test
    fun aStepShownOnlyByItsNumberIsStillNamedForAScreenReaderAndCanBeChosen() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showBar(this, AppLanguage.SPANISH, 700)

            onNode(hasText("Hallazgos")).assertExists()
            onNode(hasText("Informe")).assertDoesNotExist()
            onNode(hasContentDescription("Informe") and hasClickAction()).assertExists()
        }

    private companion object {
        val ENGLISH_NAMES = listOf("Your drawing", "Your model", "Photos", "Place and details", "Findings", "Report")
        val SPANISH_NAMES = listOf("Tu dibujo", "Tu modelo", "Fotos", "Lugar y detalles", "Hallazgos", "Informe")
    }
}
