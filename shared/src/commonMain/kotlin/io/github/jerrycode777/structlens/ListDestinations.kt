package io.github.jerrycode777.structlens

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.Countries
import io.github.jerrycode777.structlens.core.domain.Country
import io.github.jerrycode777.structlens.features.assessments.AssessmentsScreen
import io.github.jerrycode777.structlens.features.path.PathStepId
import io.github.jerrycode777.structlens.features.path.assessmentPath
import io.github.jerrycode777.structlens.features.path.stepToContinue
import io.github.jerrycode777.structlens.features.profile.ProfileScreen
import io.github.jerrycode777.structlens.features.profile.saveProfileForm
import io.github.jerrycode777.structlens.features.settings.SettingsScreen
import io.github.jerrycode777.structlens.features.shell.SystemBackHandler
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.assessment_delete_body
import io.github.jerrycode777.structlens.resources.assessment_delete_confirm
import io.github.jerrycode777.structlens.resources.assessment_delete_title
import io.github.jerrycode777.structlens.resources.cancel
import io.github.jerrycode777.structlens.resources.profile_continue
import io.github.jerrycode777.structlens.resources.profile_leave_body
import io.github.jerrycode777.structlens.resources.profile_leave_discard
import io.github.jerrycode777.structlens.resources.profile_leave_keep
import io.github.jerrycode777.structlens.resources.profile_leave_title
import io.github.jerrycode777.structlens.resources.profile_save_continue
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** The list of assessments, where one is opened, created or imported. */
@Composable
internal fun AssessmentsDestination(shown: Shown) {
    val state = shown.state
    val navigator = state.navigator
    AssessmentsScreen(
        assessments = shown.assessments,
        resultOf = { state.store.evaluate(it, shown.language.content) },
        wide = shown.wide,
        // Every assessment opens on its overview: the steps in order and the one to do now.
        onOpen = { navigator.openOverview(it.id) },
        photoStart = shown.photoStart,
        // The board where the screening starts, which stands under every screen of the professional mode.
        onDraw = { navigator.jumpTo(Screen.Start) },
        focusExamples = state.showExamplesOnList,
        onExamplesFocused = { state.showExamplesOnList = false },
        onNew = { state.openProfile(state.store.newAssessment(), isNew = true) },
        onOpenSettings = { navigator.open(Screen.Settings) },
        onImport = shown.fileTransfer::importAssessment,
        importNotice = shown.fileTransfer.importNotice,
        isTransferring = shown.fileTransfer.isBusy,
        onOpenImported = { id -> navigator.openOverview(id) },
        thumbnailLoaderOf = state.services::thumbnailImages,
    )
}

/** Settings: language, the AI provider and the data kept on this device. */
@Composable
internal fun SettingsDestination(shown: Shown) {
    val state = shown.state
    SettingsScreen(
        language = shown.language,
        agentSettings = state.services.agentSettings,
        // The owner agreed to share answers under the earlier key, model and data policy.
        onAgentSettingsChange = state.inspectionMemories::withdrawAgreements,
        savedAssessments = shown.assessments.count { !it.isDemo },
        deletingBlocked = state.inspectionMemories.isAnyBusy,
        wide = shown.wide,
        onLanguageChange = state.settings::selectLanguage,
        sounds =
            state.settings.sounds
                .collectAsState()
                .value,
        onSoundsChange = state.settings::selectSounds,
        onDeleteAll = {
            // One file that cannot be deleted does not stop the others.
            state.scope.launch {
                shown.assessments.filterNot { it.isDemo }.forEach {
                    state.storage.guarded {
                        state.store.delete(
                            it.id,
                        )
                    }
                }
                // A staged export holds the same answers and photos.
                state.storage.guarded { state.services.exportStaging.clear() }
            }
        },
        onBack = state.navigator::back,
    )
}

