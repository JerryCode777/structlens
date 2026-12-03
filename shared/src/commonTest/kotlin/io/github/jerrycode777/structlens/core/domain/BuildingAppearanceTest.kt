package io.github.jerrycode777.structlens.core.domain

import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.assessment.buildAssessmentReport
import io.github.jerrycode777.structlens.core.assessment.detectContradictions
import io.github.jerrycode777.structlens.core.assessment.inspectionPlanFor
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import io.github.jerrycode777.structlens.core.storage.applyChanges
import io.github.jerrycode777.structlens.core.storage.withoutEvidence
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the building looks like: its slots, their sources, and that it stays cosmetic. */
class BuildingAppearanceTest {
    private fun photo(id: String) = Evidence(id = id, uri = "a/$id.jpg", subject = ElementType.WALL)

    private val brick = 0xB5533C
    private val grey = 0x8A8F94

    private val appearance =
        BuildingAppearance(
            wallColour = AppearanceColour.seenInPhoto(brick, "front"),
            roofColour = AppearanceColour.chosenByOwner(grey),
            doorColour = AppearanceColour.seenInPhoto(0x5B3A1E, "door"),
            wallFinish = AppearanceFinish.seenInPhoto(WallFinish.PLASTERED, "front"),
            storeyWallFinishes = mapOf(2 to AppearanceFinish.chosenByOwner(WallFinish.EXPOSED_BRICK)),
            storeyWallColours = mapOf(2 to AppearanceColour.seenInPhoto(brick, "door")),
        )

    private val assessment =
        BuildingAssessment(
            id = "a",
            title = "Painted",
            evidence = listOf(photo("front"), photo("door")),
            appearance = appearance,
        )

    @Test
    fun aColourIsValidOnlyInRangeAndWithItsSourceToldInFull() {
        assertTrue(AppearanceColour.chosenByOwner(0x000000).isValid)
        assertTrue(AppearanceColour.chosenByOwner(AppearanceColour.MAX_RGB).isValid)
        assertTrue(AppearanceColour.seenInPhoto(brick, "front").isValid)

        val refused =
            mapOf(
                "negative" to AppearanceColour.chosenByOwner(-1),
                "with transparency" to AppearanceColour.chosenByOwner(0x7F000000),
                "a model without a photo" to AppearanceColour(brick, InformationSource.AI_VISUAL_ANALYSIS),
                "a model with a blank photo" to AppearanceColour(brick, InformationSource.AI_VISUAL_ANALYSIS, " "),
                "the owner with a photo" to AppearanceColour(brick, InformationSource.OWNER_DECLARED, "front"),
                "an inference" to AppearanceColour(brick, InformationSource.AI_INFERENCE, "front"),
                "the rule engine" to AppearanceColour(brick, InformationSource.RULE_ENGINE),
            )
        refused.forEach { (why, colour) -> assertFalse(colour.isValid, why) }
        assertFalse(AppearanceFinish(WallFinish.PAINTED, InformationSource.AI_INFERENCE).isValid)
    }

    @Test
    fun unknownStaysUnknownAndAStoreyFallsBackToTheBuilding() {
        val nothing = BuildingAppearance()
        assertTrue(nothing.isEmpty)
        assertNull(nothing.wallColourOf(1))
        assertNull(nothing.wallFinishOf(1))
        assertNull(nothing.roofColour)

        assertEquals(WallFinish.PLASTERED, appearance.wallFinishOf(1)?.finish)
        assertEquals(WallFinish.EXPOSED_BRICK, appearance.wallFinishOf(2)?.finish)
        assertEquals(InformationSource.OWNER_DECLARED, appearance.wallFinishOf(2)?.source)
        assertEquals("front", appearance.wallColourOf(1)?.evidenceId)
        assertNull(appearance.windowFrameColour)
    }

