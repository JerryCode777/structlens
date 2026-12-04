package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.DrawingKind
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.PlanQuestionSubject
import io.github.jerrycode777.structlens.core.domain.PlanScale
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import io.github.jerrycode777.structlens.core.domain.field
import io.github.jerrycode777.structlens.core.domain.planAnswerConflicts
import io.github.jerrycode777.structlens.core.domain.planSizeConflicts
import io.github.jerrycode777.structlens.core.domain.text
import kotlinx.serialization.Serializable

/** Which two kinds of information disagree. */
@Serializable
enum class ContradictionKind {
    /** Two things the owner declared do not fit together. */
    OWNER_STATEMENTS_DISAGREE,

    /** Something an AI model reported does not fit what the owner declared. */
    AI_OBSERVATION_DISAGREES_WITH_OWNER,
}

/**
 * Two pieces of information that do not fit together, with a question that could clear it up.
 * It takes no side: either piece may be the wrong one, and only the owner's answer settles it.
 */
@Serializable
data class Contradiction(
    val id: String,
    val kind: ContradictionKind,
    val description: String,
    val suggestedQuestion: String,
    val profileFields: Set<ProfileField> = emptySet(),
    val observationIds: List<String> = emptyList(),
)

/**
 * Finds contradictions in [assessment] for the agent to ask about. Pure and deterministic. It never
 * changes the assessment and never decides which side is right; unknown answers contradict nothing.
 *
 * [language] chooses the wording; which contradictions are found never depends on it.
 */
