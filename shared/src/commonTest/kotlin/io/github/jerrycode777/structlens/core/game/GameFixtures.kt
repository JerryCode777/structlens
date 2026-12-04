package io.github.jerrycode777.structlens.core.game

/**
 * A small, fixed case for tests that need a run to talk about: the first level with the obvious
 * first try, a long light beam on two columns. Its timeline is one step long: under the weight
 * alone the beam is bent beyond its strength, breaks, and the floor falls.
 */
object GameFixtures {
    val level: GameLevel = GameLevels.all.first()

    /** The id of the beam that breaks. */
    const val BEAM_ID = "beam"

    /** Fails: the beam is too long for its strength. */
    val failingBuild: GameBuild =
        GameBuild(
            listOf(
                GamePart("left", GridPoint(0, 0), GridPoint(0, 2), PartType.LIGHT_COLUMN),
                GamePart("right", GridPoint(4, 0), GridPoint(4, 2), PartType.LIGHT_COLUMN),
                GamePart(BEAM_ID, GridPoint(0, 2), GridPoint(4, 2), PartType.LIGHT_BEAM),
            ),
        )

    /** The one change that makes it stand: a column under the middle of the beam. */
    val fix: BuildEdit =
        BuildEdit.Add(GamePart("middle", GridPoint(2, 0), GridPoint(2, 2), PartType.LIGHT_COLUMN))

    val failingRun: GameRun get() = simulate(level, failingBuild)
}
