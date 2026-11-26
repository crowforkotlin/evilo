package crow.evilo.network.ktor

import io.ktor.http.Url

/** Only measured bytes; an absent or encoded Content-Length remains indeterminate. */
data class HttpTransferProgress(val receivedBytes: Long = 0, val totalBytes: Long? = null)

enum class FontDownloadOperation { MANIFEST, LOCK, MANIFEST_SIGNATURE, LOCK_SIGNATURE, FILE }
enum class FontDownloadRule { URL_POLICY, REDIRECT_LIMIT, MISSING_LOCATION, HTTP_STATUS, RESPONSE_LIMIT, TIMEOUT, NETWORK }

/** Never retain the URL, redirect Location, query, header values or transport exception message. */
class FontDownloadException(
    val operation: FontDownloadOperation,
    val hop: Int,
    val origin: String?,
    val rule: FontDownloadRule,
    val statusCode: Int? = null,
    val timeoutMillis: Long? = null,
) : IllegalArgumentException(buildString {
    append("Font ${operation.name.lowercase()} failed at hop $hop: ${rule.name.lowercase()} (${origin ?: "unknown origin"}).")
    statusCode?.let { append(" HTTP $it.") }
    timeoutMillis?.let { append(" Timeout: $it ms.") }
    append(" Retry; the previous font and catalog are retained.")
})

fun redactedHttpOrigin(value: String): String? = runCatching {
    val url = Url(value)
    if (url.protocol.name !in setOf("https", "http") || url.host.isBlank() ||
        url.host.length > 253 || url.host.any { !(it.isLetterOrDigit() || it in ".-:[]") }) null
    else "${url.protocol.name}://${url.host.lowercase()}:${url.port}"
}.getOrNull()
