package io.github.jerrycode777.structlens.core.game

import kotlin.math.max
import kotlin.math.min

/*
 * How braces and walls work in the game. This file and the two rows BRACE and WALL of [PartType]
 * are the whole of it: change them here and nowhere else.
 *
 * Both are made of pinned bars, which carry a force along themselves and nothing else.
 *
 * - A brace is one bar from end to end.
 * - A wall is two bars, the two diagonals of its rectangle. This is the "equivalent strut" picture
 *   of a wall panel in a frame, taken at its simplest: the panel resists being pushed out of square
 *   and does nothing else. It carries no weight of its own, has no openings, and does not bend.
 *
 * What is simplified, and what a closer model would do instead:
 *
 * - A bar works the same pulled or pushed. A real wall panel only pushes along its diagonal, and a
 *   slender brace mostly pulls; here both diagonals of a wall always work, and a brace carries push
 *   until it buckles.
 * - A brace buckles by Euler's formula over its whole length, with the bending stiffness in its row
 *   of [PartType]. A wall's bars do not buckle. Either breaks when the force along it passes its
 *   axial strength, and a wall goes as a whole when one of its two bars does.
 * - How stiff and how strong they are next to a column or a beam is a game value, chosen so that
 *   the levels show their lessons (see `GameLevelsTest`): a wall is several times stiffer than the
 *   frame around it, a brace about as stiff as a storey of columns.
 */

/** The pinned bars that stand for [part] when the structure is solved: one for a brace, two for a wall, none otherwise. */
internal fun pinnedBarsOf(part: GamePart): List<Pair<GridPoint, GridPoint>> =
    when (part.type.kind) {
        PartKind.BRACE -> {
            listOf(part.a to part.b)
        }

        PartKind.WALL -> {
            val low = min(part.a.y, part.b.y)
            val high = max(part.a.y, part.b.y)
            val left = min(part.a.x, part.b.x)
            val right = max(part.a.x, part.b.x)
            listOf(
                GridPoint(left, low) to GridPoint(right, high),
                GridPoint(left, high) to GridPoint(right, low),
            )
        }

        PartKind.COLUMN, PartKind.BEAM -> {
            emptyList()
        }
    }
