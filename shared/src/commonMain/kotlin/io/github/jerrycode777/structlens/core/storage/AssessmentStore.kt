package io.github.jerrycode777.structlens.core.storage

import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Application state shared by every screen: the saved assessments plus the built-in demo case.
 * The demo case is read-only and never written to storage.
 */
class AssessmentStore(
    private val repository: AssessmentRepository,
    private val engine: StructuralRuleEngine = StructuralRuleEngine(),
    private val newId: () -> String = ::randomAssessmentId,
    private val attachments: AssessmentAttachments = AssessmentAttachments.None,
) {
    private val saved = MutableStateFlow<List<BuildingAssessment>>(emptyList())
    private val all = MutableStateFlow(listOf(DemoAssessments.unverifiedExpansion))

    val assessments: StateFlow<List<BuildingAssessment>> = all.asStateFlow()

    suspend fun load() {
        publish(repository.loadAll())
    }

    suspend fun save(assessment: BuildingAssessment) {
        if (assessment.isDemo) return
        repository.save(assessment)
        publish(saved.value.filterNot { it.id == assessment.id } + assessment)
    }

    /** Deletes the assessment and the files that belong to it, such as its photographs. */
    suspend fun delete(id: String) {
        repository.delete(id)
        attachments.deleteAll(id)
        publish(saved.value.filterNot { it.id == id })
    }

    fun find(id: String): BuildingAssessment? = all.value.firstOrNull { it.id == id }

    fun evaluate(assessment: BuildingAssessment): AssessmentResult = engine.evaluate(assessment)

    fun newAssessment(): BuildingAssessment = BuildingAssessment(id = newId(), title = "")

    private fun publish(savedAssessments: List<BuildingAssessment>) {
        saved.value = savedAssessments
        all.value = listOf(DemoAssessments.unverifiedExpansion) + savedAssessments
    }
}

@OptIn(ExperimentalUuidApi::class)
private fun randomAssessmentId(): String = Uuid.random().toString()
