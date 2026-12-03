package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.Localized
import kotlinx.serialization.Serializable

/** Why the inspection plan asks for a photograph. */
@Serializable
enum class PhotoRequestReason {
    /** No photograph of this subject exists yet. */
    NOT_PHOTOGRAPHED,

    /** Every photograph of this subject was reviewed as unclear or insufficient. */
    RETAKE_NEEDED,
}

/** One photograph the screening still needs, with the reason and how to take it. */
@Serializable
data class PhotoRequest(
    val subject: ElementType,
    val reason: PhotoRequestReason,
    val purpose: String,
    val guidance: String,
)

/**
 * What is still missing to finish the visual part of a screening. Read by the UI and by the AI
 * agent, so both ask the owner for the same things.
 */
@Serializable
data class InspectionPlan(
    val requests: List<PhotoRequest>,
    /** True when a sign of possible immediate danger was reported: nobody should be sent to take photos. */
    val isSuspendedForSafety: Boolean = false,
) {
    /** True only when nothing else is requested and the plan was not cut short for safety. */
    val isComplete: Boolean
        get() = requests.isEmpty() && !isSuspendedForSafety
}

/**
 * Builds the inspection plan for [assessment]. Pure and deterministic: requests always come in the
 * same order, from the general view of the building to its details.
 *
 * A subject counts as covered when at least one of its photographs is sufficient or still waiting
 * for review. The expansion is requested unless the owner declared that there is none; an unknown
 * answer is not treated as "no".
 *
 * Which parts are requested follows the declared material. A building whose walls carry the weight
 * (adobe, or brick without columns) is not asked for columns, beams and beam-column joints it does
 * not rely on; its wall request asks for the corners and the meeting with the roof instead. When
 * the material is unknown everything is requested. A timber or a steel building is asked for the same
 * parts as any framed building, but in its own words: posts and their base, connections, braces and
 * roof timbers for timber; column bases, bolts, welds and braces for steel.
 *
 * [language] chooses the wording of each request; which photographs are requested never depends on it.
 */
fun inspectionPlanFor(
    assessment: BuildingAssessment,
    language: Language = Language.ENGLISH,
): InspectionPlan {
    if (assessment.observations.any { it.indicator.signalsImmediateDanger }) {
        return InspectionPlan(requests = emptyList(), isSuspendedForSafety = true)
    }
    // A photograph that does not show a home does not count as a photograph of its subject.
    val photosBySubject = assessment.evidence.filter { it.showsTheBuilding }.groupBy { it.subject }
    val wallBearing = assessment.profile.isWallBearing
    val subjects = plannedSubjectsFor(assessment.profile)
    val ownWording = MATERIAL_WORDING[assessment.profile.primaryMaterial].orEmpty()
    val requests =
        PLANNED_SUBJECTS
            .filter { it.subject in subjects }
            .map { if (wallBearing && it.subject == ElementType.WALL) WALL_OF_A_WALL_BEARING_BUILDING else it }
            .map { ownWording[it.subject] ?: it }
            .mapNotNull { planned ->
                val photos = photosBySubject[planned.subject].orEmpty()
                val reason =
                    when {
                        photos.isEmpty() -> PhotoRequestReason.NOT_PHOTOGRAPHED
                        photos.all { it.quality in LOW_EVIDENCE_QUALITIES } -> PhotoRequestReason.RETAKE_NEEDED
                        else -> null
                    }
                reason?.let { PhotoRequest(planned.subject, it, planned.purpose[language], planned.guidance[language]) }
            }
    return InspectionPlan(requests)
}

/**
 * The parts of the building the plan asks to photograph for [profile], in the order it asks for
 * them, whether or not they have been photographed yet. The expansion is left out only when the
 * owner declared that there is none, and a wall-bearing building has no frame to photograph.
 */
fun plannedSubjectsFor(profile: BuildingProfile): List<ElementType> =
    PLANNED_SUBJECTS
        .map { it.subject }
        .filter { it != ElementType.EXPANSION || profile.hasVerticalExpansion != Answer.NO }
        .filterNot { profile.isWallBearing && it in FRAME_SUBJECTS }

/** True when the declared material is one in which the walls, not a frame of columns and beams, carry the building. */
val BuildingProfile.isWallBearing: Boolean
    get() = primaryMaterial in WALL_BEARING_MATERIALS

internal data class PlannedSubject(
    val subject: ElementType,
    val purpose: Localized<String>,
    val guidance: Localized<String>,
)

/** Materials in which the walls, not a frame of columns and beams, carry the building. */
private val WALL_BEARING_MATERIALS = setOf(ConstructionMaterial.ADOBE, ConstructionMaterial.UNREINFORCED_MASONRY)

/** Parts of a frame, which a wall-bearing building is not asked to photograph. */
private val FRAME_SUBJECTS = setOf(ElementType.COLUMN, ElementType.BEAM, ElementType.JOINT)

internal const val SAFE_PLACE = "Take it from a safe, accessible place"
internal const val SAFE_PLACE_ES = "Tómala desde un lugar seguro y accesible"

/** Requests worded for one material, by the part they replace. Materials not listed use the general wording. */
private val MATERIAL_WORDING: Map<ConstructionMaterial, Map<ElementType, PlannedSubject>> =
    mapOf(
        ConstructionMaterial.TIMBER to TIMBER_SUBJECTS.associateBy { it.subject },
        ConstructionMaterial.STEEL to STEEL_SUBJECTS.associateBy { it.subject },
    )

