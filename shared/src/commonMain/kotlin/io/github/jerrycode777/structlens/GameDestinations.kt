package io.github.jerrycode777.structlens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GameLevels
import io.github.jerrycode777.structlens.features.game.GameLevelScreen
import io.github.jerrycode777.structlens.features.game.GameMapScreen

/*
 * The building game in the app: its list of levels and one level. The game stands beside the
 * assessments. It reads no assessment and writes none, and nothing of an assessment reads it.
 */

/** The levels, with the stars earned in this run of the app. */
@Composable
internal fun GameMapDestination(shown: Shown) {
    val state = shown.state
    GameMapScreen(
        levels = GameLevels.all,
        titleOf = { null },
        starsOf = { state.gameStars[it.id] ?: 0 },
        isOpen = { state.isGameLevelOpen(it) },
        onOpen = { state.navigator.open(Screen.GameLevel(it.id)) },
        // On a wide window the rail leads away; on a phone this screen needs a way back of its own.
        onBack = { state.navigator.back() }.takeUnless { shown.wide },
        wide = shown.wide,
    )
}

/** One level. A level that does not exist, or is not open yet, leads back to the list. */
@Composable
internal fun GameLevelDestination(
    shown: Shown,
    screen: Screen.GameLevel,
) {
    val state = shown.state
    val level = GameLevels.byId(screen.levelId)?.takeIf { state.isGameLevelOpen(it) }
    if (level == null) {
        LaunchedEffect(screen) { state.navigator.replace(Screen.Game) }
        return
    }
    val next = GameLevels.all.firstOrNull { it.number == level.number + 1 }
    GameLevelScreen(
        level = level,
        title = null,
        brief = null,
        onBack = { state.navigator.back() },
        onResult = { run -> state.keepGameStars(level, run.stars) },
        onNext =
            next
                ?.takeIf {
                    state.isGameLevelOpen(
                        it,
                    )
                }?.let { { state.navigator.replace(Screen.GameLevel(it.id)) } },
    )
}

/** A level is open when it is the first, or when the one before it was passed with a star. */
internal fun AppState.isGameLevelOpen(level: GameLevel): Boolean {
    val before = GameLevels.all.firstOrNull { it.number == level.number - 1 } ?: return true
    return (gameStars[before.id] ?: 0) > 0
}

/** Keeps the best result of [level]. */
internal fun AppState.keepGameStars(
    level: GameLevel,
    stars: Int,
) {
    if (stars > (gameStars[level.id] ?: 0)) gameStars[level.id] = stars
}
