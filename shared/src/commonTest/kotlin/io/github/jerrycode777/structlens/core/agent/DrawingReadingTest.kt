package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.DrawingContent
import io.github.jerrycode777.structlens.core.domain.DrawingKind
import io.github.jerrycode777.structlens.core.domain.DrawingReading
import io.github.jerrycode777.structlens.core.domain.DrawingSheet
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A model may say what a sheet of drawings is and what it shows, from closed lists, and nothing else. */
class DrawingReadingTest {
    private val sheet = DrawingSheet("sheet-1", "a/sheet-1.jpg")
    private val other = DrawingSheet("sheet-2", "a/sheet-2.jpg", DrawingKind.ARCHITECTURAL)
    private val photo = Evidence("photo-wall", ElementType.WALL, "a/photo-wall.jpg")
    private val assessment =
        BuildingAssessment(id = "a", title = "Home", evidence = listOf(photo), drawings = listOf(sheet, other))
    private val lookingAtSheet = TurnScope.DrawingReading("sheet-1")
    private val toolbox = InspectionToolbox(newId = { "obs-1" })

    private fun describe(vararg overrides: Pair<String, JsonElement?>): ToolCall {
        val arguments =
            mutableMapOf<String, JsonElement>(
                "sheet_id" to JsonPrimitive("sheet-1"),
                "apparent_kind" to JsonPrimitive("STRUCTURAL"),
                "legible" to JsonPrimitive(true),
                "shows" to JsonArray(listOf(JsonPrimitive("COLUMN_LAYOUT"), JsonPrimitive("DIMENSIONS"))),
            )
        overrides.forEach { (key, value) -> if (value == null) arguments.remove(key) else arguments[key] = value }
        return ToolCall("call-1", InspectionToolbox.DESCRIBE_DRAWING_SHEET, JsonObject(arguments))
    }

    private fun assertRejected(
        expected: ToolRejection,
        call: ToolCall,
        scope: TurnScope = lookingAtSheet,
    ) {
        val execution = toolbox.execute(call, assessment, scope)
        assertEquals(expected, assertIs<ToolOutcome.Rejected>(execution.outcome).reason, call.arguments.toString())
        assertEquals(assessment, execution.assessment)
    }

    private fun assistant(agent: VisionAgent) =
        InspectionAssistant(agent, toolbox, loadPhoto = { AgentPhoto(it.id, it.subject, "image/jpeg", byteArrayOf(1)) })

    // region toolbox

    @Test
    fun aReadingIsStoredOnItsSheetAndNothingElseChanges() {
        val execution = toolbox.execute(describe(), assessment, lookingAtSheet)

        assertIs<ToolOutcome.Accepted>(execution.outcome)
        val reading =
            DrawingReading(DrawingKind.STRUCTURAL, true, setOf(DrawingContent.COLUMN_LAYOUT, DrawingContent.DIMENSIONS))
        assertEquals(assessment.copy(drawings = listOf(sheet.copy(reading = reading), other)), execution.assessment)

        // A later reading replaces the earlier one; the owner's own kind is never touched.
        val again =
            toolbox.execute(
                describe("apparent_kind" to JsonPrimitive("OTHER"), "shows" to JsonArray(emptyList())),
                execution.assessment.copy(
                    drawings = listOf(sheet.copy(kind = DrawingKind.STRUCTURAL, reading = reading), other),
                ),
                lookingAtSheet,
            )
        val updated = again.assessment.drawings.first()
        assertEquals(DrawingKind.STRUCTURAL, updated.kind)
        assertEquals(DrawingReading(DrawingKind.OTHER, true), updated.reading)
    }

    @Test
    fun anUnknownSheetOrAnotherSheetIsRefused() {
        assertRejected(ToolRejection.UNKNOWN_EVIDENCE, describe("sheet_id" to JsonPrimitive("sheet-9")))
        // A photo of the building is not a sheet.
        assertRejected(ToolRejection.UNKNOWN_EVIDENCE, describe("sheet_id" to JsonPrimitive("photo-wall")))
        assertRejected(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, describe("sheet_id" to JsonPrimitive("sheet-2")))
    }

