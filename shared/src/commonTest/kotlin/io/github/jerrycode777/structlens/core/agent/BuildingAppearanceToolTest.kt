package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.domain.AppearanceColour
import io.github.jerrycode777.structlens.core.domain.AppearanceFinish
import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.PlanStrokeTool
import io.github.jerrycode777.structlens.core.domain.WallFinish
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A model may say how the home looks in a photo, so the sketch can resemble it. That is cosmetic:
 * closed values only, the owner's own choices are never replaced, and no finding ever comes of it.
 */
class BuildingAppearanceToolTest {
    private val facade = Evidence("photo-facade", ElementType.FACADE, "a/photo-facade.jpg")
    private val assessment = BuildingAssessment(id = "a", title = "Home", evidence = listOf(facade))
    private val photo = TurnScope.PhotoAnalysis("photo-facade")
    private val toolbox = InspectionToolbox(newId = { "obs-1" })

    private fun rgb(
        r: Int,
        g: Int,
        b: Int,
    ): JsonElement = JsonObject(mapOf("r" to JsonPrimitive(r), "g" to JsonPrimitive(g), "b" to JsonPrimitive(b)))

    private fun call(vararg arguments: Pair<String, JsonElement>) =
        ToolCall("look", InspectionToolbox.DESCRIBE_BUILDING_APPEARANCE, JsonObject(arguments.toMap()))

    private fun assertRejected(
        expected: ToolRejection,
        call: ToolCall,
        on: BuildingAssessment = assessment,
        scope: TurnScope = photo,
    ) {
        val execution = toolbox.execute(call, on, scope)
        assertEquals(expected, assertIs<ToolOutcome.Rejected>(execution.outcome, call.arguments.toString()).reason)
        assertEquals(on, execution.assessment, "A refused call changes nothing")
    }

    @Test
    fun whatIsSeenInThePhotoIsStoredWithThePhotoAsItsSourceAndTheRestStaysUnknown() {
        val execution =
            toolbox.execute(
                call("wall_colour" to rgb(200, 180, 150), "wall_finish" to JsonPrimitive("PLASTERED")),
                assessment,
                photo,
            )

        assertIs<ToolOutcome.Accepted>(execution.outcome)
        val look = execution.assessment.appearance ?: error("No appearance stored")
        assertEquals(AppearanceColour.seenInPhoto(0xC8B496, "photo-facade"), look.wallColour)
        assertEquals(InformationSource.AI_VISUAL_ANALYSIS, look.wallColour?.source)
        assertEquals(AppearanceFinish.seenInPhoto(WallFinish.PLASTERED, "photo-facade"), look.wallFinish)
        // What the photo did not show is not guessed.
        assertNull(look.roofColour)
        assertNull(look.doorColour)
        assertNull(look.windowFrameColour)
        // Only the look changed.
        assertEquals(assessment, execution.assessment.copy(appearance = null))
    }

    @Test
    fun aColourTheOwnerPickedIsNeverReplacedAndTheModelIsToldSo() {
        val owners =
            BuildingAppearance(
                wallColour = AppearanceColour.chosenByOwner(0x112233),
                roofColour = AppearanceColour.seenInPhoto(0x000000, "photo-facade"),
            )
        val before = assessment.copy(appearance = owners)

        val execution =
            toolbox.execute(call("wall_colour" to rgb(255, 0, 0), "roof_colour" to rgb(120, 60, 30)), before, photo)

        val accepted = assertIs<ToolOutcome.Accepted>(execution.outcome)
        val look = execution.assessment.appearance ?: error("No appearance stored")
        assertEquals(AppearanceColour.chosenByOwner(0x112233), look.wallColour, "The owner's choice stays")
        // An earlier reading of a photo may be replaced by a newer one.
        assertEquals(AppearanceColour.seenInPhoto(0x783C1E, "photo-facade"), look.roofColour)
        assertEquals(
            listOf("wall_colour"),
            accepted.result.getValue("kept_owner_choice").jsonArray.map {
                it.jsonPrimitive.content
            },
        )
        assertEquals(
            listOf("roof_colour"),
            accepted.result
                .getValue("stored")
                .jsonArray
                .map { it.jsonPrimitive.content },
        )
    }

