package io.github.jerrycode777.structlens.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingHistory
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.building.BuildingSketch
import io.github.jerrycode777.structlens.features.building.SketchStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Shows the building sketch on its own, without a window, and reads it the way a person or a screen reader would. */
@OptIn(ExperimentalTestApi::class)
class BuildingSketchUiTest {
    private val engine = StructuralRuleEngine()

    private fun ComposeUiTest.count(matcher: SemanticsMatcher): Int = onAllNodes(matcher).fetchSemanticsNodes().size

    private fun ComposeUiTest.await(matcher: SemanticsMatcher) {
        waitUntil("the sketch to show what is expected", TIMEOUT_MILLIS) { count(matcher) > 0 }
    }

    private val pins = hasContentDescription("Finding ", substring = true)

    @Test
    fun theSketchShowsItsCaptionItsLegendAndOnePinPerFinding() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val demo = DemoAssessments.unverifiedExpansion
            val result = engine.evaluate(demo)
            setContentIn {
                StructLensTheme {
                    Box(Modifier.requiredWidth(420.dp)) { BuildingSketch(demo, result, animated = false) }
                }
            }

            await(hasText("A sketch of what is known. Not a survey or a structural model."))
            for (entry in listOf(
                "Seen in a photo",
                "Declared, or photo not clear",
                "Unknown or not photographed",
                "Added later",
            )) {
                assertEquals(1, count(hasText(entry)), entry)
            }
            assertEquals(result.findings.size, count(pins))
            // Without a callback the pins can be read but not pressed.
            assertEquals(0, count(pins and hasClickAction()))
            assertEquals(1, count(hasContentDescription("Finding 1: High inspection priority")))
            assertTrue(count(hasContentDescription("Based on an unclear photo", substring = true)) > 0)
        }

    @Test
    fun theSketchDescribesItselfInWords() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val demo = DemoAssessments.unverifiedExpansion
            setContentIn { StructLensTheme { BuildingSketch(demo, engine.evaluate(demo), animated = false) } }

            await(hasContentDescription("Sketch of what is known about the building: 2 storeys.", substring = true))
            val description = hasContentDescription("Sketch of what is known", substring = true)
            for (part in listOf(
                "The top storey was added later.",
                "Seen in photos: facade, wall.",
                "Not seen yet: column, beam, beam-column joint, added storeys, neighbouring building, foundation.",
                "Marked on the sketch: 6 findings.",
            )) {
                assertEquals(1, count(description and hasContentDescription(part, substring = true)), part)
            }
        }

    @Test
    fun tappingAPinReportsItsFinding() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val demo = DemoAssessments.unverifiedExpansion
            val result = engine.evaluate(demo)
            val tapped = mutableListOf<String>()
            setContentIn {
                StructLensTheme {
                    Box(Modifier.requiredWidth(420.dp)) {
                        BuildingSketch(demo, result, animated = false, onFindingClick = { tapped += it })
                    }
                }
            }
            await(pins)

            assertEquals(result.findings.size, count(pins and hasClickAction()))
            onNode(hasContentDescription("Finding 3: ", substring = true)).performClick()
            onNode(hasContentDescription("Finding 1: ", substring = true)).performClick()

            assertEquals(listOf(result.findings[2].id, result.findings[0].id), tapped)
        }

    @Test
    fun anUnknownBuildingSaysSoAndANewAnswerChangesTheSketch() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val unknown = BuildingAssessment(id = "a1", title = "Unknown")
            val answered =
                unknown.copy(
                    profile =
                        BuildingProfile(
                            storeys = 3,
                            history =
                                BuildingHistory(
                                    supportRemovedOrOpened = Answer.YES,
                                    somethingAboveTheRemoval = Answer.YES,
                                ),
                        ),
                )
            var shown by mutableStateOf(unknown)
            setContentIn { StructLensTheme { BuildingSketch(shown, engine.evaluate(shown), animated = false) } }

            await(hasContentDescription("number of storeys unknown", substring = true))
            assertEquals(1, count(hasContentDescription("Nothing has been seen in a photo yet.", substring = true)))
            val pinsBefore = count(pins)

            shown = answered

            await(hasContentDescription("3 storeys", substring = true))
            assertEquals(
                1,
                count(
                    hasContentDescription(
                        "Declared or observed: an opening where a support was removed.",
                        substring = true,
                    ),
                ),
            )
            assertEquals(engine.evaluate(answered).findings.size, count(pins))
            assertTrue(count(pins) != pinsBefore)
        }

    @Test
    fun theStoreysCanBeLiftedApartAndJoinedAgainAndTheViewReset() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val demo = DemoAssessments.unverifiedExpansion
            val result = engine.evaluate(demo)
            setContentIn { StructLensTheme { BuildingSketch(demo, result, animated = false) } }
            await(hasText("Separate the storeys"))
            assertEquals(1, count(hasText("Reset the view") and hasClickAction()))

            onNode(hasText("Separate the storeys")).performClick()
            await(hasText("Join the storeys"))
            assertEquals(0, count(hasText("Separate the storeys")))
            // Lifting the storeys apart moves the pins with them and loses none.
            assertEquals(result.findings.size, count(pins))

            onNode(hasText("Join the storeys")).performClick()
            await(hasText("Separate the storeys"))
            onNode(hasText("Reset the view")).performClick()
            assertEquals(result.findings.size, count(pins))
        }

    @Test
    fun aSingleStoreyHasNothingToLiftApartAndControlsCanBeLeftOut() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val oneStorey = BuildingAssessment(id = "a1", title = "One", profile = BuildingProfile(storeys = 1))
            var controls by mutableStateOf(true)
            setContentIn {
                StructLensTheme {
                    BuildingSketch(oneStorey, engine.evaluate(oneStorey), animated = false, showControls = controls)
                }
            }
            await(hasText("Reset the view"))
            assertEquals(0, count(hasText("Separate the storeys")))

            controls = false
            waitUntil("the controls to go", TIMEOUT_MILLIS) { count(hasText("Reset the view")) == 0 }
            assertEquals(1, count(hasText("A sketch of what is known. Not a survey or a structural model.")))
        }

    @Test
    fun anIllustrationShowsAKindOfHomeAndSaysNothingAboutEvidence() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val demo = DemoAssessments.unverifiedExpansion
            val result = engine.evaluate(demo)
            setContentIn {
                StructLensTheme {
                    BuildingSketch(
                        demo,
                        result,
                        animated = false,
                        style = SketchStyle.ILLUSTRATION,
                        contentDescription = "A two-storey brick home",
                        showControls = false,
                    )
                }
            }

            await(hasContentDescription("A two-storey brick home"))
            assertEquals(0, count(pins))
            assertEquals(0, count(hasText("Seen in a photo")))
            assertEquals(0, count(hasText("A sketch of what is known. Not a survey or a structural model.")))
            assertEquals(0, count(hasContentDescription("Sketch of what is known", substring = true)))
        }

    @Test
    fun theCaptionCanBeLeftOutAndTheDescriptionSuppressed() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val demo = DemoAssessments.unverifiedExpansion
            val result = engine.evaluate(demo)
            setContentIn {
                StructLensTheme {
                    BuildingSketch(demo, result, animated = false, showCaption = false, contentDescription = "")
                }
            }

            await(hasText("Seen in a photo"))
            assertEquals(0, count(hasText("A sketch of what is known. Not a survey or a structural model.")))
            assertEquals(0, count(hasContentDescription("Sketch of what is known", substring = true)))
            // The findings are still there to be read and pressed one by one.
            assertEquals(result.findings.size, count(pins))
        }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
