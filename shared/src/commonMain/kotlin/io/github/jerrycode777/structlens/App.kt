package io.github.jerrycode777.structlens

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.storage.AssessmentStore
import io.github.jerrycode777.structlens.core.storage.FileAssessmentRepository
import io.github.jerrycode777.structlens.designsystem.StructLensColors
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.WideLayoutMinWidth
import io.github.jerrycode777.structlens.features.assessments.AssessmentsScreen
import io.github.jerrycode777.structlens.features.findings.FindingsScreen
import io.github.jerrycode777.structlens.features.profile.ProfileScreen
import io.github.jerrycode777.structlens.features.report.ReportScreen
import io.github.jerrycode777.structlens.features.settings.AppSettings
import io.github.jerrycode777.structlens.features.settings.LocalizedContent
import io.github.jerrycode777.structlens.features.settings.SettingsScreen
import io.github.jerrycode777.structlens.features.settings.rememberAppSettings
import io.github.jerrycode777.structlens.features.shell.NavigationRail
import io.github.jerrycode777.structlens.features.shell.RailItem
import io.github.jerrycode777.structlens.features.shell.SystemBackHandler
import io.github.jerrycode777.structlens.features.shell.SystemBarAppearance
import io.github.jerrycode777.structlens.features.welcome.WelcomeScreen
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.nav_assessments
import io.github.jerrycode777.structlens.resources.nav_findings
import io.github.jerrycode777.structlens.resources.nav_profile
import io.github.jerrycode777.structlens.resources.nav_report
import io.github.jerrycode777.structlens.resources.nav_settings
import kotlinx.coroutines.launch
import kotlinx.io.files.Path
import org.jetbrains.compose.resources.stringResource

/** Every destination of the app. Destinations inside an assessment carry its id. */
private sealed interface Screen {
    /** Id of the assessment this destination belongs to, if any. */
    val assessmentId: String? get() = null

    data object Welcome : Screen

    data object Assessments : Screen

    data object Settings : Screen

    data class Profile(
        override val assessmentId: String,
    ) : Screen

    data class Findings(
        override val assessmentId: String,
    ) : Screen

    data class Report(
        override val assessmentId: String,
    ) : Screen
}

/**
 * Back stack of [Screen]s. The on-screen back button, the Android system back gesture and the
 * navigation rail all go through it, so they can never disagree about where "back" leads.
 */
private class Navigator {
    private val stack = mutableStateListOf<Screen>(Screen.Welcome)

    val current: Screen get() = stack.last()

    val canGoBack: Boolean get() = stack.size > 1

