package crow.evilo.feature.browse

import crow.evilo.ui.EviloTransitionPayloadCache
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class HomeTransitionKeyTest {
    @Test
    fun rootTabsKeepTheShellButHaveSeparateContentTargets() {
        val browse = PluginHomeState(destination = HomeDestination.BROWSE)
        val more = browse.copy(destination = HomeDestination.MORE)
        val shell = EviloTransitionPayloadCache(browse, ::homeTransitionKey)
        val contents = EviloTransitionPayloadCache(browse) { it.destination }
        val originalShell = shell.target(browse)
        val outgoingContent = contents.target(browse)

        assertEquals(homeTransitionKey(browse), homeTransitionKey(more))
        assertSame(originalShell, shell.target(more))
        assertNotSame(outgoingContent, contents.target(more))
        assertEquals(HomeDestination.BROWSE, outgoingContent.value.destination)
        assertEquals(HomeDestination.MORE, originalShell.value.destination)
    }

    @Test
    fun settingsSearchQueryChangesDoNotReplaceItsMountedRoute() {
        val search = PluginHomeState(pages = listOf(HomePage.Settings(), HomePage.SettingsSearch))
        val edited = search.copy(settingsSearchQuery = "theme", settingsSearchSubmittedQuery = "theme")
        val payloads = EviloTransitionPayloadCache(search, ::homeTransitionKey)
        val mounted = payloads.target(search)
        assertSame(mounted, payloads.target(edited))
        assertEquals("theme", mounted.value.settingsSearchSubmittedQuery)
        assertNotEquals(homeTransitionKey(search), homeTransitionKey(search.copy(pages = listOf(HomePage.Libraries))))
    }

    @Test
    fun indexedCategoryHasItsOwnSavedKeyWithoutChangingTheOriginalKeyOnReturn() {
        val category = HomePage.Settings(SettingsSection.THEMING)
        val origin = PluginHomeState(pages = listOf(HomePage.Settings(), category))
        val indexed = origin.copy(pages = origin.pages + HomePage.SettingsSearch + category)
        assertNotEquals(homeTransitionKey(origin), homeTransitionKey(indexed))
        assertEquals(homeTransitionKey(origin), homeTransitionKey(indexed.copy(pages = origin.pages)))
    }

    @Test
    fun pluginRouteKeysIgnoreSourceRememberingFlags() {
        val first = PluginHomeState(pages = listOf(HomePage.PluginDetail("source:plugin", true)))
        val changed = first.copy(pages = listOf(HomePage.PluginDetail("source:plugin", false)))
        assertEquals(homeTransitionKey(first), homeTransitionKey(changed))
    }

    @Test
    fun enteringAPageChangesTheShellTarget() {
        val root = PluginHomeState()
        val page = root.copy(pages = listOf(HomePage.Sources))
        assertNotEquals(homeTransitionKey(root), homeTransitionKey(page))
        val shell = EviloTransitionPayloadCache(root, ::homeTransitionKey)
        assertNotSame(shell.target(root), shell.target(page))
    }
}
