package io.github.jerrycode777.structlens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.Chapter
import io.github.jerrycode777.structlens.core.game.FREE_SITE_XP
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GameProgress
import io.github.jerrycode777.structlens.core.game.GameStory
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.buildingLevelText
import io.github.jerrycode777.structlens.core.game.levelLessonShort
import io.github.jerrycode777.structlens.core.game.opensFreeSite
import io.github.jerrycode777.structlens.core.game.requiredXp
import io.github.jerrycode777.structlens.features.building.systemPrefersReducedMotion
import io.github.jerrycode777.structlens.features.game.GameMapScreen
import io.github.jerrycode777.structlens.features.game.GameNameCard
import io.github.jerrycode777.structlens.features.game.GamePlayer
import io.github.jerrycode777.structlens.features.game.GameStanding
import io.github.jerrycode777.structlens.features.game.GameStoryIntro
import io.github.jerrycode777.structlens.features.game.GameTitleScreen
import io.github.jerrycode777.structlens.features.game.MapBuilding
import io.github.jerrycode777.structlens.features.game.TownPlace
import io.github.jerrycode777.structlens.features.game.TownWalker
import io.github.jerrycode777.structlens.features.game.building.BuildingPlanScreen
import io.github.jerrycode777.structlens.features.game.building.BuildingTutorialScreen
import io.github.jerrycode777.structlens.features.game.clientLookOf
import io.github.jerrycode777.structlens.features.game.coach.GameBuildingCoachPanel
import io.github.jerrycode777.structlens.features.game.free.FreeBuildingScreen
import io.github.jerrycode777.structlens.features.game.gameColors
import io.github.jerrycode777.structlens.features.game.scene3d.GameBuilding3D
import io.github.jerrycode777.structlens.features.game.scene3d.buildingExaggeration
import io.github.jerrycode777.structlens.features.welcome.GuidedScreen
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.back_to_town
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
 * Professional mode's start board, with its guide over it: shown by itself the first time, until it
 * is seen to its end or skipped, and again whenever [board] asks for it. Whether it was seen is kept
 * with the game's own progress, as its tutorial is.
 */
@Composable
internal fun ProfessionalStart(
    state: AppState,
    board: @Composable (onOpenGuide: () -> Unit) -> Unit,
) {
    LoadGameProgress(state)
    val progress by state.services.gameProgress.progress
        .collectAsState()
    var replay by rememberSaveable { mutableStateOf(false) }
    val firstVisit = state.gameProgressLoaded && !progress.professionalGuideDone
    GuidedScreen(
        showGuide = replay || firstVisit,
        onCloseGuide = {
            replay = false
            state.scope.launch { state.services.gameProgress.markProfessionalGuideDone() }
        },
    ) { board { replay = true } }
}

/**
 * The title of the game, which is where the app opens, as a game opens. Play leads into the town, where the
 * player walks the engineer to a level's plot, to the training site, to the free site, or to their real
 * home, where the professional mode begins. A new player gives their name first, and in the town the firm's
 * senior asks whether they want to learn the basics on the training site.
 */
