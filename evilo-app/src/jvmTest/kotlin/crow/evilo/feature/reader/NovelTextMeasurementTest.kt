package crow.evilo.feature.reader

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Source coverage using actual Compose font resolution; not executed as part of implementation. */
@OptIn(ExperimentalComposeUiApi::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class NovelTextMeasurementTest {
    @Test
    fun delayedResumeRestorationDoesNotReportZeroBeforeReaderActivation() = runTest {
        var active by mutableStateOf(false)
        var anchor by mutableStateOf(NovelReaderAnchor())
        val reports = mutableListOf<NovelReaderPosition>()
        val text = "The logical sentence must survive initialization. ".repeat(120)
        val scene = ImageComposeScene(400, 600, coroutineContext = backgroundScope.coroutineContext) {
            MaterialTheme {
                NovelReaderContent(text, "chapter", ReaderSettings(layout = ReaderLayout.PAGED), "system",
                    anchor = anchor, active = active, onPosition = { reports += it }, onTap = {})
            }
        }
        fun render() {
            scene.render(testScheduler.currentTime * 1_000_000L).close()
        }
        try {
            runCurrent()
            render()
            runCurrent()
            render()
            runCurrent()
            assertTrue(reports.isEmpty())
            anchor = NovelReaderAnchor(textCharacter = 1437)
            active = true
            render()
            runCurrent()
            render()
            runCurrent()
            render()
            runCurrent()
            assertTrue(reports.isNotEmpty())
            assertTrue(reports.all { it.anchor.textCharacter == 1437 })
            active = false
            render()
            runCurrent()
            val previousReports = reports.size
            anchor = NovelReaderAnchor()
            active = true
            render()
            runCurrent()
            render()
            runCurrent()
            assertTrue(reports.size > previousReports)
            assertEquals(1437, reports.last().anchor.textCharacter)
        } finally { scene.close() }
    }

    @Test
    fun measuredLineBoundariesFitViewportAndFontChangesRetainCharacterAnchor() = runTest {
        val text = ("A paragraph with words, punctuation and Unicode 😀 中文. ".repeat(40) + "\n\n").repeat(3)
        var initial: NovelPagination? = null
        var larger: NovelPagination? = null
        var overflow = false
        val scene = ImageComposeScene(400, 600, coroutineContext = backgroundScope.coroutineContext) {
            MaterialTheme {
                val measurer = rememberTextMeasurer()
                val baseStyle = MaterialTheme.typography.bodyLarge
                LaunchedEffect(measurer) {
                    suspend fun layout(style: TextStyle): NovelPagination {
                        val result = paginateNovelText(text, 480, 12) { fragment ->
                            val measured = measurer.measure(fragment, style = style, constraints = Constraints(maxWidth = 300))
                            List(measured.lineCount) { line -> NovelMeasuredLine(measured.getLineEnd(line, false), measured.getLineBottom(line)) }
                        }
                        result.pages.forEach { page -> page.fragments.forEach { fragment ->
                            val measured = measurer.measure(text.substring(fragment.start, fragment.displayEnd).ifEmpty { " " },
                                style = style, constraints = Constraints(maxWidth = 300))
                            if (fragment.topPx + measured.size.height > 480) overflow = true
                        } }
                        return result
                    }
                    initial = layout(baseStyle.copy(fontSize = 18.sp, lineHeight = 27.sp))
                    larger = layout(baseStyle.copy(fontSize = 26.sp, lineHeight = 39.sp))
                }
            }
        }
        try {
            runCurrent()
            scene.render(testScheduler.currentTime * 1_000_000L).close()
            runCurrent()
            val first = assertNotNull(initial)
            val changed = assertNotNull(larger)
            assertTrue(!first.error && !changed.error)
            assertTrue(changed.pages.size > first.pages.size)
            assertTrue(!overflow)
            val anchor = 1437
            assertTrue(first.pages[first.pageFor(anchor)].let { anchor in it.start until it.endExclusive })
            assertTrue(changed.pages[changed.pageFor(anchor)].let { anchor in it.start until it.endExclusive })
        } finally { scene.close() }
    }
}
