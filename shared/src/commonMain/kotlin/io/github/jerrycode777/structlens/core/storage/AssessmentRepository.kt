package io.github.jerrycode777.structlens.core.storage

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment

/** Port for persisting assessments. Implementations decide where the data lives. */
interface AssessmentRepository {
    /** Every readable assessment. Unreadable entries are skipped, not reported as failures. */
    suspend fun loadAll(): List<BuildingAssessment>

    /** Creates the assessment or replaces the stored one with the same id. */
    suspend fun save(assessment: BuildingAssessment)

    /** Removes the assessment with [id]. Does nothing when it does not exist. */
    suspend fun delete(id: String)
}
