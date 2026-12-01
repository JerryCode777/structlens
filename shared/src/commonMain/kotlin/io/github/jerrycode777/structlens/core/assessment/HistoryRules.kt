package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.Localized
import io.github.jerrycode777.structlens.core.domain.text

/*
 * Rules built on what the owner knows and a photograph does not show: damage that is new, parts
 * that were removed, the ground the building stands on, and weight that was added.
 *
 * They fire only on a "yes". An unknown answer never produces one of these findings; it is listed
 * among the report's unknowns instead. None of them sends the owner to look closer: nothing here
 * may lead anyone towards damage, an edge or an excavation.
 */

internal val DECLARED_SOURCES = setOf(InformationSource.OWNER_DECLARED, InformationSource.RULE_ENGINE)

internal val DECLARED_LIMITATION =
    Localized(
        english = "This finding rests on what the owner remembers and declared. Nobody observed or verified it.",
        spanish =
            "Este hallazgo se apoya en lo que el propietario recuerda y declaró. Nadie lo observó ni lo verificó.",
    )

/** The owner's note shown as the owner's words, or nothing when there is none. */
private fun ownerNote(
    note: String?,
    language: Language,
): String =
    note
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let { language.text(english = " Owner's note: “$it”", spanish = " Nota del propietario: «$it»") }
        .orEmpty()

/** Damage the owner declares to be recent, growing or to have followed an event. */
object NewOrGrowingDamageRule : AssessmentRule {
    override val id = "new-or-growing-damage"

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> {
        val history = assessment.profile.history
        if (history.damageNewOrGrowing != Answer.YES) return emptyList()
        val event = history.damageFollowedAnEvent
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title =
                    if (event == Answer.YES) {
                        language.text(
                            english = "Damage that appeared after an event, as declared",
                            spanish = "Daño que apareció después de un evento, según lo declarado",
                        )
                    } else {
                        language.text(
                            english = "Damage that is new or growing, as declared",
                            spanish = "Daño nuevo o que crece, según lo declarado",
                        )
                    },
                description =
                    language.text(
                        english = "The owner declares that a crack or other damage appeared recently or has got bigger",
                        spanish = "El propietario declara que una grieta u otro daño apareció hace poco o ha crecido",
                    ) +
                        when (event) {
                            Answer.YES -> {
                                language.text(
                                    english =
                                        ", and that it appeared after an event such as an earthquake, heavy " +
                                            "rain, an impact, a fire or building works nearby.",
                                    spanish =
                                        ", y que apareció después de un evento como un sismo, lluvias fuertes, " +
                                            "un golpe, un incendio u obras cercanas.",
                                )
                            }

                            Answer.NO -> {
                                language.text(
                                    english = ", and that it did not follow any particular event.",
                                    spanish = ", y que no siguió a ningún evento en particular.",
                                )
                            }

                            Answer.UNKNOWN -> {
                                language.text(
                                    english = ". Whether it followed a particular event is not known.",
                                    spanish = ". No se sabe si siguió a algún evento en particular.",
                                )
                            }
                        } + ownerNote(history.damageNote, language),
                priority = InspectionPriority.HIGH_INSPECTION_PRIORITY,
                element = ElementType.WHOLE_BUILDING,
                sources = DECLARED_SOURCES,
                technicalBasis =
                    language.text(
                        english =
                            "Damage that is old and unchanged and damage that is new or still changing are " +
                                "different situations: change means that whatever caused it may still be " +
                                "acting. Damage that follows an event shows that the event affected the " +
                                "building, and other effects of it may not be visible. A photograph shows " +
                                "one moment and cannot tell which case this is.",
                        spanish =
                            "Un daño antiguo que no cambia y un daño nuevo o que sigue cambiando son situaciones " +
                                "distintas: el cambio significa que lo que lo causó puede seguir actuando. " +
                                "Un daño que aparece después de un evento muestra que el evento afectó al " +
                                "edificio, y otros efectos pueden no ser visibles. Una fotografía muestra un " +
                                "solo momento y no puede decir cuál de los casos es este.",
                    ),
                hypotheses =
                    language.text(
                        english =
                            listOf(
                                "The cause may still be acting, for example ground movement, water or added weight.",
                                "The event may have affected parts of the building that show no visible sign.",
                                "The damage may be in the finishes only, or may be older and only noticed recently.",
                            ),
                        spanish =
                            listOf(
                                "La causa puede seguir actuando, por ejemplo movimiento del terreno, agua o " +
                                    "peso agregado.",
                                "El evento puede haber afectado partes del edificio que no muestran ninguna señal.",
                                "El daño puede estar solo en los acabados, o ser más antiguo y haberse notado " +
                                    "recién ahora.",
                            ),
                    ),
                limitations =
                    listOf(
                        DECLARED_LIMITATION[language],
                        language.text(
                            english = "A photograph cannot show when damage appeared or whether it is changing.",
                            spanish = "Una fotografía no puede mostrar cuándo apareció un daño ni si está cambiando.",
                        ),
                    ),
                missingInformation =
                    listOfNotNull(
                        language.text(
                            english = "Where the damage is and what it looks like.",
                            spanish = "Dónde está el daño y cómo se ve.",
                        ),
                        language.text(
                            english = "When it appeared and how fast it has changed.",
                            spanish = "Cuándo apareció y qué tan rápido ha cambiado.",
                        ),
                        language
                            .text(
                                english = "Whether it followed a particular event.",
                                spanish = "Si siguió a algún evento en particular.",
                            ).takeIf { event == Answer.UNKNOWN },
                    ),
                recommendedVerification =
                    language.text(
                        english =
                            "Have a structural engineer inspect the building on site soon, and tell them when " +
                                "the damage appeared. If anything is changing quickly, keep away from that " +
                                "part of the building and contact local emergency services.",
                        spanish =
                            "Haz que un ingeniero estructural inspeccione pronto el edificio en el lugar, y dile " +
                                "cuándo apareció el daño. Si algo está cambiando rápido, aléjate de esa parte " +
                                "del edificio y contacta a los servicios de emergencia locales.",
                    ),
            ),
        )
    }
}

