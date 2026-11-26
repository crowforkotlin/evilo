package crow.evilo.feature.reader

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal actual fun rememberReaderPlatformEffects(): ReaderPlatformEffects = UnsupportedReaderPlatformEffects

@Composable
internal actual fun rememberReaderSystemBarsEffects(): ReaderSystemBarsEffects = UnsupportedReaderSystemBarsEffects

@Composable
internal actual fun readerControlsWindowInsets(): WindowInsets = WindowInsets.safeDrawing

internal actual fun Modifier.readerVolumeKeys(enabled: Boolean, onPage: (Int) -> Unit): Modifier = this
