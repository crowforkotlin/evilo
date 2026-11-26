@file:OptIn(kotlin.uuid.ExperimentalUuidApi::class)

package crow.evilo.plugin.runtime

import crow.evilo.network.ktor.PluginUrlPolicy
import crow.evilo.plugin.api.PluginAccessAction
import crow.evilo.plugin.api.PluginAccessActionKind
import crow.evilo.plugin.api.PluginConfiguration
import crow.evilo.plugin.api.PluginCredentialReference
import crow.evilo.plugin.api.SourceRequest
import crow.evilo.storage.StoreLock
import kotlin.uuid.Uuid

/** Private to one verified publisher/plugin session. Never writes to normal plugin KV. */
class PluginSessionCredentials(val publisherPluginKey: String, val pluginId: String) {
    private class Entry(val accountId: String, val action: PluginAccessAction, val secret: String) {
        override fun toString(): String = "SessionCredential(redacted)"
    }
    private val lock = StoreLock()
    private val entries = mutableMapOf<String, Entry>()
    private var configuration: PluginConfiguration? = null
    private var closed = false

    fun bind(configuration: PluginConfiguration) = lock.withLock {
        check(!closed && this.configuration == null) { "Credential session cannot be rebound." }
        crow.evilo.plugin.api.validateConfiguration(configuration)
        this.configuration = configuration
    }

    /** User approval supplies a token directly; this does not implement a provider login. */
    fun grant(actionId: String, accountId: String, secret: String): PluginCredentialReference = lock.withLock {
        check(!closed) { "Credential session is closed." }
        val action = requireNotNull(configuration?.actions?.singleOrNull { it.id == actionId }) { "Unknown credential action." }
        require(action.kind == PluginAccessActionKind.SESSION_TOKEN) { "This provider action is unsupported." }
        require(accountId.isNotBlank() && accountId.length <= 128 && accountId.none { it < ' ' || it == '\u007f' }) { "Invalid account identifier." }
        require(secret.isNotBlank() && secret.length <= 2048 && secret.all { it in ' '..'~' }) { "Invalid session token." }
        val replacing = entries.values.any { it.accountId == accountId && it.action.requirementId == action.requirementId }
        require(entries.size < 16 || replacing) { "Too many session credentials." }
        action.grants.forEach { grant -> PluginUrlPolicy.check(grant.origin + grant.pathPrefix) }
        // Replace only this requirement/account. Other accounts and sessions are unaffected.
        entries.entries.removeAll { it.value.accountId == accountId && it.value.action.requirementId == action.requirementId }
        val reference = PluginCredentialReference(Uuid.random().toString())
        entries[reference.value] = Entry(accountId, action, secret)
        reference
    }

    fun revoke(reference: PluginCredentialReference) = lock.withLock { entries.remove(reference.value); Unit }

    fun validateReferences(references: Map<String, PluginCredentialReference>) = lock.withLock {
        check(!closed) { "Credential session is closed." }
        require(references.size <= 16 && references.all { (requirementId, reference) ->
            entries[reference.value]?.action?.requirementId == requirementId
        }) { "Missing, expired, or foreign session credential reference." }
    }

    fun mediate(request: SourceRequest, references: Map<String, PluginCredentialReference>): SourceRequest = lock.withLock {
        check(!closed) { "Credential session is closed." }
        val requirementId = request.accessRequirementId ?: return@withLock request
        val reference = requireNotNull(references[requirementId]) { "This request needs a session credential." }
        val entry = requireNotNull(entries[reference.value]) { "Session credential is missing or expired." }
        require(entry.action.requirementId == requirementId) { "Credential belongs to another requirement." }
        val url = PluginUrlPolicy.check(request.url)
        val grants = entry.action.grants.filter { grant ->
            val origin = PluginUrlPolicy.check(grant.origin + "/")
            PluginUrlPolicy.origin(url) == PluginUrlPolicy.origin(origin) && request.method in grant.methods &&
                url.encodedPath.startsWith(grant.pathPrefix)
        }
        require(grants.isNotEmpty()) { "Credential destination, method, or path was not granted." }
        val grant = grants.first()
        require(grants.all { it.headerName.equals(grant.headerName, true) && it.valuePrefix == grant.valuePrefix }) { "Ambiguous credential grants." }
        require(request.headers.keys.none { it.equals(grant.headerName, true) }) { "Plugin cannot replace a host credential header." }
        request.copy(headers = request.headers + (grant.headerName to grant.valuePrefix + entry.secret), accessRequirementId = null)
    }

    /** Do not forward provider echoes of host secrets into guest result/context/KV channels. */
    fun requireNoSecretEcho(body: String, headers: Map<String, String>) = lock.withLock {
        val values = listOf(body) + headers.values
        require(entries.values.none { entry ->
            val escaped = crow.evilo.plugin.api.PluginJson.encodeToString(entry.secret).removeSurrounding("\"")
            values.any { it.contains(entry.secret) || it.contains(escaped) }
        }) {
            "Provider response contains a session credential and cannot be forwarded."
        }
    }

    fun close() = lock.withLock { closed = true; entries.clear(); configuration = null }
}
