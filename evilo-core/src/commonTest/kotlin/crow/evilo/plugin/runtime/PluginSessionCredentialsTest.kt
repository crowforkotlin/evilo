package crow.evilo.plugin.runtime

import crow.evilo.plugin.api.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class PluginSessionCredentialsTest {
    private val configuration = PluginConfiguration(
        access = listOf(PluginAccessRequirement("account", PluginLabel("Account"), PluginAccessKind.TOKEN, actionId = "token")),
        actions = listOf(PluginAccessAction("token", PluginLabel("Session token"), "account", PluginAccessActionKind.SESSION_TOKEN,
            grants = listOf(PluginCredentialGrant("https://api.example.invalid", pathPrefix = "/api/")))),
    )
    private fun session(key: String = "publisher:one:plugin") = PluginSessionCredentials(key, "plugin").also { it.bind(configuration) }

    @Test
    fun exactOriginMethodAndPathGrantIsRequiredAndNoImageCredentialIsInserted() {
        val session = session()
        val reference = session.grant("token", "account-one", "fictional-token-value")
        val refs = mapOf("account" to reference)
        val api = SourceRequest("https://api.example.invalid/api/comics", accessRequirementId = "account")
        assertEquals("Bearer fictional-token-value", session.mediate(api, refs).headers["Authorization"])
        for (request in listOf(api.copy(url = "https://images.example.invalid/api/comics"),
            api.copy(url = "https://api.example.invalid/api-extra/comics"), api.copy(method = "POST"))) {
            assertFailsWith<IllegalArgumentException> { session.mediate(request, refs) }
        }
        assertEquals(emptyMap(), session.mediate(api.copy(accessRequirementId = null), refs).headers)
    }

    @Test
    fun referencesAreSessionBoundAndLogoutErasesOnlySelectedAccount() {
        val one = session()
        val two = session("publisher:two:plugin")
        val a = one.grant("token", "account-one", "fictional-one")
        val b = one.grant("token", "account-two", "fictional-two")
        assertNotEquals(a, b)
        assertFailsWith<IllegalArgumentException> { two.validateReferences(mapOf("account" to a)) }
        one.revoke(a)
        assertFailsWith<IllegalArgumentException> { one.validateReferences(mapOf("account" to a)) }
        one.validateReferences(mapOf("account" to b))
        one.close()
        assertFailsWith<IllegalStateException> { one.validateReferences(mapOf("account" to b)) }
    }

    @Test
    fun hostCredentialHeadersCannotBeReplacedAndProviderEchoesAreRefused() {
        val session = session()
        val reference = session.grant("token", "account-one", "fictional-token-value")
        val request = SourceRequest("https://api.example.invalid/api/comics",
            headers = mapOf("authorization" to "plugin-value"), accessRequirementId = "account")
        assertFailsWith<IllegalArgumentException> { session.mediate(request, mapOf("account" to reference)) }
        assertFailsWith<IllegalArgumentException> { session.requireNoSecretEcho("fictional-token-value", emptyMap()) }
    }
}
