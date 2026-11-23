package crow.evilo.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import crow.evilo.appearance.AppearanceSettingsIntent
import crow.evilo.appearance.AppearanceSettingsStore
import crow.evilo.appearance.PageTransitionStyle
import crow.evilo.app.resources.*
import crow.evilo.ui.EviloSettingsGroup
import crow.evilo.ui.EviloSpacing
import crow.evilo.ui.LocalEviloPageActive
import crow.evilo.ui.LocalEviloThemeReveal
import crow.evilo.ui.EviloIcons
import androidx.compose.material3.Icon
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PageTransitionSettings() {
    val store = koinInject<AppearanceSettingsStore>()
    val state by store.state.collectAsState()
    val enabled = state.initialized && !state.saving && LocalEviloPageActive.current && !LocalEviloThemeReveal.current.running
    EviloSettingsGroup(stringResource(Res.string.motion_page_title)) {
        Column(Modifier.padding(EviloSpacing.Large), verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
            Text(stringResource(Res.string.motion_page_description), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                PageTransitionStyle.entries.forEach { style ->
                    FilterChip(selected = state.settings.pageTransition == style,
                        enabled = enabled,
                        onClick = { if (enabled && state.settings.pageTransition != style)
                            store.dispatch(AppearanceSettingsIntent.SelectPageTransition(style)) },
                        leadingIcon = if (state.settings.pageTransition == style) ({ Icon(EviloIcons.Check, null) }) else null,
                        label = { Text(stringResource(when (style) {
                            PageTransitionStyle.SLIDE -> Res.string.motion_page_slide
                            PageTransitionStyle.FADE -> Res.string.motion_page_fade
                            PageTransitionStyle.SLIDE_FADE -> Res.string.motion_page_slide_fade
                        })) })
                }
            }
        }
    }
}
