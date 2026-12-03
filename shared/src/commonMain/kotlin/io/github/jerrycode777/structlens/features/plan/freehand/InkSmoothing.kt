package io.github.jerrycode777.structlens.features.plan.freehand

/**
 * Turns the raw positions of a finger into a clean pen stroke as they arrive.
 *
 * A hand trembles most when it moves slowly and hardly at all when it moves fast, so the smoothing
 * follows the speed: each new position is pulled towards the previous smoothed one, strongly when
 * the hand is slow and barely when it is fast. Positions closer than [MIN_STEP] to the last kept one
 * are dropped. There is no pressure anywhere: a finger, a mouse and a pen draw the same line.
 *
 * It also remembers when the hand last moved, which is how "hold at the end to straighten" is told
 * apart from simply lifting the finger.
 */
class StrokeBuilder(
    first: InkPoint,
    startMillis: Long,
) {
    private val kept = mutableListOf(first)
    private var smoothed = first
    private var lastRaw = first
    private var lastMillis = startMillis
    private var restingAt = first
    private var restingSince = startMillis

    /** The stroke so far. */
    val points: List<InkPoint> get() = kept

    /** Adds the position of the hand at [millis]. */
    fun add(
        raw: InkPoint,
        millis: Long,
    ) {
        val elapsed = (millis - lastMillis).coerceAtLeast(1L)
        val speed = raw.distanceTo(lastRaw) / elapsed
        // 0 at rest, 1 from FAST_SPEED on: how much of the new position is taken as it is.
        val follow = MIN_FOLLOW + (1f - MIN_FOLLOW) * (speed / FAST_SPEED).coerceIn(0f, 1f)
        smoothed += (raw - smoothed) * follow
        lastRaw = raw
        lastMillis = millis
        if (raw.distanceTo(restingAt) > HOLD_RADIUS) {
            restingAt = raw
            restingSince = millis
        }
        if (smoothed.distanceTo(kept.last()) >= MIN_STEP) kept += smoothed
    }

    /** True when the hand has stayed within a fingertip of one place for [HOLD_MILLIS] up to [nowMillis]. */
    fun isHeld(nowMillis: Long): Boolean = kept.size > 1 && nowMillis - restingSince >= HOLD_MILLIS

    /**
     * The finished stroke: it ends exactly where the hand stopped, and points that add nothing to
     * its shape are removed so a long stroke is stored as a few dozen points.
     */
    fun finish(): InkStroke {
        val ended = if (kept.last() != lastRaw && kept.size > 1) kept + lastRaw else kept.toList()
        return InkStroke(simplified(ended, SIMPLIFY_TOLERANCE))
    }

    companion object {
        /** Positions closer than this to the last kept one are not kept. */
        const val MIN_STEP = 1.5f

        /** Share of a new position taken when the hand barely moves. */
        const val MIN_FOLLOW = 0.35f

        /** Canvas units per millisecond from which the hand is followed exactly. */
        const val FAST_SPEED = 1.2f

        /** A hand that stays within this distance is holding still. */
        const val HOLD_RADIUS = 6f
        const val HOLD_MILLIS = 450L

        /** How far a point may be from the simplified stroke before it has to be kept. */
        const val SIMPLIFY_TOLERANCE = 0.6f
    }
}

/**
 * [points] without the ones that lie within [tolerance] of the line through their neighbours
 * (Ramer-Douglas-Peucker). The first and last points are always kept.
 */
fun simplified(
    points: List<InkPoint>,
    tolerance: Float,
): List<InkPoint> {
    if (points.size < 3) return points
    val keep = BooleanArray(points.size)
    keep[0] = true
    keep[points.lastIndex] = true
    val pending = ArrayDeque(listOf(0 to points.lastIndex))
    while (pending.isNotEmpty()) {
        val (from, to) = pending.removeLast()
        var farthest = -1
        var distance = tolerance
        for (index in from + 1 until to) {
            val candidate = distanceToSegment(points[index], points[from], points[to])
            if (candidate > distance) {
                farthest = index
                distance = candidate
            }
        }
        if (farthest != -1) {
            keep[farthest] = true
            pending += from to farthest
            pending += farthest to to
        }
    }
    return points.filterIndexed { index, _ -> keep[index] }
}
