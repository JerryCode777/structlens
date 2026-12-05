package io.github.jerrycode777.structlens.features.game.scene3d

import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas

/** The hardware canvas draws vertices from Android 10 on; before it the faces are paths. */
internal actual val canDrawTriangles: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

private val trianglePaint = Paint()

internal actual fun DrawScope.drawTriangles(batch: TriangleBatch) {
    if (batch.count == 0) return
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawVertices(
            Canvas.VertexMode.TRIANGLES,
            batch.count * 2,
            batch.positions,
            0,
            null,
            0,
            batch.colors,
            0,
            null,
            0,
            0,
            trianglePaint,
        )
    }
}
