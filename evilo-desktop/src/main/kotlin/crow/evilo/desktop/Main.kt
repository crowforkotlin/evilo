package crow.evilo.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.ui.unit.dp
import crow.evilo.app.App
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import crow.evilo.ui.EviloPlatformBackDelegate
import crow.evilo.ui.LocalEviloPlatformBackDelegate

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "evilo",
        state = rememberWindowState(width = 1080.dp, height = 800.dp),
    ) {
        val platformBack = remember {
            object : EviloPlatformBackDelegate {
                override fun exit(): Boolean {
                    exitApplication()
                    return true
                }
            }
        }
        CompositionLocalProvider(LocalEviloPlatformBackDelegate provides platformBack) { App() }
    }
}
