package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanFailure
import io.github.jerrycode777.structlens.core.domain.PlanFailureKind
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanValidation
import io.github.jerrycode777.structlens.core.domain.ProposedBeam
import io.github.jerrycode777.structlens.core.domain.ProposedOpening
import io.github.jerrycode777.structlens.core.domain.ProposedWall
import io.github.jerrycode777.structlens.core.domain.WallKind
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Reads the arguments of `propose_plan_from_drawing` into a [PlanProposal] and checks it as a plan.
 * Every value is a number, a true or false, or one of a closed list; an object with any other field
 * is refused, so there is nowhere to put a measurement in metres, an area, a remark or a judgement.
 * Nothing is repaired: a proposal is taken whole or refused with every reason.
 */
internal fun planProposalFrom(arguments: JsonObject): PlanProposal {
    val unreadable =
        (arguments["unreadable"] as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toBooleanStrictOrNull()
            ?: reject(ToolRejection.INVALID_VALUE, "'unreadable' must be true or false.")
    val storey =
        when (val element = arguments["storey"]) {
            null, JsonNull -> null
            else -> element.whole("storey")
        }
    val proposal =
        PlanProposal(
            outline = arguments.list("outline").map { point(it, "outline") },
            walls =
                arguments.list("walls").map { element ->
                    val wall = element.fields("walls", setOf("a", "b", "kind"))
                    ProposedWall(
                        a = point(wall.getValue("a"), "walls.a"),
                        b = point(wall.getValue("b"), "walls.b"),
                        kind = enumValue<WallKind>("walls.kind", wall.text("kind", "walls")),
                    )
                },
            openings =
                arguments.list("openings").map { element ->
                    val opening = element.fields("openings", setOf("wall_index", "from", "to", "kind"))
                    ProposedOpening(
                        wallIndex =
                            opening.getValue("wall_index").whole("openings.wall_index"),
                        from = opening.getValue("from").number("openings.from"),
                        to = opening.getValue("to").number("openings.to"),
                        kind = enumValue<OpeningKind>("openings.kind", opening.text("kind", "openings")),
                    )
                },
            columns = arguments.list("columns").map { point(it, "columns") },
            // Stairs came later than the rest: a call without them proposes none.
            stairs =
                when (val given = arguments["stairs"]) {
                    null, JsonNull -> emptyList()
                    is JsonArray -> given.map { point(it, "stairs") }
                    else -> reject(ToolRejection.INVALID_VALUE, "'stairs' must be a list.")
                },
            // Beams came later still: a call without them proposes none.
            beams =
                when (val given = arguments["beams"]) {
                    null, JsonNull -> {
                        emptyList()
                    }

                    is JsonArray -> {
                        given.map { element ->
                            val beam = element.fields("beams", setOf("a", "b"))
                            ProposedBeam(point(beam.getValue("a"), "beams.a"), point(beam.getValue("b"), "beams.b"))
                        }
                    }

                    else -> {
                        reject(ToolRejection.INVALID_VALUE, "'beams' must be a list.")
                    }
                },
            storey = storey,
            unreadable = unreadable,
        )
    when (val checked = proposal.validated()) {
        is PlanValidation.Valid -> return checked.proposal
        is PlanValidation.Invalid -> reject(rejectionFor(checked.failures), describe(checked.failures, proposal))
    }
}

/** The one reason given for a refused plan: the kind of problem that is most useful to fix first. */
private fun rejectionFor(failures: List<PlanFailure>): ToolRejection {
    val kinds = failures.map { it.kind }
    return when {
        PlanFailureKind.TOO_MANY_ITEMS in kinds -> ToolRejection.LIMIT_REACHED
        PlanFailureKind.POINT_OUT_OF_RANGE in kinds -> ToolRejection.OUT_OF_RANGE
        PlanFailureKind.STOREY_OUT_OF_RANGE in kinds -> ToolRejection.OUT_OF_RANGE
        else -> ToolRejection.INVALID_VALUE
    }
}

/** Every failure, so the model can fix them all at once instead of one per attempt. */
private fun describe(
    failures: List<PlanFailure>,
    proposal: PlanProposal,
): String {
    val listed =
        "The proposal is not a valid plan: " +
            failures.take(MAX_FAILURES_TOLD).joinToString("; ") { failure ->
                failure.kind.name + (failure.index?.let { " at item $it" } ?: "")
            } + "."
    if (failures.none { it.kind == PlanFailureKind.POINT_OUT_OF_RANGE }) return listed
    // The commonest slip of a model: percentages or pixels where fractions are expected. Saying the
    // range, and how far off the numbers are, lets the next call get it right.
    val points =
        proposal.outline + proposal.walls.flatMap { listOf(it.a, it.b) } + proposal.columns + proposal.stairs +
            proposal.beams.flatMap { listOf(it.a, it.b) }
    val largest =
        points.flatMap { listOf(it.x, it.y) }.filter { it.isFinite() }.maxOfOrNull { kotlin.math.abs(it) } ?: 0.0
    return listed + " " + expectedRange(largest)
}

private fun JsonObject.list(name: String): JsonArray {
    val element = this[name]
    if (element == null || element is JsonNull) reject(ToolRejection.MISSING_ARGUMENT, "Missing argument '$name'.")
    return element as? JsonArray ?: reject(ToolRejection.INVALID_VALUE, "'$name' must be a list.")
}

/** An object with exactly [allowed] fields. A field outside the list is refused, whatever it holds. */
private fun JsonElement.fields(
    where: String,
    allowed: Set<String>,
): JsonObject {
    val fields = this as? JsonObject ?: reject(ToolRejection.INVALID_VALUE, "Every item of '$where' must be an object.")
    if (fields.keys.any { it !in allowed }) reject(ToolRejection.UNKNOWN_ARGUMENT, "Unknown field in '$where'.")
    val missing = allowed.firstOrNull { it !in fields }
    if (missing != null) reject(ToolRejection.MISSING_ARGUMENT, "Missing '$missing' in '$where'.")
    return fields
}

private fun JsonObject.text(
    name: String,
    where: String,
): String =
    (getValue(name) as? JsonPrimitive)?.takeIf { it.isString }?.content
        ?: reject(ToolRejection.INVALID_VALUE, "'$where.$name' must be a string.")

private fun JsonElement.whole(where: String): Int =
    (this as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
        ?: reject(ToolRejection.INVALID_VALUE, "'$where' must be a whole number.")

private fun JsonElement.number(where: String): Double =
    (this as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull
        ?: reject(ToolRejection.INVALID_VALUE, "'$where' must be a number.")

private fun point(
    element: JsonElement,
    where: String,
): PlanPoint {
    val fields = element.fields(where, setOf("x", "y"))
    return PlanPoint(fields.getValue("x").number("$where.x"), fields.getValue("y").number("$where.y"))
}

private const val MAX_FAILURES_TOLD = 20
