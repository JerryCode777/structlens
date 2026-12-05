package io.github.jerrycode777.structlens.features.game.scene3d

import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.VertexMode

internal actual val canDrawTriangles: Boolean = true

private val trianglePaint = Paint()

internal actual fun DrawScope.drawTriangles(batch: TriangleBatch) {
    if (batch.count == 0) return
    // Skia takes whole arrays: the corners in use, copied out of the batch's longer ones.
    val positions = batch.positions.copyOf(batch.count * 2)
    val colors = batch.colors.copyOf(batch.count)
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawVertices(
            VertexMode.TRIANGLES,
            positions,
            colors,
            null,
            null,
            BlendMode.DST,
            trianglePaint,
        )
    }
}
