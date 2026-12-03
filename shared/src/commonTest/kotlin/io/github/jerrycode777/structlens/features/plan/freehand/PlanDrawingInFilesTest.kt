package io.github.jerrycode777.structlens.features.plan.freehand

import io.github.jerrycode777.structlens.core.bundle.AssessmentBundleCodec
import io.github.jerrycode777.structlens.core.bundle.BundleDecodeResult
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.confirmedPlanOf
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.drawing
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.proposal
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/**
 * A real drawing is the best test fixture for the tidy and for a model. This pins down where the
 * ink is inside the file that "Save assessment file" writes, so a drawing made on a device can be
 * taken out of that file and used in a test.
 */
class PlanDrawingInFilesTest {
    private val assessment =
        BuildingAssessment(
            id = "a",
            title = "Home",
            planDrawing = drawing,
            confirmedPlan = confirmedPlanOf(drawing, proposal, PlanProposer.LOCAL_TIDY),
        )

    @Test
    fun theSavedAssessmentFileCarriesTheInkAtAssessmentPlanDrawing() {
        val text = assertNotNull(AssessmentBundleCodec.encode(assessment, photos = emptyMap()))

        val root = Json.parseToJsonElement(text).jsonObject
        val ink =
            root
                .getValue("assessment")
                .jsonObject
                .getValue("planDrawing")
                .jsonObject
        val firstStroke =
            ink
                .getValue("strokes")
                .jsonArray
                .first()
                .jsonObject
        assertEquals("PEN", firstStroke.getValue("tool").jsonPrimitive.content)
        val firstPoint =
            firstStroke
                .getValue("points")
                .jsonArray
                .first()
                .jsonObject
        assertEquals(100.0, firstPoint.getValue("x").jsonPrimitive.double)
        assertEquals(100.0, firstPoint.getValue("y").jsonPrimitive.double)
        assertNotNull(ink["frontMarker"])
        // The confirmed plan sits beside it.
        val plan =
            root
                .getValue("assessment")
                .jsonObject
                .getValue("confirmedPlan")
                .jsonObject
        assertEquals("LOCAL_TIDY", plan.getValue("proposedBy").jsonPrimitive.content)
    }

    @Test
    fun aDrawingTakenOutOfASavedFileIsTheDrawingThatWentIn() {
        val text = assertNotNull(AssessmentBundleCodec.encode(assessment, photos = emptyMap()))

        val read = assertIs<BundleDecodeResult.Decoded>(AssessmentBundleCodec.decode(text)).bundle.assessment

        assertEquals(drawing, read.planDrawing)
        assertEquals(assessment.confirmedPlan, read.confirmedPlan)
        // And the tidy gives the same answer for it as for the original: a fixture is as good as the tablet.
        val interpreter = PlanInterpreter(null, update = { _, _ -> null })
        assertEquals(interpreter.tidyLocally(drawing), interpreter.tidyLocally(read.planDrawing))
    }
}
