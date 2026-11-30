package io.github.jerrycode777.structlens.features.shell

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.BackHandler

/**
 * Routes the platform back action (Android back button or gesture, Esc on desktop) to [onBack],
 * from shared code.
 *
 * Compose Multiplatform 1.11 deprecates this `BackHandler` in favour of the navigation-event
 * library. It is kept on purpose: the replacement would be one more dependency for a single call.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SystemBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
) {
    @Suppress("DEPRECATION")
    BackHandler(enabled = enabled, onBack = onBack)
}
