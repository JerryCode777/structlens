package io.github.jerrycode777.structlens

import io.github.jerrycode777.structlens.core.agent.VisionAgent
import io.github.jerrycode777.structlens.core.agent.openrouter.OpenRouterAgent
import io.github.jerrycode777.structlens.core.agent.openrouter.OpenRouterSettings
import io.github.jerrycode777.structlens.core.agent.settings.AgentConfiguration
import io.github.jerrycode777.structlens.core.agent.settings.AgentSettingsRepository
import io.github.jerrycode777.structlens.core.agent.settings.createSecretStore
import io.github.jerrycode777.structlens.core.bundle.AssessmentTransfer
import io.github.jerrycode777.structlens.core.coach.GameCoach
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.evidence.ThumbnailLoader
import io.github.jerrycode777.structlens.core.game.GameProgressStore
import io.github.jerrycode777.structlens.core.storage.AssessmentStore
import io.github.jerrycode777.structlens.core.storage.FileAssessmentRepository
import io.github.jerrycode777.structlens.features.drawings.DrawingsController
import io.github.jerrycode777.structlens.features.inspection.EvidenceImageLoader
import io.github.jerrycode777.structlens.features.inspection.FramedPhotoLoader
import io.github.jerrycode777.structlens.features.inspection.InspectionController
import io.github.jerrycode777.structlens.features.inspection.evidenceImageLoader
import io.github.jerrycode777.structlens.features.plan.freehand.PlanInterpreter
import io.github.jerrycode777.structlens.features.transfer.ExportStaging
import kotlinx.io.files.Path

/**
 * The long-lived objects behind the screens, built once from the data directory the platform
 * supplies. Everything here is shared code; the platform contributes only that one path.
 *
 * @param agentOverride stands in for the configured provider. Tests pass a scripted agent here to
 *   drive screens that need a turn in progress; the app itself never sets it.
 * @param ownerLanguage the language the app is shown in right now, by its English name. The AI model
 *   is told it in every turn, so that what it writes for the owner comes in that language.
 * @param demoAccessByDefault whether the contest demo access is on while the user has not chosen. The
 *   app leaves it on; tests turn it off, so that nothing they do can reach the author's server.
 */
internal class AppServices(
    val dataDirectory: String,
    private val agentOverride: VisionAgent? = null,
    private val ownerLanguage: () -> String? = { null },
    demoAccessByDefault: Boolean = true,
) {
    private val assessmentsDirectory = Path(dataDirectory)

    val photoStore = EvidencePhotoStore(assessmentsDirectory)

    private val thumbnails = ThumbnailLoader(photoStore)
    private val photoLoaders = mutableMapOf<String, EvidenceImageLoader>()
    private val thumbnailLoaders = mutableMapOf<String, EvidenceImageLoader>()

    /**
     * Full-size photos of one assessment, for the viewer. The loader is bound to [assessmentId], so
     * evidence that points into another assessment's folder (a hand-edited file) shows nothing.
     */
    fun photoImages(assessmentId: String): EvidenceImageLoader =
        photoLoaders.getOrPut(assessmentId) { evidenceImageLoader { photoStore.read(it, assessmentId) } }

    /** Small previews of one assessment's photos, for strips and lists; bound to [assessmentId] in the same way. */
    fun thumbnailImages(assessmentId: String): EvidenceImageLoader =
        thumbnailLoaders.getOrPut(assessmentId) { evidenceImageLoader { thumbnails.load(it, assessmentId) } }

    // Larger than a thumbnail: these are looked at closely, with marks placed on them.
    private val framedPhotos = ThumbnailLoader(photoStore, maxSide = MARKED_PHOTO_MAX_SIDE)

    /** Photos of one assessment sized for the screen, with the orientation their marks need; bound like the others. */
    fun framedPhotos(assessmentId: String): FramedPhotoLoader =
        FramedPhotoLoader { framedPhotos.loadFramed(it, assessmentId) }

    val store =
        AssessmentStore(
            repository = FileAssessmentRepository(assessmentsDirectory),
            attachments = photoStore::deleteAll,
        )

    /** Turns an assessment and its photos into one portable file, and back. */
    val transfer = AssessmentTransfer(photoStore)

    /** Holds a file being exported while the save dialog is open. Beside the assessments, never inside them. */
    val exportStaging =
        ExportStaging(Path(assessmentsDirectory.parent ?: assessmentsDirectory, ExportStaging.FILE_NAME))

    /** How far the player has come in the building game. In a file of its own, beside the assessments and apart from them. */
    val gameProgress =
        GameProgressStore(Path(assessmentsDirectory.parent ?: assessmentsDirectory, GameProgressStore.FILE_NAME))

    /**
     * The user's provider key, model, data policy and demo access. Kept beside the assessments, never
     * inside them. The demo access is on until the user turns it off, unless [demoAccessByDefault] is false.
     */
    val agentSettings =
        AgentSettingsRepository(
            createSecretStore(Path(assessmentsDirectory.parent ?: assessmentsDirectory, SECRETS_FOLDER).toString()),
            demoAccessByDefault,
        )

    // Created on first use, so no HTTP client exists until something is sent to an AI model.
    private val liveAgent by lazy {
        OpenRouterAgent(OpenRouterAgent.createHttpClient(), ownerLanguage) { agentSettings.current() }
    }

    /**
     * The inspection use cases for the current configuration. Without a key there is no agent:
     * photos are stored unreviewed and the screen says so, instead of showing canned analysis.
     */
    fun inspectionController(aiAvailable: Boolean): InspectionController =
        InspectionController(
            agent = agentOverride ?: if (aiAvailable) liveAgent else null,
            photoStore = photoStore,
            update = store::update,
        )

    /** The freehand plan use cases for the current configuration. Without a key the drawing is kept and not read. */
    fun planInterpreter(aiAvailable: Boolean): PlanInterpreter =
        PlanInterpreter(
            agent = agentOverride ?: if (aiAvailable) liveAgent else null,
            update = store::update,
            // For the details of a reading that failed: which model was asked, and how. Never the key.
            modelName = {
                val configuration = agentSettings.configuration.value
                when {
                    agentOverride != null -> null
                    configuration.usesDemoAccess -> "${OpenRouterSettings.DEFAULT_MODEL} (contest demo access)"
                    else -> configuration.model
                }
            },
        )

    /** Whether an AI model can be asked: a key is saved, the contest demo access is on, or a test put its own agent in. */
    fun hasAssistant(aiAvailable: Boolean): Boolean = agentOverride != null || aiAvailable

    /** Whether what is read goes through the contest demo access, and so through the author's server. */
    fun readsThroughDemoAccess(configuration: AgentConfiguration): Boolean =
        agentOverride == null && configuration.usesDemoAccess

    /**
     * The coach of the building game for the current configuration, or null without a key: the game
     * then reads a test by itself, with no AI. It shares nothing with an assessment.
     */
    fun gameCoach(aiAvailable: Boolean): GameCoach? =
        (agentOverride ?: if (aiAvailable) liveAgent else null)?.let(::GameCoach)

    /** The drawings use cases for the current configuration. Without a key, sheets are kept without an AI reading. */
    fun drawingsController(aiAvailable: Boolean): DrawingsController =
        DrawingsController(
            agent = agentOverride ?: if (aiAvailable) liveAgent else null,
            photoStore = photoStore,
            update = store::update,
        )

    private companion object {
        const val SECRETS_FOLDER = "secrets"
        const val MARKED_PHOTO_MAX_SIDE = 1568
    }
}
