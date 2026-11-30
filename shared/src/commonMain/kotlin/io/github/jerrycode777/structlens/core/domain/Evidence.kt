package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

@Serializable
enum class ElementType {
    FACADE,
    COLUMN,
    BEAM,
    WALL,
    SLAB,
    JOINT,
    FOUNDATION,
    EXPANSION,
    ADJACENT_BUILDING,
    NON_STRUCTURAL,
    WHOLE_BUILDING,
}

@Serializable
enum class EvidenceQuality { SUFFICIENT, UNCLEAR, INSUFFICIENT, NOT_REVIEWED }

/** A photograph captured for a stated technical purpose. */
@Serializable
data class Evidence(
    val id: String,
    val subject: ElementType,
    val uri: String,
    val quality: EvidenceQuality = EvidenceQuality.NOT_REVIEWED,
    val caption: String? = null,
)
