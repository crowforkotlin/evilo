package crow.evilo.ui

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.TestTimeSource
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class EviloRootBackTest {
    @Test
    fun onlySecondBackStrictlyWithinTwoSecondsExits() {
        val clock = TestTimeSource()
        val state = EviloRootBackState(clock)
        assertFalse(state.back())
        assertTrue(state.armed)
        clock += 1_999.milliseconds
        assertTrue(state.back())
        assertFalse(state.armed)
    }

    @Test
    fun expiredWindowStartsAnotherFirstBack() {
        val clock = TestTimeSource()
        val state = EviloRootBackState(clock)
        assertFalse(state.back())
        val firstGeneration = state.armGeneration
        clock += 2.seconds
        assertFalse(state.back())
        assertTrue(state.armed)
        assertTrue(state.armGeneration > firstGeneration)
    }

    @Test
    fun navigationImeOrForegroundResetCannotExitOnTheNextBack() {
        val state = EviloRootBackState()
        repeat(3) {
            assertFalse(state.back())
            state.reset()
            assertFalse(state.armed)
        }
    }
}
