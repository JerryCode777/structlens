package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.ProfileField
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The interview can record whether the ground floor is mostly open, as the owner declares it. */
class OpenGroundFloorAnswerTest {
    private val assessment = BuildingAssessment(id = "a", title = "Home")
    private val ownerAnswered = TurnScope.Interview(hasOwnerAnswer = true)
    private val toolbox = InspectionToolbox()

    private fun call(value: String) =
        ToolCall(
            "call-1",
            InspectionToolbox.UPDATE_PROFILE_ANSWER,
            JsonObject(mapOf("field" to JsonPrimitive("HAS_OPEN_GROUND_FLOOR"), "value" to JsonPrimitive(value))),
        )

    private fun status(state: BuildingAssessment): String {
        val outcome =
            toolbox
                .execute(
                    ToolCall("s", InspectionToolbox.GET_INSPECTION_STATUS),
                    state,
                    ownerAnswered,
                ).outcome
        val profile = assertIs<ToolOutcome.Accepted>(outcome).result.getValue("profile").jsonObject
        return profile.getValue("HAS_OPEN_GROUND_FLOOR").jsonPrimitive.content
    }

    @Test
    fun yesNoAndNotSureAreRecordedAndNothingElseChanges() {
        for (answer in Answer.entries) {
            val before = assessment.copy(profile = BuildingProfile(hasOpenGroundFloor = Answer.YES, storeys = 2))

            val execution = toolbox.execute(call(answer.name), before, ownerAnswered)

            assertIs<ToolOutcome.Accepted>(execution.outcome)
            assertEquals(ProfileField.HAS_OPEN_GROUND_FLOOR, execution.changedProfileField)
            assertEquals(before.profile.copy(hasOpenGroundFloor = answer), execution.assessment.profile)
        }
    }

    @Test
    fun anythingButYesNoOrUnknownIsRejected() {
        for (value in listOf("MOSTLY", "half open", "1", "")) {
            val execution = toolbox.execute(call(value), assessment, ownerAnswered)

            assertEquals(ToolRejection.INVALID_VALUE, assertIs<ToolOutcome.Rejected>(execution.outcome).reason)
            assertEquals(assessment, execution.assessment)
        }
    }

    @Test
    fun itComesOnlyFromTheOwnerDuringTheInterviewNeverFromAPhoto() {
        for (scope in listOf(TurnScope.Interview(hasOwnerAnswer = false), TurnScope.PhotoAnalysis("photo-1"))) {
            val execution = toolbox.execute(call("YES"), assessment, scope)

            val rejected = assertIs<ToolOutcome.Rejected>(execution.outcome)
            assertEquals(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, rejected.reason)
            assertEquals(assessment, execution.assessment)
        }
    }

    @Test
    fun theStatusShowsTheAnswerAndUnknownAsUnknown() {
        assertEquals("UNKNOWN", status(assessment))
        assertEquals("YES", status(assessment.copy(profile = BuildingProfile(hasOpenGroundFloor = Answer.YES))))
        assertEquals("NO", status(assessment.copy(profile = BuildingProfile(hasOpenGroundFloor = Answer.NO))))
    }

    @Test
    fun aScriptedInterviewRecordsItAndTheMatchingFindingAppears() =
        runTest {
            val engine = StructuralRuleEngine()
            assertFalse(engine.evaluate(assessment).findings.any { it.ruleId == "open-ground-floor" })
            val agent =
                ScriptedVisionAgent.replaying(
                    AgentReply.Proposal(toolCalls = listOf(call("YES"))),
                    AgentReply.Proposal(message = "How many storeys does the building have?"),
                )
            val assistant = InspectionAssistant(agent, toolbox, loadPhoto = { null })

            val turn =
                assistant.continueInterview(
                    assessment,
                    ownerMessage = "Yes, downstairs is a shop with no walls.",
                )

            assertEquals(Answer.YES, turn.assessment.profile.hasOpenGroundFloor)
            assertEquals(
                setOf(ProfileField.HAS_OPEN_GROUND_FLOOR),
                turn.assessment.interview
                    .first()
                    .changedProfileFields,
            )
            val finding = engine.evaluate(turn.assessment).findings.single { it.ruleId == "open-ground-floor" }
            assertTrue(InformationSource.OWNER_DECLARED in finding.sources)
        }

    @Test
    fun theInstructionsAskAboutItAsSomethingTheOwnerKnows() {
        assertTrue("whether the ground floor is mostly open" in AgentInstructions.INTERVIEW)
        assertTrue("yes, no or not sure" in AgentInstructions.INTERVIEW)
        assertFalse(ProfileField.HAS_OPEN_GROUND_FLOOR in HISTORY_FIELDS)
    }
}
