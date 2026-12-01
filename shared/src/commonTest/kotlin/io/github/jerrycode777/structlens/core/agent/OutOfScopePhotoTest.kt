package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.assessment.PhotoRequestReason
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.assessment.inspectionPlanFor
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.PhotoScopeIssue
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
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

/** A photo that does not show a home is reported as such and never turned into building observations. */
class OutOfScopePhotoTest {
    private val facade = Evidence("photo-facade", ElementType.FACADE, "a/photo-facade.jpg")
    private val wall = Evidence("photo-wall", ElementType.WALL, "a/photo-wall.jpg")
    private val assessment = BuildingAssessment(id = "a", title = "Home", evidence = listOf(facade, wall))
    private val facadePhoto = TurnScope.PhotoAnalysis("photo-facade")
    private val toolbox = InspectionToolbox(newId = { "obs-1" })

    private fun call(
        name: String,
        vararg arguments: Pair<String, String>,
    ) = ToolCall("call-$name", name, JsonObject(arguments.associate { (key, value) -> key to JsonPrimitive(value) }))

    private fun report(reason: String = "NOT_A_BUILDING") =
        call(InspectionToolbox.REPORT_PHOTO_OUT_OF_SCOPE, "reason" to reason)

    private val quality =
        call(InspectionToolbox.SET_EVIDENCE_QUALITY, "evidence_id" to "photo-facade", "quality" to "SUFFICIENT")

    private val crack =
        call(
            InspectionToolbox.REGISTER_OBSERVATION,
            "indicator" to "DIAGONAL_CRACK",
            "element" to "FACADE",
            "description" to "A diagonal crack runs across the concrete surface.",
            "confidence" to "MEDIUM",
        )

    private fun assistant(agent: VisionAgent) =
        InspectionAssistant(agent, toolbox, loadPhoto = { AgentPhoto(it.id, it.subject, "image/jpeg", byteArrayOf(1)) })

    private fun BuildingAssessment.photo(id: String) = evidence.first { it.id == id }

    private fun assertRejected(
        expected: ToolRejection,
        execution: ToolExecution,
        unchanged: BuildingAssessment,
    ) {
        assertEquals(expected, assertIs<ToolOutcome.Rejected>(execution.outcome).reason)
        assertEquals(unchanged, execution.assessment)
    }

    // region toolbox

    @Test
    fun everyReasonMarksThePhotoAndLeavesEverythingElseAlone() {
        for (reason in PhotoScopeIssue.entries) {
            val execution = toolbox.execute(report(reason.name), assessment, facadePhoto)

            assertIs<ToolOutcome.Accepted>(execution.outcome)
            val marked = facade.copy(quality = EvidenceQuality.INSUFFICIENT, scopeIssue = reason)
            assertEquals(assessment.copy(evidence = listOf(marked, wall)), execution.assessment)
        }
    }

    @Test
    fun theReasonIsAClosedListAndNoFreeTextIsAccepted() {
        assertRejected(
            ToolRejection.INVALID_VALUE,
            toolbox.execute(report("A_BRIDGE_THAT_IS_SAFE"), assessment, facadePhoto),
            assessment,
        )
        val withComment =
            call(InspectionToolbox.REPORT_PHOTO_OUT_OF_SCOPE, "reason" to "NOT_A_BUILDING", "comment" to "A bridge.")
        assertRejected(
            ToolRejection.UNKNOWN_ARGUMENT,
            toolbox.execute(withComment, assessment, facadePhoto),
            assessment,
        )
        assertRejected(
            ToolRejection.MISSING_ARGUMENT,
            toolbox.execute(call(InspectionToolbox.REPORT_PHOTO_OUT_OF_SCOPE), assessment, facadePhoto),
            assessment,
        )
    }

    @Test
    fun onlyThePhotoBeingAnalysedCanBeReported() {
        for (scope in listOf(TurnScope.Interview(hasOwnerAnswer = true), TurnScope.Interview(hasOwnerAnswer = false))) {
            assertRejected(
                ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
                toolbox.execute(report(), assessment, scope),
                assessment,
            )
        }
        assertRejected(
            ToolRejection.UNKNOWN_EVIDENCE,
            toolbox.execute(report(), assessment, TurnScope.PhotoAnalysis("photo-gone")),
            assessment,
        )
    }

    @Test
    fun aPhotoThatWasDescribedCannotBeReportedOutOfScope() {
        val described = toolbox.execute(crack, assessment, facadePhoto).assessment
        assertEquals(1, described.observations.size)

        assertRejected(
            ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
            toolbox.execute(report(), described, facadePhoto),
            described,
        )
    }

