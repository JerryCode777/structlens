package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.evidence.PhotoPicker
import io.github.jerrycode777.structlens.core.evidence.PickedPhoto
import io.github.jerrycode777.structlens.core.evidence.rememberPhotoPicker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What an inspection has to remember for longer than one screen composition: switching the language
 * rebuilds every screen, and that must not withdraw the owner's agreement, drop what the assistant
 * just said or forget which photo was being taken. Kept by the app, one per assessment; nothing here
 * is written to the app's files.
 */
@Stable
class InspectionMemory internal constructor(
    agreedToShareAnswers: Boolean = false,
    /** The subject of the photo the picker or camera is currently open for. */
    internal var pendingSubject: ElementType? = null,
) {
    /** True once the owner agreed to send interview answers to the live provider. */
    var hasAgreedToShareAnswers by mutableStateOf(agreedToShareAnswers)
        internal set

    /** What the assistant said about the last photo. */
    var note by mutableStateOf<AssistantNote?>(null)
        internal set
}

/**
 * The [InspectionMemory] of every assessment opened in this run of the app. It can be saved, so
 * that when Android recreates the activity while the camera is open, the photo that comes back is
 * still filed under the subject it was taken for. The assistant's note is not saved.
 */
@Stable
class InspectionMemories internal constructor(
    restored: Map<String, InspectionMemory> = emptyMap(),
) {
    private val byAssessment = restored.toMutableMap()

    /** The memory of [assessmentId], created on first use. */
    fun of(assessmentId: String): InspectionMemory = byAssessment.getOrPut(assessmentId) { InspectionMemory() }

    /** One line per assessment: id, agreement and pending subject. */
    internal fun snapshot(): List<String> =
        byAssessment.map { (id, memory) ->
            listOf(
                id,
                memory.hasAgreedToShareAnswers.toString(),
                memory.pendingSubject?.name.orEmpty(),
            ).joinToString(SEPARATOR)
        }

    companion object {
        private const val SEPARATOR = "|"
        private const val FIELDS = 3

        internal fun restore(snapshot: List<String>): InspectionMemories =
            InspectionMemories(
                snapshot
                    .map { it.split(SEPARATOR) }
                    .filter { it.size == FIELDS }
                    .associate { (id, agreed, subject) ->
                        id to
                            InspectionMemory(agreed.toBoolean(), ElementType.entries.firstOrNull { it.name == subject })
                    },
            )

        val Saver: Saver<InspectionMemories, Any> = listSaver(save = { it.snapshot() }, restore = ::restore)
    }
}

/**
 * Screen-side state of one inspection: it connects the platform photo picker and the
 * [InspectionController] to the buttons of the screen, one action at a time.
 */
@Stable
class InspectionSession internal constructor(
    private val controller: InspectionController,
    private val memory: InspectionMemory,
    private val scope: CoroutineScope,
    private val replyLanguage: () -> String,
    private val currentAssessment: () -> BuildingAssessment,
) {
    internal lateinit var picker: PhotoPicker

    /** True while a photo is being stored or the assistant is working; actions are ignored meanwhile. */
    var isBusy by mutableStateOf(false)
        private set

    var notice by mutableStateOf<InspectionNotice?>(null)
        private set

    /** What the assistant said about the last photo. */
    val note: AssistantNote? get() = memory.note

    /** True once the owner agreed to send interview answers to the live provider. */
    val hasAgreedToShareAnswers: Boolean get() = memory.hasAgreedToShareAnswers

    val hasAssistant: Boolean get() = controller.hasAssistant

    val isSynthetic: Boolean get() = controller.isSynthetic

    val requiresConsent: Boolean get() = controller.requiresConsent

    /** True when the interview may run: scripted agents need no agreement, live ones do. */
    val canInterview: Boolean get() = hasAssistant && (!requiresConsent || hasAgreedToShareAnswers)

    val canTakePhoto: Boolean get() = picker.canTakePhoto

    fun takePhoto(subject: ElementType) {
        memory.pendingSubject = subject
        picker.takePhoto()
    }

    fun choosePhoto(subject: ElementType) {
        memory.pendingSubject = subject
        picker.pickImage()
    }

    /** Called only from the owner's "send this photo" button for [evidenceId]. */
    fun sendPhotoForAnalysis(evidenceId: String) =
        run { controller.analysePhoto(currentAssessment(), evidenceId, ownerAgreedToSend = true) }

    /** Called only from the owner's "agree" buttons. */
    fun agreeToShareAnswers() {
        memory.hasAgreedToShareAnswers = true
    }

    /** Called only from the owner's "agree and start" button. */
    fun agreeToShareAnswersAndStart() {
        agreeToShareAnswers()
        askNextQuestion()
    }

    /** Asks the assistant to explain [finding]; a null [question] asks for a general explanation. */
    fun explainFinding(
        finding: AssessmentFinding,
        question: String?,
    ) = run { controller.explainFinding(currentAssessment(), finding, question, canInterview, replyLanguage()) }

    fun askNextQuestion() = run { controller.askNextQuestion(currentAssessment(), canInterview) }

    fun answer(text: String) = run { controller.answer(currentAssessment(), text, canInterview) }

    internal fun onPhotoPicked(photo: PickedPhoto) {
        val subject = memory.pendingSubject ?: return
        memory.pendingSubject = null
        run { controller.addPhoto(currentAssessment(), subject, photo) }
    }

    internal fun onPickerFailed() {
        memory.pendingSubject = null
        notice = InspectionNotice.PickerFailed
    }

    private fun run(action: suspend () -> InspectionOutcome) {
        if (isBusy) return
        isBusy = true
        notice = null
        scope.launch {
            try {
                val outcome = action()
                notice = outcome.notice
                if (outcome.note != null) memory.note = outcome.note
            } finally {
                isBusy = false
            }
        }
    }
}

/**
 * Remembers the session for [assessment], bound to the platform photo picker and to its [memory].
 *
 * @param replyLanguage English name of the app language, so explanations come in that language.
 */
@Composable
fun rememberInspectionSession(
    assessment: BuildingAssessment,
    controller: InspectionController,
    memory: InspectionMemory,
    replyLanguage: String,
): InspectionSession {
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(assessment)
    val language by rememberUpdatedState(replyLanguage)
    val session =
        remember(
            assessment.id,
            controller,
            memory,
        ) { InspectionSession(controller, memory, scope, { language }) { latest } }
    session.picker = rememberPhotoPicker(onFailure = session::onPickerFailed, onPhoto = session::onPhotoPicked)
    return session
}
