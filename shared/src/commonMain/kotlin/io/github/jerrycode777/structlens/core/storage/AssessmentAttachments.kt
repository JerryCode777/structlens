package io.github.jerrycode777.structlens.core.storage

/**
 * Files that belong to an assessment but live outside its JSON document, such as its photographs.
 * [AssessmentStore] only needs to know that they must go away together with the assessment.
 */
fun interface AssessmentAttachments {
    /** Removes everything stored for [assessmentId]. Does nothing when there is nothing to remove. */
    suspend fun deleteAll(assessmentId: String)

    companion object {
        /** For assessments that keep no files outside their document. */
        val None = AssessmentAttachments { }
    }
}