fun detectContradictions(
    assessment: BuildingAssessment,
    language: Language = Language.ENGLISH,
): List<Contradiction> {
    val profile = assessment.profile
    val observations = assessment.observations
    return listOfNotNull(
        Contradiction(
            id = "single-storey-with-expansion",
            kind = ContradictionKind.OWNER_STATEMENTS_DISAGREE,
            description =
                language.text(
                    english = "The building is declared to have one storey, and also to have had storeys added.",
                    spanish = "Se declaró que el edificio tiene un solo piso y también que se le agregaron pisos.",
                ),
            suggestedQuestion =
                language.text(
                    english =
                        "How many storeys does the building have today, and was any of them added after the " +
                            "original construction?",
                    spanish =
                        "¿Cuántos pisos tiene hoy el edificio, y alguno de ellos se agregó después de la " +
                            "construcción original?",
                ),
            profileFields = setOf(ProfileField.STOREYS, ProfileField.HAS_VERTICAL_EXPANSION),
        ).takeIf { profile.storeys == 1 && profile.hasVerticalExpansion == Answer.YES },
        Contradiction(
            id = "assessed-expansion-without-expansion",
            kind = ContradictionKind.OWNER_STATEMENTS_DISAGREE,
            description =
                language.text(
                    english =
                        "An engineering assessment of added storeys is declared, but the building is declared " +
                            "to have no added storeys.",
                    spanish =
                        "Se declaró una evaluación de ingeniería de los pisos agregados, pero también que el " +
                            "edificio no tiene pisos agregados.",
                ),
            suggestedQuestion =
                language.text(
                    english = "Were storeys added after the original construction, and what did the engineer review?",
                    spanish = "¿Se agregaron pisos después de la construcción original, y qué revisó el ingeniero?",
                ),
            profileFields = setOf(ProfileField.HAS_VERTICAL_EXPANSION, ProfileField.EXPANSION_ASSESSED_BY_ENGINEER),
        ).takeIf { profile.hasVerticalExpansion == Answer.NO && profile.expansionAssessedByEngineer == Answer.YES },
        observations
            .filter { it.element == ElementType.EXPANSION }
            .takeIf { it.isNotEmpty() && profile.hasVerticalExpansion == Answer.NO }
            ?.let { onExpansion ->
                Contradiction(
                    id = "observed-expansion-declared-absent",
                    kind = onExpansion.kindAgainstOwnerStatement(),
                    description =
                        language.text(
                            english =
                                "An observation refers to an added part of the building, but the building is " +
                                    "declared to have no added storeys.",
                            spanish =
                                "Una observación se refiere a una parte agregada del edificio, pero se declaró " +
                                    "que el edificio no tiene pisos agregados.",
                        ),
                    suggestedQuestion =
                        language.text(
                            english =
                                "Was any part of the building, such as an upper storey, built later than the rest?",
                            spanish =
                                "¿Alguna parte del edificio, como un piso superior, se construyó después que el resto?",
                        ),
                    profileFields = setOf(ProfileField.HAS_VERTICAL_EXPANSION),
                    observationIds = onExpansion.map { it.id },
                )
            },
        observations
            .filter { it.indicator == StructuralIndicator.UNCONFINED_MASONRY }
            .takeIf { it.isNotEmpty() && profile.primaryMaterial == ConstructionMaterial.CONFINED_MASONRY }
            ?.let { unconfined ->
                Contradiction(
                    id = "unconfined-masonry-declared-confined",
                    kind = unconfined.kindAgainstOwnerStatement(),
                    description =
                        language.text(
                            english =
                                "An observation reports masonry that may lack confining elements, but the " +
                                    "building is declared as confined masonry.",
                            spanish =
                                "Una observación reporta muros de ladrillo (albañilería) que podrían no tener " +
                                    "elementos de confinamiento, pero el edificio se declaró como albañilería " +
                                    "confinada (ladrillo con columnas de concreto).",
                        ),
                    suggestedQuestion =
                        language.text(
                            english =
                                "Do all the masonry walls have concrete columns and beams around them, or only some?",
                            spanish =
                                "¿Todos los muros de albañilería tienen columnas y vigas de concreto alrededor, " +
                                    "o solo algunos?",
                        ),
                    profileFields = setOf(ProfileField.PRIMARY_MATERIAL),
                    observationIds = unconfined.map { it.id },
                )
            },
        observations
            .filter { it.indicator in CONCRETE_INDICATORS }
            .takeIf { it.isNotEmpty() && profile.primaryMaterial in MATERIALS_WITHOUT_CONCRETE_FRAME }
            ?.let { onConcrete ->
                Contradiction(
                    id = "concrete-sign-declared-other-material",
                    kind = onConcrete.kindAgainstOwnerStatement(),
                    description =
                        language.text(
                            english =
                                "An observation reports a sign in reinforced concrete, and the declared main " +
                                    "material is not one built with reinforced concrete. Both can be true if " +
                                    "parts of the building were built with different materials.",
                            spanish =
                                "Una observación reporta una señal en concreto armado, y el material principal " +
                                    "declarado no es uno que se construya con concreto armado. Ambas cosas " +
                                    "pueden ser ciertas si partes del edificio se hicieron con materiales " +
                                    "distintos.",
                        ),
                    suggestedQuestion =
                        language.text(
                            english =
                                "Which parts of the building are built with which material, and were they " +
                                    "built at the same time or in different stages?",
                            spanish =
                                "¿Qué partes del edificio están hechas con qué material, y se construyeron al " +
                                    "mismo tiempo o en etapas distintas?",
                        ),
                    profileFields = setOf(ProfileField.PRIMARY_MATERIAL),
                    observationIds = onConcrete.map { it.id },
                )
            },
        assessment
            .structuralSheets()
            .takeIf { it.isNotEmpty() && profile.hasStructuralDrawings == Answer.NO }
            ?.let { sheets ->
                Contradiction(
                    id = "no-drawings-declared-but-structural-sheet-attached",
                    kind =
                        if (sheets.all { it.kind == DrawingKind.STRUCTURAL }) {
                            ContradictionKind.OWNER_STATEMENTS_DISAGREE
                        } else {
                            ContradictionKind.AI_OBSERVATION_DISAGREES_WITH_OWNER
                        },
                    description =
                        language.text(
                            english =
                                "The owner declared that there are no structural drawings, and a sheet marked " +
                                    "or read as a structural drawing is attached. The sheet may be of another " +
                                    "kind, or of another building.",
                            spanish =
                                "El propietario declaró que no hay planos estructurales, y hay adjunta una " +
                                    "lámina marcada o leída como plano estructural. La lámina puede ser de otro " +
                                    "tipo, o de otro edificio.",
                        ),
                    suggestedQuestion =
                        language.text(
                            english =
                                "Is the attached sheet a structural drawing of this building, or something else?",
                            spanish =
                                "¿La lámina adjunta es un plano estructural de este edificio, o es otra cosa?",
                        ),
                    profileFields = setOf(ProfileField.HAS_STRUCTURAL_DRAWINGS),
                )
            },
        (assessment.confirmedPlan?.takeIf { it.isUsable }?.scale() as? PlanScale.Disagreeing)?.let { scale ->
            Contradiction(
                id = DECLARED_LENGTHS_DISAGREE_ID,
                kind = ContradictionKind.OWNER_STATEMENTS_DISAGREE,
                description = lengthsDisagree(scale, language),
                suggestedQuestion =
                    language.text(
                        english =
                            "Could you check those two lengths? If both are right, the drawing is out of " +
                                "proportion there, and that is fine to say.",
                        spanish =
                            "¿Puedes revisar esas dos longitudes? Si las dos están bien, el dibujo está fuera " +
                                "de proporción ahí, y está bien decirlo.",
                    ),
            )
        },
    ) + planAnswerContradictions(assessment, language) + planSizeContradictions(assessment, language)
}