@Composable
internal fun GameTitleDestination(shown: Shown) {
    val state = shown.state
    LoadGameProgress(state)
    val progress by state.services.gameProgress.progress
        .collectAsState()
    // The campaign: every level is a whole building, in plan, frame and 3D.
    val levels = BuildingLevels.all
    // The line under Play names the first open level not passed yet; once every open one is passed, the last open.
    val next =
        levels.firstOrNull { progress.isUnlocked(it) && progress.starsOf(it.id) == 0 }
            ?: levels.last { progress.isUnlocked(it) }
    // A new player is offered the tutorial, in the town. One who already earned stars, in a file written
    // before the tutorial existed, is not; it can still be replayed from the title or the training site.
    val needsTutorial = needsTutorial(progress)
    val tutorial = { state.navigator.jumpTo(Screen.Game, Screen.GameLevel(BuildingLevels.TRAINING_ID)) }
    val town = { state.navigator.jumpTo(Screen.Game) }
    // The card that asks the player's name: before the first day at the firm, or to change it.
    var naming by remember { mutableStateOf<Naming?>(null) }
    var replayStory by rememberSaveable { mutableStateOf(false) }
    // The progress decides what opens first, the story or the title: until it is read, only the sky.
    if (!state.gameProgressLoaded) {
        Box(Modifier.fillMaxSize().background(gameColors().skyBottom))
        return
    }
    // The first day: the name, unless it was given, then the town, where the senior offers the tutorial. A
    // player who answered him this run, and put the tutorial off, is not asked their name again.
    val firstDay = {
        if (progress.playerName == null && !state.gameTrainingAsked) naming = Naming.FIRST_DAY else town()
    }
    // The opening story: by itself for a new player, who has not seen it; again when asked.
    val firstStory = !progress.storySeen && needsTutorial
    Box(Modifier.fillMaxSize()) {
        GameTitleScreen(
            standing =
                GameStanding(
                    nextLevel = next.number,
                    stars = progress.totalStars,
                    training = needsTutorial,
                ),
            // The town: the player walks the engineer to where they want to go.
            onPlay = {
                // A new player is asked their name first, unless they already gave one.
                if (needsTutorial) firstDay() else town()
            },
            player =
                GamePlayer(
                    name = progress.playerName,
                    rank = GameStory.rankTitle(GameStory.rankOf(progress), shown.language.content),
                ),
            onChangeName = { naming = Naming.CHANGE },
            onReplayTutorial = tutorial.takeUnless { needsTutorial },
            onWatchStory = { replayStory = true },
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
                    if (asking == Naming.FIRST_DAY) town()
                },
                onCancel = { naming = null },
            )
        }
        if (replayStory || firstStory) {
            val seen = { state.scope.launch { state.services.gameProgress.markStorySeen() } }
            GameStoryIntro(
                // "Let's build": a new player goes on to the first day; a replay ends on the title.
                onDone = {
                    seen()
                    if (replayStory) {
                        replayStory = false
                    } else if (needsTutorial) {
                        firstDay()
                    }
                },
                onSkip = {
                    seen()
                    replayStory = false
                },
            )
        }
    }
}

/**
 * True for a player who has not had the tutorial: not played to its end nor left, and no stars earned, as a
 * file written before the tutorial existed may hold.
 */
private fun needsTutorial(progress: GameProgress): Boolean = !progress.tutorialDone && progress.totalStars == 0

/** Why the name card is open: before the first day at the firm, or to change the name. */
private enum class Naming { FIRST_DAY, CHANGE }

/** The levels, with the stars earned in each and which are open. */
@Composable
internal fun GameMapDestination(shown: Shown) {
    val state = shown.state
    LoadGameProgress(state)
    val progress by state.services.gameProgress.progress
        .collectAsState()
    GameTownWithItsPlaces(shown, progress, enterHome = { state.navigator.jumpTo(Screen.Start) })
}

/**
 * The town itself, with its levels and its places. The player's real home opens at once with [enterHome]:
 * AI Vision inside reads through the contest demo access, unless the player saved their own key. With the
 * demo access turned off and no key, the screens inside say that nothing is read and offer the labelled example.
 */
