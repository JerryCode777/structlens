package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.agent.VerdictLanguage
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingHistory
import io.github.jerrycode777.structlens.core.domain.BuildingLocation
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.PlanCell
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.PlanWall
import io.github.jerrycode777.structlens.core.domain.SiteContext
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import io.github.jerrycode777.structlens.core.domain.WallDirection
import io.github.jerrycode777.structlens.core.knowledge.KnowledgeCatalogue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * The engine writes its own text in English and in Spanish. These tests check that every piece of
 * that text exists in Spanish, that nothing but wording depends on the language, and that the
 * Spanish wording never reads as a verdict.
 */
class EngineLanguageTest {
    private val engine = StructuralRuleEngine()

    /** Rules whose description is written by the engine, not taken from an observation. */
    private val rulesThatWriteTheirDescription =
        setOf(
            ImmediateDangerRule.id,
            UnverifiedVerticalExpansionRule.id,
            NewOrGrowingDamageRule.id,
            RemovedSupportRule.id,
            SiteConditionRule.id,
            AddedLoadRule.id,
            OpenGroundFloorRule.id,
            PlanSketchRule.id,
            DrawingsNotSeenRule.id,
            UnknownFoundationRule.id,
            IncompleteProfileRule.id,
            MissingEvidenceRule.id,
            EvidenceQualityRule.id,
            UnreviewedEvidenceRule.id,
            IncompletePhotoCoverageRule.id,
        ) + CONTEXT_RULES.map { it.id }

    private fun observation(
        indicator: StructuralIndicator,
        element: ElementType,
        evidenceIds: List<String> = emptyList(),
    ) = StructuralObservation(
        id = "o-${indicator.name.lowercase()}-${element.name.lowercase()}",
        indicator = indicator,
        element = element,
        description = "Test observation.",
        source = InformationSource.AI_VISUAL_ANALYSIS,
        confidence = EvidenceConfidence.MEDIUM,
        evidenceIds = evidenceIds,
    )

    /** One observation of every indicator, on every element type between them, plus weak and unreviewed photos. */
    private val everything =
        BuildingAssessment(
            id = "everything",
            title = "Everything at once",
            profile =
                BuildingProfile(
                    storeys = 1,
                    primaryMaterial = ConstructionMaterial.CONFINED_MASONRY,
                    hasVerticalExpansion = Answer.YES,
                    expansionAssessedByEngineer = Answer.NO,
                    history =
                        BuildingHistory(
                            damageNewOrGrowing = Answer.YES,
                            damageFollowedAnEvent = Answer.YES,
                            supportRemovedOrOpened = Answer.YES,
                            somethingAboveTheRemoval = Answer.YES,
                            onSlopeCutOrFill = Answer.YES,
                            excavationOrLostGroundBeside = Answer.YES,
                            heavyLoadAdded = Answer.YES,
                            addedLoadIsOnAnUpperFloor = Answer.YES,
                        ),
                ),
            evidence =
                ElementType.entries.map {
                    Evidence("unclear-${it.name}", it, "test://unclear-${it.name}", EvidenceQuality.UNCLEAR)
                } +
                    Evidence("waiting", ElementType.FACADE, "test://waiting", EvidenceQuality.NOT_REVIEWED) +
                    Evidence("good", ElementType.WALL, "test://good", EvidenceQuality.SUFFICIENT),
            observations =
                StructuralIndicator.entries.flatMap { indicator ->
                    ElementType.entries.map { element ->
                        observation(indicator, element, listOf("unclear-${element.name}"))
                    }
                },
        )

    /** Every indicator except the ones that stop the screening, so the plan and the coverage rule still speak. */
    private val withoutDanger =
        everything.copy(
            id = "without-danger",
            evidence = everything.evidence.filter { it.subject in setOf(ElementType.FACADE, ElementType.WALL) },
            observations = everything.observations.filterNot { it.indicator.signalsImmediateDanger },
        )

    private val withoutPhotographs =
        BuildingAssessment(
            id = "no-photos",
            title = "No photographs",
            profile = BuildingProfile(hasOpenGroundFloor = Answer.YES),
        )

    /**
     * An L-shaped plan with walls on the back only, so every finding of the plan sketch is written,
     * and structural drawings declared but not attached.
     */
    private val withPlanSketch =
        withoutPhotographs.copy(
            id = "sketch",
            profile = BuildingProfile(hasStructuralDrawings = Answer.YES),
            planSketch =
                PlanSketch(
                    cells =
                        (0..3).flatMapTo(mutableSetOf()) { column -> (0..3).map { row -> PlanCell(column, row) } } -
                            setOf(PlanCell(2, 2), PlanCell(3, 2), PlanCell(2, 3), PlanCell(3, 3)),
                    walls = (0..3).mapTo(mutableSetOf()) { PlanWall(it, 0, WallDirection.HORIZONTAL) },
                ),
        )

