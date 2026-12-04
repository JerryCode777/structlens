package io.github.jerrycode777.structlens.features.game

import androidx.compose.runtime.Composable
import io.github.jerrycode777.structlens.core.game.BuildGapKind
import io.github.jerrycode777.structlens.core.game.EditRefusal
import io.github.jerrycode777.structlens.core.game.PartKind
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.game_gap_floor
import io.github.jerrycode777.structlens.resources.game_gap_load
import io.github.jerrycode777.structlens.resources.game_gap_part
import io.github.jerrycode777.structlens.resources.game_part_brace
import io.github.jerrycode777.structlens.resources.game_part_heavy_beam
import io.github.jerrycode777.structlens.resources.game_part_heavy_column
import io.github.jerrycode777.structlens.resources.game_part_light_beam
import io.github.jerrycode777.structlens.resources.game_part_light_column
import io.github.jerrycode777.structlens.resources.game_part_wall
import io.github.jerrycode777.structlens.resources.game_refusal_budget
import io.github.jerrycode777.structlens.resources.game_refusal_foundation
import io.github.jerrycode777.structlens.resources.game_refusal_given
import io.github.jerrycode777.structlens.resources.game_refusal_long
import io.github.jerrycode777.structlens.resources.game_refusal_many
import io.github.jerrycode777.structlens.resources.game_refusal_open
import io.github.jerrycode777.structlens.resources.game_refusal_other
import io.github.jerrycode777.structlens.resources.game_refusal_outside
import io.github.jerrycode777.structlens.resources.game_refusal_overlap
import io.github.jerrycode777.structlens.resources.game_refusal_shape_beam
import io.github.jerrycode777.structlens.resources.game_refusal_shape_column
import io.github.jerrycode777.structlens.resources.game_refusal_shape_slanted
import io.github.jerrycode777.structlens.resources.game_refusal_type
import org.jetbrains.compose.resources.stringResource

/** The name of a part as the tools and the hints say it. */
@Composable
internal fun PartType.label(): String =
    stringResource(
        when (this) {
            PartType.LIGHT_COLUMN -> Res.string.game_part_light_column
            PartType.HEAVY_COLUMN -> Res.string.game_part_heavy_column
            PartType.LIGHT_BEAM -> Res.string.game_part_light_beam
            PartType.HEAVY_BEAM -> Res.string.game_part_heavy_beam
            PartType.BRACE -> Res.string.game_part_brace
            PartType.WALL -> Res.string.game_part_wall
        },
    )

/** Why a part cannot be built, said to the player who is dragging one of [kind]. */
@Composable
internal fun EditRefusal.sentence(kind: PartKind?): String =
    stringResource(
        when (this) {
            EditRefusal.OUTSIDE_THE_GRID -> {
                Res.string.game_refusal_outside
            }

            EditRefusal.TYPE_NOT_ALLOWED -> {
                Res.string.game_refusal_type
            }

            EditRefusal.WRONG_SHAPE -> {
                when (kind) {
                    PartKind.COLUMN -> Res.string.game_refusal_shape_column
                    PartKind.BEAM -> Res.string.game_refusal_shape_beam
                    else -> Res.string.game_refusal_shape_slanted
                }
            }

            EditRefusal.TOO_LONG -> {
                Res.string.game_refusal_long
            }

            EditRefusal.NO_FOUNDATION -> {
                Res.string.game_refusal_foundation
            }

            EditRefusal.OVERLAPS_ANOTHER -> {
                Res.string.game_refusal_overlap
            }

            EditRefusal.IN_AN_OPEN_AREA -> {
                Res.string.game_refusal_open
            }

            EditRefusal.OVER_BUDGET -> {
                Res.string.game_refusal_budget
            }

            EditRefusal.TOO_MANY_PARTS -> {
                Res.string.game_refusal_many
            }

            EditRefusal.GIVEN_BY_THE_LEVEL -> {
                Res.string.game_refusal_given
            }

            EditRefusal.NO_LENGTH, EditRefusal.ID_TAKEN, EditRefusal.NOT_FOUND -> {
                Res.string.game_refusal_other
            }
        },
    )

/** What still keeps a build from being tested, said to the player. */
@Composable
internal fun BuildGapKind.sentence(): String =
    stringResource(
        when (this) {
            BuildGapKind.FLOOR_NOT_CARRIED -> Res.string.game_gap_floor
            BuildGapKind.LOAD_WITHOUT_A_JOINT -> Res.string.game_gap_load
            BuildGapKind.PART_REFUSED -> Res.string.game_gap_part
        },
    )
