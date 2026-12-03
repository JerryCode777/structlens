package io.github.jerrycode777.structlens.features.building

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.building.scene3d.CameraPose
import io.github.jerrycode777.structlens.features.building.scene3d.ModelFrame
import io.github.jerrycode777.structlens.features.building.scene3d.Viewpoint
import io.github.jerrycode777.structlens.features.building.scene3d.buildModelMesh
import io.github.jerrycode777.structlens.features.building.scene3d.levels
import io.github.jerrycode777.structlens.features.building.scene3d.modelSpecOf
import io.github.jerrycode777.structlens.features.building.scene3d.place
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.LocalizedContent
import java.io.File
import kotlin.test.Test

/**
 * Draws the 3D model to PNG files so that it can be looked at: every demo case and a few homes
 * drawn for the purpose, on a tablet lying down and a phone held upright, in both themes and in
 * each view. It runs only when STRUCTLENS_RENDER_DIR names a folder and does nothing otherwise, so
 * normal builds write no files.
 */
class BuildingModelRenderTest {
    private val engine = StructuralRuleEngine()

    private class Shot(
        val name: String,
        val view: () -> ModelViewState,
    )

    private val shots =
        listOf(
            Shot("whole") { ModelViewState() },
            Shot("exploded") { ModelViewState(exploded = true) },
            Shot("cutaway") { ModelViewState(cutAway = true) },
            Shot("structure") { ModelViewState(structureOnly = true) },
            // Half built, as the view looks a moment after it opens.
            Shot("building") { ModelViewState().apply { builtSoFar = 0.55f } },
            // From behind and low down, and from above and close.
            Shot("behind") { ModelViewState().apply { lookFrom(yaw = 3.8f, pitch = 0.16f) } },
            Shot("above") { ModelViewState(cutAway = true).apply { lookFrom(yaw = 0.3f, pitch = 1.1f, zoom = 1.25f) } },
        )

    @Test
    fun drawTheModelOfEveryCaseInEveryView() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        val only = System.getenv("STRUCTLENS_RENDER_ONLY")?.takeIf { it.isNotBlank() }
        val cases =
            ModelFixtures.all + DemoAssessments.all.map { it.id.removePrefix("demo-") to it } +
                ("no-plan" to BuildingAssessment(id = "empty", title = "Home"))
        File(folder, "stats.txt").writeText(cases.joinToString("\n") { (name, assessment) -> stats(name, assessment) })
        for ((name, assessment) in cases) {
            if (only != null && only !in name) continue
            for ((device, width, height) in listOf(Triple("tablet", 1000, 600), Triple("phone", 390, 844))) {
                for (dark in listOf(false, true)) {
                    for (shot in shots) {
                        // Every view of the homes drawn for the purpose; the demo cases whole and exploded.
                        val drawnForThis = ModelFixtures.all.any { it.first == name }
                        if (!drawnForThis && shot.name != "whole" && shot.name != "exploded") continue
                        val file = File(folder, "$name-$device-${if (dark) "dark" else "light"}-${shot.name}.png")
                        file.writeBytes(render(width, height, dark, assessment, shot.view()))
                    }
                }
            }
        }
    }

    /** How large the mesh of a case is and how long projecting one frame of it takes here, for a sense of the cost. */
    private fun stats(
        name: String,
        assessment: BuildingAssessment,
    ): String {
        val built = System.nanoTime()
        val mesh = buildModelMesh(modelSpecOf(assessment))
        val buildMillis = (System.nanoTime() - built) / 1e6
        val frame = ModelFrame(mesh)
        val view = Viewpoint()
        frame.place(1f, 0f, mesh.levels.toFloat())
        var yaw = 0f
        repeat(WARM_UP) {
            view.set(CameraPose(yaw, 0.4f, 40f), 2000f, 1200f)
            frame.update(view)
            yaw += 0.01f
        }
        val started = System.nanoTime()
        repeat(TIMED) {
            view.set(CameraPose(yaw, 0.4f, 40f), 2000f, 1200f)
            frame.update(view)
            yaw += 0.01f
        }
        val micros = (System.nanoTime() - started) / 1e3 / TIMED
        return "$name: ${mesh.polyCount} polygons in ${mesh.layers.size} layers, built in ${buildMillis.toInt()} ms, " +
            "${frame.count} drawn, ${micros.toInt()} µs to project a frame"
    }

    private fun render(
        width: Int,
        height: Int,
        dark: Boolean,
        assessment: BuildingAssessment,
        view: ModelViewState,
    ): ByteArray {
        val result = engine.evaluate(assessment)
        val scene =
            ImageComposeScene(width * SCALE, height * SCALE, Density(SCALE.toFloat())) {
                LocalizedContent(AppLanguage.ENGLISH) {
                    StructLensTheme(darkTheme = dark) {
                        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                            BuildingModel3d(
                                assessment = assessment,
                                result = result,
                                state = view,
                                animated = false,
                                onFullScreenChange = {},
                                onFindingClick = {},
                                onAppearanceChange = {},
                                modifier = Modifier.fillMaxSize(),
                            )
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
        const val WARM_UP = 300
        const val TIMED = 500
    }
}
