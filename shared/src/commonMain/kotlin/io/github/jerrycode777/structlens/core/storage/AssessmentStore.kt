package io.github.jerrycode777.structlens.core.storage

import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.Language
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Application state shared by every screen: the saved assessments plus the built-in demo cases.
 * A demo case is read-only and never written to storage.
 */
class AssessmentStore(
    private val repository: AssessmentRepository,
    private val engine: StructuralRuleEngine = StructuralRuleEngine(),
    private val newId: () -> String = ::randomAssessmentId,
    private val attachments: AssessmentAttachments = AssessmentAttachments.None,
) {
    private val saved = MutableStateFlow<List<BuildingAssessment>>(emptyList())
    private val all = MutableStateFlow(DemoAssessments.all)

    /** One write at a time: saves, updates and deletes never interleave. */
    private val writes = Mutex()

    /**
     * The saved assessments followed by the demo cases. The owner's own work comes first: there are
     * several demo cases, and they must not push it out of sight.
     */
    val assessments: StateFlow<List<BuildingAssessment>> = all.asStateFlow()

    /** Reads the saved assessments from the repository. Call once at start-up. */
    suspend fun load() {
        publish(repository.loadAll())
    }

    /**
     * Persists [assessment] and publishes it. A demo case is never saved.
     *
     * This replaces the whole stored assessment. A writer that only changes part of it, while
     * something else may be working on the same assessment, should use [update] instead.
     */
    suspend fun save(assessment: BuildingAssessment) {
        if (assessment.isDemo) return
        writes.withLock { store(assessment) }
    }

    /**
     * Applies [change] to the assessment stored under [id] right now and saves the result.
     *
     * Changes are applied one at a time to the latest stored state, so a change computed while
     * another writer was busy cannot overwrite that writer's work. Returns null, and saves nothing,
     * when the assessment was deleted in the meantime or is a demo case: a late writer never
     * brings a deleted assessment back.
     */
    suspend fun update(
        id: String,
        change: (BuildingAssessment) -> BuildingAssessment,
    ): BuildingAssessment? =
        writes.withLock {
            val current = saved.value.firstOrNull { it.id == id } ?: return@withLock null
            // The identity is not the caller's to change.
            change(current).copy(id = id, isDemo = false).also { store(it) }
        }

    /**
     * Deletes the assessment and the files that belong to it, such as its photographs. The
     * assessment leaves the list even when some of its files could not be removed.
     */
    suspend fun delete(id: String) {
        writes.withLock {
            repository.delete(id)
            try {
                attachments.deleteAll(id)
            } finally {
                publish(saved.value.filterNot { it.id == id })
            }
        }
    }

    private suspend fun store(assessment: BuildingAssessment) {
        repository.save(assessment)
        publish(saved.value.filterNot { it.id == assessment.id } + assessment)
    }

    /** The assessment with [id], including the demo cases, or null. */
    fun find(id: String): BuildingAssessment? = all.value.firstOrNull { it.id == id }

    /** Runs the rule engine on [assessment], writing the findings in [language]. */
    fun evaluate(
        assessment: BuildingAssessment,
        language: Language = Language.ENGLISH,
    ): AssessmentResult = engine.evaluate(assessment, language)

    /** A blank assessment with a fresh id. It is not stored until [save] is called. */
    fun newAssessment(): BuildingAssessment = BuildingAssessment(id = newId(), title = "")

    private fun publish(savedAssessments: List<BuildingAssessment>) {
        saved.value = savedAssessments
        all.value = savedAssessments + DemoAssessments.all
    }
}

@OptIn(ExperimentalUuidApi::class)
private fun randomAssessmentId(): String = Uuid.random().toString()
