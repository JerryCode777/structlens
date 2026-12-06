package io.github.jerrycode777.structlens.features.game

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.Chapter
import io.github.jerrycode777.structlens.core.game.GameLevels
import io.github.jerrycode777.structlens.core.game.GameStory
import io.github.jerrycode777.structlens.core.game.Rank
import io.github.jerrycode777.structlens.core.game.buildingLevelText
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.LocalizedContent
import java.io.File
import kotlin.test.Test

/**
 * Writes pictures of the title of the game and of its map, to be looked at: a phone, a tablet held
 * upright and a desktop window. It runs only when STRUCTLENS_RENDER_DIR names a folder; otherwise it
 * does nothing.
 */
class GameFrontRenderTest {
    private val sizes = listOf("phone" to (400 to 800), "tablet" to (800 to 1280), "desktop" to (1280 to 800))

    @Test
    fun drawTheTitleAndTheMap() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        // Three levels passed with three, two and one star: the fourth is the one reached.
        val stars = mapOf(0 to 3, 1 to 2, 2 to 1)
        for ((name, size) in sizes) {
            // English by day and Spanish at dusk: both languages and both looks at every size.
            for ((language, dark) in listOf(AppLanguage.ENGLISH to false, AppLanguage.SPANISH to true)) {
                val tag = "$name-${if (dark) "dusk" else "day"}-${language.name.lowercase()}"
                write(folder, "title-$tag.png", size, language, dark) {
                    GameTitleScreen(
                        standing =
                            GameStanding(
                                nextLevel = 4,
                                stars = 6,
                                levels = GameLevels.all.size,
                                starsToFreeSite = 0,
                            ),
                        onPlay = {},
                        onLevels = {},
                        onFreeSite = {},
                        onProfessional = {},
                        language = language,
                        onLanguageChange = {},
                        onOpenSettings = {},
                        player =
                            GamePlayer(
                                if (dark) "Lucía" else "Sam",
                                GameStory.rankTitle(Rank.ENGINEER, language.content),
                            ),
                        animated = false,
                    )
                }
                write(folder, "map-$tag.png", size, language, dark) {
                    GameMapScreen(
                        buildings =
                            BuildingLevels.all.map { level ->
                                MapBuilding(
                                    level = level,
                                    title = buildingLevelText(level, language.content).title,
                                    stars = stars[level.number - 1] ?: 0,
                                    open = level.number <= 4,
                                ) {}
                            },
                        onBack = {},
                        wide = size.first >= 800,
                        buildingChapterOf = { level ->
                            Chapter.entries
                                .firstOrNull { it.levels.first == level.number }
                                ?.let { GameStory.chapterCard(it, language.content) }
                        },
                        animated = false,
                    )
                }
            }
        }
        write(folder, "title-phone-day-new.png", sizes.first().second, AppLanguage.ENGLISH, dark = false) {
            GameTitleScreen(
                standing = GameStanding(nextLevel = 1, stars = 0, levels = GameLevels.all.size, starsToFreeSite = 3),
                onPlay = {},
                onLevels = {},
                onFreeSite = {},
                onProfessional = {},
                language = AppLanguage.ENGLISH,
                onLanguageChange = {},
                onOpenSettings = {},
                animated = false,
            )
        }
    }

    private fun write(
        folder: File,
        name: String,
        size: Pair<Int, Int>,
        language: AppLanguage,
        dark: Boolean,
        content: @Composable () -> Unit,
    ) {
        val scene =
            ImageComposeScene(size.first * SCALE, size.second * SCALE, Density(SCALE.toFloat())) {
                LocalizedContent(language) { StructLensTheme(darkTheme = dark) { content() } }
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
        const val SCALE = 2
    }
}
