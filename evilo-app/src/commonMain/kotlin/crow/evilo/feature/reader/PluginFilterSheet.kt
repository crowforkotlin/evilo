package crow.evilo.feature.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import crow.evilo.app.currentFontLanguageTags
import crow.evilo.app.resources.*
import crow.evilo.model.MediaItem
import crow.evilo.plugin.api.PluginAccessActionKind
import crow.evilo.plugin.api.PluginConfiguration
import crow.evilo.plugin.api.PluginFilterControl
import crow.evilo.plugin.api.PluginFilterScope
import crow.evilo.plugin.api.PluginFilterValue
import crow.evilo.plugin.api.PluginLabel
import crow.evilo.plugin.api.isPluginFilterEnabled
import crow.evilo.plugin.api.resolvePluginFilters
import crow.evilo.ui.EviloLayout
import crow.evilo.ui.EviloMotion
import crow.evilo.ui.EviloSpacing
import crow.evilo.ui.LocalEviloDarkTheme
import crow.evilo.ui.LocalEviloPageActive
import crow.evilo.ui.eviloSheetProperties
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.round

@Composable
internal fun PluginLabel.text(): String {
    val tags = currentFontLanguageTags()
    return tags.firstNotNullOfOrNull { tag -> localized.entries.firstOrNull { it.key.equals(tag, true) }?.value }
        ?: tags.firstNotNullOfOrNull { tag -> localized.entries.firstOrNull {
            it.key.substringBefore('-').equals(tag.substringBefore('-'), true)
        }?.value } ?: fallback
}

/** Incomplete required values are allowed while editing; strict validation belongs to Apply. */
internal fun pluginFilterDraftValues(configuration: PluginConfiguration,
    values: Map<String, PluginFilterValue>): Map<String, PluginFilterValue> =
    configuration.groups.flatMap { it.fields }.filter { it.control != PluginFilterControl.UNKNOWN &&
        (it.scope != PluginFilterScope.LOCAL || it.localMetadataKey != null) }
        .mapNotNull { field -> (values[field.id] ?: field.defaultValue)?.let { field.id to it } }.toMap()

/** A source-only Reset must not modify hidden local filter values. */
internal fun pluginProviderFilterReset(configuration: PluginConfiguration,
    draft: Map<String, PluginFilterValue>): Map<String, PluginFilterValue> {
    val fields = configuration.groups.flatMap { it.fields }
    val providerIds = fields.filter { it.scope == PluginFilterScope.PROVIDER }.map { it.id }.toSet()
    return draft.filterKeys { it !in providerIds } +
        pluginFilterDraftValues(configuration, emptyMap()).filterKeys { it in providerIds }
}

/** Evaluate dependencies in declaration order so disabled parents cannot enable grandchildren. */
internal fun pluginFilterActiveDraft(configuration: PluginConfiguration,
    draft: Map<String, PluginFilterValue>): Map<String, PluginFilterValue> {
    val active = linkedMapOf<String, PluginFilterValue>()
    configuration.groups.flatMap { it.fields }.forEach { field ->
        if (field.control != PluginFilterControl.UNKNOWN &&
            (field.scope != PluginFilterScope.LOCAL || field.localMetadataKey != null) && isPluginFilterEnabled(field, active)) {
            draft[field.id]?.let { active[field.id] = it }
        }
    }
    return active
}

