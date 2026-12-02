package io.github.jerrycode777.structlens.features.transfer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.jerrycode777.structlens.core.bundle.BundleFailure
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.assessment_untitled
import io.github.jerrycode777.structlens.resources.report_exported
import io.github.jerrycode777.structlens.resources.transfer_exported
import io.github.jerrycode777.structlens.resources.transfer_failure_demo
import io.github.jerrycode777.structlens.resources.transfer_failure_newer
import io.github.jerrycode777.structlens.resources.transfer_failure_storage
import io.github.jerrycode777.structlens.resources.transfer_failure_too_large
import io.github.jerrycode777.structlens.resources.transfer_failure_unreadable
import io.github.jerrycode777.structlens.resources.transfer_imported
import io.github.jerrycode777.structlens.resources.transfer_open_imported
import io.github.jerrycode777.structlens.resources.transfer_photos_missing
import io.github.jerrycode777.structlens.resources.transfer_photos_not_restored
import io.github.jerrycode777.structlens.resources.transfer_photos_scaled
import io.github.jerrycode777.structlens.resources.transfer_working
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Plain words for the outcome of an import or export, including photos that did not make it. */
@Composable
internal fun TransferNotice.text(): String =
    when (this) {
        is TransferNotice.Exported -> {
            listOfNotNull(
                stringResource(Res.string.transfer_exported),
                pluralStringResource(Res.plurals.transfer_photos_missing, photosMissing, photosMissing)
                    .takeIf { photosMissing > 0 },
                stringResource(Res.string.transfer_photos_scaled).takeIf { photosScaledDown },
            ).joinToString(" ")
        }

        is TransferNotice.Imported -> {
            withPhotoWarning(
                message =
                    stringResource(
                        Res.string.transfer_imported,
                        title.ifBlank { stringResource(Res.string.assessment_untitled) },
                    ),
                photos = photosNotRestored,
                warning =
                    pluralStringResource(
                        Res.plurals.transfer_photos_not_restored,
                        photosNotRestored,
                        photosNotRestored,
                    ),
            )
        }

        TransferNotice.ReportSaved -> {
            stringResource(Res.string.report_exported)
        }

        is TransferNotice.Failed -> {
            stringResource(
                when (failure) {
                    BundleFailure.UNREADABLE -> Res.string.transfer_failure_unreadable
                    BundleFailure.NEWER_FORMAT -> Res.string.transfer_failure_newer
                    BundleFailure.TOO_LARGE -> Res.string.transfer_failure_too_large
                    BundleFailure.DEMO_ASSESSMENT -> Res.string.transfer_failure_demo
                    BundleFailure.STORAGE -> Res.string.transfer_failure_storage
                },
            )
        }
    }

private fun withPhotoWarning(
    message: String,
    photos: Int,
    warning: String,
): String = if (photos > 0) "$message $warning" else message

/** The outcome of the last transfer, or a progress line while one is running. Nothing when idle. */
@Composable
fun TransferStatus(
    notice: TransferNotice?,
    isBusy: Boolean,
    modifier: Modifier = Modifier,
    onOpenImported: ((assessmentId: String) -> Unit)? = null,
) {
    val text =
        when {
            isBusy -> stringResource(Res.string.transfer_working)
            notice != null -> notice.text()
            else -> return
        }
    val importedId = (notice as? TransferNotice.Imported)?.assessmentId?.takeUnless { isBusy }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = modifier) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // An import that worked leads somewhere: straight to what was imported.
        if (importedId != null && onOpenImported != null) {
            SecondaryButton(
                text = stringResource(Res.string.transfer_open_imported),
                onClick = { onOpenImported(importedId) },
            )
        }
    }
}
