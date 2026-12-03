package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.agent.VerdictLanguage
import io.github.jerrycode777.structlens.core.assessment.PlanSketches.block
import io.github.jerrycode777.structlens.core.assessment.PlanSketches.wallAcross
import io.github.jerrycode777.structlens.core.assessment.PlanSketches.wallDown
import io.github.jerrycode777.structlens.core.assessment.PlanSketches.wallsAround
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import io.github.jerrycode777.structlens.core.storage.applyChanges
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlanSketchRuleTest {
    private val engine = StructuralRuleEngine()

    private fun assessment(sketch: PlanSketch?) = BuildingAssessment(id = "a", title = "Home", planSketch = sketch)

    private fun ids(sketch: PlanSketch?): List<String> = PlanSketchRule.evaluate(assessment(sketch)).map { it.id }

    private fun AssessmentFinding.texts(): List<String> =
        listOf(title, description, technicalBasis, recommendedVerification) + hypotheses + limitations +
            missingInformation

    /** A fully walled 8 x 8 square: balanced walls, nothing missing from its outline. */
    private val walledSquare = PlanSketch(block(0..7, 0..7), wallsAround(0..7, 0..7), cellSizeMetres = 1.0)

    /** An 8 x 8 outline with a corner of [columns] x [rows] missing, and no walls. */
    private fun missingCorner(
        columns: Int,
        rows: Int,
    ) = PlanSketch(block(0..7, 0..7) - block(8 - columns..7, 0 until rows))

    // region when nothing fires

    @Test
    fun noSketchAnEmptySketchAndAPlainWalledRectangleProduceNothing() {
        assertTrue(ids(null).isEmpty())
        assertTrue(ids(PlanSketch()).isEmpty())
        assertTrue(ids(walledSquare).isEmpty())
        assertTrue(ids(PlanSketch(block(0..7, 0..7))).isEmpty(), "A rectangle without walls says nothing yet")
    }

    @Test
    fun silenceIsNeverWordedAsAGoodResult() {
        val result = engine.evaluate(assessment(walledSquare))
        val report = buildAssessmentReport(assessment(walledSquare), result)

        assertFalse(result.findings.any { it.ruleId == PlanSketchRule.id })
        assertTrue(result.overallPriority < InspectionPriority.NO_CONCERNING_INDICATORS)
        val everything = result.findings.flatMap { it.texts() } + report.unknowns + report.limitations
        for (word in listOf("regular", "complies", "compliant", "fine", "adequate")) {
            assertFalse(everything.any { word in it.lowercase().split(Regex("[^a-z]+")) }, word)
        }
    }

    @Test
    fun aSketchDrawnInSeveralPiecesProducesNoFindingAndGoesToTheUnknowns() {
        val apart = PlanSketch(block(0..2, 0..5) + block(5..7, 0..5), wallAcross(0, 0..2))

        assertTrue(ids(apart).isEmpty())
        val report = buildAssessmentReport(assessment(apart), engine.evaluate(assessment(apart)))
        assertTrue(report.unknowns.any { "several pieces" in it })
    }

    // endregion

    // region inward corners

    @Test
    fun aMissingCornerCountsFromAQuarterOfThePlanInBothDirections() {
        // 2 of 8 squares is exactly a quarter.
        assertEquals(listOf(PlanSketchRule.INWARD_CORNERS_ID), ids(missingCorner(2, 2)))
        assertEquals(listOf(PlanSketchRule.INWARD_CORNERS_ID), ids(missingCorner(4, 3)))

        // One square of 8 is an eighth: below the threshold in that direction, however long the other.
        assertTrue(ids(missingCorner(1, 1)).isEmpty())
        assertTrue(ids(missingCorner(1, 6)).isEmpty())
        assertTrue(ids(missingCorner(6, 1)).isEmpty())
        assertEquals(0.25, PlanSketchRule.NOTCH_SHARE)
    }

    @Test
    fun aBiteOrACourtyardOfTheSameSizeCountsToo() {
        val bite = PlanSketch(block(0..7, 0..7) - block(3..4, 0..1))
        val courtyard = PlanSketch(block(0..7, 0..7) - block(3..4, 3..4))
        val smallCourtyard = PlanSketch(block(0..7, 0..7) - block(3..3, 3..3))

        assertEquals(listOf(PlanSketchRule.INWARD_CORNERS_ID), ids(bite))
        assertEquals(listOf(PlanSketchRule.INWARD_CORNERS_ID), ids(courtyard))
        assertTrue(ids(smallCourtyard).isEmpty())
    }

    @Test
    fun theFindingStatesTheNumbersItUsed() {
        val finding = PlanSketchRule.evaluate(assessment(missingCorner(4, 2).copy(cellSizeMetres = 1.5))).single()

        assertTrue("6 m along the front by 3 m from front to back" in finding.description, finding.description)
        assertTrue("50% of the width and 25% of the depth" in finding.description)
        assertTrue("1 inward corner" in finding.description)
        assertTrue("a quarter of the plan" in finding.technicalBasis)
        assertTrue("not a limit taken from a building code" in finding.technicalBasis)

        val inSquares = PlanSketchRule.evaluate(assessment(missingCorner(4, 2))).single()
        assertTrue("4 square(s) along the front by 2 square(s)" in inSquares.description)
        assertTrue(inSquares.missingInformation.any { "size of one square" in it })
    }

    // endregion

    // region wall balance

    /** An 8 x 8 square with [along] squares of wall parallel to the front and [across] from front to back. */
    private fun walls(
        along: Int,
        across: Int,
    ): PlanSketch {
        // Split each direction between two opposite edges, so the walls stay centred.
        val horizontal = wallAcross(0, 0 until (along + 1) / 2) + wallAcross(8, 0 until along / 2)
        val vertical = wallDown(0, 0 until (across + 1) / 2) + wallDown(8, 0 until across / 2)
        return PlanSketch(block(0..7, 0..7), horizontal + vertical, cellSizeMetres = 1.0)
    }

    @Test
    fun wallsAreFarFewerInOneDirectionBelowHalfOfTheOther() {
        assertFalse(PlanSketchRule.WALL_BALANCE_ID in ids(walls(along = 8, across = 4)), "Exactly half does not count")
        assertTrue(PlanSketchRule.WALL_BALANCE_ID in ids(walls(along = 8, across = 3)))
        assertTrue(PlanSketchRule.WALL_BALANCE_ID in ids(walls(along = 3, across = 8)))
        assertFalse(PlanSketchRule.WALL_BALANCE_ID in ids(walls(along = 8, across = 5)))
        assertTrue(PlanSketchRule.WALL_BALANCE_ID in ids(walls(along = 8, across = 0)))
        assertEquals(0.5, PlanSketchRule.WALL_BALANCE)
    }

    @Test
    fun theWallBalanceFindingStatesBothLengthsAndTheShare() {
        val finding =
            PlanSketchRule
                .evaluate(assessment(walls(along = 8, across = 2)))
                .single { it.id == PlanSketchRule.WALL_BALANCE_ID }

        assertTrue("8 m of wall along the front and 2 m of wall from front to back" in finding.description)
        assertTrue("25% of the length of the other" in finding.description)
        assertTrue("less than half" in finding.technicalBasis)
    }

    // endregion

    // region wall position

    /**
     * An 8 x 10 plan whose walls along the front are [back] squares on the back edge and [front]
     * squares on the front edge, with both side walls complete.
     */
    private fun frontAndBack(
        back: Int,
        front: Int,
    ) = PlanSketch(
        block(0..7, 0..9),
        wallAcross(0, 0 until back) + wallAcross(10, 0 until front) + wallDown(0, 0..9) + wallDown(8, 0..9),
        cellSizeMetres = 1.0,
    )

    @Test
    fun wallsAreGatheredOnOneSideFromAFifthOfThePlanOffItsMiddle() {
        // 7 squares at the back and 3 at the front: the average is (0 * 7 + 10 * 3) / 10 = 3, which is
        // 2 of 10 away from the middle at 5: exactly a fifth.
        assertEquals(0.2, assertNotNull(readPlan(frontAndBack(7, 3)).offsetOfWallsAlongFront), 1e-9)
        assertTrue(PlanSketchRule.WALL_POSITION_ID in ids(frontAndBack(7, 3)))
        assertTrue(PlanSketchRule.WALL_POSITION_ID in ids(frontAndBack(8, 0)), "An open front")

        // 6 and 4: the average is 4, a tenth away.
        assertFalse(PlanSketchRule.WALL_POSITION_ID in ids(frontAndBack(6, 4)))
        assertFalse(PlanSketchRule.WALL_POSITION_ID in ids(frontAndBack(8, 8)))
        assertEquals(0.2, PlanSketchRule.WALL_OFFSET)
    }

    @Test
    fun theWallPositionFindingNamesTheDirectionAndTheDistance() {
        val finding =
            PlanSketchRule.evaluate(assessment(frontAndBack(8, 0))).single { it.id == PlanSketchRule.WALL_POSITION_ID }

        assertTrue("walls that run along the front sit, on average, 50% of the plan's depth" in finding.description)
        assertFalse("front to back sit" in finding.description)
        assertTrue("a fifth of the plan" in finding.technicalBasis)

        val turned =
            PlanSketchRule
                .evaluate(
                    assessment(
                        frontAndBack(8, 0).copy(front = io.github.jerrycode777.structlens.core.domain.PlanSide.LEFT),
                    ),
                ).single { it.id == PlanSketchRule.WALL_POSITION_ID }
        assertTrue("walls that run from front to back sit, on average, 50% of the plan's width" in turned.description)
    }

    // endregion

    // region structure, wording and storage

    private val everything =
        PlanSketch(block(0..7, 0..7) - block(4..7, 0..3), wallAcross(8, 0..7), cellSizeMetres = 2.0)

    @Test
    fun everyFindingHasTheSameStructureAndSources() {
        val findings = PlanSketchRule.evaluate(assessment(everything))

        assertEquals(
            listOf(
                PlanSketchRule.INWARD_CORNERS_ID,
                PlanSketchRule.WALL_BALANCE_ID,
                PlanSketchRule.WALL_POSITION_ID,
                // Its one wall is on the front: the other sides of the outline have none.
                PlanSketchRule.OPEN_SIDE_ID,
            ),
            findings.map { it.id },
        )
        for (finding in findings) {
            assertEquals(PlanSketchRule.id, finding.ruleId)
            assertEquals(InspectionPriority.FURTHER_INVESTIGATION_REQUIRED, finding.priority)
            assertEquals(ElementType.WHOLE_BUILDING, finding.element)
            assertEquals(setOf(InformationSource.OWNER_DECLARED, InformationSource.RULE_ENGINE), finding.sources)
            assertTrue(finding.limitations.any { "drawn by the owner on a grid" in it && "not a survey" in it })
            assertTrue(finding.limitations.any { "one storey only" in it })
            assertEquals(3, finding.hypotheses.size)
            assertTrue(finding.observationIds.isEmpty() && finding.evidenceIds.isEmpty())
        }
        assertEquals(1, findings.map { it.recommendedVerification }.distinct().size)
        assertTrue(engine.evaluate(assessment(everything)).findings.containsAll(findings))
    }

    @Test
    fun bothLanguagesGiveTheSameFindingsAndNeitherReadsAsAVerdict() {
        val sketches =
            listOf(everything, everything.copy(cellSizeMetres = null), missingCorner(2, 2), frontAndBack(8, 0))
        for (sketch in sketches) {
            val english = PlanSketchRule.evaluate(assessment(sketch), Language.ENGLISH)
            val spanish = PlanSketchRule.evaluate(assessment(sketch), Language.SPANISH)

            assertEquals(english.map { it.id }, spanish.map { it.id })
            english.zip(spanish).forEach { (en, es) ->
                assertEquals(en.priority, es.priority)
                assertEquals(en.sources, es.sources)
                assertEquals(en.texts().size, es.texts().size)
                en.texts().zip(es.texts()).forEach { (a, b) -> assertTrue(a != b && b.isNotBlank(), a) }
                (en.texts() + es.texts()).forEach { assertFalse(VerdictLanguage.containsVerdict(it), it) }
            }
            for (language in Language.entries) {
                val report =
                    buildAssessmentReport(assessment(sketch), engine.evaluate(assessment(sketch), language), language)
                report.unknowns.forEach { assertFalse(VerdictLanguage.containsVerdict(it), it) }
            }
        }
    }

    @Test
    fun aPartialSketchAddsWhatIsMissingToTheReportAndAnEmptyOneAddsNothing() {
        fun unknowns(sketch: PlanSketch?) =
            buildAssessmentReport(assessment(sketch), engine.evaluate(assessment(sketch))).unknowns

        val without = unknowns(null)
        assertEquals(without, unknowns(PlanSketch()))

        val outlineOnly = unknowns(PlanSketch(block(0..3, 0..3))) - without.toSet()
        assertEquals(2, outlineOnly.size)
        assertTrue(outlineOnly.any { "has none drawn" in it })
        assertTrue(outlineOnly.any { "size of one square" in it })

        val openSide =
            unknowns(PlanSketch(block(0..3, 0..3), wallAcross(0, 0..3) + wallDown(0, 0..3), 1.0)) - without.toSet()
        assertTrue(openSide.any { "have no wall drawn are open or were left undrawn" in it })

        assertEquals(without, unknowns(PlanSketch(block(0..3, 0..3), wallsAround(0..3, 0..3), 1.0)))
        assertEquals(
            unknowns(null).size,
            buildAssessmentReport(
                assessment(null),
                engine.evaluate(assessment(null), Language.SPANISH),
                Language.SPANISH,
            ).unknowns.size,
        )
    }

    @Test
    fun theSketchSurvivesStorageAndFilesWrittenBeforeItStillLoad() {
        val drawn = assessment(everything)
        assertEquals(drawn, AssessmentCodec.decodeOrNull(AssessmentCodec.encode(drawn)))

        val plain = assessment(null)
        val current = AssessmentCodec.encode(plain)
        val older = current.replace(Regex(""",\s*"planSketch": null"""), "")
        assertTrue("planSketch" in current)
        assertFalse("planSketch" in older)
        assertEquals(plain, AssessmentCodec.decodeOrNull(older))
        assertNull(assertNotNull(AssessmentCodec.decodeOrNull(older)).planSketch)
    }

    @Test
    fun aModelTurnThatStartedBeforeTheSketchWasSavedDoesNotEraseIt() {
        val before = assessment(null)
        val afterTurn = before.copy(title = "Renamed by the turn")
        val latest = before.copy(planSketch = everything)

        assertEquals(everything, applyChanges(before, afterTurn, latest).planSketch)
    }

    // endregion
}
