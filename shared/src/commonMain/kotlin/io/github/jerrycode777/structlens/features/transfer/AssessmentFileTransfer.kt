package io.github.jerrycode777.structlens.features.transfer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import io.github.vinceglb.filekit.writeString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** What the owner is told after an import or an export. The screens turn it into text. */
sealed interface TransferNotice {
    /** The bundle file was written. [photosMissing] photos had no file on this device. */
    data class Exported(
        val photosMissing: Int,
    ) : TransferNotice

    /** The assessment was added to this device. [photosNotRestored] photos could not be restored. */
    data class Imported(
        val title: String,
        val photosNotRestored: Int,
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
class AssessmentFileTransfer internal constructor() {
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
 * Remembers the file transfer bound to this composition's dialogs.
 *
 * @param save stores an imported assessment; it is called only after the bundle was read and its
 *   photos were stored.
 */
@Composable
fun rememberAssessmentFileTransfer(
    transfer: AssessmentTransfer,
    save: suspend (BuildingAssessment) -> Unit,
): AssessmentFileTransfer {
    val scope = rememberCoroutineScope()
    val state = remember { AssessmentFileTransfer() }
    // The file is built before the dialog opens; it waits here until a location is chosen.
    var pendingFile by remember { mutableStateOf<PendingFile?>(null) }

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
            val pending = pendingFile
            pendingFile = null
            // A null file means the owner closed the dialog: nothing to report.
            if (file != null && pending != null) {
                transferring({ state.exportNotice = it }) {
                    file.writeString(pending.text)
                    pending.whenSaved
                }
            }
        }
    val picker =
        rememberFilePickerLauncher(type = FileKitType.File(BUNDLE_DIALOG_EXTENSION)) { file: PlatformFile? ->
            if (file != null) {
                transferring({ state.importNotice = it }) {
                    when (val result = transfer.import(file.readString())) {
                        is BundleImportResult.Failed -> {
                            TransferNotice.Failed(result.failure)
                        }

                        is BundleImportResult.Imported -> {
                            save(result.assessment)
                            TransferNotice.Imported(result.assessment.title, result.photosNotRestored)
                        }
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
                        pendingFile = PendingFile(result.text, TransferNotice.Exported(result.photosMissing))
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
            pendingFile = PendingFile(html, TransferNotice.ReportSaved)
            saver.launch(suggestedName = REPORT_FILE_NAME, defaultExtension = REPORT_EXTENSION)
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

/** Text waiting for the owner to choose where to save it, and what to report once it is written. */
private class PendingFile(
    val text: String,
    val whenSaved: TransferNotice,
)
