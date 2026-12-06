package io.github.jerrycode777.structlens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import io.github.jerrycode777.structlens.features.path.PathStepId
import io.github.jerrycode777.structlens.features.shell.RailItem
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.nav_assessments
import io.github.jerrycode777.structlens.resources.nav_game
import io.github.jerrycode777.structlens.resources.nav_settings
import org.jetbrains.compose.resources.stringResource

/** Every destination of the app. Destinations inside an assessment carry its id. */
internal sealed interface Screen {
    /** Id of the assessment this destination belongs to, if any. */
    val assessmentId: String? get() = null

    /** The title of the game: the front door of the app, and the root every way back ends at. */
    data object Welcome : Screen

    /** Where the screening of a real house starts: the board that says "draw your house". */
    data object Start : Screen

    data object Assessments : Screen

    data object Settings : Screen

    /** The levels of the building game. The game stands beside the assessments and belongs to none. */
    data object Game : Screen

    /** A level of the game that is a whole building, in plan and storeys. */
    data class GameBuilding(
        val levelId: String,
    ) : Screen

    /** One level of the building game, being built or tested. */
    data class GameLevel(
        val levelId: String,
    ) : Screen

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

    /** Where an assessment opens: its steps in order and the one to do now. */
    data class Overview(
        override val assessmentId: String,
    ) : Screen

    /** The floor plan sketch of the assessment, drawn on a grid. */
    data class Plan(
        override val assessmentId: String,
    ) : Screen

    /** The model of the home: the second step, between drawing it and photographing it. */
    data class Model(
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
        Screen.Start -> listOf(START)
        Screen.Assessments -> listOf(ASSESSMENTS)
        Screen.Settings -> listOf(SETTINGS)
        Screen.Game -> listOf(GAME)
        is Screen.GameLevel -> listOf(GAME_LEVEL, levelId)
        is Screen.GameBuilding -> listOf(GAME_BUILDING, levelId)
        is Screen.Profile -> listOf(PROFILE, assessmentId)
        is Screen.Inspection -> listOf(INSPECTION, assessmentId)
        is Screen.Evidence -> listOf(EVIDENCE, assessmentId, evidenceId)
        is Screen.Findings -> listOfNotNull(FINDINGS, assessmentId, findingId)
        is Screen.FindingQuestions -> listOf(FINDING_QUESTIONS, assessmentId, findingId)
        is Screen.Report -> listOf(REPORT, assessmentId)
        is Screen.Plan -> listOf(PLAN, assessmentId)
        is Screen.Model -> listOf(MODEL, assessmentId)
        is Screen.Drawings -> listOf(DRAWINGS, assessmentId)
        is Screen.Overview -> listOf(OVERVIEW, assessmentId)
    }.joinToString(SEPARATOR)

/** The screen [text] stands for, or null when it is not something [encode] produced. */
internal fun decodeScreen(text: String): Screen? {
    val parts = text.split(SEPARATOR)
    val id = parts.getOrNull(1)
    return when (parts.first()) {
        WELCOME -> Screen.Welcome

        START -> Screen.Start

        ASSESSMENTS -> Screen.Assessments

        SETTINGS -> Screen.Settings

        GAME -> Screen.Game

        GAME_LEVEL -> id?.let(Screen::GameLevel)

        GAME_BUILDING -> id?.let(Screen::GameBuilding)

        PROFILE -> id?.let(Screen::Profile)

        INSPECTION -> id?.let(Screen::Inspection)

        EVIDENCE -> parts.getOrNull(2)?.let { evidenceId -> id?.let { Screen.Evidence(it, evidenceId) } }

        FINDINGS -> id?.let { Screen.Findings(it, parts.getOrNull(2)) }

        FINDING_QUESTIONS -> parts.getOrNull(2)?.let { finding -> id?.let { Screen.FindingQuestions(it, finding) } }

        REPORT -> id?.let(Screen::Report)

        PLAN -> id?.let(Screen::Plan)

        MODEL -> id?.let(Screen::Model)

        DRAWINGS -> id?.let(Screen::Drawings)

        OVERVIEW -> id?.let(Screen::Overview)

        // A stack saved when the first step was a page of two cards: it is the board now.
        PLAN_AND_DRAWINGS -> id?.let(Screen::Plan)

        else -> null
    }
}

// Ids are UUIDs and rule ids: letters, digits, hyphens and colons, never this separator.
private const val SEPARATOR = "|"
private const val WELCOME = "welcome"
private const val START = "start"
private const val ASSESSMENTS = "assessments"
private const val SETTINGS = "settings"
private const val GAME = "game"
private const val GAME_LEVEL = "game-level"
private const val GAME_BUILDING = "game-building"
private const val PROFILE = "profile"
private const val PLAN = "plan"
private const val MODEL = "model"
private const val DRAWINGS = "drawings"
private const val OVERVIEW = "overview"
private const val PLAN_AND_DRAWINGS = "documents"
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
    // The title is always the root, even if a restored stack lost it.
    private val stack =
        mutableStateListOf<Screen>().apply {
            add(Screen.Welcome)
            addAll(initial.filterNot { it == Screen.Welcome })
        }

