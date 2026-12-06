package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import io.github.jerrycode777.structlens.core.game.GameStory
import io.github.jerrycode777.structlens.features.game.scene3d.GameBuilding3D
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.game_3d_description
import io.github.jerrycode777.structlens.resources.game_btut_look_3d
import org.jetbrains.compose.resources.stringResource

/**
 * The game's tutorial: the player's first day at the firm, on a building, with the hand. [onDone] when
 * the player has seen it stand and goes on; [onSkip] when they leave it before that. Opening it again
 * starts it again.
 */
@Composable
fun BuildingTutorialScreen(
    onDone: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false,
    playerName: String? = null,
    // What the way out after the last step says, when it is not "Next level": a replay only goes back to the town.
    nextLabel: String? = null,
) {
    val language = LocalAppLanguage.current.content
    val look3d = stringResource(Res.string.game_btut_look_3d)
    val guide = remember(language, look3d) { BuildingGuide.fromCore(language, look3d) }
    val day = remember(language, playerName) { GameStory.firstDay(language, playerName) }
    val described = stringResource(Res.string.game_3d_description)
    BuildingPlanScreen(
        level = guide.level,
        title = day.title,
        onBack = onSkip,
        nextLabel = nextLabel,
        modifier = modifier,
        brief = day.line,
        initialBuild = guide.start,
        reducedMotion = reducedMotion,
        playerName = playerName,
        guide = guide,
        onGuideDone = onDone,
        onSkipGuide = onSkip,
        view3d = { build, run, selected, onSelect, m, windStep, _ ->
            GameBuilding3D(
                level = guide.level,
                build = build,
                selectedPartId = selected,
                onSelect = onSelect,
                description = described,
                modifier = m,
                run = run,
                exaggeration = (run?.let { BuildingPlayback(it).exaggeration } ?: 1).toFloat(),
                reducedMotion = reducedMotion,
                windStep = windStep,
            )
        },
    )
}
