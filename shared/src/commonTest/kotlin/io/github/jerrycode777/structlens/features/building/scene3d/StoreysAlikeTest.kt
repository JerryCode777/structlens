package io.github.jerrycode777.structlens.features.building.scene3d

import io.github.jerrycode777.structlens.core.agent.InspectionToolbox
import io.github.jerrycode777.structlens.core.agent.ToolCall
import io.github.jerrycode777.structlens.core.agent.ToolOutcome
import io.github.jerrycode777.structlens.core.agent.TurnScope
import io.github.jerrycode777.structlens.core.assessment.PLAN_ANSWER_DISAGREES_ID
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.assessment.buildAssessmentReport
import io.github.jerrycode777.structlens.core.assessment.detectContradictions
import io.github.jerrycode777.structlens.core.assessment.inspectionPlanFor
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanQuestionSubject
import io.github.jerrycode777.structlens.core.domain.withPlanAnswers
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** "The other storeys have the same walls": the owner's word, which lets the model repeat the drawn storey. */
class StoreysAlikeTest {
    private val engine = StructuralRuleEngine()

    private fun demo(id: String) = DemoAssessments.all.first { it.id == id }

    private fun BuildingAssessment.saying(answer: Answer) = copy(profile = profile.copy(storeysAlike = answer))

    private fun surfaces(
        assessment: BuildingAssessment,
        storey: Int,
    ) = modelLayers(modelSpecOf(assessment))
        .single { it.kind == LayerKind.WALLS && it.storey == storey }
        .polys
        .map { it.surface }

    @Test
    fun onlyAYesRepeatsTheDrawnStoreyOnTheOthers() {
        val home = demo("demo-unverified-expansion")
        assertEquals(Answer.UNKNOWN, BuildingProfile().storeysAlike)

        for (answer in listOf(Answer.NO, Answer.UNKNOWN)) {
            val said = home.saying(answer)
            assertFalse(modelSpecOf(said).otherStoreysRepeat, "$answer")
            assertTrue(surfaces(said, 1).all { it == Surface.GHOST_WALL }, "$answer keeps the upper storey unknown")
        }

        val alike = home.saying(Answer.YES)
        assertTrue(modelSpecOf(alike).otherStoreysRepeat)
        val upper = surfaces(alike, 1)
        val ground = surfaces(alike, 0)
        assertTrue(upper.none { it == Surface.GHOST_WALL })
        assertTrue(
            upper.any { it == Surface.WALL } && upper.any { it == Surface.PARTITION } &&
                upper.any { it == Surface.GLASS },
        )
        // The inside doors repeat. What the street door is upstairs nobody said: it is an opening, not a door.
        assertTrue(upper.count { it == Surface.DOOR } < ground.count { it == Surface.DOOR })
        assertTrue(upper.any { it == Surface.UNKNOWN_OPENING })
        assertTrue(ground.none { it == Surface.UNKNOWN_OPENING })
        // The stairs are drawn where the plan shows them, on its own storey.
        assertTrue(upper.size < ground.size)
    }

    @Test
    fun withoutWallsInThePlanThereIsNothingToRepeat() {
        val home = demo("demo-unverified-expansion").saying(Answer.YES)
        val plan = assertNotNull(home.confirmedPlan)
        val outlineOnly =
            home.copy(
                confirmedPlan = plan.copy(proposal = plan.proposal.copy(walls = emptyList(), openings = emptyList())),
            )

        assertFalse(modelSpecOf(outlineOnly).otherStoreysRepeat)
        assertFalse(modelSpecOf(BuildingAssessment(id = "a", title = "Home").saying(Answer.YES)).otherStoreysRepeat)
    }

