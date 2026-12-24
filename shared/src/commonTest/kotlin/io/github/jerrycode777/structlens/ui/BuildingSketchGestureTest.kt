package io.github.jerrycode777.structlens.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.building.BuildingSketch
import io.github.jerrycode777.structlens.features.building.SketchCamera
import io.github.jerrycode777.structlens.features.building.SketchStyle
import io.github.jerrycode777.structlens.features.building.SketchView
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Drives the real sketch with touches, without a window, and reads the camera it was given. These
 * are the gestures nobody could watch on a device from here: each one is checked by what it did to
 * the view, and a vertical swipe by the page behind the sketch having scrolled.
 */
@OptIn(ExperimentalTestApi::class)
class BuildingSketchGestureTest {
    private val engine = StructuralRuleEngine()
    private val demo = DemoAssessments.unverifiedExpansion
    private val result = engine.evaluate(demo)
    private val drawing = hasContentDescription("Sketch of what is known", substring = true)

    private fun near(
        expected: Float,
        actual: Float,
        tolerance: Float = 0.02f,
    ) = assertTrue(abs(expected - actual) < tolerance, "expected about $expected but was $actual")

    /** The sketch alone, 420 dp wide, with no animation so every gesture has its whole effect at once. */
    private fun ComposeUiTest.show(
        view: SketchView,
        animated: Boolean = false,
    ): SemanticsNodeInteraction {
        setContentIn {
            StructLensTheme {
                Box(Modifier.requiredWidth(420.dp)) { BuildingSketch(demo, result, view, animated = animated) }
            }
        }
        waitUntil("the sketch", TIMEOUT_MILLIS) { onAllNodes(drawing).fetchSemanticsNodes().isNotEmpty() }
        return onNode(drawing)
    }

    @Test
    fun aSidewaysDragTurnsTheBuildingAndLeavesTiltAndZoomAlone() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val view = SketchView()
            val sketch = show(view)

            sketch.performTouchInput { swipe(start = center, end = center + Offset(200f, 0f), durationMillis = 600) }
            waitForIdle()

            // Dragging to the right turns the yaw up; 200 px less the touch slop, at 0.008 rad per px.
            val turned = view.yaw - SketchCamera.DEFAULT_YAW
            assertTrue(turned > 1.2f && turned <= 200f * 0.008f + 0.01f, "turned by $turned")
            assertEquals(SketchCamera.DEFAULT_PITCH, view.pitch)
            assertEquals(1f, view.zoom)

