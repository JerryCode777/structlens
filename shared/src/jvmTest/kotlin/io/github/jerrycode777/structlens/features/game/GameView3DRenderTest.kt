package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.game.scene3d.BuildingFall
import io.github.jerrycode777.structlens.features.game.scene3d.GameCamera
import io.github.jerrycode777.structlens.features.game.scene3d.GameSceneFixtures
import io.github.jerrycode777.structlens.features.game.scene3d.GameView3D
import io.github.jerrycode777.structlens.features.game.scene3d.buildGameMesh
import java.io.File
import kotlin.test.Test

/**
 * Pictures of the game's 3D view, to be looked at, and how long it takes: the mesh of the largest
 * site, and frames of it. It runs only when STRUCTLENS_RENDER_DIR names a folder; otherwise it does
 * nothing. The times are this computer's, not a tablet's.
 */
class GameView3DRenderTest {
    @Test
    fun drawTheBuildingIn3DAndTimeIt() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        val small = buildGameMesh(GameSceneFixtures.frame())
        val started = System.nanoTime()
        val largest = buildGameMesh(GameSceneFixtures.largest())
        val meshMillis = (System.nanoTime() - started) / 1_000_000.0
        val uses = mapOf("bx-0-0-0" to 0.95f, "c-1-0-0" to 0.7f, "brace" to 1.1f)
        for ((name, dark) in listOf("day" to false, "dusk" to true)) {
            for ((angle, camera) in listOf(
                "front" to GameCamera(),
                "side" to GameCamera(yaw = 2.2f, pitch = 0.6f, zoom = 1.3f),
            )) {
                render(File(folder, "game-3d-$name-$angle.png"), dark) {
                    GameView3D(
                        mesh = small,
                        camera = camera,
                        onCamera = {},
                        selectedPartId = "c-0-1-0",
                        onSelect = {},
                        description = "",
                        modifier = Modifier.fillMaxSize(),
                        useOf = { uses[it] },
                        broken = setOf("brace"),
                    )
                }
            }
        }
        // Frames of the largest site, turned a little each frame, as while the player drags.
        var yaw = 0f
        val frames = 60
        val scene =
            ImageComposeScene(WIDTH, HEIGHT, Density(1f)) {
                StructLensTheme {
                    GameView3D(largest, GameCamera(yaw = yaw), {}, null, {}, "", Modifier.fillMaxSize())
                }
            }
        try {
            repeat(5) { scene.render(it * FRAME) }
            val start = System.nanoTime()
            repeat(frames) {
                yaw += 0.02f
                scene.render((it + 5) * FRAME)
            }
            val perFrame = (System.nanoTime() - start) / 1_000_000.0 / frames
            File(folder, "game-3d-timing.txt").writeText(
                "largest site: ${largest.polygons} polygons; mesh built in ${"%.1f".format(meshMillis)} ms; " +
                    "${"%.2f".format(perFrame)} ms a frame at ${WIDTH}x$HEIGHT on this computer\n" +
                    "small frame: ${small.polygons} polygons\n",
            )
        } finally {
            scene.close()
        }
    }

    @Test
    fun drawABuildingComingDownAsAStrip() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        val rooms = checkNotNull(BuildingLevels.byId("two-rooms"))
        val plain = BuildingFixtures.frame(rooms)
        val fall = checkNotNull(BuildingFall.make(rooms, plain, simulateBuilding(rooms, plain)))
        val camera = GameCamera(yaw = 0.5f, pitch = 0.45f, zoom = 1.1f)
        val times = listOf(0f, 0.25f, 0.5f, 0.75f, 1f, 1.5f, 2f, 3f)
        val frames =
            times.map { seconds ->
                while (fall.steps * FALL_STEP_SECONDS < seconds && !fall.finished) fall.step()
                val mesh = buildGameMesh(fall.scene())
                val scene =
                    ImageComposeScene(STRIP_WIDTH, STRIP_HEIGHT, Density(1f)) {
                        StructLensTheme {
                            GameView3D(mesh, camera, {}, null, {}, "", Modifier.fillMaxSize())
                        }
                    }
                try {
                    scene.render(0)
                } finally {
                    scene.close()
                }
            }
        val strip =
            org.jetbrains.skia.Surface
                .makeRasterN32Premul(STRIP_WIDTH * frames.size, STRIP_HEIGHT)
        frames.forEachIndexed { index, image -> strip.canvas.drawImage(image, (index * STRIP_WIDTH).toFloat(), 0f) }
        File(folder, "game-3d-fall-strip.png").writeBytes(checkNotNull(strip.makeImageSnapshot().encodeToData()).bytes)
    }

    private fun render(
        file: File,
        dark: Boolean,
        content: @androidx.compose.runtime.Composable () -> Unit,
    ) {
        val scene =
            ImageComposeScene(WIDTH, HEIGHT, Density(2f)) {
                StructLensTheme(darkTheme = dark) {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxSize(),
                    ) { content() }
                }
            }
        try {
            var image = scene.render(0)
            repeat(3) { image = scene.render((it + 1) * FRAME) }
            file.writeBytes(checkNotNull(image.encodeToData()).bytes)
        } finally {
            scene.close()
        }
    }

    private companion object {
        const val WIDTH = 1280
        const val HEIGHT = 800
        const val FRAME = 16_000_000L
        const val STRIP_WIDTH = 420
        const val STRIP_HEIGHT = 340
    }
}
