package io.github.jerrycode777.structlens.core.coach

import io.github.jerrycode777.structlens.core.game.BuildEdit

/*
 * What the game's coach says about one test: a few hints that point at parts of the structure, and
 * optionally the story of the test, step by step. A model proposes it through one tool and it is
 * checked against the engine's own record of the test; without a model the game writes it from that
 * record alone. Either way it only talks about a test that already happened: it never decides
 * whether a structure stands, never changes a score, and is about the made-up building of a level,
 * never about a real one.
 */

/** What a hint is for, so a screen can tell the three apart. */
enum class GameHintKind {
    /** What the test showed: what broke, what worked hardest, what moved. */
    WHAT_HAPPENED,

    /** Where in the structure to look. */
    WHERE_TO_LOOK,

    /** Something to try in the next build. The next test, not the hint, says whether it helps. */
    WHAT_TO_TRY,
}

/** One hint: a sentence and the parts of the structure it is about, by id, for the screen to light up. */
data class GameHint(
    val kind: GameHintKind,
    val partIds: List<String>,
    val text: String,
)

/** One moment of the test, told in a sentence: the step of the timeline it is about and the parts involved. */
data class GameStoryStep(
    /** The [io.github.jerrycode777.structlens.core.game.RunStep.index] this sentence is about. */
    val stepIndex: Int,
    val partIds: List<String>,
    val text: String,
)

/**
 * A change to the build that the coach puts forward: one part added, one removed, or one swapped for
 * another, as the ordinary edits a player makes ([edits]; a swap is a removal and then an addition).
 * It passed the level's own rules for an edit and nothing more. Nobody knows whether the structure
 * holds with it: it is not applied by the coach, the player decides, and the next test tells.
 */
data class GameChange(
    val edits: List<BuildEdit>,
    /** Why the coach puts it forward, in one sentence. */
    val text: String,
)

/** What the coach says about one test. */
data class GameCoaching(
    val hints: List<GameHint>,
    /** Why it ended as it did, in the order it happened. Empty when no story is told. */
    val story: List<GameStoryStep> = emptyList(),
) {
    companion object {
        /** Most hints at a time: a few that are read beat many that are not. */
        const val MAX_HINTS = 3

        /** Most sentences in a story. */
        const val MAX_STORY_STEPS = 5

        /** Most parts one sentence may point at. */
        const val MAX_PARTS_PER_SENTENCE = 6

        /** The longest a sentence may be, in characters. */
        const val MAX_TEXT_LENGTH = 220

        /**
         * A part counts as having worked hard in a test when it broke or reached this share of its
         * strength. A sentence about what happened may only point at such parts. A game value.
         */
        const val WORKED_HARD = 0.6
    }
}
