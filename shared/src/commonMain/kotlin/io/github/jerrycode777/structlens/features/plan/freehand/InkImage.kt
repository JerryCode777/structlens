package io.github.jerrycode777.structlens.features.plan.freehand

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.vinceglb.filekit.ImageFormat
import io.github.vinceglb.filekit.dialogs.compose.util.encodeToByteArray
import kotlinx.coroutines.CancellationException

/**
 * The drawing as a PNG picture: black on white, everything the owner put on the page fitted into a
 * square of [side] pixels with a margin. It is what a model is shown beside the numbers: the ink,
 * the stamps (door, window, column, stairs) drawn the way the whiteboard draws them, and the measure
 * lines with the metres the owner typed on them written beside each, as on the board. A measure line
 * without a number is drawn bare. The owner's words travel as data and are not drawn.
 *
 * Returns null when nothing is drawn or the picture cannot be encoded here, and the numbers then go
 * alone.
 */
suspend fun PlanDrawing.renderPng(side: Int = PICTURE_SIDE): ByteArray? {
    if (normalisedBox() == null) return null
    return try {
        val bitmap = ImageBitmap(side, side)
        val extent = Size(side.toFloat(), side.toFloat())
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), extent) { drawPicture(this@renderPng) }
        bitmap.encodeToByteArray(ImageFormat.PNG)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        null
    }
}

/** Paints [drawing] over the whole of this scope, which is taken to be square. */
internal fun DrawScope.drawPicture(drawing: PlanDrawing) {
    val side = size.width
    drawRect(Color.White)
    val page = drawing.toInkDrawing().let { it.copy(labels = emptyList(), front = null) }
    val bounds = page.bounds() ?: return
    val view = pictureView(bounds, side)
    val width = side * PICTURE_INK_SHARE
    page.strokes.forEach { stroke ->
        stroke.outline.map(view::toScreen).zipWithNext().forEach { (from, to) ->
            drawLine(Color.Black, Offset(from.x, from.y), Offset(to.x, to.y), width, StrokeCap.Round)
        }
    }
    page.symbols.forEach { drawSymbol(it.kind, it.at, view, Color.Black, side * PICTURE_SYMBOL_SHARE, width) }
    val thin = width * PICTURE_MEASURE_THIN
    val height = side * PICTURE_NUMBER_SHARE
    page.measures.forEach { measure ->
        drawMeasureLine(measure, view, Color.Black, thin, side * PICTURE_TICK_SHARE)
        val metres = measure.metres ?: return@forEach
        val text = metresText(metres) + " m"
        // Written beside the middle of the line, the same side the whiteboard writes it on.
        val middle = view.toScreen(measure.labelPlace(height * PICTURE_NUMBER_AWAY / view.scale))
        val start = Offset(middle.x - writtenWidth(text, height) / 2, middle.y - height / 2)
        writtenStrokes(text, height).forEach { (from, to) ->
            drawLine(Color.Black, start + from, start + to, thin, StrokeCap.Round)
        }
    }
}

/** The view that fits [bounds] into a square picture of [side] pixels, with its margin. */
internal fun pictureView(
    bounds: InkBounds,
    side: Float,
): CanvasView {
    val room = side * (1 - 2 * PICTURE_MARGIN_SHARE)
    val scale = room / maxOf(bounds.width, bounds.height, 1f)
    return CanvasView(scale, side / 2 - bounds.centre.x * scale, side / 2 - bounds.centre.y * scale)
}

/**
 * [text] as straight strokes, [height] tall, starting at the origin: digits as on a seven-segment
 * display, a point, and a small m. A picture made without a font is the same on every platform, and
 * a length has no other characters. Anything else is left as a gap.
 */
internal fun writtenStrokes(
    text: String,
    height: Float,
): List<Pair<Offset, Offset>> {
    val strokes = mutableListOf<Pair<Offset, Offset>>()
    var x = 0f
    val wide = height * GLYPH_WIDTH
    for (character in text) {
        fun line(
            x1: Float,
            y1: Float,
            x2: Float,
            y2: Float,
        ) {
            strokes += Offset(x + x1 * wide, y1 * height) to Offset(x + x2 * wide, y2 * height)
        }
        when (character) {
            in '0'..'9' -> {
                SEGMENTS.getValue(character).forEach { segment ->
                    when (segment) {
                        'a' -> line(0f, 0f, 1f, 0f)
                        'b' -> line(1f, 0f, 1f, 0.5f)
                        'c' -> line(1f, 0.5f, 1f, 1f)
                        'd' -> line(0f, 1f, 1f, 1f)
                        'e' -> line(0f, 0.5f, 0f, 1f)
                        'f' -> line(0f, 0f, 0f, 0.5f)
                        else -> line(0f, 0.5f, 1f, 0.5f)
                    }
                }
            }

            '.' -> {
                line(0.4f, 0.92f, 0.6f, 0.92f)
                line(0.4f, 1f, 0.6f, 1f)
            }

            'm' -> {
                line(0f, 0.45f, 0f, 1f)
                line(0f, 0.45f, 1.4f, 0.45f)
                line(0.7f, 0.45f, 0.7f, 1f)
                line(1.4f, 0.45f, 1.4f, 1f)
            }
        }
        x += advance(character) * wide
    }
    return strokes
}

/** How wide [text] is when written with [writtenStrokes] at [height]. */
internal fun writtenWidth(
    text: String,
    height: Float,
): Float = text.sumOf { advance(it).toDouble() }.toFloat() * height * GLYPH_WIDTH - GLYPH_GAP * height * GLYPH_WIDTH

private fun advance(character: Char): Float =
    when (character) {
        'm' -> 1.4f + GLYPH_GAP
        ' ' -> 0.6f
        else -> 1f + GLYPH_GAP
    }

/** Which of the seven segments each digit lights: a top, b and c right, d bottom, e and f left, g middle. */
private val SEGMENTS =
    mapOf(
        '0' to "abcdef",
        '1' to "bc",
        '2' to "abged",
        '3' to "abgcd",
        '4' to "fgbc",
        '5' to "afgcd",
        '6' to "afgedc",
        '7' to "abc",
        '8' to "abcdefg",
        '9' to "abfgcd",
    )

private const val PICTURE_SIDE = 1024
private const val PICTURE_INK_SHARE = 0.006f
private const val PICTURE_MARGIN_SHARE = 0.08f
private const val PICTURE_SYMBOL_SHARE = 0.022f
private const val PICTURE_TICK_SHARE = 0.012f
private const val PICTURE_NUMBER_SHARE = 0.03f
private const val PICTURE_NUMBER_AWAY = 1.2f
private const val PICTURE_MEASURE_THIN = 0.6f
private const val GLYPH_WIDTH = 0.55f
private const val GLYPH_GAP = 0.45f
