package crow.evilo.feature.reader

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal actual fun rememberReaderPlatformEffects(): ReaderPlatformEffects = UnsupportedReaderPlatformEffects

internal actual fun Modifier.readerVolumeKeys(enabled: Boolean, onPage: (Int) -> Unit): Modifier = this
