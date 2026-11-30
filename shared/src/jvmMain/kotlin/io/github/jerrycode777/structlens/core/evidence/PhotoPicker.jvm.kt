package io.github.jerrycode777.structlens.core.evidence

import androidx.compose.runtime.Composable
import io.github.vinceglb.filekit.PlatformFile

/** Desktop has no camera flow: photos are picked from disk. */
@Composable
internal actual fun rememberCameraLauncher(
    onFailure: () -> Unit,
    onResult: (PlatformFile?) -> Unit,
): (() -> Unit)? = null
