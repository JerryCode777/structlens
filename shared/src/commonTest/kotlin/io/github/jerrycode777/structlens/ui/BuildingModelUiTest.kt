package io.github.jerrycode777.structlens.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.PlanSketchRule
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.MemberSizes
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.ProposedBeam
import io.github.jerrycode777.structlens.core.domain.StructuralSystem
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.building.BUILDING_MODEL_TAG
import io.github.jerrycode777.structlens.features.building.BuildingModel3d
import io.github.jerrycode777.structlens.features.building.ModelFixtures
import io.github.jerrycode777.structlens.features.building.ModelViewState
import io.github.jerrycode777.structlens.features.building.scene3d.CameraPose
import io.github.jerrycode777.structlens.features.plan.PlanConfirmedPayoff
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Shows the 3D model without a window, reads it the way a person or a screen reader would, and
 * handles it with touches. What a gesture did is read from the camera it moved; how it feels on a
 * device is not something this can tell.
 */
@OptIn(ExperimentalTestApi::class)
class BuildingModelUiTest {
    private val engine = StructuralRuleEngine()
    private val model = hasTestTag(BUILDING_MODEL_TAG)
    private val schematic = "Schematic model built from your drawing and your answers. Not a survey, and not to scale."

    private fun ComposeUiTest.count(matcher: SemanticsMatcher): Int = onAllNodes(matcher).fetchSemanticsNodes().size

    private fun ComposeUiTest.await(matcher: SemanticsMatcher) {
        waitUntil("the model to show what is expected", TIMEOUT_MILLIS) { count(matcher) > 0 }
    }

    private fun ComposeUiTest.press(text: String) {
        await(hasText(text))
        onNode(hasText(text)).performClick()
        waitForIdle()
    }

    @Composable
    private fun Model(
        assessment: BuildingAssessment,
        state: ModelViewState? = null,
        animated: Boolean = false,
        onFullScreenChange: ((Boolean) -> Unit)? = null,
        onFindingClick: ((String) -> Unit)? = null,
        onAppearanceChange: ((BuildingAppearance) -> Unit)? = null,
    ) {
        StructLensTheme {
            Box(Modifier.requiredSize(900.dp, 640.dp)) {
                BuildingModel3d(
                    assessment = assessment,
                    result = engine.evaluate(assessment),
                    // These tests read the legend: it is opened, as an owner would open it over a placeholder.
                    state = state ?: remember { ModelViewState().apply { legendChosen = true } },
                    animated = animated,
                    onFullScreenChange = onFullScreenChange,
                    onFindingClick = onFindingClick,
                    onAppearanceChange = onAppearanceChange,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    // What it says

    @Test
    fun theModelIsShownForEveryDemoCaseEveryMadeUpHomeAndAHomeWithNothingDeclared() {
        val cases =
            DemoAssessments.all + ModelFixtures.all.map { it.second } + BuildingAssessment(id = "empty", title = "Home")
        for (assessment in cases) {
            runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
                setContentIn { Model(assessment) }

                await(model)
                // Every model says what it is and is not, and never without its legend of what is unknown.
                assertEquals(1, count(hasText("Not a survey", substring = true)), assessment.id)
                assertEquals(1, count(hasText("Not declared · unknown")), assessment.id)
                assertEquals(
                    1,
                    count(hasContentDescription("3D model of the building.", substring = true)),
                    assessment.id,
                )
                assertEquals(if (assessment.isDemo) 1 else 0, count(hasText("SYNTHETIC DEMO")), assessment.id)
            }
        }
    }

    @Test
    fun aHomeNobodyDrewIsCalledAPlaceholderAndNothingOnItIsCalledDeclared() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            setContentIn { Model(BuildingAssessment(id = "empty", title = "Home")) }

            await(hasText("No plan has been drawn yet", substring = true))
            assertEquals(0, count(hasText(schematic)))
            assertEquals(0, count(hasText("Drawn or declared by you")))
            for (unknown in listOf(
                "Shape of the building: not drawn",
                "Number of storeys: not declared",
                "Roof: kind not declared",
                "Wall material: not declared",
            )) {
                assertEquals(1, count(hasText(unknown, substring = true)), unknown)
            }
        }

    @Test
    fun aConfirmedPlanIsAModelOfWhatWasDrawnWithWhatIsStillUnknownNamed() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            setContentIn { Model(ModelFixtures.familyHome) }

            await(hasText(schematic))
            assertEquals(1, count(hasText("Drawn or declared by you")))
            assertEquals(1, count(hasText("Other storeys: outline repeated, walls not known", substring = true)))
            assertEquals(1, count(hasText("Roof: kind not declared", substring = true)))
            assertEquals(0, count(hasText("Wall material: not declared", substring = true)))
            assertEquals(0, count(hasText("Shape of the building: not drawn", substring = true)))
        }

    @Test
    fun onlyAPlanWithDeclaredLengthsIsSaidToFollowThem() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            var home by mutableStateOf(ModelFixtures.adobeHouse)
            setContentIn { Model(home) }

            await(hasText(schematic))
            assertEquals(0, count(hasText("the lengths you declared", substring = true)))

            home = ModelFixtures.measuredHouse
            await(hasText("The ground plan follows the lengths you declared", substring = true))
            // Heights are a drawing convention either way, and the caption keeps saying so.
            assertEquals(1, count(hasText("Heights are not to scale.", substring = true)))
            assertEquals(0, count(hasText(schematic)))
        }

