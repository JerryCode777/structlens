package io.github.jerrycode777.structlens.features.report

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.PlanDeclarations
import io.github.jerrycode777.structlens.core.assessment.ReportDeclaredLength
import io.github.jerrycode777.structlens.core.assessment.ReportPlanExchange
import io.github.jerrycode777.structlens.core.assessment.planDeclarationsFor
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.LocalizedContent
import java.io.File
import kotlin.test.Test

/**
 * Draws the plan block of the report to PNG files so that it can be looked at: a phone and a wide
 * window, both themes, both languages, with and without lengths that disagree. It runs only when
 * STRUCTLENS_RENDER_DIR names a folder and does nothing otherwise, so normal builds write no files.
 */
class ReportPlanDeclarationsRenderTest {
    @Test
    fun drawThePlanBlockOfTheReport() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        for ((app, language) in listOf(
            AppLanguage.ENGLISH to Language.ENGLISH,
            AppLanguage.SPANISH to Language.SPANISH,
        )) {
            val slope = DemoAssessments.all(language).first { it.id == "demo-slope-and-tank" }
            val demo = checkNotNull(planDeclarationsFor(slope, language))
            val cases = mapOf("demo" to demo, "disagreeing" to demo.withEverything())
            for ((case, declarations) in cases) {
                for ((width, height) in listOf(400 to 620, 1100 to 460)) {
                    for (dark in listOf(false, true)) {
                        val name = "report-plan-$case-${app.tag}-$width-${if (dark) "dark" else "light"}.png"
                        File(folder, name).writeBytes(render(width, height, dark, app, declarations))
                    }
                }
            }
        }
    }

    /** The demo block with an unanswered question, a second length and the sentence about lengths that do not fit. */
    private fun PlanDeclarations.withEverything() =
        copy(
            exchanges =
                exchanges + ReportPlanExchange("Is there a second storey over the whole plan?", "Not answered", true),
            lengths = lengths + ReportDeclaredLength("40 m", "answered for a wall of the plan"),
            disagreement =
                "Two of the declared lengths, 9 m and 40 m, do not fit the proportions of the drawing. One of the " +
                    "numbers may be off, or the drawing may be far from in proportion; neither was preferred, and " +
                    "the plan was given no size.",
        )

    private fun render(
        width: Int,
        height: Int,
        dark: Boolean,
        language: AppLanguage,
        declarations: PlanDeclarations,
    ): ByteArray {
        val scene =
            ImageComposeScene(width * SCALE, height * SCALE, Density(SCALE.toFloat())) {
                LocalizedContent(language) {
                    StructLensTheme(darkTheme = dark) {
                        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                            Box(Modifier.padding(20.dp)) {
                                PlanDeclarationsPanel(declarations)
                            }
                        }
                    }
                }
            }
        try {
            var image = scene.render(0)
            repeat(FRAMES) { frame -> image = scene.render((frame + 1) * FRAME_NANOS) }
            return checkNotNull(image.encodeToData()).bytes
        } finally {
            scene.close()
        }
    }

    private companion object {
        const val SCALE = 2
        const val FRAMES = 4
        const val FRAME_NANOS = 100_000_000L
    }
}
