package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.text

/*
 * The other two rules built on what the owner knows: the ground the building stands on and weight
 * that was added. See HistoryRules.kt for what these rules have in common.
 */

/** The ground the building stands on: a slope, a cut, fill, or an excavation or lost ground beside it. */
object SiteConditionRule : AssessmentRule {
    override val id = "site-condition"

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> {
        val history = assessment.profile.history
        val excavation = history.excavationOrLostGroundBeside
        val slope = history.onSlopeCutOrFill
        if (excavation != Answer.YES && slope != Answer.YES) return emptyList()
        val lostSupport = excavation == Answer.YES
        val description =
            listOfNotNull(
                language
                    .text(
                        english =
                            "The owner declares that there is a recent excavation right next to the building, " +
                                "or that ground beside it has washed away or fallen.",
                        spanish =
                            "El propietario declara que hay una excavación reciente justo al lado del edificio, " +
                                "o que el terreno de al lado se ha lavado o caído.",
                    ).takeIf { lostSupport },
                language
                    .text(
                        english =
                            "The owner declares that the building is on a slope, at the edge of a cut in the " +
                                "ground, or on filled ground.",
                        spanish =
                            "El propietario declara que el edificio está en una ladera, al borde de un corte " +
                                "del terreno o sobre relleno.",
                    ).takeIf { slope == Answer.YES },
            ).joinToString(" ")
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title =
                    if (lostSupport) {
                        language.text(
                            english = "Excavation or lost ground next to the building, as declared",
                            spanish = "Excavación o terreno perdido al lado del edificio, según lo declarado",
                        )
                    } else {
                        language.text(
                            english = "Building on a slope, at a cut or on filled ground, as declared",
                            spanish = "Edificio en ladera, al borde de un corte o sobre relleno, según lo declarado",
                        )
                    },
                description = description,
                // Ground that was just taken away is a change that may still be going on; a slope or
                // fill alone is a condition the building may have been built for.
                priority =
                    if (lostSupport) {
                        InspectionPriority.HIGH_INSPECTION_PRIORITY
                    } else {
                        InspectionPriority.FURTHER_INVESTIGATION_REQUIRED
                    },
                element = ElementType.FOUNDATION,
                sources = DECLARED_SOURCES,
                technicalBasis =
                    language.text(
                        english =
                            "A building depends on the ground under and beside its foundation. An excavation " +
                                "next to it, or ground that washed away or fell, can take away support the " +
                                "foundation relied on. A slope, the edge of a cut or filled ground can move " +
                                "or settle unevenly over time, more so with water. None of this can be " +
                                "judged from photographs of the building.",
                        spanish =
                            "Un edificio depende del terreno que está debajo y al lado de su cimentación. Una " +
                                "excavación al lado, o terreno que se lavó o se cayó, puede quitarle a la " +
                                "cimentación un apoyo con el que contaba. Una ladera, el borde de un corte o " +
                                "un relleno pueden moverse o asentarse de forma desigual con el tiempo, más " +
                                "aún con agua. Nada de esto se puede juzgar con fotografías del edificio.",
                    ),
                hypotheses =
                    if (lostSupport) {
                        language.text(
                            english =
                                listOf(
                                    "The excavation or lost ground may have taken support away from the foundation.",
                                    "The excavation may be shored and designed so that the building is not affected.",
                                    "The ground may still be moving.",
                                ),
                            spanish =
                                listOf(
                                    "La excavación o el terreno perdido pueden haberle quitado apoyo a la cimentación.",
                                    "La excavación puede estar apuntalada y diseñada para no afectar al edificio.",
                                    "El terreno puede seguir moviéndose.",
                                ),
                        )
                    } else {
                        language.text(
                            english =
                                listOf(
                                    "The foundation may have been designed for this ground.",
                                    "The ground may be moving or settling slowly, more so with water.",
                                    "A retaining wall, if there is one, may or may not have been designed for " +
                                        "the weight of the building.",
                                ),
                            spanish =
                                listOf(
                                    "La cimentación puede haber sido diseñada para este terreno.",
                                    "El terreno puede estar moviéndose o asentándose lentamente, más aún con agua.",
                                    "Un muro de contención, si lo hay, puede o no haber sido diseñado para el " +
                                        "peso del edificio.",
                                ),
                        )
                    },
                limitations = listOf(DECLARED_LIMITATION[language], FOUNDATION_LIMITATION[language]),
                missingInformation =
                    listOfNotNull(
                        language.text(
                            english = "Foundation type and depth, and the kind of ground.",
                            spanish = "Tipo y profundidad de la cimentación, y tipo de terreno.",
                        ),
                        language.text(
                            english = "Distance from the building to the excavation, cut or slope.",
                            spanish = "Distancia del edificio a la excavación, al corte o a la ladera.",
                        ),
                        language.text(
                            english = "Whether a retaining wall or shoring exists, and who designed it.",
                            spanish = "Si existe un muro de contención o un apuntalamiento, y quién lo diseñó.",
                        ),
                        language
                            .text(
                                english =
                                    "Whether there is a recent excavation or lost ground next to the building.",
                                spanish = "Si hay una excavación reciente o terreno perdido al lado del edificio.",
                            ).takeIf { excavation == Answer.UNKNOWN },
                        language
                            .text(
                                english =
                                    "Whether the building is on a slope, at the edge of a cut or on filled ground.",
                                spanish =
                                    "Si el edificio está en una ladera, al borde de un corte del terreno o " +
                                        "sobre relleno.",
                            ).takeIf { slope == Answer.UNKNOWN },
                    ),
                recommendedVerification =
                    if (lostSupport) {
                        language.text(
                            english =
                                "Have a structural or geotechnical engineer assess the site soon. Keep away " +
                                    "from the edge of the excavation or of the fallen ground.",
                            spanish =
                                "Haz que un ingeniero estructural o geotécnico evalúe pronto el lugar. Mantente " +
                                    "lejos del borde de la excavación o del terreno caído.",
                        )
                    } else {
                        language.text(
                            english =
                                "Ask a structural or geotechnical engineer whether the site needs to be " +
                                    "assessed. Do not go to the edge of a cut or a slope to check it yourself.",
                            spanish =
                                "Pregunta a un ingeniero estructural o geotécnico si hace falta evaluar el " +
                                    "lugar. No vayas al borde de un corte o de una ladera para revisarlo tú.",
                        )
                    },
            ),
        )
    }
}

