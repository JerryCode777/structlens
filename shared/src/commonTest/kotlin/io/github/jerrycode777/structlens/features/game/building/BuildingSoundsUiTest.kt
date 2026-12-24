package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.RunPhase
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import io.github.jerrycode777.structlens.core.sound.SoundCue
import io.github.jerrycode777.structlens.core.sound.SoundPlayer
import io.github.jerrycode777.structlens.features.game.GAME_TEST_TAG
import io.github.jerrycode777.structlens.features.game.GameSounds
import io.github.jerrycode777.structlens.features.game.LocalGameSounds
import io.github.jerrycode777.structlens.features.game.SwitchableGameSounds
import io.github.jerrycode777.structlens.features.game.cell
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * What a building sounds like as it is built and tested: a knock for a part put in place, a start for
 * the test, a gust or a rumble now and then while it plays, and one ending, a chime or a thud. The
 * cues are recorded instead of played.
 */
@OptIn(ExperimentalTestApi::class)
class BuildingSoundsUiTest {
    private val site = assertNotNull(BuildingLevels.byId("corner-shop"))

    /** Hears every cue the screen asks for. */
    private class Heard : GameSounds {
        val cues = mutableListOf<SoundCue>()
        override val enabled: Boolean = true

        override fun play(cue: SoundCue) {
            cues += cue
        }
    }

    private val heard = Heard()

    private fun ComposeUiTest.show(
        build: BuildingBuild = BuildingBuild(),
        still: Boolean = true,
    ) {
        setContentIn(AppLanguage.ENGLISH) {
            CompositionLocalProvider(LocalGameSounds provides heard) {
                Box(Modifier.requiredSize(1000.dp, 700.dp)) {
                    BuildingPlanScreen(site, "A corner shop", onBack = {}, initialBuild = build, reducedMotion = still)
                }
            }
        }
        waitForIdle()
        onNode(hasText("Take the job")).performClick()
        waitForIdle()
        heard.cues.clear()
    }

    @Test
    fun aPartPutInPlaceKnocks() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            val stage = onNode(hasTestTag(PLAN_STAGE_TAG))
            val point =
                stage.fetchSemanticsNode().config[PlanViewKey].cell(
                    site.grid.xs[0].toFloat(),
                    site.grid.ys[0].toFloat(),
                )
            stage.performTouchInput { click(point) }
            waitForIdle()
            assertEquals(listOf(SoundCue.PLACE), heard.cues)
        }

    @Test
    fun aTestStartsAndEndsInAThudWhenTheBuildingFalls() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val build = BuildingFixtures.frame(site)
            assertEquals(RunOutcome.COLLAPSES, simulateBuilding(site, build).outcome)
            show(build)
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitForIdle()
            assertEquals(listOf(SoundCue.TEST_START, SoundCue.COLLAPSE), heard.cues)
        }

    @Test
    fun whileATestPlaysTheWindAndTheShakingAreHeardNowAndThenAndTheFallOnce() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val build = BuildingFixtures.frame(site)
            val run = simulateBuilding(site, build)
            show(build, still = false)
            mainClock.autoAdvance = false
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            mainClock.advanceTimeBy(run.steps.size * BuildingPlayback.STEP_MILLIS.toLong() + 12_000)
            assertEquals(SoundCue.TEST_START, heard.cues.first())
            val loud = run.steps.count { it.phase == RunPhase.WIND || it.phase == RunPhase.QUAKE }
            val gusts = heard.cues.count { it == SoundCue.WIND || it == SoundCue.SHAKE }
            assertTrue(loud == 0 || gusts > 0, "the wind or the shaking is heard: $heard")
            // Every other step at most: now and then, never one continuous noise.
            assertTrue(gusts <= (loud + 1) / 2 + 2, "$gusts gusts for $loud steps")
            assertEquals(1, heard.cues.count { it == SoundCue.COLLAPSE }, "${heard.cues}")
            assertEquals(0, heard.cues.count { it == SoundCue.STANDS })
        }

    @Test
    fun aBuildingThatStandsChimesAndEachStarPops() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val build = shopThatStands()
            val run = simulateBuilding(site, build)
            assertEquals(RunOutcome.STANDS, run.outcome)
            show(build, still = false)
            mainClock.autoAdvance = false
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            mainClock.advanceTimeBy(run.steps.size * BuildingPlayback.STEP_MILLIS.toLong() + 1_000)
            assertEquals(SoundCue.TEST_START, heard.cues.first())
            assertEquals(1, heard.cues.count { it == SoundCue.STANDS }, "${heard.cues}")
            // Its stars pop one by one, each with a pop; with less motion they are simply there, unheard.
            mainClock.advanceTimeBy(3_000)
            assertEquals(run.stars, heard.cues.count { it == SoundCue.STAR }, "${heard.cues}")
            assertEquals(0, heard.cues.count { it == SoundCue.COLLAPSE })
        }

    @Test
    fun withTheSoundsOffNothingIsPlayed() {
        val played = mutableListOf<SoundCue>()
        val player =
            object : SoundPlayer {
                override fun play(cue: SoundCue) {
                    played += cue
                }

                override fun release() = Unit
            }
        val sounds = SwitchableGameSounds(player)
        sounds.play(SoundCue.TAP)
        sounds.enabled = false
        sounds.play(SoundCue.STANDS)
        assertEquals(listOf(SoundCue.TAP), played)
    }

    private fun shopThatStands(): BuildingBuild {
        val heavy = setOf("c-B-1-0", "c-B-2-0", "c-B-1-1", "c-B-2-1", "b-B-0-1", "b-B-0-2")
        val parts =
            BuildingFixtures.frame(site).parts.map { part ->
                when {
                    part.id !in heavy -> part
                    part is BuildingPart.Column -> part.copy(type = PartType.HEAVY_COLUMN)
                    part is BuildingPart.Beam -> part.copy(type = PartType.HEAVY_BEAM)
                    else -> part
                }
            }
        val walls =
            listOf(
                FrameLine(Axis.X, 1) to 0,
                FrameLine(Axis.X, 1) to 1,
                FrameLine(Axis.Y, 0) to 0,
                FrameLine(Axis.Y, 2) to 0,
            ).flatMap { (line, bay) -> (0..1).map { BuildingFixtures.wall(line, bay, it) } }
        return BuildingBuild(parts + walls)
    }
}
