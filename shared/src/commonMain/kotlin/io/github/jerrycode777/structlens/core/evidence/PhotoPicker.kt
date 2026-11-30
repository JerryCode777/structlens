package io.github.jerrycode777.structlens.core.evidence

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.delete
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Port the inspection screen uses to obtain a photo. Cancelling a dialog produces no callback. */
interface PhotoPicker {
    /** False on platforms without a camera flow (Desktop); hide the camera action there. */
    val canTakePhoto: Boolean

    /** Opens the platform image picker. */
    fun pickImage()

    /** Opens the camera. Does nothing when [canTakePhoto] is false. */
    fun takePhoto()
}

/**
 * Remembers a [PhotoPicker] backed by the platform image picker and, where available, the camera.
 *
 * @param onFailure the picker or camera could not open, or the chosen file could not be read.
 */
@Composable
fun rememberPhotoPicker(
    onFailure: () -> Unit = {},
    onPhoto: (PickedPhoto) -> Unit,
): PhotoPicker {
    val scope = rememberCoroutineScope()
    val currentOnPhoto by rememberUpdatedState(onPhoto)
    val currentOnFailure by rememberUpdatedState(onFailure)

    fun deliver(
        file: PlatformFile?,
        afterRead: suspend (PlatformFile) -> Unit = {},
    ) {
        if (file == null) return
        scope.launch {
            val bytes =
                try {
                    file.readBytes().also { afterRead(file) }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    null
                }
            if (bytes == null) currentOnFailure() else currentOnPhoto(PickedPhoto(bytes))
        }
    }

    val imageLauncher =
        rememberFilePickerLauncher(
            type = FileKitType.Image,
            onError = { currentOnFailure() },
            onResult = { deliver(it) },
        )
    val cameraLauncher =
        rememberCameraLauncher(
            onFailure = { currentOnFailure() },
            // The capture is a temporary file that still carries its metadata: remove it once read.
            onResult = { file -> deliver(file) { it.delete(mustExist = false) } },
        )

    return remember(imageLauncher, cameraLauncher) {
        object : PhotoPicker {
            override val canTakePhoto: Boolean = cameraLauncher != null

            override fun pickImage() = imageLauncher.launch()

            override fun takePhoto() {
                cameraLauncher?.invoke()
            }
        }
    }
}

/** Returns a function that opens the camera, or null on platforms without a camera flow. */
@Composable
internal expect fun rememberCameraLauncher(
    onFailure: () -> Unit,
    onResult: (PlatformFile?) -> Unit,
): (() -> Unit)?