    @Test
    fun aStoreyThatLooksDifferentGetsItsOwnWallsAndTheBuildingKeepsIts() {
        val whole = toolbox.execute(call("wall_colour" to rgb(10, 20, 30)), assessment, photo).assessment

        val upper =
            toolbox
                .execute(
                    call(
                        "storey" to JsonPrimitive(2),
                        "wall_colour" to rgb(180, 90, 60),
                        "wall_finish" to JsonPrimitive("EXPOSED_BRICK"),
                    ),
                    whole,
                    photo,
                ).assessment
        val look = upper.appearance ?: error("No appearance stored")

        assertEquals(0x0A141E, look.wallColourOf(1)?.rgb)
        assertEquals(0xB45A3C, look.wallColourOf(2)?.rgb)
        assertEquals(WallFinish.EXPOSED_BRICK, look.wallFinishOf(2)?.finish)
        assertNull(look.wallFinishOf(1), "The finish of the other storeys is still unknown")
        // The owner's own colour for a storey is kept too.
        val owners =
            upper.copy(
                appearance =
                    look.copy(
                        storeyWallColours =
                            mapOf(2 to AppearanceColour.chosenByOwner(0x00FF00)),
                    ),
            )
        val again = toolbox.execute(call("storey" to JsonPrimitive(2), "wall_colour" to rgb(1, 2, 3)), owners, photo)
        assertEquals(
            0x00FF00,
            again.assessment.appearance
                ?.wallColourOf(2)
                ?.rgb,
        )
    }

    @Test
    fun onlyColoursAndListedFinishesAreTakenAndOnlyForThePhotoBeingAnalysed() {
        assertRejected(ToolRejection.OUT_OF_RANGE, call("wall_colour" to rgb(256, 0, 0)))
        assertRejected(ToolRejection.OUT_OF_RANGE, call("wall_colour" to rgb(-1, 0, 0)))
        assertRejected(ToolRejection.INVALID_VALUE, call("wall_colour" to JsonPrimitive("#C8B496")))
        assertRejected(
            ToolRejection.INVALID_VALUE,
            call("wall_colour" to JsonObject(mapOf("r" to JsonPrimitive(1), "g" to JsonPrimitive(2)))),
        )
        assertRejected(
            ToolRejection.INVALID_VALUE,
            call(
                "wall_colour" to
                    JsonObject(mapOf("r" to JsonPrimitive(1.5), "g" to JsonPrimitive(2), "b" to JsonPrimitive(3))),
            ),
        )
        // A finish is a look from a closed list: there is no way to say a material or a state.
        assertRejected(ToolRejection.INVALID_VALUE, call("wall_finish" to JsonPrimitive("CRACKED_ADOBE")))
        assertRejected(ToolRejection.OUT_OF_RANGE, call("storey" to JsonPrimitive(0), "wall_colour" to rgb(1, 2, 3)))
        assertRejected(ToolRejection.MISSING_ARGUMENT, call())
        assertRejected(ToolRejection.MISSING_ARGUMENT, call("storey" to JsonPrimitive(1)))
        // No field for a remark, a material, a condition or another photo.
        for (extra in listOf("material", "condition", "note", "evidence_id", "source")) {
            assertRejected(
                ToolRejection.UNKNOWN_ARGUMENT,
                call("wall_colour" to rgb(1, 2, 3), extra to JsonPrimitive("x")),
            )
        }
        // A field that names a verdict is refused as one.
        assertRejected(
            ToolRejection.VERDICT_NOT_ALLOWED,
            call("wall_colour" to rgb(1, 2, 3), "priority" to JsonPrimitive("HIGH")),
        )
        // Not in an interview, not on a drawing or a plan: only while a photo is analysed.
        val colour = call("wall_colour" to rgb(1, 2, 3))
        assertRejected(
            ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
            colour,
            scope = TurnScope.Interview(hasOwnerAnswer = true),
        )
        assertRejected(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, colour, scope = TurnScope.PlanInterpretation)
        assertRejected(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, colour, scope = TurnScope.DrawingReading("sheet"))
    }

