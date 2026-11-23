package crow.evilo.feature.settings

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import crow.evilo.app.resources.*
import crow.evilo.feature.browse.PluginHomeIntent
import crow.evilo.feature.browse.SettingsSearchTarget
import crow.evilo.ui.EviloMotion
import crow.evilo.ui.EviloLayout
import crow.evilo.ui.LocalEviloAnimatedVisibilityScope
import crow.evilo.ui.LocalEviloPageActive
import org.jetbrains.compose.resources.stringResource

internal val LocalSettingsSearchTarget = staticCompositionLocalOf<SettingsSearchTarget?> { null }
internal val LocalSettingsSearchItem = staticCompositionLocalOf<SettingsSearchItem?> { null }
@OptIn(ExperimentalSharedTransitionApi::class)
internal val LocalSettingsSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** Use the page's visibility, not a nested search/history replacement's visibility. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun settingsSearchItemModifier(itemId: String): Modifier {
    val shared = LocalSettingsSharedTransitionScope.current ?: return Modifier
    val visibility = LocalEviloAnimatedVisibilityScope.current ?: return Modifier
    return with(shared) {
        Modifier.sharedBounds(rememberSharedContentState("settings-item:$itemId"), visibility,
            boundsTransform = { _, _ -> EviloMotion.spatialSpec() })
    }
}

/** Reveal the lazy group before asking its composed row for precise bounds. */
@Composable
internal fun rememberSettingsListState(keys: List<String>): LazyListState {
    val state = rememberLazyListState()
    val target = LocalSettingsSearchItem.current
    val active = LocalEviloPageActive.current
    LaunchedEffect(target?.itemId, active) {
        if (active && target != null) {
            val index = keys.indexOf(target.lazyKey)
            if (index >= 0) state.scrollToItem(index)
        }
    }
    return state
}

/** Keep the destination marker during exit, but never scroll an inactive saved page. */
@Composable
internal fun SettingsSearchAnchor(itemId: String, content: @Composable () -> Unit) {
    val target = LocalSettingsSearchTarget.current
    val matched = target?.itemId == itemId
    val active = LocalEviloPageActive.current
    val requester = remember { BringIntoViewRequester() }
    var placed by remember { mutableStateOf(false) }
    val highlight by animateColorAsState(
        if (matched) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        EviloMotion.componentSpec(), label = "settings-search-highlight")
    LaunchedEffect(target, itemId, placed, active) {
        if (active && placed && matched) {
            withFrameNanos { }
            requester.bringIntoView()
        }
    }
    val outline by animateColorAsState(if (matched) MaterialTheme.colorScheme.primary else Color.Transparent,
        EviloMotion.componentSpec(), label = "settings-search-outline")
    val shared = if (matched) settingsSearchItemModifier(itemId) else Modifier
    Column(Modifier.fillMaxWidth().then(shared).background(highlight, MaterialTheme.shapes.medium)
        .border(EviloLayout.BorderWidth, outline, MaterialTheme.shapes.medium)
        .semantics { selected = matched }.bringIntoViewRequester(requester)
        .onGloballyPositioned { placed = true }) { content() }
}

@Composable
internal fun SettingsSearchTargetRow(target: SettingsSearchTarget, title: String, dispatch: (PluginHomeIntent) -> Unit) {
    TextButton(onClick = { dispatch(PluginHomeIntent.Back) }, modifier = Modifier.fillMaxWidth(),
        enabled = LocalEviloPageActive.current) {
        Column {
            Text(stringResource(Res.string.settings_search_target, target.query, title), style = MaterialTheme.typography.labelLarge)
            Text(stringResource(Res.string.settings_search_return), style = MaterialTheme.typography.bodySmall)
        }
    }
}

internal fun settingsLazyKeys(section: crow.evilo.feature.browse.SettingsSection): List<String> = when (section) {
    crow.evilo.feature.browse.SettingsSection.BROWSE -> listOf("browse.display", "browse.content")
    crow.evilo.feature.browse.SettingsSection.PLUGINS -> listOf("plugins.manage", "plugins.updates")
    crow.evilo.feature.browse.SettingsSection.IMAGES -> listOf("images")
    crow.evilo.feature.browse.SettingsSection.APPEARANCE -> listOf("appearance.theming", "appearance.page_transition", "appearance.fonts")
    crow.evilo.feature.browse.SettingsSection.SECURITY -> listOf("security", "security.safety", "security.scope")
    crow.evilo.feature.browse.SettingsSection.ABOUT -> listOf("about", "about.licenses")
    crow.evilo.feature.browse.SettingsSection.FONTS -> listOf("fonts")
    else -> emptyList()
}
