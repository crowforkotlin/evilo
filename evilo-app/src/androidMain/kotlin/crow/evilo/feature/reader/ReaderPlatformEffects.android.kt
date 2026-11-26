package crow.evilo.feature.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.KeyEvent
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun rememberReaderPlatformEffects(): ReaderPlatformEffects {
    val context = LocalContext.current
    val activity = context.readerActivity()
    return remember(activity) { activity?.let(::AndroidReaderPlatformEffects) ?: UnsupportedReaderPlatformEffects }
}

internal actual fun Modifier.readerVolumeKeys(enabled: Boolean, onPage: (Int) -> Unit): Modifier =
    onPreviewKeyEvent { event ->
        val delta = when (event.nativeKeyEvent.keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> 1
            KeyEvent.KEYCODE_VOLUME_UP -> -1
            else -> 0
        }
        if (!enabled || delta == 0) false else {
            if (event.type == KeyEventType.KeyDown) onPage(delta)
            true // Consume both down and up so reading does not also change system volume.
        }
    }

private class AndroidReaderPlatformEffects(private val activity: Activity) : ReaderPlatformEffects {
    override val capabilities = ReaderPlatformCapabilities(keepScreenOn = true, orientation = true,
        volumeKeys = true, brightness = true)
    private var originalKeepScreenOn: Boolean? = null
    private var originalOrientation: Int? = null
    private var originalBrightness: Float? = null
    override fun apply(settings: ReaderSettings) {
        val window = activity.window
        if (originalKeepScreenOn == null) {
            originalKeepScreenOn = window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0
            originalOrientation = activity.requestedOrientation
            originalBrightness = window.attributes.screenBrightness
        }
        if (settings.keepScreenOn || originalKeepScreenOn == true) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val orientation = when (settings.orientation) {
            ReaderOrientation.SYSTEM -> originalOrientation!!
            ReaderOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            ReaderOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        // SYSTEM restores the pre-reader request; it must not become a global sensor lock.
        if (activity.requestedOrientation != orientation) activity.requestedOrientation = orientation
        window.attributes = window.attributes.apply {
            screenBrightness = settings.brightnessPercent?.div(100f) ?: originalBrightness!!
        }
    }
    override fun close() {
        val keep = originalKeepScreenOn ?: return
        val window = activity.window
        var failure: Exception? = null
        fun restore(action: () -> Unit) {
            try { action() } catch (error: Exception) {
                if (failure == null) failure = error else failure!!.addSuppressed(error)
            }
        }
        restore {
            if (keep) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        // No request is needed if SYSTEM is already applied. Avoid redundant native rotations.
        restore {
            val orientation = originalOrientation!!
            if (activity.requestedOrientation != orientation) activity.requestedOrientation = orientation
        }
        restore { window.attributes = window.attributes.apply { screenBrightness = originalBrightness!! } }
        if (failure != null) throw failure!! // Retain snapshots for a later disposal retry.
        originalKeepScreenOn = null
        originalOrientation = null
        originalBrightness = null
    }
}

private fun Context.readerActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> if (baseContext !== this) baseContext.readerActivity() else null
    else -> null
}