/** The profile form, on the working copy kept in [AppState.profileForm]. */
@Composable
internal fun ProfileDestination(
    shown: Shown,
    current: Screen.Profile,
) {
    val state = shown.state
    val navigator = state.navigator
    val form = state.profileForm
    val draft = form.draft?.takeIf { it.id == current.assessmentId }
    if (draft == null) {
        LaunchedEffect(current) { navigator.back() }
        return
    }
    val busy = state.inspectionMemories.isBusy(draft.id)
    // When a running action ends, the form starts again from what is stored now. Nothing typed
    // is lost: the form was read-only while it ran.
    var wasBusy by remember(draft.id) { mutableStateOf(busy) }
    LaunchedEffect(busy) {
        if (wasBusy && !busy) state.store.find(draft.id)?.let(form::reload)
        wasBusy = busy
    }
    var confirmingDelete by remember(draft.id) { mutableStateOf(false) }
    if (confirmingDelete) {
        DeleteAssessmentDialog(
            onCancel = { confirmingDelete = false },
            onDelete = {
                confirmingDelete = false
                state.scope.launch {
                    // Whether or not the files could be removed, the form of that assessment is left.
                    state.storage.guarded { state.store.delete(draft.id) }
                    navigator.jumpTo(Screen.Assessments)
                }
            },
        )
    }
    // Declared after the app's own handler, so it is the one asked while there is something to lose.
    SystemBackHandler(enabled = form.hasUnsavedChanges) { form.leave(navigator::back) }
    if (form.pendingLeave != null) LeaveWithoutSavingDialog(onStay = form::stay, onDiscard = form::discardAndLeave)
    ProfileScreen(
        draft = draft,
        wide = shown.wide,
        onDraftChange = { form.draft = it },
        // An example's answers are shown; only one's own can be changed.
        readOnly = busy || draft.isDemo,
        isExample = draft.isDemo,
        // A stored assessment has the path around its details; a new one does not exist yet.
        framed = form.opened != null,
        suggestedCountry = state.deviceCountry,
        saveLabel =
            stringResource(
                // A new assessment starts with this form and goes on to its first photo. For a stored
                // one the details are the fourth step: saving them leads on, never back to the photos.
                if (form.opened == null) Res.string.profile_continue else Res.string.profile_save_continue,
            ),
        openSections = form.openSections,
        onToggleSection = form::toggle,
        // The floor plan and the drawings have their own step; the form does not repeat them.
        onDelete = { confirmingDelete = true }.takeIf { form.opened != null && !draft.isDemo },
        onBack = { form.leave(navigator::back) },
        onSave = { saved ->
            val alreadyStored = form.opened != null
            state.scope.launch {
                var stored: BuildingAssessment? = null
                val written = state.storage.guarded { stored = saveProfileForm(state.store, form.opened, saved) }
                when {
                    !written -> {
                        // The form stays open with everything typed.
                    }

                    // Deleted while the form was open: it is not brought back.
                    stored == null -> {
                        navigator.jumpTo(Screen.Assessments)
                    }

                    // On to the step to do now, with the overview underneath.
                    else -> {
                        val kept = checkNotNull(stored)
                        val path = assessmentPath(kept, state.store.evaluate(kept), state.visitedSteps(kept.id))
                        val drawingsToAttach =
                            kept.profile.hasStructuralDrawings == Answer.YES && kept.drawings.isEmpty()
                        val next =
                            when {
                                // Said to exist and not attached yet: the next thing to do is to attach them.
                                drawingsToAttach -> {
                                    PathStepId.FLOOR_PLAN
                                }

                                // The details come after the photos on the path: from here the way is on.
                                alreadyStored -> {
                                    PathStepId.FINDINGS
                                }

                                else -> {
                                    when (val toContinue = path.stepToContinue.id) {
                                        PathStepId.DETAILS -> PathStepId.FINDINGS

                                        // The form's button says it goes on to the photos, and it does.
                                        PathStepId.FLOOR_PLAN -> PathStepId.PHOTOS

                                        else -> toContinue
                                    }
                                }
                            }
                        navigator.openStep(kept.id, next)
                        // The sheets are opened from the board: go straight to them.
                        if (drawingsToAttach) navigator.open(Screen.Drawings(kept.id))
                    }
                }
            }
        },
    )
}

/** Asked before leaving the profile form with changes that were not saved. */
@Composable
private fun LeaveWithoutSavingDialog(
    onStay: () -> Unit,
    onDiscard: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onStay,
        title = { Text(stringResource(Res.string.profile_leave_title)) },
        text = { Text(stringResource(Res.string.profile_leave_body)) },
        confirmButton = {
            TextButton(onClick = onDiscard) {
                Text(stringResource(Res.string.profile_leave_discard), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onStay) { Text(stringResource(Res.string.profile_leave_keep)) } },
    )
}

/** Asked before one assessment is removed from the device. */
@Composable
private fun DeleteAssessmentDialog(
    onCancel: () -> Unit,
    onDelete: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(Res.string.assessment_delete_title)) },
        text = { Text(stringResource(Res.string.assessment_delete_body)) },
        confirmButton = {
            TextButton(onClick = onDelete) {
                Text(stringResource(Res.string.assessment_delete_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** The country a language tag names in its region part: "es-PE" gives Peru, "es" gives nothing. */
internal fun countryOfLanguageTag(tag: String): Country? =
    tag
        .split('-', '_')
        .drop(1)
        .firstOrNull { it.length == 2 && it.all(Char::isLetter) }
        ?.let(Countries::byCode)
