package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.agent.VerdictLanguage
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingHistory
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import io.github.jerrycode777.structlens.core.storage.applyProfileForm
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The four criteria built on what the owner knows and a photograph does not show. */
class HistoryRulesTest {
    private val engine = StructuralRuleEngine()

    private val historyRuleIds =
        setOf(NewOrGrowingDamageRule.id, RemovedSupportRule.id, SiteConditionRule.id, AddedLoadRule.id)

    private fun assessment(history: BuildingHistory) =
        BuildingAssessment(
            id = "a1",
            title = "History",
            profile = KNOWN_BUILDING.copy(hasVerticalExpansion = Answer.NO, history = history),
            evidence = fullCoverageEvidence(),
        )

    private fun findings(
        history: BuildingHistory,
        language: Language = Language.ENGLISH,
    ): List<AssessmentFinding> = engine.evaluate(assessment(history), language).findings

    private fun AssessmentFinding.texts(): List<String> =
        listOf(title, description, technicalBasis, recommendedVerification) + hypotheses + limitations +
            missingInformation

    private val high = InspectionPriority.HIGH_INSPECTION_PRIORITY
    private val investigate = InspectionPriority.FURTHER_INVESTIGATION_REQUIRED

    /** Every combination of answers that should produce a finding, with the priority it should have. */
    private val firing: List<Triple<BuildingHistory, String, InspectionPriority>> =
        listOf(
            Triple(BuildingHistory(damageNewOrGrowing = Answer.YES), NewOrGrowingDamageRule.id, high),
            Triple(
                BuildingHistory(damageNewOrGrowing = Answer.YES, damageFollowedAnEvent = Answer.YES),
                NewOrGrowingDamageRule.id,
                high,
            ),
            Triple(
                BuildingHistory(damageNewOrGrowing = Answer.YES, damageFollowedAnEvent = Answer.NO),
                NewOrGrowingDamageRule.id,
                high,
            ),
            Triple(
                BuildingHistory(supportRemovedOrOpened = Answer.YES, somethingAboveTheRemoval = Answer.YES),
                RemovedSupportRule.id,
                high,
            ),
            Triple(BuildingHistory(supportRemovedOrOpened = Answer.YES), RemovedSupportRule.id, investigate),
            Triple(
                BuildingHistory(supportRemovedOrOpened = Answer.YES, somethingAboveTheRemoval = Answer.NO),
                RemovedSupportRule.id,
                investigate,
            ),
            Triple(BuildingHistory(excavationOrLostGroundBeside = Answer.YES), SiteConditionRule.id, high),
            Triple(
                BuildingHistory(excavationOrLostGroundBeside = Answer.YES, onSlopeCutOrFill = Answer.YES),
                SiteConditionRule.id,
                high,
            ),
            Triple(BuildingHistory(onSlopeCutOrFill = Answer.YES), SiteConditionRule.id, investigate),
            Triple(
                BuildingHistory(onSlopeCutOrFill = Answer.YES, excavationOrLostGroundBeside = Answer.NO),
                SiteConditionRule.id,
                investigate,
            ),
            Triple(
                BuildingHistory(heavyLoadAdded = Answer.YES, addedLoadIsOnAnUpperFloor = Answer.YES),
                AddedLoadRule.id,
                high,
            ),
            Triple(BuildingHistory(heavyLoadAdded = Answer.YES), AddedLoadRule.id, investigate),
        )

    @Test
    fun anUnknownHistoryProducesNoFindingAndIsListedAmongTheUnknowns() {
        val unknown = assessment(BuildingHistory())
        val result = engine.evaluate(unknown)
        val report = buildAssessmentReport(unknown, result)

        assertTrue(result.findings.isEmpty())
        assertEquals(InspectionPriority.NO_CONCERNING_INDICATORS, result.overallPriority)
        for (unknownFact in listOf(
            "Whether any damage is new or growing.",
            "Whether a wall, a column or a support was removed, or an opening made later.",
            "Whether the building is on a slope, at the edge of a cut or on filled ground.",
            "Whether there is a recent excavation or lost ground next to the building.",
            "Whether something heavy was added or a floor is now used for storage.",
        )) {
            assertTrue(unknownFact in report.unknowns, unknownFact)
        }
    }

