package io.github.jerrycode777.structlens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.jerrycode777.structlens.core.coach.GameCoach
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.Chapter
import io.github.jerrycode777.structlens.core.game.FreeSiteSize
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GameLevels
import io.github.jerrycode777.structlens.core.game.GameStory
import io.github.jerrycode777.structlens.core.game.buildingLevelText
import io.github.jerrycode777.structlens.core.game.levelText
import io.github.jerrycode777.structlens.features.game.GameCoachSlot
import io.github.jerrycode777.structlens.features.game.GameFreeSiteScreen
import io.github.jerrycode777.structlens.features.game.GameLevelScreen
import io.github.jerrycode777.structlens.features.game.GameMapScreen
import io.github.jerrycode777.structlens.features.game.GameNameCard
import io.github.jerrycode777.structlens.features.game.GamePlayer
import io.github.jerrycode777.structlens.features.game.GameStanding
import io.github.jerrycode777.structlens.features.game.GameTitleScreen
import io.github.jerrycode777.structlens.features.game.GameTutorialScreen
import io.github.jerrycode777.structlens.features.game.MapBuilding
import io.github.jerrycode777.structlens.features.game.building.BuildingPlanScreen
import io.github.jerrycode777.structlens.features.game.coach.GameBuildingCoachPanel
import io.github.jerrycode777.structlens.features.game.coach.GameCoachPanel
import io.github.jerrycode777.structlens.features.game.scene3d.GameBuilding3D
import io.github.jerrycode777.structlens.features.game.scene3d.buildingExaggeration
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.game_3d_description
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/*
 * The building game in the app: its title, which is where the app opens, its map of levels and one
 * level. The game stands beside the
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

/**
 * The title of the game, which is where the app opens, as a game opens: Play goes on where the player
 * left off, and the modes lead to the levels, to the free site, and to the professional mode, which is
 * the screening of a real house with everything behind its drawing start as it was.
 */
@Composable
internal fun GameTitleDestination(shown: Shown) {
    val state = shown.state
    LoadGameProgress(state)
    val progress by state.services.gameProgress.progress
        .collectAsState()
    val levels = GameLevels.all
    // Play leads to the first open level not passed yet, the whole buildings after the levels drawn as
    // one frame; once every open one is passed, to the last.
    val next: PlayStop =
        levels
            .firstOrNull {
                progress.isUnlocked(it) && progress.starsOf(it.id) == 0
            }?.let { PlayStop(it.number, Screen.GameLevel(it.id)) }
            ?: BuildingLevels.all
                .firstOrNull { progress.isUnlocked(it) && progress.starsOf(it.id) == 0 }
                ?.let { PlayStop(it.number, Screen.GameBuilding(it.id)) }
            ?: BuildingLevels.all
                .lastOrNull {
                    progress.isUnlocked(
                        it,
                    )
                }?.let { PlayStop(it.number, Screen.GameBuilding(it.id)) }
            ?: levels.last { progress.isUnlocked(it) }.let { PlayStop(it.number, Screen.GameLevel(it.id)) }
    // A new player starts with the tutorial. One who already earned stars, in a file written before the
    // tutorial existed, is not sent back to it; it can still be replayed from the title.
    val needsTutorial = !progress.tutorialDone && progress.totalStars == 0
    val tutorial = { state.navigator.jumpTo(Screen.Game, Screen.GameLevel(GameLevels.TRAINING_ID)) }
    // The card that asks the player's name: before the first day at the firm, or to change it.
    var naming by remember { mutableStateOf<Naming?>(null) }
    Box(Modifier.fillMaxSize()) {
        GameTitleScreen(
            standing =
                GameStanding(
                    nextLevel = next.number,
                    stars = progress.totalStars,
                    levels = levels.size + BuildingLevels.all.size,
                    starsToFreeSite = (FREE_SITE_STARS - progress.totalStars).coerceAtLeast(0),
                    training = needsTutorial,
                ),
            // The first time, the tutorial on the training site; after it, the level the player is at. Either
            // way with the map under it: back from a level shows where it stands among the others.
            onPlay = {
                when {
                    // A new player is asked their name first, unless they already gave one.
                    needsTutorial && progress.playerName == null -> naming = Naming.FIRST_DAY

                    needsTutorial -> tutorial()

                    else -> state.navigator.jumpTo(Screen.Game, next.screen)
                }
            },
            player =
                GamePlayer(
                    name = progress.playerName,
                    rank = GameStory.rankTitle(GameStory.rankOf(progress), shown.language.content),
                ),
            onChangeName = { naming = Naming.CHANGE },
            onReplayTutorial = tutorial.takeUnless { needsTutorial },
            onLevels = { state.navigator.jumpTo(Screen.Game) },
            onFreeSite = { state.navigator.jumpTo(Screen.GameLevel(GameLevels.SANDBOX_ID)) },
            // The professional mode is the screening as it is: its drawing start, and nothing of the game.
            onProfessional = { state.navigator.jumpTo(Screen.Start) },
            language = shown.language,
            onLanguageChange = state.settings::selectLanguage,
            onOpenSettings = { state.navigator.open(Screen.Settings) },
        )
        naming?.let { asking ->
            GameNameCard(
                initial = progress.playerName,
                firstTime = asking == Naming.FIRST_DAY,
                onDone = { name ->
                    naming = null
                    // Kept on this device only; saved on the app's scope, which outlives this card.
                    if (name != null || asking == Naming.CHANGE) {
                        state.scope.launch { state.services.gameProgress.setPlayerName(name ?: progress.playerName) }
                    }
                    if (asking == Naming.FIRST_DAY) tutorial()
                },
                onCancel = { naming = null },
            )
        }
    }
}

