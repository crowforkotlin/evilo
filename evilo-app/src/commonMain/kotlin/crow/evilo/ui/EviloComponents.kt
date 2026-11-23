package crow.evilo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import crow.evilo.search.SearchHistoryScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import crow.evilo.app.resources.Res
import crow.evilo.app.resources.home_clear_search
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun EviloSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onSearch: ((String) -> Unit)? = null,
    historyScope: SearchHistoryScope? = null,
    showHistory: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val inputEnabled = enabled && LocalEviloPageActive.current
    val histories = LocalEviloSearchHistory.current
    val entries = histories?.entries?.collectAsState()?.value.orEmpty()
    var focused by remember { mutableStateOf(false) }
    var skipBlurHistory by remember { mutableStateOf(false) }
    val latestValue by rememberUpdatedState(value)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
    Surface(Modifier.fillMaxWidth(), shape = CircleShape, color = colors.surfaceContainerHighest,
        border = BorderStroke(EviloLayout.BorderWidth, colors.outlineVariant),
        shadowElevation = EviloElevation.AppBar) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().onFocusChanged { state ->
            if (focused && !state.isFocused) {
                if (!skipBlurHistory && historyScope != null && onSearch == null) {
                    histories?.record(historyScope, latestValue)
                }
                skipBlurHistory = false
            }
            if (state.isFocused) skipBlurHistory = false
            focused = state.isFocused
        },
        enabled = inputEnabled,
        singleLine = true,
        shape = CircleShape,
        textStyle = MaterialTheme.typography.bodyMedium,
        placeholder = { Text(hint, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(EviloIcons.Search, null) },
        trailingIcon = {
            AnimatedVisibility(value.isNotEmpty(),
                enter = fadeIn(EviloMotion.componentSpec()) + scaleIn(EviloMotion.componentSpec(), initialScale = 0.92f),
                exit = fadeOut(EviloMotion.exitSpec()) + scaleOut(EviloMotion.exitSpec(), targetScale = 0.92f)) {
                IconButton(onClick = { onValueChange("") }, enabled = inputEnabled && value.isNotEmpty()) {
                    Icon(EviloIcons.Close, stringResource(Res.string.home_clear_search))
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            if (historyScope != null) histories?.record(historyScope, latestValue)
            onSearch?.invoke(latestValue)
            skipBlurHistory = focused
            focus.clearFocus()
        }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceContainerHighest,
            unfocusedContainerColor = colors.surfaceContainerHighest,
            disabledContainerColor = colors.surfaceContainer,
            focusedTextColor = colors.onSurface,
            unfocusedTextColor = colors.onSurface,
            focusedPlaceholderColor = colors.onSurfaceVariant,
            unfocusedPlaceholderColor = colors.onSurfaceVariant,
            focusedLeadingIconColor = colors.primary,
            unfocusedLeadingIconColor = colors.onSurfaceVariant,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
        ),
    )
    }
    val history = historyScope?.let { entries[it] }.orEmpty()
    AnimatedVisibility(showHistory && inputEnabled && history.isNotEmpty(),
        enter = fadeIn(EviloMotion.componentSpec()), exit = fadeOut(EviloMotion.exitSpec())) {
        if (historyScope != null && histories != null) EviloSearchHistoryChips(history,
            onPick = { term ->
                onValueChange(term)
                histories.record(historyScope, term)
                onSearch?.invoke(term)
                skipBlurHistory = focused
                focus.clearFocus()
            },
            onRemove = { term -> histories.remove(historyScope, term) },
            onClear = { histories.clear(historyScope) })
    }
    }
}

@Composable
internal fun EviloSectionHeading(title: String, description: String? = null, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(EviloSpacing.ExtraSmall)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        description?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun EviloEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit,
) {
    Box(modifier.fillMaxWidth().padding(EviloSpacing.ExtraLarge), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = EviloLayout.PageStateMaxWidth).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(EviloSpacing.Large)) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(icon, null, Modifier.padding(EviloSpacing.Large).size(EviloLayout.IconSize),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center)
            }
            action()
        }
    }
}

@Composable
internal fun EviloSettingContent(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth().padding(EviloSpacing.Large),
        horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Large), verticalAlignment = Alignment.CenterVertically) {
        EviloAnimatedIcon(icon, null, Modifier.size(EviloLayout.IconSize), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(EviloSpacing.ExtraSmall)) {
            EviloAnimatedText(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailingContent?.invoke()
    }
}

@Composable
internal fun EviloSettingsGroup(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(EviloLayout.BorderWidth, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth()) {
            Text(title, Modifier.padding(start = EviloSpacing.Large, end = EviloSpacing.Large, top = EviloSpacing.Large),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}
