package io.github.jerrycode777.structlens.features.game.building

/**
 * Short waits for the senior's offer and the tutorial's nudge, so that a test sees them after a few
 * seconds of frames instead of a minute: the screens wait the same way, only for less time.
 */
internal val TEST_HELP_WAITS = HelpWaits(idleHelpMillis = 8_000, tutorialNudgeMillis = 4_000)
internal val TEST_IDLE_HELP_MILLIS = TEST_HELP_WAITS.idleHelpMillis
internal val TEST_TUTORIAL_NUDGE_MILLIS = TEST_HELP_WAITS.tutorialNudgeMillis