    @Test
    fun nothingCanBeRecordedFromAPhotoReportedOutOfScope() {
        val closed = toolbox.execute(report(), assessment, facadePhoto).assessment

        assertRejected(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, toolbox.execute(crack, closed, facadePhoto), closed)
        assertRejected(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, toolbox.execute(quality, closed, facadePhoto), closed)
        assertRejected(
            ToolRejection.DUPLICATE,
            toolbox.execute(report("NO_STRUCTURE_VISIBLE"), closed, facadePhoto),
            closed,
        )

        // Nor later, by naming the photo as support for something the owner said.
        val citing =
            ToolCall(
                "call-citing",
                InspectionToolbox.REGISTER_OBSERVATION,
                JsonObject(
                    crack.arguments +
                        ("evidence_ids" to JsonArray(listOf(JsonPrimitive("photo-facade")))),
                ),
            )
        assertRejected(
            ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
            toolbox.execute(citing, closed, TurnScope.Interview(hasOwnerAnswer = true)),
            closed,
        )
    }

    @Test
    fun theStatusTellsTheModelWhichPhotosAreOutOfScope() {
        val closed = toolbox.execute(report("NOT_A_REAL_STRUCTURE"), assessment, facadePhoto).assessment

        val status = toolbox.execute(call(InspectionToolbox.GET_INSPECTION_STATUS), closed, facadePhoto).outcome
        val photos =
            assertIs<ToolOutcome.Accepted>(status)
                .result
                .getValue("evidence")
                .jsonArray
                .map { it.jsonObject }

        assertEquals("NOT_A_REAL_STRUCTURE", photos[0].getValue("out_of_scope").jsonPrimitive.content)
        assertFalse("out_of_scope" in photos[1])
    }

    // endregion

    // region turn loop

    @Test
    fun aScriptedOutOfScopePhotoIsNotDescribedAndTheOwnerGetsTheFixedMessage() =
        runTest {
            val agent = ScriptedVisionAgent.reportingOutOfScope(PhotoScopeIssue.NOT_A_BUILDING)

            val turn = assistant(agent).analysePhoto(assessment, "photo-facade")

            assertEquals(PhotoScopeIssue.NOT_A_BUILDING, turn.photoOutOfScope)
            assertEquals(InspectionAssistant.OUT_OF_SCOPE_MESSAGE, turn.message)
            assertFalse(turn.messageWithheld)
            assertEquals(TurnEnd.Completed, turn.end)
            assertTrue(turn.isSynthetic)
            assertTrue(turn.assessment.observations.isEmpty())
            assertEquals(PhotoScopeIssue.NOT_A_BUILDING, turn.assessment.photo("photo-facade").scopeIssue)
            assertEquals(EvidenceQuality.INSUFFICIENT, turn.assessment.photo("photo-facade").quality)
            assertEquals(wall, turn.assessment.photo("photo-wall"))
        }

    @Test
    fun anOutOfScopeReportTogetherWithObservationsInTheSameTurnIsRejectedEitherWay() =
        runTest {
            val reportFirst =
                ScriptedVisionAgent.replaying(
                    AgentReply.Proposal(toolCalls = listOf(report(), quality, crack)),
                    AgentReply.Proposal(message = "This is a road bridge with a cracked pier."),
                )

            val closed = assistant(reportFirst).analysePhoto(assessment, "photo-facade")

            assertEquals(
                listOf(null, ToolRejection.NOT_ALLOWED_IN_THIS_TURN, ToolRejection.NOT_ALLOWED_IN_THIS_TURN),
                closed.outcomes.map { (it as? ToolOutcome.Rejected)?.reason },
            )
            assertTrue(closed.assessment.observations.isEmpty())
            assertEquals(PhotoScopeIssue.NOT_A_BUILDING, closed.photoOutOfScope)
            // Whatever the model wrote about the photo, the owner reads the fixed message.
            assertEquals(InspectionAssistant.OUT_OF_SCOPE_MESSAGE, closed.message)

            val observationFirst =
                ScriptedVisionAgent.replaying(AgentReply.Proposal(toolCalls = listOf(quality, crack, report())))

            val described = assistant(observationFirst).analysePhoto(assessment, "photo-facade")

            assertEquals(
                listOf(null, null, ToolRejection.NOT_ALLOWED_IN_THIS_TURN),
                described.outcomes.map { (it as? ToolOutcome.Rejected)?.reason },
            )
            assertNull(described.photoOutOfScope)
            assertNull(described.assessment.photo("photo-facade").scopeIssue)
            assertEquals(EvidenceQuality.SUFFICIENT, described.assessment.photo("photo-facade").quality)
            assertEquals(1, described.assessment.observations.size)
        }

