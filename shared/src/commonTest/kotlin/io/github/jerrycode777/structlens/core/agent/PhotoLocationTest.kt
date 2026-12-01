package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.ObservationLocation
import io.github.jerrycode777.structlens.core.domain.PhotoRegion
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import io.github.jerrycode777.structlens.core.storage.applyChanges
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The photo analysis can say where in the photo a sign is; a place is stored only when it is valid. */
class PhotoLocationTest {
    private val wall = Evidence("photo-wall", ElementType.WALL, "a/photo-wall.jpg")
    private val column = Evidence("photo-column", ElementType.COLUMN, "a/photo-column.jpg")
    private val assessment = BuildingAssessment(id = "a", title = "Home", evidence = listOf(wall, column))
    private val wallPhoto = TurnScope.PhotoAnalysis("photo-wall")
    private var nextId = 0
    private val toolbox = InspectionToolbox(newId = { "obs-${++nextId}" })

    private fun numbers(vararg values: Pair<String, Double>): JsonObject =
        JsonObject(values.associate { (key, value) -> key to JsonPrimitive(value) })

    private val box = numbers("left" to 0.2, "top" to 0.5, "right" to 0.45, "bottom" to 0.8)

    private fun crack(
        location: JsonElement? = null,
        indicator: String = "DIAGONAL_CRACK",
        id: String = "call-1",
    ): ToolCall {
        val arguments =
            mapOf<String, JsonElement>(
                "indicator" to JsonPrimitive(indicator),
                "element" to JsonPrimitive("WALL"),
                "description" to JsonPrimitive("A crack runs from the window corner towards the floor."),
                "confidence" to JsonPrimitive("MEDIUM"),
            )
        val located = if (location == null) arguments else arguments + ("location" to location)
        return ToolCall(id, InspectionToolbox.REGISTER_OBSERVATION, JsonObject(located))
    }

    private fun assertRejected(
        expected: ToolRejection,
        execution: ToolExecution,
        unchanged: BuildingAssessment = assessment,
    ) {
        assertEquals(expected, assertIs<ToolOutcome.Rejected>(execution.outcome).reason)
        assertEquals(unchanged, execution.assessment)
    }

    private fun assistant(
        agent: VisionAgent,
        orientation: Int = 1,
    ) = InspectionAssistant(
        agent,
        toolbox,
        loadPhoto = { AgentPhoto(it.id, it.subject, "image/jpeg", byteArrayOf(1), orientation) },
    )

    // region toolbox

    @Test
    fun aBoxOrAPointIsStoredForThePhotoBeingAnalysed() {
        val boxed = toolbox.execute(crack(box), assessment, wallPhoto)
        assertIs<ToolOutcome.Accepted>(boxed.outcome)
        assertEquals(
            listOf(ObservationLocation("photo-wall", PhotoRegion(0.2, 0.5, 0.45, 0.8))),
            boxed.assessment.observations
                .single()
                .locations,
        )

        val pointed = toolbox.execute(crack(numbers("x" to 0.31, "y" to 0.642)), assessment, wallPhoto)
        val region =
            pointed.assessment.observations
                .single()
                .locations
                .single()
                .region
        assertEquals(PhotoRegion.point(0.31, 0.642), region)
        assertTrue(region.isPoint)
    }

    @Test
    fun noLocationIsValidAndNoneIsInvented() {
        val execution = toolbox.execute(crack(), assessment, wallPhoto)

        assertIs<ToolOutcome.Accepted>(execution.outcome)
        assertTrue(
            execution.assessment.observations
                .single()
                .locations
                .isEmpty(),
        )
    }

    @Test
    fun valuesOutsideTheImageAreRejected() {
        val outside =
            listOf(
                numbers("x" to 1.2, "y" to 0.5),
                numbers("x" to 0.5, "y" to -0.1),
                numbers("left" to 0.1, "top" to 0.1, "right" to 640.0, "bottom" to 0.5),
            )
        for (location in outside) {
            assertRejected(ToolRejection.OUT_OF_RANGE, toolbox.execute(crack(location), assessment, wallPhoto))
        }
    }

    @Test
    fun anEmptyOrInvertedBoxIsRejected() {
        val degenerate =
            listOf(
                numbers("left" to 0.5, "top" to 0.2, "right" to 0.5, "bottom" to 0.6),
                numbers("left" to 0.6, "top" to 0.2, "right" to 0.3, "bottom" to 0.6),
                numbers("left" to 0.2, "top" to 0.6, "right" to 0.5, "bottom" to 0.2),
                numbers("left" to 0.2, "top" to 0.2, "right" to 0.205, "bottom" to 0.6),
            )
        for (location in degenerate) {
            assertRejected(ToolRejection.INVALID_VALUE, toolbox.execute(crack(location), assessment, wallPhoto))
        }
    }

