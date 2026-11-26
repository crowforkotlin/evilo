package crow.evilo.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class EviloTransitionPayloadTest {
    @Test
    fun mapKeysNeverHashOrComparePageData() {
        val value = UnhashablePage("page")
        val first = EviloTransitionPayload(value, value.route)
        val second = EviloTransitionPayload(value, value.route)
        val contents = hashMapOf(first to "outgoing", second to "incoming")

        assertEquals(2, contents.size)
        assertEquals("outgoing", contents[first])
        assertEquals("incoming", contents[second])
    }

    @Test
    fun nonNullPreviousStateCanUseANullableTransitionPayload() {
        val previous: String? = "previous"
        val target: EviloTransitionPayload<String?>? = previous?.let { EviloTransitionPayload<String?>(it, it) }
        assertEquals("previous", target?.value)
    }

    @Test
    fun sameRouteUpdatesContentWithoutReplacingTheAnimationTarget() {
        val first = UnhashablePage("page")
        val second = UnhashablePage("page")
        val cache = EviloTransitionPayloadCache(first) { it.route }
        val target = cache.target(first)

        assertSame(target, cache.target(second))
        assertSame(second, target.value)
    }

    @Test
    fun newRouteRetainsTheOutgoingPageSnapshot() {
        val first = UnhashablePage("first")
        val second = UnhashablePage("second")
        val cache = EviloTransitionPayloadCache(first) { it.route }
        val outgoing = cache.target(first)
        val incoming = cache.target(second)

        assertNotSame(outgoing, incoming)
        assertSame(first, outgoing.value)
        assertSame(second, incoming.value)
    }

    @Test
    fun publishedBackReusesTheMountedOutgoingHolderAndRefreshesItsContent() {
        val first = UnhashablePage("catalog")
        val details = UnhashablePage("details")
        val cache = EviloTransitionPayloadCache(first) { it.route }
        val mounted = cache.target(first)
        val outgoing = cache.target(details)
        val published = UnhashablePage("catalog")

        assertSame(mounted, cache.target(published))
        assertSame(published, mounted.value)
        assertSame(details, outgoing.value)
    }

    @Test
    fun successivePublishedReturnsKeepDistinctOutgoingSnapshots() {
        val root = UnhashablePage("settings")
        val appearance = UnhashablePage("appearance")
        val fonts = UnhashablePage("fonts")
        val cache = EviloTransitionPayloadCache(root) { it.route }
        cache.target(appearance)
        val outgoingFonts = cache.target(fonts)
        val restoredAppearance = UnhashablePage("appearance")
        val outgoingAppearance = cache.target(restoredAppearance)
        val restoredRoot = UnhashablePage("settings")
        val destination = cache.target(restoredRoot)

        assertNotSame(outgoingFonts, outgoingAppearance)
        assertNotSame(outgoingAppearance, destination)
        assertSame(fonts, outgoingFonts.value)
        assertSame(restoredAppearance, outgoingAppearance.value)
        assertSame(restoredRoot, destination.value)
    }

    @Test
    fun equalResourceTitlesDoNotCreateANewAnimationTarget() {
        val first = charArrayOf('T', 'i', 't', 'l', 'e').concatToString()
        val second = charArrayOf('T', 'i', 't', 'l', 'e').concatToString()
        val cache = EviloTransitionPayloadCache(first) { it }
        assertSame(cache.target(first), cache.target(second))
    }

    @Test
    fun backActionQueueAndPageAnimationShareTheCurrentTarget() {
        val current = UnhashablePage("page")
        val state = EviloBackTransitionState(current) { it.route }
        assertSame(state.transition.currentState, state.target(current))
    }

    private class UnhashablePage(val route: String) {
        override fun hashCode(): Int = error("Animation keys must not hash page data.")
        override fun equals(other: Any?): Boolean = error("Animation keys must not compare page data.")
    }
}
