package io.github.jerrycode777.structlens.core.domain

import io.github.jerrycode777.structlens.core.assessment.PLAN_ANSWER_DISAGREES_ID
import io.github.jerrycode777.structlens.core.assessment.detectContradictions
import io.github.jerrycode777.structlens.core.assessment.planDeclarationsFor
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Stairs in a plan, and the few answers about the drawing that are also answers about the building. */
class PlanAnswersTest {
    private fun p(
        x: Double,
        y: Double,
    ) = PlanPoint(x, y)

    private val outline = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 0.5), p(0.0, 0.5))
    private val drawing =
        PlanDrawing(listOf(PlanStroke(listOf(p(0.0, 0.0), p(40.0, 0.0), p(40.0, 20.0), p(0.0, 20.0)))))

    private val storeys =
        PlanQuestion(
            "storeys",
            "How many storeys does the home have?",
            PlanQuestionKind.COUNT,
            answers = PlanQuestionSubject.STOREYS,
        )
    private val roof =
        PlanQuestion(
            id = "roof",
            text = "Is the roof flat or sloped?",
            kind = PlanQuestionKind.CHOICE,
            choices = PlanQuestionSubject.ROOF_SHAPE_CHOICES,
            answers = PlanQuestionSubject.ROOF_SHAPE,
        )
    private val columns = PlanQuestion("columns", "How many columns are there?", PlanQuestionKind.COUNT)

    private fun interview(vararg replies: Pair<PlanQuestion, String?>): PlanInterview =
        replies.fold(PlanInterview()) { asked, (question, reply) ->
            assertNotNull(asked.asking(question)?.answering(question.id, reply), question.id)
        }

    // Stairs

    @Test
    fun stairsAreAPlaceInsideTheOutlineAndNothingElse() {
        val plan = PlanProposal(outline = outline, stairs = listOf(p(0.8, 0.25), p(1.0, 0.5)))
        assertEquals(PlanValidation.Valid(plan), plan.validated())

        val outside = plan.copy(stairs = listOf(p(0.8, 0.25), p(0.5, 0.9)))
        assertEquals(
            PlanValidation.Invalid(listOf(PlanFailure(PlanFailureKind.STAIRS_OUTSIDE_OUTLINE, 1))),
            outside.validated(),
        )
        val beyond = plan.copy(stairs = listOf(p(1.4, 0.2)))
        assertEquals(
            PlanValidation.Invalid(listOf(PlanFailure(PlanFailureKind.POINT_OUT_OF_RANGE))),
            beyond.validated(),
        )
        val crowded = plan.copy(stairs = List(PlanProposal.MAX_STAIRS + 1) { p(0.5, 0.25) })
        assertEquals(PlanValidation.Invalid(listOf(PlanFailure(PlanFailureKind.TOO_MANY_ITEMS))), crowded.validated())
        // A drawing said to be unreadable proposes no stairs either.
        val unreadable = PlanProposal(unreadable = true, stairs = listOf(p(0.5, 0.25)))
        assertEquals(
            PlanValidation.Invalid(listOf(PlanFailure(PlanFailureKind.UNREADABLE_WITH_CONTENT))),
            unreadable.validated(),
        )
    }

    @Test
    fun stairsAreStoredAndAPlanFromBeforeThemLoadsWithNone() {
        val plan =
            assertNotNull(
                confirmedPlanOf(
                    drawing,
                    PlanProposal(outline = outline, stairs = listOf(p(0.8, 0.25))),
                    PlanProposer.AI_INFERENCE,
                ),
            )
        val assessment = BuildingAssessment(id = "a", title = "Stairs", planDrawing = drawing, confirmedPlan = plan)
        val text = AssessmentCodec.encode(assessment)
        assertEquals(assessment, AssessmentCodec.decodeOrNull(text))

        val old = Regex(""""stairs"\s*:\s*\[[^\]]*\],?""").replace(text, "")
        assertFalse("stairs" in old)
        val loaded = assertNotNull(AssessmentCodec.decodeOrNull(old)?.confirmedPlan)
        assertEquals(emptyList(), loaded.proposal.stairs)
        assertTrue(loaded.isUsable)
    }

    // Answers that settle a fact of the building

    @Test
    fun aQuestionThatSettlesAFactMustBeOfThatFactsKind() {
        assertTrue(storeys.isAskable)
        assertTrue(roof.isAskable)
        assertFalse(storeys.copy(kind = PlanQuestionKind.FREE_TEXT).isAskable)
        assertFalse(roof.copy(kind = PlanQuestionKind.YES_NO, choices = emptyList()).isAskable)
        // The choices about the roof are the app's, never words of a model.
        assertFalse(roof.copy(choices = listOf("Flat", "Tiles")).isAskable)
        assertFalse(roof.copy(choices = listOf("SLOPED", "FLAT", "UNKNOWN")).isAskable)

        assertEquals(PlanAnswer("storeys", "3"), storeys.answerOf("3"))
        // A count no building has here is not an answer about storeys, though it is a count.
        assertNull(storeys.answerOf("0"))
        assertNull(storeys.answerOf("40"))
        assertEquals(PlanAnswer("columns", "40"), columns.answerOf("40"))
        assertEquals(PlanAnswer("roof", "SLOPED"), roof.answerOf("SLOPED"))
        assertNull(roof.answerOf("sloped"))
    }

    @Test
    fun answersFillOnlyWhatTheProfileDoesNotKnow() {
        val answered = interview(storeys to "2", roof to "SLOPED", columns to "6")

        val result = BuildingProfile().withPlanAnswers(answered)

        assertEquals(2, result.profile.storeys)
        assertEquals(RoofShape.SLOPED, result.profile.roofShape)
        assertEquals(setOf(PlanQuestionSubject.STOREYS, PlanQuestionSubject.ROOF_SHAPE), result.applied)
        assertEquals(emptyList(), result.conflicts)
        // Nothing else of the profile moved: a count of columns is only a record.
        assertEquals(BuildingProfile(storeys = 2, roofShape = RoofShape.SLOPED), result.profile)

        // Repeating what the profile says changes nothing and is no conflict.
        val again = result.profile.withPlanAnswers(answered)
        assertEquals(result.profile, again.profile)
        assertEquals(emptySet(), again.applied)
        assertEquals(emptyList(), again.conflicts)
    }

    @Test
    fun notKnowingAndNotAnsweringChangeNothing() {
        val unknown = interview(storeys to null, roof to null)
        val waiting = assertNotNull(PlanInterview().asking(storeys)?.asking(roof))
        val profile = BuildingProfile(primaryMaterial = ConstructionMaterial.ADOBE)

        for (asked in listOf(unknown, waiting, PlanInterview(), null)) {
            val result = profile.withPlanAnswers(asked)
            assertEquals(profile, result.profile)
            assertEquals(emptySet(), result.applied)
            assertEquals(emptyList(), result.conflicts)
        }
    }

    @Test
    fun anAnswerNeverReplacesWhatTheOwnerAlreadyDeclaredAndTheDifferenceIsSurfaced() {
        val declared = BuildingProfile(storeys = 1, roofShape = RoofShape.FLAT)
        val answered = interview(storeys to "2", roof to "SLOPED")

        val result = declared.withPlanAnswers(answered)

        assertEquals(declared, result.profile, "what was declared first stays")
        assertEquals(emptySet(), result.applied)
        assertEquals(
            listOf(
                PlanAnswerConflict(PlanQuestionSubject.STOREYS, "storeys", declared = "1", answered = "2"),
                PlanAnswerConflict(PlanQuestionSubject.ROOF_SHAPE, "roof", declared = "FLAT", answered = "SLOPED"),
            ),
            result.conflicts,
        )
        assertEquals(result.conflicts, declared.planAnswerConflicts(answered))

        // Stored with the confirmed plan, the difference is found again and asked about, in both languages.
        val plan =
            assertNotNull(
                confirmedPlanOf(drawing, PlanProposal(outline = outline), PlanProposer.AI_INFERENCE, answered),
            )
        val assessment =
            BuildingAssessment(
                id = "a",
                title = "Home",
                profile = declared,
                planDrawing = drawing,
                confirmedPlan = plan,
            )
        for (language in Language.entries) {
            val found = detectContradictions(assessment, language).filter { it.id.startsWith(PLAN_ANSWER_DISAGREES_ID) }
            assertEquals(
                listOf("$PLAN_ANSWER_DISAGREES_ID:storeys", "$PLAN_ANSWER_DISAGREES_ID:roof-shape"),
                found.map { it.id },
            )
            assertEquals(
                listOf(setOf(ProfileField.STOREYS), setOf(ProfileField.ROOF_SHAPE)),
                found.map { it.profileFields },
            )
            assertTrue("1" in found[0].description && "2" in found[0].description)
            assertFalse("FLAT" in found[1].description || "SLOPED" in found[1].description, "words, not stored names")
        }
        assertTrue("flat" in detectContradictions(assessment)[detectContradictions(assessment).lastIndex].description)
        // Once the profile agrees with the answer, nothing is found.
        val settled = assessment.copy(profile = BuildingProfile(storeys = 2, roofShape = RoofShape.SLOPED))
        assertTrue(detectContradictions(settled).none { it.id.startsWith(PLAN_ANSWER_DISAGREES_ID) })
    }

    @Test
    fun aReportPrintsTheRoofChoiceAsWords() {
        val answered = interview(roof to "SLOPED")
        val plan =
            assertNotNull(
                confirmedPlanOf(drawing, PlanProposal(outline = outline), PlanProposer.AI_INFERENCE, answered),
            )
        val assessment = BuildingAssessment(id = "a", title = "Home", planDrawing = drawing, confirmedPlan = plan)

        assertEquals("Sloped", planDeclarationsFor(assessment)?.exchanges?.single()?.answer)
        assertEquals("Inclinado", planDeclarationsFor(assessment, Language.SPANISH)?.exchanges?.single()?.answer)
    }

    @Test
    fun aQuestionFromElsewhereThatBreaksTheRulesSettlesNothing() {
        // A file edited by hand: a free-text question claiming to settle the storeys.
        val forged =
            PlanInterview(
                listOf(
                    PlanExchange(
                        storeys.copy(kind = PlanQuestionKind.FREE_TEXT),
                        PlanAnswer("storeys", "7"),
                    ),
                ),
            )
        assertEquals(BuildingProfile(), BuildingProfile().withPlanAnswers(forged).profile)
        assertEquals(emptyList(), forged.normalized().exchanges)
    }
}
