package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.text
import kotlin.math.roundToInt

/*
 * Words of the game shared by every level, in English and Spanish: the notice every screen carries,
 * the shape of a level's texts, and how a part broke. The words of each level and of a building's
 * test are in BuildingWords.kt.
 */

/** The sentence every screen of the game carries, in [language]. */
fun gameNotice(language: Language): String = language.text(english = GameNotice.ENGLISH, spanish = GameNotice.SPANISH)

/** What a level says about itself. */
data class LevelText(
    val title: String,
    /** What the player is asked to do. */
    val goal: String,
    /** The idea the level is about, in a sentence a player can keep. */
    val lesson: String,
    /** A nudge for a player who is stuck. It gives the idea, never a finished build. */
    val hint: String,
)

/** How a part broke, in plain words of [language]: "it was bent beyond its strength". */
internal fun howItBroke(
    mode: BreakMode,
    language: Language,
): String =
    when (mode) {
        BreakMode.BENDING -> {
            language.text(english = "it was bent beyond its strength", spanish = "se dobló más de lo que resiste")
        }

        BreakMode.SHEAR -> {
            language.text(
                english = "it was cut across: the force across it was more than it could take",
                spanish = "se cortó: la fuerza que la atraviesa fue más de lo que resiste",
            )
        }

        BreakMode.TENSION -> {
            language.text(english = "it was pulled apart", spanish = "se partió por tracción, al estirarse")
        }

        BreakMode.CRUSHING -> {
            language.text(english = "it was crushed", spanish = "se aplastó")
        }

        BreakMode.BUCKLING -> {
            language.text(
                english = "it was pushed until it bowed out sideways",
                spanish = "se pandeó: el empuje a lo largo hizo que se curvara de lado",
            )
        }
    }

/** [value] to two decimals, with a decimal comma in Spanish. */
internal fun hundredths(
    value: Double,
    language: Language,
): String {
    val scaled = (value * PERCENT).roundToInt()
    val text = "${scaled / PERCENT}.${(scaled % PERCENT).toString().padStart(2, '0')}"
    return language.text(english = text, spanish = text.replace('.', ','))
}

private const val PERCENT = 100
