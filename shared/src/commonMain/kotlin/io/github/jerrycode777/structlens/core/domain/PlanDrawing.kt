package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

/** A point of a plan. In a [PlanDrawing] it is in canvas units; in a [PlanProposal] both parts run from 0 to 1. */
@Serializable
data class PlanPoint(
    val x: Double,
    val y: Double,
)

/** What a stroke was drawn with. It says how to read its points. */
@Serializable
enum class PlanStrokeTool {
    /** Freehand: every point the finger or pen went through, in order. */
    PEN,

    /** A straight line: its first and last point are its two ends. */
    LINE,

    /** A rectangle: its first and last point are two opposite corners. */
    RECT,
}

/** One stroke of the drawing, from down to up. */
@Serializable
data class PlanStroke(
    val points: List<PlanPoint>,
    val tool: PlanStrokeTool = PlanStrokeTool.PEN,
)

/** A few words the owner wrote on the drawing, such as "kitchen" or "street". They are the owner's words, never read as data. */
@Serializable
data class PlanLabel(
    val text: String,
    val at: PlanPoint,
) {
    companion object {
        /** A label is a name for a place on the drawing, not a note. */
        const val MAX_LENGTH = 40
    }
}

/** What a stamp the owner put on the drawing stands for. */
@Serializable
enum class PlanSymbolKind { DOOR, WINDOW, COLUMN, STAIRS }

/** A stamp the owner placed on the drawing: what it is and where. It has no size and no direction. */
@Serializable
data class PlanSymbol(
    val kind: PlanSymbolKind,
    val at: PlanPoint,
)

/**
 * A measure line the owner drew from [a] to [b] and, optionally, the length they typed on it.
 * [metres] is null while the line is drawn but not measured. The number is the owner's word for
 * that distance: nothing is measured from the picture, and nothing is computed from it.
 */
@Serializable
data class PlanDimension(
    val a: PlanPoint,
    val b: PlanPoint,
    val metres: Double? = null,
) {
    companion object {
        /**
         * The longest length a measure line or an answer may declare. It only catches slips of the
         * finger, such as centimetres typed as metres; it is not a limit taken from any standard.
         */
        const val MAX_METRES = 200.0

        /** True when [metres] can be a declared length: a number above zero and up to [MAX_METRES]. */
        fun isAcceptable(metres: Double): Boolean = metres.isFinite() && metres > 0.0 && metres <= MAX_METRES

        /**
         * The length written in [text], or null when it is not an acceptable one. A decimal comma or
         * point is read the same, and a trailing "m" is ignored: "4", "4.5", "4,5" and "4,5 m".
         */
        fun parseMetres(text: String): Double? {
            val number = METRES.matchEntire(text.trim())?.groupValues?.get(1) ?: return null
            return number.replace(',', '.').toDoubleOrNull()?.takeIf(::isAcceptable)
        }

        private val METRES = Regex("""(\d{1,4}(?:[.,]\d{1,3})?)\s*(?:m|M)?""")
    }
}

/**
 * The square that a drawing is normalised over: its corner nearest the origin, in canvas units, and
 * the length of its side, which is the longer side of the rectangle around the strokes. Both
 * directions are scaled by that one length, so a normalised shape keeps its proportions: the longer
 * side of the drawing runs from 0 to 1 and the shorter one from 0 to less than 1.
 */
@Serializable
data class PlanBox(
    val originX: Double,
    val originY: Double,
    val side: Double,
) {
    /** A point of the canvas in normalised coordinates. */
    fun toNormalised(point: PlanPoint): PlanPoint = PlanPoint((point.x - originX) / side, (point.y - originY) / side)

    /** A normalised point back in canvas units. */
    fun toCanvas(point: PlanPoint): PlanPoint = PlanPoint(originX + point.x * side, originY + point.y * side)
}

/**
 * The plan of the home as its owner drew it freehand: the strokes, the labels, the stamps, the
 * measure lines and, optionally, a mark on the side that faces the street. Coordinates are canvas units (the whiteboard's own,
 * independent of the device), x to the right and y downwards, in any range. They mean nothing beyond
 * the drawing itself: the picture has no scale, and nothing is measured from it. The only lengths
 * are the ones the owner typed on a measure line.
 *
 * A drawing is only ink. What it shows (an outline, walls, openings) is a [PlanProposal], made from
 * it by a model or by the local tidy and used by the rule engine only after the owner confirms it.
 * Files written before the drawing existed load without one.
 */
