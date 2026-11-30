package io.github.jerrycode777.structlens.core.storage

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * The portable assessment file. The same JSON document is the on-device storage format and the
 * file a user moves from phone to desktop.
 */
@Serializable
data class AssessmentFile(
    val formatVersion: Int = AssessmentCodec.FORMAT_VERSION,
    val assessment: BuildingAssessment,
)

/** Reads and writes [AssessmentFile] as JSON. Unknown keys are ignored when reading. */
object AssessmentCodec {
    const val FORMAT_VERSION = 1
    const val FILE_EXTENSION = ".structlens.json"

    private val json =
        Json {
            prettyPrint = true
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

    /** The assessment as a pretty-printed [AssessmentFile] document. */
    fun encode(assessment: BuildingAssessment): String =
        json.encodeToString(AssessmentFile.serializer(), AssessmentFile(assessment = assessment))

    /** Returns null for anything that is not a readable assessment file, instead of failing. */
    fun decodeOrNull(text: String): BuildingAssessment? =
        try {
            json
                .decodeFromString(AssessmentFile.serializer(), text)
                .takeIf { it.formatVersion <= FORMAT_VERSION }
                ?.assessment
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
}
