package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.BuildingHistory
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.BuildingUse
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.DrawingContent
import io.github.jerrycode777.structlens.core.domain.DrawingKind
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PhotoScopeIssue
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanQuestionSubject
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.core.domain.SettlementKind
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralSystem
import io.github.jerrycode777.structlens.core.domain.WallFinish
import io.github.jerrycode777.structlens.core.domain.WallKind
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * Tool descriptions sent to a model. Allowed values are generated from the domain enums, so the
 * schema can never drift from what [InspectionToolbox] accepts.
 */
internal object ToolSchemas {
    private const val MAX_DESCRIPTION = InspectionToolbox.MAX_DESCRIPTION
    private const val MAX_REASON = InspectionToolbox.MAX_REASON
    private const val MAX_NOTE = BuildingHistory.MAX_NOTE_LENGTH
    private val STOREYS = BuildingProfile.STOREYS_RANGE.run { "$first to $last" }
    private val AGE_YEARS = BuildingProfile.AGE_YEARS_RANGE.run { "$first to $last" }

    val ALL: List<ToolDefinition> =
        listOf(
            ToolDefinition(
                name = InspectionToolbox.REGISTER_OBSERVATION,
                description =
                    "Record one visible or reported sign. Describe only what can be seen or what the owner said. " +
                        "Never state whether the building is safe and never assign a priority.",
                parameters =
                    objectSchema(
                        required = listOf("indicator", "element", "description", "confidence"),
                        "indicator" to enumSchema<StructuralIndicator>(),
                        "element" to enumSchema<ElementType>(),
                        "description" to
                            stringSchema("One or two neutral sentences, at most $MAX_DESCRIPTION characters."),
                        "confidence" to enumSchema<EvidenceConfidence>(),
                        "evidence_ids" to
                            buildJsonObject {
                                put("type", "array")
                                putJsonObject("items") { put("type", "string") }
                                put("description", "Ids of the photos that show it. Leave out while analysing a photo.")
                            },
                        "location" to locationSchema(),
                    ),
            ),
            ToolDefinition(
                name = InspectionToolbox.SET_EVIDENCE_QUALITY,
                description =
                    "Say whether the photo being analysed is clear enough to screen its subject. " +
                        "Use UNCLEAR or INSUFFICIENT when it is blurred, dark, too distant or partly hidden.",
                parameters =
                    objectSchema(
                        required = listOf("evidence_id", "quality"),
                        "evidence_id" to stringSchema("Id of the photo being analysed."),
                        "quality" to
                            enumSchema((EvidenceQuality.entries - EvidenceQuality.NOT_REVIEWED).map { it.name }),
                    ),
            ),
            ToolDefinition(
                name = InspectionToolbox.REPORT_PHOTO_OUT_OF_SCOPE,
                description =
                    "Report that the photo being analysed does not show a home or a part of one, so it cannot be " +
                        "screened. Use it instead of every other tool for this photo. NOT_A_BUILDING: a bridge, " +
                        "road, tower, vehicle or other thing that is not a building. NOT_A_RESIDENTIAL_BUILDING: " +
                        "a building that is clearly not a home, such as a factory or a stadium. " +
                        "NO_STRUCTURE_VISIBLE: no construction in the picture. NOT_A_REAL_STRUCTURE: a drawing, " +
                        "render, scale model or screenshot.",
                parameters = objectSchema(required = listOf("reason"), "reason" to enumSchema<PhotoScopeIssue>()),
            ),
            ToolDefinition(
                name = InspectionToolbox.UPDATE_PROFILE_ANSWER,
                description =
                    "Record an answer the owner has just given about the building. Never guess: if the owner " +
                        "does not know or is not sure, use UNKNOWN. DAMAGE_FOLLOWED_AN_EVENT and DAMAGE_NOTE " +
                        "are accepted only after DAMAGE_NEW_OR_GROWING is YES; SOMETHING_ABOVE_THE_REMOVAL and " +
                        "REMOVAL_NOTE only after SUPPORT_REMOVED_OR_OPENED is YES; ADDED_LOAD_IS_ON_AN_UPPER_FLOOR " +
                        "only after HEAVY_LOAD_ADDED is YES. A context answer (FLOODS_OR_IS_NEAR_WATER, " +
                        "TIMBER_TOUCHES_GROUND_OR_DECAYS, EARTHEN_WALL_BASE_GETS_WET, HEAVY_ROOF_ON_EARTHEN_WALLS, " +
                        "RUST_NEAR_THE_SEA) is accepted only while the inspection status lists its question. " +
                        "The department and the province cannot be recorded here: the owner picks them in the app.",
                parameters =
                    objectSchema(
                        required = listOf("field", "value"),
                        "field" to enumSchema<ProfileField>(),
                        "value" to
                            stringSchema(
                                "COUNTRY, REGION: the name. STOREYS: $STOREYS. APPROXIMATE_AGE_YEARS: $AGE_YEARS. " +
                                    "PRIMARY_MATERIAL: ${names<ConstructionMaterial>()}. " +
                                    "USE: ${names<BuildingUse>()}. " +
                                    "GEOGRAPHIC_SETTING: ${names<GeographicSetting>()}, as the owner describes " +
                                    "the land, never inferred from the name of a place. " +
                                    "SETTLEMENT_KIND: ${names<SettlementKind>()}. " +
                                    "ROOF_SHAPE: ${names<RoofShape>()}, as the owner describes the roof; it " +
                                    "only shapes the drawing of the home. " +
                                    "STRUCTURAL_SYSTEM: ${names<StructuralSystem>()}, what the owner says " +
                                    "holds the building up; never worked out from the material or a photo. " +
                                    "COLUMN_SECTION, BEAM_SECTION: two whole centimetres as the owner said " +
                                    "them, such as 25x40. WALL_THICKNESS: whole centimetres, such as 15. A " +
                                    "size is only ever the owner's number, never an estimate from a picture. " +
                                    "DAMAGE_NOTE, REMOVAL_NOTE: the owner's own words about what happened, at most " +
                                    "$MAX_NOTE characters. Every other field: YES or NO. Any field: UNKNOWN.",
                            ),
                    ),
            ),
            ToolDefinition(
                name = InspectionToolbox.REQUEST_ADDITIONAL_PHOTO,
                description =
                    "Ask the owner for one more photo, to be taken only from a safe, accessible place. " +
                        "Not available once a sign of possible immediate danger has been reported.",
                parameters =
                    objectSchema(
                        required = listOf("subject", "reason"),
                        "subject" to enumSchema<ElementType>(),
                        "reason" to stringSchema("What the photo should show, at most $MAX_REASON characters."),
                    ),
            ),
            ToolDefinition(
                name = InspectionToolbox.GET_INSPECTION_STATUS,
                description = "Read what is recorded: profile, photos, observations, open questions, photos needed.",
                parameters = objectSchema(required = emptyList()),
            ),
        )

