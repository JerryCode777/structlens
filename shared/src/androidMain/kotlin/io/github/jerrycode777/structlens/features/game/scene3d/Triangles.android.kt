package io.github.jerrycode777.structlens.features.game.scene3d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Picture
import android.os.Build
import android.util.Log
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas

/**
 * Android's canvas multiplies each corner's colour by the paint's: the paint is white, so the corners
 * keep theirs. (With the default black paint the whole building once came out black on a tablet.)
 */
private val trianglePaint = Paint().apply { color = Color.WHITE }

/**
 * True when this device draws the triangles right: from Android 10, where the hardware canvas draws
 * them, and only once a test of it, drawn the way the screen draws, came out in its colours. Otherwise
 * every face is a path, as before: slower, never wrong.
 */
internal actual val canDrawTriangles: Boolean by lazy {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && trianglesComeOutRight()
}

internal actual fun DrawScope.drawTriangles(batch: TriangleBatch) {
    if (batch.count == 0) return
    drawIntoCanvas { canvas -> canvas.nativeCanvas.drawBatch(batch.positions, batch.colors, batch.count) }
}

private fun Canvas.drawBatch(
    positions: FloatArray,
    colors: IntArray,
    count: Int,
) {
    drawVertices(Canvas.VertexMode.TRIANGLES, count * 2, positions, 0, null, 0, colors, 0, null, 0, 0, trianglePaint)
}

/**
 * Draws an opaque red triangle and a half see-through blue one over white, through a picture made into a
 * bitmap, which the GPU draws as it draws the screen, and reads them back.
 */
private fun trianglesComeOutRight(): Boolean =
    try {
        val picture = Picture()
        val canvas = picture.beginRecording(PROBE * 2, PROBE)
        canvas.drawColor(Color.WHITE)
        val far = PROBE * 4f
        canvas.drawBatch(
            floatArrayOf(
                -1f,
                -1f,
                PROBE.toFloat(),
                -1f,
                -1f,
                far,
                PROBE.toFloat(),
                -1f,
                far,
                -1f,
                PROBE.toFloat(),
                far,
            ),
            intArrayOf(RED, RED, RED, HALF_BLUE, HALF_BLUE, HALF_BLUE),
            6,
        )
        picture.endRecording()
        val drawn = Bitmap.createBitmap(picture).copy(Bitmap.Config.ARGB_8888, false)
        val red = drawn.getPixel(1, 1)
        val blue = drawn.getPixel(PROBE + 1, 1)
        val right =
            Color.red(red) > NEAR_FULL && Color.green(red) < NEAR_NONE && Color.blue(red) < NEAR_NONE &&
                Color.blue(blue) > NEAR_FULL && Color.green(blue) in SEE_THROUGH
        Log.i(
            TAG,
            "3D faces drawn in one call: $right (red ${Integer.toHexString(red)}, blue ${Integer.toHexString(blue)})",
        )
        right
    } catch (problem: Throwable) {
        Log.i(TAG, "3D faces drawn as paths: ${problem.message}")
        false
    }

private const val TAG = "StructLens3D"
private const val PROBE = 8
private const val RED = 0xFFFF0000.toInt()
private const val HALF_BLUE = 0x800000FF.toInt()
private const val NEAR_FULL = 0xF0
private const val NEAR_NONE = 0x10
private val SEE_THROUGH = 0x60..0xA0