    @Test
    fun answeringNoToEverythingProducesNoFindingAndLeavesNoUnknown() {
        val allNo =
            BuildingHistory(
                damageNewOrGrowing = Answer.NO,
                supportRemovedOrOpened = Answer.NO,
                onSlopeCutOrFill = Answer.NO,
                excavationOrLostGroundBeside = Answer.NO,
                heavyLoadAdded = Answer.NO,
            )
        val report = buildAssessmentReport(assessment(allNo), engine.evaluate(assessment(allNo)))

        assertTrue(findings(allNo).isEmpty())
        // ("heavy rain" is the context question about water, which this history does not answer.)
        val aboutHistory = report.unknowns.filterNot { "heavy rain" in it }
        assertTrue(aboutHistory.none { "damage is new" in it || "removed" in it || "slope" in it || "heavy" in it })
    }

    @Test
    fun aFollowUpAnswerWithoutItsMainAnswerProducesNothing() {
        val orphans =
            BuildingHistory(
                damageFollowedAnEvent = Answer.YES,
                somethingAboveTheRemoval = Answer.YES,
                addedLoadIsOnAnUpperFloor = Answer.YES,
                damageNote = "A note without a question",
            )

        assertTrue(findings(orphans).isEmpty())
        assertTrue(findings(orphans.copy(damageNewOrGrowing = Answer.NO, heavyLoadAdded = Answer.NO)).isEmpty())
    }

    @Test
    fun eachDeclaredFactProducesItsFindingWithItsPriority() {
        for ((history, ruleId, priority) in firing) {
            val finding = findings(history).single()

            assertEquals(ruleId, finding.ruleId, history.toString())
            assertEquals(ruleId, finding.id)
            assertEquals(priority, finding.priority, history.toString())
            assertEquals(setOf(InformationSource.OWNER_DECLARED, InformationSource.RULE_ENGINE), finding.sources)
            assertTrue(finding.hypotheses.size > 1)
            assertTrue(finding.missingInformation.isNotEmpty())
            assertTrue(finding.limitations.any { "Nobody observed or verified it" in it })
            assertTrue("engineer" in finding.recommendedVerification)
            assertTrue(finding.observationIds.isEmpty() && finding.evidenceIds.isEmpty())
        }
        assertEquals(historyRuleIds, firing.mapTo(mutableSetOf()) { it.second })
    }

    @Test
    fun aHeavyLoadDeclaredToBeOnTheGroundProducesNoFinding() {
        assertTrue(
            findings(BuildingHistory(heavyLoadAdded = Answer.YES, addedLoadIsOnAnUpperFloor = Answer.NO)).isEmpty(),
        )
    }

    @Test
    fun theTextFollowsTheFollowUpAnswer() {
        fun damage(event: Answer) =
            findings(BuildingHistory(damageNewOrGrowing = Answer.YES, damageFollowedAnEvent = event)).single()

        assertTrue("after an event" in damage(Answer.YES).title)
        assertTrue("new or growing" in damage(Answer.UNKNOWN).title)
        assertTrue("did not follow any particular event" in damage(Answer.NO).description)
        assertTrue(damage(Answer.UNKNOWN).missingInformation.any { "followed a particular event" in it })
        assertTrue(damage(Answer.YES).missingInformation.none { "followed a particular event" in it })

        fun removal(above: Answer) =
            findings(BuildingHistory(supportRemovedOrOpened = Answer.YES, somethingAboveTheRemoval = above)).single()

        assertTrue("There is a floor or a roof above" in removal(Answer.YES).description)
        assertTrue("nothing is built above" in removal(Answer.NO).description)
        assertTrue(removal(Answer.UNKNOWN).missingInformation.any { it == "What is above that place." })

        val slopeOnly = findings(BuildingHistory(onSlopeCutOrFill = Answer.YES)).single()
        val excavation = findings(BuildingHistory(excavationOrLostGroundBeside = Answer.YES)).single()
        assertTrue("slope" in slopeOnly.title && "Excavation" in excavation.title)
        assertNotEquals(slopeOnly.hypotheses, excavation.hypotheses)
        assertTrue(slopeOnly.missingInformation.any { "recent excavation" in it })
        assertEquals(ElementType.FOUNDATION, excavation.element)
    }

