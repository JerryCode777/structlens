package io.github.jerrycode777.structlens.features.game

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.Chapter
import io.github.jerrycode777.structlens.core.game.GameStory
import io.github.jerrycode777.structlens.core.game.buildingLevelText
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.LocalizedContent
import java.io.File
import kotlin.test.Test

/**
 * Writes pictures of the town map of the whole buildings, to be looked at: on a fresh start, halfway
 * through the campaign and with every level passed, on a tablet held upright and lying down. It runs
 * only when STRUCTLENS_RENDER_DIR names a folder; otherwise it does nothing.
 */
class GameTownRenderTest {
    @Test
    fun drawTheTown() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        val count = BuildingLevels.all.size
        val stages = listOf("fresh" to 0, "mid" to count / 2, "all" to count)
        for ((stage, passed) in stages) {
            for ((name, size) in listOf("tablet" to (800 to 1280), "wide" to (1280 to 800))) {
                write(folder, "town-$stage-$name.png", size) {
                    GameMapScreen(
                        levels = emptyList(),
                        titleOf = { null },
                        starsOf = { 0 },
                        isOpen = { false },
                        onOpen = {},
                        onBack = {},
                        wide = size.first >= 800,
                        buildings =
                            BuildingLevels.all.mapIndexed { index, level ->
                                MapBuilding(
                                    level = level,
                                    title = buildingLevelText(level, AppLanguage.ENGLISH.content).title,
                                    stars = if (index < passed) 1 + index % 3 else 0,
                                    open = index <= passed,
                                    onOpen = {},
                                )
                            },
                        buildingChapterOf = { level ->
                            Chapter.entries
                                .firstOrNull { it.levels.first == level.number }
                                ?.let { GameStory.chapterCard(it, AppLanguage.ENGLISH.content) }
                        },
                        animated = false,
                    )
                }
            }
        }
    }

    private fun write(
        folder: File,
        name: String,
        size: Pair<Int, Int>,
        content: @Composable () -> Unit,
    ) {
        val scene =
            ImageComposeScene(size.first * SCALE, size.second * SCALE, Density(SCALE.toFloat())) {
                LocalizedContent(AppLanguage.ENGLISH) { StructLensTheme(darkTheme = false) { content() } }
            }
        try {
            var image = scene.render(0)
            repeat(4) { frame -> image = scene.render((frame + 1) * 16_000_000L) }
            File(folder, name).writeBytes(checkNotNull(image.encodeToData()).bytes)
        } finally {
            scene.close()
        }
    }

    private companion object {
        const val SCALE = 1
    }
}