    @Test
    fun theLookOfTheBuildingNeverBecomesAFinding() {
        val engine = StructuralRuleEngine()
        val before = engine.evaluate(assessment)

        val coloured =
            toolbox
                .execute(
                    call(
                        "wall_colour" to rgb(90, 40, 20),
                        "roof_colour" to rgb(30, 30, 30),
                        "door_colour" to rgb(0, 80, 160),
                        "window_frame_colour" to rgb(255, 255, 255),
                        "wall_finish" to JsonPrimitive("EXPOSED_BRICK"),
                    ),
                    assessment,
                    photo,
                ).assessment

        assertTrue(coloured.appearance != null)
        assertTrue(coloured.observations.isEmpty(), "A look is not an observation")
        assertEquals(before, engine.evaluate(coloured), "The rule engine reads none of it")
    }

    @Test
    fun aPhotoThatIsNotOfAHomeLeavesNoColourBehind() {
        val coloured = toolbox.execute(call("wall_colour" to rgb(1, 2, 3)), assessment, photo).assessment
        val report =
            ToolCall(
                "scope",
                InspectionToolbox.REPORT_PHOTO_OUT_OF_SCOPE,
                JsonObject(mapOf("reason" to JsonPrimitive("NOT_A_BUILDING"))),
            )

        val closed = toolbox.execute(report, coloured, photo).assessment

        assertNull(closed.appearance)
        // And once it is out of scope, nothing more is taken from it.
        assertRejected(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, call("wall_colour" to rgb(1, 2, 3)), on = closed)
    }

    @Test
    fun aScriptedPhotoTurnStoresTheLookThroughTheSameValidation() =
        runTest {
            val agent =
                ScriptedVisionAgent(photoScript = { request ->
                    if (request.steps.isEmpty()) {
                        AgentReply.Proposal(
                            toolCalls =
                                listOf(
                                    call("wall_colour" to rgb(200, 180, 150)),
                                    call("roof_colour" to rgb(300, 0, 0)),
                                ),
                        )
                    } else {
                        AgentReply.Proposal()
                    }
                })
            val assistant =
                InspectionAssistant(
                    agent,
                    toolbox,
                    loadPhoto = { AgentPhoto(it.id, it.subject, "image/jpeg", byteArrayOf(1)) },
                )

            val turn = assistant.analysePhoto(assessment, "photo-facade")

            assertEquals(
                0xC8B496,
                turn.assessment.appearance
                    ?.wallColour
                    ?.rgb,
            )
            assertNull(turn.assessment.appearance?.roofColour, "The colour out of range was refused, not clamped")
            assertEquals(1, turn.outcomes.count { it is ToolOutcome.Rejected })
        }

    @Test
    fun eachToolIsOfferedOnlyInTheKindOfTurnItBelongsTo() =
        runTest {
            val agent = ScriptedVisionAgent()
            val assistant =
                InspectionAssistant(
                    agent,
                    toolbox,
                    loadPhoto = { AgentPhoto(it.id, it.subject, "image/jpeg", byteArrayOf(1)) },
                )
            val drawn =
                assessment.copy(
                    planDrawing =
                        PlanDrawing(
                            listOf(PlanStroke(listOf(PlanPoint(0.0, 0.0), PlanPoint(90.0, 60.0)), PlanStrokeTool.RECT)),
                        ),
                )

            assistant.analysePhoto(drawn, "photo-facade")
            assistant.continueInterview(drawn)
            assistant.interpretPlan(drawn)

            val inPhoto =
                agent.photoRequests
                    .first()
                    .tools
                    .map { it.name }
            val inInterview =
                agent.interviewRequests
                    .first()
                    .tools
                    .map { it.name }
            val inPlan =
                agent.planRequests
                    .first()
                    .tools
                    .map { it.name }
            val look = InspectionToolbox.DESCRIBE_BUILDING_APPEARANCE
            val planTools = listOf(InspectionToolbox.ASK_ABOUT_PLAN, InspectionToolbox.PROPOSE_PLAN_FROM_DRAWING)
            // The look of the building: only while a photo is analysed.
            assertTrue(look in inPhoto)
            assertTrue(look !in inInterview)
            assertTrue(look !in inPlan)
            // Asking about the drawing and proposing the plan: only in the plan turn.
            assertEquals(planTools, inPlan)
            assertTrue(planTools.none { it in inPhoto || it in inInterview })
            // What a photo turn and an interview share is the same list.
            assertEquals(inInterview, inPhoto - look)
        }
}
