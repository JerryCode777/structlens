package io.github.jerrycode777.structlens.features.transfer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.jerrycode777.structlens.core.bundle.AssessmentBundleCodec
import io.github.jerrycode777.structlens.core.bundle.AssessmentTransfer
import io.github.jerrycode777.structlens.core.bundle.BundleExportResult
import io.github.jerrycode777.structlens.core.bundle.BundleFailure
import io.github.jerrycode777.structlens.core.bundle.BundleImportResult
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.dialogs.compose.rememberFileSaverLauncher
import io.github.vinceglb.filekit.readString
import io.github.vinceglb.filekit.size
import io.github.vinceglb.filekit.writeString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.FileSystem
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString

/** What the owner is told after an import or an export. The screens turn it into text. */
sealed interface TransferNotice {
    /** The bundle file was written. [photosMissing] photos had no file on this device. */
    data class Exported(
        val photosMissing: Int,
        /** True when the photos were reduced in resolution so that the file stays within its size limit. */
        val photosScaledDown: Boolean = false,
    ) : TransferNotice

    /** The assessment was added to this device. [photosNotRestored] photos could not be restored. */
    data class Imported(
        val title: String,
        val photosNotRestored: Int,
        /** Id the assessment got on this device, so the notice can lead to it. */
        val assessmentId: String? = null,
    ) : TransferNotice

    /** The report page was written. */
    data object ReportSaved : TransferNotice

    data class Failed(
        val failure: BundleFailure,
    ) : TransferNotice
}

/**
 * Import and export of assessment bundle files through the platform's file dialogs. The bundle
 * itself (text, photos, checks) is the core's [AssessmentTransfer]; this class only asks where the
 * file goes or comes from and reports the outcome.
 */
@Stable
class AssessmentFileTransfer {
    /** True while a file is being built, written or read. */
    var isBusy by mutableStateOf(false)
        internal set

    /** Outcome of the last export, shown on the report. */
    var exportNotice by mutableStateOf<TransferNotice?>(null)
        internal set

    /** Outcome of the last import, shown on the assessment list. */
    var importNotice by mutableStateOf<TransferNotice?>(null)
        internal set

    internal var export: (BuildingAssessment) -> Unit = {}
    internal var import: () -> Unit = {}
    internal var saveReport: (String) -> Unit = {}

    /** Opens the save dialog for the report page [html]. */
    fun exportReport(html: String) = saveReport(html)

    /** Builds the bundle of [assessment] and opens the save dialog for it. */
    fun exportAssessment(assessment: BuildingAssessment) = export(assessment)

    /** Opens the file dialog and imports the chosen bundle as a new assessment. */
    fun importAssessment() = import()
}

/**
 * A file being exported, kept on disk between building it and the owner choosing where it goes.
 * The save dialog can outlive the screen that opened it (Android may recreate the activity), and an
 * export can be tens of megabytes, far too large for saved instance state.
 */
class ExportStaging(
    private val file: Path,
    private val fileSystem: FileSystem = SystemFileSystem,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    suspend fun write(text: String) =
        withContext(dispatcher) {
            file.parent?.let(fileSystem::createDirectories)
            fileSystem.sink(file).buffered().use { it.writeString(text) }
        }

    /** The staged text, or null when nothing is staged. */
    suspend fun read(): String? =
        withContext(dispatcher) {
            if (fileSystem.exists(file)) fileSystem.source(file).buffered().use { it.readString() } else null
        }

    suspend fun clear() = withContext(dispatcher) { fileSystem.delete(file, mustExist = false) }

    companion object {
        const val FILE_NAME = "export-staging.tmp"
    }
}

/** True when a file of [bytes] cannot be a bundle this app would accept, so it is not even read. */
internal fun isTooLargeToImport(bytes: Long): Boolean = bytes > MAX_IMPORT_BYTES

// Bundles are almost entirely ASCII (JSON and base64), so bytes track the character limit closely.
private const val MAX_IMPORT_BYTES =
    AssessmentBundleCodec.MAX_BUNDLE_CHARS + AssessmentBundleCodec.MAX_BUNDLE_CHARS / 8L

/**
 * Imports the bundle [text] as a new assessment. If the assessment cannot be saved after its
 * photos were restored, those photos are removed again, so a failed import leaves nothing behind.
 */
internal suspend fun importBundle(
    text: String,
    transfer: AssessmentTransfer,
    save: suspend (BuildingAssessment) -> Unit,
    discardPhotos: suspend (assessmentId: String) -> Unit,
): TransferNotice =
    when (val result = transfer.import(text)) {
        is BundleImportResult.Failed -> {
            TransferNotice.Failed(result.failure)
        }

        is BundleImportResult.Imported -> {
            try {
                save(result.assessment)
                TransferNotice.Imported(result.assessment.title, result.photosNotRestored, result.assessment.id)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                discardPhotos(result.assessment.id)
                TransferNotice.Failed(BundleFailure.STORAGE)
            }
        }
    }

