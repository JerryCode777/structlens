package io.github.jerrycode777.structlens.features.report

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.WideLayoutMinWidth
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The tiles that count the findings of each priority at the top of the report. */
@OptIn(ExperimentalTestApi::class)
class ReportTilesTest {
    @Test
    fun asManyTilesGoSideBySideAsFitWhole() {
        assertEquals(4, tilesPerRow(available = 600f, tileNeeds = 100f, gap = 12f, count = 4))
        assertEquals(2, tilesPerRow(available = 400f, tileNeeds = 100f, gap = 12f, count = 4))
        assertEquals(1, tilesPerRow(available = 150f, tileNeeds = 100f, gap = 12f, count = 4))
        // Narrower than one tile there is still one to a row.
        assertEquals(1, tilesPerRow(available = 40f, tileNeeds = 100f, gap = 12f, count = 4))
    }

    @Test
    fun thePictureStandsBesideTheBodyOnlyWhereTheBodyKeepsAReadableWidth() {
        // A window of 1000 dp less its rail: the picture goes under the body.
        assertEquals(false, pictureGoesBesideTheBody(780.dp))
        // A window of 1280 dp less its rail: side by side.
        assertEquals(true, pictureGoesBesideTheBody(1060.dp))
    }

    @Test
    fun noTileLabelIsBrokenInsideAWordFromAPhoneToADesktop() {
        val assessment = BuildingAssessment(id = "a", title = "House")
        val result = StructuralRuleEngine().evaluate(assessment)
        for (language in AppLanguage.entries) {
            val labels = if (language == AppLanguage.SPANISH) SPANISH_LABELS else ENGLISH_LABELS
            // The widths the report itself gets: a phone, and wide windows less their rail.
            for (width in listOf(320, 400, 620, 700, 780, 900, 1080, 1300)) {
                runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
                    setContentIn(language) {
                        StructLensTheme {
                            Box(Modifier.requiredSize(width.dp, 700.dp)) {
                                ReportScreen(
                                    assessment,
                                    result,
                                    wide = width.dp >= WideLayoutMinWidth - RAIL,
                                    onBack = {},
                                )
                            }
                        }
                    }
                    waitForIdle()
                    for (label in labels) {
                        val nodes = onAllNodes(hasText(label), useUnmergedTree = true).fetchSemanticsNodes()
                        assertTrue(nodes.isNotEmpty(), "$label is shown at $width dp")
                        for (node in nodes) {
                            val layouts = mutableListOf<TextLayoutResult>()
                            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
                            val layout = layouts.first()
                            val lines =
                                (0 until layout.lineCount).map {
                                    label.substring(layout.getLineStart(it), layout.getLineEnd(it)).trim()
                                }
                            assertEquals(
                                label.split(' ').size,
                                lines.sumOf { it.split(' ').size },
                                "$label is broken inside a word at $width dp ($language): $lines",
                            )
                        }
                    }
                }
            }
        }
    }

    private companion object {
        /** The rail of destinations a wide window keeps beside every screen. */
        val RAIL = 220.dp
        val ENGLISH_LABELS = listOf("Immediate attention", "High priority", "Investigate further", "Unknown")
        val SPANISH_LABELS = listOf("Atención inmediata", "Prioridad alta", "Investigar más", "Desconocido")
    }
}