@Serializable
data class PlanDrawing(
    val strokes: List<PlanStroke> = emptyList(),
    val labels: List<PlanLabel> = emptyList(),
    /** A point the owner put on the street side of the drawing, or null when they did not say. */
    val frontMarker: PlanPoint? = null,
    /** The stamps the owner placed. Files written before they existed load with none. */
    val symbols: List<PlanSymbol> = emptyList(),
    /** The measure lines the owner drew. Files written before they existed load with none. */
    val dimensions: List<PlanDimension> = emptyList(),
) {
    /** True when nothing was drawn. An empty drawing says nothing and asks for nothing. */
    val isEmpty: Boolean get() = strokes.isEmpty()

    /**
     * The square this drawing is normalised over, or null when nothing was drawn or everything drawn
     * is one point. Labels, stamps, measure lines and the front mark do not count: only ink has a
     * shape, so adding any of them never moves what was already read from the ink. A measure line
     * drawn beside the building therefore lies partly outside 0..1 once normalised.
     */
    fun normalisedBox(): PlanBox? {
        val points = strokes.flatMap { it.points }
        if (points.isEmpty()) return null
        val minX = points.minOf { it.x }
        val minY = points.minOf { it.y }
        val side = maxOf(points.maxOf { it.x } - minX, points.maxOf { it.y } - minY)
        return if (side > 0.0) PlanBox(minX, minY, side) else null
    }

    /**
     * A number that changes when the ink, the front mark, a stamp or a measure line (its ends or its
     * length) changes, the same on every platform. It is how a confirmed plan remembers which drawing
     * it was made from; labels are not part of it. A drawing without stamps and measure lines keeps
     * the number it had before they existed.
     */
    fun fingerprint(): Long {
        var hash = FINGERPRINT_SEED

        fun mix(value: Long) {
            hash = (hash xor value) * FINGERPRINT_PRIME
        }

        fun mix(point: PlanPoint) {
            mix(point.x.toBits())
            mix(point.y.toBits())
        }
        for (stroke in strokes) {
            mix(stroke.tool.ordinal.toLong())
            mix(stroke.points.size.toLong())
            stroke.points.forEach(::mix)
        }
        frontMarker?.let(::mix)
        if (symbols.isNotEmpty()) {
            mix(SYMBOLS_MARK)
            mix(symbols.size.toLong())
            for (symbol in symbols) {
                mix(symbol.kind.ordinal.toLong())
                mix(symbol.at)
            }
        }
        if (dimensions.isNotEmpty()) {
            mix(DIMENSIONS_MARK)
            mix(dimensions.size.toLong())
            for (dimension in dimensions) {
                mix(dimension.a)
                mix(dimension.b)
                mix(dimension.metres?.toBits() ?: NOT_MEASURED)
            }
        }
        return hash
    }

    /** True when the drawing is within every limit below and holds only coordinates that can be drawn. */
    val isWithinLimits: Boolean get() = this == normalized()

    /**
     * This drawing with nothing that cannot be stored or drawn: points that are not numbers or lie
     * beyond [MAX_COORDINATE] are dropped, as are strokes left with fewer than two points; a stroke
     * keeps at most [MAX_POINTS_PER_STROKE] points and the drawing at most [MAX_STROKES] strokes,
     * [MAX_POINTS] points in all and [MAX_LABELS] labels, the earliest ones. Labels are trimmed to
     * one line of at most [PlanLabel.MAX_LENGTH] characters, and empty ones are dropped. Stamps that
     * cannot be drawn are dropped and at most [MAX_SYMBOLS] are kept; a measure line needs two
     * drawable ends that are not the same point, at most [MAX_DIMENSIONS] are kept, and a length that
     * is not acceptable (see [PlanDimension.isAcceptable]) leaves its line drawn but not measured.
     */
    fun normalized(): PlanDrawing {
        var budget = MAX_POINTS
        val kept = mutableListOf<PlanStroke>()
        for (stroke in strokes) {
            if (kept.size == MAX_STROKES) break
            val points = stroke.points.filter { it.isDrawable() }.take(minOf(MAX_POINTS_PER_STROKE, budget))
            if (points.size < 2) continue
            budget -= points.size
            kept += PlanStroke(points, stroke.tool)
        }
        val named =
            labels
                .asSequence()
                .filter { it.at.isDrawable() }
                .map {
                    it.copy(
                        text =
                            it.text
                                .replace(LINE_BREAKS_AND_CONTROLS, " ")
                                .trim()
                                .take(PlanLabel.MAX_LENGTH),
                    )
                }.filter { it.text.isNotEmpty() }
                .take(MAX_LABELS)
                .toList()
        val stamps = symbols.filter { it.at.isDrawable() }.take(MAX_SYMBOLS)
        val measures =
            dimensions
                .asSequence()
                .filter { it.a.isDrawable() && it.b.isDrawable() && it.a != it.b }
                .map { it.copy(metres = it.metres?.takeIf(PlanDimension::isAcceptable)) }
                .take(MAX_DIMENSIONS)
                .toList()
        return PlanDrawing(kept, named, frontMarker?.takeIf { it.isDrawable() }, stamps, measures)
    }

    private fun PlanPoint.isDrawable(): Boolean =
        x.isFinite() && y.isFinite() && x in -MAX_COORDINATE..MAX_COORDINATE && y in -MAX_COORDINATE..MAX_COORDINATE

    companion object {
        /** Most strokes a drawing keeps. */
        const val MAX_STROKES = 400

        /** Most points one stroke keeps. */
        const val MAX_POINTS_PER_STROKE = 2_000

        /** Most points a drawing keeps in all, so a stored assessment stays a small file. */
        const val MAX_POINTS = 20_000

        /** Most labels a drawing keeps. */
        const val MAX_LABELS = 40

        /** Most stamps a drawing keeps. */
        const val MAX_SYMBOLS = 200

        /** Most measure lines a drawing keeps. */
        const val MAX_DIMENSIONS = 40

        /** The farthest a coordinate may be from zero, in canvas units. */
        const val MAX_COORDINATE = 100_000.0

        private const val FINGERPRINT_SEED = -0x340d631b7bdddcdbL
        private const val FINGERPRINT_PRIME = 0x100000001b3L
        private const val SYMBOLS_MARK = 0x53594d42L
        private const val DIMENSIONS_MARK = 0x44494d53L
        private const val NOT_MEASURED = -1L
        private val LINE_BREAKS_AND_CONTROLS = Regex("[\\s\\p{Cntrl}]+")
    }
}