/** Weight the owner declares was added, or a floor now used for storage. */
object AddedLoadRule : AssessmentRule {
    override val id = "added-load"

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> {
        val history = assessment.profile.history
        val upper = history.addedLoadIsOnAnUpperFloor
        // Declared to be on the ground: it does not sit on a floor or a roof, so this rule has nothing to say.
        if (history.heavyLoadAdded != Answer.YES || upper == Answer.NO) return emptyList()
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title =
                    language.text(
                        english = "Heavy load added or change of use, as declared",
                        spanish = "Carga pesada agregada o cambio de uso, según lo declarado",
                    ),
                description =
                    language.text(
                        english =
                            "The owner declares that something heavy was added, or that a floor is now used " +
                                "for storage.",
                        spanish =
                            "El propietario declara que se agregó algo pesado, o que algún piso se usa ahora " +
                                "como depósito.",
                    ) +
                        if (upper == Answer.YES) {
                            language.text(
                                english = " It is on an upper floor or on the roof.",
                                spanish = " Está en un piso alto o en el techo.",
                            )
                        } else {
                            language.text(
                                english = " Where in the building it is has not been declared.",
                                spanish = " No se ha declarado en qué parte del edificio está.",
                            )
                        },
                priority =
                    if (upper == Answer.YES) {
                        InspectionPriority.HIGH_INSPECTION_PRIORITY
                    } else {
                        InspectionPriority.FURTHER_INVESTIGATION_REQUIRED
                    },
                element = ElementType.WHOLE_BUILDING,
                sources = DECLARED_SOURCES,
                technicalBasis =
                    language.text(
                        english =
                            "Floors and roofs are built for the weight expected in their original use. Stored " +
                                "goods, a full water tank, machinery or a heavier roof can weigh much more " +
                                "than people and furniture, and weight added high in a building also " +
                                "increases what an earthquake demands of it. Whether the floor and what " +
                                "supports it were meant for that weight is not known.",
                        spanish =
                            "Los pisos y los techos se construyen para el peso previsto en su uso original. La " +
                                "mercadería almacenada, un tanque de agua lleno, la maquinaria o un techo " +
                                "más pesado pueden pesar mucho más que las personas y los muebles, y el " +
                                "peso agregado en lo alto de un edificio también aumenta lo que un sismo le " +
                                "exige. No se sabe si el piso y lo que lo sostiene fueron previstos para " +
                                "ese peso.",
                    ),
                hypotheses =
                    language.text(
                        english =
                            listOf(
                                "The floor or roof and what supports it may have been designed for this weight.",
                                "The added weight may be more than the floor or roof was intended for.",
                                "The weight may sit on a spot that is not directly over walls, beams or columns.",
                            ),
                        spanish =
                            listOf(
                                "El piso o el techo y lo que los sostiene pueden haber sido diseñados para este peso.",
                                "El peso agregado puede ser mayor que el previsto para el piso o el techo.",
                                "El peso puede estar en un punto que no queda directamente sobre muros, vigas " +
                                    "o columnas.",
                            ),
                    ),
                limitations =
                    listOf(
                        DECLARED_LIMITATION[language],
                        language.text(
                            english = "The weight of what was added was not measured or estimated.",
                            spanish = "El peso de lo que se agregó no se midió ni se estimó.",
                        ),
                    ),
                missingInformation =
                    listOfNotNull(
                        language.text(
                            english = "What was added, roughly how heavy it is and where exactly it sits.",
                            spanish = "Qué se agregó, más o menos cuánto pesa y dónde está exactamente.",
                        ),
                        language.text(
                            english = "What the floor or roof was originally built for.",
                            spanish = "Para qué se construyó originalmente el piso o el techo.",
                        ),
                        language
                            .text(
                                english = "Whether it is on an upper floor or on the roof.",
                                spanish = "Si está en un piso alto o en el techo.",
                            ).takeIf { upper == Answer.UNKNOWN },
                    ),
                recommendedVerification =
                    language.text(
                        english =
                            "Ask a structural engineer to review whether the floor or roof and what supports " +
                                "it were meant for the added weight. Do not add more weight meanwhile.",
                        spanish =
                            "Pide a un ingeniero estructural que revise si el piso o el techo y lo que los " +
                                "sostiene fueron previstos para el peso agregado. Mientras tanto, no " +
                                "agregues más peso.",
                    ),
            ),
        )
    }
}
