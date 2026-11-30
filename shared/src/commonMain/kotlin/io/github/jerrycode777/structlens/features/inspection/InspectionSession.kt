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
 * Screen-side state of one inspection: it connects the platform photo picker and the
 * [InspectionController] to the buttons of the screen, one action at a time.
 */
@Stable
class InspectionSession internal constructor(
    private val controller: InspectionController,
    private val scope: CoroutineScope,
    private val currentAssessment: () -> BuildingAssessment,
) {
    internal lateinit var picker: PhotoPicker
    private var pendingSubject: ElementType? = null

    /** True while a photo is being stored or the assistant is working; actions are ignored meanwhile. */
    var isBusy by mutableStateOf(false)
        private set

    var notice by mutableStateOf<InspectionNotice?>(null)
        private set

    /** What the assistant said about the last photo, for this session only. */
    var note by mutableStateOf<AssistantNote?>(null)
        private set

    /**
     * True once the owner agreed, in this session, to send interview answers to the live provider.
     * It is not remembered between sessions: the question is asked again next time.
     */
    var hasAgreedToShareAnswers by mutableStateOf(false)
        private set

    val hasAssistant: Boolean get() = controller.hasAssistant

    val isSynthetic: Boolean get() = controller.isSynthetic

    val requiresConsent: Boolean get() = controller.requiresConsent

    /** True when the interview may run: scripted agents need no agreement, live ones do. */
    val canInterview: Boolean get() = hasAssistant && (!requiresConsent || hasAgreedToShareAnswers)

    val canTakePhoto: Boolean get() = picker.canTakePhoto

    fun takePhoto(subject: ElementType) {
        pendingSubject = subject
        picker.takePhoto()
    }

    fun choosePhoto(subject: ElementType) {
        pendingSubject = subject
        picker.pickImage()
    }

    /** Called only from the owner's "send this photo" button for [evidenceId]. */
    fun sendPhotoForAnalysis(evidenceId: String) =
        run { controller.analysePhoto(currentAssessment(), evidenceId, ownerAgreedToSend = true) }

    /** Called only from the owner's "agree and start" button. */
    fun agreeToShareAnswersAndStart() {
        hasAgreedToShareAnswers = true
        askNextQuestion()
    }

    fun askNextQuestion() = run { controller.askNextQuestion(currentAssessment(), canInterview) }

    fun answer(text: String) = run { controller.answer(currentAssessment(), text, canInterview) }

    internal fun onPhotoPicked(photo: PickedPhoto) {
        val subject = pendingSubject ?: return
        pendingSubject = null
        run { controller.addPhoto(currentAssessment(), subject, photo) }
    }

    internal fun onPickerFailed() {
        pendingSubject = null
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
                if (outcome.note != null) note = outcome.note
            } finally {
                isBusy = false
            }
        }
    }
}

/** Remembers the session for [assessment], bound to the platform photo picker. */
@Composable
fun rememberInspectionSession(
    assessment: BuildingAssessment,
    controller: InspectionController,
): InspectionSession {
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(assessment)
    val session = remember(assessment.id, controller) { InspectionSession(controller, scope) { latest } }
    session.picker = rememberPhotoPicker(onFailure = session::onPickerFailed, onPhoto = session::onPhotoPicked)
    return session
}
