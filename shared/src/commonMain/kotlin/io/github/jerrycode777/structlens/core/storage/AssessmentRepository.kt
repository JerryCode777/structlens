package io.github.jerrycode777.structlens.core.storage

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment

/** Port for persisting assessments. Implementations decide where the data lives. */
interface AssessmentRepository {
    suspend fun loadAll(): List<BuildingAssessment>

    suspend fun save(assessment: BuildingAssessment)

    suspend fun delete(id: String)
}
