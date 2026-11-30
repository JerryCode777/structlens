package io.github.jerrycode777.structlens.core.evidence

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.compose.rememberCameraPickerLauncher

@Composable
internal actual fun rememberCameraLauncher(
    onFailure: () -> Unit,
    onResult: (PlatformFile?) -> Unit,
): (() -> Unit)? {
    val launcher = rememberCameraPickerLauncher(onError = { onFailure() }, onResult = onResult)
    return remember(launcher) { { launcher.launch() } }
}
