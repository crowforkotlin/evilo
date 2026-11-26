package crow.evilo.network.ktor

import io.ktor.http.URLBuilder
import io.ktor.http.Url
import io.ktor.http.takeFrom

/** Resolve one host-owned asset redirect without inheriting a signed query from the previous hop.
 * Ktor's takeFrom(String) appends parameters to an existing builder; it is not URI.resolve.
 * Authorization remains a separate mandatory check of the resolved destination before any I/O.
 */
internal fun resolveApprovedAssetRedirect(current: String, location: String): String {
    require(location.isNotEmpty() && location.length <= 4096 &&
        location.none { it <= ' ' || it == '\u007f' || it == '\\' || it == '#' }) {
        "The asset redirect destination is invalid."
    }
    // An absolute Location replaces every component. Never seed it with the old query/token.
    if (Regex("^[A-Za-z][A-Za-z0-9+.-]*:").containsMatchIn(location)) return location
    val base = Url(current)
    if (location.startsWith("//")) return "${base.protocol.name}:$location"
    val builder = URLBuilder(base)
    builder.encodedParameters.clear()
    builder.trailingQuery = false
    builder.encodedFragment = ""
    builder.takeFrom(location)
    // Resolve literal dot segments in a relative HTTP Location before the normal URL policy runs.
    // Encoded traversal is not normalized and remains rejected by PluginUrlPolicy.
    val segments = mutableListOf<String>()
    builder.encodedPathSegments.forEach { segment ->
        when (segment) {
            "." -> Unit
            ".." -> if (segments.size > 1) segments.removeAt(segments.lastIndex)
            else -> segments += segment
        }
    }
    if (location.substringBefore('?').endsWith("/.") || location.substringBefore('?').endsWith("/..")) segments += ""
    builder.encodedPathSegments = segments
    return builder.buildString()
}