    @Test
    fun theOwnersNoteIsShownAsTheOwnersWordsAndOnlyWhenThereIsOne() {
        val withNote =
            BuildingHistory(
                supportRemovedOrOpened = Answer.YES,
                removalNote = "  Wall taken out for the garage in 2019  ",
            )

        assertTrue("Owner's note: “Wall taken out for the garage in 2019”" in findings(withNote).single().description)
        assertTrue(
            "Nota del propietario: «Wall taken out for the garage in 2019»" in
                findings(withNote, Language.SPANISH).single().description,
        )
        assertFalse("Owner's note" in findings(withNote.copy(removalNote = "   ")).single().description)
        assertFalse("Owner's note" in findings(withNote.copy(removalNote = null)).single().description)
    }

    @Test
    fun noFindingSendsTheOwnerToLookCloser() {
        val forbidden =
            listOf("take a closer", "look closer", "go and look", "inspect it yourself", "acércate", "mira de cerca")
        val texts = firing.flatMap { (history) -> Language.entries.flatMap { findings(history, it).single().texts() } }

        for (text in texts) {
            assertTrue(forbidden.none { it in text.lowercase() }, text)
        }
        val excavation = findings(BuildingHistory(excavationOrLostGroundBeside = Answer.YES)).single()
        val slope = findings(BuildingHistory(onSlopeCutOrFill = Answer.YES)).single()
        assertTrue("Keep away from the edge" in excavation.recommendedVerification)
        assertTrue("Do not go to the edge" in slope.recommendedVerification)
    }

    @Test
    fun bothLanguagesGiveTheSameFindingsAndNeitherReadsAsAVerdict() {
        for ((history) in firing) {
            val english = findings(history, Language.ENGLISH).single()
            val spanish = findings(history, Language.SPANISH).single()

            assertEquals(english.id, spanish.id)
            assertEquals(english.priority, spanish.priority)
            assertEquals(english.sources, spanish.sources)
            assertEquals(english.element, spanish.element)
            val englishTexts = english.texts()
            val spanishTexts = spanish.texts()
            assertEquals(englishTexts.size, spanishTexts.size, history.toString())
            englishTexts.zip(spanishTexts).forEach { (en, es) -> assertTrue(en != es && es.isNotBlank(), en) }
            (englishTexts + spanishTexts).forEach { assertFalse(VerdictLanguage.containsVerdict(it), it) }
        }
        val unknown = assessment(BuildingHistory())
        val spanishReport = buildAssessmentReport(unknown, engine.evaluate(unknown, Language.SPANISH), Language.SPANISH)
        spanishReport.unknowns.forEach { assertFalse(VerdictLanguage.containsVerdict(it), it) }
        assertEquals(
            buildAssessmentReport(unknown, engine.evaluate(unknown)).unknowns.size,
            spanishReport.unknowns.size,
        )
    }

