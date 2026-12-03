package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.evidence.PhotoPicker
import io.github.jerrycode777.structlens.core.evidence.PickedPhoto
import io.github.jerrycode777.structlens.core.evidence.rememberPhotoPicker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.io.IOException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * What an inspection has to remember for longer than one screen: the owner's agreement, unsent
 * text, what the assistant just said, which photo is being taken and whether an action is still
 * running. Screens come and go (navigation, a language switch, a resized window) while this stays,
 * kept by the app, one per assessment. Nothing here is written to the app's files.
 */
@Stable
class InspectionMemory internal constructor(
    agreedToShareAnswers: Boolean = false,
    /** The subject of the photo the picker or camera is currently open for. */
    internal var pendingSubject: ElementType? = null,
    drafts: Map<String, String> = emptyMap(),
    /** The photo that the one being picked right now is meant to replace, if it is a retake. */
    internal var pendingReplacementId: String? = null,
) {
    /** True once the owner agreed to send interview answers to the live provider. */
    var hasAgreedToShareAnswers by mutableStateOf(agreedToShareAnswers)
        internal set

    /** What the assistant said about the last photo. */
    var note by mutableStateOf<AssistantNote?>(null)
        internal set

    /** True while a photo is being stored or the assistant is working. */
    var isBusy by mutableStateOf(false)
        internal set

    /** What is being done to a photo right now; null when idle or when the work is not about a photo. */
    var stage by mutableStateOf<InspectionStage?>(null)
        internal set

    /** Outcome of the last action that the owner should be told about. */
    var notice by mutableStateOf<InspectionNotice?>(null)
        internal set

    /** Text typed but not yet recorded: the interview answer under [INTERVIEW_DRAFT], questions under a finding id. */
    internal val drafts = mutableStateMapOf<String, String>().apply { putAll(drafts) }

    /** Photos picked while another action was running; they are stored as soon as it ends. */
    internal val waiting = ArrayDeque<suspend () -> InspectionOutcome>()

    companion object {
        const val INTERVIEW_DRAFT = ""

        /** Longest draft kept; the assistant accepts no more than this from the owner. */
        const val MAX_DRAFT_LENGTH = 2000
    }
}

/**
 * The [InspectionMemory] of every assessment opened in this run of the app. It can be saved, so
 * that when Android recreates the activity (rotation, or the camera taking over) unsent text is
 * still there and the photo that comes back is filed under the subject it was taken for. The
 * assistant's note and a running action are not saved.
 */
@Stable
class InspectionMemories internal constructor(
    restored: Map<String, InspectionMemory> = emptyMap(),
) {
    private val byAssessment = mutableStateMapOf<String, InspectionMemory>().apply { putAll(restored) }

    /** True while an action of [assessmentId] is running: its profile must not be edited or deleted under it. */
    fun isBusy(assessmentId: String): Boolean = byAssessment[assessmentId]?.isBusy == true

    /** True while any assessment has an action running. */
    val isAnyBusy: Boolean get() = byAssessment.values.any { it.isBusy }

    /** The memory of [assessmentId], created on first use. */
    fun of(assessmentId: String): InspectionMemory = byAssessment.getOrPut(assessmentId) { InspectionMemory() }

    /**
     * Withdraws every agreement to share answers. Called when the provider key, the model or the
     * data policy changes: the owner agreed to send their answers under the earlier settings only.
     */
    fun withdrawAgreements() {
        byAssessment.values.forEach { it.hasAgreedToShareAnswers = false }
    }

    internal fun snapshot(): String =
        JSON.encodeToString(
            byAssessment.map { (id, memory) ->
                SavedMemory(
                    id,
                    memory.hasAgreedToShareAnswers,
                    memory.pendingSubject?.name,
                    memory.drafts.toMap(),
                    memory.pendingReplacementId,
                )
            },
        )

    @Serializable
    private data class SavedMemory(
        val assessmentId: String,
        val agreedToShareAnswers: Boolean = false,
        val pendingSubject: String? = null,
        val drafts: Map<String, String> = emptyMap(),
        val pendingReplacementId: String? = null,
    )

    companion object {
        private val JSON = Json { ignoreUnknownKeys = true }

        /** Rebuilds the memories from [snapshot]; anything unreadable starts empty instead of failing. */
        internal fun restore(snapshot: String): InspectionMemories {
            val saved =
                try {
                    JSON.decodeFromString<List<SavedMemory>>(snapshot)
                } catch (_: Exception) {
                    emptyList()
                }
            return InspectionMemories(
                saved.associate { memory ->
                    memory.assessmentId to
                        InspectionMemory(
                            agreedToShareAnswers = memory.agreedToShareAnswers,
                            pendingSubject = ElementType.entries.firstOrNull { it.name == memory.pendingSubject },
                            drafts = memory.drafts,
                            pendingReplacementId = memory.pendingReplacementId,
                        )
                },
            )
        }

        val Saver: Saver<InspectionMemories, String> = Saver(save = { it.snapshot() }, restore = ::restore)
    }
}

