package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.Localized

/*
 * Rules built on the context questions: water, decay and weight where the building stands. Like the
 * history rules they fire only on a "yes" to a question that is asked for this building, they rest
 * on the owner's word alone, and they say what a professional should check, never what is wrong.
 * None of them looks at the name of a place: only at what the owner answered.
 */

/** One finding for a "yes" to one [ContextQuestion]. It only carries text; the logic is the same for all. */
internal class ContextRule(
    override val id: String,
    private val question: ContextQuestion,
    private val element: ElementType,
    private val title: Localized<String>,
    private val description: Localized<String>,
    private val technicalBasis: Localized<String>,
    private val hypotheses: Localized<List<String>>,
    private val missingInformation: Localized<List<String>>,
    private val recommendedVerification: Localized<String>,
) : AssessmentRule {
    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> {
        if (assessment.profile.contextAnswer(question) != Answer.YES) return emptyList()
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title = title[language],
                description = description[language],
                priority = InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
                element = element,
                sources = DECLARED_SOURCES,
                technicalBasis = technicalBasis[language],
                hypotheses = hypotheses[language],
                limitations = listOf(DECLARED_LIMITATION[language], CONTEXT_LIMITATION[language]),
                missingInformation = missingInformation[language],
                recommendedVerification = recommendedVerification[language],
            ),
        )
    }
}

private val CONTEXT_LIMITATION =
    Localized(
        english =
            "How far water, decay or rust has gone, and what it means for this building, cannot be told " +
                "from an answer or from a photograph.",
        spanish =
            "Hasta dónde han llegado el agua, la pudrición o el óxido, y qué significa eso para este " +
                "edificio, no se puede saber con una respuesta ni con una fotografía.",
    )

object FloodingOrWaterNearbyRule : AssessmentRule by ContextRule(
    id = "flooding-or-water-nearby",
    question = ContextQuestion.FLOODING_OR_WATER_NEARBY,
    element = ElementType.FOUNDATION,
    title =
        Localized(
            english = "Flooding or a river close to the building, as declared",
            spanish = "Inundación o un río cerca del edificio, según lo declarado",
        ),
    description =
        Localized(
            english =
                "The owner declares that the site floods in heavy rain, or that the building is close " +
                    "to a river or a stream.",
            spanish =
                "El propietario declara que el lugar se inunda cuando llueve fuerte, o que el edificio " +
                    "está cerca de un río o una quebrada.",
        ),
    technicalBasis =
        Localized(
            english =
                "Water that stands against a building or runs past it can soften the ground under the " +
                    "foundation or carry it away, and it keeps the lower part of walls and posts wet. " +
                    "A river bank can also move. What the foundation is and what it rests on cannot " +
                    "be seen from above the ground.",
            spanish =
                "El agua que se queda contra un edificio o que corre a su lado puede ablandar el terreno " +
                    "bajo la cimentación o llevárselo, y mantiene mojada la parte baja de muros y " +
                    "postes. La orilla de un río también puede moverse. Qué cimentación hay y sobre " +
                    "qué se apoya no se puede ver desde encima del suelo.",
        ),
    hypotheses =
        Localized(
            english =
                listOf(
                    "The building may have been raised or founded with this water in mind.",
                    "Water may have softened or carried away ground under or beside the foundation.",
                    "The lower part of the structure may stay wet for long periods.",
                ),
            spanish =
                listOf(
                    "El edificio puede haber sido elevado o cimentado pensando en esta agua.",
                    "El agua puede haber ablandado o arrastrado terreno bajo la cimentación o a su lado.",
                    "La parte baja de la estructura puede permanecer mojada por largos periodos.",
                ),
        ),
    missingInformation =
        Localized(
            english =
                listOf(
                    "How high the water has reached and how often.",
                    "Foundation type and depth, and the kind of ground.",
                    "Distance from the building to the river bank or stream.",
                ),
            spanish =
                listOf(
                    "Hasta qué altura ha llegado el agua y con qué frecuencia.",
                    "Tipo y profundidad de la cimentación, y tipo de terreno.",
                    "Distancia del edificio a la orilla del río o de la quebrada.",
                ),
        ),
    recommendedVerification =
        Localized(
            english =
                "Ask a structural or geotechnical engineer to check the foundation and the ground around " +
                    "it with flooding in mind. Do not go near a river bank or moving water to look.",
            spanish =
                "Pide a un ingeniero estructural o geotécnico que revise la cimentación y el terreno a " +
                    "su alrededor teniendo en cuenta las inundaciones. No te acerques a la orilla de " +
                    "un río ni al agua en movimiento para mirar.",
        ),
)

