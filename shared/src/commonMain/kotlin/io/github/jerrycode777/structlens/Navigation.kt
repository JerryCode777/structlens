package io.github.jerrycode777.structlens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.features.shell.RailItem
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.nav_assessments
import io.github.jerrycode777.structlens.resources.nav_findings
import io.github.jerrycode777.structlens.resources.nav_inspection
import io.github.jerrycode777.structlens.resources.nav_profile
import io.github.jerrycode777.structlens.resources.nav_report
import io.github.jerrycode777.structlens.resources.nav_settings
import org.jetbrains.compose.resources.stringResource

/** Every destination of the app. Destinations inside an assessment carry its id. */
internal sealed interface Screen {
    /** Id of the assessment this destination belongs to, if any. */
    val assessmentId: String? get() = null

    data object Welcome : Screen

    data object Assessments : Screen

    data object Settings : Screen

    data class Profile(
        override val assessmentId: String,
    ) : Screen

    data class Inspection(
        override val assessmentId: String,
    ) : Screen

    data class Evidence(
        override val assessmentId: String,
        val evidenceId: String,
    ) : Screen

    data class Findings(
        override val assessmentId: String,
        /** Finding to show first, when arriving from a photo or a report line. */
        val findingId: String? = null,
    ) : Screen

    data class Report(
        override val assessmentId: String,
    ) : Screen
}

/**
 * Back stack of [Screen]s. The on-screen back button, the Android system back gesture and the
 * navigation rail all go through it, so they can never disagree about where "back" leads.
 */
internal class Navigator {
    private val stack = mutableStateListOf<Screen>(Screen.Welcome)

    val current: Screen get() = stack.last()

    val canGoBack: Boolean get() = stack.size > 1

    fun open(screen: Screen) {
        if (screen != current) stack.add(screen)
    }

    /** Shows [screen] in place of the current one, so "back" skips what it replaced. */
    fun replace(screen: Screen) {
        if (canGoBack) stack.removeAt(stack.lastIndex)
        open(screen)
    }

    fun back() {
        if (canGoBack) stack.removeAt(stack.lastIndex)
    }

    /** Replaces everything above the welcome screen, as the rail does when it jumps between sections. */
    fun jumpTo(vararg screens: Screen) {
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
        stack.addAll(screens)
    }
}

/** Sections of the navigation rail. */
internal enum class RailSection {
    ASSESSMENTS,
    PROFILE,
    INSPECTION,
    FINDINGS,
    REPORT,
    SETTINGS,
}

/** The rail section a screen belongs to; the welcome screen has no rail. */
internal val Screen.railSection: RailSection?
    get() =
        when (this) {
            Screen.Welcome -> null

            Screen.Assessments -> RailSection.ASSESSMENTS

            Screen.Settings -> RailSection.SETTINGS

            is Screen.Profile -> RailSection.PROFILE

            is Screen.Inspection,
            is Screen.Evidence,
            -> RailSection.INSPECTION

            is Screen.Findings -> RailSection.FINDINGS

            is Screen.Report -> RailSection.REPORT
        }

/** Rail entries: the assessment sections only appear while an assessment is open. */
@Composable
internal fun railItems(
    assessment: BuildingAssessment?,
    findingCount: Int?,
): List<RailItem> =
    buildList {
        add(RailItem(RailSection.ASSESSMENTS.name, stringResource(Res.string.nav_assessments)))
        if (assessment != null) {
            // The demo case is read-only, so its profile cannot be edited.
            if (!assessment.isDemo) add(RailItem(RailSection.PROFILE.name, stringResource(Res.string.nav_profile)))
            add(RailItem(RailSection.INSPECTION.name, stringResource(Res.string.nav_inspection)))
            add(RailItem(RailSection.FINDINGS.name, stringResource(Res.string.nav_findings), findingCount?.toString()))
            add(RailItem(RailSection.REPORT.name, stringResource(Res.string.nav_report)))
        }
        add(RailItem(RailSection.SETTINGS.name, stringResource(Res.string.nav_settings)))
    }

/**
 * Opens the findings of an assessment with its inspection underneath, so "back" from the findings
 * returns to the photos and the interview, as in the three-step flow.
 */
internal fun Navigator.openFindings(assessmentId: String) {
    jumpTo(Screen.Assessments, Screen.Inspection(assessmentId), Screen.Findings(assessmentId))
}

/** Where a rail section leads for [assessmentId]. Every assessment section sits above the list. */
internal fun Navigator.jumpToSection(
    section: RailSection,
    assessmentId: String?,
) {
    when (section) {
        RailSection.ASSESSMENTS -> {
            jumpTo(Screen.Assessments)
        }

        RailSection.SETTINGS -> {
            jumpTo(Screen.Assessments, Screen.Settings)
        }

        RailSection.PROFILE -> {
            assessmentId?.let { jumpTo(Screen.Assessments, Screen.Profile(it)) }
        }

        RailSection.INSPECTION -> {
            assessmentId?.let { jumpTo(Screen.Assessments, Screen.Inspection(it)) }
        }

        RailSection.FINDINGS -> {
            assessmentId?.let(::openFindings)
        }

        RailSection.REPORT -> {
            assessmentId?.let {
                openFindings(it)
                open(Screen.Report(it))
            }
        }
    }
}
