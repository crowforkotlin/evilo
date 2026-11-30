package crow.evilo.feature.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import crow.evilo.app.resources.*
import crow.evilo.plugin.api.PluginAccessActionKind
import crow.evilo.plugin.api.PluginAccessStatus
import crow.evilo.plugin.api.PluginConfiguration
import crow.evilo.plugin.api.PluginInteractionLocation
import crow.evilo.ui.EviloSpacing
import crow.evilo.ui.LocalEviloPageActive
import org.jetbrains.compose.resources.stringResource

/** Shows only actions declared for the reported requirement. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun PluginAccessNotice(state: MediaBrowserState, configuration: PluginConfiguration,
    onAccess: () -> Unit, modifier: Modifier = Modifier, onInteraction: (String, String) -> Unit = { _, _ -> }) {
    val blocked = state.access.filter { it.status != PluginAccessStatus.READY }
    val enabled = LocalEviloPageActive.current && !state.busy
    if (blocked.isEmpty()) return
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.padding(EviloSpacing.Medium), verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
            blocked.forEach { access ->
                val requirement = configuration.access.firstOrNull { it.id == access.requirementId }
                val entry = configuration.entries.firstOrNull {
                    it.id == requirement?.interactionEntryId && PluginInteractionLocation.ACCESS in it.locations
                }
                val legacy = configuration.actions.firstOrNull {
                    it.id == requirement?.actionId && it.kind == PluginAccessActionKind.SESSION_TOKEN
                }
                Text(requirement?.label?.text() ?: stringResource(Res.string.plan_filter_access), style = MaterialTheme.typography.titleSmall)
                Text(access.message?.text() ?: stringResource(when (access.status) {
                    PluginAccessStatus.MISSING -> Res.string.plan_access_missing
                    PluginAccessStatus.EXPIRED -> Res.string.plan_access_expired
                    PluginAccessStatus.CHALLENGE -> Res.string.plan_access_challenge
                    PluginAccessStatus.UNSUPPORTED -> Res.string.plan_access_unsupported
                    PluginAccessStatus.READY -> Res.string.plan_access_ready
                }), style = MaterialTheme.typography.bodySmall)
                if (access.status != PluginAccessStatus.UNSUPPORTED) FlowRow(horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                    entry?.let { action -> TextButton(onClick = { onInteraction(action.id, access.requirementId) }, enabled = enabled) {
                        Text(action.label.text())
                    } }
                    if (legacy != null) TextButton(onClick = onAccess, enabled = enabled) { Text(legacy.label.text()) }
                }
            }
        }
    }
}