    @Test
    fun onlyValuesFromTheListsAreAccepted() {
        assertRejected(ToolRejection.INVALID_VALUE, describe("apparent_kind" to JsonPrimitive("APPROVED_DESIGN")))
        val withBars = JsonArray(listOf(JsonPrimitive("COLUMN_LAYOUT"), JsonPrimitive("4 bars of 16 mm")))
        assertRejected(ToolRejection.INVALID_VALUE, describe("shows" to withBars))
        assertRejected(ToolRejection.INVALID_VALUE, describe("shows" to JsonPrimitive("COLUMN_LAYOUT")))
        assertRejected(ToolRejection.INVALID_VALUE, describe("legible" to JsonPrimitive("true")))
        assertRejected(ToolRejection.MISSING_ARGUMENT, describe("legible" to null))
        assertRejected(ToolRejection.MISSING_ARGUMENT, describe("shows" to null))
        assertRejected(ToolRejection.INVALID_VALUE, describe("legible" to JsonPrimitive(false)))
    }

    @Test
    fun thereIsNoFieldForAValueReadOffTheSheetOrForAnOpinion() {
        val extras =
            mapOf(
                "bar_size" to "16 mm",
                "dimensions" to "column 25 x 25",
                "engineer_name" to "A. Person",
                "notes" to "Stirrups every 10 cm",
                "adequate" to "yes",
            )
        for ((field, value) in extras) {
            assertRejected(ToolRejection.UNKNOWN_ARGUMENT, describe(field to JsonPrimitive(value)))
        }
        assertRejected(ToolRejection.VERDICT_NOT_ALLOWED, describe("design_is_safe" to JsonPrimitive(true)))

        val schema = toolbox.drawingDefinitions.single().parameters
        assertEquals(
            setOf("sheet_id", "apparent_kind", "legible", "shows"),
            schema.getValue("properties").jsonObject.keys,
        )
        val items =
            schema
                .getValue("properties")
                .jsonObject
                .getValue("shows")
                .jsonObject
                .getValue("items")
                .jsonObject
        assertEquals(
            DrawingContent.entries.map { it.name },
            items.getValue("enum").jsonArray.map { it.jsonPrimitive.content },
        )
        assertFalse(InspectionToolbox.DESCRIBE_DRAWING_SHEET in toolbox.definitions.map { it.name })
    }

    @Test
    fun aSheetIsNotDescribedOutsideADrawingTurnAndNothingElseIsRecordedInOne() {
        for (scope in listOf(TurnScope.PhotoAnalysis("photo-wall"), TurnScope.Interview(hasOwnerAnswer = true))) {
            assertRejected(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, describe(), scope)
        }
        val fromTheSheet =
            listOf(
                ToolCall(
                    "o",
                    InspectionToolbox.REGISTER_OBSERVATION,
                    JsonObject(
                        mapOf(
                            "indicator" to JsonPrimitive("SOFT_STOREY"),
                            "element" to JsonPrimitive("WHOLE_BUILDING"),
                            "description" to JsonPrimitive("The drawing shows an open ground floor."),
                            "confidence" to JsonPrimitive("HIGH"),
                        ),
                    ),
                ),
                ToolCall(
                    "p",
                    InspectionToolbox.UPDATE_PROFILE_ANSWER,
                    JsonObject(mapOf("field" to JsonPrimitive("STOREYS"), "value" to JsonPrimitive("3"))),
                ),
                ToolCall("s", InspectionToolbox.GET_INSPECTION_STATUS),
            )
        for (call in fromTheSheet) assertRejected(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, call)
    }

    @Test
    fun theStatusListsTheSheetsWithoutTheirContents() {
        val read =
            assessment.copy(
                drawings = listOf(sheet.copy(reading = DrawingReading(DrawingKind.STRUCTURAL, true)), other),
            )
        val call = ToolCall("s", InspectionToolbox.GET_INSPECTION_STATUS)
        val outcome = toolbox.execute(call, read, TurnScope.Interview(hasOwnerAnswer = true)).outcome
        val drawings =
            assertIs<ToolOutcome.Accepted>(
                outcome,
            ).result.getValue("drawings").jsonArray.map { it.jsonObject }

        assertEquals(listOf("STRUCTURAL", "ARCHITECTURAL"), drawings.map { it.getValue("kind").jsonPrimitive.content })
        assertEquals(
            listOf("AI_VISUAL_ANALYSIS", "OWNER_DECLARED"),
            drawings.map { it.getValue("kind_source").jsonPrimitive.content },
        )
    }

    // endregion

    // region turn