    /**
     * Offered only while a photo is analysed, beside [ALL]: how the home looks in that photo. It has
     * no use in an interview, so a model is not told about it there.
     */
    val PHOTO_ONLY: List<ToolDefinition> =
        listOf(
            ToolDefinition(
                name = InspectionToolbox.DESCRIBE_BUILDING_APPEARANCE,
                description =
                    "Only while analysing a photo, and only for looks: say the colours you can plainly see on " +
                        "the outside of the home in this photo, so a sketch of it can resemble it. Each colour is " +
                        "red, green and blue from 0 to 255. Leave out what the photo does not show or what you " +
                        "are not sure of. This is cosmetic: it is not an observation, and wall_finish is how the " +
                        "wall looks, not what it is made of or what state it is in.",
                parameters =
                    objectSchema(
                        required = emptyList(),
                        "wall_colour" to colourSchema("The main colour of the outside walls."),
                        "roof_colour" to colourSchema("The colour of the roof, when the roof is in the photo."),
                        "door_colour" to colourSchema("The colour of the main door."),
                        "window_frame_colour" to colourSchema("The colour of the window frames."),
                        "wall_finish" to enumSchema<WallFinish>(),
                        "storey" to
                            buildJsonObject {
                                put("type", "integer")
                                put(
                                    "description",
                                    "Give it only when the walls of one storey look different from the rest: " +
                                        "wall_colour and wall_finish are then of that storey, 1 at the ground.",
                                )
                            },
                    ),
            ),
        )

    /** The only tool offered while a model looks at a sheet of the building's drawings. */
    val DRAWINGS: List<ToolDefinition> =
        listOf(
            ToolDefinition(
                name = InspectionToolbox.DESCRIBE_DRAWING_SHEET,
                description =
                    "Say what the sheet being looked at appears to be. Report only its kind, whether it can be " +
                        "read, and which of the listed things it shows. Do not report any value written on the " +
                        "sheet (no sizes, dimensions, quantities, names or notes) and do not judge the design.",
                parameters =
                    objectSchema(
                        required = listOf("sheet_id", "apparent_kind", "legible", "shows"),
                        "sheet_id" to stringSchema("Id of the sheet being looked at."),
                        "apparent_kind" to enumSchema<DrawingKind>(),
                        "legible" to
                            buildJsonObject {
                                put("type", "boolean")
                                put(
                                    "description",
                                    "False when the image is too blurred, dark, small or cut off to read.",
                                )
                            },
                        "shows" to
                            buildJsonObject {
                                put("type", "array")
                                put("items", enumSchema<DrawingContent>())
                                put(
                                    "description",
                                    "What the sheet shows, from the list only. Empty when nothing listed is there or " +
                                        "the sheet cannot be read. PROFESSIONAL_TITLE_BLOCK: a title block that " +
                                        "names or carries the stamp of a professional; do not report the name.",
                                )
                            },
                    ),
            ),
        )

