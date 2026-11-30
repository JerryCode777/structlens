package io.github.jerrycode777.structlens

import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.io.File

private val dataDirectory: String =
    File(System.getProperty("user.home"), ".structlens/assessments").absolutePath

fun main() {
    val appIcon = createAppIcon()
    applyTaskbarIcon(appIcon)

    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "StructLens",
            icon = remember { BitmapPainter(appIcon.toComposeImageBitmap()) },
            state = rememberWindowState(width = 1200.dp, height = 800.dp),
        ) {
            App(dataDirectory = dataDirectory)
        }
    }
}
