@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package crow.evilo.feature.reader

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import platform.UIKit.UIApplication
import platform.UIKit.UIScreen

@Composable
internal actual fun rememberReaderPlatformEffects(): ReaderPlatformEffects = remember { IosReaderPlatformEffects() }

@Composable
internal actual fun rememberReaderSystemBarsEffects(): ReaderSystemBarsEffects = UnsupportedReaderSystemBarsEffects

@Composable
internal actual fun readerControlsWindowInsets(): WindowInsets = WindowInsets.safeDrawing

internal actual fun Modifier.readerVolumeKeys(enabled: Boolean, onPage: (Int) -> Unit): Modifier = this

private class IosReaderPlatformEffects : ReaderPlatformEffects {
    override val capabilities = ReaderPlatformCapabilities(keepScreenOn = true, brightness = true)
    private var originalIdleTimer: Boolean? = null
    private var originalBrightness: Double? = null
    override fun apply(settings: ReaderSettings) {
        val application = UIApplication.sharedApplication
        val screen = UIScreen.mainScreen
        if (originalIdleTimer == null) {
            originalIdleTimer = application.idleTimerDisabled
            originalBrightness = screen.brightness
        }
        application.idleTimerDisabled = settings.keepScreenOn || originalIdleTimer == true
        screen.brightness = settings.brightnessPercent?.div(100.0) ?: originalBrightness!!
    }
    override fun close() {
        val idle = originalIdleTimer ?: return
        UIApplication.sharedApplication.idleTimerDisabled = idle
        UIScreen.mainScreen.brightness = originalBrightness!!
        originalIdleTimer = null
        originalBrightness = null
    }
}