@Composable
private fun GameTownWithItsPlaces(
    shown: Shown,
    progress: GameProgress,
    enterHome: () -> Unit,
) {
    val state = shown.state
    val language = shown.language.content
    GameMapScreen(
        buildings =
            BuildingLevels.all.map { level ->
                MapBuilding(
                    level = level,
                    title = buildingLevelText(level, language).title,
                    stars = progress.starsOf(level.id),
                    open = state.gameSkipAhead || progress.isUnlocked(level),
                    xpNeeded = requiredXp(level),
                    onOpen = { state.navigator.open(Screen.GameBuilding(level.id)) },
                    lesson = levelLessonShort(level.id, language),
                )
            },
        // The story's chapters: each card stands before the first level of its chapter.
        buildingChapterOf = { level ->
            Chapter.entries
                .firstOrNull { it.levels.first == level.number }
                ?.let { GameStory.chapterCard(it, language) }
        },
        // Held, the title opens every level for testing; nothing on the map says so.
        onSkipAhead = { state.gameSkipAhead = true },
        // Back from the map is back to the title, at any width.
        onBack = { state.navigator.back() },
        wide = shown.wide,
        // The engineer walks on from where they were left, to the plot a passed level opened.
        walker = state.gameTownWalker,
        onWalker = { state.gameTownWalker = it },
        reducedMotion = systemPrefersReducedMotion(),
        opensOnArrival = state.gameTownOpens,
        onArrived = { state.gameTownOpens = null },
        // The town's own places: the training site, always open, plays the tutorial; the player's real home
        // opens the professional mode, the only way into it from the game; the free site opens once enough
        // experience is earned.
        onTrainingSite = { state.navigator.open(Screen.GameLevel(BuildingLevels.TRAINING_ID)) },
        onOwnHome = enterHome,
        onFreeSite = { state.navigator.open(Screen.GameLevel(BuildingLevels.FREE_SITE_ID)) },
        experience = progress.experience,
        freeSiteXpNeeded = FREE_SITE_XP,
        // A new player's first day: the senior asks, once a run, whether they want to learn the basics.
        // Either answer leaves level 1 open; yes walks the engineer to the training site and opens it.
        askTraining = needsTutorial(progress) && !state.gameTrainingAsked,
        onTrainingAnswer = { state.gameTrainingAsked = true },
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
    // Until the progress has been read nothing is known about which levels are open: nothing is shown.
    if (!state.gameProgressLoaded) return
    when (screen.levelId) {
        // The free site, once enough experience has been earned to open it. Its screen sets its own size and test.
        BuildingLevels.FREE_SITE_ID -> {
            if (!opensFreeSite(progress)) {
                LaunchedEffect(screen) { state.navigator.replace(Screen.Game) }
            } else {
                // The whole building, set up first: what to build and what the test brings.
                // Kept by the app: back in the town and in again, the building is where it was left.
                FreeBuildingScreen(
                    onBack = { state.navigator.back() },
                    playerName = progress.playerName,
                    draft = state.freeSite,
                )
            }
        }

        // The training site is the tutorial, played on a whole building: always open, played again from its
        // first step each time. Going on and leaving early both count as done, so a player is never sent back
        // to it by Play.
        BuildingLevels.TRAINING_ID -> {
            // A first day leads on to level 1; a replay of it only back to the town, where the player was.
            val firstDay = !progress.tutorialDone
            BuildingTutorialScreen(
                playerName = progress.playerName,
                reducedMotion = systemPrefersReducedMotion(),
                nextLabel = stringResource(Res.string.back_to_town).takeUnless { firstDay },
                // Saved on the app's own scope: this screen is left at once, and its scope with it.
                // The first time, on to level 1 through the town: the engineer walks there from the training
                // site, and it opens.
                onDone = {
                    state.scope.launch { state.services.gameProgress.markTutorialDone() }
                    if (firstDay) {
                        state.gameTownWalker = TownWalker(TownPlace.TRAINING_SITE.id, reached = null)
                        state.gameTownOpens = BuildingLevels.all.first().id
                    }
                    state.navigator.toTheTown()
                },
                onSkip = {
                    state.scope.launch { state.services.gameProgress.markTutorialDone() }
                    state.navigator.back()
                },
            )
        }

        // The levels drawn as one elevation are no longer played: a level of the campaign by the same id
        // opens as a whole building, and anything else leads back to the map.
        else -> {
            LaunchedEffect(screen) {
                state.navigator.replace(
                    BuildingLevels.byId(screen.levelId)?.let { Screen.GameBuilding(it.id) } ?: Screen.Game,
                )
            }
        }
    }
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
    val coach = state.services.gameCoach(shown.aiAvailable)
    val described = stringResource(Res.string.game_3d_description)
    BuildingPlanScreen(
        level = level,
        title = words.title,
        onBack = { state.navigator.back() },
        brief = words.goal,
        lesson = words.lesson,
        hint = words.hint,
        playerName = progress.playerName,
        reducedMotion = systemPrefersReducedMotion(),
        // Saved on the app's own scope: the player may leave the level at once.
        onResult = { run -> state.scope.launch { state.services.gameProgress.record(run) } },
        // On through the town: the engineer walks from this plot, now finished, to the next, and it opens.
        onNext =
            if (next == null) {
                { state.navigator.toTheTown() }
            } else {
                next
                    .takeIf { state.gameSkipAhead || progress.isUnlocked(it) }
                    ?.let {
                        {
                            state.gameTownOpens = it.id
                            state.navigator.toTheTown()
                        }
                    }
            },
        // After the last level there is no next one: the way on is back to the town, and says so.
        nextLabel = stringResource(Res.string.back_to_town).takeIf { next == null },
        // The building in 3D, moved by its test as much larger as the frame levels draw it, and saying so.
        view3d = { build, run, selected, onSelect, modifier, windStep, playing ->
            GameBuilding3D(
                level = level,
                build = build,
                selectedPartId = selected,
                onSelect = onSelect,
                description = described,
                modifier = modifier,
                run = run,
                exaggeration = remember(run) { buildingExaggeration(run).toFloat() },
                windStep = windStep,
                // Once a test that passed has played, the building is shown finished, with its client in it.
                finished = run?.outcome == RunOutcome.STANDS && !playing,
                client = clientLookOf(level.id),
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
        // The senior's help offers to ask him why a test failed only when there is an AI model to ask.
        coachAnswers = coach != null,
    )
}