object TimberDecayRule : AssessmentRule by ContextRule(
    id = "timber-ground-contact-or-decay",
    question = ContextQuestion.TIMBER_GROUND_CONTACT_OR_DECAY,
    element = ElementType.COLUMN,
    title =
        Localized(
            english = "Timber in contact with the ground, or with rot or insect damage, as declared",
            spanish = "Madera en contacto con el suelo, o con pudrición o daño de insectos, según lo declarado",
        ),
    description =
        Localized(
            english =
                "The owner declares that timber posts or walls touch the ground directly, or that some " +
                    "timber shows rot or insect damage.",
            spanish =
                "El propietario declara que hay postes o muros de madera que tocan directamente el " +
                    "suelo, o que alguna madera muestra pudrición o daño de insectos.",
        ),
    technicalBasis =
        Localized(
            english =
                "Timber that stays damp can rot, and damp or unprotected timber can be eaten by insects. " +
                    "Both are often found where a post meets the ground and at connections, and both " +
                    "can hollow a piece out while its surface still looks whole.",
            spanish =
                "La madera que permanece húmeda puede pudrirse, y la madera húmeda o sin protección " +
                    "puede ser atacada por insectos. Ambas cosas se encuentran a menudo donde un poste " +
                    "toca el suelo y en las uniones, y ambas pueden vaciar una pieza por " +
                    "dentro mientras su superficie todavía se ve entera.",
        ),
    hypotheses =
        Localized(
            english =
                listOf(
                    "The timber may be of a durable kind or treated, and still sound inside.",
                    "Posts may have lost part of their section at or just below the ground.",
                    "Connections may have loosened where the timber around them decayed.",
                ),
            spanish =
                listOf(
                    "La madera puede ser de un tipo durable o estar tratada, y seguir sana por dentro.",
                    "Los postes pueden haber perdido parte de su sección a ras del suelo o justo debajo.",
                    "Las uniones pueden haberse aflojado donde la madera a su alrededor se deterioró.",
                ),
        ),
    missingInformation =
        Localized(
            english =
                listOf(
                    "Which pieces are affected and whether they carry the roof or a floor.",
                    "The kind of timber and whether it was treated.",
                    "The condition of the timber inside and below the ground.",
                ),
            spanish =
                listOf(
                    "Qué piezas están afectadas y si sostienen el techo o un piso.",
                    "El tipo de madera y si fue tratada.",
                    "El estado de la madera por dentro y bajo el suelo.",
                ),
        ),
    recommendedVerification =
        Localized(
            english =
                "Ask a structural engineer, or another qualified professional with experience in timber " +
                    "buildings, to check the base of the posts, the connections and the roof timbers. " +
                    "Do not cut, dig around or load " +
                    "the affected pieces to test them.",
            spanish =
                "Pide a un ingeniero estructural, o a otro profesional calificado con experiencia en " +
                    "construcciones de madera, que revise la base de los postes, las uniones y la " +
                    "madera del techo. No cortes, " +
                    "no excaves alrededor ni cargues las piezas afectadas para probarlas.",
        ),
)

