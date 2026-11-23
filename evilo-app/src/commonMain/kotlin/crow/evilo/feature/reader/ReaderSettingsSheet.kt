package crow.evilo.feature.reader

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import crow.evilo.app.resources.*
import crow.evilo.ui.EviloIcons
import crow.evilo.ui.EviloLayout
import crow.evilo.ui.EviloMotion
import crow.evilo.ui.EviloSpacing
import crow.evilo.ui.LocalEviloDarkTheme
import crow.evilo.ui.eviloSheetProperties
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ReaderSettingsSheet(state: ReaderSettingsState, hasImages: Boolean, hasText: Boolean,
    onIntent: (ReaderSettingsIntent) -> Unit, onDismiss: () -> Unit) {
    MaterialTheme(motionScheme = EviloMotion.SheetScheme) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = EviloLayout.SheetMaxWidth, containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        properties = eviloSheetProperties(LocalEviloDarkTheme.current)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(EviloSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(EviloSpacing.Large)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                Icon(EviloIcons.Settings, null, tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(Res.string.reader_settings), style = MaterialTheme.typography.titleLarge)
            }
            Text(stringResource(Res.string.reader_settings_scope), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (state.storageError) {
                Text(stringResource(Res.string.reader_settings_storage_error), color = MaterialTheme.colorScheme.error)
                state.error?.let { error -> SelectionContainer { Text(error, style = MaterialTheme.typography.bodySmall) } }
                TextButton(onClick = { onIntent(ReaderSettingsIntent.Reload) }) { Text(stringResource(Res.string.source_retry)) }
            }
            val enabled = state.initialized && !state.saving && !state.storageError
            val settings = state.settings
            ReaderSettingsGroup(Res.string.reader_group_reading) {
                ReaderChoices(Res.string.reader_layout, settings.layout, enabled,
                    listOf(ReaderLayout.CONTINUOUS to Res.string.reader_continuous, ReaderLayout.PAGED to Res.string.reader_paged)) {
                    onIntent(ReaderSettingsIntent.Layout(it))
                }
                ReaderChoices(Res.string.reader_direction, settings.direction, enabled,
                    listOf(ReaderDirection.VERTICAL to Res.string.reader_vertical,
                        ReaderDirection.LEFT_TO_RIGHT to Res.string.reader_ltr, ReaderDirection.RIGHT_TO_LEFT to Res.string.reader_rtl)) {
                    onIntent(ReaderSettingsIntent.Direction(it))
                }
                if (hasImages) ReaderChoices(Res.string.reader_fit, settings.fit, enabled,
                    listOf(ReaderFit.PAGE to Res.string.reader_fit_page, ReaderFit.WIDTH to Res.string.reader_fit_width)) {
                    onIntent(ReaderSettingsIntent.Fit(it))
                }
            }
            ReaderSettingsGroup(Res.string.reader_group_display) {
                ReaderChoices(Res.string.reader_background, settings.background, enabled,
                    listOf(ReaderBackground.THEME to Res.string.reader_theme, ReaderBackground.LIGHT to Res.string.reader_light,
                        ReaderBackground.DARK to Res.string.reader_dark)) { onIntent(ReaderSettingsIntent.Background(it)) }
                Row(Modifier.fillMaxWidth().toggleable(value = settings.showPageIndicator, enabled = enabled,
                    role = Role.Switch, onValueChange = { onIntent(ReaderSettingsIntent.PageIndicator(it)) }),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(Res.string.reader_page_indicator), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = settings.showPageIndicator, enabled = enabled, onCheckedChange = null)
                }
            }
            if (hasText) ReaderSettingsGroup(Res.string.reader_group_text) {
                ReaderSlider(Res.string.reader_text_size, settings.textSizeSp, 14f..32f, enabled) { onIntent(ReaderSettingsIntent.TextSize(it)) }
                ReaderSlider(Res.string.reader_text_line_height, settings.textLineHeightPercent, 120f..200f, enabled) {
                    onIntent(ReaderSettingsIntent.TextLineHeight(it))
                }
                ReaderSlider(Res.string.reader_text_margin, settings.textMarginDp, 8f..48f, enabled) { onIntent(ReaderSettingsIntent.TextMargin(it)) }
                Text(stringResource(Res.string.reader_text_font_hint), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    }
}

@Composable
private fun ReaderSettingsGroup(title: StringResource, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(EviloSpacing.Large), verticalArrangement = Arrangement.spacedBy(EviloSpacing.Medium)) { content() }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ReaderChoices(title: StringResource, selected: T, enabled: Boolean, choices: List<Pair<T, StringResource>>, onSelect: (T) -> Unit) {
    Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
        choices.forEach { (value, label) ->
            FilterChip(selected = selected == value, enabled = enabled, onClick = { onSelect(value) },
                label = { Text(stringResource(label)) }, leadingIcon = if (selected == value) ({ Icon(EviloIcons.Check, null) }) else null)
        }
    }
}

@Composable
private fun ReaderSlider(title: StringResource, value: Int, range: ClosedFloatingPointRange<Float>, enabled: Boolean, onCommit: (Int) -> Unit) {
    var pending by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(pending.toInt().toString(), style = MaterialTheme.typography.labelMedium)
    }
    Slider(value = pending, onValueChange = { pending = it }, onValueChangeFinished = { onCommit(pending.toInt()) },
        valueRange = range, enabled = enabled)
}
