package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.text

/**
 * A ground floor the owner declares to be mostly open (a shop, a garage, parking) with storeys
 * above it.
 *
 * It is a statement by the owner, not something seen, so it never becomes a soft-storey
 * observation and it stays below the priority of one: further investigation, with the source
 * "owner declared". An observed open storey still gets its own finding from [SoftStoreyRule], and
 * the two can stand side by side. With a single storey there is nothing above the open floor and
 * the rule is silent; with an unknown number of storeys it speaks and names that unknown.
 */
object OpenGroundFloorRule : AssessmentRule {
    override val id = "open-ground-floor"

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> {
        val profile = assessment.profile
        val storeys = profile.storeys
        if (profile.hasOpenGroundFloor != Answer.YES || storeys == 1) return emptyList()
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title =
                    if (storeys == null) {
                        language.text(
                            english = "Open ground floor, as declared",
                            spanish = "Primer piso abierto, según lo declarado",
                        )
                    } else {
                        language.text(
                            english = "Open ground floor under upper storeys, as declared",
                            spanish = "Primer piso abierto bajo pisos superiores, según lo declarado",
                        )
                    },
                description =
                    language.text(
                        english =
                            "The owner declares that the ground floor is mostly open, for example a shop, a " +
                                "garage or parking, with fewer walls than the floors above.",
                        spanish =
                            "El propietario declara que el primer piso es mayormente abierto, por ejemplo una " +
                                "tienda, una cochera o un estacionamiento, con menos muros que los pisos de arriba.",
                    ) +
                        if (storeys == null) {
                            language.text(
                                english = " How many storeys are above it is not known.",
                                spanish = " No se sabe cuántos pisos tiene encima.",
                            )
                        } else {
                            language.text(
                                english = " The building is declared to have $storeys storeys.",
                                spanish = " Se declaró que el edificio tiene $storeys pisos.",
                            )
                        },
                priority = InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
                element = ElementType.FACADE,
                sources = DECLARED_SOURCES,
                technicalBasis =
                    language.text(
                        english =
                            "When the ground floor has far fewer walls than the floors above it, sideways " +
                                "movement in an earthquake can concentrate there. Whether it does depends " +
                                "on the columns, beams and walls that are there, which a declaration does " +
                                "not describe. This finding only says that the arrangement was declared.",
                        spanish =
                            "Cuando el primer piso tiene muchos menos muros que los pisos de arriba, el " +
                                "movimiento lateral durante un sismo puede concentrarse ahí. Que eso ocurra " +
                                "depende de las columnas, las vigas y los muros que haya, y una declaración " +
                                "no los describe. Este hallazgo solo dice que esa disposición fue declarada.",
                    ),
                hypotheses =
                    language.text(
                        english =
                            listOf(
                                "Columns and beams designed for it may provide what the missing walls do not.",
                                "The open floor may be noticeably more flexible than the floors above.",
                                "The open floor may be noticeably weaker than the floors above.",
                                "Walls the owner did not count, at the back or the sides, may brace the floor.",
                            ),
                        spanish =
                            listOf(
                                "Columnas y vigas diseñadas para ello pueden aportar lo que no aportan los " +
                                    "muros que faltan.",
                                "El piso abierto puede ser notablemente más flexible que los pisos de arriba.",
                                "El piso abierto puede ser notablemente más débil que los pisos de arriba.",
                                "Muros que el propietario no contó, al fondo o a los lados, pueden arriostrar el piso.",
                            ),
                    ),
                limitations =
                    listOf(
                        DECLARED_LIMITATION[language],
                        language.text(
                            english =
                                "This is not an observation of the building. A photograph of the facade can " +
                                    "add one, with its own finding.",
                            spanish =
                                "Esto no es una observación del edificio. Una fotografía de la fachada puede " +
                                    "agregar una, con su propio hallazgo.",
                        ),
                    ),
                missingInformation =
                    listOfNotNull(
                        language.text(
                            english = "Which walls and columns the ground floor has, in both directions.",
                            spanish = "Qué muros y columnas tiene el primer piso, en ambas direcciones.",
                        ),
                        language.text(
                            english = "Whether an engineer designed the building for an open ground floor.",
                            spanish = "Si un ingeniero diseñó el edificio para un primer piso abierto.",
                        ),
                        language
                            .text(
                                english = "How many storeys the building has.",
                                spanish = "Cuántos pisos tiene el edificio.",
                            ).takeIf { storeys == null },
                    ),
                recommendedVerification =
                    language.text(
                        english = "Ask a structural engineer to review the ground floor on site.",
                        spanish = "Pide a un ingeniero estructural que revise el primer piso en el lugar.",
                    ),
            ),
        )
    }
}