object EarthenWallBaseRule : AssessmentRule by ContextRule(
    id = "earthen-wall-base-wet",
    question = ContextQuestion.EARTHEN_WALL_BASE_WET,
    element = ElementType.WALL,
    title =
        Localized(
            english = "Base of adobe or earth walls wet or worn, as declared",
            spanish = "Base de muros de adobe o tierra mojada o desgastada, según lo declarado",
        ),
    description =
        Localized(
            english =
                "The owner declares that the base of the adobe or earth walls gets wet from rain or " +
                    "from the ground, or is worn away near the ground.",
            spanish =
                "El propietario declara que la base de los muros de adobe o tierra se moja con la " +
                    "lluvia o con el suelo, o está desgastada cerca del suelo.",
        ),
    technicalBasis =
        Localized(
            english =
                "Adobe and earth can soften when they are wet and can wear away with running or " +
                    "splashing water. The base of the wall carries the whole wall above it, so a base " +
                    "that is damp or has lost thickness deserves a look by someone who knows this " +
                    "kind of construction.",
            spanish =
                "El adobe y la tierra pueden ablandarse cuando se mojan y desgastarse con el agua " +
                    "que corre o salpica. La base del muro sostiene todo el muro que tiene encima, " +
                    "así que una base húmeda o que perdió espesor merece que la mire alguien que " +
                    "conozca este tipo de construcción.",
        ),
    hypotheses =
        Localized(
            english =
                listOf(
                    "The wall may stand on a stone or concrete base that keeps the earth dry.",
                    "The base may have lost part of its thickness along some stretches.",
                    "Dampness may be rising from the ground into the wall.",
                ),
            spanish =
                listOf(
                    "El muro puede estar sobre una base de piedra o concreto que mantiene seca la tierra.",
                    "La base puede haber perdido parte de su espesor en algunos tramos.",
                    "La humedad puede estar subiendo del suelo al muro.",
                ),
        ),
    missingInformation =
        Localized(
            english =
                listOf(
                    "Which walls are affected and along how much of their length.",
                    "Whether the walls stand on a base of stone or concrete.",
                    "Where the water comes from: the roof edge, the street, the ground.",
                ),
            spanish =
                listOf(
                    "Qué muros están afectados y en cuánta de su longitud.",
                    "Si los muros están sobre una base de piedra o concreto.",
                    "De dónde viene el agua: el borde del techo, la calle, el suelo.",
                ),
        ),
    recommendedVerification =
        Localized(
            english =
                "Ask a structural engineer with experience in earthen buildings to check the base of the " +
                    "walls and how water reaches it. Do not scrape or dig into the wall to test it.",
            spanish =
                "Pide a un ingeniero estructural con experiencia en construcciones de tierra que revise " +
                    "la base de los muros y cómo les llega el agua. No raspes ni excaves el muro " +
                    "para probarlo.",
        ),
)

object HeavyRoofOnEarthenWallsRule : AssessmentRule by ContextRule(
    id = "heavy-roof-on-earthen-walls",
    question = ContextQuestion.HEAVY_ROOF_ON_EARTHEN_WALLS,
    element = ElementType.WHOLE_BUILDING,
    title =
        Localized(
            english = "Heavy roof on adobe or earth walls, as declared",
            spanish = "Techo pesado sobre muros de adobe o tierra, según lo declarado",
        ),
    description =
        Localized(
            english = "The owner declares that the roof over the adobe or earth walls is a heavy one.",
            spanish = "El propietario declara que el techo sobre los muros de adobe o tierra es pesado.",
        ),
    technicalBasis =
        Localized(
            english =
                "Weight high in a building adds to what an earthquake asks of the walls below it. " +
                    "How the roof rests on the walls, and whether anything ties the walls together " +
                    "at the top, also matters and is usually hidden.",
            spanish =
                "El peso en lo alto de un edificio aumenta lo que un sismo les exige a los muros que " +
                    "están debajo. Cómo se apoya el techo sobre los muros, y si algo amarra los " +
                    "muros entre sí en la parte alta, también importa y suele estar oculto.",
        ),
    hypotheses =
        Localized(
            english =
                listOf(
                    "The walls may be tied together at the top by a beam the roof rests on.",
                    "The roof may rest on the walls without anything tying them together.",
                    "The roof may have been made heavier than the one the walls were built for.",
                ),
            spanish =
                listOf(
                    "Los muros pueden estar amarrados en la parte alta por una viga sobre la que se apoya el techo.",
                    "El techo puede apoyarse sobre los muros sin nada que los amarre entre sí.",
                    "El techo puede haberse hecho más pesado que aquel para el que se construyeron los muros.",
                ),
        ),
    missingInformation =
        Localized(
            english =
                listOf(
                    "What the roof is made of and whether it was changed.",
                    "How the roof rests on the walls and whether a beam runs along their top.",
                ),
            spanish =
                listOf(
                    "De qué está hecho el techo y si fue cambiado.",
                    "Cómo se apoya el techo sobre los muros y si hay una viga a lo largo de su parte alta.",
                ),
        ),
    recommendedVerification =
        Localized(
            english =
                "Ask a structural engineer with experience in earthen buildings to review the roof and " +
                    "how it meets the walls. Do not add weight to the roof meanwhile.",
            spanish =
                "Pide a un ingeniero estructural con experiencia en construcciones de tierra que revise " +
                    "el techo y cómo se une con los muros. Mientras tanto, no agregues peso al techo.",
        ),
)