/**
 * The actions of one inspection, one at a time: it connects the platform photo picker and the
 * [InspectionController] to the buttons of the screen.
 *
 * State lives in [memory] and actions run in [scope], both owned by the app rather than by a
 * screen, so leaving the screen neither cancels a turn nor loses its outcome.
 *
 * @param currentAssessment the stored assessment at the moment an action starts.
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

    /** True while a photo is being stored or the assistant is working; buttons are disabled meanwhile. */
    val isBusy: Boolean get() = memory.isBusy

    val notice: InspectionNotice? get() = memory.notice

    /** The step a photo is at while it is stored and analysed; null otherwise. */
    val stage: InspectionStage? get() = memory.stage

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

    /** The unsent interview answer. */
    val answerDraft: String get() = memory.drafts[InspectionMemory.INTERVIEW_DRAFT].orEmpty()

    /** The unsent question about [finding]. */
    fun questionDraft(finding: AssessmentFinding): String = memory.drafts[finding.id].orEmpty()

    fun updateAnswerDraft(text: String) = updateDraft(InspectionMemory.INTERVIEW_DRAFT, text)

    fun updateQuestionDraft(
        finding: AssessmentFinding,
        text: String,
    ) = updateDraft(finding.id, text)

    private fun updateDraft(
        key: String,
        text: String,
    ) {
        if (text.isEmpty()) {
            memory.drafts.remove(key)
        } else {
            memory.drafts[key] =
                text.take(InspectionMemory.MAX_DRAFT_LENGTH)
        }
    }

    fun takePhoto(subject: ElementType) {
        memory.pendingSubject = subject
        memory.pendingReplacementId = null
        picker.takePhoto()
    }

    fun choosePhoto(subject: ElementType) {
        memory.pendingSubject = subject
        memory.pendingReplacementId = null
        picker.pickImage()
    }

    /**
     * Opens the camera, or the gallery when [fromCamera] is false, for a photo that will take the
     * place of [evidence]. The old photo is removed only once the new one was stored.
     */
    fun replacePhoto(
        evidence: Evidence,
        fromCamera: Boolean,
    ) {
        memory.pendingSubject = evidence.subject
        memory.pendingReplacementId = evidence.id
        if (fromCamera) picker.takePhoto() else picker.pickImage()
    }

    /** Called only from the owner's confirmed "remove this photo". What rested on it alone goes with it. */
    fun removePhoto(evidenceId: String) = run { controller.removePhoto(currentAssessment(), evidenceId) }

    /** Called only from the owner's "send this photo" button for [evidenceId]. */
    fun sendPhotoForAnalysis(evidenceId: String) =
        run { controller.analysePhoto(currentAssessment(), evidenceId, ownerAgreedToSend = true, ::onStage) }

    /** Called only from the owner's "agree" buttons. */
    fun agreeToShareAnswers() {
        memory.hasAgreedToShareAnswers = true
    }

    /** Called only from the owner's "agree and start" button. */
    fun agreeToShareAnswersAndStart() {
        agreeToShareAnswers()
        askNextQuestion()
    }

    fun askNextQuestion() = run { controller.askNextQuestion(currentAssessment(), canInterview) }

    /** Sends the answer draft. The text leaves the field only once it is recorded in the interview. */
    fun sendAnswer() =
        sendDraft(
            InspectionMemory.INTERVIEW_DRAFT,
        ) { text -> controller.answer(currentAssessment(), text, canInterview) }

    /** Asks the assistant for a general explanation of [finding]. */
    fun explainFinding(finding: AssessmentFinding) =
        run { controller.explainFinding(currentAssessment(), finding, null, canInterview, replyLanguage()) }

    /** Sends the question draft about [finding]; it stays in the field unless it was answered and logged. */
    fun sendQuestion(finding: AssessmentFinding) =
        sendDraft(finding.id) { text ->
            controller.explainFinding(currentAssessment(), finding, text, canInterview, replyLanguage())
        }

    /**
     * Sends the draft under [key] and clears it only if the interview log changed, that is, only
     * when the owner's words are now kept there. After a failure the text is still in the field.
     */
    private fun sendDraft(
        key: String,
        send: suspend (String) -> InspectionOutcome,
    ) {
        val text = memory.drafts[key].orEmpty()
        if (text.isBlank()) return
        run {
            val logBefore = currentAssessment().interview
            val outcome = send(text)
            if (outcome.assessment.interview != logBefore && memory.drafts[key] == text) memory.drafts.remove(key)
            outcome
        }
    }

    internal fun onPhotoPicked(photo: PickedPhoto) {
        val subject = memory.pendingSubject ?: return
        val replacedId = memory.pendingReplacementId
        memory.pendingSubject = null
        memory.pendingReplacementId = null
        // A photo is never dropped: if something else is running, it waits its turn.
        run(queueIfBusy = true) {
            if (replacedId != null) {
                controller.replacePhoto(currentAssessment(), replacedId, photo, ::onStage)
            } else {
                controller.addPhoto(currentAssessment(), subject, photo, ::onStage)
            }
        }
    }

    private fun onStage(stage: InspectionStage) {
        memory.stage = stage
    }

    internal fun onPickerFailed() {
        memory.pendingSubject = null
        memory.pendingReplacementId = null
        memory.notice = InspectionNotice.PickerFailed
    }

    private fun run(
        queueIfBusy: Boolean = false,
        action: suspend () -> InspectionOutcome,
    ) {
        if (memory.isBusy) {
            if (queueIfBusy) memory.waiting.addLast(action)
            return
        }
        memory.isBusy = true
        memory.notice = null
        scope.launch {
            try {
                var next: (suspend () -> InspectionOutcome)? = action
                while (next != null) {
                    perform(next)
                    next = memory.waiting.removeFirstOrNull()
                }
            } finally {
                memory.isBusy = false
                memory.stage = null
            }
        }
    }

    /** Runs one action. A failure is reported, never thrown; only cancellation passes through. */
    private suspend fun perform(action: suspend () -> InspectionOutcome) {
        try {
            val outcome = action()
            memory.stage = null
            memory.notice = outcome.notice
            if (outcome.note != null) memory.note = outcome.note
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: IOException) {
            memory.notice = InspectionNotice.StorageFailed
        } catch (_: Exception) {
            // Not a storage problem: say so honestly instead of sending the owner to check free space.
            memory.notice = InspectionNotice.UnexpectedFailure
        }
    }
}

/**
 * Remembers the session for [assessmentId], bound to the platform photo picker and to its [memory].
 *
 * @param scope a scope that outlives the screen, so an action finishes even if the owner leaves.
 * @param replyLanguage English name of the app language, so explanations come in that language.
 * @param currentAssessment the stored assessment, read when an action starts.
 */
@Composable
fun rememberInspectionSession(
    assessmentId: String,
    controller: InspectionController,
    memory: InspectionMemory,
    scope: CoroutineScope,
    replyLanguage: String,
    currentAssessment: () -> BuildingAssessment,
): InspectionSession {
    val session =
        remember(assessmentId, controller, memory, scope, replyLanguage) {
            InspectionSession(controller, memory, scope, { replyLanguage }, currentAssessment)
        }
    session.picker = rememberPhotoPicker(onFailure = session::onPickerFailed, onPhoto = session::onPhotoPicked)
    return session
}
