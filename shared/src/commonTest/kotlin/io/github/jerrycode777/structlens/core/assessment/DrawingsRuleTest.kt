package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.agent.VerdictLanguage
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.DrawingContent
import io.github.jerrycode777.structlens.core.domain.DrawingKind
import io.github.jerrycode777.structlens.core.domain.DrawingReading
import io.github.jerrycode777.structlens.core.domain.DrawingSheet
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.ProfileField
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** How the owner's answer about structural drawings and the attached sheets work together. */
class DrawingsRuleTest {
    private val engine = StructuralRuleEngine()

    private fun readAs(
        kind: DrawingKind,
        legible: Boolean = true,
        vararg shows: DrawingContent,
    ) = DrawingReading(kind, legible, shows.toSet())

    private val structuralByOwner = DrawingSheet("s1", "a/s1.jpg", DrawingKind.STRUCTURAL, note = "Foundation plan")
    private val structuralByReading =
        DrawingSheet("s2", "a/s2.jpg", reading = readAs(DrawingKind.STRUCTURAL, true, DrawingContent.COLUMN_LAYOUT))
    private val architectural = DrawingSheet("s3", "a/s3.jpg", DrawingKind.ARCHITECTURAL)
    private val unreadable =
        structuralByOwner.copy(
            id = "s4",
            reading = readAs(DrawingKind.STRUCTURAL, legible = false),
        )

    private fun assessment(
        declared: Answer,
        vararg sheets: DrawingSheet,
    ) = BuildingAssessment(
        id = "a",
        title = "Home",
        profile = BuildingProfile(hasStructuralDrawings = declared),
        drawings = sheets.toList(),
    )

    private fun finding(
        assessment: BuildingAssessment,
        language: Language = Language.ENGLISH,
    ): AssessmentFinding? = DrawingsNotSeenRule.evaluate(assessment, language).singleOrNull()

    private fun AssessmentFinding.texts(): List<String> =
        listOf(title, description, technicalBasis, recommendedVerification) + hypotheses + limitations +
            missingInformation

    @Test
    fun declaredDrawingsThatAreNotAttachedAreReportedAsNotSeen() {
        val notAttached = assertNotNull(finding(assessment(Answer.YES)))

        assertEquals("Structural drawings declared but not attached", notAttached.title)
        assertEquals(InspectionPriority.INSUFFICIENT_INFORMATION, notAttached.priority)
        assertEquals(setOf(InformationSource.OWNER_DECLARED, InformationSource.RULE_ENGINE), notAttached.sources)
        assertTrue("did not see them" in notAttached.description)

        // An architectural sheet does not stand in for the structural ones.
        assertEquals(notAttached, finding(assessment(Answer.YES, architectural)))
        assertTrue(engine.evaluate(assessment(Answer.YES)).findings.any { it.ruleId == DrawingsNotSeenRule.id })
    }

    @Test
    fun aReadableStructuralSheetFromEitherSourceMeansNoFinding() {
        assertNull(finding(assessment(Answer.YES, structuralByOwner)))
        assertNull(finding(assessment(Answer.YES, structuralByReading)))
        assertNull(finding(assessment(Answer.YES, unreadable, structuralByReading)))
        assertNull(finding(assessment(Answer.UNKNOWN, structuralByOwner)))
    }

    @Test
    fun nothingIsSaidWhenNoDrawingsAreDeclaredAndNoneIsAttached() {
        for (declared in listOf(Answer.NO, Answer.UNKNOWN)) {
            assertNull(finding(assessment(declared)))
            assertNull(finding(assessment(declared, architectural)))
        }
    }

    @Test
    fun structuralSheetsThatCannotBeReadAreReportedWhateverWasDeclared() {
        for (declared in Answer.entries) {
            val found = assertNotNull(finding(assessment(declared, unreadable)), declared.name)

            assertEquals("The attached structural drawings could not be read", found.title)
            assertTrue(InformationSource.AI_VISUAL_ANALYSIS in found.sources)
            assertTrue("1 sheet(s)" in found.description)
            assertTrue("Photograph each sheet" in found.recommendedVerification)
        }
    }

    @Test
    fun noTextEverSaysTheBuildingMatchesItsDrawingsOrThatTheDesignIsGood() {
        val cases =
            listOf(
                assessment(Answer.YES),
                assessment(Answer.YES, unreadable),
                assessment(Answer.YES, structuralByOwner, structuralByReading, architectural),
                assessment(Answer.NO, structuralByReading),
            )
        for (case in cases) {
            for (language in Language.entries) {
                val result = engine.evaluate(case, language)
                val report = buildAssessmentReport(case, result, language)
                val texts =
                    result.findings.filter { it.ruleId == DrawingsNotSeenRule.id }.flatMap { it.texts() } +
                        listOfNotNull(report.drawingsNote) + detectContradictions(case, language).map { it.description }
                for (text in texts) {
                    assertFalse(VerdictLanguage.containsVerdict(text), text)
                    val lower = text.lowercase()
                    for (claim in listOf(
                        "matches",
                        "built as drawn",
                        "according to the drawings",
                        "coincide",
                        "conforme",
                    )) {
                        assertFalse(claim in lower, text)
                    }
                }
            }
        }
        val limitation = assertNotNull(finding(assessment(Answer.YES))).limitations.single()
        assertTrue("does not compare the building with them" in limitation)
    }

