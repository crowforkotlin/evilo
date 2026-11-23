package crow.evilo.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal actual fun eviloImeVisible(): Boolean = WindowInsets.isImeVisible

@OptIn(ExperimentalLayoutApi::class)
internal actual fun Modifier.eviloImeNestedScroll(): Modifier = imeNestedScroll()