object RustNearTheSeaRule : AssessmentRule by ContextRule(
    id = "rust-near-the-sea",
    question = ContextQuestion.RUST_NEAR_THE_SEA,
    element = ElementType.WHOLE_BUILDING,
    title =
        Localized(
            english = "Rust visible in a building near the sea, as declared",
            spanish = "Óxido visible en un edificio cerca del mar, según lo declarado",
        ),
    description =
        Localized(
            english =
                "The owner declares that the building is close to the sea and that rust stains or " +
                    "rusted steel bars can be seen in it.",
            spanish =
                "El propietario declara que el edificio está cerca del mar y que en él se ven manchas " +
                    "de óxido o barras de acero oxidadas.",
        ),
    technicalBasis =
        Localized(
            english =
                "Salt carried by sea air can speed up the rusting of steel, including the bars inside " +
                    "concrete. Rust takes up more room than the steel it comes from, so it can crack " +
                    "the concrete around a bar and let more salt and water in. How much steel has " +
                    "been lost cannot be judged from stains on the surface.",
            spanish =
                "La sal que trae el aire del mar puede acelerar la oxidación del acero, incluidas las " +
                    "barras que están dentro del concreto. El óxido ocupa más espacio que el acero del " +
                    "que proviene, así que puede agrietar el concreto alrededor de la barra y dejar entrar más " +
                    "sal y agua. Cuánto acero se ha perdido no se puede juzgar por las manchas de la " +
                    "superficie.",
        ),
    hypotheses =
        Localized(
            english =
                listOf(
                    "The rust may be limited to the surface or to parts that carry no weight.",
                    "Steel bars inside columns, beams or slabs may be rusting where it cannot be seen.",
                    "Concrete may be cracking or coming loose over rusting bars.",
                ),
            spanish =
                listOf(
                    "El óxido puede limitarse a la superficie o a partes que no sostienen peso.",
                    "Las barras de acero dentro de columnas, vigas o losas pueden estar oxidándose " +
                        "donde no se ve.",
                    "El concreto puede estar agrietándose o desprendiéndose sobre barras oxidadas.",
                ),
        ),
    missingInformation =
        Localized(
            english =
                listOf(
                    "Which parts show rust and whether they carry weight.",
                    "How long the rust has been visible and whether it is spreading.",
                ),
            spanish =
                listOf(
                    "Qué partes muestran óxido y si sostienen peso.",
                    "Desde cuándo se ve el óxido y si se está extendiendo.",
                ),
        ),
    recommendedVerification =
        Localized(
            english =
                "Ask a structural engineer to check the parts that show rust and to say whether the " +
                    "steel inside needs to be examined. Do not chip concrete away to look.",
            spanish =
                "Pide a un ingeniero estructural que revise las partes que muestran óxido y que diga si " +
                    "hace falta examinar el acero que está dentro. No piques el concreto para mirar.",
        ),
)

/** The context rules, in the order of their questions. */
internal val CONTEXT_RULES: List<AssessmentRule> =
    listOf(
        FloodingOrWaterNearbyRule,
        TimberDecayRule,
        EarthenWallBaseRule,
        HeavyRoofOnEarthenWallsRule,
        RustNearTheSeaRule,
    )
