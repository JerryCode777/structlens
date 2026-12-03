package io.github.jerrycode777.structlens.core.demo

import io.github.jerrycode777.structlens.core.agent.VerdictLanguage
import io.github.jerrycode777.structlens.core.assessment.ContextQuestion
import io.github.jerrycode777.structlens.core.assessment.DECLARED_LENGTHS_DISAGREE_ID
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.assessment.answerTo
import io.github.jerrycode777.structlens.core.assessment.buildAssessmentReport
import io.github.jerrycode777.structlens.core.assessment.contextQuestionsFor
import io.github.jerrycode777.structlens.core.assessment.detectContradictions
import io.github.jerrycode777.structlens.core.assessment.inspectionPlanFor
import io.github.jerrycode777.structlens.core.assessment.tidy
import io.github.jerrycode777.structlens.core.bundle.AssessmentTransfer
import io.github.jerrycode777.structlens.core.bundle.BundleExportResult
import io.github.jerrycode777.structlens.core.bundle.BundleFailure
import io.github.jerrycode777.structlens.core.bundle.BundleImportResult
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.DeclaredLengthSource
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanScale
import io.github.jerrycode777.structlens.core.domain.PlanSegment
import io.github.jerrycode777.structlens.core.domain.SettlementKind
import io.github.jerrycode777.structlens.core.domain.isConfirmedPlanStale
import io.github.jerrycode777.structlens.core.domain.text
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.location.PeruDivisions
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The synthetic cases: always labelled, the same case in both languages, and each one telling its own story. */
class DemoAssessmentsTest {
    private val engine = StructuralRuleEngine()

    private fun ruleIds(
        demo: BuildingAssessment,
        language: Language = Language.ENGLISH,
    ) = engine.evaluate(demo, language).findings.map { it.ruleId }

    /** What each case is meant to show: the rules that fire for it, and the priority it ends at. */
    private val stories: Map<String, Pair<Set<String>, InspectionPriority>> =
        mapOf(
            "demo-unverified-expansion" to
                (
                    setOf(
                        "unverified-vertical-expansion",
                        "visible-deterioration",
                        "cracking",
                        "evidence-quality",
                        "incomplete-photo-coverage",
                        "unknown-foundation",
                    ) to InspectionPriority.HIGH_INSPECTION_PRIORITY
                ),
            "demo-adobe-heavy-roof" to
                (
                    setOf(
                        "added-load",
                        "cracking",
                        // Asked because the walls are adobe, and answered with a yes.
                        "earthen-wall-base-wet",
                        "heavy-roof-on-earthen-walls",
                        "unknown-foundation",
                    ) to InspectionPriority.HIGH_INSPECTION_PRIORITY
                ),
            "demo-timber-on-posts" to
                (
                    // Water is asked of every building and timber because of the land and the material; both a yes.
                    setOf("flooding-or-water-nearby", "timber-ground-contact-or-decay", "unknown-foundation") to
                        InspectionPriority.FURTHER_INVESTIGATION_REQUIRED
                ),
            "demo-open-ground-floor" to
                (
                    setOf(
                        "soft-storey",
                        "open-ground-floor",
                        "plan-sketch",
                    ) to InspectionPriority.HIGH_INSPECTION_PRIORITY
                ),
            "demo-removed-wall" to
                (
                    setOf(
                        "new-or-growing-damage",
                        "removed-support",
                        // Asked of every building, and answered with a yes on the coast.
                        "flooding-or-water-nearby",
                        "unconfined-masonry",
                        "cracking",
                        "unknown-foundation",
                        "unreviewed-evidence",
                    ) to InspectionPriority.HIGH_INSPECTION_PRIORITY
                ),
            "demo-slope-and-tank" to
                (
                    setOf(
                        "added-load",
                        "site-condition",
                        "non-structural-hazard",
                        "pounding-gap",
                        "plan-sketch",
                        // The owner declares structural drawings and has not attached any.
                        "drawings-not-seen",
                        "evidence-quality",
                    ) to InspectionPriority.HIGH_INSPECTION_PRIORITY
                ),
            "demo-grown-in-stages" to
                (
                    setOf(
                        "unverified-vertical-expansion",
                        "vertical-discontinuity",
                        "visible-deterioration",
                        // Asked because the land is coast, and answered with a yes.
                        "rust-near-the-sea",
                        "unknown-foundation",
                    ) to InspectionPriority.HIGH_INSPECTION_PRIORITY
                ),
            "demo-multi-family" to
                (
                    setOf("added-load", "short-column", "non-structural-hazard", "open-ground-floor") to
                        InspectionPriority.HIGH_INSPECTION_PRIORITY
                ),
            "demo-well-documented" to (emptySet<String>() to InspectionPriority.NO_CONCERNING_INDICATORS),
            "demo-almost-empty" to
                (
                    setOf(
                        "incomplete-profile",
                        "unknown-foundation",
                        "unreviewed-evidence",
                        "incomplete-photo-coverage",
                    ) to
                        InspectionPriority.INSUFFICIENT_INFORMATION
                ),
        )

