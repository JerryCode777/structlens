package io.github.jerrycode777.structlens.core.domain

/**
 * An answer about the drawing that says something else than the profile already does about the same
 * fact. Both are the owner's words; neither is preferred here.
 */
data class PlanAnswerConflict(
    val subject: PlanQuestionSubject,
    val questionId: String,
    /** What the profile says: a count, the name of a [RoofShape], or the name of an [Answer]. */
    val declared: String,
    /** What the owner answered about the drawing, in the same form. */
    val answered: String,
)

/** The outcome of [withPlanAnswers]. */
data class ProfileWithPlanAnswers(
    val profile: BuildingProfile,
    /** The subjects whose answer was written to the profile, which did not know them. */
    val applied: Set<PlanQuestionSubject>,
    /** The answers that were not written because the profile already says something else. */
    val conflicts: List<PlanAnswerConflict>,
)

/**
 * This profile with what the owner answered in [interview] to the questions that settle a fact of
 * the building (see [PlanQuestionSubject]). Call it when the owner confirms the plan.
 *
 * An answer fills only what the profile does not know yet. "I don't know", a question still waiting
 * and a question that settles nothing change nothing. An answer that repeats the profile changes
 * nothing either. An answer that says something else than the profile is not written: what the owner
 * declared earlier stays, and the difference comes back as a [PlanAnswerConflict], which
 * `detectContradictions` also finds later from the stored plan, so it is asked about instead of being
 * settled silently one way or the other.
 */
fun BuildingProfile.withPlanAnswers(interview: PlanInterview?): ProfileWithPlanAnswers {
    var profile = this
    val applied = mutableSetOf<PlanQuestionSubject>()
    val conflicts = mutableListOf<PlanAnswerConflict>()
    for (exchange in interview?.exchanges.orEmpty()) {
        val subject = exchange.question.answers ?: continue
        val answered = exchange.settled() ?: continue
        val declared = profile.declared(subject)
        when {
            declared == null -> {
                profile = profile.with(subject, answered)
                applied += subject
            }

            declared != answered -> {
                conflicts += PlanAnswerConflict(subject, exchange.question.id, declared, answered)
            }
        }
    }
    return ProfileWithPlanAnswers(profile, applied, conflicts)
}

/**
 * The answers about the drawing in [interview] that say something else than this profile, without
 * changing anything: what [withPlanAnswers] would report as conflicts.
 */
fun BuildingProfile.planAnswerConflicts(interview: PlanInterview?): List<PlanAnswerConflict> =
    interview?.exchanges.orEmpty().mapNotNull { exchange ->
        val subject = exchange.question.answers ?: return@mapNotNull null
        val answered = exchange.settled() ?: return@mapNotNull null
        val declared = declared(subject)?.takeIf { it != answered } ?: return@mapNotNull null
        PlanAnswerConflict(subject, exchange.question.id, declared, answered)
    }

/** What this exchange settles, in the form its subject is compared in, or null when it settles nothing. */
private fun PlanExchange.settled(): String? =
    when (question.answers) {
        PlanQuestionSubject.STOREYS -> count?.takeIf(BuildingProfile::isValidStoreys)?.toString()
        PlanQuestionSubject.ROOF_SHAPE -> answer?.value?.takeIf { it in PlanQuestionSubject.ROOF_SHAPE_CHOICES }
        PlanQuestionSubject.STOREYS_ALIKE -> yesNo?.let { if (it) Answer.YES.name else Answer.NO.name }
        null -> null
    }?.takeIf { question.isAskable }

/** What the profile says about [subject], or null while it does not know. */
private fun BuildingProfile.declared(subject: PlanQuestionSubject): String? =
    when (subject) {
        PlanQuestionSubject.STOREYS -> storeys?.toString()
        PlanQuestionSubject.ROOF_SHAPE -> roofShape.takeIf { it != RoofShape.UNKNOWN }?.name
        PlanQuestionSubject.STOREYS_ALIKE -> storeysAlike.takeIf { it != Answer.UNKNOWN }?.name
    }

private fun BuildingProfile.with(
    subject: PlanQuestionSubject,
    value: String,
): BuildingProfile =
    when (subject) {
        PlanQuestionSubject.STOREYS -> copy(storeys = value.toInt())
        PlanQuestionSubject.ROOF_SHAPE -> copy(roofShape = RoofShape.valueOf(value))
        PlanQuestionSubject.STOREYS_ALIKE -> copy(storeysAlike = Answer.valueOf(value))
    }
