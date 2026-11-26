package crow.evilo.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.intl.Locale

/**
 * Tags used to pick font names/descriptions from the shared fonts.json.
 *
 * Ordered from most specific to least: language-script-region, language-script, language,
 * then the manifest's simplified-Chinese and English fallbacks. Region is included first so
 * zh-TW can prefer zh-Hant when a manifest publishes it.
 */
@Composable
internal fun currentFontLanguageTags(): List<String> {
    val locale = Locale.current
    val language = locale.language.lowercase()
    val script = locale.script
    val region = locale.region
    val tags = mutableListOf<String>()
    if (language == "zh") {
        // Region/script decides Simplified vs Traditional; language-only fallback would
        // otherwise always hit whichever entry the manifest lists first.
        val hant = script.equals("Hant", ignoreCase = true) || region in setOf("TW", "HK", "MO")
        tags += if (hant) "zh-Hant" else "zh-Hans"
        tags += if (hant) "zh-Hans" else "zh-Hant"
    } else {
        if (language.isNotEmpty()) {
            if (script.isNotEmpty() && region.isNotEmpty()) tags += "$language-$script-$region"
            if (script.isNotEmpty()) tags += "$language-$script"
            tags += language
        }
        tags += "zh-Hans"
        tags += "zh-Hant"
    }
    tags += "en"
    return tags.distinct()
}