/** A wall, column or support the owner declares was removed, or an opening made later. */
object RemovedSupportRule : AssessmentRule {
    override val id = "removed-support"

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> {
        val history = assessment.profile.history
        if (history.supportRemovedOrOpened != Answer.YES) return emptyList()
        val above = history.somethingAboveTheRemoval
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title =
                    language.text(
                        english = "A wall, column or support was removed or opened, as declared",
                        spanish = "Se quitó o se abrió un muro, una columna o un apoyo, según lo declarado",
                    ),
                description =
                    language.text(
                        english =
                            "The owner declares that a wall, a column or a support was removed, or that an " +
                                "opening was made after the building was built.",
                        spanish =
                            "El propietario declara que se quitó un muro, una columna o un apoyo, o que se " +
                                "abrió un vano después de construido el edificio.",
                    ) +
                        when (above) {
                            Answer.YES -> {
                                language.text(
                                    english = " There is a floor or a roof above that place.",
                                    spanish = " Hay un piso o un techo encima de ese lugar.",
                                )
                            }

                            Answer.NO -> {
                                language.text(
                                    english = " The owner declares that nothing is built above that place.",
                                    spanish = " El propietario declara que no hay nada construido encima de ese lugar.",
                                )
                            }

                            Answer.UNKNOWN -> {
                                language.text(
                                    english = " What is above that place is not known.",
                                    spanish = " No se sabe qué hay encima de ese lugar.",
                                )
                            }
                        } + ownerNote(history.removalNote, language),
                // With something above, a load lost its path. Without it, or not knowing, the building
                // may still have lost bracing, which is a reason to look and not yet a reason for "high".
                priority =
                    if (above == Answer.YES) {
                        InspectionPriority.HIGH_INSPECTION_PRIORITY
                    } else {
                        InspectionPriority.FURTHER_INVESTIGATION_REQUIRED
                    },
                element = ElementType.WHOLE_BUILDING,
                sources = DECLARED_SOURCES,
                technicalBasis =
                    language.text(
                        english =
                            "Walls, columns and supports carry what is above them and also brace the building " +
                                "against sideways movement. When one is removed or cut, what it carried has " +
                                "to find another way down, through a beam or lintel that someone has to " +
                                "have provided, and the building may be left with less bracing in that " +
                                "direction. Whether that was done cannot be seen in a photograph.",
                        spanish =
                            "Los muros, las columnas y los apoyos sostienen lo que tienen encima y además " +
                                "arriostran el edificio frente a movimientos laterales. Cuando se quita o se " +
                                "corta uno, lo que sostenía tiene que bajar por otro camino, a través de una " +
                                "viga o un dintel que alguien tiene que haber colocado, y el edificio puede " +
                                "quedar con menos arriostre en esa dirección. Si eso se hizo no se puede ver " +
                                "en una fotografía.",
                    ),
                hypotheses =
                    language.text(
                        english =
                            listOf(
                                "A beam or lintel may have been added, designed by a professional for what is above.",
                                "The opening may have been made with nothing to carry what is above it.",
                                "The removed part may not have carried weight, and may still have braced the building.",
                            ),
                        spanish =
                            listOf(
                                "Puede haberse colocado una viga o un dintel, diseñado por un profesional para " +
                                    "lo que hay encima.",
                                "El vano puede haberse abierto sin nada que sostenga lo que hay encima.",
                                "La parte que se quitó puede no haber sostenido peso, y aun así haber " +
                                    "arriostrado el edificio.",
                            ),
                    ),
                limitations =
                    listOf(
                        DECLARED_LIMITATION[language],
                        language.text(
                            english = "Whatever was put in place of the removed part is usually hidden by finishes.",
                            spanish =
                                "Lo que se colocó en lugar de la parte retirada suele quedar oculto por los acabados.",
                        ),
                    ),
                missingInformation =
                    listOfNotNull(
                        language.text(
                            english = "What exactly was removed or opened, and how wide the opening is.",
                            spanish = "Qué se quitó o se abrió exactamente, y qué ancho tiene el vano.",
                        ),
                        language.text(
                            english = "What carries the part above the opening now.",
                            spanish = "Qué sostiene ahora la parte que está encima del vano.",
                        ),
                        language.text(
                            english = "Whether a professional designed the change.",
                            spanish = "Si un profesional diseñó el cambio.",
                        ),
                        language
                            .text(english = "What is above that place.", spanish = "Qué hay encima de ese lugar.")
                            .takeIf { above == Answer.UNKNOWN },
                    ),
                recommendedVerification =
                    language.text(
                        english =
                            "Ask a structural engineer to review on site what was removed and what now carries " +
                                "the part above it.",
                        spanish =
                            "Pide a un ingeniero estructural que revise en el lugar qué se quitó y qué sostiene " +
                                "ahora la parte de encima.",
                    ),
            ),
        )
    }
}
