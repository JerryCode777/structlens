package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.agent.ScriptedVisionAgent
import io.github.jerrycode777.structlens.core.coach.BuildingCoachFixtures
import io.github.jerrycode777.structlens.core.coach.GameCoach
import io.github.jerrycode777.structlens.core.coach.GameCoachOutcome
import io.github.jerrycode777.structlens.core.coach.GameCoachTools
import io.github.jerrycode777.structlens.core.coach.coachTestOf
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.game.coach.GameBuildingCoachPanel
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.LocalizedContent
import java.io.File
import kotlin.test.Test

/**
 * Writes pictures of the coach's panel, to be looked at. It runs only when STRUCTLENS_RENDER_DIR names
 * a folder; otherwise it does nothing.
 */
class GameCoachRenderTest {
    @Test
    fun drawTheCoachPanelWithAndWithoutTheAi() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        val fixtures = BuildingCoachFixtures
        val test = coachTestOf(fixtures.level, fixtures.failing, fixtures.failedRun)
        val said = checkNotNull(GameCoachTools.execute(fixtures.goodCall, test).second)
        for ((language, dark) in listOf(AppLanguage.ENGLISH to false, AppLanguage.SPANISH to true)) {
            for ((name, advice) in listOf(
                "reading" to null,
                "coach" to GameCoachOutcome.Advice(said, isSynthetic = true),
            )) {
                val scene =
                    ImageComposeScene(400 * SCALE, 900 * SCALE, Density(SCALE.toFloat())) {
                        LocalizedContent(language) {
                            StructLensTheme(darkTheme = dark) {
                                Surface(
                                    color = MaterialTheme.colorScheme.background,
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    GameBuildingCoachPanel(
                                        level = fixtures.level,
                                        build = fixtures.failing,
                                        run = fixtures.failedRun,
                                        coach = GameCoach(ScriptedVisionAgent()).takeIf { advice != null },
                                        onHighlight = {},
                                        modifier = Modifier.padding(16.dp),
                                        onOpenSettings = {},
                                        startWith = advice,
                                    )
                                }
                            }
                        }
                    }
                try {
                    var image = scene.render(0)
                    repeat(3) { frame -> image = scene.render((frame + 1) * 16_000_000L) }
                    File(folder, "coach-${language.name.lowercase()}-$name.png")
                        .writeBytes(checkNotNull(image.encodeToData()).bytes)
                } finally {
                    scene.close()
                }
            }
        }
    }

    private companion object {
        const val SCALE = 2
    }
}
