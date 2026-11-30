package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.assessment.detectContradictions
import io.github.jerrycode777.structlens.core.assessment.inspectionPlanFor
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.BuildingUse
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Thrown inside the toolbox to stop a call; never leaves it. */
internal class Rejection(
    val reason: ToolRejection,
    val detail: String,
) : Exception()

internal fun reject(
    reason: ToolRejection,
    detail: String,
): Nothing = throw Rejection(reason, detail)

internal inline fun <reified E : Enum<E>> enumValue(
    name: String,
    value: String,
): E =
    enumValues<E>().firstOrNull { it.name == value.trim().uppercase() }
        ?: reject(ToolRejection.INVALID_VALUE, "'$name' must be one of ${enumValues<E>().joinToString { it.name }}.")

/** Typed, validating access to the raw arguments of one call. */
internal class Arguments(
    private val values: JsonObject,
) {
    fun string(name: String): String {
        val element = values[name]
        if (element == null || element is JsonNull) reject(ToolRejection.MISSING_ARGUMENT, "Missing argument '$name'.")
        if (element !is JsonPrimitive ||
            !element.isString
        ) {
            reject(ToolRejection.INVALID_VALUE, "'$name' must be a string.")
        }
        return element.content
    }

    /** A string, or a whole number written as a JSON number (models often send storeys as 2, not "2"). */
    fun scalar(name: String): String {
        val element = values[name]
        if (element is JsonPrimitive && !element.isString) {
            return element.intOrNull?.toString()
                ?: reject(ToolRejection.INVALID_VALUE, "'$name' must be a string or a whole number.")
        }
        return string(name).trim()
    }

    inline fun <reified E : Enum<E>> enum(name: String): E = enumValue(name, string(name))

    /** Free text that will be shown to the owner: single line, bounded, and never a verdict. */
    fun text(
        name: String,
        maxLength: Int,
    ): String {
        val text = string(name).replace(CONTROL_OR_SPACE, " ").trim()
        if (text.isEmpty()) reject(ToolRejection.MISSING_ARGUMENT, "'$name' is empty.")
        if (text.length > maxLength) reject(ToolRejection.OUT_OF_RANGE, "'$name' is longer than $maxLength characters.")
        if (VerdictLanguage.containsVerdict(text)) {
            reject(
                ToolRejection.VERDICT_NOT_ALLOWED,
                "Describe only what is visible or what the owner said. " +
                    "Safety conclusions and priorities come from the rule engine.",
            )
        }
        return text
    }

    fun stringList(name: String): List<String>? {
        val element: JsonElement = values[name] ?: return null
        if (element is JsonNull) return null
        if (element !is JsonArray || element.any { it !is JsonPrimitive || !it.isString }) {
            reject(ToolRejection.INVALID_VALUE, "'$name' must be a list of strings.")
        }
        return element.map { (it as JsonPrimitive).content }
    }

    private companion object {
        val CONTROL_OR_SPACE = Regex("[\\s\\p{Cntrl}]+")
    }
}
