package io.github.jerrycode777.structlens

import io.github.jerrycode777.structlens.core.agent.openrouter.OpenRouterAgent
import io.github.jerrycode777.structlens.core.agent.settings.AgentSettingsRepository
import io.github.jerrycode777.structlens.core.agent.settings.createSecretStore
import io.github.jerrycode777.structlens.core.bundle.AssessmentTransfer
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.evidence.ThumbnailLoader
import io.github.jerrycode777.structlens.core.storage.AssessmentStore
import io.github.jerrycode777.structlens.core.storage.FileAssessmentRepository
import io.github.jerrycode777.structlens.features.inspection.InspectionController
import io.github.jerrycode777.structlens.features.inspection.evidenceImageLoader
import io.github.jerrycode777.structlens.features.transfer.ExportStaging
import kotlinx.io.files.Path

/**
 * The long-lived objects behind the screens, built once from the data directory the platform
 * supplies. Everything here is shared code; the platform contributes only that one path.
 */
internal class AppServices(
    dataDirectory: String,
) {
    private val assessmentsDirectory = Path(dataDirectory)

    val photoStore = EvidencePhotoStore(assessmentsDirectory)

    /** Full-size photos, for the viewer. */
    val photoImages = evidenceImageLoader(photoStore::read)

    /** Small previews, scaled once and cached by [ThumbnailLoader], for strips and lists. */
    val thumbnailImages = evidenceImageLoader(ThumbnailLoader(photoStore)::load)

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

    /** The user's provider key, model and data policy. Kept beside the assessments, never inside them. */
    val agentSettings =
        AgentSettingsRepository(
            createSecretStore(Path(assessmentsDirectory.parent ?: assessmentsDirectory, SECRETS_FOLDER).toString()),
        )

    // Created on first use, so no HTTP client exists until the user has set a key.
    private val liveAgent by lazy { OpenRouterAgent(OpenRouterAgent.createHttpClient()) { agentSettings.current() } }

    /**
     * The inspection use cases for the current configuration. Without a key there is no agent:
     * photos are stored unreviewed and the screen says so, instead of showing canned analysis.
     */
    fun inspectionController(hasKey: Boolean): InspectionController =
        InspectionController(
            agent = if (hasKey) liveAgent else null,
            photoStore = photoStore,
            save = store::save,
        )

    private companion object {
        const val SECRETS_FOLDER = "secrets"
    }
}