            sketch.performTouchInput { swipe(start = center, end = center - Offset(200f, 0f), durationMillis = 600) }
            waitForIdle()
            near(SketchCamera.DEFAULT_YAW, view.yaw, tolerance = 0.05f)
        }

    @Test
    fun aFlingKeepsTurningAfterTheFingerLiftsAndThenStops() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val view = SketchView()
            val sketch = show(view, animated = true)
            // Past the first assembly, so only the fling is moving.
            mainClock.advanceTimeBy(4_000)

            mainClock.autoAdvance = false
            sketch.performTouchInput { swipe(start = center, end = center + Offset(150f, 0f), durationMillis = 60) }
            mainClock.advanceTimeByFrame()
            val atRelease = view.yaw
            mainClock.advanceTimeBy(3_000)
            val settled = view.yaw
            mainClock.advanceTimeBy(2_000)

            assertTrue(atRelease > SketchCamera.DEFAULT_YAW, "the drag itself turned it")
            assertTrue(settled > atRelease + 0.1f, "it kept turning: $atRelease then $settled")
            assertEquals(settled, view.yaw, "and came to rest")
        }

    @Test
    fun withoutAnimationAFlingStopsWhereTheFingerLifts() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val view = SketchView()
            val sketch = show(view, animated = false)

            sketch.performTouchInput { swipe(start = center, end = center + Offset(150f, 0f), durationMillis = 60) }
            waitForIdle()

            assertTrue(view.yaw - SketchCamera.DEFAULT_YAW <= 150f * 0.008f + 0.01f)
        }

    @Test
    fun aLongPressThenADragTiltsTheViewWithinItsLimits() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val view = SketchView()
            val sketch = show(view)

            sketch.performTouchInput {
                down(center)
                advanceEventTime(viewConfiguration.longPressTimeoutMillis + 200)
                moveBy(Offset(0f, 50f))
                moveBy(Offset(0f, 50f))
                up()
            }
            waitForIdle()
            // Dragging down after a long press looks more from above: 100 px at 0.006 rad per px.
            near(SketchCamera.DEFAULT_PITCH + 0.6f, view.pitch, tolerance = 0.08f)

            sketch.performTouchInput {
                down(center)
                advanceEventTime(viewConfiguration.longPressTimeoutMillis + 200)
                repeat(12) { moveBy(Offset(0f, 60f)) }
                up()
            }
            waitForIdle()
            assertEquals(SketchCamera.MAX_PITCH, view.pitch)
        }

    @Test
    fun twoFingersZoomAndTheZoomStaysWithinItsLimits() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val view = SketchView()
            val sketch = show(view)

            sketch.performTouchInput {
                pinch(
                    center - Offset(40f, 0f),
                    center - Offset(120f, 0f),
                    center + Offset(40f, 0f),
                    center + Offset(120f, 0f),
                )
            }
            waitForIdle()
            // The fingers went from 80 px apart to 240: three times.
            assertTrue(view.zoom > 2f && view.zoom <= SketchCamera.MAX_ZOOM, "zoom ${view.zoom}")
            near(SketchCamera.DEFAULT_YAW, view.yaw, tolerance = 0.05f)

            sketch.performTouchInput {
                pinch(
                    center - Offset(150f, 0f),
                    center - Offset(10f, 0f),
                    center + Offset(150f, 0f),
                    center + Offset(10f, 0f),
                )
            }
            waitForIdle()
            assertEquals(SketchCamera.MIN_ZOOM, view.zoom)
        }

    @Test
    fun aDoubleTapPutsTheViewBack() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val view = SketchView()
            val sketch = show(view)
            sketch.performTouchInput { swipe(start = center, end = center + Offset(180f, 0f), durationMillis = 600) }
            sketch.performTouchInput {
                pinch(
                    center - Offset(40f, 0f),
                    center - Offset(90f, 0f),
                    center + Offset(40f, 0f),
                    center + Offset(90f, 0f),
                )
            }
            waitForIdle()
            assertTrue(view.yaw != SketchCamera.DEFAULT_YAW && view.zoom != 1f)

            // Away from the middle, where a pin could take the taps.
            sketch.performTouchInput { doubleClick(Offset(12f, 12f)) }
            waitForIdle()

            near(SketchCamera.DEFAULT_YAW, view.yaw, tolerance = 0.001f)
            assertEquals(SketchCamera.DEFAULT_PITCH, view.pitch)
            assertEquals(1f, view.zoom)
        }

    @Test
    fun aVerticalSwipeOverTheSketchScrollsThePageAndDoesNotTurnTheBuilding() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val view = SketchView()
            lateinit var scroll: ScrollState
            setContentIn {
                StructLensTheme {
                    scroll = rememberScrollState()
                    Box(Modifier.requiredSize(420.dp, 500.dp)) {
                        Column(Modifier.verticalScroll(scroll)) {
                            BuildingSketch(demo, result, view, animated = false)
                            repeat(40) { Text("Line $it of the page behind the sketch") }
                        }
                    }
                }
            }
            waitUntil("the sketch", TIMEOUT_MILLIS) { onAllNodes(drawing).fetchSemanticsNodes().isNotEmpty() }
            assertEquals(0, scroll.value)

            onNode(
                drawing,
            ).performTouchInput { swipe(start = center, end = center - Offset(0f, 220f), durationMillis = 400) }
            waitForIdle()

            assertTrue(scroll.value > 100, "the page scrolled by ${scroll.value}")
            assertEquals(SketchCamera.DEFAULT_YAW, view.yaw)
            assertEquals(SketchCamera.DEFAULT_PITCH, view.pitch)
        }

    @Test
    fun aSketchThatIsNotInteractiveTakesNoTouchesAtAll() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val view = SketchView()
            var cardTaps = 0
            setContentIn {
                StructLensTheme {
                    Box(Modifier.requiredWidth(300.dp).testTag("card").clickable { cardTaps++ }) {
                        BuildingSketch(demo, result, view, animated = false, interactive = false, showControls = false)
                    }
                }
            }
            waitUntil("the sketch", TIMEOUT_MILLIS) { onAllNodes(drawing).fetchSemanticsNodes().isNotEmpty() }

            // A tap on the drawing, and on a pin, reaches the card.
            onNode(drawing).performTouchInput {
                down(center)
                up()
            }
            onNode(hasContentDescription("Finding 1: ", substring = true)).performTouchInput {
                down(center)
                up()
            }
            waitForIdle()
            assertEquals(2, cardTaps)

            // And a drag turns nothing.
            val sideways = Offset(150f, 0f)
            onNode(drawing).performTouchInput { swipe(start = center, end = center + sideways, durationMillis = 400) }
            waitForIdle()
            assertEquals(SketchCamera.DEFAULT_YAW, view.yaw)
            assertEquals(1, onAllNodes(hasTestTag("card")).fetchSemanticsNodes().size)
        }

    @OptIn(ExperimentalLayoutApi::class)
    @Test
    fun theSketchCanBeMeasuredWithIntrinsicSizes() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            setContentIn {
                StructLensTheme {
                    Column(Modifier.requiredWidth(700.dp)) {
                        // Both of these ask their children for intrinsic sizes, which subcomposition cannot answer.
                        Row(Modifier.height(IntrinsicSize.Min)) {
                            Box(Modifier.width(300.dp)) {
                                BuildingSketch(
                                    demo,
                                    result,
                                    animated = false,
                                    style = SketchStyle.ILLUSTRATION,
                                    contentDescription = "one",
                                )
                            }
                            Text("Beside the sketch")
                        }
                        FlowRow {
                            Box(
                                Modifier.width(300.dp),
                            ) { BuildingSketch(demo, result, animated = false, contentDescription = "two") }
                            Box(Modifier.width(300.dp).requiredHeight(40.dp)) { Text("Wraps with it") }
                        }
                    }
                }
            }

            waitUntil("both sketches", TIMEOUT_MILLIS) {
                onAllNodes(hasContentDescription("one")).fetchSemanticsNodes().isNotEmpty() &&
                    onAllNodes(hasContentDescription("two")).fetchSemanticsNodes().isNotEmpty()
            }
            // Laid out with a real size, not collapsed to nothing.
            val bounds = onNode(hasContentDescription("two")).fetchSemanticsNode().size
            assertTrue(bounds.width > 0 && bounds.height > 0)
        }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
