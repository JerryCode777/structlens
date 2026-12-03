package io.github.jerrycode777.structlens.core.demo

import io.github.jerrycode777.structlens.core.assessment.tidy
import io.github.jerrycode777.structlens.core.domain.BuildingLocation
import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.Countries
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InterviewEntry
import io.github.jerrycode777.structlens.core.domain.Interviewer
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.ObservationLocation
import io.github.jerrycode777.structlens.core.domain.PhotoRegion
import io.github.jerrycode777.structlens.core.domain.PlanCell
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.PlanWall
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.domain.SettlementKind
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import io.github.jerrycode777.structlens.core.domain.WallDirection
import io.github.jerrycode777.structlens.core.domain.confirmedPlanOf
import io.github.jerrycode777.structlens.core.domain.text
import kotlin.math.hypot
import kotlin.math.sin

/*
 * Small builders shared by the synthetic cases, so each case reads as its story and not as
 * constructor calls. Nothing here is a real photograph, a real answer or a real analysis.
 */

/** Scheme of the locations of demo evidence: there is no file behind it, only a drawing. */
internal const val DEMO_SCHEME = "demo://"

/** What every demo title ends with, in both languages, so a demo case can never pass for a real one. */
internal fun demoTitle(
    language: Language,
    english: String,
    spanish: String,
): String = language.text(english = "$english (synthetic demo)", spanish = "$spanish (demo sintética)")

/**
 * A place in Peru for a demo case: a department and one of its provinces, with the kind of land and
 * of settlement its imagined owner would pick. Like the rest of a demo case it describes no real
 * building, and nothing is derived from it: the kind of land is stated, not looked up.
 */
internal fun demoPlace(
    language: Language,
    department: String,
    province: String,
    setting: GeographicSetting,
    settlement: SettlementKind,
) = BuildingLocation(
    countryCode = Countries.PERU_CODE,
    countryName = language.text(english = "Peru", spanish = "Perú"),
    division = department,
    subdivision = province,
    setting = setting,
    settlement = settlement,
)

/** A piece of demo evidence. [drawing] names the schematic drawing shown in its place, such as "sketch/wall". */
internal fun demoPhoto(
    id: String,
    subject: ElementType,
    drawing: String,
    quality: EvidenceQuality = EvidenceQuality.SUFFICIENT,
) = Evidence(id = id, subject = subject, uri = DEMO_SCHEME + drawing, quality = quality)

/** A sign reported from one demo photograph, with the place in the drawing it points at. */
internal fun seenInPhoto(
    id: String,
    indicator: StructuralIndicator,
    element: ElementType,
    photoId: String,
    region: PhotoRegion,
    description: String,
    confidence: EvidenceConfidence = EvidenceConfidence.MEDIUM,
) = StructuralObservation(
    id = id,
    indicator = indicator,
    element = element,
    description = description,
    source = InformationSource.AI_VISUAL_ANALYSIS,
    confidence = confidence,
    evidenceIds = listOf(photoId),
    locations = listOf(ObservationLocation(photoId, region)),
)

/** A question of the interview with the owner's answer and the profile fields it set. */
internal fun answered(
    id: String,
    question: String,
    answer: String,
    vararg fields: ProfileField,
    askedBy: Interviewer = Interviewer.AI_AGENT,
) = InterviewEntry(
    id = id,
    askedBy = askedBy,
    question = question,
    answer = answer,
    answerSource = InformationSource.OWNER_DECLARED,
    changedProfileFields = fields.toSet(),
)

/** A question that was put and not answered: it stays in the log, and what it asked stays unknown. */
internal fun unanswered(
    id: String,
    question: String,
) = InterviewEntry(id = id, askedBy = Interviewer.AI_AGENT, question = question)

/**
 * A plan drawn as text, one string per row from the back to the front: `#` is a square of the
 * building. Every outside edge gets a wall, except those of the front row's front when
 * [openFront] is true; [partitions] adds walls on the left edge of the given columns, on every row
 * where both sides are inside the building.
 */
internal fun demoPlan(
    vararg rows: String,
    openFront: Boolean = false,
    partitions: List<Int> = emptyList(),
): PlanSketch {
    val cells =
        rows.flatMapIndexedTo(mutableSetOf()) { row, line ->
            line.mapIndexedNotNull { column, mark -> PlanCell(column, row).takeIf { mark == '#' } }
        }
    val walls = mutableSetOf<PlanWall>()
    for (cell in cells) {
        if (PlanCell(cell.column, cell.row - 1) !in
            cells
        ) {
            walls += PlanWall(cell.column, cell.row, WallDirection.HORIZONTAL)
        }
        if (PlanCell(cell.column - 1, cell.row) !in
            cells
        ) {
            walls += PlanWall(cell.column, cell.row, WallDirection.VERTICAL)
        }
        if (PlanCell(cell.column + 1, cell.row) !in
            cells
        ) {
            walls += PlanWall(cell.column + 1, cell.row, WallDirection.VERTICAL)
        }
        val isFrontEdge = PlanCell(cell.column, cell.row + 1) !in cells
        if (isFrontEdge && !(openFront && cell.row == rows.lastIndex)) {
            walls += PlanWall(cell.column, cell.row + 1, WallDirection.HORIZONTAL)
        }
        if (cell.column in partitions && PlanCell(cell.column - 1, cell.row) in cells) {
            walls += PlanWall(cell.column, cell.row, WallDirection.VERTICAL)
        }
    }
    return PlanSketch(cells = cells, walls = walls, cellSizeMetres = 2.0)
}

/**
 * A line as a hand draws it through [corners]: a point every few units, each a little off the
 * straight line, always the same way. It lets a demo drawing look drawn and still be the same
 * drawing every time.
 */
internal fun drawnByHand(vararg corners: PlanPoint): PlanStroke {
    val points = mutableListOf<PlanPoint>()
    var count = 0
    corners.toList().zipWithNext().forEach { (a, b) ->
        val length = hypot(b.x - a.x, b.y - a.y)
        val steps = maxOf(1, (length / HAND_STEP).toInt())
        for (step in 0 until steps) {
            val along = step / steps.toDouble()
            val off = HAND_WOBBLE * (sin(count * WOBBLE_FAST) + sin(count * WOBBLE_SLOW)) / 2
            count++
            points +=
                PlanPoint(
                    x = a.x + along * (b.x - a.x) - off * (b.y - a.y) / length,
                    y = a.y + along * (b.y - a.y) + off * (b.x - a.x) / length,
                )
        }
    }
    points += corners.last()
    return PlanStroke(points)
}

private const val HAND_STEP = 8.0
private const val HAND_WOBBLE = 2.0
private const val WOBBLE_FAST = 0.9
private const val WOBBLE_SLOW = 0.37

/**
 * A demo drawing together with the plan its imagined owner confirmed from it: what the app's own
 * tidy reads in the ink, after [correction] when the story is that the owner corrected it by hand.
 * The tidy really runs, so an example shows what an owner without a key would get.
 */
internal fun demoConfirmedPlan(
    drawing: PlanDrawing,
    proposedBy: PlanProposer = PlanProposer.LOCAL_TIDY,
    correction: (PlanProposal) -> PlanProposal = { it },
): ConfirmedPlan =
    checkNotNull(confirmedPlanOf(drawing, correction(tidy(drawing)), proposedBy)) {
        "A demo drawing must tidy to a plan that can be confirmed"
    }
