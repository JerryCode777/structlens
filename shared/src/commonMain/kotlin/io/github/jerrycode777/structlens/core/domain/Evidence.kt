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

/**
 * Why a photograph is outside what StructLens screens. Such a photograph is never described: no
 * observation may rest on it and it does not count as a photograph of its subject.
 */
@Serializable
enum class PhotoScopeIssue {
    /** A bridge, a road, a tower, a vehicle or anything else that is not a building. */
    NOT_A_BUILDING,

    /** A building that is clearly not a home, such as a factory, a warehouse or a stadium. */
    NOT_A_RESIDENTIAL_BUILDING,

    /** No construction is visible: a person, a landscape, a document, an everyday object. */
    NO_STRUCTURE_VISIBLE,

    /** A drawing, a render, a scale model or a screenshot rather than a photograph of a real structure. */
    NOT_A_REAL_STRUCTURE,
}

/**
 * A photograph captured for a stated technical purpose. [scopeIssue] is set when the photo review
 * found that it does not show a home; its [quality] is then [EvidenceQuality.INSUFFICIENT].
 */
@Serializable
data class Evidence(
    val id: String,
    val subject: ElementType,
    val uri: String,
    val quality: EvidenceQuality = EvidenceQuality.NOT_REVIEWED,
    val caption: String? = null,
    val scopeIssue: PhotoScopeIssue? = null,
)
