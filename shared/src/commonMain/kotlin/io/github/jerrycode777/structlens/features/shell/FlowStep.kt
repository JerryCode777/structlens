package io.github.jerrycode777.structlens.features.shell

/** The three steps of an assessment, in the order the owner goes through them. */
enum class FlowStep {
    PROFILE,
    INSPECTION,
    FINDINGS,
    ;

    /** Position shown to the owner, starting at 1. */
    val number: Int get() = ordinal + 1

    companion object {
        val COUNT: Int = entries.size
    }
}
