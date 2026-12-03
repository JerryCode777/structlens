package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

/**
 * What the owner answered about the conditions the building lives in: water, decay and weight.
 * Which of these questions is asked depends on the declared kind of land and material; an answer to
 * a question that is no longer asked is kept but not used. Every answer is an owner statement and
 * can stay unknown for good.
 */
@Serializable
data class SiteContext(
    /** The site floods in heavy rain, or the building is close to a river or a stream. */
    val floodsOrIsNearWater: Answer = Answer.UNKNOWN,
    /** Timber posts or walls touch the ground directly, or timber shows rot or insect damage. */
    val timberTouchesGroundOrDecays: Answer = Answer.UNKNOWN,
    /** The base of the adobe or earth walls gets wet, or is worn away near the ground. */
    val earthenWallBaseGetsWet: Answer = Answer.UNKNOWN,
    /** The roof over adobe or earth walls is a heavy one. */
    val heavyRoofOnEarthenWalls: Answer = Answer.UNKNOWN,
    /** The building is near the sea and rust stains or rusted steel bars can be seen. */
    val rustNearTheSea: Answer = Answer.UNKNOWN,
)
