package io.github.jerrycode777.structlens

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.jerrycode777.structlens.features.shell.SystemBarAppearance

/** Android launcher: says where files live and applies the system bar icons the shared UI asks for. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            App(
                dataDirectory = filesDir.resolve("assessments").absolutePath,
                onSystemBarAppearanceChange = ::applySystemBarAppearance,
            )
        }
    }

    /** The shared UI knows what is behind the bars; here it is only translated to the platform API. */
    private fun applySystemBarAppearance(appearance: SystemBarAppearance) {
        val style =
            when (appearance) {
                SystemBarAppearance.LIGHT_ICONS -> SystemBarStyle.dark(Color.TRANSPARENT)
                SystemBarAppearance.DARK_ICONS -> SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}