    @Test
    fun theCasesAreTheOnesListedInTheirOrderWithStableUniqueIds() {
        assertEquals(stories.keys.toList(), DemoAssessments.all.map { it.id })
        assertEquals(DemoAssessments.all.size, DemoAssessments.all.mapTo(mutableSetOf()) { it.id }.size)
        assertTrue(DemoAssessments.all.all { it.id.startsWith("demo-") })
        // The first one is the case the welcome screen and the older tests know.
        assertSame(DemoAssessments.unverifiedExpansion, DemoAssessments.all.first())
        assertSame(DemoAssessments.all, DemoAssessments.all(Language.ENGLISH))
    }

    @Test
    fun everyCaseIsLabelledAsSyntheticInBothLanguages() {
        for (language in Language.entries) {
            val label = if (language == Language.ENGLISH) "(synthetic demo)" else "(demo sintética)"
            for (demo in DemoAssessments.all(language)) {
                assertTrue(demo.isDemo, demo.id)
                assertTrue(demo.title.endsWith(label), "${demo.id}: ${demo.title}")
                assertTrue(demo.evidence.all { it.uri.startsWith("demo://") }, demo.id)
            }
        }
        val titles = DemoAssessments.all.map { it.title }
        assertEquals(titles.size, titles.toSet().size)
    }

    @Test
    fun eachCaseProducesTheFindingsItsStoryIsMeantToShow() {
        for (demo in DemoAssessments.all) {
            val (rules, priority) = stories.getValue(demo.id)
            val result = engine.evaluate(demo)

            assertEquals(rules, result.findings.mapTo(mutableSetOf()) { it.ruleId }, demo.id)
            assertEquals(priority, result.overallPriority, demo.id)
            // A story is told by the rules, never by a contradiction left in its own data.
            assertTrue(detectContradictions(demo).isEmpty(), demo.id)
        }
    }

    @Test
    fun betweenThemTheCasesShowMostOfWhatTheEngineCanSay() {
        val shown = DemoAssessments.all.flatMapTo(mutableSetOf()) { ruleIds(it) }
        val priorities = DemoAssessments.all.mapTo(mutableSetOf()) { engine.evaluate(it).overallPriority }

        // Everything but the emergency, which a demo must not stage, and three signs no case tells.
        val notShown = setOf("immediate-danger", "missing-evidence", "plan-irregularity", "differential-settlement")
        assertEquals(engine.ruleIds() - notShown, shown)
        assertEquals(
            setOf(
                InspectionPriority.HIGH_INSPECTION_PRIORITY,
                InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
                InspectionPriority.INSUFFICIENT_INFORMATION,
                InspectionPriority.NO_CONCERNING_INDICATORS,
            ),
            priorities,
        )
        assertEquals(
            setOf(
                ConstructionMaterial.CONFINED_MASONRY,
                ConstructionMaterial.ADOBE,
                ConstructionMaterial.UNREINFORCED_MASONRY,
                ConstructionMaterial.REINFORCED_CONCRETE,
                ConstructionMaterial.TIMBER,
                ConstructionMaterial.UNKNOWN,
            ),
            DemoAssessments.all.mapTo(mutableSetOf()) { it.profile.primaryMaterial },
        )
        assertEquals(setOf(null, 1, 2, 3, 4, 5), DemoAssessments.all.mapTo(mutableSetOf()) { it.profile.storeys })
        assertTrue(DemoAssessments.all.count { it.planSketch != null } >= 2)
    }

