package io.github.jerrycode777.structlens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.features.inspection.LocalFramedPhotoLoader
import io.github.jerrycode777.structlens.features.inspection.PhotoStart
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.transfer.AssessmentFileTransfer

/** Everything a destination needs to know about what is on screen right now. */
@Immutable
internal class Shown(
    val state: AppState,
    val current: Screen,
    /** The stored assessment the current screen belongs to, if it has one and it still exists. */
    val assessment: BuildingAssessment?,
    val assessments: List<BuildingAssessment>,
    /** True when the window has room for multi-pane layouts. */
    val wide: Boolean,
    val language: AppLanguage,
    /** True when live analysis is possible: a provider key is saved, or the contest demo access is on. */
    val aiAvailable: Boolean,
    val fileTransfer: AssessmentFileTransfer,
    val photoStart: PhotoStart,
)

/** Shows the screen of the current destination. The title and the drawing start are drawn full-bleed by the scaffold. */
@Composable
internal fun Destination(shown: Shown) {
    val assessment = shown.assessment
    when (val current = shown.current) {
        Screen.Welcome, Screen.Start -> Unit
        Screen.Assessments -> AssessmentsDestination(shown)
        Screen.Settings -> SettingsDestination(shown)
        Screen.Game -> GameMapDestination(shown)
        is Screen.GameLevel -> GameLevelDestination(shown, current)
        is Screen.GameBuilding -> GameBuildingDestination(shown, current)
        is Screen.Profile -> ProfileDestination(shown, current)
        is Screen.Inspection -> assessment.orLeave(shown) { InspectionDestination(shown, it) }
        is Screen.Evidence -> assessment.orLeave(shown) { EvidenceDestination(shown, it, current) }
        is Screen.Findings -> assessment.orLeave(shown) { FindingsDestination(shown, it, current) }
        is Screen.FindingQuestions -> assessment.orLeave(shown) { FindingQuestionsDestination(shown, it, current) }
        is Screen.Report -> assessment.orLeave(shown) { ReportDestination(shown, it) }
        is Screen.Plan -> assessment.orLeave(shown) { PlanBoardDestination(shown, it) }
        is Screen.Model -> assessment.orLeave(shown) { ModelDestination(shown, it) }
        is Screen.Drawings -> assessment.orLeave(shown) { DrawingsDestination(shown, it) }
        is Screen.Overview -> assessment.orLeave(shown) { OverviewDestination(shown, it) }
    }
}

/** Shows [content] for the assessment, or goes back when the assessment no longer exists. */
@Composable
private fun BuildingAssessment?.orLeave(
    shown: Shown,
    content: @Composable (BuildingAssessment) -> Unit,
) {
    if (this == null) {
        LeaveIfGone(shown.state)
    } else {
        // Every screen of an assessment can show its photos with their marks, from its own folder only.
        val framedPhotos = remember(shown.state.services, id) { shown.state.services.framedPhotos(id) }
        CompositionLocalProvider(LocalFramedPhotoLoader provides framedPhotos) { content(this) }
    }
}

/**
 * Leaves a screen whose assessment (or photo, or finding) is gone. It waits until the saved
 * assessments have loaded, so a screen restored at start is not closed before its data arrives.
 */
@Composable
internal fun LeaveIfGone(state: AppState) {
    val navigator = state.navigator
    LaunchedEffect(navigator.current, state.storeLoaded) { if (state.storeLoaded) navigator.back() }
}
