package io.github.jerrycode777.structlens.features.game

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.features.building.scene3d.Viewpoint
import io.github.jerrycode777.structlens.features.game.scene3d.GameCamera
import io.github.jerrycode777.structlens.features.game.scene3d.GameMesh
import io.github.jerrycode777.structlens.features.game.scene3d.GamePainter
import io.github.jerrycode777.structlens.features.game.scene3d.buildGameMesh
import io.github.jerrycode777.structlens.features.game.scene3d.buildingScene
import io.github.jerrycode777.structlens.features.game.scene3d.drawWorld
import io.github.jerrycode777.structlens.features.game.scene3d.finishedLookOf
import io.github.jerrycode777.structlens.features.game.scene3d.finishedScene
import io.github.jerrycode777.structlens.features.game.scene3d.finishedSpace
import io.github.jerrycode777.structlens.features.game.scene3d.place
import org.jetbrains.skia.PictureRecorder
import org.jetbrains.skia.Rect
import java.io.File
import kotlin.test.Test

/**
 * How long the 3D view takes to make one frame while it is turned: what the UI thread does on a
 * device (frame the camera, then record the backdrop and every face), recorded and not rasterised, as
 * a display list is. It runs only when STRUCTLENS_RENDER_DIR names a folder, and writes its times there.
 */
class GameView3DSpeedTest {
    @Test
    fun timeTurningTheHeaviestShellAndFinishedBuilding() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        val lines = mutableListOf<String>()
        for (level in BuildingLevels.all) {
            val build = BuildingFixtures.frame(level)
            val shell = buildGameMesh(buildingScene(level, build))
            val space = finishedSpace(level, build, finishedLookOf(level.id), clientLookOf(level.id))
            val finished = buildGameMesh(finishedScene(level, build, space, space.steps))

            fun times(mesh: GameMesh) =
                "paths ${"%.2f".format(
                    perFrame(mesh, true, false),
                )} ms, turning ${"%.2f".format(perFrame(mesh, false, false))}; " +
                    "triangles ${"%.2f".format(
                        perFrame(mesh, true, true),
                    )} ms, turning ${"%.2f".format(perFrame(mesh, false, true))}"
            lines +=
                "${level.id}: shell ${shell.polygons} faces: ${times(
                    shell,
                )} | finished ${finished.polygons} faces: ${times(finished)}"
        }
        File(folder, "game-3d-speed.txt").writeText(lines.joinToString("\n") + "\n")
    }

    private fun perFrame(
        mesh: GameMesh,
        outlines: Boolean,
        triangles: Boolean,
    ): Double {
        val view = Viewpoint()
        val painter = GamePainter()
        val colors = dayColors()
        val size = Size(WIDTH, HEIGHT)
        var yaw = 0f

        fun frame() {
            val recorder = PictureRecorder()
            val canvas = recorder.beginRecording(Rect.makeWH(WIDTH, HEIGHT)).asComposeCanvas()
            CanvasDrawScope().draw(Density(2f), LayoutDirection.Ltr, canvas, size) {
                val camera = GameCamera(yaw = yaw)
                place(view, mesh.scene, camera, WIDTH, HEIGHT)
                drawWorld(view, mesh.scene, camera, colors)
                painter.draw(
                    this,
                    mesh,
                    view,
                    colors,
                    null,
                    { null },
                    emptySet(),
                    outlines = outlines,
                    triangles = triangles,
                )
            }
            recorder.finishRecordingAsPicture().close()
            yaw += 0.03f
        }
        repeat(WARM) { frame() }
        val start = System.nanoTime()
        repeat(FRAMES) { frame() }
        return (System.nanoTime() - start) / 1_000_000.0 / FRAMES
    }

    /** The game's daytime colours, as a composition gives them. */
    private fun dayColors(): GameColors {
        var colors: GameColors? = null
        val scene =
            androidx.compose.ui.ImageComposeScene(1, 1) {
                io.github.jerrycode777.structlens.designsystem.StructLensTheme(darkTheme = false) {
                    colors =
                        gameColors()
                }
            }
        scene.render(0)
        scene.close()
        return checkNotNull(colors)
    }

    private companion object {
        const val WIDTH = 1200f
        const val HEIGHT = 1000f
        const val WARM = 30
        const val FRAMES = 120
    }
}
