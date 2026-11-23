package crow.evilo.ui

import androidx.compose.runtime.Composable

/** SYSTEM DEFAULT needs no bundled download. AppEnvironment restores downloaded fonts before publishing readiness. */
@Composable
fun WithEviloFont(content: @Composable (ready: Boolean) -> Unit) {
    content(true)
}
