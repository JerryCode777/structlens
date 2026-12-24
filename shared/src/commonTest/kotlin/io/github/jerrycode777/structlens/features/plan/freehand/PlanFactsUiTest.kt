package io.github.jerrycode777.structlens.features.plan.freehand

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.agent.ScriptedVisionAgent
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanSymbol
import io.github.jerrycode777.structlens.core.domain.PlanSymbolKind
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.drawing
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.p
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.proposal
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Stairs in the review, and the two answers about the drawing that settle a fact of the building. */
@OptIn(ExperimentalTestApi::class)
class PlanFactsUiTest {
    private var stored by mutableStateOf(BuildingAssessment(id = "a", title = "Home", planDrawing = drawing))

    private fun settling(
        question: JsonObject,
        subject: String,
    ) = JsonObject(question + ("answers" to JsonPrimitive(subject)))

    private val facts =
        listOf(
            settling(
                ScriptedVisionAgent.planQuestion("How many storeys does the home have?", PlanQuestionKind.COUNT),
                "STOREYS",
            ),
            settling(
                ScriptedVisionAgent.planQuestion("Is the roof flat or sloped?", PlanQuestionKind.CHOICE),
                "ROOF_SHAPE",
            ),
        )

    private fun ComposeUiTest.show(
        language: AppLanguage = AppLanguage.ENGLISH,
        proposed: io.github.jerrycode777.structlens.core.domain.PlanProposal = proposal,
        rounds: List<List<JsonObject>> = listOf(facts),
    ) {
        val agent = ScriptedVisionAgent.interviewingAboutPlan(rounds, proposed)
        val interpreter =
            PlanInterpreter(agent, update = { _, change -> change(stored).also { stored = it } }, picture = { null })
        setContentIn(language) {
            val scope = rememberCoroutineScope()
            StructLensTheme {
                Box(Modifier.requiredSize(BOARD.dp, BOARD.dp)) {
                    FreehandPlan(
                        drawing = stored.planDrawing,
                        confirmed = stored.confirmedPlan,
                        stale = false,
                        onDrawingChange = {},
                        interpret = suspend { interpreter.interpretStored("a", ownerAgreedToShare = true) },
                        onConfirm = { plan, by, interview, readFrom ->
                            scope.launch { interpreter.confirm("a", plan, by, interview, readFrom) }
                        },
                        animated = false,
                        interview = stored.planInterview,
                        onAnswer = { id, raw -> interpreter.answer("a", id, raw) },
                        profile = stored.profile,
                        askSizes = false,
                    )
                }
            }
        }
    }

    private fun ComposeUiTest.press(label: String) {
        onNode(hasText(label) and hasClickAction()).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.shown(text: String) =
        onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    /** Where a point of the plan is on the review canvas: the drawing is fitted above the panel. */
    private fun ComposeUiTest.tapPlan(point: PlanPoint) {
        val unit = density.density
        val size = onNode(hasTestTag(FREE_REVIEW_TAG)).fetchSemanticsNode().size
        val bounds = assertNotNull(drawing.toInkDrawing().bounds())
        val view = CanvasView.fitting(bounds, size.width.toFloat(), size.height * 0.62f, 56 * unit, unit)
        val box = assertNotNull(drawing.normalisedBox())
        val at = view.toScreen(box.toCanvas(point).toInkPoint())
        onNode(hasTestTag(FREE_REVIEW_TAG)).performTouchInput { click(Offset(at.x, at.y)) }
        waitForIdle()
    }

    @Test
    fun theStoreysAndTheRoofAreAnsweredWithTheirOwnControlsAndFillTheDetailsOnConfirming() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            press("Interpret my drawing")

            // A building has at least one storey: the stepper starts there and does not go below.
            assertTrue(shown("How many storeys does the home have?"))
            onNode(hasContentDescription("One fewer")).performClick()
            onNode(hasContentDescription("One more")).performClick()
            press("Confirm")
            assertEquals(
                "2",
                stored.planInterview
                    ?.exchanges
                    ?.first()
                    ?.answer
                    ?.value,
            )

            // The roof: the app's two choices, in the owner's language, stored as the profile takes them.
            assertTrue(shown("Is the roof flat or sloped?"))
            press("Sloped")
            assertEquals(
                "SLOPED",
                stored.planInterview
                    ?.exchanges
                    ?.last()
                    ?.answer
                    ?.value,
            )
            assertEquals(null, stored.profile.storeys, "Nothing is written before the owner confirms the plan")

            press("This is my plan")

            assertEquals(2, stored.profile.storeys)
            assertEquals(RoofShape.SLOPED, stored.profile.roofShape)
        }

    @Test
    fun theRoofChoicesAreOfferedInSpanishAndStoredTheSame() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(language = AppLanguage.SPANISH, rounds = listOf(listOf(facts[1])))
            press("Interpretar mi dibujo")

            assertTrue(shown("Inclinado"))
            press("Plano")