    @Test
    fun everyCaseThatKnowsItsBuildingAlsoSaysWhereItIs() {
        for (language in Language.entries) {
            for (demo in DemoAssessments.all(language)) {
                val place = demo.profile.declaredPlace
                if (demo.id == "demo-almost-empty") {
                    // Its story is that nothing was declared, and that includes the place.
                    assertTrue(place.isEmpty, demo.id)
                    continue
                }
                // The structured place is the one in use: it agrees with the typed country and region.
                assertEquals(demo.profile.place, place, demo.id)
                assertTrue(place.isInPeru, demo.id)
                assertEquals(language.text(english = "Peru", spanish = "Perú"), place.countryNameIn(language))
                val department = PeruDivisions.byName(place.division)
                assertNotNull(department, "${demo.id}: ${place.division}")
                assertTrue(place.subdivision in department.provinces, "${demo.id}: ${place.subdivision}")
                assertNotEquals(GeographicSetting.UNKNOWN, place.setting, demo.id)
                assertNotEquals(SettlementKind.UNKNOWN, place.settlement, demo.id)
            }
        }
        assertEquals(
            setOf(
                GeographicSetting.COAST,
                GeographicSetting.HIGHLANDS,
                GeographicSetting.RAINFOREST,
                GeographicSetting.UNKNOWN,
            ),
            DemoAssessments.all.mapTo(mutableSetOf()) { it.profile.declaredPlace.setting },
        )
    }

    @Test
    fun aContextAnswerIsOnlyGivenToAQuestionThatIsAskedOfThatCase() {
        for (demo in DemoAssessments.all) {
            val asked = contextQuestionsFor(demo.profile)
            for (question in ContextQuestion.entries - asked.toSet()) {
                assertEquals(Answer.UNKNOWN, demo.profile.siteContext.answerTo(question), "${demo.id} $question")
            }
        }
        // And between them the cases answer every one of the questions with a yes somewhere.
        val answeredYes =
            DemoAssessments.all.flatMapTo(mutableSetOf()) { demo ->
                contextQuestionsFor(demo.profile).filter { demo.profile.siteContext.answerTo(it) == Answer.YES }
            }
        assertEquals(ContextQuestion.entries.toSet(), answeredYes)
    }

