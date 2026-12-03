package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.AppearanceColour
import io.github.jerrycode777.structlens.core.domain.AppearanceFinish
import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.WallFinish
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** What a call of `describe_building_appearance` did to the appearance, slot by slot. */
internal class AppearanceChange(
    val appearance: BuildingAppearance,
    /** The slots that now hold what the model saw in the photo. */
    val stored: List<String>,
    /** The slots the model named that the owner had already picked: the owner's choice stays. */
    val keptOwnerChoice: List<String>,
)

/**
 * [current] with the colours and the finish that the arguments of `describe_building_appearance`
 * name, each recorded as seen in the photograph [evidenceId]. Every slot is optional and a slot left
 * out stays as it was: unknown stays unknown. A colour is three whole numbers from 0 to 255; a
 * finish is a name from a closed list; with `storey`, the wall colour and finish are of that storey
 * alone. Anything else is refused, and nothing is corrected.
 *
 * A slot the owner picked is never replaced. What comes out is only how the building looks: nothing
 * in it is read by a rule.
 */
internal fun appearanceFrom(
    arguments: JsonObject,
    current: BuildingAppearance?,
    evidenceId: String,
): AppearanceChange {
    val storey =
        when (val given = arguments["storey"]) {
            null, JsonNull -> {
                null
            }

            else -> {
                val number =
                    (given as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
                        ?: reject(ToolRejection.INVALID_VALUE, "'storey' must be a whole number.")
                if (number !in BuildingProfile.STOREYS_RANGE) {
                    reject(ToolRejection.OUT_OF_RANGE, "'storey' is counted from 1 at the ground.")
                }
                number
            }
        }
    val wall = arguments.colour("wall_colour", evidenceId)
    val roof = arguments.colour("roof_colour", evidenceId)
    val door = arguments.colour("door_colour", evidenceId)
    val frame = arguments.colour("window_frame_colour", evidenceId)
    val finish =
        when (val given = arguments["wall_finish"]) {
            null, JsonNull -> {
                null
            }

            else -> {
                val name =
                    (given as? JsonPrimitive)?.takeIf { it.isString }?.content
                        ?: reject(ToolRejection.INVALID_VALUE, "'wall_finish' must be one of the listed names.")
                AppearanceFinish.seenInPhoto(enumValue<WallFinish>("wall_finish", name), evidenceId)
            }
        }
    if (listOf(wall, roof, door, frame, finish).all { it == null }) {
        reject(ToolRejection.MISSING_ARGUMENT, "Name at least one colour or the wall finish, or do not call this tool.")
    }
    val stored = mutableListOf<String>()
    val kept = mutableListOf<String>()

    /** [seen] unless the owner already picked this slot; a slot the model did not name stays as it was. */
    fun <T> slot(
        name: String,
        now: T?,
        seen: T?,
        source: (T) -> InformationSource,
    ): T? {
        if (seen == null) return now
        if (now != null && source(now) == InformationSource.OWNER_DECLARED) {
            kept += name
            return now
        }
        stored += name
        return seen
    }
    val before = current ?: BuildingAppearance()
    val wallName = if (storey == null) "wall_colour" else "wall_colour of storey $storey"
    val finishName = if (storey == null) "wall_finish" else "wall_finish of storey $storey"
    val after =
        before.copy(
            roofColour = slot("roof_colour", before.roofColour, roof) { it.source },
            doorColour = slot("door_colour", before.doorColour, door) { it.source },
            windowFrameColour = slot("window_frame_colour", before.windowFrameColour, frame) { it.source },
            wallColour =
                if (storey == null) slot(wallName, before.wallColour, wall) { it.source } else before.wallColour,
            wallFinish =
                if (storey == null) slot(finishName, before.wallFinish, finish) { it.source } else before.wallFinish,
            storeyWallColours =
                if (storey == null) {
                    before.storeyWallColours
                } else {
                    before.storeyWallColours.with(
                        storey,
                        slot(wallName, before.storeyWallColours[storey], wall) { it.source },
                    )
                },
            storeyWallFinishes =
                if (storey == null) {
                    before.storeyWallFinishes
                } else {
                    before.storeyWallFinishes.with(
                        storey,
                        slot(finishName, before.storeyWallFinishes[storey], finish) { it.source },
                    )
                },
        )
    return AppearanceChange(after, stored, kept)
}

private fun <T> Map<Int, T>.with(
    storey: Int,
    value: T?,
): Map<Int, T> = if (value == null) this else this + (storey to value)

/** The colour named [name], or null when it is left out. Red, green and blue, each a whole number from 0 to 255. */
private fun JsonObject.colour(
    name: String,
    evidenceId: String,
): AppearanceColour? {
    val given: JsonElement = this[name]?.takeUnless { it is JsonNull } ?: return null
    val fields =
        given as? JsonObject ?: reject(ToolRejection.INVALID_VALUE, "'$name' must be an object with r, g and b.")
    if (fields.keys != CHANNELS) reject(ToolRejection.INVALID_VALUE, "'$name' takes exactly 'r', 'g' and 'b'.")

    fun channel(channel: String): Int {
        val value =
            (fields.getValue(channel) as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
                ?: reject(ToolRejection.INVALID_VALUE, "'$name.$channel' must be a whole number.")
        if (value !in 0..MAX_CHANNEL) reject(ToolRejection.OUT_OF_RANGE, "'$name.$channel' must be from 0 to 255.")
        return value
    }
    val rgb = (channel("r") shl RED_SHIFT) or (channel("g") shl GREEN_SHIFT) or channel("b")
    return AppearanceColour.seenInPhoto(rgb, evidenceId)
}

private val CHANNELS = setOf("r", "g", "b")
private const val MAX_CHANNEL = 255
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
