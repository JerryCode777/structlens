package io.github.jerrycode777.structlens.features.profile

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.storage.AssessmentStore
import io.github.jerrycode777.structlens.features.inspection.applyProfileForm

/**
 * Saves what the profile form holds. An existing assessment gets only its title and the form's
 * answers changed, on top of whatever is stored at this moment, so photos, observations and the
 * interview recorded while the form was open are kept.
 *
 * @param isNew true for an assessment the form is creating; only then is a whole assessment written.
 * @return the stored assessment, or null when it was deleted while the form was open: a late save
 *   never brings it back.
 */
suspend fun saveProfileForm(
    store: AssessmentStore,
    form: BuildingAssessment,
    isNew: Boolean,
): BuildingAssessment? =
    if (isNew) {
        store.save(form)
        form
    } else {
        store.update(form.id) { latest -> applyProfileForm(form, latest) }
    }
