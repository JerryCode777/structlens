package io.github.jerrycode777.structlens.features.plan.freehand

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.vinceglb.filekit.ImageFormat
import io.github.vinceglb.filekit.dialogs.compose.util.encodeToByteArray
import kotlinx.coroutines.CancellationException

/**
 * The drawing as a PNG picture: black ink on white, the whole drawing fitted into a square of
 * [side] pixels with a margin. It is what a model is shown beside the numbers. Only the ink is
 * drawn; the owner's words travel as data. Returns null when nothing is drawn or the picture cannot
 * be encoded here, and the numbers then go alone.
 */
suspend fun PlanDrawing.renderPng(side: Int = PICTURE_SIDE): ByteArray? {
    val box = normalisedBox() ?: return null
    return try {
        val bitmap = ImageBitmap(side, side)
        val canvas = Canvas(bitmap)
        canvas.drawRect(0f, 0f, side.toFloat(), side.toFloat(), Paint().apply { color = Color.White })
        val ink =
            Paint().apply {
                color = Color.Black
                style = PaintingStyle.Stroke
                strokeWidth = side * PICTURE_INK_SHARE
                strokeCap = StrokeCap.Round
                strokeJoin = StrokeJoin.Round
                isAntiAlias = true
            }
        val margin = side * PICTURE_MARGIN_SHARE
        val room = side - 2 * margin
        toInkDrawing().strokes.forEach { stroke ->
            val points =
                stroke.outline.map { point ->
                    val at = box.toNormalised(point.toPlanPoint())
                    Offset(margin + at.x.toFloat() * room, margin + at.y.toFloat() * room)
                }
            points.zipWithNext().forEach { (from, to) -> canvas.drawLine(from, to, ink) }
        }
        bitmap.encodeToByteArray(ImageFormat.PNG)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        null
    }
}

private const val PICTURE_SIDE = 1024
private const val PICTURE_INK_SHARE = 0.006f
private const val PICTURE_MARGIN_SHARE = 0.05f
