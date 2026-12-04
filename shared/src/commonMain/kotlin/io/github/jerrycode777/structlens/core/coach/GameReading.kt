package io.github.jerrycode777.structlens.core.coach

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.text
import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GameRun
import io.github.jerrycode777.structlens.core.game.breakSentence
import io.github.jerrycode777.structlens.core.game.partName
import io.github.jerrycode777.structlens.core.game.runSentence

/**
 * The game's own reading of a test: what the coach panel says when no model is asked, when none is
 * set up, and when a model's answer could not be used. It is put together from the engine's record
 * alone, in the game's own fixed words (`breakSentence`, `runSentence`, `partName`), with the same
 * part ids a model's hints carry, so the screen lights up the same parts. Deterministic: the same
 * test always reads the same.
 *
 * It says what the test showed and where to look: the first parts that broke, each as a sentence
 * that points at it, or how the test went when nothing broke, and the part that worked hardest. It
 * proposes nothing to try: an idea for the next build is the one thing only the coach offers.
 */
fun gameReading(
    level: GameLevel,
    build: GameBuild,
    run: GameRun,
    language: Language,
): GameCoaching {
    val hints = mutableListOf<GameHint>()
    run.breaks.take(BREAKS_TOLD).forEachIndexed { index, broke ->
        hints +=
            GameHint(
                GameHintKind.WHAT_HAPPENED,
                listOf(broke.partId),
                breakSentence(level, build, broke, language, first = index == 0),
            )
    }
    // Nothing broke: how the test went is said whole, and it points at no part.
    if (hints.isEmpty()) {
        hints += GameHint(GameHintKind.WHAT_HAPPENED, emptyList(), runSentence(level, build, run, language))
    }
    // Where the structure was nearest to its limit, when that is not a part already pointed at.
    val hardest = (level.given + build.parts).firstOrNull { it.id == run.hardestPartId }
    if (hardest != null && run.hardestUse >= GameCoaching.WORKED_HARD && hints.none { hardest.id in it.partIds }) {
        val name = partName(level, hardest, language)
        hints +=
            GameHint(
                GameHintKind.WHERE_TO_LOOK,
                listOf(hardest.id),
                language.text(
                    english = "The part that worked hardest in the whole test was $name.",
                    spanish = "La pieza que más trabajó en toda la prueba fue $name.",
                ),
            )
    }
    return GameCoaching(hints.take(GameCoaching.MAX_HINTS))
}

/** How many breaks are told one by one: the first is where the trouble started, the second what followed. */
private const val BREAKS_TOLD = 2
