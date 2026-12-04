package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import io.github.jerrycode777.structlens.core.game.GameStory
import io.github.jerrycode777.structlens.features.game.scene3d.GameBuilding3D
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.game_btut_after_fall
import io.github.jerrycode777.structlens.resources.game_btut_finish
import io.github.jerrycode777.structlens.resources.game_btut_look_3d
import io.github.jerrycode777.structlens.resources.game_btut_pick_beam
import io.github.jerrycode777.structlens.resources.game_btut_pick_column
import io.github.jerrycode777.structlens.resources.game_btut_pick_heavy
import io.github.jerrycode777.structlens.resources.game_btut_pick_remove
import io.github.jerrycode777.structlens.resources.game_btut_pick_slab
import io.github.jerrycode777.structlens.resources.game_btut_place_beam
import io.github.jerrycode777.structlens.resources.game_btut_place_first
import io.github.jerrycode777.structlens.resources.game_btut_place_heavy
import io.github.jerrycode777.structlens.resources.game_btut_place_second
import io.github.jerrycode777.structlens.resources.game_btut_place_slab
import io.github.jerrycode777.structlens.resources.game_btut_take_beam
import io.github.jerrycode777.structlens.resources.game_btut_test
import io.github.jerrycode777.structlens.resources.game_btut_test_again
import io.github.jerrycode777.structlens.resources.game_btut_watch
import io.github.jerrycode777.structlens.resources.game_building_view_3d
import org.jetbrains.compose.resources.stringResource

/** The tutorial's lines in the language of the app. */
@Composable
internal fun rememberBuildingGuideWords(): BuildingGuideWords =
    BuildingGuideWords(
        pickColumn = stringResource(Res.string.game_btut_pick_column),
        placeFirst = stringResource(Res.string.game_btut_place_first),
        placeSecond = stringResource(Res.string.game_btut_place_second),
        pickBeam = stringResource(Res.string.game_btut_pick_beam),
        placeBeam = stringResource(Res.string.game_btut_place_beam),
        pickSlab = stringResource(Res.string.game_btut_pick_slab),
        placeSlab = stringResource(Res.string.game_btut_place_slab),
        test = stringResource(Res.string.game_btut_test),
        watch = stringResource(Res.string.game_btut_watch),
        afterFall = stringResource(Res.string.game_btut_after_fall),
        pickRemove = stringResource(Res.string.game_btut_pick_remove),
        takeBeam = stringResource(Res.string.game_btut_take_beam),
        pickHeavy = stringResource(Res.string.game_btut_pick_heavy),
        placeHeavy = stringResource(Res.string.game_btut_place_heavy),
        testAgain = stringResource(Res.string.game_btut_test_again),
        look3d = stringResource(Res.string.game_btut_look_3d),
        finish = stringResource(Res.string.game_btut_finish),
    )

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
) {
    val language = LocalAppLanguage.current.content
    val words = rememberBuildingGuideWords()
    val guide = remember(words) { BuildingGuide.firstDay(words) }
    val day = remember(language, playerName) { GameStory.firstDay(language, playerName) }
    val described = stringResource(Res.string.game_building_view_3d)
    BuildingPlanScreen(
        level = guide.level,
        title = day.title,
        onBack = onSkip,
        modifier = modifier,
        brief = day.line,
        initialBuild = guide.start,
        reducedMotion = reducedMotion,
        playerName = playerName,
        guide = guide,
        onGuideDone = onDone,
        onSkipGuide = onSkip,
        view3d = { build, run, selected, onSelect, m ->
            GameBuilding3D(
                level = guide.level,
                build = build,
                selectedPartId = selected,
                onSelect = onSelect,
                description = described,
                modifier = m,
                run = run,
                exaggeration = (run?.let { BuildingPlayback(it).exaggeration } ?: 1).toFloat(),
            )
        },
    )
}
