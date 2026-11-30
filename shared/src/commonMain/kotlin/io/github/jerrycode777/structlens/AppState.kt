package io.github.jerrycode777.structlens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.jerrycode777.structlens.core.agent.VisionAgent
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import io.github.jerrycode777.structlens.core.storage.AssessmentStore
import io.github.jerrycode777.structlens.features.inspection.InspectionMemories
import io.github.jerrycode777.structlens.features.settings.AppSettings
import io.github.jerrycode777.structlens.features.transfer.AssessmentFileTransfer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope

/**
 * What the app keeps for longer than one screen. Everything here lives above the language switch,
 * which rebuilds every screen, and the saveable parts also survive Android recreating the activity.
 */
@Stable
internal class AppState(
    val services: AppServices,
    val settings: AppSettings,
    /** Outlives the screens: an action started on one screen finishes after the owner leaves it. */
    val scope: CoroutineScope,
    val navigator: Navigator,
    val profileForm: ProfileFormState,
    val inspectionMemories: InspectionMemories,
    /** Owned here so an import or export, and what it reported, survive a language switch. */
    val fileTransfer: AssessmentFileTransfer,
    val storage: StorageGuard,
) {
    val store: AssessmentStore get() = services.store

    /**
     * False until the saved assessments have been read. Until then a restored screen waits for its
     * assessment instead of concluding that it was deleted.
     */
    var storeLoaded by mutableStateOf(false)
        internal set

    /** Opens the profile form on [assessment]; [isNew] when the form is creating it. */
    fun openProfile(
        assessment: BuildingAssessment,
        isNew: Boolean = false,
    ) {
        profileForm.open(assessment, isNew)
        navigator.open(Screen.Profile(assessment.id))
    }
}

/** Builds the [AppState] for [dataDirectory] and loads what is stored there. */
@Composable
internal fun rememberAppState(
    dataDirectory: String,
    settings: AppSettings,
    agentOverride: VisionAgent?,
): AppState {
    val services = remember(dataDirectory, agentOverride) { AppServices(dataDirectory, agentOverride) }
    val scope = rememberCoroutineScope()
    val navigator = rememberSaveable(saver = Navigator.Saver) { Navigator() }
    val profileForm = rememberSaveable(saver = ProfileFormState.Saver) { ProfileFormState() }
    val inspectionMemories = rememberSaveable(saver = InspectionMemories.Saver) { InspectionMemories() }
    val fileTransfer = remember { AssessmentFileTransfer() }
    val storage = remember { StorageGuard() }
    val state =
        remember(services, settings) {
            AppState(services, settings, scope, navigator, profileForm, inspectionMemories, fileTransfer, storage)
        }
    LaunchedEffect(state) {
        storage.guarded { services.store.load() }
        state.storeLoaded = true
        storage.guarded { services.agentSettings.load() }
    }
    return state
}

/**
 * The profile form's working copy. It is kept here, not in the screen, so a half-filled form
 * survives a language switch and an activity recreation.
 */
@Stable
internal class ProfileFormState(
    draft: BuildingAssessment? = null,
    opened: BuildingAssessment? = null,
) {
    /** What the form shows and the owner edits. */
    var draft by mutableStateOf(draft)

    /** The stored assessment as it was when the form opened; null while the form creates a new one. */
    var opened by mutableStateOf(opened)
        private set

    fun open(
        assessment: BuildingAssessment,
        isNew: Boolean,
    ) {
        draft = assessment
        opened = assessment.takeUnless { isNew }
    }

    /** Starts the form again from [stored], after something else changed the assessment. */
    fun reload(stored: BuildingAssessment) {
        draft = stored
        opened = stored
    }

    companion object {
        /** Both copies are saved as the same JSON the repository writes; an empty string stands for none. */
        val Saver: Saver<ProfileFormState, Any> =
            listSaver(
                save = { state ->
                    listOf(state.draft, state.opened).map { it?.let(AssessmentCodec::encode).orEmpty() }
                },
                restore = { (draft, opened) ->
                    ProfileFormState(AssessmentCodec.decodeOrNull(draft), AssessmentCodec.decodeOrNull(opened))
                },
            )
    }
}

/**
 * Keeps a failure of the device storage from taking the app down. A full disk or an unreadable
 * file is remembered here and shown in a banner until the owner dismisses it.
 */
@Stable
internal class StorageGuard {
    var failed by mutableStateOf(false)
        private set

    /** Runs [block]; returns false, and raises the banner, when the device storage failed. */
    suspend fun guarded(block: suspend () -> Unit): Boolean =
        try {
            block()
            true
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            failed = true
            false
        }

    fun dismiss() {
        failed = false
    }
}
