package crow.evilo.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Green installation status is distinct from the teal selection accent. */
internal object EviloStatusColors {
    val installedContainer: Color
        @Composable get() = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF163D24) else Color(0xFFD8F3DE)
    val onInstalledContainer: Color
        @Composable get() = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFFB9EBC4) else Color(0xFF164B29)
}
