package crow.evilo.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable

@Composable
internal actual fun platformDynamicColorScheme(dark: Boolean): ColorScheme? = null

internal actual fun platformSupportsDynamicColors(): Boolean = false

@Composable
internal actual fun platformThemeApplied(dark: Boolean, statusBarDark: Boolean) = Unit
