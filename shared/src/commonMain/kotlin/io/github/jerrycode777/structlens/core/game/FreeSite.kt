package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.text
import kotlinx.serialization.Serializable

/*
 * The free building site, set up by the player before they build: how many bays each way and how
 * long, how many storeys and how tall, what the building is for, and what the test will do to it.
 * The building is then given its structure for that test. Every number is a game value; a use is a
 * row of a small game table, not a value from any standard.
 */

/**
 * What a free building is for. It sets what stands on every floor, for each square cell: [dead], the
 * furniture and finishes, always there; [people], who come in during the test when people are on.
 * Game values, chosen so the uses feel different, never taken from any code.
 */
@Serializable
enum class FreeSiteUse(
    val dead: Double,
    val people: Double,
) {
    /** Rooms to live in: light furniture, a family. */
    HOME(0.5, 0.5),

    /** Desks and cabinets, people at work. */
    OFFICE(1.0, 1.0),

    /** Shelves of goods, and customers. */
    SHOP(1.0, 1.5),

    /** Shelves full of books: heavy floors, a few readers. */
    LIBRARY(3.0, 1.0),

    /** An open room for a crowd: little furniture, many people. */
    HALL(0.5, 2.0),
}

/**
 * The free building site as the player sets it up. Use [normalized] (or [BuildingLevels.freeSite],
 * which normalizes) before reading it: a spec may hold anything a file or a slider gave it.
 */
@Serializable
data class FreeSiteSpec(
    /** Bays along X, left to right: 1 to [MAX_BAYS]. There is one line more than there are bays. */
    val baysAlongX: Int = 2,
    /** Bays along Y, front to back: 1 to [MAX_BAYS]. */
    val baysAlongY: Int = 1,
    /** The length of every bay along X, in cells: one of [SPANS], and at most [maxSpan] of [baysAlongX]. */
    val spanAlongX: Int = 4,
    /** The length of every bay along Y, in cells, as for [spanAlongX]. */
    val spanAlongY: Int = 4,
    /** Storeys: 1 to [BuildingLevel.MAX_STOREYS]. */
    val storeys: Int = 2,
    /** The height of every storey, in cells: one of [STOREY_HEIGHTS], and at most [maxStoreyHeight] of [storeys]. */
    val storeyHeight: Int = 3,
    val use: FreeSiteUse = FreeSiteUse.HOME,
    /** True when people come in during the test. */
    val people: Boolean = true,
    /** How hard the wind blows at the end of its phase, within [BuildingLevels.FREE_WIND]; zero for none. */
    val wind: Double = 0.0,
    /** The directions the wind blows along, one after the other. */
    val windAlong: List<Axis> = listOf(Axis.X),
    /** How hard the ground shakes at the end of its phase, within [BuildingLevels.FREE_SHAKE]; zero for none. */
    val shake: Double = BuildingLevels.FREE_DEFAULT_SHAKE,
    /** The directions the ground shakes along, one after the other. */
    val shakeAlong: List<Axis> = listOf(Axis.X, Axis.Y),
) {
    /**
     * This spec within its limits: counts and lengths brought into range (a span or a storey height that
     * does not fit is lowered to the longest that does), loads that are not numbers taken as none (the
     * shaking as its default), directions without repeats and never empty.
     */
    fun normalized(): FreeSiteSpec {
        val bx = baysAlongX.coerceIn(1, MAX_BAYS)
        val by = baysAlongY.coerceIn(1, MAX_BAYS)
        val levels = storeys.coerceIn(1, BuildingLevel.MAX_STOREYS)
        return copy(
            baysAlongX = bx,
            baysAlongY = by,
            spanAlongX = spanAlongX.coerceIn(SPANS.first, maxSpan(bx)),
            spanAlongY = spanAlongY.coerceIn(SPANS.first, maxSpan(by)),
            storeys = levels,
            storeyHeight = storeyHeight.coerceIn(STOREY_HEIGHTS.first, maxStoreyHeight(levels)),
            wind = if (wind.isFinite()) wind.coerceIn(BuildingLevels.FREE_WIND) else 0.0,
            windAlong = windAlong.distinct().ifEmpty { listOf(Axis.X) },
            shake =
                if (shake.isFinite()) shake.coerceIn(BuildingLevels.FREE_SHAKE) else BuildingLevels.FREE_DEFAULT_SHAKE,
            shakeAlong = shakeAlong.distinct().ifEmpty { listOf(Axis.X) },
        )
    }

    /** The grid of the [normalized] spec: evenly spaced lines each way, storeys of one height. */
    val grid: BuildingGrid
        get() =
            normalized().let { spec ->
                BuildingGrid(
                    xs = (0..spec.baysAlongX).map { it * spec.spanAlongX },
                    ys = (0..spec.baysAlongY).map { it * spec.spanAlongY },
                    storeys = List(spec.storeys) { spec.storeyHeight },
                )
            }

    companion object {
        /** Most bays each way, so at most [BuildingLevel.MAX_LINES] lines. */
        const val MAX_BAYS = 4

        /** The lengths a bay may have, in cells. The longest needs the thick slab. */
        val SPANS: IntRange = 3..6

        /** The heights a storey may have, in cells. */
        val STOREY_HEIGHTS: IntRange = 3..4

        /** The longest bay that fits [bays] times across the site, from [SPANS]. */
        fun maxSpan(bays: Int): Int = (GameLevel.MAX_SIDE / bays.coerceIn(1, MAX_BAYS)).coerceIn(SPANS)

        /** The tallest storey that fits [storeys] times up the site, from [STOREY_HEIGHTS]. */
        fun maxStoreyHeight(storeys: Int): Int =
            (GameLevel.MAX_SIDE / storeys.coerceIn(1, BuildingLevel.MAX_STOREYS)).coerceIn(STOREY_HEIGHTS)
    }
}

