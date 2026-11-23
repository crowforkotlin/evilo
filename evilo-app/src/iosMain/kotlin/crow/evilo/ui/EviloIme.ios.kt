package crow.evilo.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity

@Composable
internal actual fun eviloImeVisible(): Boolean = WindowInsets.ime.getBottom(LocalDensity.current) > 0

internal actual fun Modifier.eviloImeNestedScroll(): Modifier = this
