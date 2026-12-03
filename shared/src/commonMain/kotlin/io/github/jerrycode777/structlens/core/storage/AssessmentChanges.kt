package io.github.jerrycode777.structlens.core.storage

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile

/**
 * Companion of [AssessmentStore.update]: what a late writer may carry onto the latest stored state.
 *
 * Applies to [latest] only what a writer changed between [before] and [after].
 *
 * A model turn or the profile form works on the assessment as it was when it started. Meanwhile
 * something else may have been saved. Writing the whole [after] would erase that; this carries over
 * just the differences: changed profile fields, new or changed observations, interview entries and
 * evidence records. Evidence that no longer exists in [latest] is not brought back.
 */
internal fun applyChanges(
    before: BuildingAssessment,
    after: BuildingAssessment,
    latest: BuildingAssessment,
): BuildingAssessment =
    latest.copy(
        title = if (after.title != before.title) after.title else latest.title,
        profile =
            PROFILE_FIELDS.fold(
                latest.profile,
            ) { profile, field -> field.carryOver(before.profile, after.profile, profile) },
        evidence =
            latest.evidence.map { stored ->
                val changed = after.evidence.firstOrNull { it.id == stored.id }
                if (changed != null &&
                    changed != before.evidence.firstOrNull { it.id == stored.id }
                ) {
                    changed
                } else {
                    stored
                }
            },
        observations = merged(before.observations, after.observations, latest.observations) { it.id },
        interview = merged(before.interview, after.interview, latest.interview) { it.id },
    )

/** [latest] with every item of [after] that is new or different from [before], replaced in place or appended. */
private fun <T> merged(
    before: List<T>,
    after: List<T>,
    latest: List<T>,
    idOf: (T) -> String,
): List<T> {
    val known = before.associateBy(idOf)
    val changed = after.filter { known[idOf(it)] != it }.associateBy(idOf)
    if (changed.isEmpty()) return latest
    val present = latest.map(idOf).toSet()
    return latest.map { changed[idOf(it)] ?: it } + changed.values.filter { idOf(it) !in present }
}

/** One profile field: how to read it and how to set it on another profile. */
private class ProfileFieldAccess<T>(
    private val read: (BuildingProfile) -> T,
    private val write: (BuildingProfile, T) -> BuildingProfile,
) {
    fun carryOver(
        before: BuildingProfile,
        after: BuildingProfile,
        onto: BuildingProfile,
    ): BuildingProfile = if (read(after) != read(before)) write(onto, read(after)) else onto
}

private val STOREYS = ProfileFieldAccess({ it.storeys }) { profile, value -> profile.copy(storeys = value) }
private val MATERIAL =
    ProfileFieldAccess({ it.primaryMaterial }) { profile, value -> profile.copy(primaryMaterial = value) }
private val EXPANSION =
    ProfileFieldAccess({ it.hasVerticalExpansion }) { profile, value -> profile.copy(hasVerticalExpansion = value) }
private val ENGINEER =
    ProfileFieldAccess({ it.expansionAssessedByEngineer }) { profile, value ->
        profile.copy(expansionAssessedByEngineer = value)
    }
private val FOUNDATION =
    ProfileFieldAccess(
        { it.hasFoundationInformation },
    ) { profile, value -> profile.copy(hasFoundationInformation = value) }

private val HISTORY = ProfileFieldAccess({ it.history }) { profile, value -> profile.copy(history = value) }
private val OPEN_GROUND_FLOOR =
    ProfileFieldAccess({ it.hasOpenGroundFloor }) { profile, value -> profile.copy(hasOpenGroundFloor = value) }

// The place is one answer: the structured location together with the typed names it mirrors.
private val PLACE = ProfileFieldAccess({ it.declaredPlace }) { profile, value -> profile.withPlace(value) }
private val SITE_CONTEXT =
    ProfileFieldAccess({ it.siteContext }) { profile, value -> profile.copy(siteContext = value) }

private val PROFILE_FIELDS: List<ProfileFieldAccess<*>> =
    listOf(
        ProfileFieldAccess({ it.country }) { profile, value -> profile.copy(country = value) },
        ProfileFieldAccess({ it.region }) { profile, value -> profile.copy(region = value) },
        STOREYS,
        ProfileFieldAccess({ it.approximateAgeYears }) { profile, value -> profile.copy(approximateAgeYears = value) },
        MATERIAL,
        ProfileFieldAccess({ it.use }) { profile, value -> profile.copy(use = value) },
        EXPANSION,
        ENGINEER,
        ProfileFieldAccess(
            { it.hasStructuralDrawings },
        ) { profile, value -> profile.copy(hasStructuralDrawings = value) },
        ProfileFieldAccess({ it.builtWithProfessionalSupervision }) { profile, value ->
            profile.copy(builtWithProfessionalSupervision = value)
        },
        FOUNDATION,
        HISTORY,
        OPEN_GROUND_FLOOR,
        // The structured place travels with the typed country and region above, which it must agree with.
        ProfileFieldAccess({ it.place }) { profile, value -> profile.copy(place = value) },
        ProfileFieldAccess({ it.siteContext }) { profile, value -> profile.copy(siteContext = value) },
    )

/** The questions of the profile form. The form can change these and the title, and nothing else. */
private val FORM_FIELDS: List<ProfileFieldAccess<*>> =
    listOf(PLACE, STOREYS, MATERIAL, SITE_CONTEXT, EXPANSION, ENGINEER, FOUNDATION, HISTORY, OPEN_GROUND_FLOOR)

/**
 * [latest] with what the owner changed in the profile form: the title and those of the form's
 * answers that differ between [opened], the copy the form started from, and [form]. An answer the
 * owner did not touch is left as stored, even if an interview changed it while the form was open;
 * photos, observations, the interview and the fields the form does not ask about are never touched.
 */
internal fun applyProfileForm(
    opened: BuildingAssessment,
    form: BuildingAssessment,
    latest: BuildingAssessment,
): BuildingAssessment =
    latest.copy(
        title = if (form.title != opened.title) form.title else latest.title,
        profile =
            FORM_FIELDS.fold(
                latest.profile,
            ) { profile, field -> field.carryOver(opened.profile, form.profile, profile) },
    )

/**
 * This assessment without the photograph [evidenceId] and without what rested on it alone.
 *
 * An observation that was made from that photograph and no other is removed with it: nothing may
 * keep saying that a sign was seen in a photograph that no longer exists. An observation that
 * also rests on other photographs stays, without the removed one and without the places it was
 * marked in it. Observations without any photograph, such as the owner's own statements, were
 * never about a photograph and are kept. The interview log is a record of what was asked and
 * answered, and is not rewritten.
 */
fun BuildingAssessment.withoutEvidence(evidenceId: String): BuildingAssessment {
    if (evidence.none { it.id == evidenceId }) return this
    return copy(
        evidence = evidence.filterNot { it.id == evidenceId },
        observations =
            observations.mapNotNull { observation ->
                when {
                    evidenceId !in observation.evidenceIds -> {
                        observation
                    }

                    observation.evidenceIds.all { it == evidenceId } -> {
                        null
                    }

                    else -> {
                        observation.copy(
                            evidenceIds = observation.evidenceIds - evidenceId,
                            locations = observation.locations.filterNot { it.evidenceId == evidenceId },
                        )
                    }
                }
            },
    )
}
