package io.github.jerrycode777.structlens.features.path

import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AppearanceColour
import io.github.jerrycode777.structlens.core.domain.AppearanceFinish
import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingLocation
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.Countries
import io.github.jerrycode777.structlens.core.domain.DrawingSheet
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.PhotoScopeIssue
import io.github.jerrycode777.structlens.core.domain.PlanCell
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.WallFinish
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AssessmentPathTest {
    private val engine = StructuralRuleEngine()
    private val empty = BuildingAssessment(id = "a-1", title = "")
    private val facade = Evidence("p-1", ElementType.FACADE, "a-1/p-1.jpg", EvidenceQuality.SUFFICIENT)
    private val knownProfile = BuildingProfile(primaryMaterial = ConstructionMaterial.ADOBE, storeys = 1)

    private fun pathOf(
        assessment: BuildingAssessment,
        visited: Set<PathStepId> = emptySet(),
    ) = assessmentPath(assessment, engine.evaluate(assessment), visited)

    private fun List<PathStep>.states() = associate { it.id to it.state }

    @Test
    fun theStepsAlwaysComeInTheSameOrder() {
        assertEquals(PathStepId.entries, pathOf(empty).map { it.id })
        assertEquals(listOf(1, 2, 3, 4, 5, 6), pathOf(empty).map { it.number })
    }

    @Test
    fun aNewAssessmentStartsAtTheDrawing() {
        val path = pathOf(empty)

        assertEquals(
            mapOf(
                PathStepId.FLOOR_PLAN to StepState.NEXT,
                PathStepId.MODEL to StepState.OPTIONAL,
                PathStepId.PHOTOS to StepState.TODO,
                PathStepId.DETAILS to StepState.TODO,
                PathStepId.FINDINGS to StepState.TODO,
                PathStepId.REPORT to StepState.TODO,
            ),
            path.states(),
        )
        assertEquals(PathStepId.FLOOR_PLAN, path.stepToContinue.id)
        // Material, storeys, the place and three yes-or-no questions.
        assertEquals(StepReason.Answers(missing = 6, basicsKnown = false), path[3].reason)
    }

    @Test
    fun afterAFirstPhotoTheDetailsAreNextAndThePhotosSayHowManyAreLeft() {
        val path = pathOf(empty.copy(evidence = listOf(facade)))

        assertEquals(StepState.DONE, path[2].state)
        assertEquals(StepState.NEXT, path[3].state)
        val photos = path[2].reason as StepReason.Photos
        assertEquals(1, photos.taken)
        assertTrue(photos.planned > photos.taken, "One photo is not the whole plan")
    }

    @Test
    fun aPhotoThatDoesNotShowTheBuildingDoesNotCompleteThePhotos() {
        val bridge = facade.copy(quality = EvidenceQuality.INSUFFICIENT, scopeIssue = PhotoScopeIssue.NOT_A_BUILDING)

        val path = pathOf(empty.copy(evidence = listOf(bridge)))

        assertEquals(StepState.NEXT, path[0].state)
        assertEquals(StepState.TODO, path[2].state)
        assertEquals(0, (path[2].reason as StepReason.Photos).taken)
    }

    @Test
    fun withPhotosAndTheTwoFactsTheFindingsAreNextAndTheReasonCountsThem() {
        val assessment = empty.copy(evidence = listOf(facade), profile = knownProfile)

        val path = pathOf(assessment)

        assertEquals(StepState.NEXT, path[4].state)
        assertEquals(StepReason.ThingsToReview(engine.evaluate(assessment).findings.size), path[4].reason)
        // The other basic questions are still open, and the reason says so without holding the path.
        assertEquals(StepState.DONE, path[3].state)
        // Done, and what is left is marked as optional so the two do not contradict each other.
        assertEquals(StepReason.Answers(missing = 4, basicsKnown = true), path[3].reason)
    }

    @Test
    fun thePlaceIsOneOfTheAnswersTheDetailsCount() {
        val assessment = empty.copy(evidence = listOf(facade), profile = knownProfile)
        val placed = knownProfile.withPlace(BuildingLocation(countryCode = Countries.PERU_CODE, countryName = "Peru"))

        val without = pathOf(assessment)[3].reason as StepReason.Answers
        val with = pathOf(assessment.copy(profile = placed))[3].reason as StepReason.Answers

        assertEquals(without.missing - 1, with.missing)
    }

    @Test
    fun theFloorPlanIsOptionalUntilDrawnAndNeverTheNextStep() {
        val assessment = empty.copy(evidence = listOf(facade), profile = knownProfile)
        val drawn = assessment.copy(planSketch = PlanSketch(cells = setOf(PlanCell(1, 1))))

        assertEquals(StepState.OPTIONAL, pathOf(assessment)[0].state)
        assertEquals(StepReason.FloorPlan(drawn = false), pathOf(assessment)[0].reason)
        assertEquals(StepState.DONE, pathOf(drawn)[0].state)
        // An empty grid is not a plan.
        assertEquals(StepState.OPTIONAL, pathOf(assessment.copy(planSketch = PlanSketch()))[0].state)
    }

    @Test
    fun aFreehandDrawingCompletesTheOptionalStepAndIsSaidNotToBeInterpretedYet() {
        val stroke = PlanStroke(points = listOf(PlanPoint(0.0, 0.0), PlanPoint(1.0, 0.0)))
        val drawn = empty.copy(planDrawing = PlanDrawing(strokes = listOf(stroke)))

        val step = pathOf(drawn)[0]

        assertEquals(StepState.DONE, step.state)
        assertEquals(true, (step.reason as StepReason.FloorPlan).startedOnly)
    }

    @Test
    fun sheetsOfDrawingsAlsoCompleteTheOptionalStepAndDeclaredDrawingsAreAskedFor() {
        val assessment = empty.copy(profile = knownProfile.copy(hasStructuralDrawings = Answer.YES))
        val sheet = DrawingSheet(id = "s-1", uri = "a-1/s-1.jpg")

        val declared = pathOf(assessment)[0]
        val attached = pathOf(assessment.copy(drawings = listOf(sheet)))[0]

        assertEquals(StepState.NEXT, declared.state)
        assertEquals(StepReason.FloorPlan(drawn = false, sheets = 0, drawingsDeclared = true), declared.reason)
        assertEquals(StepState.DONE, attached.state)
        assertEquals(StepReason.FloorPlan(drawn = false, sheets = 1, drawingsDeclared = true), attached.reason)
    }

    @Test
    fun theDrawingComesFirstAndIsTheStepToDoUntilThereIsADrawingOrAPhoto() {
        val path = pathOf(empty)

        assertEquals(
            listOf(
                PathStepId.FLOOR_PLAN,
                PathStepId.MODEL,
                PathStepId.PHOTOS,
                PathStepId.DETAILS,
                PathStepId.FINDINGS,
                PathStepId.REPORT,
            ),
            path.map { it.id },
        )
        assertEquals(StepState.NEXT, path[0].state)
        assertEquals(StepState.OPTIONAL, path[1].state)
        assertEquals(StepReason.Model(coloured = false), path[1].reason)
        assertEquals(PathStepId.FLOOR_PLAN, path.stepToContinue.id)
        // A home that already has a photo does not need a drawing: it is optional and photos lead on.
        val photographed = pathOf(empty.copy(evidence = listOf(facade)))
        assertEquals(StepState.OPTIONAL, photographed[0].state)
        assertEquals(PathStepId.DETAILS, photographed.stepToContinue.id)
        // Once drawn, the photos are next.
        val stroke = PlanStroke(points = listOf(PlanPoint(0.0, 0.0), PlanPoint(1.0, 0.0)))
        val drawn = pathOf(empty.copy(planDrawing = PlanDrawing(strokes = listOf(stroke))))
        assertEquals(StepState.DONE, drawn[0].state)
        assertEquals(PathStepId.PHOTOS, drawn.stepToContinue.id)
        // The model is done once it has been looked at.
        assertEquals(StepState.DONE, pathOf(empty, setOf(PathStepId.MODEL))[1].state)
    }

    @Test
    fun theModelIsSaidToBeColouredOnlyWhenAPhotoGaveItAColour() {
        val chosen = BuildingAppearance(roofColour = AppearanceColour.chosenByOwner(0x884422))
        val seen = chosen.copy(wallColour = AppearanceColour.seenInPhoto(0xB5533C, "e-1"))

        assertEquals(StepReason.Model(coloured = false), pathOf(empty)[1].reason)
        assertEquals(StepReason.Model(coloured = false), pathOf(empty.copy(appearance = chosen))[1].reason)
        assertEquals(StepReason.Model(coloured = true), pathOf(empty.copy(appearance = seen))[1].reason)
        val finish =
            BuildingAppearance(
                storeyWallFinishes =
                    mapOf(2 to AppearanceFinish.seenInPhoto(WallFinish.PLASTERED, "e-1")),
            )
        assertEquals(true, finish.hasPhotoColours)
    }

    @Test
    fun anExampleWithAConfirmedPlanHasItsModelDoneWithoutBeingOpened() {
        val example = DemoAssessments.unverifiedExpansion(Language.ENGLISH)

        assertEquals(StepState.DONE, pathOf(example)[1].state)
        // An example without a plan has nothing to show for it yet, like anyone's.
        assertEquals(StepState.OPTIONAL, pathOf(example.copy(confirmedPlan = null))[1].state)
    }

    @Test
    fun theStepsKeepTheNamesThatAreStoredForWhatWasOpened() {
        assertEquals(
            setOf("FLOOR_PLAN", "MODEL", "PHOTOS", "DETAILS", "FINDINGS", "REPORT"),
            PathStepId.entries.map { it.name }.toSet(),
        )
    }

    @Test
    fun onceTheFindingsAndTheReportWereOpenedEverythingIsDoneAndTheReportIsWhereToContinue() {
        val assessment =
            empty.copy(
                evidence = listOf(facade),
                profile = knownProfile.copy(hasOpenGroundFloor = Answer.NO),
            )

        val afterFindings = pathOf(assessment, setOf(PathStepId.FINDINGS))
        val finished = pathOf(assessment, setOf(PathStepId.FINDINGS, PathStepId.REPORT))

        assertEquals(StepState.NEXT, afterFindings[5].state)
        assertEquals(0, finished.count { it.state == StepState.NEXT })
        assertEquals(PathStepId.REPORT, finished.stepToContinue.id)
    }

    @Test
    fun withoutAPhotoOpeningTheFindingsAndTheReportDoesNotCompleteThem() {
        val everythingOpened = setOf(PathStepId.FINDINGS, PathStepId.REPORT)

        val path = pathOf(empty.copy(profile = knownProfile), everythingOpened)

        // With neither a drawing nor a photo the drawing is where to start, and nothing later is done.
        assertEquals(StepState.NEXT, path[0].state)
        assertEquals(StepState.TODO, path[2].state)
        assertEquals(StepState.TODO, path[4].state)
        assertEquals(StepState.TODO, path[5].state)
        assertEquals(PathStepId.FLOOR_PLAN, path.stepToContinue.id)
    }

    @Test
    fun exactlyOneStepIsNextUntilEverythingRequiredIsDone() {
        val stages =
            listOf(
                empty,
                empty.copy(evidence = listOf(facade)),
                empty.copy(profile = knownProfile),
                empty.copy(evidence = listOf(facade), profile = knownProfile),
            )

        stages.forEach { assessment ->
            assertEquals(1, pathOf(assessment).count { it.state == StepState.NEXT }, assessment.toString())
        }
    }

    @Test
    fun everyExampleCaseHasAPathWithOneNextStep() {
        DemoAssessments.all.forEach { demo ->
            val path = pathOf(demo)

            assertEquals(PathStepId.entries, path.map { it.id }, demo.title)
            assertEquals(1, path.count { it.state == StepState.NEXT }, demo.title)
        }
    }

    @Test
    fun theStepsKnowTheirNeighbours() {
        assertEquals(PathStepId.MODEL, PathStepId.FLOOR_PLAN.following())
        assertEquals(PathStepId.PHOTOS, PathStepId.MODEL.following())
        assertEquals(PathStepId.DETAILS, PathStepId.PHOTOS.following())
        assertEquals(null, PathStepId.REPORT.following())
        assertEquals(null, PathStepId.FLOOR_PLAN.preceding())
        assertEquals(PathStepId.FINDINGS, PathStepId.REPORT.preceding())
    }
}
