package io.github.jerrycode777.structlens.features.game.free

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.FreeSiteSpec
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.buildingLevelText
import io.github.jerrycode777.structlens.core.game.keptFor
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.building.systemPrefersReducedMotion
import io.github.jerrycode777.structlens.features.game.GameButton
import io.github.jerrycode777.structlens.features.game.GameButtonKind
import io.github.jerrycode777.structlens.features.game.GameType
import io.github.jerrycode777.structlens.features.game.building.BuildingPlanScreen
import io.github.jerrycode777.structlens.features.game.gameColors
import io.github.jerrycode777.structlens.features.game.scene3d.GameBuilding3D
import io.github.jerrycode777.structlens.features.game.scene3d.buildingExaggeration
import io.github.jerrycode777.structlens.features.game.scene3d.finishedLookOfUse
import io.github.jerrycode777.structlens.features.game.signboard
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.free_change_clear
import io.github.jerrycode777.structlens.resources.free_change_clears
import io.github.jerrycode777.structlens.resources.free_change_keep
import io.github.jerrycode777.structlens.resources.game_3d_description
import io.github.jerrycode777.structlens.resources.game_mode_free
import org.jetbrains.compose.resources.stringResource

internal const val FREE_CLEAR_TAG = "free-clear"
internal const val FREE_CLEAR_CONFIRM_TAG = "free-clear-confirm"
internal const val FREE_CLEAR_KEEP_TAG = "free-clear-keep"

/**
 * What the player set up and built on the free site. The app keeps one while it runs, so a player who
 * walks back into the town finds their building where they left it when they come back.
 */
@Stable
internal class FreeSiteDraft {
    var spec by mutableStateOf(FreeSiteSpec().normalized())
    var step by mutableStateOf(FreeSetupStep.BUILDING)
    var building by mutableStateOf(false)
    var build by mutableStateOf(BuildingBuild())

    // The spec the build was made on, and so the grid its parts stand on.
    var builtOn by mutableStateOf<FreeSiteSpec?>(null)
}

/**
 * The free site, whole building: first "What do you want to build?", then the building screen on
 * the site that was set up, everything allowed and nothing counted. "Change building or test" goes
 * back to the set-up. The build is kept where it still fits the site as set up again; when a change
 * would drop parts, the player is told first. What was set up and built lives in [draft], which can
 * outlast the screen.
 */
@Composable
internal fun FreeBuildingScreen(
    onBack: () -> Unit,
    playerName: String?,
    reducedMotion: Boolean = systemPrefersReducedMotion(),
    modifier: Modifier = Modifier,
    draft: FreeSiteDraft = remember { FreeSiteDraft() },
) {
    var spec by draft::spec
    var step by draft::step
    var building by draft::building
    var build by draft::build
    var builtOn by draft::builtOn
    var warning by remember { mutableStateOf(false) }

    fun start() {
        // What was built stays where it still fits the site as it is now set up.
        build = build.keptFor(BuildingLevels.freeSite(spec))
        builtOn = spec
        building = true
        warning = false
    }

    Box(modifier.fillMaxSize()) {
        if (!building) {
            FreeBuildingSetup(
                spec = spec,
                onSpec = { spec = it },
                step = step,
                onStep = { step = it },
                onStart = {
                    // Parts that no longer fit are dropped; the player is told before that happens.
                    val kept = build.keptFor(BuildingLevels.freeSite(spec))
                    if (kept.parts.size < build.parts.size) warning = true else start()
                },
                onBack = onBack,
                playerName = playerName,
            )
        } else {
            val level = remember(spec) { BuildingLevels.freeSite(spec) }
            val words = buildingLevelText(level, LocalAppLanguage.current.content)
            val described = stringResource(Res.string.game_3d_description)
            // A new level for every spec: the screen starts afresh on it, with the build that was kept.
            key(spec) {
                BuildingPlanScreen(
                    level = level,
                    title = stringResource(Res.string.game_mode_free),
                    onBack = onBack,
                    brief = words.goal,
                    initialBuild = build,
                    reducedMotion = reducedMotion,
                    playerName = playerName,
                    onBuildChange = { build = it },
                    onChangeSetup = {
                        step = FreeSetupStep.BUILDING
                        building = false
                    },
                    view3d = { b, run, selected, onSelect, m, windStep, playing ->
                        GameBuilding3D(
                            level = level,
                            build = b,
                            selectedPartId = selected,
                            onSelect = onSelect,
                            description = described,
                            modifier = m,
                            run = run,
                            exaggeration = remember(run) { buildingExaggeration(run).toFloat() },
                            reducedMotion = reducedMotion,
                            windStep = windStep,
                            finished = run?.outcome == RunOutcome.STANDS && !playing,
                            look = finishedLookOfUse(spec.use),
                        )
                    },
                )
            }
        }
        if (warning) {
            ClearWarning(
                onClear = { start() },
                onKeep = {
                    // Back to the building as it was, on the plan it was built on.
                    builtOn?.let { spec = it }
                    start()
                },
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

/** Said before a change of plan drops parts that no longer fit: go on without them, or go back to the building as it was. */
@Composable
private fun ClearWarning(
    onClear: () -> Unit,
    onKeep: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM))) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            modifier =
                modifier
                    .align(Alignment.Center)
                    .padding(Spacing.Md)
                    .widthIn(max = 420.dp)
                    .testTag(FREE_CLEAR_TAG)
                    .signboard()
                    .padding(Spacing.Md),
        ) {
            Text(stringResource(Res.string.free_change_clears), style = GameType.body(), color = colors.signText)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                GameButton(stringResource(Res.string.free_change_keep), onKeep, Modifier.testTag(FREE_CLEAR_KEEP_TAG))
                GameButton(
                    stringResource(Res.string.free_change_clear),
                    onClear,
                    Modifier.testTag(FREE_CLEAR_CONFIRM_TAG),
                    kind = GameButtonKind.ACTION,
                )
            }
        }
    }
}

private const val SCRIM = 0.35f
