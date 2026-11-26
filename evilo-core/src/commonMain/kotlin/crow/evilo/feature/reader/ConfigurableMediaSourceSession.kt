package crow.evilo.feature.reader

import crow.evilo.plugin.api.PluginConfiguration
import crow.evilo.plugin.api.PluginCredentialReference

/** Explicitly session-only: no secure persistence adapter is advertised on any platform. */
interface ConfigurableMediaSourceSession : MediaSourceSession {
    val configuration: PluginConfiguration
    fun grantCredential(actionId: String, accountId: String, secret: String): PluginCredentialReference
    fun revokeCredential(reference: PluginCredentialReference)
}

val MediaSourceSession.pluginConfiguration: PluginConfiguration
    get() = (this as? ConfigurableMediaSourceSession)?.configuration ?: PluginConfiguration()