    fun open(screen: Screen) {
        if (screen != current) stack.add(screen)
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

/**
 * Single entry point shared by every platform. The platform says where files may be stored and, if
 * it has system bars, applies the icon color the current screen needs.
 *
 * [settings] holds the chosen language; pass a shared instance when another component (for example
 * the AI agent) must answer in the same language.
 */
@Composable
fun App(
    dataDirectory: String,
    settings: AppSettings = rememberAppSettings(dataDirectory),
    onSystemBarAppearanceChange: (SystemBarAppearance) -> Unit = {},
) {
    val store =
        remember(dataDirectory) {
            val directory = Path(dataDirectory)
            AssessmentStore(
                repository = FileAssessmentRepository(directory),
                attachments = EvidencePhotoStore(directory)::deleteAll,
            )
        }
    val assessments by store.assessments.collectAsState()
    val language by settings.language.collectAsState()
    val scope = rememberCoroutineScope()
    val navigator = remember { Navigator() }
    // Lives above LocalizedContent so a half-filled form survives a language switch.
    var profileDraft by remember { mutableStateOf<BuildingAssessment?>(null) }

    LaunchedEffect(store) { store.load() }

    fun openProfile(assessment: BuildingAssessment) {
        profileDraft = assessment
        navigator.open(Screen.Profile(assessment.id))
    }

    StructLensTheme {
        LocalizedContent(language) {
            SystemBackHandler(enabled = navigator.canGoBack, onBack = navigator::back)

            BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                val wide = maxWidth >= WideLayoutMinWidth
                val current = navigator.current

                // The welcome screen is ink in every theme; elsewhere the bars sit on the theme background.
                val appearance =
                    if (current == Screen.Welcome || isSystemInDarkTheme()) {
                        SystemBarAppearance.LIGHT_ICONS
                    } else {
                        SystemBarAppearance.DARK_ICONS
                    }
                val currentOnAppearanceChange by rememberUpdatedState(onSystemBarAppearanceChange)
                LaunchedEffect(appearance) { currentOnAppearanceChange(appearance) }
                val assessment = current.assessmentId?.let { id -> assessments.firstOrNull { it.id == id } }

                @Composable
                fun Destination() {
                    when (current) {
                        Screen.Welcome -> {
                            // Drawn full-bleed below, outside the rail layout.
                        }

                        Screen.Assessments -> {
                            AssessmentsScreen(
                                assessments = assessments,
                                resultOf = store::evaluate,
                                wide = wide,
                                onOpen = { navigator.open(Screen.Findings(it.id)) },
                                onNew = { openProfile(store.newAssessment()) },
                                onOpenSettings = { navigator.open(Screen.Settings) },
                            )
                        }

                        Screen.Settings -> {
                            SettingsScreen(
                                language = language,
                                savedAssessments = assessments.count { !it.isDemo },
                                wide = wide,
                                onLanguageChange = settings::selectLanguage,
                                onDeleteAll = {
                                    scope.launch { assessments.filterNot { it.isDemo }.forEach { store.delete(it.id) } }
                                },
                                onBack = navigator::back,
                            )
                        }

                        is Screen.Profile -> {
                            val draft = profileDraft?.takeIf { it.id == current.assessmentId }
                            if (draft == null) {
                                LaunchedEffect(current) { navigator.back() }
                            } else {
                                ProfileScreen(
                                    draft = draft,
                                    wide = wide,
                                    onDraftChange = { profileDraft = it },
                                    onBack = navigator::back,
                                    onSave = { saved ->
                                        scope.launch {
                                            store.save(saved)
                                            navigator.jumpTo(Screen.Assessments, Screen.Findings(saved.id))
                                        }
                                    },
                                )
                            }
                        }

                        is Screen.Findings -> {
                            if (assessment == null) {
                                LaunchedEffect(current) { navigator.back() }
                            } else {
                                FindingsScreen(
                                    assessment = assessment,
                                    result = remember(assessment) { store.evaluate(assessment) },
                                    showBack = !wide,
                                    onBack = navigator::back,
                                    onOpenReport = { navigator.open(Screen.Report(assessment.id)) },
                                )
                            }
                        }

                        is Screen.Report -> {
                            if (assessment == null) {
                                LaunchedEffect(current) { navigator.back() }
                            } else {
                                ReportScreen(
                                    assessment = assessment,
                                    result = remember(assessment) { store.evaluate(assessment) },
                                    wide = wide,
                                    onBack = navigator::back,
                                )
                            }
                        }
                    }
                }

                when {
                    current == Screen.Welcome -> {
                        val demo = DemoAssessments.unverifiedExpansion
                        WelcomeScreen(
                            demo = demo,
                            demoFindings = remember(demo) { store.evaluate(demo).findings },
                            language = language,
                            wide = wide,
                            onLanguageChange = settings::selectLanguage,
                            onStart = { navigator.open(Screen.Assessments) },
                            onOpenDemo = { navigator.jumpTo(Screen.Assessments, Screen.Findings(demo.id)) },
                        )
                    }

                    wide -> {
                        val insets = WindowInsets.safeDrawing
                        Row(Modifier.fillMaxSize()) {
                            val findingCount = assessment?.let { remember(it) { store.evaluate(it).findings.size } }
                            val items = railItems(assessment, findingCount)
                            NavigationRail(
                                items = items,
                                selectedKey = current.railKey,
                                language = language,
                                onSelect = { item ->
                                    when (item.key) {
                                        RAIL_ASSESSMENTS -> {
                                            navigator.jumpTo(Screen.Assessments)
                                        }

                                        RAIL_SETTINGS -> {
                                            navigator.jumpTo(Screen.Assessments, Screen.Settings)
                                        }

                                        RAIL_PROFILE -> {
                                            assessment?.let(::openProfile)
                                        }

                                        RAIL_FINDINGS -> {
                                            assessment?.let {
                                                navigator.jumpTo(
                                                    Screen.Assessments,
                                                    Screen.Findings(it.id),
                                                )
                                            }
                                        }

                                        RAIL_REPORT -> {
                                            assessment?.let {
                                                navigator.jumpTo(
                                                    Screen.Assessments,
                                                    Screen.Findings(it.id),
                                                    Screen.Report(it.id),
                                                )
                                            }
                                        }
                                    }
                                },
                                onLanguageChange = settings::selectLanguage,
                                // Ink runs to the side and bottom edges. The strip under the status bar stays
                                // light, so the dark status icons remain readable above the rail too.
                                modifier =
                                    Modifier
                                        .windowInsetsPadding(insets.only(WindowInsetsSides.Top))
                                        .background(StructLensColors.Ink)
                                        .windowInsetsPadding(
                                            insets.only(WindowInsetsSides.Start + WindowInsetsSides.Bottom),
                                        ),
                            )
                            Box(
                                Modifier
                                    .weight(1f)
                                    .windowInsetsPadding(
                                        insets.only(WindowInsetsSides.End + WindowInsetsSides.Vertical),
                                    ),
                            ) { Destination() }
                        }
                    }

                    else -> {
                        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) { Destination() }
                    }
                }
            }
        }
    }
}

private const val RAIL_ASSESSMENTS = "assessments"
private const val RAIL_PROFILE = "profile"
private const val RAIL_FINDINGS = "findings"
private const val RAIL_REPORT = "report"
private const val RAIL_SETTINGS = "settings"

private val Screen.railKey: String?
    get() =
        when (this) {
            Screen.Welcome -> null
            Screen.Assessments -> RAIL_ASSESSMENTS
            Screen.Settings -> RAIL_SETTINGS
            is Screen.Profile -> RAIL_PROFILE
            is Screen.Findings -> RAIL_FINDINGS
            is Screen.Report -> RAIL_REPORT
        }

/** Rail entries: the assessment sections only appear while a saved assessment is open. */
@Composable
private fun railItems(
    assessment: BuildingAssessment?,
    findingCount: Int?,
): List<RailItem> =
    buildList {
        add(RailItem(RAIL_ASSESSMENTS, stringResource(Res.string.nav_assessments)))
        if (assessment != null) {
            // The demo case is read-only, so its profile cannot be edited.
            if (!assessment.isDemo) add(RailItem(RAIL_PROFILE, stringResource(Res.string.nav_profile)))
            add(RailItem(RAIL_FINDINGS, stringResource(Res.string.nav_findings), badge = findingCount?.toString()))
            add(RailItem(RAIL_REPORT, stringResource(Res.string.nav_report)))
        }
        add(RailItem(RAIL_SETTINGS, stringResource(Res.string.nav_settings)))
    }
