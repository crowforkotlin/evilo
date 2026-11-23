package crow.evilo.feature.settings

import androidx.compose.runtime.Composable
import crow.evilo.app.resources.*
import crow.evilo.feature.browse.PluginHomeState
import crow.evilo.feature.browse.SettingsSection
import crow.evilo.feature.browse.mediaKindLabel
import crow.evilo.font.FontCatalog
import crow.evilo.plugin.api.HostDescriptor
import crow.evilo.ui.platformSupportsDynamicColors
import org.jetbrains.compose.resources.stringResource

/** Stable navigation IDs, with displayed titles and descriptions resolved in the current locale. */
internal data class SettingsSearchItem(
    val itemId: String,
    val section: SettingsSection,
    val lazyKey: String,
    val title: String,
    val description: String,
    val terms: List<String> = emptyList(),
) {
    fun matches(query: String): Boolean {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val text = (listOf(title, description) + terms).joinToString(" ").lowercase()
        return words.isNotEmpty() && words.all { it in text }
    }
}

@Composable
internal fun settingsSearchIndex(state: PluginHomeState, host: HostDescriptor): List<SettingsSearchItem> = listOf(
    SettingsSearchItem("browse.merge", SettingsSection.BROWSE, "browse.display", stringResource(Res.string.settings_merge_duplicates), stringResource(Res.string.settings_merge_duplicates_description)),
    SettingsSearchItem("browse.nsfw", SettingsSection.BROWSE, "browse.content", stringResource(Res.string.more_show_nsfw), stringResource(Res.string.more_nsfw_description)),
    SettingsSearchItem("browse.kind", SettingsSection.BROWSE, "browse.content", stringResource(Res.string.home_select_kind), mediaKindLabel(state.catalog.selectedKind),
        crow.evilo.model.MediaKind.entries.map { mediaKindLabel(it) }),
    SettingsSearchItem("plugins.sources", SettingsSection.PLUGINS, "plugins.manage", stringResource(Res.string.home_manage_sources), stringResource(Res.string.more_source_count, state.catalog.subscriptions.count { it.enabled })),
    SettingsSearchItem("plugins.installed", SettingsSection.PLUGINS, "plugins.manage", stringResource(Res.string.browse_manage_installed), stringResource(Res.string.settings_installations_description, state.catalog.installed.size)),
    SettingsSearchItem("plugins.updates", SettingsSection.PLUGINS, "plugins.updates", stringResource(Res.string.source_check_all), stringResource(Res.string.settings_updates_description)),
    SettingsSearchItem("images.formats", SettingsSection.IMAGES, "images", stringResource(Res.string.settings_image_formats), stringResource(Res.string.settings_image_formats_description)),
    SettingsSearchItem("images.limits", SettingsSection.IMAGES, "images", stringResource(Res.string.settings_image_limits), stringResource(Res.string.settings_image_limits_description)),
    SettingsSearchItem("images.retry", SettingsSection.IMAGES, "images", stringResource(Res.string.settings_image_retry), stringResource(Res.string.settings_image_retry_description)),
    SettingsSearchItem("images.details", SettingsSection.IMAGES, "images", stringResource(Res.string.settings_image_details), stringResource(Res.string.settings_image_details_description)),
    SettingsSearchItem("appearance.mode", SettingsSection.APPEARANCE, "appearance.theming", stringResource(Res.string.appearance_mode), "", listOf(stringResource(Res.string.appearance_mode_system), stringResource(Res.string.appearance_mode_light), stringResource(Res.string.appearance_mode_dark))),
    SettingsSearchItem("appearance.presets", SettingsSection.APPEARANCE, "appearance.theming", stringResource(Res.string.appearance_presets), "", listOf(
        stringResource(Res.string.appearance_preset_teal), stringResource(Res.string.appearance_preset_green_apple), stringResource(Res.string.appearance_preset_lavender),
        stringResource(Res.string.appearance_preset_midnight_dusk), stringResource(Res.string.appearance_preset_monochrome), stringResource(Res.string.appearance_preset_dynamic),
        stringResource(Res.string.appearance_preset_custom), stringResource(if (platformSupportsDynamicColors()) Res.string.appearance_dynamic_description else Res.string.appearance_dynamic_fallback))),
    SettingsSearchItem("appearance.custom_colors", SettingsSection.APPEARANCE, "appearance.theming", stringResource(Res.string.appearance_custom_colors), stringResource(Res.string.appearance_custom_hint), listOf(
        stringResource(Res.string.appearance_primary), stringResource(Res.string.appearance_secondary), stringResource(Res.string.appearance_tertiary),
        stringResource(Res.string.appearance_hue), stringResource(Res.string.appearance_saturation), stringResource(Res.string.appearance_brightness), stringResource(Res.string.appearance_apply_custom))),
    SettingsSearchItem("appearance.page_transition", SettingsSection.APPEARANCE, "appearance.page_transition", stringResource(Res.string.motion_page_title), stringResource(Res.string.motion_page_description), listOf(
        stringResource(Res.string.motion_page_slide), stringResource(Res.string.motion_page_fade), stringResource(Res.string.motion_page_slide_fade))),
    SettingsSearchItem("appearance.fonts", SettingsSection.APPEARANCE, "appearance.fonts", stringResource(Res.string.appearance_fonts_title), stringResource(Res.string.appearance_fonts_description)),
    SettingsSearchItem("security.signatures", SettingsSection.SECURITY, "security", stringResource(Res.string.settings_signature_authority), stringResource(Res.string.settings_signature_authority_description)),
    SettingsSearchItem("security.http", SettingsSection.SECURITY, "security", stringResource(Res.string.source_http_consent), stringResource(Res.string.settings_http_description)),
    SettingsSearchItem("security.loading", SettingsSection.SECURITY, "security", stringResource(Res.string.settings_signed_loading), stringResource(Res.string.settings_signed_loading_description)),
    SettingsSearchItem("security.safety", SettingsSection.SECURITY, "security.safety", settingsSectionTitle(SettingsSection.SECURITY), stringResource(Res.string.plugin_safety)),
    SettingsSearchItem("security.scope", SettingsSection.SECURITY, "security.scope", settingsSectionTitle(SettingsSection.SECURITY), stringResource(Res.string.more_reader_scope)),
    SettingsSearchItem("about.version", SettingsSection.ABOUT, "about", stringResource(Res.string.app_name), stringResource(Res.string.more_about, host.appVersion, host.protocolMajor, host.protocolMinor)),
    SettingsSearchItem("about.project", SettingsSection.ABOUT, "about", stringResource(Res.string.settings_project), "github.com/crowforkotlin/evilo"),
    SettingsSearchItem("about.licenses", SettingsSection.ABOUT, "about.licenses", stringResource(Res.string.settings_licenses), stringResource(Res.string.settings_license_description)),
    SettingsSearchItem("about.font_license", SettingsSection.ABOUT, "about.licenses", stringResource(Res.string.settings_font_license), stringResource(Res.string.settings_license_description)),
    SettingsSearchItem("fonts.application", SettingsSection.FONTS, "fonts", stringResource(Res.string.more_font), stringResource(Res.string.more_font_description)),
    SettingsSearchItem("fonts.source", SettingsSection.FONTS, "fonts", stringResource(Res.string.font_source), stringResource(Res.string.font_network_note)),
) + FontCatalog.fonts.map { font ->
    SettingsSearchItem("font.${font.id}", SettingsSection.FONTS, "fonts", if (font.isSystem) stringResource(Res.string.font_system_default) else font.name,
        stringResource(when (font.id) {
            FontCatalog.SYSTEM_ID -> Res.string.font_system_description
            "hanchan-half-round" -> Res.string.font_half_description
            "hanchan-full-round" -> Res.string.font_full_description
            else -> Res.string.font_wenkai_description
        }), listOf(font.author, stringResource(Res.string.font_apply), stringResource(Res.string.font_download)))
}
