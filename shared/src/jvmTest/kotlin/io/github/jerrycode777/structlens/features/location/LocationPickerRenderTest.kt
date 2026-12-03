package io.github.jerrycode777.structlens.features.location

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.BuildingLocation
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.SettlementKind
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.LocalizedContent
import java.io.File
import kotlin.test.Test

/**
 * Draws the location picker to PNG files so that it can be looked at: three widths, both themes,
 * with and without a selection. It runs only when STRUCTLENS_RENDER_DIR names a folder and does
 * nothing otherwise, so normal builds write no files.
 */
class LocationPickerRenderTest {
    private val peru = BuildingLocation(countryCode = "PE", countryName = "Peru")
    private val arequipa =
        peru.copy(
            division = "Arequipa",
            subdivision = "Arequipa",
            setting = GeographicSetting.HIGHLANDS,
            settlement = SettlementKind.URBAN,
        )

    @Test
    fun drawThePickerAtThreeWidthsInBothThemes() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        val cases = listOf("none" to peru, "arequipa" to arequipa, "callao" to peru.copy(division = "Callao"))
        for ((width, height) in listOf(360 to 1500, 800 to 1250, 1280 to 1100)) {
            for (dark in listOf(false, true)) {
                for ((name, location) in cases) {
                    val file = File(folder, "picker-$width-${if (dark) "dark" else "light"}-$name.png")
                    file.writeBytes(render(width, height, dark, location))
                }
            }
        }
    }

    private fun render(
        width: Int,
        height: Int,
        dark: Boolean,
        location: BuildingLocation,
    ): ByteArray {
        val scene =
            ImageComposeScene(width * SCALE, height * SCALE, Density(SCALE.toFloat())) {
                LocalizedContent(AppLanguage.ENGLISH) {
                    StructLensTheme(darkTheme = dark) {
                        // A surface, as every screen of the app has: it gives text its colour in each theme.
                        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                            Box(Modifier.padding(16.dp)) {
                                // Open on the map even when a place is already chosen: that is what is looked at.
                                LocationPicker(location, onLocationChange = {}, animated = false, startOpen = true)
                            }
                        }
                    }
                }
            }
        try {
            // A few frames, so that what is measured after the first layout is drawn too.
            var image = scene.render(0)
            repeat(FRAMES) { frame -> image = scene.render((frame + 1) * FRAME_NANOS) }
            return checkNotNull(image.encodeToData()).bytes
        } finally {
            scene.close()
        }
    }

    private companion object {
        const val SCALE = 2
        const val FRAMES = 6
        const val FRAME_NANOS = 100_000_000L
    }
}
