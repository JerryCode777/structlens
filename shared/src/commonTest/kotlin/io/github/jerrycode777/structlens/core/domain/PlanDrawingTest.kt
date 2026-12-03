package io.github.jerrycode777.structlens.core.domain

import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The freehand drawing: its limits, how it is normalised, and that it is stored and read back unchanged. */
class PlanDrawingTest {
    private fun stroke(vararg points: Pair<Double, Double>) = PlanStroke(points.map { PlanPoint(it.first, it.second) })

    private val wide =
        PlanDrawing(
            strokes = listOf(stroke(100.0 to 50.0, 500.0 to 50.0, 500.0 to 250.0, 100.0 to 250.0, 100.0 to 50.0)),
            labels = listOf(PlanLabel("kitchen", PlanPoint(200.0, 100.0))),
            frontMarker = PlanPoint(300.0, 260.0),
        )

    @Test
    fun anEmptyDrawingHasNoBoxAndIsWithinLimits() {
        assertTrue(PlanDrawing().isEmpty)
        assertNull(PlanDrawing().normalisedBox())
        assertTrue(PlanDrawing().isWithinLimits)
        // A single dot has no size to normalise over.
        assertNull(PlanDrawing(listOf(stroke(5.0 to 5.0, 5.0 to 5.0))).normalisedBox())
    }

    @Test
    fun bothDirectionsAreScaledByTheLongerSideSoTheShapeIsKept() {
        val box = assertNotNull(wide.normalisedBox())

        assertEquals(PlanBox(originX = 100.0, originY = 50.0, side = 400.0), box)
        assertEquals(PlanPoint(0.0, 0.0), box.toNormalised(PlanPoint(100.0, 50.0)))
        // Twice as wide as high: the far corner is at (1, 0.5), not (1, 1).
        assertEquals(PlanPoint(1.0, 0.5), box.toNormalised(PlanPoint(500.0, 250.0)))

        // The same drawing held upright is normalised by its height.
        val tall = PlanDrawing(listOf(stroke(0.0 to 0.0, 10.0 to 0.0, 10.0 to 40.0, 0.0 to 40.0)))
        assertEquals(PlanPoint(0.25, 1.0), assertNotNull(tall.normalisedBox()).toNormalised(PlanPoint(10.0, 40.0)))
    }

    @Test
    fun aPointGoesToNormalisedCoordinatesAndBack() {
        val box = assertNotNull(wide.normalisedBox())
        for (point in listOf(PlanPoint(100.0, 50.0), PlanPoint(333.3, 77.7), PlanPoint(-20.0, 900.0))) {
            val back = box.toCanvas(box.toNormalised(point))
            assertTrue(abs(back.x - point.x) < 1e-9 && abs(back.y - point.y) < 1e-9, "$point came back as $back")
        }
    }

    @Test
    fun labelsAndTheFrontMarkDoNotChangeTheBox() {
        val far =
            wide.copy(
                labels = listOf(PlanLabel("far", PlanPoint(9000.0, 9000.0))),
                frontMarker = PlanPoint(-500.0, 0.0),
            )

        assertEquals(wide.normalisedBox(), far.normalisedBox())
    }

    @Test
    fun aDrawingKeepsOnlyWhatCanBeStoredAndDrawn() {
        val messy =
            PlanDrawing(
                strokes =
                    listOf(
                        stroke(0.0 to 0.0, Double.NaN to 1.0, 10.0 to 10.0),
                        stroke(0.0 to 0.0),
                        stroke(0.0 to 0.0, Double.POSITIVE_INFINITY to 0.0),
                        stroke(0.0 to 0.0, PlanDrawing.MAX_COORDINATE * 2 to 0.0, 4.0 to 4.0),
                    ),
                labels =
                    listOf(
                        PlanLabel("  living\nroom  ", PlanPoint(1.0, 1.0)),
                        PlanLabel("   ", PlanPoint(1.0, 1.0)),
                        PlanLabel("x".repeat(PlanLabel.MAX_LENGTH + 10), PlanPoint(2.0, 2.0)),
                        PlanLabel("nowhere", PlanPoint(Double.NaN, 0.0)),
                    ),
                frontMarker = PlanPoint(Double.NaN, 3.0),
            )

        val clean = messy.normalized()

        assertFalse(messy.isWithinLimits)
        assertTrue(clean.isWithinLimits)
        assertEquals(listOf(stroke(0.0 to 0.0, 10.0 to 10.0), stroke(0.0 to 0.0, 4.0 to 4.0)), clean.strokes)
        assertEquals(listOf("living room", "x".repeat(PlanLabel.MAX_LENGTH)), clean.labels.map { it.text })
        assertNull(clean.frontMarker)
        assertEquals(clean, clean.normalized())
    }

