package io.github.jerrycode777.structlens.core.storage

import io.github.jerrycode777.structlens.core.domain.AppearanceColour
import io.github.jerrycode777.structlens.core.domain.AppearanceFinish
import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanInterview

/**
 * Companion of [AssessmentStore.update]: what a late writer may carry onto the latest stored state.
 *
 * Applies to [latest] only what a writer changed between [before] and [after].
 *
 * A model turn or the profile form works on the assessment as it was when it started. Meanwhile
 * something else may have been saved. Writing the whole [after] would erase that; this carries over
 * just the differences: changed profile fields, new or changed observations, interview entries and
 * evidence records. Evidence that no longer exists in [latest] is not brought back.
 *
 * The freehand drawing, the plan interview and the confirmed plan are each one thing: whichever of
 * them the writer changed replaces the stored one whole. Questions are about one drawing, so the
 * plan interview is kept only when the drawing it was asked about is the one that ends up stored
 * (see [carriedPlanInterview]); a confirmed plan carried onto a drawing that changed meanwhile
 * stays, and shows as stale. The appearance is carried slot by slot, so a colour proposed from a
 * photo does not undo one the owner picked meanwhile, and nothing taken from a photo that is gone
 * from [latest] is brought back.
 */
internal fun applyChanges(
    before: BuildingAssessment,
    after: BuildingAssessment,
    latest: BuildingAssessment,
): BuildingAssessment {
    val planDrawing = if (after.planDrawing != before.planDrawing) after.planDrawing else latest.planDrawing
    return latest.copy(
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
        planDrawing = planDrawing,
        planInterview = carriedPlanInterview(before, after, latest, planDrawing),
        confirmedPlan = if (after.confirmedPlan != before.confirmedPlan) after.confirmedPlan else latest.confirmedPlan,
        appearance =
            carriedAppearance(before.appearance, after.appearance, latest.appearance)
                .normalized(latest.evidence.mapTo(mutableSetOf()) { it.id })
                .takeUnless { it.isEmpty },
    )
}

/**
 * The plan interview to store beside [stored], the drawing that ends up stored: the writer's when
 * it changed the interview, else the latest one, and in either case only if it was asked about that
 * same drawing. A model that asked about ink the owner has since redrawn does not leave its
 * questions on the new ink, and a writer that replaces the drawing does not keep questions stored
 * for the old one. Words written on a drawing are not a change of it (see [PlanDrawing.fingerprint]).
 */
private fun carriedPlanInterview(
    before: BuildingAssessment,
    after: BuildingAssessment,
    latest: BuildingAssessment,
    stored: PlanDrawing?,
): PlanInterview? {
    val from = if (after.planInterview != before.planInterview) after else latest
    return from.planInterview?.takeIf { from.planDrawing?.fingerprint() == stored?.fingerprint() }
}

/**
 * [latest] with the slots of the appearance that differ between [before] and [after]. One thing is
 * never carried: a value that is not the owner's over a slot the owner picked in the meantime. A
 * model that was looking at a photo while the owner chose a colour does not undo that choice. And a
 * writer that empties a slot empties only the value it saw there: if another value was stored in the
 * meantime, that one stays.
 */
