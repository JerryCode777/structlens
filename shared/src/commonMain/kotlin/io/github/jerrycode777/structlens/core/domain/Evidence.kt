package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

/** The part of the building a photograph, an observation or a finding refers to. */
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

/** Whether a photograph is good enough to screen its subject. New photographs start as [NOT_REVIEWED]. */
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
