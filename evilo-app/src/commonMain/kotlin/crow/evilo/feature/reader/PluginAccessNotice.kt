package crow.evilo.feature.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import crow.evilo.app.resources.*
import crow.evilo.plugin.api.PluginAccessStatus
import crow.evilo.plugin.api.PluginConfiguration
import crow.evilo.ui.EviloSpacing
import org.jetbrains.compose.resources.stringResource

/** Host labels requirements; neither access state nor this notice contains account secrets. */
@Composable
internal fun PluginAccessNotice(state: MediaBrowserState, configuration: PluginConfiguration,
    onAccess: () -> Unit, modifier: Modifier = Modifier) {
    val blocked = state.access.filter { it.status != PluginAccessStatus.READY }
    if (blocked.isEmpty()) return
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.padding(EviloSpacing.Medium), verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
            blocked.forEach { access ->
                val label = configuration.access.firstOrNull { it.id == access.requirementId }?.label?.text()
                    ?: stringResource(Res.string.plan_filter_access)
                Text(label, style = MaterialTheme.typography.titleSmall)
                Text(stringResource(when (access.status) {
                    PluginAccessStatus.MISSING -> Res.string.plan_access_missing
                    PluginAccessStatus.EXPIRED -> Res.string.plan_access_expired
                    PluginAccessStatus.CHALLENGE -> Res.string.plan_access_challenge
                    PluginAccessStatus.UNSUPPORTED -> Res.string.plan_access_unsupported
                    PluginAccessStatus.READY -> Res.string.plan_access_ready
                }), style = MaterialTheme.typography.bodySmall)
            }
            Row { TextButton(onClick = onAccess) { Text(stringResource(Res.string.plan_filter_access)) } }
        }
    }
}