    @Test
    fun normalisingEmptiesEverySlotThatIsNotValid() {
        val foreign =
            appearance.copy(
                roofColour = AppearanceColour.chosenByOwner(0x1000000),
                windowFrameColour = AppearanceColour(grey, InformationSource.RULE_ENGINE),
                storeyWallColours =
                    mapOf(
                        0 to AppearanceColour.chosenByOwner(grey),
                        2 to AppearanceColour.chosenByOwner(grey),
                    ),
                storeyWallFinishes = mapOf(99 to AppearanceFinish.chosenByOwner(WallFinish.PAINTED)),
            )

        val kept = foreign.normalized(setOf("front"))

        assertEquals(appearance.wallColour, kept.wallColour)
        assertNull(kept.roofColour)
        assertNull(kept.windowFrameColour)
        // "door" is not a photo of this assessment.
        assertNull(kept.doorColour)
        assertEquals(mapOf(2 to AppearanceColour.chosenByOwner(grey)), kept.storeyWallColours)
        assertEquals(emptyMap(), kept.storeyWallFinishes)
        assertEquals(appearance, appearance.normalized())
    }

    @Test
    fun itIsStoredAndReadBackAndOldFilesLoadWithoutIt() {
        val text = AssessmentCodec.encode(assessment)
        assertEquals(assessment, AssessmentCodec.decodeOrNull(text))

        val old =
            AssessmentCodec
                .encode(
                    assessment.copy(appearance = null),
                ).replace(Regex(""",\s*"appearance"\s*:\s*null"""), "")
        assertFalse("appearance" in old)
        assertNull(assertNotNull(AssessmentCodec.decodeOrNull(old)).appearance)
    }

    @Test
    fun removingAPhotoRemovesWhatWasTakenFromItAndKeepsWhatTheOwnerPicked() {
        val without = assertNotNull(assessment.withoutEvidence("front").appearance)

        assertNull(without.wallColour)
        assertNull(without.wallFinish)
        assertEquals(appearance.roofColour, without.roofColour)
        assertEquals(appearance.doorColour, without.doorColour)
        assertEquals(appearance.storeyWallFinishes, without.storeyWallFinishes)

        val onlyFromPhoto = assessment.copy(appearance = BuildingAppearance(wallColour = appearance.wallColour))
        assertNull(onlyFromPhoto.withoutEvidence("front").appearance)
    }

    @Test
    fun aLateWriterCarriesOnlyTheSlotsItChanged() {
        val before = assessment.copy(appearance = null)
        // A model turn proposes the wall and the second storey from the photos...
        val turn =
            before.copy(
                appearance =
                    BuildingAppearance(
                        wallColour = appearance.wallColour,
                        doorColour = appearance.doorColour,
                        storeyWallColours = appearance.storeyWallColours,
                    ),
            )
        // ...while the owner picked a roof colour and deleted the door photo.
        val picked = BuildingAppearance(roofColour = appearance.roofColour)
        val latest = before.copy(evidence = listOf(photo("front")), appearance = picked)

        val merged = assertNotNull(applyChanges(before, turn, latest).appearance)

        assertEquals(appearance.wallColour, merged.wallColour)
        assertEquals(appearance.roofColour, merged.roofColour)
        assertNull(merged.doorColour, "the photo it came from is gone")
        assertEquals(emptyMap(), merged.storeyWallColours)

        // A writer that did not touch the appearance leaves the stored one alone.
        assertEquals(picked, applyChanges(before, before.copy(title = "Renamed"), latest).appearance)
        // Clearing a slot is a change too.
        val cleared = applyChanges(latest, latest.copy(appearance = null), latest.copy(appearance = merged))
        assertEquals(appearance.wallColour, cleared.appearance?.wallColour)
        assertNull(cleared.appearance?.roofColour)
    }

    @Test
    fun whatTheOwnerPickedMeanwhileIsNotUndoneByALateWriterThatIsNotTheOwner() {
        val before = BuildingAssessment(id = "a", title = "Home", evidence = listOf(photo("front")))
        val seen = AppearanceColour.seenInPhoto(brick, "front")
        val finish = AppearanceFinish.seenInPhoto(WallFinish.PLASTERED, "front")
        // A model turn that began on an assessment without colours names the walls, the roof and storey 2...
        val turn =
            before.copy(
                appearance =
                    BuildingAppearance(
                        wallColour = seen,
                        roofColour = seen,
                        wallFinish = finish,
                        storeyWallColours = mapOf(2 to seen),
                    ),
            )
        // ...while the owner picked the walls and storey 2 by hand.
        val owners = AppearanceColour.chosenByOwner(grey)
        val latest =
            before.copy(
                appearance =
                    BuildingAppearance(
                        wallColour = owners,
                        storeyWallColours =
                            mapOf(2 to owners),
                    ),
            )

        val merged = assertNotNull(applyChanges(before, turn, latest).appearance)

        assertEquals(owners, merged.wallColour, "the owner's choice stays")
        assertEquals(owners, merged.storeyWallColours[2])
        assertEquals(seen, merged.roofColour, "what the owner did not pick comes from the photo")
        assertEquals(finish, merged.wallFinish)

        // A late removal of what a photo showed does not take the owner's colour with it.
        val removal = applyChanges(turn, turn.copy(appearance = null), latest)
        assertEquals(owners, removal.appearance?.wallColour)
        // The owner changing or clearing their own choice is carried as before.
        val repainted = AppearanceColour.chosenByOwner(brick)
        val again = applyChanges(latest, latest.copy(appearance = BuildingAppearance(wallColour = repainted)), latest)
        assertEquals(repainted, again.appearance?.wallColour)
        assertNull(again.appearance?.storeyWallColours?.get(2), "cleared by the owner")
    }

