package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
 * just said or forget which photo was being taken. Kept by the app, one per assessment, for as long
 * as the app runs; nothing here is written to disk.
 */
@Stable
class InspectionMemory {
    /** True once the owner agreed to send interview answers to the live provider. */
    var hasAgreedToShareAnswers by mutableStateOf(false)
        internal set

    /** What the assistant said about the last photo. */
    var note by mutableStateOf<AssistantNote?>(null)
        internal set

    /** The subject of the photo the picker or camera is currently open for. */
    internal var pendingSubject: ElementType? = null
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

    /** Called only from the owner's "agree and start" button. */
    fun agreeToShareAnswersAndStart() {
        memory.hasAgreedToShareAnswers = true
        askNextQuestion()
    }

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

/** Remembers the session for [assessment], bound to the platform photo picker and to its [memory]. */
@Composable
fun rememberInspectionSession(
    assessment: BuildingAssessment,
    controller: InspectionController,
    memory: InspectionMemory,
): InspectionSession {
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(assessment)
    val session =
        remember(assessment.id, controller, memory) { InspectionSession(controller, memory, scope) { latest } }
    session.picker = rememberPhotoPicker(onFailure = session::onPickerFailed, onPhoto = session::onPhotoPicked)
    return session
}