    val current: Screen get() = stack.last()

    val canGoBack: Boolean get() = stack.size > 1

    /** The screen under the current one, where "back" leads; null on the title. */
    val previous: Screen? get() = stack.getOrNull(stack.lastIndex - 1)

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

    /** Back to the game's map, the town: under the current screen as a level opens it, or in its place. */
    fun toTheTown() {
        if (previous == Screen.Game) back() else replace(Screen.Game)
    }

    /**
     * Replaces everything above the title, as the rail does when it jumps between sections. The
     * screens of the screening get the drawing start underneath them, which is where the screening
     * begins: "back" from the list of assessments leads there, and from there to the title. The
     * game stands directly on the title.
     */
    fun jumpTo(vararg screens: Screen) {
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
        val first = screens.firstOrNull()
        val ofTheGame = first == Screen.Game || first is Screen.GameLevel || first is Screen.GameBuilding
        if (first != null && first != Screen.Start && !ofTheGame) stack.add(Screen.Start)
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

/** Sections of the navigation rail. What belongs to one assessment is in its step bar, not here. */
internal enum class RailSection {
    ASSESSMENTS,
    GAME,
    SETTINGS,
}

/** The rail section a screen belongs to; the welcome screen has no rail. */
internal val Screen.railSection: RailSection?
    get() =
        when (this) {
            // The title and the drawing start are each one thing from edge to edge.
            Screen.Welcome, Screen.Start -> null

            Screen.Settings -> RailSection.SETTINGS

            Screen.Game, is Screen.GameLevel, is Screen.GameBuilding -> RailSection.GAME

            // The list, and every screen of an assessment opened from it.
            else -> RailSection.ASSESSMENTS
        }

/** The step of the path a screen belongs to; null for the overview and for screens outside an assessment. */
internal val Screen.pathStep: PathStepId?
    get() =
        when (this) {
            is Screen.Inspection, is Screen.Evidence -> PathStepId.PHOTOS

            is Screen.Profile -> PathStepId.DETAILS

            // The board is the first step; the sheets of drawings are opened from it.
            is Screen.Plan, is Screen.Drawings -> PathStepId.FLOOR_PLAN

            is Screen.Model -> PathStepId.MODEL

            is Screen.Findings, is Screen.FindingQuestions -> PathStepId.FINDINGS

            is Screen.Report -> PathStepId.REPORT

            else -> null
        }

/** The screen where [step] of the assessment [assessmentId] is done. */
internal fun PathStepId.screenFor(assessmentId: String): Screen =
    when (this) {
        PathStepId.PHOTOS -> Screen.Inspection(assessmentId)
        PathStepId.DETAILS -> Screen.Profile(assessmentId)
        PathStepId.FLOOR_PLAN -> Screen.Plan(assessmentId)
        PathStepId.MODEL -> Screen.Model(assessmentId)
        PathStepId.FINDINGS -> Screen.Findings(assessmentId)
        PathStepId.REPORT -> Screen.Report(assessmentId)
    }

/** Rail entries: the list and the settings. */
@Composable
internal fun railItems(): List<RailItem> =
    listOf(
        RailItem(RailSection.ASSESSMENTS.name, stringResource(Res.string.nav_assessments)),
        RailItem(RailSection.GAME.name, stringResource(Res.string.nav_game)),
        RailItem(RailSection.SETTINGS.name, stringResource(Res.string.nav_settings)),
    )

/** Opens the overview of an assessment above the list: "back" from it returns to the list. */
internal fun Navigator.openOverview(assessmentId: String) {
    jumpTo(Screen.Assessments, Screen.Overview(assessmentId))
}

/** Opens one step of an assessment above its overview: "back" from any step returns to the overview. */
internal fun Navigator.openStep(
    assessmentId: String,
    step: PathStepId,
) {
    jumpTo(Screen.Assessments, Screen.Overview(assessmentId), step.screenFor(assessmentId))
}

/** Opens the findings of an assessment, with its overview underneath. */
internal fun Navigator.openFindings(assessmentId: String) {
    openStep(assessmentId, PathStepId.FINDINGS)
}

/** Where a rail section leads. */
internal fun Navigator.jumpToSection(section: RailSection) {
    when (section) {
        RailSection.ASSESSMENTS -> jumpTo(Screen.Assessments)

        // The game starts at its title, as it does when the app opens.
        RailSection.GAME -> jumpTo()

        RailSection.SETTINGS -> jumpTo(Screen.Assessments, Screen.Settings)
    }
}