    @Test
    fun aLateWriterCarriesTheDrawingTheInterviewAndTheConfirmedPlanItChanged() {
        val ink = PlanStroke(listOf(PlanPoint(0.0, 0.0), PlanPoint(4.0, 0.0), PlanPoint(4.0, 2.0), PlanPoint(0.0, 2.0)))
        val drawing = PlanDrawing(listOf(ink))
        val outline = listOf(PlanPoint(0.0, 0.0), PlanPoint(1.0, 0.0), PlanPoint(1.0, 0.5), PlanPoint(0.0, 0.5))
        val question = PlanQuestion("columns", "How many columns?", PlanQuestionKind.COUNT)
        val asked = assertNotNull(PlanInterview().asking(question))
        val before = BuildingAssessment(id = "a", title = "Drawn", planDrawing = drawing)

        // A model turn asks a question; the owner renamed the assessment meanwhile.
        val asking = applyChanges(before, before.copy(planInterview = asked), before.copy(title = "Home"))
        assertEquals(asked, asking.planInterview)
        assertEquals("Home", asking.title)
        assertEquals(drawing, asking.planDrawing)

        // Confirming moves the interview into the plan and clears it.
        val plan =
            assertNotNull(confirmedPlanOf(drawing, PlanProposal(outline = outline), PlanProposer.AI_INFERENCE, asked))
        val confirmed = applyChanges(asking, asking.copy(confirmedPlan = plan, planInterview = null), asking)
        assertEquals(plan, confirmed.confirmedPlan)
        assertNull(confirmed.planInterview)

        // A writer that started before the owner redrew does not bring the old ink back.
        val redrawn = before.copy(planDrawing = drawing.copy(frontMarker = PlanPoint(2.0, 3.0)))
        assertEquals(redrawn.planDrawing, applyChanges(before, before.copy(title = "Late"), redrawn).planDrawing)
    }

    @Test
    fun nothingTheEngineSaysDependsOnTheAppearance() {
        val engine = StructuralRuleEngine()
        val loud =
            BuildingAppearance(
                wallColour = AppearanceColour.chosenByOwner(0xFF00FF),
                roofColour = AppearanceColour.chosenByOwner(0x00FF00),
                doorColour = AppearanceColour.chosenByOwner(0x0000FF),
                windowFrameColour = AppearanceColour.chosenByOwner(0xFFFF00),
                wallFinish = AppearanceFinish.chosenByOwner(WallFinish.EXPOSED_BRICK),
                storeyWallColours = mapOf(1 to AppearanceColour.chosenByOwner(0x123456)),
                storeyWallFinishes = mapOf(1 to AppearanceFinish.chosenByOwner(WallFinish.PAINTED)),
            )
        for (language in Language.entries) {
            for (case in DemoAssessments.all(language)) {
                val plain = case.copy(appearance = null)
                val painted = case.copy(appearance = loud)
                val result = engine.evaluate(plain, language)
                assertEquals(result, engine.evaluate(painted, language), case.id)
                assertEquals(detectContradictions(plain, language), detectContradictions(painted, language), case.id)
                assertEquals(inspectionPlanFor(plain, language), inspectionPlanFor(painted, language), case.id)
                assertEquals(
                    buildAssessmentReport(plain, result, language),
                    buildAssessmentReport(painted, result, language),
                    case.id,
                )
            }
        }
    }
}