    @Test
    fun aCaseWithAGridPlanAlsoShowsTheSamePlanDrawnFreehandAndConfirmed() {
        val drawn = DemoAssessments.all.filter { it.planSketch != null }
        assertEquals(setOf("demo-open-ground-floor", "demo-slope-and-tank"), drawn.mapTo(mutableSetOf()) { it.id })
        assertTrue(
            DemoAssessments.all.filter { it.planSketch == null }.all {
                it.planDrawing == null &&
                    it.confirmedPlan == null
            },
        )

        for (language in Language.entries) {
            for (demo in DemoAssessments.all(language).filter { it.planSketch != null }) {
                val drawing = assertNotNull(demo.planDrawing, demo.id)
                val plan = assertNotNull(demo.confirmedPlan, demo.id)

                assertTrue(drawing.isWithinLimits, demo.id)
                assertNotNull(drawing.frontMarker, demo.id)
                assertTrue(plan.isUsable, demo.id)
                assertFalse(isConfirmedPlanStale(demo), demo.id)
                // The drawn plan and the grid plan are the same shape: with either one, the same findings.
                val fromDrawing = engine.evaluate(demo, language).findings.map { it.id }
                val fromGrid = engine.evaluate(demo.copy(confirmedPlan = null), language).findings.map { it.id }
                assertEquals(fromGrid, fromDrawing, demo.id)
                assertTrue(fromDrawing.any { it.startsWith("plan-sketch:") }, demo.id)
            }
        }
        // Nothing produces a locally tidied plan any more: both are shown as a model's proposal.
        val slope = DemoAssessments.all.first { it.id == "demo-slope-and-tank" }
        assertTrue(DemoAssessments.all.none { it.confirmedPlan?.proposedBy == PlanProposer.LOCAL_TIDY })
        assertEquals(PlanProposer.AI_INFERENCE, slope.confirmedPlan?.proposedBy)
        assertEquals(tidy(assertNotNull(slope.planDrawing)), slope.confirmedPlan?.proposal)
        assertEquals(
            6,
            slope.confirmedPlan
                ?.proposal
                ?.outline
                ?.size,
        )
        val shop = DemoAssessments.all.first { it.id == "demo-open-ground-floor" }
        assertEquals(PlanProposer.AI_INFERENCE, shop.confirmedPlan?.proposedBy)
        assertEquals(
            OpeningKind.WIDE_OPENING,
            shop.confirmedPlan
                ?.proposal
                ?.openings
                ?.single()
                ?.kind,
        )
        assertTrue("plan-sketch:open-side" in engine.evaluate(shop).findings.map { it.id })
        // The same plan in both languages: only the words on the drawing and in the interview differ.
        for (id in listOf(slope.id, shop.id)) {
            val plans =
                Language.entries.map { language ->
                    // The questions and the chosen answer are words, and those are in the language.
                    DemoAssessments
                        .all(language)
                        .first { it.id == id }
                        .confirmedPlan
                        ?.copy(interview = null)
                }
            assertEquals(1, plans.toSet().size, id)
        }
    }

    private fun StructuralRuleEngine.ruleIds(): Set<String> =
        io.github.jerrycode777.structlens.core.assessment.PreliminaryRules.all
            .mapTo(mutableSetOf()) { it.id }

    @Test
    fun bothLanguagesTellTheSameCase() {
        val english = DemoAssessments.all(Language.ENGLISH)
        val spanish = DemoAssessments.all(Language.SPANISH)

        assertEquals(english.map { it.id }, spanish.map { it.id })
        english.zip(spanish).forEach { (en, es) ->
            val inEnglish = engine.evaluate(en, Language.ENGLISH)
            val inSpanish = engine.evaluate(es, Language.SPANISH)
            assertEquals(inEnglish.findings.map { it.id }, inSpanish.findings.map { it.id }, en.id)
            assertEquals(inEnglish.findings.map { it.priority }, inSpanish.findings.map { it.priority }, en.id)
            assertEquals(inEnglish.overallPriority, inSpanish.overallPriority, en.id)

            assertNotEquals(en.title, es.title)
            assertEquals(en.evidence, es.evidence, en.id)
            assertEquals(en.planSketch, es.planSketch, en.id)
            assertEquals(
                // Only the country's name and the owner's own remarks are written in the language.
                en.profile.copy(
                    country = null,
                    place = en.profile.place?.copy(countryName = null),
                    history = en.profile.history.copy(damageNote = null, removalNote = null),
                ),
                es.profile.copy(
                    country = null,
                    place = es.profile.place?.copy(countryName = null),
                    history = es.profile.history.copy(damageNote = null, removalNote = null),
                ),
                en.id,
            )
            assertEquals(
                en.observations.map { it.copy(description = "") },
                es.observations.map { it.copy(description = "") },
            )
            en.observations.zip(es.observations).forEach { (a, b) ->
                assertNotEquals(a.description, b.description, a.id)
            }
            assertEquals(
                en.interview.map { it.copy(question = "", answer = null) },
                es.interview.map { it.copy(question = "", answer = null) },
            )
            en.interview.zip(es.interview).forEach { (a, b) ->
                assertNotEquals(a.question, b.question, a.id)
                if (a.answer != null) assertNotEquals(a.answer, b.answer, a.id)
            }
        }
    }

