package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.game.scene3d.finishedLookOf
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.KeySaving
import io.github.jerrycode777.structlens.features.settings.LocalizedContent
import java.io.File
import kotlin.test.Test

/**
 * Writes pictures of the town's two special places beside an open site and a finished building, in
 * the plot frame of the map, to be looked at: by day and at dusk, in English and in Spanish. It runs
 * only when STRUCTLENS_RENDER_DIR names a folder; otherwise it does nothing.
 */
class GameTownPlacesRenderTest {
    @Test
    fun drawThePlaces() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        for ((name, dark, language) in listOf(
            Triple("places-day-en.png", false, AppLanguage.ENGLISH),
            Triple("places-dusk-es.png", true, AppLanguage.SPANISH),
        )) {
            write(folder, name, dark, language) { Places() }
        }
        // The card at the door of the real home, over the town, as a phone and a wide window show it.
        for ((name, dark, language) in listOf(
            Triple("key-card-day-en.png", false, AppLanguage.ENGLISH),
            Triple("key-card-dusk-es.png", true, AppLanguage.SPANISH),
        )) {
            write(folder, name, dark, language) {
                Column(Modifier.fillMaxSize().background(gameColors().grass)) {
                    androidx.compose.foundation.layout
                        .Box(Modifier.size(390.dp, 640.dp)) { KeyCard() }
                    androidx.compose.foundation.layout
                        .Box(Modifier.size(800.dp, 640.dp)) { KeyCard() }
                }
            }
        }
    }

    @Composable
    private fun KeyCard() {
        GameKeyCard(
            save = { KeySaving.SAVED },
            onEntered = {},
            onCancel = {},
            onSeeExample = {},
            useDemoAccess = { true },
        )
    }

    @Composable
    private fun Places() {
        val level = BuildingLevels.all[2]
        Column(
            Modifier.fillMaxSize().background(gameColors().ground).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Plot { SitePicture(clientLookOf(level.id), it) { m -> BuildingPicture(level, m) } }
                Plot {
                    FinishedPicture(
                        level.grid.xs.size - 1,
                        level.grid.levels,
                        finishedLookOf(level.id),
                        clientLookOf(level.id),
                        it,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Plot { FreeSitePlacePicture(locked = true, xpNeeded = 30, experience = 0, modifier = it) }
                    FreeSitePlaceCaption(true, 30, 0, Modifier.width(SIGN))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Plot { FreeSitePlacePicture(locked = false, xpNeeded = 30, experience = 30, modifier = it) }
                    FreeSitePlaceCaption(false, 30, 30, Modifier.width(SIGN))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Plot { OwnHomePlacePicture(it) }
                    OwnHomePlaceCaption(Modifier.width(SIGN))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Plot(big = true) { OwnHomePlacePicture(it) }
                }
            }
        }
    }

    /** The plot frame of the map: its size, its ground and its dark edge. */
    @Composable
    private fun Plot(
        big: Boolean = false,
        picture: @Composable (Modifier) -> Unit,
    ) {
        val colors = gameColors()
        val shape = RoundedCornerShape(14.dp)
        val scale = if (big) 2 else 1
        androidx.compose.foundation.layout.Box(
            Modifier
                .size(168.dp * scale, 112.dp * scale)
                .background(colors.groundDeep, shape)
                .border(2.dp, colors.ink, shape),
        ) {
            picture(Modifier.size(168.dp * scale, 112.dp * scale).clip(shape))
        }
    }

    private fun write(
        folder: File,
        name: String,
        dark: Boolean,
        language: AppLanguage,
        content: @Composable () -> Unit,
    ) {
        val scene =
            ImageComposeScene(WIDTH * SCALE, HEIGHT * SCALE, Density(SCALE.toFloat())) {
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
        const val WIDTH = 800
        const val HEIGHT = 1280
        const val SCALE = 2
        val SIGN = 200.dp
    }
}