/**
 * One contradiction for each size given on the way to the plan that differs from the size the
 * details hold for the same kind of member (see [planSizeConflicts]). Two numbers of the owner's
 * that differ, and nothing else: no size is compared with anything but the owner's other number.
 */
private fun planSizeContradictions(
    assessment: BuildingAssessment,
    language: Language,
): List<Contradiction> {
    val interview = assessment.confirmedPlan?.takeIf { it.isUsable }?.interview
    return assessment.profile.planSizeConflicts(interview).map { conflict ->
        val member = memberWord(conflict.member, language)
        val declared = sizeText(conflict.member, conflict.declared)
        val answered = sizeText(conflict.member, conflict.answered)
        Contradiction(
            id = "$PLAN_ANSWER_DISAGREES_ID:${conflict.member.name.lowercase()}-size",
            kind = ContradictionKind.OWNER_STATEMENTS_DISAGREE,
            description =
                language.text(
                    english =
                        "The typical size of the $member is declared as $declared, and $answered was answered " +
                            "while the plan was worked out.",
                    spanish =
                        "Se declaró que el tamaño típico de $member es $declared, y al trabajar la planta se " +
                            "respondió $answered.",
                ),
            suggestedQuestion =
                language.text(
                    english = "Which is the usual size of the $member, $declared or $answered?",
                    spanish = "¿Cuál es el tamaño habitual de $member, $declared o $answered?",
                ),
            profileFields = setOf(conflict.member.field),
        )
    }
}

/**
 * One contradiction for each answer about the drawing that says something else than the profile
 * about the same fact (see [planAnswerConflicts]). The profile keeps what was declared first; this
 * is how the difference is asked about instead of being settled silently.
 */
