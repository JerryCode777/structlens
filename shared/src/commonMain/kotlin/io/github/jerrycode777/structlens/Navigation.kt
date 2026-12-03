package io.github.jerrycode777.structlens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.features.shell.RailItem
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.nav_assessments
import io.github.jerrycode777.structlens.resources.nav_findings
import io.github.jerrycode777.structlens.resources.nav_floor_plan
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

    /** The owner's questions about one finding and the assistant's explanations. */
    data class FindingQuestions(
        override val assessmentId: String,
        val findingId: String,
    ) : Screen

    data class Report(
        override val assessmentId: String,
    ) : Screen

    /** The floor plan sketch of the assessment, drawn on a grid. */
    data class Plan(
        override val assessmentId: String,
    ) : Screen

    /** The sheets of the building's drawings attached to the assessment. */
    data class Drawings(
        override val assessmentId: String,
    ) : Screen
}

/** One line of text per screen, so the back stack can be kept in saved instance state. */
internal fun Screen.encode(): String =
    when (this) {
        Screen.Welcome -> listOf(WELCOME)
        Screen.Assessments -> listOf(ASSESSMENTS)
        Screen.Settings -> listOf(SETTINGS)
        is Screen.Profile -> listOf(PROFILE, assessmentId)
        is Screen.Inspection -> listOf(INSPECTION, assessmentId)
        is Screen.Evidence -> listOf(EVIDENCE, assessmentId, evidenceId)
        is Screen.Findings -> listOfNotNull(FINDINGS, assessmentId, findingId)
        is Screen.FindingQuestions -> listOf(FINDING_QUESTIONS, assessmentId, findingId)
        is Screen.Report -> listOf(REPORT, assessmentId)
        is Screen.Plan -> listOf(PLAN, assessmentId)
        is Screen.Drawings -> listOf(DRAWINGS, assessmentId)
    }.joinToString(SEPARATOR)

/** The screen [text] stands for, or null when it is not something [encode] produced. */
internal fun decodeScreen(text: String): Screen? {
    val parts = text.split(SEPARATOR)
    val id = parts.getOrNull(1)
    return when (parts.first()) {
        WELCOME -> Screen.Welcome
        ASSESSMENTS -> Screen.Assessments
        SETTINGS -> Screen.Settings
        PROFILE -> id?.let(Screen::Profile)
        INSPECTION -> id?.let(Screen::Inspection)
        EVIDENCE -> parts.getOrNull(2)?.let { evidenceId -> id?.let { Screen.Evidence(it, evidenceId) } }
        FINDINGS -> id?.let { Screen.Findings(it, parts.getOrNull(2)) }
        FINDING_QUESTIONS -> parts.getOrNull(2)?.let { finding -> id?.let { Screen.FindingQuestions(it, finding) } }
        REPORT -> id?.let(Screen::Report)
        PLAN -> id?.let(Screen::Plan)
        DRAWINGS -> id?.let(Screen::Drawings)
        else -> null
    }
}

// Ids are UUIDs and rule ids: letters, digits, hyphens and colons, never this separator.
private const val SEPARATOR = "|"
private const val WELCOME = "welcome"
private const val ASSESSMENTS = "assessments"
private const val SETTINGS = "settings"
private const val PROFILE = "profile"
private const val PLAN = "plan"
private const val DRAWINGS = "drawings"
private const val INSPECTION = "inspection"
private const val EVIDENCE = "evidence"
private const val FINDINGS = "findings"
private const val FINDING_QUESTIONS = "ask"
private const val REPORT = "report"

/**
 * Back stack of [Screen]s. The on-screen back button, the Android system back gesture and the
 * navigation rail all go through it, so they can never disagree about where "back" leads.
 *
 * It can be saved and restored, so the app comes back on the same screen after Android recreates
 * the activity: on rotation, or while the camera is open to take an evidence photo.
 */
internal class Navigator(
    initial: List<Screen> = listOf(Screen.Welcome),
) {
    // The welcome screen is always the root, even if a restored stack lost it.
    private val stack =
        mutableStateListOf<Screen>().apply {
            add(Screen.Welcome)
            addAll(initial.filterNot { it == Screen.Welcome })
        }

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

    /** The stack from the root to the current screen, as text. */
    fun snapshot(): List<String> = stack.map { it.encode() }

    companion object {
        /** Rebuilds a navigator from [snapshot]; entries that cannot be read are skipped. */
        fun restore(snapshot: List<String>): Navigator = Navigator(snapshot.mapNotNull(::decodeScreen))

        val Saver: Saver<Navigator, Any> = listSaver(save = { it.snapshot() }, restore = ::restore)
    }
}

/** Sections of the navigation rail. */
internal enum class RailSection {
    ASSESSMENTS,
    PROFILE,
    FLOOR_PLAN,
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

            // The drawings are opened from the profile and belong to what the owner declares.
            is Screen.Profile,
            is Screen.Drawings,
            -> RailSection.PROFILE

            is Screen.Plan -> RailSection.FLOOR_PLAN

            is Screen.Inspection,
            is Screen.Evidence,
            -> RailSection.INSPECTION

            is Screen.Findings,
            is Screen.FindingQuestions,
            -> RailSection.FINDINGS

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
            if (!assessment.isDemo) {
                add(RailItem(RailSection.PROFILE.name, stringResource(Res.string.nav_profile)))
                // The floor plan sketch drawn by the owner, with or without photos.
                add(RailItem(RailSection.FLOOR_PLAN.name, stringResource(Res.string.nav_floor_plan)))
            }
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

        RailSection.FLOOR_PLAN -> {
            assessmentId?.let { jumpTo(Screen.Assessments, Screen.Plan(it)) }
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
