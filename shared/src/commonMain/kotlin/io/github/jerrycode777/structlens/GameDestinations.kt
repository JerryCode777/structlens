package io.github.jerrycode777.structlens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import io.github.jerrycode777.structlens.core.game.GameLevels
import io.github.jerrycode777.structlens.core.game.levelText
import io.github.jerrycode777.structlens.features.game.GameLevelScreen
import io.github.jerrycode777.structlens.features.game.GameMapScreen
import io.github.jerrycode777.structlens.features.game.coach.GameCoachPanel
import kotlinx.coroutines.launch

/*
 * The building game in the app: its list of levels and one level. The game stands beside the
 * assessments. It reads no assessment and writes none, and nothing of an assessment reads it; its
 * progress is kept in a file of its own.
 */

/** Reads the progress of the game from its file, once in a run of the app, before any of it is shown. */
@Composable
private fun LoadGameProgress(state: AppState) {
    LaunchedEffect(Unit) {
        if (!state.gameProgressLoaded) {
            state.services.gameProgress.load()
            state.gameProgressLoaded = true
        }
    }
}

/** The levels, with the stars earned in each and which are open. */
@Composable
internal fun GameMapDestination(shown: Shown) {
    val state = shown.state
    LoadGameProgress(state)
    val progress by state.services.gameProgress.progress
        .collectAsState()
    val language = shown.language.content
    GameMapScreen(
        levels = GameLevels.all,
        titleOf = { levelText(it, language).title },
        starsOf = { progress.starsOf(it.id) },
        isOpen = { progress.isUnlocked(it) },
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
    LoadGameProgress(state)
    val progress by state.services.gameProgress.progress
        .collectAsState()
    val scope = rememberCoroutineScope()
    // Until the progress has been read nothing is known about which levels are open: nothing is shown.
    if (!state.gameProgressLoaded) return
    val level = GameLevels.byId(screen.levelId)?.takeIf { progress.isUnlocked(it) }
    if (level == null) {
        LaunchedEffect(screen) { state.navigator.replace(Screen.Game) }
        return
    }
    val words = levelText(level, shown.language.content)
    val next = GameLevels.all.firstOrNull { it.number == level.number + 1 }
    val coach = state.services.gameCoach(shown.hasKey)
    GameLevelScreen(
        level = level,
        title = words.title,
        brief = words.goal,
        lesson = words.lesson,
        hint = words.hint,
        onBack = { state.navigator.back() },
        onResult = { run -> scope.launch { state.services.gameProgress.record(run) } },
        onNext = next?.takeIf { progress.isUnlocked(it) }?.let { { state.navigator.replace(Screen.GameLevel(it.id)) } },
        coach = { build, run, onHighlight, onPropose ->
            GameCoachPanel(
                level = level,
                build = build,
                run = run,
                coach = coach,
                onHighlight = onHighlight,
                onOpenSettings = { state.navigator.open(Screen.Settings) },
                onPropose = onPropose,
            )
        },
    )
}
