package io.github.jerrycode777.structlens.core.domain

import io.github.jerrycode777.structlens.core.agent.InspectionToolbox
import io.github.jerrycode777.structlens.core.agent.ToolCall
import io.github.jerrycode777.structlens.core.agent.ToolOutcome
import io.github.jerrycode777.structlens.core.agent.TurnScope
import io.github.jerrycode777.structlens.core.assessment.PLAN_ANSWER_DISAGREES_ID
import io.github.jerrycode777.structlens.core.assessment.detectContradictions
import io.github.jerrycode777.structlens.core.assessment.planDeclarationsFor
import io.github.jerrycode777.structlens.core.assessment.structuralSystemQuestion
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import io.github.jerrycode777.structlens.core.storage.applyProfileForm
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What holds the building up, the beams of a plan and the sizes the owner declares for its members. */
class StructuralMembersTest {
    private fun p(
        x: Double,
        y: Double,
    ) = PlanPoint(x, y)

    private val outline = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 0.5), p(0.0, 0.5))
    private val drawing =
        PlanDrawing(listOf(PlanStroke(listOf(p(0.0, 0.0), p(40.0, 0.0), p(40.0, 20.0), p(0.0, 20.0)))))
    private val plan =
        PlanProposal(
            outline = outline,
            walls = listOf(ProposedWall(p(0.0, 0.0), p(1.0, 0.0), WallKind.EXTERIOR)),
            columns = listOf(p(0.0, 0.5), p(1.0, 0.5)),
            beams = listOf(ProposedBeam(p(0.0, 0.5), p(1.0, 0.5))),
        )

    private val system =
        PlanQuestion(
            id = "system",
            text = structuralSystemQuestion(Language.ENGLISH),
            kind = PlanQuestionKind.CHOICE,
            choices = PlanQuestionSubject.STRUCTURAL_SYSTEM_CHOICES,
            answers = PlanQuestionSubject.STRUCTURAL_SYSTEM,
        )
    private val doubleLines =
        PlanQuestion(
            id = "double",
            text = "You drew pairs of lines side by side. What are they?",
            kind = PlanQuestionKind.CHOICE,
            choices = PlanQuestionSubject.DOUBLE_LINE_CHOICES,
            answers = PlanQuestionSubject.DOUBLE_LINES,
        )

    private fun interview(vararg replies: Pair<PlanQuestion, String?>): PlanInterview =
        replies.fold(PlanInterview()) { asked, (question, reply) ->
            assertNotNull(asked.asking(question)?.answering(question.id, reply), question.id)
        }

    private fun confirmed(
        profile: BuildingProfile,
        interview: PlanInterview?,
        proposal: PlanProposal = plan,
    ) = BuildingAssessment(
        id = "a",
        title = "Home",
        profile = profile,
        planDrawing = drawing,
        confirmedPlan = assertNotNull(confirmedPlanOf(drawing, proposal, PlanProposer.AI_INFERENCE, interview)),
    )

    private fun recorded(
        field: String,
        value: String,
        on: BuildingAssessment = BuildingAssessment(id = "a", title = "Home"),
    ) = InspectionToolbox(newId = { "obs-1" }).execute(
        ToolCall(
            "call-1",
            InspectionToolbox.UPDATE_PROFILE_ANSWER,
            JsonObject(mapOf("field" to JsonPrimitive(field), "value" to JsonPrimitive(value))),
        ),
        on,
        TurnScope.Interview(hasOwnerAnswer = true),
    )

    // The structural system

    @Test
    fun whatHoldsTheBuildingUpIsUnknownUntilTheOwnerSaysAndIsNeverWorkedOutFromTheMaterial() {
        assertEquals(StructuralSystem.UNKNOWN, BuildingProfile().structuralSystem)
        for (material in ConstructionMaterial.entries) {
            assertEquals(StructuralSystem.UNKNOWN, BuildingProfile(primaryMaterial = material).structuralSystem)
        }
        // And the other way round: saying the walls carry does not name a material.
        assertEquals(
            ConstructionMaterial.UNKNOWN,
            BuildingProfile().withPlanAnswers(interview(system to "BEARING_WALLS")).profile.primaryMaterial,
        )
    }

    @Test
    fun theQuestionAboutTheSystemTakesOnlyItsCanonicalChoices() {
        assertEquals(
            listOf("COLUMNS_AND_BEAMS", "BEARING_WALLS", "BOTH"),
            PlanQuestionSubject.STRUCTURAL_SYSTEM_CHOICES,
        )
        assertTrue(system.isAskable)
        assertFalse(
            system.copy(choices = listOf("Frames", "Walls")).isAskable,
            "words of a model are not the stored choices",
        )
        assertFalse(system.copy(kind = PlanQuestionKind.FREE_TEXT, choices = emptyList()).isAskable)
        assertNull(system.answerOf("frames"))

        for (choice in PlanQuestionSubject.STRUCTURAL_SYSTEM_CHOICES) {
            val result = BuildingProfile().withPlanAnswers(interview(system to choice))
            assertEquals(StructuralSystem.valueOf(choice), result.profile.structuralSystem)
            assertEquals(setOf(PlanQuestionSubject.STRUCTURAL_SYSTEM), result.applied)
        }
        val unknown = BuildingProfile().withPlanAnswers(interview(system to null))
        assertEquals(StructuralSystem.UNKNOWN, unknown.profile.structuralSystem)
        assertTrue(unknown.applied.isEmpty())
    }

    @Test
    fun anAnswerAboutTheSystemNeverReplacesAnEarlierOneAndTheDifferenceIsAsked() {
        val declared = BuildingProfile(structuralSystem = StructuralSystem.BEARING_WALLS)
        val asked = interview(system to "COLUMNS_AND_BEAMS")
        val result = declared.withPlanAnswers(asked)
        assertEquals(declared, result.profile)
        val conflict = result.conflicts.single()
        assertEquals("BEARING_WALLS" to "COLUMNS_AND_BEAMS", conflict.declared to conflict.answered)

        for (language in Language.entries) {
            val found = detectContradictions(confirmed(declared, asked), language)
            val contradiction = found.single { it.id == "$PLAN_ANSWER_DISAGREES_ID:structural-system" }
            assertEquals(setOf(ProfileField.STRUCTURAL_SYSTEM), contradiction.profileFields)
            assertEquals(structuralSystemQuestion(language), contradiction.suggestedQuestion)
            assertFalse("COLUMNS_AND_BEAMS" in contradiction.description, "stored names are not shown")
        }
        assertTrue(detectContradictions(confirmed(declared, interview(system to "BEARING_WALLS"))).isEmpty())
    }

    @Test
    fun theSystemIsStoredAndRecordedThroughTheProfileTool() {
        val said =
            BuildingAssessment(
                id = "a",
                title = "Home",
                profile = BuildingProfile(structuralSystem = StructuralSystem.BOTH),
            )
        val text = AssessmentCodec.encode(said)
        assertEquals(said, AssessmentCodec.decodeOrNull(text))
        val old = text.replace(Regex(""",\s*"structuralSystem"\s*:\s*"BOTH""""), "")
        assertTrue(old != text)
        assertEquals(
            StructuralSystem.UNKNOWN,
            assertNotNull(AssessmentCodec.decodeOrNull(old)).profile.structuralSystem,
        )

        val execution = recorded("STRUCTURAL_SYSTEM", "COLUMNS_AND_BEAMS")
        assertIs<ToolOutcome.Accepted>(execution.outcome)
        assertEquals(StructuralSystem.COLUMNS_AND_BEAMS, execution.assessment.profile.structuralSystem)
        assertIs<ToolOutcome.Rejected>(recorded("STRUCTURAL_SYSTEM", "FRAMES").outcome)
    }

    // Double lines

    @Test
    fun whatTheDoubleLinesAreIsReadFromTheInterviewAndIsNoFactOfTheProfile() {
        assertNull(PlanQuestionSubject.DOUBLE_LINES.field)
        assertEquals(listOf("WALL", "BEAM", "WALL_WITH_BEAM"), PlanQuestionSubject.DOUBLE_LINE_CHOICES)
        assertTrue(doubleLines.isAskable)
        assertFalse(doubleLines.copy(choices = listOf("Walls", "Beams")).isAskable)

        assertNull(PlanInterview().doubleLines)
        assertNull(assertNotNull(PlanInterview().asking(doubleLines)).doubleLines, "a question still waiting")
        assertNull(interview(doubleLines to null).doubleLines, "not knowing stays unknown")
        for (meaning in DoubleLineMeaning.entries) {
            val asked = interview(doubleLines to meaning.name)
            assertEquals(meaning, asked.doubleLines)
            val result = BuildingProfile().withPlanAnswers(asked)
            assertEquals(BuildingProfile(), result.profile)
            assertTrue(result.applied.isEmpty() && result.conflicts.isEmpty())
        }
    }

    // Beams

    @Test
    fun aBeamIsAStretchInsideTheOutlineAndNothingElse() {
        assertIs<PlanValidation.Valid>(plan.validated())
        // Along a wall is a wall with a beam on top; ends need not meet a column.
        val overAWall =
            plan.copy(
                beams = listOf(ProposedBeam(p(0.0, 0.0), p(1.0, 0.0)), ProposedBeam(p(0.2, 0.1), p(0.2, 0.4))),
            )
        assertIs<PlanValidation.Valid>(overAWall.validated())

        fun failures(beams: List<ProposedBeam>) =
            assertIs<PlanValidation.Invalid>(plan.copy(beams = beams).validated()).failures
        assertEquals(
            listOf(PlanFailure(PlanFailureKind.BEAM_WITHOUT_LENGTH, 1)),
            failures(plan.beams + ProposedBeam(p(0.5, 0.2), p(0.5, 0.2))),
        )
        assertEquals(
            listOf(PlanFailure(PlanFailureKind.BEAM_OUTSIDE_OUTLINE, 0)),
            failures(listOf(ProposedBeam(p(0.5, 0.2), p(0.5, 0.9)))),
        )
        assertEquals(
            listOf(PlanFailure(PlanFailureKind.POINT_OUT_OF_RANGE)),
            failures(listOf(ProposedBeam(p(0.5, 0.2), p(0.5, 4.0)))),
        )
        assertEquals(
            listOf(PlanFailure(PlanFailureKind.TOO_MANY_ITEMS)),
            failures(List(PlanProposal.MAX_BEAMS + 1) { plan.beams.single() }),
        )
        assertEquals(
            listOf(PlanFailure(PlanFailureKind.UNREADABLE_WITH_CONTENT)),
            assertIs<PlanValidation.Invalid>(PlanProposal(unreadable = true, beams = plan.beams).validated()).failures,
        )
    }

    @Test
    fun beamsAreStoredAndAPlanFromBeforeThemLoadsWithNoneAndTheSameDrawing() {
        val assessment = confirmed(BuildingProfile(), null)
        val text = AssessmentCodec.encode(assessment)
        assertEquals(assessment, AssessmentCodec.decodeOrNull(text))
        val old = text.replace(Regex(""",\s*"beams"\s*:\s*\[[^\]]*]"""), "")
        assertTrue(old != text)
        val loaded = assertNotNull(AssessmentCodec.decodeOrNull(old))
        assertTrue(assertNotNull(loaded.confirmedPlan).proposal.beams.isEmpty())
        assertTrue(assertNotNull(loaded.confirmedPlan).isUsable)
        // Beams are part of the plan, not of the ink: the drawing is the same one, so the plan is not stale.
        assertFalse(isConfirmedPlanStale(loaded))
        assertEquals(assessment.planDrawing?.fingerprint(), loaded.planDrawing?.fingerprint())
    }

    @Test
    fun thePlanSaysWhichKindsOfMemberItHas() {
        assertEquals(setOf(MemberKind.COLUMN, MemberKind.BEAM, MemberKind.WALL), plan.memberKinds)
        assertEquals(setOf(MemberKind.WALL), plan.copy(columns = emptyList(), beams = emptyList()).memberKinds)
        assertTrue(PlanProposal(outline = outline).memberKinds.isEmpty())
    }

    // Sizes

    @Test
    fun aSizeIsWholeCentimetresInOneStoredFormWhateverWayItWasTyped() {
        for (typed in listOf(
            "25x40",
            "25 x 40",
            "25X40",
            "25×40",
            "25 × 40 cm",
            "25cm x 40cm",
            "25 por 40",
            "25*40",
            " 25 by 40 ",
        )) {
            assertEquals("25x40", MemberSizes.canonical(MemberKind.COLUMN, typed), typed)
            assertEquals("25x40", MemberSizes.canonical(MemberKind.BEAM, typed), typed)
            assertNull(MemberSizes.canonical(MemberKind.WALL, typed), "a wall has one thickness: $typed")
        }
        for (typed in listOf("15", "15 cm", " 15cm ")) {
            assertEquals("15", MemberSizes.canonical(MemberKind.WALL, typed), typed)
            assertNull(MemberSizes.canonical(MemberKind.COLUMN, typed), "a section has two sides: $typed")
        }
        // Not sizes: metres, decimals, words, nothing, and numbers outside what only catches slips.
        for (typed in listOf(
            "",
            "x",
            "0.25x0.40",
            "25,5x40",
            "25x",
            "big",
            "25x40x60",
            "-25x40",
            "4x40",
            "25x201",
            "1000x40",
        )) {
            assertNull(MemberSizes.canonical(MemberKind.COLUMN, typed), typed)
        }
        for (typed in listOf(
            "",
            "0.15",
            "thick",
            "4",
            "151",
            "-15",
        )) {
            assertNull(MemberSizes.canonical(MemberKind.WALL, typed), typed)
        }
        assertEquals("5x200", MemberSizes.canonical(MemberKind.BEAM, "5x200"))
        assertEquals("5", MemberSizes.canonical(MemberKind.WALL, "5"))
        assertEquals("150", MemberSizes.canonical(MemberKind.WALL, "150"))
    }

    @Test
    fun nothingIsDeclaredByDefaultAndNotKnowingLeavesItSo() {
        assertTrue(BuildingProfile().memberSizes.isEmpty)
        var asked = PlanInterview()
        for (member in MemberKind.entries) {
            assertNull(asked.sizeOf(member))
            asked = assertNotNull(asked.answeringSize(member, null))
            assertTrue(assertNotNull(asked.sizeOf(member)).isUnknown)
        }
        val result = BuildingProfile().withPlanAnswers(asked)
        assertTrue(result.profile.memberSizes.isEmpty)
        assertTrue(result.appliedSizes.isEmpty() && result.sizeConflicts.isEmpty())
        // The app's questions about sizes are not among the model's.
        assertTrue(asked.exchanges.isEmpty() && asked.isComplete)
    }

    @Test
    fun anAnswerThatIsNotASizeIsRefusedAndTheLastReplyIsTheOneKept() {
        assertNull(PlanInterview().answeringSize(MemberKind.COLUMN, "thick"))
        assertNull(PlanInterview().answeringSize(MemberKind.WALL, "25x40"))
        val asked =
            assertNotNull(
                PlanInterview()
                    .answeringSize(MemberKind.COLUMN, "30 x 30")
                    ?.answeringSize(MemberKind.WALL, "15 cm")
                    ?.answeringSize(MemberKind.COLUMN, "25x25"),
            )
        assertEquals(
            listOf(MemberSizeAnswer(MemberKind.WALL, "15"), MemberSizeAnswer(MemberKind.COLUMN, "25x25")),
            asked.sizes,
        )
    }

    @Test
    fun sizesFillOnlyWhatTheDetailsDoNotHoldAndADifferentOneIsAskedAbout() {
        val asked =
            assertNotNull(
                PlanInterview()
                    .answeringSize(MemberKind.COLUMN, "25x25")
                    ?.answeringSize(MemberKind.BEAM, "25x40")
                    ?.answeringSize(MemberKind.WALL, "15"),
            )
        val filled = BuildingProfile().withPlanAnswers(asked)
        assertEquals(MemberSizes(SectionCm(25, 25), SectionCm(25, 40), 15), filled.profile.memberSizes)
        assertEquals(MemberKind.entries.toSet(), filled.appliedSizes)
        assertTrue(filled.sizeConflicts.isEmpty())
        // Said again the same way, nothing changes and nothing is raised.
        val again = filled.profile.withPlanAnswers(asked)
        assertEquals(filled.profile, again.profile)
        assertTrue(again.appliedSizes.isEmpty() && again.sizeConflicts.isEmpty())

        val declared = BuildingProfile(memberSizes = MemberSizes(column = SectionCm(30, 30), wallThicknessCm = 15))
        val result = declared.withPlanAnswers(asked)
        assertEquals(SectionCm(30, 30), result.profile.memberSizes.column, "the earlier size stays")
        assertEquals(SectionCm(25, 40), result.profile.memberSizes.beam)
        assertEquals(setOf(MemberKind.BEAM), result.appliedSizes)
        assertEquals(listOf(MemberSizeConflict(MemberKind.COLUMN, "30x30", "25x25")), result.sizeConflicts)
        assertEquals(result.sizeConflicts, declared.planSizeConflicts(asked))

        for (language in Language.entries) {
            val found = detectContradictions(confirmed(declared, asked), language)
            val contradiction = found.single { it.id.startsWith(PLAN_ANSWER_DISAGREES_ID) }
            assertEquals("$PLAN_ANSWER_DISAGREES_ID:column-size", contradiction.id)
            assertEquals(setOf(ProfileField.COLUMN_SECTION), contradiction.profileFields)
            assertTrue("30 × 30 cm" in contradiction.description && "25 × 25 cm" in contradiction.description)
        }
    }

    @Test
    fun sizesAreStoredAndWhatAFileHoldsOutOfRangeIsNotKept() {
        val asked =
            assertNotNull(
                PlanInterview().answeringSize(MemberKind.COLUMN, "25x25")?.answeringSize(MemberKind.WALL, null),
            )
        val assessment =
            confirmed(BuildingProfile(memberSizes = MemberSizes(SectionCm(25, 25), SectionCm(25, 40), 15)), asked)
        assertEquals(
            asked.sizes,
            assertNotNull(assessment.confirmedPlan?.interview).sizes,
            "sizes alone keep the interview",
        )
        val text = AssessmentCodec.encode(assessment)
        assertEquals(assessment, AssessmentCodec.decodeOrNull(text))
        val old = text.replace(Regex(""",\s*"memberSizes"\s*:\s*\{[^}]*\{[^}]*}[^}]*\{[^}]*}[^}]*}"""), "")
        assertTrue(old != text)
        assertTrue(assertNotNull(AssessmentCodec.decodeOrNull(old)).profile.memberSizes.isEmpty)

        assertEquals(MemberSizes(), MemberSizes(SectionCm(2, 25), SectionCm(25, 900), 400).normalized())
        val tampered =
            PlanInterview(
                sizes =
                    listOf(
                        MemberSizeAnswer(MemberKind.COLUMN, "huge"),
                        MemberSizeAnswer(MemberKind.WALL, "15"),
                        MemberSizeAnswer(MemberKind.WALL, "20"),
                        MemberSizeAnswer(MemberKind.BEAM, null),
                    ),
            )
        assertEquals(
            listOf(MemberSizeAnswer(MemberKind.WALL, "15"), MemberSizeAnswer(MemberKind.BEAM, null)),
            tampered.normalized().sizes,
        )
        assertTrue(
            BuildingProfile()
                .withPlanAnswers(tampered)
                .profile.memberSizes.column == null,
        )
    }

    @Test
    fun theProfileToolTakesASizeOnlyAsTheOwnersCentimetres() {
        val column = recorded("COLUMN_SECTION", "25 x 40")
        assertIs<ToolOutcome.Accepted>(column.outcome)
        assertEquals(SectionCm(25, 40), column.assessment.profile.memberSizes.column)
        val wall = recorded("WALL_THICKNESS", "15", column.assessment)
        assertEquals(MemberSizes(column = SectionCm(25, 40), wallThicknessCm = 15), wall.assessment.profile.memberSizes)
        val cleared = recorded("COLUMN_SECTION", "UNKNOWN", wall.assessment)
        assertEquals(MemberSizes(wallThicknessCm = 15), cleared.assessment.profile.memberSizes)
        for ((field, value) in listOf(
            "BEAM_SECTION" to "about 30",
            "BEAM_SECTION" to "0.25x0.40",
            "WALL_THICKNESS" to "900",
        )) {
            val refused = recorded(field, value)
            assertIs<ToolOutcome.Rejected>(refused.outcome, "$field $value")
            assertTrue(refused.assessment.profile.memberSizes.isEmpty)
        }
    }

    @Test
    fun theFormCarriesEachSizeOnItsOwn() {
        val opened = BuildingAssessment(id = "a", title = "Home")
        val form = opened.copy(profile = opened.profile.copy(memberSizes = MemberSizes(column = SectionCm(25, 25))))
        // Meanwhile the owner answered the beam and the system on the way to the plan.
        val latest =
            opened.copy(
                profile =
                    opened.profile.copy(
                        memberSizes = MemberSizes(beam = SectionCm(25, 40)),
                        structuralSystem = StructuralSystem.BOTH,
                    ),
            )
        val merged = applyProfileForm(opened, form, latest).profile
        assertEquals(MemberSizes(column = SectionCm(25, 25), beam = SectionCm(25, 40)), merged.memberSizes)
        assertEquals(StructuralSystem.BOTH, merged.structuralSystem)
    }

    // The report

    @Test
    fun aReportPrintsTheSizesAsDeclaredTheSystemInWordsAndHowManyBeams() {
        val asked =
            assertNotNull(
                interview(system to "BOTH", doubleLines to "WALL_WITH_BEAM")
                    .answeringSize(MemberKind.COLUMN, "25x25")
                    ?.answeringSize(MemberKind.BEAM, "25x40")
                    ?.answeringSize(MemberKind.WALL, null),
            )
        val english = assertNotNull(planDeclarationsFor(confirmed(BuildingProfile(), asked), Language.ENGLISH))
        assertEquals(
            listOf(
                "Both columns with beams and the walls",
                "Walls with a beam on top",
            ),
            english.exchanges.map {
                it.answer
            },
        )
        assertEquals(
            listOf("Columns" to "25 × 25 cm", "Beams" to "25 × 40 cm", "Walls" to "I don't know"),
            english.sizes.map { it.member to it.size },
        )
        assertEquals(listOf(false, false, true), english.sizes.map { it.isUnknown })
        assertEquals("The plan shows 1 beam.", english.beams)
        assertTrue("no size was compared with a requirement" in english.note)

        val spanish = assertNotNull(planDeclarationsFor(confirmed(BuildingProfile(), asked), Language.SPANISH))
        assertEquals(listOf("Columnas", "Vigas", "Muros"), spanish.sizes.map { it.member })
        assertEquals("No lo sé", spanish.sizes.last().size)
        assertEquals("La planta muestra 1 viga.", spanish.beams)
        assertTrue("ningún tamaño se comparó con un requisito" in spanish.note)

        // A plan with beams and nothing asked still says so; one with neither has no block.
        assertEquals("The plan shows 1 beam.", planDeclarationsFor(confirmed(BuildingProfile(), null))?.beams)
        assertNull(planDeclarationsFor(confirmed(BuildingProfile(), null, plan.copy(beams = emptyList()))))
    }
}
