package io.github.jerrycode777.structlens

import androidx.compose.ui.window.ComposeUIViewController
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.UIKit.UIViewController

/** Entry point called from Swift. iOS only supplies where the app may store its files. */
@Suppress("ktlint:standard:function-naming")
fun MainViewController(): UIViewController {
    val documents = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).first() as String
    return ComposeUIViewController { App(dataDirectory = "$documents/assessments") }
}
