package io.github.jerrycode777.structlens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.jerrycode777.structlens.core.agent.VisionAgent
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.Country
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import io.github.jerrycode777.structlens.core.storage.AssessmentStore
import io.github.jerrycode777.structlens.features.building.ModelViewState
import io.github.jerrycode777.structlens.features.game.TownWalker
import io.github.jerrycode777.structlens.features.game.free.FreeSiteDraft
import io.github.jerrycode777.structlens.features.inspection.CaptureMode
import io.github.jerrycode777.structlens.features.inspection.InspectionMemories
import io.github.jerrycode777.structlens.features.path.PathStepId
import io.github.jerrycode777.structlens.features.path.VisitedStepsStorage
import io.github.jerrycode777.structlens.features.profile.ProfileSection
import io.github.jerrycode777.structlens.features.settings.AppSettings
import io.github.jerrycode777.structlens.features.settings.systemLanguageTag
import io.github.jerrycode777.structlens.features.transfer.AssessmentFileTransfer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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

    /** The photo-first start waiting for its inspection screen: which assessment, and camera or library. */
    var pendingCapture: Pair<String, CaptureMode>? by mutableStateOf(null)
        private set

    /**
     * Starts with a photo: an assessment is created without asking anything and its inspection
     * opens straight into the camera or the library. An untouched assessment left by an earlier,
     * cancelled start is used again, so cancelling never piles up empty ones.
     */
    fun startWithPhoto(mode: CaptureMode) {
        scope.launch {
            val untouched =
                store.assessments.value.firstOrNull {
                    !it.isDemo &&
                        it == store.newAssessment().copy(id = it.id)
                }
            val assessment = untouched ?: store.newAssessment()
            if (untouched == null && !storage.guarded { store.save(assessment) }) return@launch
            pendingCapture = assessment.id to mode
            navigator.openStep(assessment.id, PathStepId.PHOTOS)
        }
    }

    /**
     * The drawing on the board that starts the app, and the assessment its first stroke created;
     * both empty until something is drawn, and again once the owner moves on from the board.
     */
    var startDrawing by mutableStateOf<PlanDrawing?>(null)
        private set
    var startDrawingId by mutableStateOf<String?>(null)
        private set
    private val startDrawingWrites = Mutex()

    /**
     * Takes what was just drawn on the starting board. The first stroke creates the assessment, so
     * nothing drawn is ever only on screen; every later one is written onto it, as that one field.
     */
    fun drawOnStart(drawn: PlanDrawing?) {
        startDrawing = drawn
        if (drawn == null && startDrawingId == null) return
        val id = startDrawingId ?: store.newAssessment().id.also { startDrawingId = it }
        scope.launch {
            // One write at a time and in order, so the first stroke is stored before the second lands on it.
            startDrawingWrites.withLock {
                storage.guarded {
                    if (store.find(id) == null) {
                        store.save(store.newAssessment().copy(id = id, planDrawing = drawn))
                    } else {
                        store.update(id) { it.copy(planDrawing = drawn) }
                    }
                }
            }
        }
    }

    /**
     * Moves on from the starting board to [step] of what was drawn: the board of the assessment,
     * where the drawing is read at once, or the model. The starting board is then empty again.
     */
    fun continueFromStartDrawing(step: PathStepId) {
        val id = startDrawingId ?: return
        startDrawing = null
        startDrawingId = null
        // Asking for the drawing to be read is the owner's go-ahead for that one reading.
        readOnArrival = id.takeIf { step == PathStepId.FLOOR_PLAN }
        navigator.openStep(id, step)
    }

    private var readOnArrival: String? = null

    /** Opens the board of [assessmentId] with its drawing being read at once: the owner asked for exactly that. */
    fun readDrawingOf(assessmentId: String) {
        readOnArrival = assessmentId
        navigator.openStep(assessmentId, PathStepId.FLOOR_PLAN)
    }

    private val modelViews = mutableMapOf<String, ModelViewState>()

    /**
     * How the model of [assessmentId] is being looked at, kept for this run of the app: the camera
     * and the views survive the whole-screen switch and a visit to another step, and the model is
     * built up in front of the owner only the first time.
     */
    fun modelViewOf(assessmentId: String): ModelViewState = modelViews.getOrPut(assessmentId) { ModelViewState() }

    /** Starts the view of the model of [assessmentId] afresh, for a model that has just changed shape. */
    fun forgetModelView(assessmentId: String) {
        modelViews.remove(assessmentId)
    }

    /** True while the model step shows its model over the whole screen, without the path around it. */
    var modelFullScreen by mutableStateOf(false)

    /**
     * True once, for the board of [assessmentId] opened by "have the AI read my drawing": the
     * reading starts by itself there. Any later visit to that board gets false, so coming back to
     * a drawing never sends it again unasked.
     */
    fun takeReadOnArrival(assessmentId: String): Boolean =
        (readOnArrival == assessmentId).also { if (it) readOnArrival = null }

    /** Hands the waiting capture to the inspection of [assessmentId], once. */
    fun takePendingCapture(assessmentId: String): CaptureMode? =
        pendingCapture?.takeIf { it.first == assessmentId }?.second?.also { pendingCapture = null }

    /**
     * The country of the device's region, read when the app starts: later the app language replaces
     * the process locale and the region is gone. Only ever offered as a suggestion.
     */
    val deviceCountry: Country? = countryOfLanguageTag(systemLanguageTag())

    /** True when the list is opened to look at the examples: it then brings their row into view, once. */
    var showExamplesOnList by mutableStateOf(false)

    /** True once the progress of the building game has been read from its file in this run of the app. */
    var gameProgressLoaded by mutableStateOf(false)

    /**
     * True once the owner has held the map's title to reach the whole buildings without passing the
     * levels before them. For testing only: never saved, gone when the app closes, and nothing shows it.
     */
    var gameSkipAhead by mutableStateOf(false)

    /** Where the engineer was left on the game's map, so they walk on from there after a level is passed. Never saved. */
    var gameTownWalker by mutableStateOf<TownWalker?>(null)

    /** The level the game's map opens once the engineer has walked to it, or null. Never saved. */
    var gameTownOpens by mutableStateOf<String?>(null)

    /**
     * True once a new player answered the senior's question in the town, whether to learn the basics on
     * the training site: it is asked once a run of the app. Never saved.
     */
    var gameTrainingAsked by mutableStateOf(false)

    /** What the player set up and built on the free site, so leaving it for the town loses nothing. Never saved. */
    val freeSite = FreeSiteDraft()

    private val visitedStorage = VisitedStepsStorage.besideAssessments(services.dataDirectory)
    private val visited = mutableStateMapOf<String, Set<PathStepId>>()

    /**
     * The steps of [assessmentId] that were opened in this run of the app. Nothing stored says that
     * findings or a report were read, so this is what marks them as done on the path.
     */
    fun visitedSteps(assessmentId: String): Set<PathStepId> = visited[assessmentId].orEmpty()

    fun markVisited(
        assessmentId: String,
        step: PathStepId,
    ) {
        if (step in visitedSteps(assessmentId)) return
        visited[assessmentId] = visitedSteps(assessmentId) + step
        saveVisited()
    }

    /** Reads what was opened in earlier runs, keeping only assessments that still exist. */
    suspend fun loadVisited() {
        storage.guarded {
            val known = store.assessments.value.mapTo(mutableSetOf()) { it.id }
            visited.putAll(visitedStorage.load().filterKeys { it in known })
        }
    }

    private fun saveVisited() {
        val snapshot = visited.toMap()
        scope.launch { storage.guarded { visitedStorage.save(snapshot) } }
    }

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
    demoAccessByDefault: Boolean = true,
): AppState {
    val services =
        remember(dataDirectory, agentOverride, settings, demoAccessByDefault) {
            AppServices(
                dataDirectory,
                agentOverride,
                // Read at each AI call, so the model writes in the language the app is shown in at that moment.
                ownerLanguage = { settings.language.value.englishName },
                demoAccessByDefault = demoAccessByDefault,
            )
        }
    val scope = rememberCoroutineScope()
    val navigator = rememberSaveable(saver = Navigator.Saver) { Navigator() }
    val profileForm = rememberSaveable(saver = ProfileFormState.Saver) { ProfileFormState() }
    val inspectionMemories = rememberSaveable(saver = InspectionMemories.Saver) { InspectionMemories() }
    val fileTransfer = remember { AssessmentFileTransfer() }
    val storage = remember { StorageGuard() }
    val state =
        remember(services, settings) {
            AppState(
                services,
                settings,
                scope,
                navigator,
                profileForm,
                inspectionMemories,
                fileTransfer,
                storage,
            )
        }
    LaunchedEffect(state) {
        storage.guarded { services.store.load() }
        state.storeLoaded = true
        state.loadVisited()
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
    start: BuildingAssessment? = draft,
    openSections: Set<ProfileSection> = emptySet(),
) {
    /** What the form shows and the owner edits. */
    var draft by mutableStateOf(draft)

    /** The stored assessment as it was when the form opened; null while the form creates a new one. */
    var opened by mutableStateOf(opened)
        private set

    /** What the form showed when it opened or was last reloaded; edits are measured against it. */
    private var start by mutableStateOf(start)

    /** The optional sections the owner has opened. */
    var openSections by mutableStateOf(openSections)
        private set

    /** True when the owner changed something that leaving the form would lose. */
    val hasUnsavedChanges: Boolean get() = draft != start

    /** Where the owner wanted to go while there were unsaved changes; waits for their decision. */
    var pendingLeave: (() -> Unit)? by mutableStateOf(null)
        private set

    fun open(
        assessment: BuildingAssessment,
        isNew: Boolean,
    ) {
        draft = assessment
        opened = assessment.takeUnless { isNew }
        start = assessment
        openSections = emptySet()
        pendingLeave = null
    }

    /** Starts the form again from [stored], after something else changed the assessment. */
    fun reload(stored: BuildingAssessment) {
        draft = stored
        opened = stored
        start = stored
    }

    fun toggle(section: ProfileSection) {
        openSections = if (section in openSections) openSections - section else openSections + section
    }

    /** Leaves the form through [action], after asking first when that would lose unsaved changes. */
    fun leave(action: () -> Unit) {
        if (hasUnsavedChanges) pendingLeave = action else action()
    }

    /** The owner chose to keep editing. */
    fun stay() {
        pendingLeave = null
    }

    /** The owner chose to lose the changes: the form goes back to how it opened, then leaves. */
    fun discardAndLeave() {
        val action = pendingLeave
        pendingLeave = null
        draft = start
        action?.invoke()
    }

    companion object {
        /** The copies are saved as the same JSON the repository writes; an empty string stands for none. */
        val Saver: Saver<ProfileFormState, Any> =
            listSaver(
                save = { state ->
                    listOf(state.draft, state.opened, state.start).map { it?.let(AssessmentCodec::encode).orEmpty() } +
                        state.openSections.joinToString(",") { it.name }
                },
                restore = { (draft, opened, start, sections) ->
                    ProfileFormState(
                        draft = AssessmentCodec.decodeOrNull(draft),
                        opened = AssessmentCodec.decodeOrNull(opened),
                        start = AssessmentCodec.decodeOrNull(start),
                        openSections =
                            ProfileSection.entries.filterTo(
                                mutableSetOf(),
                            ) { it.name in sections.split(",") },
                    )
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
