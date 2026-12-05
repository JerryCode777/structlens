package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.game.scene3d.BuildingFall
import io.github.jerrycode777.structlens.features.game.scene3d.GameCamera
import io.github.jerrycode777.structlens.features.game.scene3d.GameMesh
import io.github.jerrycode777.structlens.features.game.scene3d.GameSceneFixtures
import io.github.jerrycode777.structlens.features.game.scene3d.GameView3D
import io.github.jerrycode777.structlens.features.game.scene3d.Wind3D
import io.github.jerrycode777.structlens.features.game.scene3d.blendFocus
import io.github.jerrycode777.structlens.features.game.scene3d.buildGameMesh
import io.github.jerrycode777.structlens.features.game.scene3d.buildingScene
import io.github.jerrycode777.structlens.features.game.scene3d.envelopeOf
import io.github.jerrycode777.structlens.features.game.scene3d.finishedLookOf
import io.github.jerrycode777.structlens.features.game.scene3d.finishedScene
import io.github.jerrycode777.structlens.features.game.scene3d.finishedSpace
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

    @Test
    fun drawTheSiteAroundTheBuildingDayAndDusk() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        val first = checkNotNull(BuildingLevels.byId("first-beam"))
        val windy = checkNotNull(BuildingLevels.all.first { it.wind > 0.0 })
        val front = GameCamera()
        val side = GameCamera(yaw = 2.3f)
        // Level 1 as the owner saw it, empty and built, and a windy level with its flag.
        val shots =
            listOf(
                Triple(first, false, front) to true,
                Triple(first, true, front) to true,
                Triple(first, true, side) to false,
                Triple(first, false, side) to false,
                Triple(windy, false, front) to false,
                Triple(windy, true, front) to false,
                Triple(windy, true, side) to true,
                Triple(windy, false, side) to true,
            )
        val frames =
            shots.map { (shot, dusk) ->
                val (level, built, camera) = shot
                val build = if (built) BuildingFixtures.frame(level) else BuildingBuild()
                val mesh = buildGameMesh(buildingScene(level, build))
                val scene =
                    ImageComposeScene(SHEET_WIDTH, SHEET_HEIGHT, Density(1f)) {
                        StructLensTheme(darkTheme = dusk) {
                            GameView3D(mesh, camera, {}, null, {}, "", Modifier.fillMaxSize())
                        }
                    }
                try {
                    scene.render(0)
                } finally {
                    scene.close()
                }
            }
        val sheet =
            org.jetbrains.skia.Surface
                .makeRasterN32Premul(SHEET_WIDTH * 4, SHEET_HEIGHT * 2)
        frames.forEachIndexed { index, image ->
            sheet.canvas.drawImage(image, (index % 4 * SHEET_WIDTH).toFloat(), (index / 4 * SHEET_HEIGHT).toFloat())
        }
        File(folder, "game-3d-world.png").writeBytes(checkNotNull(sheet.makeImageSnapshot().encodeToData()).bytes)
    }

    @Test
    fun drawTheWindBlowingThroughTheSite() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        val windy = checkNotNull(BuildingLevels.all.first { it.wind > 0.0 })
        val build = BuildingFixtures.frame(windy)
        // Along X from the front and the side, a light wind, along Y, at dusk, and with less motion.
        val shots =
            listOf(
                Triple(Wind3D(Axis.X, 1f, 0.4f), GameCamera(), false),
                Triple(Wind3D(Axis.X, 1f, 0.9f), GameCamera(), false),
                Triple(Wind3D(Axis.X, 1f, 1.3f), GameCamera(yaw = 2.3f), false),
                Triple(Wind3D(Axis.X, 0.3f, 0.9f), GameCamera(), false),
                Triple(Wind3D(Axis.Y, 1f, 0.9f), GameCamera(), false),
                Triple(Wind3D(Axis.Y, 1f, 0.9f), GameCamera(yaw = 1.2f, pitch = 0.4f), false),
                Triple(Wind3D(Axis.X, 1f, 0.9f), GameCamera(), true),
                Triple(Wind3D(Axis.X, 1f, still = true), GameCamera(), false),
            )
        val frames =
            shots.map { (wind, camera, dusk) ->
                val mesh = buildGameMesh(buildingScene(windy, build, windAxis = wind.axis))
                val scene =
                    ImageComposeScene(SHEET_WIDTH, SHEET_HEIGHT, Density(1f)) {
                        StructLensTheme(darkTheme = dusk) {
                            GameView3D(mesh, camera, {}, null, {}, "", Modifier.fillMaxSize(), wind = wind)
                        }
                    }
                try {
                    scene.render(0)
                } finally {
                    scene.close()
                }
            }
        val sheet =
            org.jetbrains.skia.Surface
                .makeRasterN32Premul(SHEET_WIDTH * 4, SHEET_HEIGHT * 2)
        frames.forEachIndexed { index, image ->
            sheet.canvas.drawImage(image, (index % 4 * SHEET_WIDTH).toFloat(), (index / 4 * SHEET_HEIGHT).toFloat())
        }
        File(folder, "game-3d-wind.png").writeBytes(checkNotNull(sheet.makeImageSnapshot().encodeToData()).bytes)
    }

    @Test
    fun drawEveryLevelFinishedWithItsClient() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        val reveal = GameCamera(pitch = 0.32f)

        fun shot(
            level: io.github.jerrycode777.structlens.core.game.BuildingLevel,
            camera: GameCamera,
            eased: Float,
            width: Int,
            height: Int,
            dusk: Boolean = false,
        ): org.jetbrains.skia.Image {
            val build = BuildingFixtures.frame(level)
            val space = finishedSpace(level, build, finishedLookOf(level.id), clientLookOf(level.id))
            val built = buildGameMesh(finishedScene(level, build, space, space.steps))
            val mesh =
                GameMesh(
                    built.scene.copy(focus = blendFocus(envelopeOf(level), space.roomFocus, eased)),
                    built.tree,
                    built.polygons,
                )
            val scene =
                ImageComposeScene(width, height, Density(1f)) {
                    StructLensTheme(darkTheme = dusk) {
                        GameView3D(mesh, camera, {}, null, {}, "", Modifier.fillMaxSize())
                    }
                }
            return try {
                scene.render(0)
            } finally {
                scene.close()
            }
        }
        val first = checkNotNull(BuildingLevels.byId("first-beam"))
        val petronila =
            listOf(
                shot(first, reveal, 1f, 900, 620),
                shot(first, reveal.copy(yaw = reveal.yaw + 0.7f), 1f, 900, 620),
                shot(first, GameCamera(), 0f, 900, 620),
                shot(first, reveal, 1f, 900, 620, dusk = true),
            )
        val sheet1 =
            org.jetbrains.skia.Surface
                .makeRasterN32Premul(900 * 2, 620 * 2)
        petronila.forEachIndexed { index, image ->
            sheet1.canvas.drawImage(image, (index % 2 * 900).toFloat(), (index / 2 * 620).toFloat())
        }
        File(
            folder,
            "game-3d-finished-first-beam.png",
        ).writeBytes(checkNotNull(sheet1.makeImageSnapshot().encodeToData()).bytes)
        val levels = BuildingLevels.all
        val frames = levels.map { shot(it, reveal, 0.6f, SHEET_WIDTH, SHEET_HEIGHT) }
        val columns = 5
        val rows = (frames.size + columns - 1) / columns
        val sheet =
            org.jetbrains.skia.Surface
                .makeRasterN32Premul(SHEET_WIDTH * columns, SHEET_HEIGHT * rows)
        frames.forEachIndexed { index, image ->
            sheet.canvas.drawImage(
                image,
                (index % columns * SHEET_WIDTH).toFloat(),
                (index / columns * SHEET_HEIGHT).toFloat(),
            )
        }
        File(
            folder,
            "game-3d-finished-all.png",
        ).writeBytes(checkNotNull(sheet.makeImageSnapshot().encodeToData()).bytes)
        val counts =
            levels.joinToString("\n") { level ->
                val build = BuildingFixtures.frame(level)
                val space = finishedSpace(level, build, finishedLookOf(level.id), clientLookOf(level.id))
                val started = System.nanoTime()
                val mesh = buildGameMesh(finishedScene(level, build, space, space.steps))
                val millis = (System.nanoTime() - started) / 1_000_000.0
                "${level.id}: ${mesh.polygons} polygons, mesh in ${"%.1f".format(millis)} ms"
            }
        File(folder, "game-3d-finished-counts.txt").writeText(counts + "\n")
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
        const val SHEET_WIDTH = 520
        const val SHEET_HEIGHT = 360
        const val STRIP_WIDTH = 420
        const val STRIP_HEIGHT = 340
    }
}