    /** An adobe building in the rainforest and one on the coast, with a "yes" to every context question. */
    private val withSiteContext =
        listOf(GeographicSetting.RAINFOREST, GeographicSetting.COAST).map { setting ->
            BuildingAssessment(
                id = "context-${setting.name.lowercase()}",
                title = "Site context",
                profile =
                    BuildingProfile(
                        primaryMaterial = ConstructionMaterial.ADOBE,
                        siteContext =
                            ContextQuestion.entries.fold(SiteContext()) { context, question ->
                                context.withAnswer(question, Answer.YES)
                            },
                    ).withPlace(BuildingLocation(countryCode = "PE", countryName = "Peru", setting = setting)),
            )
        }

    private val cases =
        listOf(everything, withoutDanger, withoutPhotographs, withPlanSketch, DemoAssessments.unverifiedExpansion) +
            withSiteContext

    private fun AssessmentFinding.texts(): List<String> =
        listOf(title, description, technicalBasis, recommendedVerification) + hypotheses + limitations +
            missingInformation + references.mapNotNull { it.note }

    private fun assertTranslated(
        english: String,
        spanish: String,
        what: String,
    ) {
        assertTrue(spanish.isNotBlank(), "$what is blank in Spanish")
        assertNotEquals(english, spanish, "$what is the same in both languages: $english")
    }

    private fun assertTranslated(
        english: List<String>,
        spanish: List<String>,
        what: String,
    ) {
        assertEquals(english.size, spanish.size, what)
        english.zip(spanish).forEach { (en, es) -> assertTranslated(en, es, what) }
    }

    @Test
    fun theCasesExerciseEveryRule() {
        val reached = cases.flatMap { engine.evaluate(it).findings }.mapTo(mutableSetOf()) { it.ruleId }

        assertEquals(PreliminaryRules.all.mapTo(mutableSetOf()) { it.id }, reached)
    }

    @Test
    fun everyRuleWritesEveryTextFieldInSpanish() {
        for (case in cases) {
            val english = engine.evaluate(case, Language.ENGLISH).findings
            val spanish = engine.evaluate(case, Language.SPANISH).findings
            assertEquals(english.size, spanish.size)

            english.zip(spanish).forEach { (en, es) ->
                val what = "${case.id} / ${en.id}"
                assertTranslated(en.title, es.title, "$what title")
                assertTranslated(en.technicalBasis, es.technicalBasis, "$what technical basis")
                assertTranslated(en.recommendedVerification, es.recommendedVerification, "$what verification")
                assertTranslated(en.hypotheses, es.hypotheses, "$what hypotheses")
                assertTranslated(en.limitations, es.limitations, "$what limitations")
                assertTranslated(en.missingInformation, es.missingInformation, "$what missing information")
                if (en.ruleId in rulesThatWriteTheirDescription) {
                    assertTranslated(en.description, es.description, "$what description")
                } else {
                    // Taken from the observations as they were recorded; the engine does not rewrite them.
                    assertEquals(en.description, es.description, what)
                }
            }
        }
    }

    @Test
    fun onlyWordingDependsOnTheLanguage() {
        for (case in cases) {
            val english = engine.evaluate(case, Language.ENGLISH)
            val spanish = engine.evaluate(case, Language.SPANISH)

            assertEquals(english.overallPriority, spanish.overallPriority, case.id)
            assertEquals(english.requiresSafetyInterrupt, spanish.requiresSafetyInterrupt, case.id)
            assertEquals(english.findings.map { it.withoutText() }, spanish.findings.map { it.withoutText() }, case.id)

            val englishPlan = inspectionPlanFor(case, Language.ENGLISH)
            val spanishPlan = inspectionPlanFor(case, Language.SPANISH)
            assertEquals(englishPlan.isSuspendedForSafety, spanishPlan.isSuspendedForSafety, case.id)
            assertEquals(
                englishPlan.requests.map { it.subject to it.reason },
                spanishPlan.requests.map { it.subject to it.reason },
                case.id,
            )

            val englishReport = buildAssessmentReport(case, english, Language.ENGLISH)
            val spanishReport = buildAssessmentReport(case, spanish, Language.SPANISH)
            assertEquals(englishReport.findingCounts, spanishReport.findingCounts, case.id)
            assertEquals(englishReport.overallPriority, spanishReport.overallPriority, case.id)
            assertEquals(
                englishReport.actions.map { it.priority to it.findingIds },
                spanishReport.actions.map { it.priority to it.findingIds },
                case.id,
            )
            assertEquals(englishReport.unknowns.size, spanishReport.unknowns.size, case.id)
            assertEquals(englishReport.limitations.size, spanishReport.limitations.size, case.id)

            assertEquals(
                detectContradictions(case, Language.ENGLISH).map { it.withoutText() },
                detectContradictions(case, Language.SPANISH).map { it.withoutText() },
                case.id,
            )
        }
    }