    /** The tools offered while a model reads the plan the owner drew freehand: ask the owner, then propose. */
    val PLAN: List<ToolDefinition> =
        listOf(
            ToolDefinition(
                name = InspectionToolbox.ASK_ABOUT_PLAN,
                description =
                    "Ask the owner what you need to know about their drawing before you propose the plan: " +
                        "how many of something there are, how long a wall is, whether something is so, which " +
                        "of a few things something is. Never ask how thick or how big a column, a beam or a " +
                        "wall is: the app asks that itself. At most ${PlanQuestionLimits.MAX_PER_ROUND} short " +
                        "questions " +
                        "at a time, in the owner's language. Never state a length or a count yourself: ask, and " +
                        "the owner answers or says they do not know. After calling this, stop: you are asked " +
                        "again with the answers.",
                parameters =
                    objectSchema(
                        required = listOf("questions"),
                        "questions" to
                            listSchema(
                                "The questions, each one plain line.",
                                buildJsonObject {
                                    put("type", "object")
                                    put(
                                        "properties",
                                        buildJsonObject {
                                            put(
                                                "text",
                                                stringSchema("The question, one short line, no numbers with units."),
                                            )
                                            put("kind", enumSchema<PlanQuestionKind>())
                                            put(
                                                "choices",
                                                listSchema(
                                                    "Only for kind CHOICE: two to ${PlanQuestion.MAX_CHOICES} short answers.",
                                                    buildJsonObject { put("type", "string") },
                                                ),
                                            )
                                            put("answers", answersSchema())
                                            put(
                                                "wall",
                                                objectSchema(
                                                    required = listOf("a", "b"),
                                                    "a" to pointSchema(),
                                                    "b" to pointSchema(),
                                                ),
                                            )
                                        },
                                    )
                                    put(
                                        "required",
                                        buildJsonArray { listOf("text", "kind").forEach { add(JsonPrimitive(it)) } },
                                    )
                                    put("additionalProperties", false)
                                },
                            ),
                    ),
            ),
            ToolDefinition(
                name = InspectionToolbox.PROPOSE_PLAN_FROM_DRAWING,
                description =
                    "Propose what the owner's freehand drawing shows as a floor plan. Every coordinate is a " +
                        "fraction from 0 to 1 over the drawing, the same as the strokes you were given. Give " +
                        "shapes only: no measurements, no areas, no materials and no opinion on the building. " +
                        "If the drawing cannot be read as a floor plan, set unreadable to true and leave every " +
                        "list empty. The owner will check the proposal and correct it.",
                parameters =
                    objectSchema(
                        required = listOf("unreadable", "outline", "walls", "openings", "columns"),
                        "unreadable" to
                            buildJsonObject {
                                put("type", "boolean")
                                put("description", "True when the drawing cannot be read as a floor plan.")
                            },
                        "outline" to
                            listSchema(
                                "The corners of the outer outline of the building, in order, each once. At " +
                                    "most ${PlanProposal.MAX_OUTLINE_POINTS}.",
                                pointSchema(),
                            ),
                        "walls" to
                            listSchema(
                                "Straight walls, each from a to b, inside the outline or on it. EXTERIOR for a " +
                                    "wall on the outline, INTERIOR otherwise.",
                                objectSchema(
                                    required = listOf("a", "b", "kind"),
                                    "a" to pointSchema(),
                                    "b" to pointSchema(),
                                    "kind" to enumSchema<WallKind>(),
                                ),
                            ),
                        "openings" to
                            listSchema(
                                "Openings in walls. wall_index is the position of the wall in walls, from 0; " +
                                    "from and to are fractions along that wall from a (0) to b (1), from < to.",
                                objectSchema(
                                    required = listOf("wall_index", "from", "to", "kind"),
                                    "wall_index" to buildJsonObject { put("type", "integer") },
                                    "from" to fractionSchema(),
                                    "to" to fractionSchema(),
                                    "kind" to enumSchema<OpeningKind>(),
                                ),
                            ),
                        "columns" to listSchema("Columns, as points inside the outline or on it.", pointSchema()),
                        "stairs" to
                            listSchema(
                                "Optional. Where stairs are, one point per flight, inside the outline or on it, " +
                                    "only where the drawing or a stairs stamp shows them. At most " +
                                    "${PlanProposal.MAX_STAIRS}.",
                                pointSchema(),
                            ),
                        "beams" to
                            listSchema(
                                "Optional. Beams, each a straight stretch from a to b at the top of the " +
                                    "storey, inside the outline or on it, only where the drawing shows one or " +
                                    "the owner said the lines there are beams. A beam may run where a wall " +
                                    "also runs. No size. At most ${PlanProposal.MAX_BEAMS}.",
                                objectSchema(required = listOf("a", "b"), "a" to pointSchema(), "b" to pointSchema()),
                            ),
                        "storey" to
                            buildJsonObject {
                                put("type", "integer")
                                put(
                                    "description",
                                    "The storey the drawing shows, 1 for the ground floor. Leave out when it is not said.",
                                )
                            },
                    ),
            ),
        )

