package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.Chapter
import io.github.jerrycode777.structlens.core.game.GameStory
import io.github.jerrycode777.structlens.core.game.buildingLevelText
import io.github.jerrycode777.structlens.core.game.levelLessonShort
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.game.scene3d.RoomUse
import io.github.jerrycode777.structlens.features.game.scene3d.finishedLookOf
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.LocalizedContent
import java.io.File
import kotlin.test.Test

/**
 * Writes pictures of the town map of the whole buildings, to be looked at: on a fresh start, halfway
 * through the campaign and with every level passed, on a phone, and on a tablet held upright and lying down. It runs
 * only when STRUCTLENS_RENDER_DIR names a folder; otherwise it does nothing.
 */
class GameTownRenderTest {
    @Test
    fun drawTheTown() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        val count = BuildingLevels.all.size
        val stages =
            listOf(
                "fresh" to 0,
                "mid" to count / 2,
                "all" to count,
                "walking" to count / 2,
                "crossroads" to 1,
                "home" to 1,
                "free-site" to 3,
            )
        for ((stage, passed) in stages) {
            // Halfway along: the engineer was left at the plot before, and walks on to the one just opened.
            val walking = stage == "walking"
            val before = BuildingLevels.all.getOrNull(passed - 1)?.id
            // Or left at the crossroads, or down the side street at the home or the free site.
            val reached = BuildingLevels.all.getOrNull(passed)?.id
            val left =
                when (stage) {
                    "crossroads" -> TownWalker(CROSSROADS_ID, reached)
                    "home" -> TownWalker(TownPlace.OWN_HOME.id, reached)
                    "free-site" -> TownWalker(TownPlace.FREE_SITE.id, reached)
                    else -> null
                }
            for ((name, size) in listOf("phone" to (360 to 760), "tablet" to (800 to 1280), "wide" to (1280 to 800))) {
                write(folder, "town-$stage-$name.png", size, frames = if (walking) WALK_FRAMES else 4) {
                    GameMapScreen(
                        onBack = {},
                        wide = size.first >= 800,
                        buildings =
                            BuildingLevels.all.mapIndexed { index, level ->
                                MapBuilding(
                                    level = level,
                                    title = buildingLevelText(level, AppLanguage.ENGLISH.content).title,
                                    stars = if (index < passed) 1 + index % 3 else 0,
                                    open = index <= passed,
                                    xpNeeded = 10 * index,
                                    onOpen = {},
                                    lesson = levelLessonShort(level.id, AppLanguage.ENGLISH.content),
                                )
                            },
                        buildingChapterOf = { level ->
                            Chapter.entries
                                .firstOrNull { it.levels.first == level.number }
                                ?.let { GameStory.chapterCard(it, AppLanguage.ENGLISH.content) }
                        },
                        animated = walking,
                        walker = left ?: if (walking && before != null) TownWalker(before, before) else null,
                        onOwnHome = {},
                        onFreeSite = {},
                        freeSiteXpNeeded = 30,
                    )
                }
            }
        }
    }

    /** The header's Go to board open over the town: at level 18, and early on with the free site still locked. */
    @Test
    fun drawTheGoToBoard() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        for ((stage, passed) in listOf("go-to" to 17, "go-to-early" to 1)) {
            for ((name, size) in listOf("phone" to (360 to 760), "wide" to (1280 to 800))) {
                write(folder, "town-$stage-$name.png", size) {
                    GameMapScreen(
                        onBack = {},
                        wide = size.first >= 800,
                        buildings =
                            BuildingLevels.all.mapIndexed { index, level ->
                                MapBuilding(
                                    level = level,
                                    title = buildingLevelText(level, AppLanguage.ENGLISH.content).title,
                                    stars = if (index < passed) 1 + index % 3 else 0,
                                    open = index <= passed,
                                    xpNeeded = 10 * index,
                                    onOpen = {},
                                    lesson = levelLessonShort(level.id, AppLanguage.ENGLISH.content),
                                )
                            },
                        animated = false,
                        onOwnHome = {},
                        onFreeSite = {},
                        onTrainingSite = {},
                        freeSiteXpNeeded = 30,
                        goToOpen = true,
                    )
                }
            }
        }
    }

    @Test
    fun drawEveryFinishedFrontAndEveryUseSign() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        write(folder, "town-fronts.png", 1000 to 1000) {
            Column(Modifier.background(Color.White).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BuildingLevels.all.chunked(5).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { level ->
                            FinishedPicture(
                                bays = level.grid.xs.size - 1,
                                storeys = level.grid.levels,
                                look = finishedLookOf(level.id),
                                client = clientLookOf(level.id),
                                modifier = Modifier.size(180.dp, 120.dp),
                            )
                        }
                    }
                }
                val colors = gameColors()
                Canvas(Modifier.size(980.dp, 80.dp)) {
                    RoomUse.entries.forEachIndexed { index, use ->
                        drawUseSign(use, Offset(36f + index * 66f, 40f), 28f, colors)
                    }
                }
            }
        }
    }

    private fun write(
        folder: File,
        name: String,
        size: Pair<Int, Int>,
        frames: Int = 4,
        content: @Composable () -> Unit,
    ) {
        val scene =
            ImageComposeScene(size.first * SCALE, size.second * SCALE, Density(SCALE.toFloat())) {
                LocalizedContent(AppLanguage.ENGLISH) { StructLensTheme(darkTheme = false) { content() } }
            }
        try {
            var image = scene.render(0)
            repeat(frames) { frame -> image = scene.render((frame + 1) * 16_000_000L) }
            File(folder, name).writeBytes(checkNotNull(image.encodeToData()).bytes)
        } finally {
            scene.close()
        }
    }

    private companion object {
        const val SCALE = 1
        const val WALK_FRAMES = 22
    }
}