/** Plugin-local fields compare explicit returned metadata; no provider requests are implied. */
internal fun pluginLocalProjection(items: List<MediaItem>, configuration: PluginConfiguration,
    values: Map<String, PluginFilterValue>): List<MediaItem> {
    val fields = configuration.groups.flatMap { it.fields }.filter { it.scope == PluginFilterScope.LOCAL }
    return items.filter { item -> fields.all { field ->
        val value = values[field.id] ?: return@all true
        val key = field.localMetadataKey ?: return@all true
        val metadata = item.extensions[key]
        when (field.control) {
            PluginFilterControl.CHOICE -> value.choiceIds.isEmpty() || metadata in value.choiceIds
            PluginFilterControl.TEXT -> value.text.isNullOrBlank() || metadata?.contains(value.text.orEmpty(), true) == true
            PluginFilterControl.TOGGLE -> value.toggle == null || metadata?.toBooleanStrictOrNull() == value.toggle
            PluginFilterControl.RANGE -> value.number == null || metadata?.toDoubleOrNull() == value.number
            PluginFilterControl.UNKNOWN -> true
        }
    } }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun PluginFilterSheet(configuration: PluginConfiguration, committed: Map<String, PluginFilterValue>,
    sort: MediaCatalogSort, author: String, keyword: String,
    onApply: (MediaCatalogSort, String, String, Map<String, PluginFilterValue>) -> Unit,
    onCredential: (String, String, String) -> Unit, onDismiss: () -> Unit,
    authorizedRequirements: Set<String> = emptySet(), onRevoke: (String) -> Unit = {},
    onRetryAccess: () -> Unit = {}, accessOnly: Boolean = false, providerOnly: Boolean = false) {
    var draft by remember(configuration, committed) { mutableStateOf(pluginFilterDraftValues(configuration, committed)) }
    var draftSort by remember { mutableStateOf(sort) }
    var draftAuthor by remember { mutableStateOf(author) }
    var draftKeyword by remember { mutableStateOf(keyword) }
    var error by remember { mutableStateOf<String?>(null) }
    var closing by remember { mutableStateOf(false) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val pageActive = LocalEviloPageActive.current
    val latestPageActive by rememberUpdatedState(pageActive)
    val enabled = pageActive && !closing
    val activeDraft = remember(configuration, draft) { pluginFilterActiveDraft(configuration, draft) }
    val accessError = stringResource(Res.string.plan_access_error)
    val filterError = stringResource(Res.string.plan_filter_error)
    val cancel: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                try { sheet.hide(); if (!sheet.isVisible) onDismiss() }
                finally { closing = false }
            }
        }
    }
    MaterialTheme(motionScheme = EviloMotion.SheetScheme) {
        ModalBottomSheet(onDismissRequest = { if (!closing) onDismiss() }, sheetState = sheet,
            sheetMaxWidth = EviloLayout.SheetMaxWidth, sheetGesturesEnabled = !closing,
            properties = eviloSheetProperties(LocalEviloDarkTheme.current, dismissOnBack = !closing, dismissOnOutside = !closing),
            containerColor = crow.evilo.ui.EviloSheetAppearance.containerColor,
            contentColor = crow.evilo.ui.EviloSheetAppearance.contentColor,
            scrimColor = crow.evilo.ui.EviloSheetAppearance.scrimColor,
            dragHandle = { crow.evilo.ui.EviloSheetAppearance.DragHandle() },
            tonalElevation = crow.evilo.ui.EviloElevation.Flat) {
            Column(Modifier.fillMaxWidth()) {
                Text(stringResource(if (providerOnly) Res.string.media_detail_provider_filters else Res.string.media_catalog_filter),
                    Modifier.padding(horizontal = EviloSpacing.Large),
                    style = MaterialTheme.typography.titleLarge)
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(EviloSpacing.Large),
                    verticalArrangement = Arrangement.spacedBy(EviloSpacing.Medium)) {
                    if (!accessOnly) {
                    if (!providerOnly) {
                    Text(stringResource(Res.string.plan_filter_local), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                        MediaCatalogSort.entries.forEach { option -> FilterChip(option == draftSort,
                            onClick = { draftSort = option }, enabled = enabled,
                            label = { Text(stringResource(when (option) {
                                MediaCatalogSort.SOURCE -> Res.string.media_catalog_sort_source
                                MediaCatalogSort.TITLE_ASCENDING -> Res.string.media_catalog_sort_title_ascending
                                MediaCatalogSort.TITLE_DESCENDING -> Res.string.media_catalog_sort_title_descending
                            })) }) }
                    }
                    OutlinedTextField(draftAuthor, { draftAuthor = it.take(200) }, Modifier.fillMaxWidth(), enabled = enabled,
                        label = { Text(stringResource(Res.string.media_catalog_author)) }, singleLine = true)
                    OutlinedTextField(draftKeyword, { draftKeyword = it.take(200) }, Modifier.fillMaxWidth(), enabled = enabled,
                        label = { Text(stringResource(Res.string.media_catalog_keyword)) }, singleLine = true)
                    }
                    configuration.groups.forEach { group ->
                        val fields = group.fields.filter { it.control != PluginFilterControl.UNKNOWN &&
                            (if (providerOnly) it.scope == PluginFilterScope.PROVIDER
                             else it.scope != PluginFilterScope.LOCAL || it.localMetadataKey != null) }
                        if (fields.isEmpty()) return@forEach
                        HorizontalDivider()
                        Text(group.label.text(), style = MaterialTheme.typography.titleSmall)
                        group.help?.let { Text(it.text(), style = MaterialTheme.typography.bodySmall) }
                        fields.forEach { field ->
                            val fieldEnabled = enabled && isPluginFilterEnabled(field, activeDraft)
                            val value = draft[field.id] ?: field.defaultValue ?: PluginFilterValue()
                            Text(field.label.text(), style = MaterialTheme.typography.labelLarge)
                            Text(stringResource(if (field.scope == PluginFilterScope.LOCAL) Res.string.plan_filter_local
                                else Res.string.plan_filter_provider), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            field.help?.let { Text(it.text(), style = MaterialTheme.typography.bodySmall) }
                            if (!fieldEnabled && enabled) Text(stringResource(Res.string.plan_filter_dependency),
                                style = MaterialTheme.typography.bodySmall)
                            fun update(next: PluginFilterValue) { draft = draft + (field.id to next); error = null }
                            if (!field.required && field.defaultValue == null) {
                                if (field.id !in draft) Text(stringResource(Res.string.plan_filter_unset), style = MaterialTheme.typography.bodySmall)
                                else TextButton(enabled = fieldEnabled, onClick = { draft = draft - field.id; error = null }) {
                                    Text(stringResource(Res.string.plan_filter_clear))
                                }
                            }
                            when (field.control) {
                                PluginFilterControl.CHOICE -> FlowRow(horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                                    field.options.forEach { option -> FilterChip(option.id in value.choiceIds,
                                        enabled = fieldEnabled, onClick = {
                                            val ids = if (field.multiple) {
                                                if (option.id in value.choiceIds) value.choiceIds - option.id else value.choiceIds + option.id
                                            } else if (option.id in value.choiceIds && !field.required) emptyList() else listOf(option.id)
                                            update(PluginFilterValue(choiceIds = ids))
                                        }, label = { Text(option.label.text()) }) }
                                }
                                PluginFilterControl.TOGGLE -> Switch(value.toggle ?: false, enabled = fieldEnabled,
                                    onCheckedChange = { update(PluginFilterValue(toggle = it)) })
                                PluginFilterControl.RANGE -> {
                                    val number = value.number ?: field.min
                                    Text(number.toString(), style = MaterialTheme.typography.bodySmall)
                                    if (field.min < field.max) Slider(number.toFloat(), enabled = fieldEnabled,
                                        valueRange = field.min.toFloat()..field.max.toFloat(), onValueChange = { raw ->
                                            update(PluginFilterValue(number = field.min + round((raw - field.min) / field.step)
                                                .coerceIn(0.0, kotlin.math.floor((field.max - field.min) / field.step)) * field.step))
                                        })
                                }
                                PluginFilterControl.TEXT -> OutlinedTextField(value.text.orEmpty(),
                                    { update(PluginFilterValue(text = it.take(field.maxLength))) }, Modifier.fillMaxWidth(),
                                    singleLine = true, enabled = fieldEnabled)
                                PluginFilterControl.UNKNOWN -> Unit
                            }
                        }
                    }
                    }
                    if (configuration.access.isNotEmpty()) {
                        HorizontalDivider()
                        Text(stringResource(Res.string.plan_filter_access), style = MaterialTheme.typography.titleSmall)
                        configuration.access.forEach { requirement ->
                            Text(requirement.label.text(), style = MaterialTheme.typography.labelLarge)
                            val action = configuration.actions.firstOrNull { it.id == requirement.actionId }
                            if (action?.kind == PluginAccessActionKind.SESSION_TOKEN) {
                                var account by remember(action.id) { mutableStateOf("") }
                                var secret by remember(action.id) { mutableStateOf("") }
                                action.help?.let { Text(it.text(), style = MaterialTheme.typography.bodySmall) }
                                Text(stringResource(Res.string.plan_access_session_only), style = MaterialTheme.typography.bodySmall)
                                action.grants.forEach { grant -> Text("${grant.origin}${grant.pathPrefix} · ${grant.methods.joinToString()} · ${grant.headerName}",
                                    style = MaterialTheme.typography.bodySmall) }
                                OutlinedTextField(account, { account = it.take(128) }, Modifier.fillMaxWidth(), enabled = enabled,
                                    label = { Text(stringResource(Res.string.plan_access_account)) }, singleLine = true)
                                OutlinedTextField(secret, { secret = it.take(4096) }, Modifier.fillMaxWidth(), enabled = enabled,
                                    label = { Text(stringResource(Res.string.plan_access_token)) }, singleLine = true,
                                    visualTransformation = PasswordVisualTransformation())
                                if (requirement.id in authorizedRequirements) {
                                    Text(stringResource(Res.string.plan_access_granted), style = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                                        TextButton(enabled = enabled, onClick = { onRevoke(requirement.id); secret = ""; account = "" }) {
                                            Text(stringResource(Res.string.plan_access_revoke))
                                        }
                                        TextButton(enabled = enabled, onClick = {
                                            closing = true
                                            scope.launch {
                                                try {
                                                    sheet.hide()
                                                    if (!sheet.isVisible && latestPageActive) { onDismiss(); onRetryAccess() }
                                                } finally { closing = false }
                                            }
                                        }) { Text(stringResource(Res.string.source_retry)) }
                                    }
                                }
                                TextButton(enabled = enabled && account.isNotBlank() && secret.isNotBlank(), onClick = {
                                    try { onCredential(action.id, account, secret); secret = ""; account = ""; error = null }
                                    catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                                    catch (_: Exception) { secret = ""; error = accessError }
                                }) { Text(action.label.text()) }
                            } else Text(stringResource(Res.string.plan_access_unsupported), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
                HorizontalDivider()
                Row(Modifier.fillMaxWidth().padding(EviloSpacing.Large), horizontalArrangement = Arrangement.spacedBy(EviloSpacing.Small)) {
                    if (!accessOnly) TextButton(onClick = {
                        draft = if (providerOnly) pluginProviderFilterReset(configuration, draft)
                            else pluginFilterDraftValues(configuration, emptyMap())
                        if (!providerOnly) { draftSort = MediaCatalogSort.SOURCE; draftAuthor = ""; draftKeyword = "" }
                        error = null
                    }, enabled = enabled) { Text(stringResource(Res.string.media_catalog_reset)) }
                    TextButton(onClick = cancel, enabled = enabled) { Text(stringResource(Res.string.plan_cancel)) }
                    if (!accessOnly) Button(enabled = enabled, modifier = Modifier.weight(1f), onClick = {
                        try {
                            val resolved = resolvePluginFilters(configuration, activeDraft)
                            val submittedSort = draftSort
                            val submittedAuthor = draftAuthor
                            val submittedKeyword = draftKeyword
                            closing = true
                            scope.launch {
                                try {
                                    sheet.hide()
                                    if (sheet.isVisible || !latestPageActive) { closing = false; return@launch }
                                    onApply(submittedSort, submittedAuthor, submittedKeyword, resolved)
                                    onDismiss()
                                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                    closing = false
                                    throw cancelled
                                } catch (_: Exception) {
                                    closing = false; error = filterError
                                    sheet.show()
                                }
                            }
                        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                        catch (_: Exception) { error = filterError }
                    }) { Text(stringResource(Res.string.media_catalog_apply)) }
                }
            }
        }
    }
}
