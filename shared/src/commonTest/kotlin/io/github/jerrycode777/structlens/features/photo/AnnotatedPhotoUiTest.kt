package io.github.jerrycode777.structlens.features.photo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.PhotoRegion
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Renders [AnnotatedPhoto] without a window, over a plain box standing in for the picture. */
@OptIn(ExperimentalTestApi::class)
class AnnotatedPhotoUiTest {
    private val crack =
        PhotoPin(
            observationId = "crack",
            region = PhotoRegion(0.125, 0.25, 0.375, 0.75),
            findingId = "f-crack",
            priority = InspectionPriority.HIGH_INSPECTION_PRIORITY,
            number = 1,
            restsOnWeakEvidence = false,
        )
    private val column =
        PhotoPin(
            observationId = "column",
            region = PhotoRegion.point(0.75, 0.5),
            findingId = "f-column",
            priority = InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
            number = 2,
            restsOnWeakEvidence = true,
        )
    private val stain =
        PhotoPin(
            observationId = "stain",
            region = PhotoRegion.point(0.5, 0.0),
            findingId = null,
            priority = null,
            number = null,
            restsOnWeakEvidence = false,
        )

    /** A 400 x 200 picture in a 400 x 400 dp box: it is shown with bars of 100 dp above and below. */
    private fun ComposeUiTest.show(
        pins: List<PhotoPin>,
        language: AppLanguage = AppLanguage.ENGLISH,
        selectedFindingId: String? = null,
        isReading: Boolean = false,
        animated: Boolean = false,
        titles: Map<String, String> = mapOf("f-crack" to "Diagonal crack in a wall"),
        onPinClick: (PhotoPin) -> Unit = {},
    ) {
        setContentIn(language) {
            StructLensTheme(darkTheme = false) {
                Box(Modifier.requiredSize(400.dp, 400.dp)) {
                    AnnotatedPhoto(
                        pins = pins,
                        imageWidth = 400,
                        imageHeight = 200,
                        onPinClick = onPinClick,
                        selectedFindingId = selectedFindingId,
                        findingTitles = titles,
                        isReading = isReading,
                        animated = animated,
                    ) {
                        Box(Modifier.fillMaxSize().background(Color.DarkGray))
                    }
                }
            }
        }
    }

    @Test
    fun bothMarksAreThereAndAClickReportsItsMark() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val clicked = mutableListOf<PhotoPin>()
            show(listOf(crack, column), onPinClick = { clicked += it })

            onNodeWithContentDescription("2 places are marked in this photo").assertExists()
            onNodeWithContentDescription(CRACK_MARK).assertHasClickAction()
            onNodeWithContentDescription(COLUMN_MARK).performClick()
            assertEquals(listOf(column), clicked)

