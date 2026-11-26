package crow.evilo.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable

/** Unsupported platforms return null; the shared theme then uses its explicit teal palette. */
@Composable
internal expect fun platformDynamicColorScheme(dark: Boolean): ColorScheme?

internal expect fun platformSupportsDynamicColors(): Boolean

@Composable
internal expect fun platformThemeApplied(dark: Boolean, statusBarDark: Boolean = dark)
