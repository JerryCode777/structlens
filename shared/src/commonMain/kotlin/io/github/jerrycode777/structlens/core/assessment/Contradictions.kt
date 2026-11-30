package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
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
 */
fun detectContradictions(assessment: BuildingAssessment): List<Contradiction> {
    val profile = assessment.profile
    val observations = assessment.observations
    return listOfNotNull(
        Contradiction(
            id = "single-storey-with-expansion",
            kind = ContradictionKind.OWNER_STATEMENTS_DISAGREE,
            description = "The building is declared to have one storey, and also to have had storeys added.",
            suggestedQuestion =
                "How many storeys does the building have today, and was any of them added after the " +
                    "original construction?",
            profileFields = setOf(ProfileField.STOREYS, ProfileField.HAS_VERTICAL_EXPANSION),
        ).takeIf { profile.storeys == 1 && profile.hasVerticalExpansion == Answer.YES },
        Contradiction(
            id = "assessed-expansion-without-expansion",
            kind = ContradictionKind.OWNER_STATEMENTS_DISAGREE,
            description =
                "An engineering assessment of added storeys is declared, but the building is declared " +
                    "to have no added storeys.",
            suggestedQuestion = "Were storeys added after the original construction, and what did the engineer review?",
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
                        "An observation refers to an added part of the building, but the building is " +
                            "declared to have no added storeys.",
                    suggestedQuestion =
                        "Was any part of the building, such as an upper storey, built later than the rest?",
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
                        "An observation reports masonry that may lack confining elements, but the building " +
                            "is declared as confined masonry.",
                    suggestedQuestion =
                        "Do all the masonry walls have concrete columns and beams around them, or only some?",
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
                        "An observation reports a sign in reinforced concrete, but the declared primary " +
                            "material has no reinforced concrete elements.",
                    suggestedQuestion = "Does the building have any reinforced concrete columns, beams or slabs?",
                    profileFields = setOf(ProfileField.PRIMARY_MATERIAL),
                    observationIds = onConcrete.map { it.id },
                )
            },
    )
}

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