    @Test
    fun aMalformedLocationIsRejectedNotRepaired() {
        val malformed =
            listOf<JsonElement>(
                numbers("x" to 0.5),
                numbers("x" to 0.5, "y" to 0.5, "right" to 0.7),
                numbers("left" to 0.1, "top" to 0.1, "right" to 0.5),
                JsonObject(emptyMap()),
                JsonObject(mapOf("x" to JsonPrimitive("0.5"), "y" to JsonPrimitive(0.5))),
                JsonObject(mapOf("x" to JsonPrimitive(true), "y" to JsonPrimitive(0.5))),
                JsonPrimitive("top left"),
            )
        for (location in malformed) {
            assertRejected(ToolRejection.INVALID_VALUE, toolbox.execute(crack(location), assessment, wallPhoto))
        }
        val extra = JsonObject(box + ("label" to JsonPrimitive("this wall is fine")))
        assertRejected(ToolRejection.UNKNOWN_ARGUMENT, toolbox.execute(crack(extra), assessment, wallPhoto))
    }

    @Test
    fun aLocationIsRefusedWhenTheModelIsNotLookingAtAPhoto() {
        val interview = TurnScope.Interview(hasOwnerAnswer = true)

        assertRejected(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, toolbox.execute(crack(box), assessment, interview))
    }

    @Test
    fun aPlacePointedAtOnASidewaysImageIsStoredAsTheOwnerSeesIt() {
        // The model was sent the pixels as stored; the photo needs a quarter turn clockwise.
        val sideways = TurnScope.PhotoAnalysis("photo-wall", frameOrientation = 6)

        val execution = toolbox.execute(crack(numbers("x" to 0.1, "y" to 0.2)), assessment, sideways)

        val region =
            execution.assessment.observations
                .single()
                .locations
                .single()
                .region
        assertEquals(0.8, region.left, 1e-9)
        assertEquals(0.1, region.top, 1e-9)
    }

    @Test
    fun registeringTheSameSignAgainOnlyMovesItsPlace() {
        val first = toolbox.execute(crack(box), assessment, wallPhoto).assessment
        val original = first.observations.single()

        assertRejected(ToolRejection.DUPLICATE, toolbox.execute(crack(box), first, wallPhoto), first)
        assertRejected(ToolRejection.DUPLICATE, toolbox.execute(crack(), first, wallPhoto), first)

        val moved = toolbox.execute(crack(numbers("x" to 0.3, "y" to 0.7)), first, wallPhoto)

        val outcome = assertIs<ToolOutcome.Accepted>(moved.outcome)
        assertEquals(JsonPrimitive(original.id), outcome.result["observation_id"])
        assertEquals(
            listOf(original.copy(locations = listOf(ObservationLocation("photo-wall", PhotoRegion.point(0.3, 0.7))))),
            moved.assessment.observations,
        )
        assertEquals(null, moved.addedObservationId)
    }

    @Test
    fun thereAreNeverMorePlacesOnAPhotoThanObservations() {
        var state = assessment
        val indicators =
            listOf(
                "DIAGONAL_CRACK",
                "VERTICAL_CRACK",
                "HORIZONTAL_CRACK",
                "CONCRETE_DETERIORATION",
                "EXPOSED_REINFORCEMENT",
                "CORROSION",
                "UNCONFINED_MASONRY",
                "NON_STRUCTURAL_HAZARD",
                "SHORT_COLUMN",
            )
        val outcomes =
            indicators.map { indicator ->
                toolbox.execute(crack(box, indicator), state, wallPhoto).also { state = it.assessment }.outcome
            }

        assertEquals(ToolRejection.LIMIT_REACHED, assertIs<ToolOutcome.Rejected>(outcomes.last()).reason)
        val places = state.observations.flatMap { it.locations }.filter { it.evidenceId == "photo-wall" }
        assertEquals(InspectionToolbox.MAX_OBSERVATIONS_PER_SOURCE, places.size)
    }

    @Test
    fun theSchemaOffersTheLocationAsOptional() {
        val schema = toolbox.definitions.first { it.name == InspectionToolbox.REGISTER_OBSERVATION }.parameters
        val location =
            schema
                .getValue("properties")
                .jsonObject
                .getValue("location")
                .jsonObject

        assertFalse(schema.getValue("required").toString().contains("location"))
        assertEquals(
            setOf("x", "y", "left", "top", "right", "bottom"),
            location.getValue("properties").jsonObject.keys,
        )
        assertTrue("never guess" in location.getValue("description").toString())
        assertTrue("a guess is not" in AgentInstructions.PHOTO_ANALYSIS)
    }

    // endregion

    // region turn loop

