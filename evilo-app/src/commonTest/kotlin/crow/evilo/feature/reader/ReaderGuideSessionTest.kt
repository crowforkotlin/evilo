package crow.evilo.feature.reader

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReaderGuideSessionTest {
    private val vertical = ReaderGuideNavigation(ReaderLayout.CONTINUOUS, ReaderDirection.VERTICAL)

    @Test fun firstUseWaitsForReadyContentAndLocalDismissalDoesNotDependOnSavedCompletion() {
        val session = ReaderGuideSession()
        session.configure(vertical, eligible = false, needsFirstUse = true)
        assertFalse(session.visible)
        assertFalse(session.firstUseShown)
        session.configure(vertical, eligible = true, needsFirstUse = true)
        assertTrue(session.visible)
        assertTrue(session.dismiss(session.generation))
        // A failed write leaves the persisted first-use flag unchanged, including in a new chapter.
        session.configure(vertical, eligible = true, needsFirstUse = true)
        assertFalse(session.visible)
        assertEquals(1, session.generation)
    }

    @Test fun completedReadersShowOnlyOnLayoutOrDirectionChangesAndHelp() {
        val session = ReaderGuideSession()
        session.configure(vertical, eligible = true, needsFirstUse = false)
        assertFalse(session.visible)
        session.configure(vertical.copy(layout = ReaderLayout.PAGED), eligible = true, needsFirstUse = false)
        assertTrue(session.visible)
        assertTrue(session.dismiss(session.generation))
        session.configure(ReaderGuideNavigation(ReaderLayout.PAGED, ReaderDirection.RIGHT_TO_LEFT),
            eligible = true, needsFirstUse = false)
        assertTrue(session.visible)
        assertTrue(session.dismiss(session.generation))
        session.show()
        assertTrue(session.visible)
        assertEquals(3, session.generation)
    }

    @Test fun oldTimeoutCannotDismissANewHelpRequest() {
        val session = ReaderGuideSession()
        session.show()
        val oldRequest = session.generation
        session.show()
        assertFalse(session.dismiss(oldRequest))
        assertTrue(session.visible)
        assertTrue(session.dismiss(session.generation))
    }

    @Test fun inactiveReaderHidesWithoutReplayingFirstUseWhenItBecomesActive() {
        val session = ReaderGuideSession()
        session.configure(vertical, eligible = true, needsFirstUse = true)
        session.configure(vertical, eligible = false, needsFirstUse = true)
        assertFalse(session.visible)
        session.configure(vertical, eligible = true, needsFirstUse = true)
        assertFalse(session.visible)
    }

    @Test fun navigationChangeWhileIneligibleAppearsOnlyWhenTheReaderIsReady() {
        val session = ReaderGuideSession()
        session.configure(vertical, eligible = true, needsFirstUse = false)
        val horizontal = vertical.copy(direction = ReaderDirection.LEFT_TO_RIGHT)
        session.configure(horizontal, eligible = false, needsFirstUse = false)
        assertFalse(session.visible)
        session.configure(horizontal, eligible = true, needsFirstUse = false)
        assertTrue(session.visible)
    }

    @Test fun swipeLabelsMatchActualForwardAndBackwardPagerMovement() {
        assertEquals(ReaderGuideSwipe.UP, readerGuideSwipe(ReaderDirection.VERTICAL, next = true))
        assertEquals(ReaderGuideSwipe.DOWN, readerGuideSwipe(ReaderDirection.VERTICAL, next = false))
        assertEquals(ReaderGuideSwipe.LEFT, readerGuideSwipe(ReaderDirection.LEFT_TO_RIGHT, next = true))
        assertEquals(ReaderGuideSwipe.RIGHT, readerGuideSwipe(ReaderDirection.LEFT_TO_RIGHT, next = false))
        assertEquals(ReaderGuideSwipe.RIGHT, readerGuideSwipe(ReaderDirection.RIGHT_TO_LEFT, next = true))
        assertEquals(ReaderGuideSwipe.LEFT, readerGuideSwipe(ReaderDirection.RIGHT_TO_LEFT, next = false))
    }
}