    @Test
    fun anOrdinaryPhotoTurnReportsNoScopeIssue() =
        runTest {
            val agent = ScriptedVisionAgent.replaying(AgentReply.Proposal(toolCalls = listOf(quality)))

            val turn = assistant(agent).analysePhoto(assessment, "photo-facade")

            assertNull(turn.photoOutOfScope)
            assertNull(turn.message)
        }

    @Test
    fun analysingAgainStartsAfreshButAFailedAttemptKeepsTheEarlierMark() =
        runTest {
            val marked =
                facade.copy(
                    quality = EvidenceQuality.INSUFFICIENT,
                    scopeIssue = PhotoScopeIssue.NOT_A_BUILDING,
                )
            val closed = assessment.copy(evidence = listOf(marked, wall))

            val failing = ScriptedVisionAgent.replaying(AgentReply.Failure(AgentFailure.NETWORK))
            val failed = assistant(failing).analysePhoto(closed, "photo-facade")

            assertEquals(closed, failed.assessment)
            assertNull(failed.photoOutOfScope)

            val secondLook = ScriptedVisionAgent.replaying(AgentReply.Proposal(toolCalls = listOf(quality, crack)))
            val reviewed = assistant(secondLook).analysePhoto(closed, "photo-facade")

            assertNull(reviewed.photoOutOfScope)
            assertEquals(facade.copy(quality = EvidenceQuality.SUFFICIENT), reviewed.assessment.photo("photo-facade"))
            assertEquals(1, reviewed.assessment.observations.size)
        }

    // endregion

    // region plan, rules and storage

    @Test
    fun thePlanDoesNotCountAnOutOfScopePhotoAsCoverage() =
        runTest {
            val covered = inspectionPlanFor(assessment).requests.map { it.subject }
            assertFalse(ElementType.FACADE in covered)

            val agent = ScriptedVisionAgent.reportingOutOfScope(PhotoScopeIssue.NOT_A_BUILDING)
            val turn = assistant(agent).analysePhoto(assessment, "photo-facade")

            val request = inspectionPlanFor(turn.assessment).requests.single { it.subject == ElementType.FACADE }
            // Asked for again as not photographed: it is a picture of something else, not a poor picture to retake.
            assertEquals(PhotoRequestReason.NOT_PHOTOGRAPHED, request.reason)
        }

    @Test
    fun aModelTalkedIntoCallingAHomeOutOfScopeCannotMakeTheResultLookBetter() =
        runTest {
            // The worst a fooled model can do with this tool is close a photo of a damaged home. That
            // hides nothing already recorded and never produces a favourable result.
            val exposedBars =
                StructuralObservation(
                    id = "obs-wall",
                    indicator = StructuralIndicator.EXPOSED_REINFORCEMENT,
                    element = ElementType.WALL,
                    description = "Reinforcing bars appear exposed.",
                    source = InformationSource.AI_VISUAL_ANALYSIS,
                    confidence = EvidenceConfidence.LOW,
                    evidenceIds = listOf("photo-wall"),
                )
            val damaged = assessment.copy(observations = listOf(exposedBars))
            val engine = StructuralRuleEngine()
            val agent = ScriptedVisionAgent.reportingOutOfScope(PhotoScopeIssue.NO_STRUCTURE_VISIBLE)

            val turn = assistant(agent).analysePhoto(damaged, "photo-facade")

            assertEquals(listOf(exposedBars), turn.assessment.observations)
            val result = engine.evaluate(turn.assessment)
            assertTrue(result.overallPriority < InspectionPriority.NO_CONCERNING_INDICATORS)
            assertTrue(result.overallPriority <= engine.evaluate(damaged).overallPriority)
        }

    @Test
    fun theMarkSurvivesStorageAndFilesWrittenBeforeItExistedStillLoad() {
        val marked =
            facade.copy(
                quality = EvidenceQuality.INSUFFICIENT,
                scopeIssue = PhotoScopeIssue.NOT_A_RESIDENTIAL_BUILDING,
            )
        val closed = assessment.copy(evidence = listOf(marked, wall))

        assertEquals(closed, AssessmentCodec.decodeOrNull(AssessmentCodec.encode(closed)))

        val current = AssessmentCodec.encode(assessment)
        val older = current.replace(Regex(""",\s*"scopeIssue": null"""), "")
        assertTrue("scopeIssue" in current)
        assertFalse("scopeIssue" in older)
        assertEquals(assessment, AssessmentCodec.decodeOrNull(older))
    }

    // endregion
}