/** Where Play leads: the number of the level and its screen. */
private data class PlayStop(
    val number: Int,
    val screen: Screen,
)

/** Why the name card is open: before the first day at the firm, or to change the name. */
private enum class Naming { FIRST_DAY, CHANGE }

/**
 * How many stars open the free site. Before that the levels teach what the parts do; a site with no
 * lesson comes after. A game value.
 */
internal const val FREE_SITE_STARS = 3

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
        // The whole buildings, after the levels drawn as one frame, under their own chapter.
        buildings =
            BuildingLevels.all.map { level ->
                MapBuilding(
                    level = level,
                    title = buildingLevelText(level, language).title,
                    stars = progress.starsOf(level.id),
                    open = state.gameSkipAhead || progress.isUnlocked(level),
                    onOpen = { state.navigator.open(Screen.GameBuilding(level.id)) },
                )
            },
        buildingsChapter = GameStory.chapterCard(Chapter.WHOLE_BUILDINGS, language),
        // Held, the title opens the whole buildings for testing; nothing on the map says so.
        onSkipAhead = { state.gameSkipAhead = true },
        // The story's chapters: each card stands before the first level of its chapter.
        chapterOf = { level ->
            Chapter.entries
                .filter { it != Chapter.WHOLE_BUILDINGS }
                .firstOrNull { it.levels.first == level.number }
                ?.let { GameStory.chapterCard(it, language) }
        },
        // Back from the map is back to the title, at any width.
        onBack = { state.navigator.back() },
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
    val level =
        when (screen.levelId) {
            // The free site, once enough stars have been earned to open it. Its screen sets its own size and test.
            GameLevels.SANDBOX_ID -> {
                GameLevels.freeSite(FreeSiteSize.MEDIUM).takeIf {
                    progress.totalStars >=
                        FREE_SITE_STARS
                }
            }

            // The training site, played as the tutorial below.
            GameLevels.TRAINING_ID -> {
                GameLevels.training
            }

            else -> {
                GameLevels.byId(screen.levelId)?.takeIf { progress.isUnlocked(it) }
            }
        }
    if (level == null) {
        LaunchedEffect(screen) { state.navigator.replace(Screen.Game) }
        return
    }
    // The free site has a screen of its own, with the size of the site and the loads of its test to set.
    if (level.id == GameLevels.SANDBOX_ID) {
        GameFreeSiteScreen(onBack = { state.navigator.back() })
        return
    }
    // The training site is the tutorial: always open, played again from its first step each time. Going on
    // and leaving early both count as done, so a player is never sent back to it by Play.
    if (level.id == GameLevels.TRAINING_ID) {
        GameTutorialScreen(
            playerName = progress.playerName,
            // Saved on the app's own scope: this screen is left at once, and its scope with it.
            onDone = {
                state.scope.launch { state.services.gameProgress.markTutorialDone() }
                state.navigator.replace(Screen.GameLevel(GameLevels.all.first().id))
            },
            onSkip = {
                state.scope.launch { state.services.gameProgress.markTutorialDone() }
                state.navigator.back()
            },
        )
        return
    }
    val words = levelText(level, shown.language.content)
    val next = GameLevels.all.firstOrNull { it.number == level.number + 1 }
    val coach = state.services.gameCoach(shown.hasKey)
    GameLevelScreen(
        playerName = progress.playerName,
        level = level,
        title = words.title,
        brief = words.goal,
        lesson = words.lesson,
        hint = words.hint,
        onBack = { state.navigator.back() },
        onResult = { run -> scope.launch { state.services.gameProgress.record(run) } },
        onNext = next?.takeIf { progress.isUnlocked(it) }?.let { { state.navigator.replace(Screen.GameLevel(it.id)) } },
        coach = gameCoachSlot(level, coach) { state.navigator.open(Screen.Settings) },
    )
}