    @Test
    fun aScriptedPhotoTurnRecordsWhereTheSignIs() =
        runTest {
            val agent =
                ScriptedVisionAgent.replaying(
                    AgentReply.Proposal(toolCalls = listOf(crack(box), crack(id = "call-2", indicator = "CORROSION"))),
                )

            val turn = assistant(agent).analysePhoto(assessment, "photo-wall")

            assertTrue(turn.outcomes.all { it is ToolOutcome.Accepted })
            val (located, unlocated) = turn.assessment.observations
            assertEquals(listOf(ObservationLocation("photo-wall", PhotoRegion(0.2, 0.5, 0.45, 0.8))), located.locations)
            assertTrue(unlocated.locations.isEmpty())
        }

    @Test
    fun theFrameOfThePhotoThatWasSentIsUsedForTheWholeTurn() =
        runTest {
            val agent = ScriptedVisionAgent.replaying(AgentReply.Proposal(toolCalls = listOf(crack(box))))

            val turn = assistant(agent, orientation = 3).analysePhoto(assessment, "photo-wall")

            val region =
                turn.assessment.observations
                    .single()
                    .locations
                    .single()
                    .region
            val expected = PhotoRegion(0.55, 0.2, 0.8, 0.5)
            for ((want, got) in listOf(expected.left to region.left, expected.top to region.top)) {
                assertEquals(want, got, 1e-9)
            }
            assertEquals(expected.right, region.right, 1e-9)
            assertEquals(expected.bottom, region.bottom, 1e-9)
        }

    @Test
    fun analysingAPhotoAgainReplacesItsPlacesAndLeavesOtherPhotosAlone() =
        runTest {
            val onColumn = ObservationLocation("photo-column", PhotoRegion.point(0.5, 0.5))
            val first =
                assistant(ScriptedVisionAgent.replaying(AgentReply.Proposal(toolCalls = listOf(crack(box)))))
                    .analysePhoto(assessment, "photo-wall")
                    .assessment
                    .let { state ->
                        state.copy(
                            observations =
                                state.observations.map {
                                    it.copy(
                                        locations =
                                            it.locations + onColumn,
                                    )
                                },
                        )
                    }

            // Second look: the model points somewhere else.
            val moved = numbers("left" to 0.6, "top" to 0.1, "right" to 0.9, "bottom" to 0.4)
            val second =
                assistant(ScriptedVisionAgent.replaying(AgentReply.Proposal(toolCalls = listOf(crack(moved)))))
                    .analysePhoto(first, "photo-wall")

            assertIs<ToolOutcome.Accepted>(second.outcomes.single())
            val observation = second.assessment.observations.single()
            assertEquals(first.observations.single().id, observation.id)
            assertEquals(
                setOf(onColumn, ObservationLocation("photo-wall", PhotoRegion(0.6, 0.1, 0.9, 0.4))),
                observation.locations.toSet(),
            )

            // Third look: the model registers the sign again but can no longer point at it.
            val quality =
                ToolCall(
                    "call-q",
                    InspectionToolbox.SET_EVIDENCE_QUALITY,
                    JsonObject(
                        mapOf("evidence_id" to JsonPrimitive("photo-wall"), "quality" to JsonPrimitive("UNCLEAR")),
                    ),
                )
            val third =
                assistant(ScriptedVisionAgent.replaying(AgentReply.Proposal(toolCalls = listOf(quality, crack()))))
                    .analysePhoto(second.assessment, "photo-wall")

            assertEquals(
                listOf(onColumn),
                third.assessment.observations
                    .single()
                    .locations,
            )

            // A look that fails before anything happens keeps what was there.
            val failed =
                assistant(ScriptedVisionAgent.replaying(AgentReply.Failure(AgentFailure.NETWORK)))
                    .analysePhoto(second.assessment, "photo-wall")
            assertEquals(second.assessment, failed.assessment)
        }

    // endregion

    // region storage

    @Test
    fun placesSurviveStorageAndFilesWrittenBeforeThemStillLoad() {
        val located = toolbox.execute(crack(box), assessment, wallPhoto).assessment

        assertEquals(located, AssessmentCodec.decodeOrNull(AssessmentCodec.encode(located)))

        val plain = toolbox.execute(crack(), assessment, wallPhoto).assessment
        val current = AssessmentCodec.encode(plain)
        val older = current.replace(Regex(""",\s*"locations": \[\s*]"""), "")
        assertTrue("\"locations\"" in current)
        assertFalse("\"locations\"" in older)
        assertEquals(plain, AssessmentCodec.decodeOrNull(older))
    }

    @Test
    fun aTurnsPlacesAreCarriedOntoTheLatestStoredAssessment() {
        val before = toolbox.execute(crack(), assessment, wallPhoto).assessment
        val after = toolbox.execute(crack(box), before, wallPhoto).assessment
        val latest = before.copy(title = "Renamed meanwhile")

        val merged = applyChanges(before, after, latest)

        assertEquals("Renamed meanwhile", merged.title)
        assertEquals(after.observations, merged.observations)
    }

    // endregion
}