    @Test
    fun theModelSpeaksSpanish() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            setContentIn(AppLanguage.SPANISH) { Model(ModelFixtures.familyHome) }

            await(hasText("Modelo esquemático armado con tu dibujo y tus respuestas.", substring = true))
            for (label in listOf(
                "Separado",
                "Corte",
                "Estructura",
                "Inicio",
                "No declarado · desconocido",
            )) {
                assertEquals(1, count(hasText(label)), label)
            }
            // A short name on the button, the whole sentence for a screen reader.
            assertEquals(1, count(hasContentDescription("Restablecer vista")))
        }

    @Test
    fun onAPhoneTheLegendIsFoldedIntoOneHonestLineAndOpensOnATap() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            setContentIn {
                StructLensTheme {
                    Box(Modifier.requiredSize(380.dp, 640.dp)) {
                        BuildingModel3d(
                            ModelFixtures.familyHome,
                            engine.evaluate(ModelFixtures.familyHome),
                            animated = false,
                        )
                    }
                }
            }
            await(model)

            // Folded: the line that says what the model is never goes away, the long legend is not shown.
            assertEquals(1, count(hasText("Schematic · not a survey")))
            assertEquals(0, count(hasText(schematic)))
            assertEquals(0, count(hasText("Not declared · unknown")))

            press("What am I seeing?")
            assertEquals(1, count(hasText(schematic)))
            assertEquals(1, count(hasText("Not declared · unknown")))

            press("Hide")
            assertEquals(1, count(hasText("Schematic · not a survey")))
            assertEquals(0, count(hasText(schematic)))
        }

    @Test
    fun aModelKeptByItsHostIsBuiltUpOnlyTheFirstTime() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val state = ModelViewState()
            var shown by mutableStateOf(true)
            setContentIn { if (shown) Model(ModelFixtures.familyHome, state) }
            await(model)
            waitForIdle()
            assertTrue(state.built)

            // Leaving and coming back with the same state: the view the owner chose is still there.
            state.exploded = true
            shown = false
            waitForIdle()
            shown = true
            await(model)
            assertTrue(state.exploded)
            assertTrue(state.built)
        }

    @Test
    fun whenTheOwnerSaidTheStoreysAreAlikeTheLegendSaysTheyAreRepeatedNotUnknown() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val home = DemoAssessments.unverifiedExpansion(Language.ENGLISH)
            setContentIn { Model(home) }

            await(hasText("Other storeys: the drawn one repeated", substring = true))
            assertEquals(0, count(hasText("Other storeys: outline repeated, walls not known", substring = true)))
        }

    @Test
    fun theLegendSaysWhichThicknessesAreTheOwnersAndWhichAreSchematic() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val home = ModelFixtures.familyHome
            var shown by mutableStateOf(home)
            setContentIn { Model(shown) }

            // Nothing declared: every member drawn is schematic, and nothing is said to be the owner's.
            await(hasText("Drawn at a schematic thickness, not a real one:", substring = true))
            assertEquals(1, count(hasText("What holds it up: not declared.", substring = true)))
            assertEquals(0, count(hasText("Drawn as thick as you declared", substring = true)))

            shown =
                home.copy(
                    profile =
                        home.profile.copy(
                            structuralSystem = StructuralSystem.BOTH,
                            memberSizes = MemberSizes(wallThicknessCm = 15),
                        ),
                )
            await(hasText("Drawn as thick as you declared: walls.", substring = true))
            assertEquals(
                1,
                count(
                    hasText("What holds it up, as you said: both columns with beams and the walls.", substring = true),
                ),
            )
            // Where a size comes from, and never a word on whether it is enough.
            listOf("adequate", "sufficient", "too thin", "safe").forEach { verdict ->
                assertEquals(0, count(hasText(verdict, substring = true, ignoreCase = true)), verdict)
            }
        }

    @Test
    fun beamsOfThePlanAreNamedInTheStructureView() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val home = ModelFixtures.familyHome
            val plan = assertNotNull(home.confirmedPlan)
            val beam = ProposedBeam(PlanPoint(0.0, 0.4), PlanPoint(0.62, 0.4))
            setContentIn {
                Model(
                    home.copy(confirmedPlan = plan.copy(proposal = plan.proposal.copy(beams = listOf(beam)))),
                )
            }

            await(hasText("Drawn at a schematic thickness, not a real one:", substring = true))
            assertEquals(1, count(hasText("beams", substring = true) and hasText("schematic", substring = true)))
            assertEquals(0, count(hasText("Beams in your plan")))
            press("Structure")
            await(hasText("Beams in your plan"))
        }

    @Test
    fun theDashedBandUnderTheWallsIsExplainedWhileTheFoundationIsNotDeclared() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val home = ModelFixtures.familyHome
            val unknown = home.copy(profile = home.profile.copy(hasFoundationInformation = Answer.UNKNOWN))
            var shown by mutableStateOf(unknown)
            setContentIn { Model(shown) }

            await(hasText("Foundation: not declared", substring = true))
            shown = home.copy(profile = home.profile.copy(hasFoundationInformation = Answer.YES))
            waitForIdle()
            assertEquals(0, count(hasText("Foundation: not declared", substring = true)))
        }

    // Views

    @Test
    fun theViewsAreSwitchedWithTheirButtons() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val state = ModelViewState()
            setContentIn { Model(ModelFixtures.overAShop, state) }

            press("Exploded")
            assertTrue(state.exploded)
            press("Structure")
            assertTrue(state.structureOnly)
            assertEquals(1, count(hasText("Columns you drew")))
            // Concrete is not a material whose walls are declared to carry the building.
            assertEquals(1, count(hasText("Which walls carry the building: not known", substring = true)))

            assertEquals(0, count(hasContentDescription("Look into storey")))
            press("Cut-away")
            assertTrue(state.cutAway)
            // The storeys follow the button they belong to, in the same row.
            await(hasContentDescription("Look into storey"))
            onNode(hasContentDescription("Storey 2")).performClick()
            waitForIdle()
            assertEquals(1, state.lookInto)

            press("Exploded")
            assertTrue(!state.exploded)
        }

    @Test
    fun fullScreenIsAskedOfTheHostAndOnlyOfferedWhenItCanAnswer() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            var asked: Boolean? = null
            var offered by mutableStateOf(false)
            setContentIn {
                Model(
                    ModelFixtures.adobeHouse,
                    onFullScreenChange = if (offered) ({ asked = it }) else null,
                )
            }

            await(model)
            assertEquals(0, count(hasContentDescription("Full screen")))
            offered = true
            await(hasContentDescription("Full screen"))
            onNode(hasContentDescription("Full screen")).performClick()
            waitForIdle()
            assertEquals(true, asked)
        }

    // Findings

    @Test
    fun aFindingWithAPlaceIsSelectedByItsNumberAndOpenedFromThere() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val shop = DemoAssessments.all.first { it.id == "demo-open-ground-floor" }
            val result = engine.evaluate(shop)
            val openSide = result.findings.indexOfFirst { it.id == PlanSketchRule.OPEN_SIDE_ID } + 1
            val state = ModelViewState()
            var opened: String? = null
            setContentIn { Model(shop, state, onFindingClick = { opened = it }) }

            await(hasContentDescription("Finding $openSide: A side that is mostly open, as drawn"))
            assertEquals(0, count(hasText("Open the finding")))
            onNode(hasContentDescription("Finding $openSide: A side that is mostly open, as drawn")).performClick()
            waitForIdle()

            assertEquals(PlanSketchRule.OPEN_SIDE_ID, state.selectedFindingId)
            // The open side is the front: the camera comes round to face it, a little to one side.
            assertTrue(abs(state.yaw - 0.45f) < 0.02f, "the camera is at ${state.yaw}")
            assertEquals(1, count(hasText("A side that is mostly open, as drawn")))
            press("Open the finding")
            assertEquals(PlanSketchRule.OPEN_SIDE_ID, opened)
            press("Close")
            assertNull(state.selectedFindingId)
        }

    @Test
    fun findingsWithoutAPlaceAreCountedAndNotPinned() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val demo = DemoAssessments.unverifiedExpansion
            val result = engine.evaluate(demo)
            setContentIn { Model(demo) }

            await(model)
            val pinned = count(hasContentDescription("Finding ", substring = true))
            assertTrue(pinned < result.findings.size, "$pinned findings are pinned of ${result.findings.size}")
            assertEquals(1, count(hasText("Findings with no place on the model: ${result.findings.size - pinned}")))
        }

    // Painting

    @Test
    fun paintingIsOnlyOfferedWhenTheColourCanBeSaved() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            setContentIn { Model(ModelFixtures.adobeHouse) }

            await(model)
            assertEquals(0, count(hasText("Paint")))
        }

    @Test
    fun aTapIsReadOnTheModelThatIsShownNowNotOnTheOneShownBefore() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            var home by mutableStateOf(ModelFixtures.adobeHouse)
            // With the legend folded the model stands in the middle of the picture.
            val folded = ModelViewState().apply { legendChosen = false }
            setContentIn { Model(home, folded, onAppearanceChange = {}) }
            press("Paint")
            await(hasText("Tap the walls, the roof, a door or a window to choose its colour."))

            // High in the picture there is only sky over a house of one storey.
            onNode(model).performTouchInput { click(Offset(center.x, height * 0.3f)) }
            waitForIdle()
            assertEquals(0, count(hasText("Original")))

            // Three storeys reach up there: the same tap, long enough after the first not to be a double tap,
            // now lands on the building.
            home = ModelFixtures.overAShop
            waitForIdle()
            mainClock.advanceTimeBy(1_000)
            onNode(model).performTouchInput { click(Offset(center.x, height * 0.3f)) }
            await(hasText("Original"))
        }

    @Test
    fun aTappedSurfaceIsPaintedWithTheChosenColourAndReportedAsTheOwnersChoice() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            var appearance by mutableStateOf<BuildingAppearance?>(null)
            // With the legend folded the model stands in the middle of the picture.
            val folded = ModelViewState().apply { legendChosen = false }
            setContentIn {
                Model(ModelFixtures.adobeHouse.copy(appearance = appearance), folded, onAppearanceChange = {
                    appearance =
                        it
                })
            }

            press("Paint")
            await(hasText("Tap the walls, the roof, a door or a window to choose its colour."))
            // The camera looks at the middle of the house: whatever is there is a part of it.
            onNode(model).performTouchInput { click(center) }
            await(hasText("Original"))
            onNode(hasContentDescription("Colour 3")).performClick()
            waitForIdle()

            val chosen = assertNotNull(appearance)
            val colours =
                listOfNotNull(chosen.wallColour, chosen.roofColour, chosen.doorColour, chosen.windowFrameColour)
            assertEquals(1, colours.size)
            assertEquals(InformationSource.OWNER_DECLARED, colours.single().source)
            assertTrue(colours.single().isValid)

            press("Original")
            assertEquals(BuildingAppearance(), appearance)
        }

    // Handling

    @Test
    fun aDragTurnsTheModelAPinchZoomsItAndADoubleTapBringsItBack() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val state = ModelViewState()
            setContentIn { Model(ModelFixtures.familyHome, state) }
            await(model)

            onNode(model).performTouchInput { swipe(center, center + Offset(220f, 60f), durationMillis = 200) }
            waitForIdle()
            assertTrue(state.yaw < ModelViewState.DEFAULT_YAW - 0.5f, "the model did not turn: yaw is ${state.yaw}")
            assertTrue(state.pitch > ModelViewState.DEFAULT_PITCH, "the view did not rise: pitch is ${state.pitch}")
            assertTrue(state.touched)

            onNode(model).performTouchInput {
                pinch(
                    center - Offset(40f, 0f),
                    center - Offset(160f, 0f),
                    center + Offset(40f, 0f),
                    center + Offset(160f, 0f),
                )
            }
            waitForIdle()
            assertTrue(state.zoom > 1.5f, "the model was not zoomed: zoom is ${state.zoom}")

            onNode(model).performTouchInput { doubleClick(center) }
            waitForIdle()
            assertEquals(ModelViewState.DEFAULT_YAW, state.yaw)
            assertEquals(ModelViewState.DEFAULT_PITCH, state.pitch)
            assertEquals(1f, state.zoom)
        }

    @Test
    fun theViewNeverGoesBelowTheGroundOrStraightOverhead() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val state = ModelViewState()
            setContentIn { Model(ModelFixtures.familyHome, state) }
            await(model)

            repeat(
                3,
            ) { onNode(model).performTouchInput { swipe(center, center + Offset(0f, 300f), durationMillis = 200) } }
            waitForIdle()
            assertTrue(abs(state.pitch - CameraPose.MAX_PITCH) < 1e-4f)

            repeat(
                6,
            ) { onNode(model).performTouchInput { swipe(center, center - Offset(0f, 300f), durationMillis = 200) } }
            waitForIdle()
            assertTrue(abs(state.pitch - CameraPose.MIN_PITCH) < 1e-4f)
        }

    @Test
    fun aModelThatMovesBuildsItselfUpTurnsForAWhileAndThenRests() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val state = ModelViewState()
            setContentIn { Model(ModelFixtures.overAShop, state, animated = true) }

            // The clock of the test runs the build-up and the slow turn to their end: both are finite.
            waitForIdle()
            await(model)
            assertTrue(!state.touched)
            assertTrue(
                abs(state.yaw - ModelViewState.DEFAULT_YAW) > 0.5f,
                "the model did not turn by itself: yaw is ${state.yaw}",
            )
        }

    @Test
    fun aModelThatIsNotInteractiveTakesNoTouchAndShowsNoButtons() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val state = ModelViewState()
            setContentIn {
                StructLensTheme {
                    Box(Modifier.requiredSize(400.dp, 300.dp)) {
                        BuildingModel3d(
                            ModelFixtures.familyHome,
                            engine.evaluate(ModelFixtures.familyHome),
                            state = state,
                            animated = false,
                            interactive = false,
                        )
                    }
                }
            }
            await(model)

            onNode(model).performTouchInput { swipe(center, center + Offset(200f, 0f), durationMillis = 200) }
            waitForIdle()
            assertEquals(ModelViewState.DEFAULT_YAW, state.yaw)
            assertEquals(0, count(hasText("Exploded")))
            // A picture in a list keeps only the one line that says what it is; the legend is not on it.
            assertEquals(1, count(hasText("Schematic · not a survey")))
            assertEquals(0, count(hasText(schematic)))
            assertEquals(0, count(hasText("What am I seeing?")))
        }

    // Where it is used

    @Test
    fun confirmingAPlanShowsTheModelWithTheWayOn() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            var continued = false
            val home = ModelFixtures.familyHome
            setContentIn {
                StructLensTheme {
                    Box(Modifier.requiredSize(900.dp, 700.dp)) {
                        PlanConfirmedPayoff(
                            home,
                            engine.evaluate(home),
                            onContinue = { continued = true },
                            animated = false,
                        )
                    }
                }
            }

            await(hasText("Your home now has the shape you drew"))
            assertEquals(1, count(model))
            // Painting is not offered until the screen is given a way to save the colour.
            assertEquals(0, count(hasText("Paint")))

            onNode(hasContentDescription("Full screen")).performClick()
            waitForIdle()
            assertEquals(0, count(hasText("Your home now has the shape you drew")))
            assertEquals(0, count(hasText("Continue")))
            onNode(hasContentDescription("Close full screen")).performClick()
            waitForIdle()
            press("Continue")
            assertTrue(continued)
        }

    private companion object {
        const val TIMEOUT_MILLIS = 5_000L
    }
}