/**
 * What a free building's test will ask of it, said before it is built, so the player knows which
 * parts to reach for. Each is a plain reading of the spec, with no number in it.
 */
enum class FreeSiteNeed {
    /** No wind and no shaking: only the weight, and the people if they come. */
    WEIGHT_ONLY,

    /** Something pushes sideways along X only. */
    STIFF_ALONG_X,

    /** Something pushes sideways along Y only. */
    STIFF_ALONG_Y,

    /** Something pushes sideways along both X and Y. */
    STIFF_BOTH_WAYS,

    /** A bay too wide for the thin slab across its shorter side. */
    THICK_SLAB,

    /** Bays at least twice as long one way as the other: their slabs span the short way. */
    ONE_WAY_SLABS,

    /** Heavy floors, such as a library's. */
    HEAVY_FLOORS,

    /** A crowd comes in. */
    CROWD,

    /** Three storeys or more pushed sideways: storey 1 carries the push of every storey above it. */
    TALL_AND_PUSHED,
}

/** What the test of [spec] will ask of the building, in a fixed order. */
fun freeSiteNeeds(spec: FreeSiteSpec): List<FreeSiteNeed> {
    val s = spec.normalized()
    val along = (if (s.wind > 0.0) s.windAlong else emptyList()) + (if (s.shake > 0.0) s.shakeAlong else emptyList())
    val pushed = along.toSet()
    val thin = SlabType.THIN_SLAB.maxSpan
    return buildList {
        when (pushed) {
            emptySet<Axis>() -> add(FreeSiteNeed.WEIGHT_ONLY)
            setOf(Axis.X) -> add(FreeSiteNeed.STIFF_ALONG_X)
            setOf(Axis.Y) -> add(FreeSiteNeed.STIFF_ALONG_Y)
            else -> add(FreeSiteNeed.STIFF_BOTH_WAYS)
        }
        if (minOf(s.spanAlongX, s.spanAlongY) > thin) add(FreeSiteNeed.THICK_SLAB)
        if (slabSpanOf(s.spanAlongX, s.spanAlongY) != SlabSpan.BOTH_WAYS) add(FreeSiteNeed.ONE_WAY_SLABS)
        if (s.use.dead >= HEAVY_DEAD) add(FreeSiteNeed.HEAVY_FLOORS)
        if (s.people && s.use.people >= CROWD_PEOPLE) add(FreeSiteNeed.CROWD)
        if (pushed.isNotEmpty() && s.storeys >= TALL_STOREYS) add(FreeSiteNeed.TALL_AND_PUSHED)
    }
}