            assertEquals(
                "FLAT",
                stored.planInterview
                    ?.exchanges
                    ?.single()
                    ?.answer
                    ?.value,
            )
        }

    @Test
    fun anAnswerThatDisagreesWithTheDetailsIsSaidInTheReviewAndTheDetailsStay() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            // The owner declares two storeys after the question was asked and before answering it.
            show()
            press("Interpret my drawing")
            stored = stored.copy(profile = stored.profile.copy(storeys = 2))
            repeat(2) { onNode(hasContentDescription("One more")).performClick() }
            press("Confirm")
            press("I don't know")

            assertTrue(shown("Here you answered 3 storeys, but your details say 2. Your details were not changed"))
            press("This is my plan")

            assertEquals(2, stored.profile.storeys, "The earlier declaration is never overwritten")
            assertEquals(RoofShape.UNKNOWN, stored.profile.roofShape, "Not knowing settles nothing")
            assertEquals(
                "3",
                stored.confirmedPlan
                    ?.interview
                    ?.exchanges
                    ?.first()
                    ?.answer
                    ?.value,
                "The answer is kept as a record",
            )
        }

    @Test
    fun stairsAreShownCountedAddedWithATapAndRemoved() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(proposed = proposal.copy(stairs = listOf(p(0.75, 0.25))), rounds = emptyList())
            press("Interpret my drawing")
            assertTrue(shown("1 flight of stairs"))

            // One more, in the lower left room; outside the building it is refused.
            press("Add stairs")
            assertTrue(shown("Tap where the stairs are."))
            tapPlan(p(0.25, 0.75))
            assertTrue(shown("2 flights of stairs"))
            press("Add stairs")
            tapPlan(p(0.8, 0.8))
            assertTrue(shown("2 flights of stairs"))
            assertTrue(shown("That change would leave the plan broken, so it was not made."))

            // Tap the first one and remove it.
            tapPlan(p(0.75, 0.25))
            assertTrue(shown("Stairs"))
            press("Remove it")
            assertTrue(shown("1 flight of stairs"))
            press("This is my plan")

            val left = assertNotNull(stored.confirmedPlan).proposal.stairs.single()
            assertEquals(0.25, left.x, 0.01)
            assertEquals(0.75, left.y, 0.01)
        }

    @Test
    fun aPlanWithoutStairsDoesNotCountThem() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(rounds = emptyList())
            press("Interpret my drawing")

            assertTrue(shown("1 column"))
            assertFalse(shown("flight"), "Nothing is said about stairs a plan does not have")
            onNode(hasText("Add stairs") and hasClickAction()).assertExists()
        }

    @Test
    fun whetherTheOtherFloorsAreAlikeIsAnsweredWithYesOrNoAndADifferentDeclarationIsSaid() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val alike =
                settling(
                    ScriptedVisionAgent.planQuestion(
                        "Do the other floors have the same walls as this one?",
                        PlanQuestionKind.YES_NO,
                    ),
                    "STOREYS_ALIKE",
                )
            stored = stored.copy(profile = stored.profile.copy(storeys = 2))
            show(rounds = listOf(listOf(alike)))
            press("Interpret my drawing")

            assertTrue(shown("Do the other floors have the same walls as this one?"))
            // The owner says otherwise in the details before answering here.
            stored = stored.copy(profile = stored.profile.copy(storeysAlike = Answer.NO))
            press("Yes")

            assertTrue(
                shown(
                    "Here you answered Yes to whether the other floors have the same walls, but your details say No.",
                ),
            )
            press("This is my plan")
            assertEquals(Answer.NO, stored.profile.storeysAlike, "The declaration stays")
        }

    @Test
    fun stairsAndColumnsStampedOnTheDrawingThatThePlanLacksArePointedOutAndAddedWithOneTap() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val stamps =
                listOf(
                    PlanSymbol(PlanSymbolKind.STAIRS, p(200.0, 400.0)),
                    PlanSymbol(PlanSymbolKind.COLUMN, p(400.0, 200.0)),
                    PlanSymbol(PlanSymbolKind.COLUMN, p(200.0, 200.0)),
                )
            stored = stored.copy(planDrawing = drawing.copy(symbols = stamps))
            show(rounds = emptyList())
            press("Interpret my drawing")

            // The plan has the column of the upper left room; the other column and the stairs are not in it.
            assertTrue(shown("Your drawing has stairs here that the plan does not show."))
            assertTrue(shown("Your drawing has a column here that the plan does not show."))
            assertTrue(shown("1 column"))
            assertFalse(shown("flight"), "Nothing was copied from the drawing by itself")

            press("Add them")
            assertTrue(shown("1 flight of stairs"))
            assertFalse(shown("Your drawing has stairs here"))
            assertTrue(
                shown("Your drawing has a column here that the plan does not show."),
                "Each is the owner's own choice",
            )
            press("Add them to the plan")
            assertTrue(shown("2 columns"))
            press("This is my plan")

            val plan = assertNotNull(stored.confirmedPlan)
            assertEquals(PlanProposer.OWNER_EDIT, plan.proposedBy, "Adding them is the owner's edit")
            assertEquals(1, plan.proposal.stairs.size)
            assertEquals(2, plan.proposal.columns.size)
        }

    private companion object {
        const val BOARD = 760
    }
}
