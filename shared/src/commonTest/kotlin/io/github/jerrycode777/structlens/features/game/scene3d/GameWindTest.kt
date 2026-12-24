package io.github.jerrycode777.structlens.features.game.scene3d

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingRunStep
import io.github.jerrycode777.structlens.core.game.RunPhase
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.game.windFlutter
import io.github.jerrycode777.structlens.features.game.windGust
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The wind in the 3D view while a wind step plays: decoration that shows it blowing. */
@OptIn(ExperimentalTestApi::class)
class GameWindTest {
    private val windy = BuildingLevels.all.first { it.wind > 0.0 }

    @Test
    fun theGustsStayBetweenABreezeAndAFullBlowAndComeAgainTheSame() {
        val gusts = (0 until 200).map { windGust(it * 0.05f) }
        assertTrue(gusts.all { it in 0.3f..1f }, "$gusts")
        assertTrue(gusts.max() - gusts.min() > 0.4f, "It gusts, not a steady push")
        assertEquals(windGust(1.234f), windGust(1.234f))
        assertTrue((0 until 200).all { windFlutter(it * 0.05f) in -1f..1f })
    }

    @Test
    fun theStreaksDriftTowardsThePositiveEndOfTheWindsAxis() {
        val scene = buildingScene(windy, BuildingBuild())
        for ((axis, along) in listOf(Axis.X to { p: P3 -> p.x }, Axis.Y to { p: P3 -> -p.z })) {
            val now = windStreaks(scene, Wind3D(axis, 1f, 2f))
            val soon = windStreaks(scene, Wind3D(axis, 1f, 2.05f))
            assertTrue(now.isNotEmpty())
            // Every streak points along the wind, and nearly every one has moved on along it (one may have
            // come round to the start of its run again).
            assertTrue(now.all { along(it.b) > along(it.a) }, "$axis")
            val onwards = now.zip(soon).count { (a, b) -> along(b.b) > along(a.b) }
            assertTrue(onwards >= now.size - 2, "$axis: $onwards of ${now.size}")
            // Across the wind they stay where they are.
            val across = { p: P3 -> if (axis == Axis.X) p.z else p.x }
            assertTrue(now.zip(soon).all { (a, b) -> across(a.b) == across(b.b) && a.b.y == b.b.y })
        }
    }

    @Test
    fun noWindNoStreaksAndALightWindStillShows() {
        val scene = buildingScene(windy, BuildingBuild())
        assertTrue(windStreaks(scene, Wind3D(Axis.X, 0f, 1f)).all { it.alpha == 0f })
        assertTrue(windStreaks(scene, Wind3D(Axis.X, 0.3f, 1f)).any { it.alpha > 0.3f })
    }

    @Test
    fun withLessMotionTheWindStandsStillAndNothingFlaps() {
        val still = Wind3D(Axis.X, 0.8f, seconds = 0f, still = true)
        assertEquals(0f, still.flutter)
        assertEquals(0.8f, still.strength)
        // The crown still leans and the flag still blows out: the wind is seen, only not moving.
        assertTrue(swayed(SolidKind.CROWN, 0f, 3.5f, 0f, still).x > 0.2f)
    }

    @Test
    fun theCrownLeansAlongTheWindTheFlagFlapsAcrossItAndTheBuildingDoesNotMove() {
        val alongY = Wind3D(Axis.Y, 1f, 0.3f)
        val top = swayed(SolidKind.CROWN, 0f, 3.5f, 0f, alongY)
        val low = swayed(SolidKind.CROWN, 0f, 1.4f, 0f, alongY)
        assertTrue(top.z < low.z && low.z < 0f, "Away from the front, the top most")
        assertEquals(0f, top.x)
        // The flag's free end swings across the wind; its edge at the pole stays.
        val flapping = (0 until 40).map { swayed(SolidKind.FLAG, 1f, 2f, 0f, Wind3D(Axis.X, 1f, it * 0.03f)) }
        assertTrue(flapping.maxOf { it.z } > 0.1f && flapping.minOf { it.z } < -0.1f)
        assertEquals(P3(0f, 2f, 0f), swayed(SolidKind.FLAG, 0f, 2f, 0f, Wind3D(Axis.X, 1f, 0.3f)))
        // In a lull it droops.
        assertTrue(swayed(SolidKind.FLAG, 1f, 2f, 0f, Wind3D(Axis.X, 0f, still = true)).y < 2f)
        for (kind in SolidKind.entries - setOf(SolidKind.CROWN, SolidKind.FLAG)) {
            assertEquals(P3(1f, 2f, 3f), swayed(kind, 1f, 2f, 3f, alongY), "$kind")
        }
    }

    @Test
    fun theFlagBlowsOutAlongTheWindThatBlowsNow() {
        for ((axis, out) in listOf(Axis.X to P3(1f, 0f, 0f), Axis.Y to P3(0f, 0f, -1f))) {
            val flag = worldOf(windy, axis).filterIsInstance<GameSolid.Panel>().single { it.kind == SolidKind.FLAG }
            val pole = flag.corners[0]
            val end = flag.corners[1]
            assertTrue((end.x - pole.x) * out.x + (end.z - pole.z) * out.z > 0.5f, "$axis")
        }
    }

    @Test
    fun aWindStepIsSeenInThe3DViewAndNoneWithoutIt() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val step = androidx.compose.runtime.mutableStateOf<BuildingRunStep?>(null)
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme(darkTheme = false) {
                    Box(Modifier.requiredSize(400.dp, 300.dp)) {
                        GameBuilding3D(
                            level = windy,
                            build = BuildingBuild(),
                            selectedPartId = null,
                            onSelect = {},
                            description = "The building in three dimensions",
                            modifier = Modifier.fillMaxSize(),
                            reducedMotion = true,
                            windStep = step.value,
                        )
                    }
                }
            }
            val calm = onNodeWithTag(GAME_VIEW_3D_TAG).captureToImage().toPixelMap()
            step.value = windStep(RunPhase.WIND)
            waitForIdle()
            val blowing = onNodeWithTag(GAME_VIEW_3D_TAG).captureToImage().toPixelMap()
            assertTrue(differ(calm, blowing) > 200, "The wind is drawn")
            // A step that is not the wind's draws no wind.
            step.value = windStep(RunPhase.QUAKE)
            waitForIdle()
            val shaking = onNodeWithTag(GAME_VIEW_3D_TAG).captureToImage().toPixelMap()
            assertEquals(0, differ(calm, shaking))
        }

    private fun windStep(phase: RunPhase) =
        BuildingRunStep(
            index = 0,
            loadStep = 0,
            phase = phase,
            direction = Axis.X,
            wind = 1.0,
            shifts = emptyList(),
            use = emptyMap(),
        )

    private fun differ(
        a: androidx.compose.ui.graphics.PixelMap,
        b: androidx.compose.ui.graphics.PixelMap,
    ): Int {
        var count = 0
        for (x in 0 until a.width) for (y in 0 until a.height) if (a[x, y] != b[x, y]) count++
        return count
    }
}