            onNodeWithContentDescription(CRACK_MARK).performClick()
            assertEquals(listOf(column, crack), clicked)
        }

    @Test
    fun aMarkSitsOnItsPlaceInsideTheLetterboxedPicture() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(listOf(crack, column))

            // Centre of the crack box: x = 0.25 * 400, y = 100 + 0.5 * 200.
            assertCentre(CRACK_MARK, x = 100f, y = 200f)
            assertCentre(COLUMN_MARK, x = 300f, y = 200f)
        }

    @Test
    fun aMarkIsAtLeastAsLargeAsATouchTarget() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(listOf(crack, stain))

            listOf(CRACK_MARK, UNLINKED_MARK).forEach {
                val bounds = onNodeWithContentDescription(it).getBoundsInRoot()
                assertTrue(bounds.right - bounds.left >= 44.dp, "$it is too narrow")
                assertTrue(bounds.bottom - bounds.top >= 44.dp, "$it is too short")
            }
        }

    @Test
    fun anObservationWithoutAFindingIsStillAMarkThatReportsItself() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val clicked = mutableListOf<PhotoPin>()
            show(listOf(stain), onPinClick = { clicked += it })

            onNodeWithContentDescription("1 place is marked in this photo").assertExists()
            // On the top edge of the picture, which starts 100 dp down.
            assertCentre(UNLINKED_MARK, x = 200f, y = 100f)
            onNodeWithContentDescription(UNLINKED_MARK).performClick()
            assertEquals(listOf(stain), clicked)
        }

    @Test
    fun theMarkOfTheSelectedFindingSaysSo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(listOf(crack, column), selectedFindingId = "f-crack")

            onNodeWithContentDescription(CRACK_MARK).assertIsSelected()
            onNodeWithContentDescription(COLUMN_MARK).assertIsNotSelected()
        }

    @Test
    fun aPhotoWithoutMarksSaysSo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(emptyList())

            onNodeWithContentDescription("No places are marked in this photo").assertExists()
        }

    @Test
    fun theMarksAreDescribedInSpanish() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(listOf(crack, stain), language = AppLanguage.SPANISH, titles = emptyMap())

            onNodeWithContentDescription("2 lugares están marcados en esta foto").assertExists()
            onNodeWithContentDescription("Marca 1, abre el hallazgo 1").assertExists()
            onNodeWithContentDescription("Marca de una observación sin hallazgo").assertExists()
        }

    @Test
    fun whileThePhotoIsBeingReadTheComponentSaysSoAndWithoutAnimationShowsItsMarks() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(listOf(crack, column), isReading = true)

            onNodeWithContentDescription("The assistant is reading this photo").assertExists()
            assertCentre(CRACK_MARK, x = 100f, y = 200f)
        }

    @Test
    fun aPinchZoomsAroundTheFingersAndADoubleTapShowsTheWholePictureAgain() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val clicked = mutableListOf<PhotoPin>()
            show(listOf(crack, column), onPinClick = { clicked += it })
            val photo = onNodeWithContentDescription("2 places are marked in this photo")

            // The fingers part from 80 to 120 dp around (200, 300): one and a half times the size.
            photo.performTouchInput {
                pinch(
                    start0 = Offset(160.dp.toPx(), 300.dp.toPx()),
                    end0 = Offset(140.dp.toPx(), 300.dp.toPx()),
                    start1 = Offset(240.dp.toPx(), 300.dp.toPx()),
                    end1 = Offset(260.dp.toPx(), 300.dp.toPx()),
                )
            }
            assertCentre(CRACK_MARK, x = 50f, y = 150f, tolerance = 3f)
            onNodeWithContentDescription(CRACK_MARK).performClick()
            assertEquals(listOf(crack), clicked)

            photo.performTouchInput { doubleClick(Offset(350.dp.toPx(), 350.dp.toPx())) }
            assertCentre(CRACK_MARK, x = 100f, y = 200f)
            assertCentre(COLUMN_MARK, x = 300f, y = 200f)
        }

    @Test
    fun animatedMarksArriveSettleOnTheirPlacesAndCanBeClicked() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val clicked = mutableListOf<PhotoPin>()
            show(listOf(crack, column), animated = true, onPinClick = { clicked += it })

            waitForIdle()
            assertCentre(CRACK_MARK, x = 100f, y = 200f)
            onNodeWithContentDescription(COLUMN_MARK).performClick()
            assertEquals(listOf(column), clicked)
        }

    private fun ComposeUiTest.assertCentre(
        description: String,
        x: Float,
        y: Float,
        tolerance: Float = 1f,
    ) {
        val bounds = onNodeWithContentDescription(description).getBoundsInRoot()
        val centreX = (bounds.left.value + bounds.right.value) / 2
        val centreY = (bounds.top.value + bounds.bottom.value) / 2
        assertTrue(
            abs(centreX - x) <= tolerance && abs(centreY - y) <= tolerance,
            "$description is at ($centreX, $centreY)",
        )
    }

    private companion object {
        const val CRACK_MARK = "Mark 1: Diagonal crack in a wall"
        const val COLUMN_MARK = "Mark 2, opens finding 2. It rests on unclear photos."
        const val UNLINKED_MARK = "Mark of an observation without a finding"
    }
}