/**
 * Remembers the file transfer bound to this composition's dialogs.
 *
 * @param state the transfer's progress and outcome, owned by the app so they survive a language switch.
 * @param scope a scope that outlives the screens, so a transfer is not cancelled by leaving one.
 * @param staging where an export waits while the save dialog is open.
 * @param save stores an imported assessment; it is called only after the bundle was read and its
 *   photos were stored.
 * @param discardPhotos removes the photos of an assessment whose import could not be completed.
 */
@Composable
fun rememberAssessmentFileTransfer(
    state: AssessmentFileTransfer,
    scope: CoroutineScope,
    transfer: AssessmentTransfer,
    staging: ExportStaging,
    save: suspend (BuildingAssessment) -> Unit,
    discardPhotos: suspend (assessmentId: String) -> Unit,
): AssessmentFileTransfer {
    // What to report once the staged file is written; small enough to survive an activity recreation.
    var pendingKind by rememberSaveable { mutableStateOf<String?>(null) }

    // A staged export nobody is waiting for (the dialog never answered, the app was closed) holds the
    // owner's answers and photos: it is removed as soon as the app is back.
    LaunchedEffect(staging) { if (pendingKind == null) staging.clear() }

    /** Runs [block] as the single transfer in progress; a failure to read or write is a storage failure. */
    fun transferring(
        report: (TransferNotice) -> Unit,
        block: suspend () -> TransferNotice?,
    ) {
        state.isBusy = true
        scope.launch {
            try {
                block()?.let(report)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                report(TransferNotice.Failed(BundleFailure.STORAGE))
            } finally {
                state.isBusy = false
            }
        }
    }

    val saver =
        rememberFileSaverLauncher(dialogSettings = FileKitDialogSettings.createDefault()) { file: PlatformFile? ->
            val kind = pendingKind
            pendingKind = null
            transferring({ state.exportNotice = it }) {
                try {
                    // A null file means the owner closed the dialog: nothing to write or report.
                    val text = staging.read()
                    when {
                        file == null || kind == null -> {
                            null
                        }

                        // The dialog may already have created the file; an empty one must not pass as an export.
                        text == null -> {
                            TransferNotice.Failed(BundleFailure.STORAGE)
                        }

                        else -> {
                            file.writeString(text)
                            noticeOf(kind)
                        }
                    }
                } finally {
                    staging.clear()
                }
            }
        }
    val picker =
        rememberFilePickerLauncher(type = FileKitType.File(BUNDLE_DIALOG_EXTENSION)) { file: PlatformFile? ->
            if (file != null) {
                transferring({ state.importNotice = it }) {
                    if (isTooLargeToImport(file.size())) {
                        TransferNotice.Failed(BundleFailure.TOO_LARGE)
                    } else {
                        importBundle(file.readString(), transfer, save, discardPhotos)
                    }
                }
            }
        }

    state.export = { assessment ->
        if (!state.isBusy) {
            state.exportNotice = null
            transferring({ state.exportNotice = it }) {
                when (val result = transfer.export(assessment)) {
                    is BundleExportResult.Failed -> {
                        TransferNotice.Failed(result.failure)
                    }

                    is BundleExportResult.Exported -> {
                        staging.write(result.text)
                        pendingKind = kindOf(TransferNotice.Exported(result.photosMissing, result.photosScaledDown))
                        // The dialog adds the last extension itself, so it is taken off the suggested name.
                        saver.launch(
                            suggestedName = result.suggestedFileName.removeSuffix(".$BUNDLE_DIALOG_EXTENSION"),
                            defaultExtension = BUNDLE_DIALOG_EXTENSION,
                        )
                        null
                    }
                }
            }
        }
    }
    state.saveReport = { html ->
        if (!state.isBusy) {
            state.exportNotice = null
            transferring({ state.exportNotice = it }) {
                staging.write(html)
                pendingKind = REPORT_KIND
                saver.launch(suggestedName = REPORT_FILE_NAME, defaultExtension = REPORT_EXTENSION)
                null
            }
        }
    }
    state.import = {
        if (!state.isBusy) {
            state.importNotice = null
            picker.launch()
        }
    }
    return state
}

/** File dialogs filter by the last extension only: "json" of ".structlens-bundle.json". */
private val BUNDLE_DIALOG_EXTENSION = AssessmentBundleCodec.FILE_EXTENSION.substringAfterLast('.')

private const val REPORT_FILE_NAME = "structlens-report"
private const val REPORT_EXTENSION = "html"
private const val REPORT_KIND = "report"
private const val BUNDLE_KIND = "bundle:"

private const val SCALED_MARK = ":scaled"

/** The few characters that describe a bundle export, small enough for saved instance state. */
internal fun kindOf(exported: TransferNotice.Exported): String =
    BUNDLE_KIND + exported.photosMissing + if (exported.photosScaledDown) SCALED_MARK else ""

/** What to tell the owner once a staged file of [kind] has been written. */
internal fun noticeOf(kind: String): TransferNotice =
    if (kind.startsWith(BUNDLE_KIND)) {
        TransferNotice.Exported(
            photosMissing = kind.removePrefix(BUNDLE_KIND).removeSuffix(SCALED_MARK).toIntOrNull() ?: 0,
            photosScaledDown = kind.endsWith(SCALED_MARK),
        )
    } else {
        TransferNotice.ReportSaved
    }
