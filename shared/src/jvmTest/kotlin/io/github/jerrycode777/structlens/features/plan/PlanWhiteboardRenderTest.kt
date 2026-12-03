package io.github.jerrycode777.structlens.features.plan

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.plan.freehand.InkDrawing
import io.github.jerrycode777.structlens.features.plan.freehand.InkLabel
import io.github.jerrycode777.structlens.features.plan.freehand.InkPoint
import io.github.jerrycode777.structlens.features.plan.freehand.InkStroke
import io.github.jerrycode777.structlens.features.plan.freehand.PlanWhiteboard
import io.github.jerrycode777.structlens.features.plan.freehand.StrokeBuilder
import io.github.jerrycode777.structlens.features.plan.freehand.rectangle
import io.github.jerrycode777.structlens.features.plan.freehand.straightLine
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.LocalizedContent
import java.io.File
import kotlin.math.sin
import kotlin.test.Test

/**
 * Draws the whiteboard to PNG files so that it can be looked at: a tablet upright and on its side,
 * both themes, empty and with a hand-drawn house. It runs only when STRUCTLENS_RENDER_DIR names a
 * folder and does nothing otherwise, so normal builds write no files.
 */
class PlanWhiteboardRenderTest {
    @Test
    fun drawTheWhiteboardUprightAndOnItsSideInBothThemes() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        for ((width, height) in listOf(800 to 1280, 1280 to 800)) {
            for (dark in listOf(false, true)) {
                val theme = if (dark) "dark" else "light"
                val house = handDrawnHouse(offsetX = (width - 520) / 2f, offsetY = (height - 420) / 2f)
                File(
                    folder,
                    "board-${width}x$height-$theme-empty.png",
                ).writeBytes(render(width, height, dark, InkDrawing()))
                File(folder, "board-${width}x$height-$theme-house.png").writeBytes(render(width, height, dark, house))
            }
        }
    }

    private fun render(
        width: Int,
        height: Int,
        dark: Boolean,
        drawing: InkDrawing,
    ): ByteArray {
        val scene =
            ImageComposeScene(width * SCALE, height * SCALE, Density(SCALE.toFloat())) {
                LocalizedContent(AppLanguage.ENGLISH) {
                    StructLensTheme(darkTheme = dark) {
                        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                            PlanWhiteboard(drawing = drawing, onDrawingChange = {}, modifier = Modifier.fillMaxSize())
                        }
                    }
                }
            }
        try {
            var image = scene.render(0)
            repeat(FRAMES) { frame -> image = scene.render((frame + 1) * FRAME_NANOS) }
            return checkNotNull(image.encodeToData()).bytes
        } finally {
            scene.close()
        }
    }

    private companion object {
        const val SCALE = 2
        const val FRAMES = 4
        const val FRAME_NANOS = 100_000_000L
    }
}

/**
 * An L-shaped house as a hand would draw it: the outline in one go with a trembling pen, two inner
 * walls, a room drawn with the rectangle tool, a straight wall, two words and the street marker.
 * Every pen stroke goes through the same smoothing as a real one.
 */
internal fun handDrawnHouse(
    offsetX: Float = 0f,
    offsetY: Float = 0f,
): InkDrawing {
    fun p(
        x: Number,
        y: Number,
    ) = InkPoint(x.toFloat() + offsetX, y.toFloat() + offsetY)

    fun pen(
        vararg corners: InkPoint,
        tremble: Float = 2.2f,
    ): InkStroke {
        var time = 0L
        val builder = StrokeBuilder(corners.first(), time)
        corners.toList().zipWithNext().forEachIndexed { side, (from, to) ->
            val length = from.distanceTo(to)
            val steps = (length / 6f).toInt().coerceAtLeast(2)
            val nx = -(to.y - from.y) / length
            val ny = (to.x - from.x) / length
            for (step in 1..steps) {
                val along = step / steps.toFloat()
                val wobble = sin((side * 31 + step) * 0.9f) * tremble
                time += 12
                val x = from.x + (to.x - from.x) * along + nx * wobble
                val y = from.y + (to.y - from.y) * along + ny * wobble
                builder.add(InkPoint(x, y), time)
            }
        }
        return builder.finish()
    }
    return InkDrawing(
        strokes =
            listOf(
                // The outline, not quite closed, as a hand leaves it.
                pen(p(0, 0), p(520, 4), p(516, 210), p(300, 214), p(304, 420), p(4, 416), p(2, 8)),
                pen(p(300, 6), p(296, 212)),
                pen(p(6, 214), p(298, 210)),
                rectangle(p(360, 40), p(480, 150)),
                straightLine(p(150, 214), p(150, 416)),
            ),
        labels = listOf(InkLabel("kitchen", p(420, 95)), InkLabel("living room", p(150, 110))),
        front = p(150, 470),
    )
}
