package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import io.github.jerrycode777.structlens.core.evidence.rememberPhotoPicker
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.inspection_choose_photo
import io.github.jerrycode777.structlens.resources.photo_take
import org.jetbrains.compose.resources.stringResource

/** How the first photo of an assessment is obtained. */
enum class CaptureMode { CAMERA, LIBRARY }

/**
 * Starting an assessment with a photo, from a screen that has no assessment yet.
 *
 * @param canTakePhoto false where there is no camera flow (desktop); only the library is offered.
 */
@Immutable
class PhotoStart(
    val canTakePhoto: Boolean,
    val onStart: (CaptureMode) -> Unit,
)

/** True where the platform can open a camera. Asked outside an inspection, before any photo exists. */
@Composable
internal fun rememberCanTakePhoto(): Boolean = rememberPhotoPicker(onPhoto = {}).canTakePhoto

/**
 * The primary way in: the camera where there is one, with the library beside it. Colors default to
 * the page; the ink screens pass their own.
 */
@Composable
internal fun PhotoStartButtons(
    start: PhotoStart,
    modifier: Modifier = Modifier,
    primaryContainer: Color = StructLensTheme.palette.action,
    primaryContent: Color = StructLensTheme.palette.onAction,
    secondaryContent: Color = MaterialTheme.colorScheme.onSurface,
    secondaryBorder: Color = StructLensTheme.palette.edge,
    secondaryContainer: Color = MaterialTheme.colorScheme.surface,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm), modifier = modifier.fillMaxWidth()) {
        if (start.canTakePhoto) {
            PrimaryButton(
                text = stringResource(Res.string.photo_take),
                onClick = { start.onStart(CaptureMode.CAMERA) },
                containerColor = primaryContainer,
                contentColor = primaryContent,
                modifier = Modifier.weight(1f),
            )
            SecondaryButton(
                text = stringResource(Res.string.inspection_choose_photo),
                onClick = { start.onStart(CaptureMode.LIBRARY) },
                contentColor = secondaryContent,
                borderColor = secondaryBorder,
                containerColor = secondaryContainer,
                modifier = Modifier.weight(1f),
            )
        } else {
            PrimaryButton(
                text = stringResource(Res.string.inspection_choose_photo),
                onClick = { start.onStart(CaptureMode.LIBRARY) },
                containerColor = primaryContainer,
                contentColor = primaryContent,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * The photo start as plain outlined buttons, for a place where something else is the main action:
 * the camera where there is one, and the library.
 */
@Composable
internal fun PhotoStartLinks(
    start: PhotoStart,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = StructLensTheme.palette.edge,
    containerColor: Color = MaterialTheme.colorScheme.surface,
) {
    if (start.canTakePhoto) {
        SecondaryButton(
            text = stringResource(Res.string.photo_take),
            onClick = { start.onStart(CaptureMode.CAMERA) },
            contentColor = contentColor,
            borderColor = borderColor,
            containerColor = containerColor,
        )
    }
    SecondaryButton(
        text = stringResource(Res.string.inspection_choose_photo),
        onClick = { start.onStart(CaptureMode.LIBRARY) },
        contentColor = contentColor,
        borderColor = borderColor,
        containerColor = containerColor,
    )
}
