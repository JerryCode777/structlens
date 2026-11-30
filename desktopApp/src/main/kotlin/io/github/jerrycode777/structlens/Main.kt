package io.github.jerrycode777.structlens

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.io.File

private val dataDirectory: String =
    File(System.getProperty("user.home"), ".structlens/assessments").absolutePath

fun main() =
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "StructLens",
            state = rememberWindowState(width = 1200.dp, height = 800.dp),
        ) {
            App(dataDirectory = dataDirectory)
        }
    }
