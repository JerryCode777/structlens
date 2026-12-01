package io.github.jerrycode777.structlens.features.plan

import androidx.compose.runtime.Composable
import io.github.jerrycode777.structlens.core.assessment.PlanGap
import io.github.jerrycode777.structlens.core.assessment.PlanLength
import io.github.jerrycode777.structlens.core.assessment.PlanReading
import io.github.jerrycode777.structlens.core.assessment.PlanShape
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.plan_gap_no_walls
import io.github.jerrycode777.structlens.resources.plan_gap_open_outline
import io.github.jerrycode777.structlens.resources.plan_gap_pieces
import io.github.jerrycode777.structlens.resources.plan_gap_size
import io.github.jerrycode777.structlens.resources.plan_shape_courtyard
import io.github.jerrycode777.structlens.resources.plan_shape_inward
import io.github.jerrycode777.structlens.resources.plan_shape_l
import io.github.jerrycode777.structlens.resources.plan_shape_pieces
import io.github.jerrycode777.structlens.resources.plan_shape_rectangle
import io.github.jerrycode777.structlens.resources.plan_shape_u
import io.github.jerrycode777.structlens.resources.plan_size
import io.github.jerrycode777.structlens.resources.plan_squares
import io.github.jerrycode777.structlens.resources.plan_summary_empty
import io.github.jerrycode777.structlens.resources.plan_walls
import io.github.jerrycode777.structlens.resources.plan_walls_none
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * One line that says what was understood from the sketch, for example "L-shaped plan · 14 m of wall
 * along the front, 5 m across". It describes the drawing; it never says whether the plan is good.
 */
@Composable
internal fun planSummary(reading: PlanReading): String {
    if (reading.shape == PlanShape.EMPTY) return stringResource(Res.string.plan_summary_empty)
    val shape =
        when (reading.shape) {
            PlanShape.RECTANGLE -> stringResource(Res.string.plan_shape_rectangle)
            PlanShape.L_SHAPE -> stringResource(Res.string.plan_shape_l)
            PlanShape.U_SHAPE -> stringResource(Res.string.plan_shape_u)
            PlanShape.WITH_COURTYARD -> stringResource(Res.string.plan_shape_courtyard)
            PlanShape.IN_SEVERAL_PARTS -> stringResource(Res.string.plan_shape_pieces, reading.pieces)
            else -> pluralStringResource(Res.plurals.plan_shape_inward, reading.inwardCorners, reading.inwardCorners)
        }
    val walls =
        if (PlanGap.NO_WALLS in reading.gaps) {
            stringResource(Res.string.plan_walls_none)
        } else {
            stringResource(Res.string.plan_walls, worded(reading.wallsAlongFront), worded(reading.wallsFrontToBack))
        }
    return "$shape · $walls"
}

/** Overall size of the plan, for example "9 m × 6 m, 48 m²", or in squares while the square size is unknown. */
@Composable
internal fun planSize(reading: PlanReading): String {
    val size = stringResource(Res.string.plan_size, worded(reading.widthAlongFront), worded(reading.depthFrontToBack))
    val area = reading.areaSquareMetres ?: return size
    return "$size, ${tenths(area)} m²"
}

/** What the sketch still does not say, one short line each. */
@Composable
internal fun planGaps(reading: PlanReading): List<String> =
    reading.gaps.sorted().map { gap ->
        stringResource(
            when (gap) {
                PlanGap.NO_WALLS -> Res.string.plan_gap_no_walls
                PlanGap.NOT_ONE_PIECE -> Res.string.plan_gap_pieces
                PlanGap.OUTLINE_NOT_CLOSED -> Res.string.plan_gap_open_outline
                PlanGap.CELL_SIZE_UNKNOWN -> Res.string.plan_gap_size
            },
        )
    }

@Composable
private fun worded(length: PlanLength): String {
    val metres = length.metres ?: return pluralStringResource(Res.plurals.plan_squares, length.cells, length.cells)
    return "${tenths(metres)} m"
}

/** A number with at most one decimal: 14, 13.5. */
internal fun tenths(value: Double): String {
    val scaled = (value * TEN).roundToInt()
    return if (scaled % TEN == 0) "${scaled / TEN}" else "${scaled / TEN}.${scaled % TEN}"
}

private const val TEN = 10
