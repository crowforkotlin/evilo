package crow.evilo.feature.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier

internal data class ReaderPlatformCapabilities(
    val keepScreenOn: Boolean = false,
    val orientation: Boolean = false,
    val volumeKeys: Boolean = false,
    val brightness: Boolean = false,
)

/** A reader-scoped lease. Native implementations snapshot and restore their prior state. */
internal interface ReaderPlatformEffects {
    val capabilities: ReaderPlatformCapabilities
    fun apply(settings: ReaderSettings)
    fun close()
    /** Browser wake-lock rejection is asynchronous and must remain visible to the host. */
    fun setFailureHandler(onFailure: () -> Unit) = Unit
}

@Composable
internal expect fun rememberReaderPlatformEffects(): ReaderPlatformEffects

/** Key callbacks belong to the active reader's viewport, never a global Activity listener. */
internal expect fun Modifier.readerVolumeKeys(enabled: Boolean, onPage: (Int) -> Unit): Modifier

@Composable
internal fun ReaderPlatformEffect(settings: ReaderSettings, active: Boolean, onError: () -> Unit = {}) {
    ReaderPlatformLease(rememberReaderPlatformEffects(), settings, active, onError)
}

@Composable
internal fun ReaderPlatformLease(effects: ReaderPlatformEffects, settings: ReaderSettings,
    active: Boolean, onError: () -> Unit = {}) {
    val latestError = rememberUpdatedState(onError)
    // The lease owns the active reader, not each setting value. Closing before
    // every update briefly restores orientation and can trigger another rotation.
    DisposableEffect(effects, active) {
        effects.setFailureHandler { latestError.value() }
        onDispose {
            try { effects.close() }
            catch (_: Exception) { latestError.value() }
        }
    }
    LaunchedEffect(effects, active, settings.keepScreenOn, settings.orientation, settings.brightnessPercent) {
        if (active) {
            try { effects.apply(settings.normalized()) }
            catch (_: Exception) {
                try { effects.close() } catch (_: Exception) { /* Retain the native restore retry. */ }
                latestError.value()
            }
        }
    }
}

/** Unsupported platforms advertise no controls and never report a successful platform action. */
internal object UnsupportedReaderPlatformEffects : ReaderPlatformEffects {
    override val capabilities = ReaderPlatformCapabilities()
    override fun apply(settings: ReaderSettings) = Unit
    override fun close() = Unit
}