/**
 * The coach's panel on a level's result, where it waits behind "Why?": folded to the first
 * sentence of the game's reading, with "More" for the rest, under its own heading beside the
 * firm's senior.
 */
internal fun gameCoachSlot(
    level: GameLevel,
    coach: GameCoach?,
    onOpenSettings: () -> Unit,
): GameCoachSlot =
    { build, run, onHighlight, onPropose ->
        GameCoachPanel(
            level = level,
            build = build,
            run = run,
            coach = coach,
            onHighlight = onHighlight,
            onOpenSettings = onOpenSettings,
            onPropose = onPropose,
            collapsed = true,
            headed = true,
        )
    }

/**
 * A level of the game that is a whole building, in plan and storeys. One that does not exist, or is not
 * open yet, leads back to the map.
 */
@Composable
internal fun GameBuildingDestination(
    shown: Shown,
    screen: Screen.GameBuilding,
) {
    val state = shown.state
    LoadGameProgress(state)
    val progress by state.services.gameProgress.progress
        .collectAsState()
    if (!state.gameProgressLoaded) return
    val level = BuildingLevels.byId(screen.levelId)?.takeIf { state.gameSkipAhead || progress.isUnlocked(it) }
    if (level == null) {
        LaunchedEffect(screen) { state.navigator.replace(Screen.Game) }
        return
    }
    val words = buildingLevelText(level, shown.language.content)
    // The next whole building once it is open; after the last one, the map.
    val next = BuildingLevels.all.firstOrNull { it.number == level.number + 1 }
    val coach = state.services.gameCoach(shown.hasKey)
    val described = stringResource(Res.string.game_3d_description)
    BuildingPlanScreen(
        level = level,
        title = words.title,
        onBack = { state.navigator.back() },
        brief = words.goal,
        lesson = words.lesson,
        hint = words.hint,
        playerName = progress.playerName,
        // Saved on the app's own scope: the player may leave the level at once.
        onResult = { run -> state.scope.launch { state.services.gameProgress.record(run) } },
        onNext =
            if (next == null) {
                { state.navigator.replace(Screen.Game) }
            } else {
                next
                    .takeIf { state.gameSkipAhead || progress.isUnlocked(it) }
                    ?.let { { state.navigator.replace(Screen.GameBuilding(it.id)) } }
            },
        // The building in 3D, moved by its test as much larger as the frame levels draw it, and saying so.
        view3d = { build, run, selected, onSelect, modifier ->
            GameBuilding3D(
                level = level,
                build = build,
                selectedPartId = selected,
                onSelect = onSelect,
                description = described,
                modifier = modifier,
                run = run,
                exaggeration = buildingExaggeration(run).toFloat(),
            )
        },
        coach = { build, run, onHighlight ->
            GameBuildingCoachPanel(
                level = level,
                build = build,
                run = run,
                coach = coach,
                onHighlight = onHighlight,
                onOpenSettings = { state.navigator.open(Screen.Settings) },
                collapsed = true,
                headed = true,
            )
        },
    )
}
