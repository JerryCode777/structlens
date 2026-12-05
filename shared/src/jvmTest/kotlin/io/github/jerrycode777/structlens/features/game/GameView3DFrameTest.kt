package io.github.jerrycode777.structlens.features.game

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.building.scene3d.Viewpoint
import io.github.jerrycode777.structlens.features.game.scene3d.GameCamera
import io.github.jerrycode777.structlens.features.game.scene3d.GamePainter
import io.github.jerrycode777.structlens.features.game.scene3d.buildGameMesh
import io.github.jerrycode777.structlens.features.game.scene3d.drawWorld
import io.github.jerrycode777.structlens.features.game.scene3d.finishedLookOf
import io.github.jerrycode777.structlens.features.game.scene3d.finishedScene
import io.github.jerrycode777.structlens.features.game.scene3d.finishedSpace
import io.github.jerrycode777.structlens.features.game.scene3d.place
import org.jetbrains.skia.PictureRecorder
import org.jetbrains.skia.Rect
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A frame of the 3D view of the heaviest finished building, as a drag makes them: handed to the canvas
 * as one list of triangles, and made well within a frame's time. The time allowed is many times what
 * this takes on a laptop, so only a real slowdown trips it.
 */
class GameView3DFrameTest {
    @Test
    fun aFrameOfTheHeaviestFinishedBuildingIsOneCallAndQuick() {
        var colors: GameColors? = null
        ImageComposeScene(1, 1) { StructLensTheme(darkTheme = false) { colors = gameColors() } }.apply {
            render(0)
            close()
        }
        val day = checkNotNull(colors)
        val heaviest =
            BuildingLevels.all
                .map { level ->
                    val build = BuildingFixtures.frame(level)
                    val space = finishedSpace(level, build, finishedLookOf(level.id), clientLookOf(level.id))
                    buildGameMesh(finishedScene(level, build, space, space.steps))
                }.maxBy { it.polygons }
        val view = Viewpoint()
        val painter = GamePainter()
        var yaw = 0f

        fun frame() {
            val recorder = PictureRecorder()
            val canvas = recorder.beginRecording(Rect.makeWH(WIDTH, HEIGHT)).asComposeCanvas()
            CanvasDrawScope().draw(Density(2f), LayoutDirection.Ltr, canvas, Size(WIDTH, HEIGHT)) {
                val camera = GameCamera(yaw = yaw)
                place(view, heaviest.scene, camera, WIDTH, HEIGHT)
                drawWorld(view, heaviest.scene, camera, day)
                painter.draw(this, heaviest, view, day, null, { null }, emptySet(), outlines = false)
            }
            recorder.finishRecordingAsPicture().close()
            yaw += 0.03f
        }
        repeat(WARM) { frame() }
        assertTrue(
            painter.drawn > 0 && painter.corners >= painter.drawn * 3,
            "${painter.drawn} faces in ${painter.corners} corners",
        )
        val start = System.nanoTime()
        repeat(FRAMES) { frame() }
        val millis = (System.nanoTime() - start) / 1_000_000.0 / FRAMES
        assertTrue(millis < ALLOWED_MILLIS, "${heaviest.polygons} faces: ${"%.2f".format(millis)} ms a frame")
    }

    private companion object {
        const val WIDTH = 1200f
        const val HEIGHT = 1000f
        const val WARM = 40
        const val FRAMES = 60
        const val ALLOWED_MILLIS = 12.0
    }
}