    @Test
    fun anyDemoCaseFollowsTheLanguageAndNothingElseDoes() {
        for (demo in DemoAssessments.all) {
            val spanish = DemoAssessments.inLanguage(demo, Language.SPANISH)
            assertEquals(demo.id, spanish.id)
            assertNotEquals(demo.title, spanish.title)
            assertSame(demo, DemoAssessments.inLanguage(spanish, Language.ENGLISH))
        }
        val owners = BuildingAssessment(id = "demo-adobe-heavy-roof", title = "Mine, with a demo-like id")
        assertSame(owners, DemoAssessments.inLanguage(owners, Language.SPANISH))
        val unknownDemo = BuildingAssessment(id = "demo-that-does-not-exist", title = "Unknown", isDemo = true)
        assertSame(unknownDemo, DemoAssessments.inLanguage(unknownDemo, Language.SPANISH))
    }

    @Test
    fun everyObservationPointsAtAPlaceInOneOfItsOwnPhotographs() {
        for (demo in DemoAssessments.all) {
            val photoIds = demo.evidence.map { it.id }
            assertEquals(photoIds.size, photoIds.toSet().size, demo.id)
            for (observation in demo.observations) {
                assertTrue(observation.locations.isNotEmpty(), "${demo.id} ${observation.id}")
                assertTrue(photoIds.containsAll(observation.evidenceIds), "${demo.id} ${observation.id}")
                for (location in observation.locations) {
                    assertTrue(location.evidenceId in observation.evidenceIds)
                    val region = location.region
                    assertTrue(region.left in 0.0..1.0 && region.right in region.left..1.0, observation.id)
                    assertTrue(region.top in 0.0..1.0 && region.bottom in region.top..1.0, observation.id)
                }
            }
        }
    }

    @Test
    fun theAdobeCaseIsNotAskedForColumnsBeamsOrJoints() {
        val adobe = DemoAssessments.all.single { it.id == "demo-adobe-heavy-roof" }

        assertTrue(inspectionPlanFor(adobe).isComplete)
        assertEquals(
            setOf(ElementType.FACADE, ElementType.WALL, ElementType.ADJACENT_BUILDING),
            adobe.evidence.mapTo(mutableSetOf()) { it.subject },
        )
    }

    @Test
    fun noDemoTextReadsAsAVerdictAndNoneCarriesANumberThatLooksLikeAScore() {
        for (language in Language.entries) {
            for (demo in DemoAssessments.all(language)) {
                val texts =
                    listOf(demo.title) + demo.observations.map { it.description } +
                        demo.interview.flatMap { listOfNotNull(it.question, it.answer) } +
                        listOfNotNull(demo.profile.history.damageNote, demo.profile.history.removalNote)
                for (text in texts) {
                    assertFalse(VerdictLanguage.containsVerdict(text), text)
                    assertFalse('%' in text, text)
                }
            }
        }
    }

    @Test
    fun noDemoCaseCanBeExportedOrImported() =
        runTest {
            val root = Path(SystemTemporaryDirectory, "structlens-demo-${Random.nextLong().toString(16)}")
            val transfer = AssessmentTransfer(EvidencePhotoStore(Path(root, "photos")))

            for (demo in DemoAssessments.all) {
                assertEquals(BundleExportResult.Failed(BundleFailure.DEMO_ASSESSMENT), transfer.export(demo), demo.id)
                assertEquals(
                    BundleImportResult.Failed(BundleFailure.DEMO_ASSESSMENT),
                    transfer.import(AssessmentCodec.encode(demo)),
                    demo.id,
                )
            }
        }

