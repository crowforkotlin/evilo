package crow.evilo.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Android follows IME target visibility; other platforms retain their supplied inset state. */
@Composable
internal expect fun eviloImeVisible(): Boolean

/** Android 30+ supports drag-to-dismiss; unsupported platforms leave scrolling unchanged. */
internal expect fun Modifier.eviloImeNestedScroll(): Modifier