    @Test
    fun itIsStoredRecordedThroughTheProfileToolAndSettledByATypedQuestion() {
        val said = BuildingAssessment(id = "a", title = "Home").saying(Answer.YES)
        val text = AssessmentCodec.encode(said)
        assertEquals(said, AssessmentCodec.decodeOrNull(text))
        val old = text.replace(Regex(""",\s*"storeysAlike"\s*:\s*"YES""""), "")
        assertEquals(Answer.UNKNOWN, assertNotNull(AssessmentCodec.decodeOrNull(old)).profile.storeysAlike)

        val execution =
            InspectionToolbox(newId = { "obs-1" }).execute(
                ToolCall(
                    "call-1",
                    InspectionToolbox.UPDATE_PROFILE_ANSWER,
                    JsonObject(mapOf("field" to JsonPrimitive("STOREYS_ALIKE"), "value" to JsonPrimitive("NO"))),
                ),
                BuildingAssessment(id = "a", title = "Home"),
                TurnScope.Interview(hasOwnerAnswer = true),
            )
        assertIs<ToolOutcome.Accepted>(execution.outcome)
        assertEquals(Answer.NO, execution.assessment.profile.storeysAlike)

        val question =
            PlanQuestion(
                id = "alike",
                text = "Do the floors above have the same walls as this one?",
                kind = PlanQuestionKind.YES_NO,
                answers = PlanQuestionSubject.STOREYS_ALIKE,
            )
        assertTrue(question.isAskable)
        assertFalse(question.copy(kind = PlanQuestionKind.COUNT).isAskable)
        val yes = assertNotNull(PlanInterview().asking(question)?.answering("alike", "yes"))
        assertEquals(Answer.YES, BuildingProfile().withPlanAnswers(yes).profile.storeysAlike)
        val unknown = assertNotNull(PlanInterview().asking(question)?.answering("alike", null))
        assertEquals(Answer.UNKNOWN, BuildingProfile().withPlanAnswers(unknown).profile.storeysAlike)
        // An earlier "no" is not replaced by a later "yes": it is kept and the difference is raised.
        val declared = BuildingProfile(storeysAlike = Answer.NO)
        val result = declared.withPlanAnswers(yes)
        assertEquals(declared, result.profile)
        assertEquals(PlanQuestionSubject.STOREYS_ALIKE, result.conflicts.single().subject)
    }

    @Test
    fun theDemoCasesSayItWhereTheirStorySupportsIt() {
        val said = DemoAssessments.all.associate { it.id to it.profile.storeysAlike }
        assertEquals(Answer.YES, said["demo-unverified-expansion"])
        assertEquals(Answer.YES, said["demo-well-documented"])
        // Shops or a removed wall below: the floors are not alike.
        assertEquals(Answer.NO, said["demo-open-ground-floor"])
        assertEquals(Answer.NO, said["demo-multi-family"])
        assertEquals(Answer.NO, said["demo-removed-wall"])
        // Asked and not known, and never asked: both unknown.
        assertEquals(Answer.UNKNOWN, said["demo-grown-in-stages"])
        assertEquals(Answer.UNKNOWN, said["demo-slope-and-tank"])
        for (language in Language.entries) {
            for (case in DemoAssessments.all(language)) {
                assertTrue(
                    detectContradictions(case, language).none { it.id.startsWith(PLAN_ANSWER_DISAGREES_ID) },
                    case.id,
                )
            }
        }
    }

    @Test
    fun nothingTheEngineSaysDependsOnIt() {
        for (language in Language.entries) {
            for (case in DemoAssessments.all(language)) {
                val results =
                    Answer.entries.map { answer ->
                        // The plan interview is left out so that only the profile differs.
                        val said = case.saying(answer).copy(confirmedPlan = case.confirmedPlan?.copy(interview = null))
                        val result = engine.evaluate(said, language)
                        listOf(
                            result,
                            detectContradictions(said, language),
                            inspectionPlanFor(said, language),
                            buildAssessmentReport(said, result, language),
                        )
                    }
                assertEquals(1, results.toSet().size, case.id)
            }
        }
    }
}