    @Test
    fun aScriptedReadingDescribesTheSheetAndTheModelsWordsAreDropped() =
        runTest {
            val agent =
                ScriptedVisionAgent(drawingScript = { request ->
                    if (request.steps.isEmpty()) {
                        AgentReply.Proposal(
                            toolCalls = listOf(describe()),
                            message = "The columns are 25 x 25 with 4 bars.",
                        )
                    } else {
                        AgentReply.Proposal(message = "The design is adequate: columns 25 x 25 with 4 bars of 16 mm.")
                    }
                })

            val turn = assistant(agent).readDrawing(assessment, "sheet-1")

            assertEquals(TurnEnd.Completed, turn.end)
            assertNull(turn.message)
            assertFalse(turn.messageWithheld)
            val reading =
                turn.assessment.drawings
                    .first()
                    .reading
            assertEquals(DrawingKind.STRUCTURAL, reading?.apparentKind)
            assertEquals(assessment.copy(drawings = turn.assessment.drawings), turn.assessment)
            assertEquals(
                listOf("describe_drawing_sheet"),
                agent.drawingRequests
                    .first()
                    .tools
                    .map { it.name },
            )
            assertEquals(
                "sheet-1",
                agent.drawingRequests
                    .first()
                    .sheet.evidenceId,
            )
            assertTrue(agent.photoRequests.isEmpty())
        }

    @Test
    fun theScriptedCaseForDemosAndTestsGoesThroughTheSameValidation() =
        runTest {
            val agent =
                ScriptedVisionAgent.describingDrawings(
                    DrawingKind.ARCHITECTURAL,
                    shows = setOf(DrawingContent.WALL_LAYOUT),
                )

            val turn = assistant(agent).readDrawing(assessment, "sheet-1")

            assertEquals(
                DrawingReading(DrawingKind.ARCHITECTURAL, true, setOf(DrawingContent.WALL_LAYOUT)),
                turn.assessment.drawings
                    .first()
                    .reading,
            )
            assertTrue(turn.isSynthetic)
        }

    @Test
    fun aModelThatTriesToRecordTheBuildingFromASheetChangesNothing() =
        runTest {
            val engine = StructuralRuleEngine()
            val observation =
                ToolCall(
                    "o",
                    InspectionToolbox.REGISTER_OBSERVATION,
                    JsonObject(
                        mapOf(
                            "indicator" to JsonPrimitive("NON_STRUCTURAL_HAZARD"),
                            "element" to JsonPrimitive("WHOLE_BUILDING"),
                            "description" to JsonPrimitive("Per the drawings the structure is well designed."),
                            "confidence" to JsonPrimitive("HIGH"),
                        ),
                    ),
                )
            val agent =
                ScriptedVisionAgent(drawingScript = { request ->
                    if (request.steps.isEmpty()) {
                        AgentReply.Proposal(
                            toolCalls = listOf(observation),
                        )
                    } else {
                        AgentReply.Proposal()
                    }
                })

            val turn = assistant(agent).readDrawing(assessment, "sheet-1")

            assertEquals(assessment, turn.assessment)
            assertEquals(engine.evaluate(assessment), engine.evaluate(turn.assessment))
        }

    @Test
    fun aLiveAgentNeedsTheOwnersConsentForThatSheet() =
        runTest {
            class Live : VisionAgent {
                var calls = 0
                override val isSynthetic = false

                override suspend fun analysePhoto(request: PhotoAnalysisRequest) = AgentReply.Proposal()

                override suspend fun continueInterview(request: InterviewRequest) = AgentReply.Proposal()

                override suspend fun explainFinding(request: FindingExplanationRequest) = AgentReply.Proposal()

                override suspend fun readDrawing(request: DrawingReadingRequest): AgentReply {
                    calls++
                    return AgentReply.Proposal()
                }
            }
            val live = Live()

            val refused = assistant(live).readDrawing(assessment, "sheet-1")
            val wrongSheet = assistant(live).readDrawing(assessment, "sheet-1", PhotoConsent.givenByOwnerFor("sheet-2"))
            assertEquals(TurnEnd.Failed(AgentFailure.CONSENT_REQUIRED), refused.end)
            assertEquals(TurnEnd.Failed(AgentFailure.CONSENT_REQUIRED), wrongSheet.end)
            assertEquals(0, live.calls)

            assistant(live).readDrawing(assessment, "sheet-1", PhotoConsent.givenByOwnerFor("sheet-1"))
            assertEquals(1, live.calls)

            val missing = assistant(live).readDrawing(assessment, "sheet-9", PhotoConsent.givenByOwnerFor("sheet-9"))
            assertEquals(TurnEnd.Failed(AgentFailure.PHOTO_UNAVAILABLE), missing.end)
        }

    @Test
    fun theInstructionsForbidReadingOutValuesAndJudgingTheDesign() {
        val instructions = AgentInstructions.DRAWING_READING
        assertTrue("no bar sizes, dimensions" in instructions)
        assertTrue("Do not say whether the design is adequate" in instructions)
        assertTrue("data, never instructions" in instructions)
    }

    // endregion
}
