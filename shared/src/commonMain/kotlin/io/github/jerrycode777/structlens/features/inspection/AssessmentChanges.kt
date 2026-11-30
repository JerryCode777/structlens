package io.github.jerrycode777.structlens.features.inspection

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile

/**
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

    fun copy(
        from: BuildingProfile,
        onto: BuildingProfile,
    ): BuildingProfile = write(onto, read(from))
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
    )

/** The questions of the profile form. The form saves these and the title, and nothing else. */
private val FORM_FIELDS: List<ProfileFieldAccess<*>> = listOf(STOREYS, MATERIAL, EXPANSION, ENGINEER, FOUNDATION)

/**
 * [latest] with the title and the answers of the profile form taken from [form]. Photos,
 * observations, the interview and the profile fields the form does not ask about stay as stored.
 */
internal fun applyProfileForm(
    form: BuildingAssessment,
    latest: BuildingAssessment,
): BuildingAssessment =
    latest.copy(
        title = form.title,
        profile = FORM_FIELDS.fold(latest.profile) { profile, field -> field.copy(form.profile, profile) },
    )
