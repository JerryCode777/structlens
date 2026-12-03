package io.github.jerrycode777.structlens.features.plan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.WallDirection
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.plan_old_grid
import io.github.jerrycode777.structlens.resources.plan_old_grid_again
import org.jetbrains.compose.resources.stringResource

internal const val OLD_GRID_TAG = "plan-old-grid"

/**
 * A plan that was drawn on the grid of squares this app used before the whiteboard. It is shown as
 * it is and cannot be changed here: the rules still read it, and the way on is to draw the plan
 * again by hand.
 *
 * @param onDrawAgain opens the whiteboard; null where nothing may be changed, as in an example.
 */
@Composable
fun OldGridPlan(
    sketch: PlanSketch,
    onDrawAgain: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val ink = StructLensTheme.palette.drawingLine
    val plan = sketch.normalized()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
        modifier = modifier.fillMaxSize().padding(Spacing.Lg).testTag(OLD_GRID_TAG),
    ) {
        Text(stringResource(Res.string.plan_old_grid), style = MaterialTheme.typography.bodyLarge)
        Canvas(Modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(1f)) {
            val cell = size.width / PlanSketch.GRID_SIZE
            plan.cells.forEach { square ->
                drawRect(scheme.primaryContainer, Offset(square.column * cell, square.row * cell), Size(cell, cell))
            }
            for (line in 0..PlanSketch.GRID_SIZE) {
                val at = line * cell
                drawLine(scheme.outlineVariant, Offset(at, 0f), Offset(at, size.height), 1.dp.toPx())
                drawLine(scheme.outlineVariant, Offset(0f, at), Offset(size.width, at), 1.dp.toPx())
            }
            plan.walls.forEach { wall ->
                val from = Offset(wall.column * cell, wall.row * cell)
                val to =
                    if (wall.direction ==
                        WallDirection.HORIZONTAL
                    ) {
                        from + Offset(cell, 0f)
                    } else {
                        from + Offset(0f, cell)
                    }
                drawLine(ink, from, to, 4.dp.toPx(), StrokeCap.Round)
            }
        }
        if (onDrawAgain != null) PrimaryButton(stringResource(Res.string.plan_old_grid_again), onDrawAgain)
    }
}