    private fun AssessmentFinding.withoutText() =
        copy(
            title = "",
            description = "",
            technicalBasis = "",
            hypotheses = emptyList(),
            limitations = emptyList(),
            missingInformation = emptyList(),
            recommendedVerification = "",
            references = references.map { it.copy(note = null) },
        )

    private fun Contradiction.withoutText() = copy(description = "", suggestedQuestion = "")

    @Test
    fun englishIsTheDefaultAndIsUnchangedByTheSpanishText() {
        for (case in cases) {
            assertEquals(engine.evaluate(case), engine.evaluate(case, Language.ENGLISH))
            assertEquals(inspectionPlanFor(case), inspectionPlanFor(case, Language.ENGLISH))
            assertEquals(detectContradictions(case), detectContradictions(case, Language.ENGLISH))
        }
    }

    @Test
    fun everyPlannedSubjectHasSpanishPurposeAndGuidance() {
        val english = inspectionPlanFor(withoutPhotographs, Language.ENGLISH).requests
        val spanish = inspectionPlanFor(withoutPhotographs, Language.SPANISH).requests

        assertEquals(PLANNED_PHOTO_SUBJECTS, spanish.map { it.subject })
        english.zip(spanish).forEach { (en, es) ->
            assertTranslated(en.purpose, es.purpose, "${en.subject} purpose")
            assertTranslated(en.guidance, es.guidance, "${en.subject} guidance")
            assertTrue("lugar seguro" in es.guidance, "${es.subject} guidance does not ask for a safe place")
        }
    }

    @Test
    fun everyElementHasASpanishNameThatReadsInASentence() {
        for (element in ElementType.entries) {
            assertTrue(element.spanishWithIndefiniteArticle().isNotBlank())
            assertTrue(element.spanishWithDefiniteArticle().isNotBlank())
            assertFalse(element.spanishAfterOf().startsWith("de el "), element.name)
        }
        assertEquals("del muro", ElementType.WALL.spanishAfterOf())
        assertEquals("de la columna", ElementType.COLUMN.spanishAfterOf())
    }

    @Test
    fun everyContradictionIsWrittenInSpanish() {
        val contradictory =
            BuildingAssessment(
                id = "contradictory",
                title = "Contradictory",
                profile =
                    BuildingProfile(
                        storeys = 1,
                        primaryMaterial = ConstructionMaterial.CONFINED_MASONRY,
                        hasVerticalExpansion = Answer.YES,
                    ),
                observations =
                    listOf(
                        observation(StructuralIndicator.UNCONFINED_MASONRY, ElementType.WALL),
                        observation(StructuralIndicator.DIAGONAL_CRACK, ElementType.EXPANSION),
                        observation(StructuralIndicator.EXPOSED_REINFORCEMENT, ElementType.COLUMN),
                    ),
            )
        val variants =
            listOf(
                contradictory,
                contradictory.copy(
                    profile =
                        BuildingProfile(
                            primaryMaterial = ConstructionMaterial.ADOBE,
                            hasVerticalExpansion = Answer.NO,
                            expansionAssessedByEngineer = Answer.YES,
                        ),
                ),
            )
        val english = variants.flatMap { detectContradictions(it, Language.ENGLISH) }
        val spanish = variants.flatMap { detectContradictions(it, Language.SPANISH) }

        assertEquals(5, english.mapTo(mutableSetOf()) { it.id }.size)
        english.zip(spanish).forEach { (en, es) ->
            assertEquals(en.id, es.id)
            assertTranslated(en.description, es.description, "${en.id} description")
            assertTranslated(en.suggestedQuestion, es.suggestedQuestion, "${en.id} question")
            assertFalse(VerdictLanguage.containsVerdict(es.description), es.description)
            assertFalse(VerdictLanguage.containsVerdict(es.suggestedQuestion), es.suggestedQuestion)
        }
    }

    @Test
    fun theReportWritesItsOwnSentencesInSpanish() {
        val english = buildAssessmentReport(withoutPhotographs, engine.evaluate(withoutPhotographs))
        val spanish =
            buildAssessmentReport(
                withoutPhotographs,
                engine.evaluate(withoutPhotographs, Language.SPANISH),
                Language.SPANISH,
            )

        assertTranslated(english.unknowns, spanish.unknowns, "unknowns")
        assertTranslated(english.limitations, spanish.limitations, "limitations")
        assertTranslated(english.actions.map { it.action }, spanish.actions.map { it.action }, "actions")
        assertEquals(SCREENING_LIMITATION.spanish, spanish.limitations.first())
        assertTrue(NO_FINDING_LIMITATION.spanish in spanish.limitations)
    }