    @Test
    fun bothLanguagesGiveTheSameFinding() {
        for (case in listOf(assessment(Answer.YES), assessment(Answer.NO, unreadable))) {
            val english = assertNotNull(finding(case, Language.ENGLISH))
            val spanish = assertNotNull(finding(case, Language.SPANISH))

            assertEquals(english.id, spanish.id)
            assertEquals(english.priority, spanish.priority)
            assertEquals(english.sources, spanish.sources)
            assertEquals(english.texts().size, spanish.texts().size)
            english.texts().zip(spanish.texts()).forEach { (en, es) -> assertTrue(en != es && es.isNotBlank(), en) }
        }
    }

    @Test
    fun theReportListsEverySheetWithItsKindAndWhoSaidSo() {
        val case =
            assessment(
                Answer.YES,
                structuralByOwner,
                structuralByReading,
                architectural,
                DrawingSheet("s5", "a/s5.jpg"),
            )
        val report = buildAssessmentReport(case, engine.evaluate(case))

        assertEquals(
            listOf(
                ReportDrawing(
                    DrawingKind.STRUCTURAL,
                    InformationSource.OWNER_DECLARED,
                    null,
                    emptySet(),
                    "Foundation plan",
                ),
                ReportDrawing(
                    DrawingKind.STRUCTURAL,
                    InformationSource.AI_VISUAL_ANALYSIS,
                    true,
                    setOf(DrawingContent.COLUMN_LAYOUT),
                    null,
                ),
                ReportDrawing(DrawingKind.ARCHITECTURAL, InformationSource.OWNER_DECLARED, null, emptySet(), null),
                ReportDrawing(DrawingKind.UNKNOWN, null, null, emptySet(), null),
            ),
            report.drawings,
        )
        val note = assertNotNull(report.drawingsNote)
        assertTrue("2 sheet(s) of structural drawings are attached and are available to the professional" in note)
        assertTrue("does not compare the building with them" in note)
    }

    @Test
    fun theReportSaysWhenNoReadableStructuralSheetIsAmongTheAttachedOnes() {
        val none = assessment(Answer.UNKNOWN)
        assertNull(buildAssessmentReport(none, engine.evaluate(none)).drawingsNote)
        assertTrue(buildAssessmentReport(none, engine.evaluate(none)).drawings.isEmpty())

        val other = assessment(Answer.UNKNOWN, architectural, unreadable)
        val note = assertNotNull(buildAssessmentReport(other, engine.evaluate(other)).drawingsNote)
        assertTrue("No readable sheet of structural drawings is among the 2 attached" in note)
        val spanish = buildAssessmentReport(other, engine.evaluate(other, Language.SPANISH), Language.SPANISH)
        assertTrue("no hay ninguna de planos estructurales legible" in assertNotNull(spanish.drawingsNote))
    }

    @Test
    fun aStructuralSheetAttachedAfterDeclaringNoDrawingsIsAContradictionToAskAbout() {
        fun about(case: BuildingAssessment) =
            detectContradictions(case).singleOrNull { ProfileField.HAS_STRUCTURAL_DRAWINGS in it.profileFields }

        val byOwner = assertNotNull(about(assessment(Answer.NO, structuralByOwner)))
        assertEquals(ContradictionKind.OWNER_STATEMENTS_DISAGREE, byOwner.kind)
        val byReading = assertNotNull(about(assessment(Answer.NO, structuralByReading)))
        assertEquals(ContradictionKind.AI_OBSERVATION_DISAGREES_WITH_OWNER, byReading.kind)
        assertTrue("or something else?" in byReading.suggestedQuestion)

        assertNull(about(assessment(Answer.NO, architectural)))
        assertNull(about(assessment(Answer.YES, structuralByOwner)))
        assertNull(about(assessment(Answer.UNKNOWN, structuralByOwner)))
    }

    @Test
    fun aSheetIsNeverCountedAsAPhotographOfTheBuilding() {
        val onlyDrawings = assessment(Answer.UNKNOWN, structuralByOwner, architectural)
        val nothing = assessment(Answer.UNKNOWN)

        assertEquals(inspectionPlanFor(nothing), inspectionPlanFor(onlyDrawings))
        val findings = engine.evaluate(onlyDrawings).findings
        assertTrue(findings.any { it.ruleId == MissingEvidenceRule.id }, "Drawings are not photographs")
        assertEquals(engine.evaluate(nothing).findings.map { it.id }, findings.map { it.id })
    }
}