private fun carriedAppearance(
    before: BuildingAppearance?,
    after: BuildingAppearance?,
    latest: BuildingAppearance?,
): BuildingAppearance {
    val was = before ?: BuildingAppearance()
    val now = after ?: BuildingAppearance()
    val stored = latest ?: BuildingAppearance()

    /** The slot as the writer left it, unless it did not touch it or the owner's own choice is stored there. */
    fun <T> carried(
        was: T?,
        now: T?,
        stored: T?,
    ): T? {
        if (now == was) return stored
        // Taking a value back removes that value, not whatever replaced it since.
        if (now == null && stored != was) return stored
        val byOwner = now.isOwners() || (now == null && was.isOwners())
        return if (stored.isOwners() && !byOwner) stored else now
    }

    fun <T> pick(read: (BuildingAppearance) -> T?): T? = carried(read(was), read(now), read(stored))

    fun <T> pickEach(read: (BuildingAppearance) -> Map<Int, T>): Map<Int, T> {
        val changed = (read(was).keys + read(now).keys).filter { read(was)[it] != read(now)[it] }
        val merged = read(stored).toMutableMap()
        for (storey in changed) {
            val value = carried(read(was)[storey], read(now)[storey], read(stored)[storey])
            if (value == null) merged.remove(storey) else merged[storey] = value
        }
        return merged
    }
    return BuildingAppearance(
        wallColour = pick { it.wallColour },
        roofColour = pick { it.roofColour },
        doorColour = pick { it.doorColour },
        windowFrameColour = pick { it.windowFrameColour },
        wallFinish = pick { it.wallFinish },
        storeyWallColours = pickEach { it.storeyWallColours },
        storeyWallFinishes = pickEach { it.storeyWallFinishes },
    )
}

/** True for a colour or a finish the owner picked. */
private fun Any?.isOwners(): Boolean =
    when (this) {
        is AppearanceColour -> source == InformationSource.OWNER_DECLARED
        is AppearanceFinish -> source == InformationSource.OWNER_DECLARED
        else -> false
    }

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

private val ROOF_SHAPE = ProfileFieldAccess({ it.roofShape }) { profile, value -> profile.copy(roofShape = value) }
private val STOREYS_ALIKE =
    ProfileFieldAccess({ it.storeysAlike }) { profile, value -> profile.copy(storeysAlike = value) }
private val STRUCTURAL_SYSTEM =
    ProfileFieldAccess({ it.structuralSystem }) { profile, value -> profile.copy(structuralSystem = value) }

// Each size is its own answer: a column section typed in the form does not undo a beam section answered meanwhile.
private val COLUMN_SECTION =
    ProfileFieldAccess({ it.memberSizes.column }) { profile, value ->
        profile.copy(memberSizes = profile.memberSizes.copy(column = value))
    }
private val BEAM_SECTION =
    ProfileFieldAccess({ it.memberSizes.beam }) { profile, value ->
        profile.copy(memberSizes = profile.memberSizes.copy(beam = value))
    }
private val WALL_THICKNESS =
    ProfileFieldAccess({ it.memberSizes.wallThicknessCm }) { profile, value ->
        profile.copy(memberSizes = profile.memberSizes.copy(wallThicknessCm = value))
    }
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
        ROOF_SHAPE,
        STOREYS_ALIKE,
        STRUCTURAL_SYSTEM,
        COLUMN_SECTION,
        BEAM_SECTION,
        WALL_THICKNESS,
    )

/** The questions of the profile form. The form can change these and the title, and nothing else. */
private val FORM_FIELDS: List<ProfileFieldAccess<*>> =
    listOf(
        PLACE,
        STOREYS,
        MATERIAL,
        SITE_CONTEXT,
        EXPANSION,
        ENGINEER,
        FOUNDATION,
        HISTORY,
        OPEN_GROUND_FLOOR,
        ROOF_SHAPE,
        STOREYS_ALIKE,
        STRUCTURAL_SYSTEM,
        COLUMN_SECTION,
        BEAM_SECTION,
        WALL_THICKNESS,
    )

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
 * never about a photograph and are kept. Colours and finishes of the appearance that a model took
 * from that photograph go with it; the ones the owner picked stay. The interview log is a record of what was asked and
 * answered, and is not rewritten.
 */
fun BuildingAssessment.withoutEvidence(evidenceId: String): BuildingAssessment {
    if (evidence.none { it.id == evidenceId }) return this
    return copy(
        evidence = evidence.filterNot { it.id == evidenceId },
        appearance = appearance?.withoutEvidence(evidenceId)?.takeUnless { it.isEmpty },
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