private const val HEAVY_DEAD = 2.0
private const val CROWD_PEOPLE = 1.5
private const val TALL_STOREYS = 3

/** The name of [use] in [language], capitalised, for a choice on a screen. */
fun freeSiteUseName(
    use: FreeSiteUse,
    language: Language,
): String =
    when (use) {
        FreeSiteUse.HOME -> language.text(english = "Home", spanish = "Vivienda")
        FreeSiteUse.OFFICE -> language.text(english = "Office", spanish = "Oficina")
        FreeSiteUse.SHOP -> language.text(english = "Shop", spanish = "Tienda")
        FreeSiteUse.LIBRARY -> language.text(english = "Library", spanish = "Biblioteca")
        FreeSiteUse.HALL -> language.text(english = "Hall", spanish = "Salón")
    }

/** [need] said in [language] as one sentence for the player: what to reach for, with no number. */
fun freeSiteNeedText(
    need: FreeSiteNeed,
    language: Language,
): String =
    when (need) {
        FreeSiteNeed.WEIGHT_ONLY -> {
            language.text(
                english = "Only weight: columns, beams and slabs that carry it down are enough.",
                spanish = "Solo peso: bastan columnas, vigas y losas que lo bajen al suelo.",
            )
        }

        FreeSiteNeed.STIFF_ALONG_X -> {
            language.text(
                english =
                    "It is pushed sideways along X: give the frames on the numbered lines (1, 2…) " +
                        "braces or walls.",
                spanish =
                    "Lo empujan de lado a lo largo de X: dale diagonales o muros a los pórticos " +
                        "de los ejes con número (1, 2…).",
            )
        }

        FreeSiteNeed.STIFF_ALONG_Y -> {
            language.text(
                english =
                    "It is pushed sideways along Y: give the frames on the lettered lines (A, B…) " +
                        "braces or walls.",
                spanish =
                    "Lo empujan de lado a lo largo de Y: dale diagonales o muros a los pórticos " +
                        "de los ejes con letra (A, B…).",
            )
        }

        FreeSiteNeed.STIFF_BOTH_WAYS -> {
            language.text(
                english = "It is pushed sideways both ways: it needs stiffness along X and along Y.",
                spanish = "Lo empujan de lado en las dos direcciones: necesita rigidez en X y en Y.",
            )
        }

        FreeSiteNeed.THICK_SLAB -> {
            language.text(
                english = "The bays are too wide for the thin slab: lay the thick one.",
                spanish = "Los vanos son muy anchos para la losa delgada: pon la gruesa.",
            )
        }

        FreeSiteNeed.ONE_WAY_SLABS -> {
            language.text(
                english = "The bays are long and narrow: each slab rests on its long beams.",
                spanish = "Los vanos son largos y angostos: cada losa se apoya en sus vigas largas.",
            )
        }

        FreeSiteNeed.HEAVY_FLOORS -> {
            language.text(
                english = "The floors are heavy: their beams and the columns under them work hard.",
                spanish = "Los pisos son pesados: sus vigas y las columnas de abajo trabajan mucho.",
            )
        }

        FreeSiteNeed.CROWD -> {
            language.text(
                english = "A crowd comes in: the floors carry more when the people arrive.",
                spanish = "Entra mucha gente: los pisos cargan más cuando llegan las personas.",
            )
        }

        FreeSiteNeed.TALL_AND_PUSHED -> {
            language.text(
                english = "Tall and pushed sideways: the ground storey takes the push of every storey above it.",
                spanish = "Alto y empujado de lado: el primer piso recibe el empuje de todos los pisos de arriba.",
            )
        }
    }