    @Test
    fun theDemoCaseIsTheSameCaseInBothLanguagesAndLabelledSyntheticInBoth() {
        val english = DemoAssessments.unverifiedExpansion(Language.ENGLISH)
        val spanish = DemoAssessments.unverifiedExpansion(Language.SPANISH)

        assertSame(DemoAssessments.unverifiedExpansion, english)
        assertEquals(english.id, spanish.id)
        assertTrue(english.isDemo && spanish.isDemo)
        assertTrue("synthetic" in english.title)
        assertTrue("sintética" in spanish.title)
        assertEquals(english.evidence, spanish.evidence)
        assertEquals(
            english.profile.copy(country = null, region = null, place = null),
            spanish.profile.copy(country = null, region = null, place = null),
        )
        assertEquals("Arequipa, Perú", spanish.profile.location)
        assertEquals(
            english.observations.map { it.copy(description = "") },
            spanish.observations.map { it.copy(description = "") },
        )
        assertTranslated(
            english.observations.map { it.description },
            spanish.observations.map { it.description },
            "demo observations",
        )
        assertEquals(
            english.interview.map { it.copy(question = "", answer = null) },
            spanish.interview.map { it.copy(question = "", answer = null) },
        )
        assertTranslated(english.interview.map { it.question }, spanish.interview.map { it.question }, "demo questions")
        assertTranslated(
            english.interview.mapNotNull { it.answer },
            spanish.interview.mapNotNull { it.answer },
            "demo answers",
        )

        val report = buildAssessmentReport(spanish, engine.evaluate(spanish, Language.SPANISH), Language.SPANISH)
        assertTrue(report.isDemo)
        assertTrue(DEMO_LIMITATION.spanish in report.limitations)
    }

    @Test
    fun onlyTheDemoCaseFollowsTheLanguage() {
        val owners = withoutPhotographs.copy(title = "My house")
        val lookalike = owners.copy(id = DemoAssessments.unverifiedExpansion.id)

        assertSame(owners, DemoAssessments.inLanguage(owners, Language.SPANISH))
        assertSame(lookalike, DemoAssessments.inLanguage(lookalike, Language.SPANISH))
        assertEquals(
            DemoAssessments.unverifiedExpansion(Language.SPANISH),
            DemoAssessments.inLanguage(DemoAssessments.unverifiedExpansion, Language.SPANISH),
        )
        assertSame(
            DemoAssessments.unverifiedExpansion,
            DemoAssessments.inLanguage(DemoAssessments.unverifiedExpansion(Language.SPANISH), Language.ENGLISH),
        )
    }

    @Test
    fun referencesKeepTheirPublishedTitleAndTranslateOnlyTheNote() {
        for (reference in KnowledgeCatalogue.ALL) {
            val spanish = KnowledgeCatalogue.inLanguage(reference, Language.SPANISH)

            assertEquals(reference.title, spanish.title)
            assertEquals(reference.publisher, spanish.publisher)
            assertTranslated(reference.note.orEmpty(), spanish.note.orEmpty(), reference.title)
            assertSame(reference, KnowledgeCatalogue.inLanguage(reference, Language.ENGLISH))
        }
        val foreign = KnowledgeCatalogue.ALL.first().copy(title = "Some other document")
        assertSame(foreign, KnowledgeCatalogue.inLanguage(foreign, Language.SPANISH))
    }

    @Test
    fun noSpanishEngineTextReadsAsAVerdict() {
        val spanishDemo = DemoAssessments.unverifiedExpansion(Language.SPANISH)
        val texts =
            (cases + spanishDemo).flatMap { case ->
                val result = engine.evaluate(case, Language.SPANISH)
                val report = buildAssessmentReport(case, result, Language.SPANISH)
                result.findings.flatMap { it.texts() } +
                    inspectionPlanFor(case, Language.SPANISH).requests.flatMap { listOf(it.purpose, it.guidance) } +
                    report.unknowns + report.limitations + report.actions.map { it.action }
            } +
                spanishDemo.title +
                spanishDemo.observations.map { it.description } +
                spanishDemo.interview.flatMap { listOfNotNull(it.question, it.answer) }

        assertTrue(texts.size > 100)
        texts.distinct().filterNot { it == "Test observation." }.forEach { text ->
            assertFalse(VerdictLanguage.containsVerdict(text), "Reads as a verdict: $text")
        }
    }
}