private val PLANNED_SUBJECTS =
    listOf(
        PlannedSubject(
            subject = ElementType.FACADE,
            purpose =
                Localized(
                    english =
                        "Shows the overall shape of the building: number of storeys, openings and whether one " +
                            "storey looks different from the others.",
                    spanish =
                        "Muestra la forma general del edificio: número de pisos, aberturas y si algún piso " +
                            "se ve distinto de los demás.",
                ),
            guidance =
                Localized(
                    english = "$SAFE_PLACE across the street, with the whole front of the building in the frame.",
                    spanish =
                        "$SAFE_PLACE_ES al otro lado de la calle, con todo el frente del edificio en el encuadre.",
                ),
        ),
        PlannedSubject(
            subject = ElementType.COLUMN,
            purpose =
                Localized(
                    english =
                        "Where a building has columns, they carry weight down to the ground, so visible " +
                            "damage in them deserves a close look by a professional.",
                    spanish =
                        "Donde un edificio tiene columnas, estas llevan peso hasta el suelo, así que un daño " +
                            "visible en ellas merece que un profesional lo mire con atención.",
                ),
            guidance =
                Localized(
                    english = "$SAFE_PLACE, showing a ground-floor column from base to top, and its base up close.",
                    spanish =
                        "$SAFE_PLACE_ES, mostrando una columna del primer piso desde la base hasta arriba, y " +
                            "su base de cerca.",
                ),
        ),
        PlannedSubject(
            subject = ElementType.BEAM,
            purpose =
                Localized(
                    english = "Beams carry the floors to the columns; cracks, sagging or exposed steel show there.",
                    spanish =
                        "Las vigas llevan el peso de los pisos a las columnas; ahí se notan las grietas, " +
                            "las deflexiones o el acero expuesto.",
                ),
            guidance =
                Localized(
                    english = "$SAFE_PLACE, showing a beam along its length and where it meets a column.",
                    spanish = "$SAFE_PLACE_ES, mostrando una viga a lo largo y el punto donde se une con una columna.",
                ),
        ),
        PlannedSubject(
            subject = ElementType.WALL,
            purpose =
                Localized(
                    english = "Walls show crack patterns and whether the masonry is framed by columns and beams.",
                    spanish =
                        "Los muros muestran los patrones de grietas y si los muros de ladrillo (albañilería) " +
                            "están enmarcados por columnas y vigas.",
                ),
            guidance =
                Localized(
                    english = "$SAFE_PLACE, showing a whole wall including its corners and any window or door.",
                    spanish =
                        "$SAFE_PLACE_ES, mostrando un muro completo con sus esquinas y cualquier ventana o puerta.",
                ),
        ),
        PlannedSubject(
            subject = ElementType.JOINT,
            purpose =
                Localized(
                    english = "The meeting point of beams and columns is where damage tends to concentrate.",
                    spanish = "En la unión entre vigas y columnas es donde el daño tiende a concentrarse.",
                ),
            guidance =
                Localized(
                    english = "$SAFE_PLACE, showing closely where a beam meets a column.",
                    spanish = "$SAFE_PLACE_ES, mostrando de cerca el punto donde una viga se une con una columna.",
                ),
        ),
        PlannedSubject(
            subject = ElementType.EXPANSION,
            purpose =
                Localized(
                    english =
                        "Added storeys change the load on the original structure; the photo shows how the newer " +
                            "part sits on the older one.",
                    spanish =
                        "Los pisos agregados cambian la carga sobre la estructura original; la foto muestra " +
                            "cómo la parte más nueva se apoya sobre la más antigua.",
                ),
            guidance =
                Localized(
                    english =
                        "$SAFE_PLACE, showing the upper storeys and the line where newer and older construction meet.",
                    spanish =
                        "$SAFE_PLACE_ES, mostrando los pisos superiores y la línea donde se juntan la " +
                            "construcción nueva y la antigua.",
                ),
        ),
        PlannedSubject(
            subject = ElementType.ADJACENT_BUILDING,
            purpose =
                Localized(
                    english =
                        "Shows how close the neighbouring buildings are and whether their floors line up with " +
                            "this building's floors.",
                    spanish =
                        "Muestra qué tan cerca están los edificios vecinos y si sus pisos coinciden en altura " +
                            "con los de este edificio.",
                ),
            guidance =
                Localized(
                    english = "$SAFE_PLACE in the street, showing the side where this building meets its neighbour.",
                    spanish =
                        "$SAFE_PLACE_ES en la calle, mostrando el lado donde este edificio se junta con su vecino.",
                ),
        ),
    )

private val WALL_OF_A_WALL_BEARING_BUILDING =
    PlannedSubject(
        subject = ElementType.WALL,
        purpose =
            Localized(
                english =
                    "In this kind of building the walls carry the weight. The photo shows crack patterns, " +
                        "how the wall meets the walls beside it and how it meets the roof.",
                spanish =
                    "En este tipo de edificio los muros llevan el peso. La foto muestra los patrones de " +
                        "grietas, cómo el muro se une con los muros de al lado y cómo se une con el techo.",
            ),
        guidance =
            Localized(
                english =
                    "$SAFE_PLACE, showing a whole wall from the floor to the roof, with a corner where it " +
                        "meets another wall.",
                spanish =
                    "$SAFE_PLACE_ES, mostrando un muro completo desde el piso hasta el techo, con una esquina " +
                        "donde se une con otro muro.",
            ),
    )