    @Test
    fun aDrawingKeepsAtMostItsLimitsOfStrokesPointsAndLabels() {
        val long = PlanStroke(List(PlanDrawing.MAX_POINTS_PER_STROKE + 50) { PlanPoint(it.toDouble(), 0.0) })
        assertEquals(
            PlanDrawing.MAX_POINTS_PER_STROKE,
            PlanDrawing(listOf(long))
                .normalized()
                .strokes
                .single()
                .points.size,
        )

        val many = PlanDrawing(List(PlanDrawing.MAX_STROKES + 5) { stroke(it.toDouble() to 0.0, it.toDouble() to 1.0) })
        assertEquals(PlanDrawing.MAX_STROKES, many.normalized().strokes.size)
        // The earliest strokes are the ones kept.
        assertEquals(many.strokes.first(), many.normalized().strokes.first())

        val heavy = PlanDrawing(List(30) { long })
        val kept = heavy.normalized().strokes.sumOf { it.points.size }
        assertEquals(PlanDrawing.MAX_POINTS, kept)

        val labelled =
            wide.copy(
                labels = List(PlanDrawing.MAX_LABELS + 3) { PlanLabel("room $it", PlanPoint(1.0, 1.0)) },
            )
        assertEquals(PlanDrawing.MAX_LABELS, labelled.normalized().labels.size)
    }

    @Test
    fun theFingerprintFollowsTheInkAndTheFrontMarkButNotTheLabels() {
        assertEquals(wide.fingerprint(), wide.copy().fingerprint())
        assertEquals(wide.fingerprint(), wide.copy(labels = emptyList()).fingerprint())
        assertNotEquals(wide.fingerprint(), wide.copy(frontMarker = null).fingerprint())
        assertNotEquals(
            wide.fingerprint(),
            wide.copy(strokes = wide.strokes + stroke(1.0 to 1.0, 2.0 to 2.0)).fingerprint(),
        )
        val nudged = wide.strokes.single().let { it.copy(points = it.points.dropLast(1) + PlanPoint(100.0, 50.5)) }
        assertNotEquals(wide.fingerprint(), wide.copy(strokes = listOf(nudged)).fingerprint())
        val asLine = wide.strokes.single().copy(tool = PlanStrokeTool.LINE)
        assertNotEquals(wide.fingerprint(), wide.copy(strokes = listOf(asLine)).fingerprint())
    }

    @Test
    fun aDrawingAndItsConfirmedPlanAreStoredAndReadBackUnchanged() {
        val square =
            PlanProposal(
                outline = listOf(PlanPoint(0.0, 0.0), PlanPoint(1.0, 0.0), PlanPoint(1.0, 0.5), PlanPoint(0.0, 0.5)),
            )
        val plan = assertNotNull(confirmedPlanOf(wide, square, PlanProposer.LOCAL_TIDY))
        val assessment = BuildingAssessment(id = "a1", title = "Drawn", planDrawing = wide, confirmedPlan = plan)

        assertEquals(assessment, AssessmentCodec.decodeOrNull(AssessmentCodec.encode(assessment)))
    }

    @Test
    fun aFileWrittenBeforeTheDrawingExistedLoadsWithoutOne() {
        val old = BuildingAssessment(id = "a1", title = "Old", planSketch = PlanSketch(cells = setOf(PlanCell(0, 0))))
        // The file as an older version wrote it: without the two fields it did not know.
        val text =
            AssessmentCodec
                .encode(old)
                .replace(Regex(""",\s*"planDrawing"\s*:\s*null"""), "")
                .replace(Regex(""",\s*"confirmedPlan"\s*:\s*null"""), "")

        assertFalse("planDrawing" in text || "confirmedPlan" in text)
        val loaded = assertNotNull(AssessmentCodec.decodeOrNull(text))
        assertNull(loaded.planDrawing)
        assertNull(loaded.confirmedPlan)
        assertEquals(old.planSketch, loaded.planSketch)
    }
}