private fun planAnswerContradictions(
    assessment: BuildingAssessment,
    language: Language,
): List<Contradiction> {
    val interview = assessment.confirmedPlan?.takeIf { it.isUsable }?.interview
    return assessment.profile.planAnswerConflicts(interview).distinctBy { it.subject }.map { conflict ->
        when (conflict.subject) {
            PlanQuestionSubject.STOREYS -> {
                Contradiction(
                    id = "$PLAN_ANSWER_DISAGREES_ID:storeys",
                    kind = ContradictionKind.OWNER_STATEMENTS_DISAGREE,
                    description =
                        language.text(
                            english =
                                "The building is declared to have ${conflict.declared} storeys, and a question " +
                                    "about the drawing was answered with ${conflict.answered}.",
                            spanish =
                                "Se declaró que el edificio tiene ${conflict.declared} pisos, y una pregunta " +
                                    "sobre el dibujo se respondió con ${conflict.answered}.",
                        ),
                    suggestedQuestion =
                        language.text(
                            english = "How many storeys does the building have today, counting the ground floor?",
                            spanish = "¿Cuántos pisos tiene hoy el edificio, contando el primero?",
                        ),
                    profileFields = setOf(ProfileField.STOREYS),
                )
            }

            PlanQuestionSubject.ROOF_SHAPE -> {
                Contradiction(
                    id = "$PLAN_ANSWER_DISAGREES_ID:roof-shape",
                    kind = ContradictionKind.OWNER_STATEMENTS_DISAGREE,
                    description =
                        language.text(
                            english =
                                "The roof is declared as ${roofWord(conflict.declared, language)}, and a question " +
                                    "about the drawing was answered with ${roofWord(conflict.answered, language)}.",
                            spanish =
                                "Se declaró que el techo es ${roofWord(conflict.declared, language)}, y una " +
                                    "pregunta sobre el dibujo se respondió con ${roofWord(
                                        conflict.answered,
                                        language,
                                    )}.",
                        ),
                    suggestedQuestion =
                        language.text(
                            english = "Is the roof flat, or does it slope?",
                            spanish = "¿El techo es plano, o es inclinado?",
                        ),
                    profileFields = setOf(ProfileField.ROOF_SHAPE),
                )
            }

            PlanQuestionSubject.STRUCTURAL_SYSTEM -> {
                val declared = structuralSystemWord(conflict.declared, language)
                val answered = structuralSystemWord(conflict.answered, language)
                Contradiction(
                    id = "$PLAN_ANSWER_DISAGREES_ID:structural-system",
                    kind = ContradictionKind.OWNER_STATEMENTS_DISAGREE,
                    description =
                        language.text(
                            english =
                                "What holds the building up is declared as $declared, and a question about " +
                                    "the drawing was answered with $answered.",
                            spanish =
                                "Se declaró que lo que sostiene el edificio son $declared, y una pregunta " +
                                    "sobre el dibujo se respondió con $answered.",
                        ),
                    suggestedQuestion = structuralSystemQuestion(language),
                    profileFields = setOf(ProfileField.STRUCTURAL_SYSTEM),
                )
            }

            // Not a fact of the details: planAnswerConflicts never reports it.
            PlanQuestionSubject.DOUBLE_LINES -> {
                error("An answer about double lines cannot differ from the details")
            }

            PlanQuestionSubject.STOREYS_ALIKE -> {
                val alike = conflict.declared == Answer.YES.name
                Contradiction(
                    id = "$PLAN_ANSWER_DISAGREES_ID:storeys-alike",
                    kind = ContradictionKind.OWNER_STATEMENTS_DISAGREE,
                    description =
                        language.text(
                            english =
                                "The other storeys are declared to " + (if (alike) "have" else "not have") +
                                    " the same walls as the one drawn, and a question about the drawing was " +
                                    "answered the other way.",
                            spanish =
                                "Se declaró que los otros pisos " + (if (alike) "tienen" else "no tienen") +
                                    " los mismos muros que el dibujado, y una pregunta sobre el dibujo se " +
                                    "respondió al revés.",
                        ),
                    suggestedQuestion =
                        language.text(
                            english =
                                "Do the other storeys have the same walls, in the same places, as the one you drew?",
                            spanish =
                                "¿Los otros pisos tienen los mismos muros, en los mismos lugares, que el que " +
                                    "dibujaste?",
                        ),
                    profileFields = setOf(ProfileField.STOREYS_ALIKE),
                )
            }
        }
    }
}

/** A stored roof shape in the words of [language], in lower case: "flat", "sloped". */
internal fun roofWord(
    shape: String,
    language: Language,
): String =
    when (shape) {
        RoofShape.FLAT.name -> language.text(english = "flat", spanish = "plano")
        RoofShape.SLOPED.name -> language.text(english = "sloped", spanish = "inclinado")
        else -> shape
    }

/** The start of the id of a contradiction between the profile and an answer about the drawing. */
const val PLAN_ANSWER_DISAGREES_ID = "plan-answer-disagrees"

/** The id of the contradiction between two declared lengths of the confirmed plan. */
const val DECLARED_LENGTHS_DISAGREE_ID = "plan-declared-lengths-disagree"

private val CONCRETE_INDICATORS =
    setOf(StructuralIndicator.CONCRETE_DETERIORATION, StructuralIndicator.EXPOSED_REINFORCEMENT)

private val MATERIALS_WITHOUT_CONCRETE_FRAME =
    setOf(
        ConstructionMaterial.UNREINFORCED_MASONRY,
        ConstructionMaterial.ADOBE,
        ConstructionMaterial.TIMBER,
        ConstructionMaterial.STEEL,
    )

private fun List<StructuralObservation>.kindAgainstOwnerStatement(): ContradictionKind =
    if (all { it.source == InformationSource.OWNER_DECLARED }) {
        ContradictionKind.OWNER_STATEMENTS_DISAGREE
    } else {
        ContradictionKind.AI_OBSERVATION_DISAGREES_WITH_OWNER
    }
