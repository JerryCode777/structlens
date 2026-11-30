package io.github.jerrycode777.structlens.features.profile

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.storage.AssessmentStore
import io.github.jerrycode777.structlens.features.inspection.applyProfileForm

/**
 * Saves what the owner did in the profile form. For an existing assessment only the title and the
 * answers changed since the form was opened are written, on top of whatever is stored at this
 * moment: photos, observations, the interview, and an answer the interview recorded while the form
 * was open and the owner did not touch, are all kept.
 *
 * @param opened the stored assessment as it was when the form opened, or null when the form is
 *   creating a new assessment; only then is a whole assessment written.
 * @return the stored assessment, or null when it was deleted while the form was open: a late save
 *   never brings it back.
 */
suspend fun saveProfileForm(
    store: AssessmentStore,
    opened: BuildingAssessment?,
    form: BuildingAssessment,
): BuildingAssessment? =
    if (opened == null) {
        store.save(form)
        form
    } else {
        store.update(form.id) { latest -> applyProfileForm(opened, form, latest) }
    }
