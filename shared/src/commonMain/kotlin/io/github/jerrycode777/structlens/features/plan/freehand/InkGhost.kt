package io.github.jerrycode777.structlens.features.plan.freehand

/*
 * The example the empty board draws by itself to say "draw here": the plan of a small home seen
 * from above, an outline, two inner walls and a gap for the door. It is never part of a drawing.
 */

/** The lines of the example, each through its points, in a square that runs from 0 to 1. */
internal val GHOST_LINES: List<List<InkPoint>> =
    listOf(
        // The outline, starting and ending at the two sides of the door.
        listOf(
            InkPoint(0.42f, 0.9f),
            InkPoint(0.05f, 0.9f),
            InkPoint(0.05f, 0.1f),
            InkPoint(0.95f, 0.1f),
            InkPoint(0.95f, 0.9f),
            InkPoint(0.58f, 0.9f),
        ),
        listOf(InkPoint(0.5f, 0.1f), InkPoint(0.5f, 0.52f)),
        listOf(InkPoint(0.05f, 0.52f), InkPoint(0.72f, 0.52f)),
    )

/**
 * The part of [lines] drawn when [progress] of their whole length is done, from 0 (nothing) to 1
 * (everything): the lines in order, the one under way cut where the hand has got to.
 */
internal fun ghostDrawnSoFar(
    progress: Float,
    lines: List<List<InkPoint>> = GHOST_LINES,
): List<List<InkPoint>> {
    var left = lines.sumOf { pathLength(it).toDouble() }.toFloat() * progress.coerceIn(0f, 1f)
    val drawn = mutableListOf<List<InkPoint>>()
    for (line in lines) {
        if (left <= 0f) break
        val part = mutableListOf(line.first())
        for ((from, to) in line.zipWithNext()) {
            val length = from.distanceTo(to)
            if (length <= left) {
                part += to
                left -= length
            } else {
                part += from + (to - from) * (left / length)
                left = 0f
                break
            }
        }
        if (part.size > 1) drawn += part
    }
    return drawn
}
