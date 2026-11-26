package crow.evilo.feature.reader

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

internal expect fun browserSupportsReaderWakeLock(): Boolean
internal expect fun browserAcquireReaderWakeLock(onFailure: () -> Unit): () -> Unit

@Composable
internal actual fun rememberReaderPlatformEffects(): ReaderPlatformEffects = remember {
    if (browserSupportsReaderWakeLock()) BrowserReaderPlatformEffects() else UnsupportedReaderPlatformEffects
}

@Composable
internal actual fun rememberReaderSystemBarsEffects(): ReaderSystemBarsEffects = UnsupportedReaderSystemBarsEffects

@Composable
internal actual fun readerControlsWindowInsets(): WindowInsets = WindowInsets.safeDrawing

internal actual fun Modifier.readerVolumeKeys(enabled: Boolean, onPage: (Int) -> Unit): Modifier = this

private class BrowserReaderPlatformEffects : ReaderPlatformEffects {
    override val capabilities = ReaderPlatformCapabilities(keepScreenOn = true)
    private var release: (() -> Unit)? = null
    private var onFailure: () -> Unit = {}
    override fun setFailureHandler(onFailure: () -> Unit) { this.onFailure = onFailure }
    override fun apply(settings: ReaderSettings) {
        if (settings.keepScreenOn && release == null) release = browserAcquireReaderWakeLock { onFailure() }
        else if (!settings.keepScreenOn) close()
    }
    override fun close() {
        release?.invoke()
        release = null
    }
}
