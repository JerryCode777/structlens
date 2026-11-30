package io.github.jerrycode777.structlens.core.bundle

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlin.io.encoding.Base64

/** One evidence photo inside a bundle: the stored, metadata-free image, base64 encoded. */
@Serializable
data class BundledPhoto(
    val evidenceId: String,
    val base64: String,
)

/**
 * A whole assessment in one file: the assessment plus the bytes of its photos. It is how an
 * assessment moves from phone to desktop. A plain assessment file (no photos) reads as a bundle
 * without photos, because it has the same envelope.
 */
@Serializable
data class AssessmentBundle(
    val formatVersion: Int = AssessmentBundleCodec.FORMAT_VERSION,
    val assessment: BuildingAssessment,
    val photos: List<BundledPhoto> = emptyList(),
)

/** Why a file could not be read or written as a bundle. */
enum class BundleFailure {
    /** Not JSON, not an assessment, or damaged. */
    UNREADABLE,

    /** Written by a newer version of the app than this one. */
    NEWER_FORMAT,

    /** Larger than [AssessmentBundleCodec.MAX_BUNDLE_CHARS]. */
    TOO_LARGE,

    /** The synthetic demo case is built in and is not exported or imported. */
    DEMO_ASSESSMENT,

    /** The device storage could not be read or written. */
    STORAGE,
}

/** A bundle that was read: the assessment and the photo bytes by evidence id. */
class DecodedBundle(
    val assessment: BuildingAssessment,
    val photos: Map<String, ByteArray>,
)

/** Result of [AssessmentBundleCodec.decode]. */
sealed interface BundleDecodeResult {
    /** The text is a readable bundle. */
    data class Decoded(
        val bundle: DecodedBundle,
    ) : BundleDecodeResult

    /** The text cannot be used; [failure] says why. */
    data class Failed(
        val failure: BundleFailure,
    ) : BundleDecodeResult
}

/** Pure encoder and decoder of the bundle file. No I/O: callers pass and receive text. */
object AssessmentBundleCodec {
    const val FORMAT_VERSION = 1
    const val FILE_EXTENSION = ".structlens-bundle.json"

    /** Upper bound of a bundle file, in characters (about 48 MB of photos). */
    const val MAX_BUNDLE_CHARS = 64 * 1024 * 1024

    /** Most photo records one bundle may carry. A screening needs a few dozen at most. */
    const val MAX_EVIDENCE_RECORDS = 200

    private val JSON =
        Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

    /** Returns the bundle text, or null when it would be longer than [maxChars]. */
    fun encode(
        assessment: BuildingAssessment,
        photos: Map<String, ByteArray>,
        maxChars: Int = MAX_BUNDLE_CHARS,
    ): String? {
        // Base64 grows data by a third; check before building a string that large.
        val estimated = photos.values.sumOf { it.size.toLong() * 4 / 3 }
        if (estimated > maxChars) return null
        val bundle =
            AssessmentBundle(
                assessment = assessment,
                photos = photos.map { (evidenceId, bytes) -> BundledPhoto(evidenceId, Base64.encode(bytes)) },
            )
        return JSON.encodeToString(AssessmentBundle.serializer(), bundle).takeIf { it.length <= maxChars }
    }

    /** Never throws: anything that is not a usable bundle becomes a [BundleDecodeResult.Failed]. */
    fun decode(text: String): BundleDecodeResult {
        if (text.length > MAX_BUNDLE_CHARS) return BundleDecodeResult.Failed(BundleFailure.TOO_LARGE)
        return try {
            val root =
                JSON.parseToJsonElement(text) as? JsonObject
                    ?: return BundleDecodeResult.Failed(BundleFailure.UNREADABLE)
            val version =
                (root["formatVersion"] as? JsonPrimitive)?.intOrNull
                    ?: return BundleDecodeResult.Failed(BundleFailure.UNREADABLE)
            // Checked before the content: a newer file may contain values this version cannot read.
            if (version > FORMAT_VERSION) return BundleDecodeResult.Failed(BundleFailure.NEWER_FORMAT)
            val bundle = JSON.decodeFromJsonElement<AssessmentBundle>(root)
            val photos = bundle.photos.associate { it.evidenceId to Base64.decode(it.base64) }
            BundleDecodeResult.Decoded(DecodedBundle(bundle.assessment, photos))
        } catch (_: SerializationException) {
            BundleDecodeResult.Failed(BundleFailure.UNREADABLE)
        } catch (_: IllegalArgumentException) {
            // Raised for malformed base64 and for values outside what the model accepts.
            BundleDecodeResult.Failed(BundleFailure.UNREADABLE)
        }
    }
}