    @Test
    fun theDrawnCasesShowStampsMeasureLinesAndASyntheticInterview() {
        for (language in Language.entries) {
            val drawn = DemoAssessments.all(language).filter { it.planDrawing != null }
            assertTrue(drawn.size >= 2)
            for (demo in drawn) {
                val drawing = assertNotNull(demo.planDrawing)
                val plan = assertNotNull(demo.confirmedPlan)
                assertTrue(demo.isDemo, demo.id)
                assertTrue(drawing.isWithinLimits, demo.id)
                assertTrue(drawing.symbols.isNotEmpty() && drawing.dimensions.any { it.metres != null }, demo.id)
                val interview = assertNotNull(plan.interview, demo.id)
                assertTrue(interview.isComplete && interview.exchanges.size >= 2, demo.id)
                assertEquals(interview, interview.normalized(), demo.id)
                assertEquals(plan, plan.normalized(), demo.id)
                assertNull(demo.planInterview, "nothing is still being asked: ${demo.id}")
                // Every question about a wall points at a wall of the plan, where its stretch is.
                for (question in interview.exchanges.map { it.question }.filter { it.wallIndex != null }) {
                    val wall = plan.proposal.walls[assertNotNull(question.wallIndex)]
                    assertEquals(PlanSegment(wall.a, wall.b), question.wall, question.id)
                }
                val report = buildAssessmentReport(demo, engine.evaluate(demo, language), language)
                val declarations = assertNotNull(report.planDeclarations, demo.id)
                assertEquals(interview.exchanges.map { it.question.text }, declarations.exchanges.map { it.question })
                assertNull(declarations.disagreement, demo.id)
                assertTrue(detectContradictions(demo, language).none { it.id == DECLARED_LENGTHS_DISAGREE_ID }, demo.id)
            }
        }
        // The shop: 8 m typed under the front and 6 m answered for the side agree with a 4 by 3 drawing.
        val shop = assertNotNull(DemoAssessments.all.first { it.id == "demo-open-ground-floor" }.confirmedPlan)
        assertEquals(listOf(8.0, 6.0), shop.declaredLengths.map { it.metres })
        assertEquals(8.0, assertIs<PlanScale.Declared>(shop.scale()).metresPerUnit, 1e-9)
        assertEquals(4, shop.proposal.columns.size)
        assertEquals(
            4,
            shop.interview
                ?.exchanges
                ?.first { it.question.id == "front-columns" }
                ?.count,
        )
        // The slope: the owner did not know the wall's length, and it stays unknown.
        val slope = assertNotNull(DemoAssessments.all.first { it.id == "demo-slope-and-tank" }.confirmedPlan)
        val unknown = assertNotNull(slope.interview?.exchanges?.first { it.question.id == "left-wall" })
        assertTrue(unknown.answer?.isUnknown == true)
        assertEquals(listOf(DeclaredLengthSource.MEASURE_LINE), slope.declaredLengths.map { it.source })
    }

    @Test
    fun aFewCasesHaveAnAppearanceFromTheirOwnPhotosAndTheRestKeepItUnknown() {
        val painted = DemoAssessments.all.filter { it.appearance != null }
        assertTrue(painted.size >= 3)
        assertTrue(DemoAssessments.all.any { it.appearance == null })
        for (demo in painted) {
            val appearance = assertNotNull(demo.appearance)
            assertFalse(appearance.isEmpty, demo.id)
            assertEquals(appearance, appearance.normalized(demo.evidence.mapTo(mutableSetOf()) { it.id }), demo.id)
            // Each leaves something unknown, so the sketch shows its neutral colour somewhere.
            val slots =
                listOf(
                    appearance.wallColour,
                    appearance.roofColour,
                    appearance.doorColour,
                    appearance.windowFrameColour,
                )
            assertTrue(slots.any { it == null }, demo.id)
        }
        for (id in painted.map { it.id }) {
            val both =
                Language.entries.map { language ->
                    DemoAssessments.all(language).first { it.id == id }.appearance
                }
            assertEquals(1, both.toSet().size, id)
        }
    }
}
