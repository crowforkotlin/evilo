package crow.evilo.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import crow.evilo.app.resources.*
import crow.evilo.appearance.AppearanceSettingsIntent
import crow.evilo.appearance.AppearanceSettingsStore
import crow.evilo.appearance.ThemePreset
import crow.evilo.ui.EviloIcons
import crow.evilo.ui.EviloLayout
import crow.evilo.ui.EviloRadius
import crow.evilo.ui.EviloSpacing
import crow.evilo.ui.LocalEviloPageActive
import crow.evilo.ui.LocalEviloThemeReveal
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AppearanceThemeGrid(
    store: AppearanceSettingsStore,
    previewedPreset: ThemePreset,
    dismiss: (afterDismiss: (() -> Unit)?) -> Unit,
) {
    val state by store.state.collectAsState()
    val reveal = LocalEviloThemeReveal.current
    val enabled = state.initialized && !state.saving && !reveal.running && LocalEviloPageActive.current
    val grid = rememberLazyGridState(initialFirstVisibleItemIndex = (ThemePreset.entries.indexOf(previewedPreset) / 2) * 2)
    var backButtonHeight by remember { mutableStateOf(0) }
    val headerHeight = maxOf(EviloLayout.MinimumTouchTarget,
        with(LocalDensity.current) { backButtonHeight.toDp() }) + EviloSpacing.Large * 2
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            state = grid,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = headerHeight)
                .widthIn(max = 640.dp).fillMaxSize().selectableGroup(),
            contentPadding = PaddingValues(start = EviloSpacing.Large, end = EviloSpacing.Large,
                bottom = EviloSpacing.ExtraLarge),
            horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(EviloSpacing.Large),
        ) {
            items(ThemePreset.entries, key = { it.name }) { preset ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    AppearanceThemeCard(
                        settings = state.settings.copy(preset = preset),
                        title = presetTitle(preset),
                        selected = state.settings.preset == preset,
                        enabled = enabled,
                        modifier = Modifier.widthIn(max = 180.dp).fillMaxWidth(),
                        onSelect = { origin ->
                            if (enabled && preset != state.settings.preset) dismiss {
                                val latest = store.state.value
                                if (latest.initialized && !latest.saving && !reveal.running && latest.settings.preset != preset) {
                                    reveal.change(origin) { store.dispatch(AppearanceSettingsIntent.SelectPreset(preset)) }
                                }
                            }
                        },
                    )
                }
            }
        }
        Surface(
            onClick = { dismiss(null) },
            modifier = Modifier.align(Alignment.TopStart).padding(EviloSpacing.Large)
                .heightIn(min = EviloLayout.MinimumTouchTarget).onSizeChanged { backButtonHeight = it.height },
            shape = RoundedCornerShape(EviloRadius.Large),
            color = colors.surfaceContainerHigh.copy(alpha = 0.72f),
            contentColor = colors.onSurface,
            border = BorderStroke(EviloLayout.BorderWidth, colors.outlineVariant.copy(alpha = 0.8f)),
        ) {
            Row(
                Modifier.background(Brush.verticalGradient(listOf(
                    colors.surfaceContainerLowest.copy(alpha = 0.24f),
                    colors.surfaceContainerLowest.copy(alpha = 0f),
                )))
                    .padding(horizontal = EviloSpacing.Large, vertical = EviloSpacing.Medium),
                horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(EviloIcons.Back, null, Modifier.size(EviloLayout.IconSize))
                Text(stringResource(Res.string.appearance_back_to_carousel), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