    @Test
    fun aDeclaredNewDamageDoesNotReplaceOrWeakenTheImmediateDangerPath() {
        val growingFast =
            StructuralObservation(
                id = "o-growing",
                indicator = StructuralIndicator.RAPIDLY_GROWING_CRACKS,
                element = ElementType.WALL,
                description = "Cracks that grow by the day.",
                source = InformationSource.OWNER_DECLARED,
                confidence = EvidenceConfidence.MEDIUM,
            )
        val declared = assessment(BuildingHistory(damageNewOrGrowing = Answer.YES))
        val both = declared.copy(observations = listOf(growingFast))

        // The declaration alone is a high priority and does not suspend the inspection.
        assertEquals(high, engine.evaluate(declared).overallPriority)
        assertFalse(inspectionPlanFor(declared).isSuspendedForSafety)

        // With rapidly growing cracks reported, the interrupt still wins and both findings are kept.
        val result = engine.evaluate(both)
        assertTrue(result.requiresSafetyInterrupt)
        assertEquals(ImmediateDangerRule.id, result.findings.first().ruleId)
        assertTrue(result.findings.any { it.ruleId == NewOrGrowingDamageRule.id })
        assertTrue(inspectionPlanFor(both).isSuspendedForSafety)
    }

    @Test
    fun historySurvivesTheFileFormatAndOldFilesLoadWithEverythingUnknown() {
        val original =
            assessment(
                BuildingHistory(
                    damageNewOrGrowing = Answer.YES,
                    damageFollowedAnEvent = Answer.NO,
                    damageNote = "Crack over the door since March",
                    supportRemovedOrOpened = Answer.NO,
                    onSlopeCutOrFill = Answer.YES,
                    heavyLoadAdded = Answer.YES,
                    addedLoadIsOnAnUpperFloor = Answer.YES,
                ),
            )

        assertEquals(original, AssessmentCodec.decodeOrNull(AssessmentCodec.encode(original)))

        val writtenBeforeTheQuestionsExisted =
            """
            {"formatVersion": 1, "assessment": {"id": "old", "title": "Old file",
             "profile": {"storeys": 2, "primaryMaterial": "CONFINED_MASONRY", "hasVerticalExpansion": "NO"}}}
            """.trimIndent()
        val old = assertNotNull(AssessmentCodec.decodeOrNull(writtenBeforeTheQuestionsExisted))
        assertEquals(BuildingHistory(), old.profile.history)
        assertTrue(engine.evaluate(old).findings.none { it.ruleId in historyRuleIds })
    }

    @Test
    fun normalisingClearsWhatBelongsToAQuestionThatNoLongerApplies() {
        val answeredThenChanged =
            BuildingHistory(
                damageNewOrGrowing = Answer.NO,
                damageFollowedAnEvent = Answer.YES,
                damageNote = "left over",
                supportRemovedOrOpened = Answer.YES,
                somethingAboveTheRemoval = Answer.YES,
                removalNote = "  " + "x".repeat(300),
                heavyLoadAdded = Answer.UNKNOWN,
                addedLoadIsOnAnUpperFloor = Answer.YES,
            )

        val normalized = answeredThenChanged.normalized()

        assertEquals(Answer.UNKNOWN, normalized.damageFollowedAnEvent)
        assertEquals(null, normalized.damageNote)
        assertEquals(Answer.YES, normalized.somethingAboveTheRemoval)
        assertEquals(BuildingHistory.MAX_NOTE_LENGTH, normalized.removalNote?.length)
        assertEquals(Answer.UNKNOWN, normalized.addedLoadIsOnAnUpperFloor)
        assertEquals(BuildingHistory(), BuildingHistory().normalized())
    }

    @Test
    fun theProfileFormCarriesTheHistoryOntoTheStoredAssessment() {
        val opened = assessment(BuildingHistory())
        val form = opened.copy(profile = opened.profile.copy(history = BuildingHistory(heavyLoadAdded = Answer.YES)))
        val latest = opened.copy(profile = opened.profile.copy(hasFoundationInformation = Answer.NO))

        val saved = applyProfileForm(opened, form, latest)

        assertEquals(Answer.YES, saved.profile.history.heavyLoadAdded)
        assertEquals(Answer.NO, saved.profile.hasFoundationInformation)
    }
}