    private fun colourSchema(description: String): JsonObject =
        buildJsonObject {
            put("type", "object")
            put("description", description)
            putJsonObject("properties") {
                listOf("r", "g", "b").forEach { channel ->
                    putJsonObject(channel) {
                        put("type", "integer")
                        put("minimum", 0)
                        put("maximum", 255)
                    }
                }
            }
            put("required", buildJsonArray { listOf("r", "g", "b").forEach { add(JsonPrimitive(it)) } })
            put("additionalProperties", false)
        }

    /** What a question settles, for the questions whose answer the app keeps in a form of its own. */
    private fun answersSchema(): JsonObject =
        buildJsonObject {
            put("type", "string")
            put("enum", buildJsonArray { PlanQuestionSubject.entries.forEach { add(JsonPrimitive(it.name)) } })
            put(
                "description",
                "Only for a question that asks one of these, so the answer is kept as that fact: STOREYS " +
                    "(kind COUNT, how many storeys the building has), ROOF_SHAPE (kind CHOICE; leave choices " +
                    "out, the app offers flat or sloped), STOREYS_ALIKE (kind YES_NO, whether the other " +
                    "storeys have the same walls as the one drawn; only for a building of more than one " +
                    "storey), STRUCTURAL_SYSTEM (kind CHOICE; leave choices out, the app offers columns and " +
                    "beams, the walls themselves, or both: ask in plain words what holds the house up) or " +
                    "DOUBLE_LINES (kind CHOICE; leave choices out, the app offers walls, beams, or walls " +
                    "with a beam on top: ask what the pairs of lines drawn side by side are). Leave it out " +
                    "for every other question.",
            )
        }

    private fun fractionSchema(): JsonObject =
        buildJsonObject {
            put("type", "number")
            put("minimum", 0)
            put("maximum", 1)
        }

    private fun pointSchema(): JsonObject =
        objectSchema(required = listOf("x", "y"), "x" to fractionSchema(), "y" to fractionSchema())

    private fun listSchema(
        description: String,
        items: JsonObject,
    ): JsonObject =
        buildJsonObject {
            put("type", "array")
            put("description", description)
            put("items", items)
        }

    /** Where in the photo: a point or a box. Every member is optional in the schema; the toolbox checks the shape. */
    private fun locationSchema(): JsonObject =
        buildJsonObject {
            put("type", "object")
            put(
                "description",
                "Optional, only while analysing a photo: where in this photo the sign is. Either a point " +
                    "{x, y} or a box {left, top, right, bottom}. Every value is a fraction of the image from " +
                    "0 to 1, with 0,0 at the top-left corner, x to the right and y downwards. Approximate is " +
                    "fine. Leave it out when you cannot point at the sign in this photo; never guess.",
            )
            putJsonObject("properties") {
                listOf("x", "y", "left", "top", "right", "bottom").forEach { name ->
                    putJsonObject(name) {
                        put("type", "number")
                        put("minimum", 0)
                        put("maximum", 1)
                    }
                }
            }
            put("additionalProperties", false)
        }

    private inline fun <reified E : Enum<E>> names(): String =
        enumValues<E>().map { it.name }.filter { it != InspectionToolbox.UNKNOWN }.joinToString()

    private fun objectSchema(
        required: List<String>,
        vararg properties: Pair<String, JsonObject>,
    ): JsonObject =
        buildJsonObject {
            put("type", "object")
            put("properties", JsonObject(properties.toMap()))
            put("required", buildJsonArray { required.forEach { add(JsonPrimitive(it)) } })
            put("additionalProperties", false)
        }

    private fun stringSchema(description: String): JsonObject =
        buildJsonObject {
            put("type", "string")
            put("description", description)
        }

    private inline fun <reified E : Enum<E>> enumSchema(): JsonObject = enumSchema(enumValues<E>().map { it.name })

    private fun enumSchema(values: List<String>): JsonObject =
        buildJsonObject {
            put("type", "string")
            put("enum", buildJsonArray { values.forEach { add(JsonPrimitive(it)) } })
        }
}
