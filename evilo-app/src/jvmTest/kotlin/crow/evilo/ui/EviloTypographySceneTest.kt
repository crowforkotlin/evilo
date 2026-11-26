package crow.evilo.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import crow.evilo.app.resources.ChillRoundMSemiBold
import crow.evilo.app.resources.Res
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.Font
import kotlin.test.Test
import kotlin.test.assertTrue

/** Bundled-font measurement coverage; does not reproduce downloaded-font/native TextView rendering. */
@OptIn(ExperimentalComposeUiApi::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class EviloTypographySceneTest {
    @Test
    fun singleLineGKeepsDescenderSpaceInSmallLabelsAtNormalAndEnlargedFontScale() = runTest {
        for (scale in listOf(1f, 2f)) {
            var measuredDescent = 0f
            var requiredDescent = 0f
            val scene = ImageComposeScene(400, 300, coroutineContext = backgroundScope.coroutineContext) {
                CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                    val family = FontFamily(Font(Res.font.ChillRoundMSemiBold))
                    EviloTheme(fontFamily = family) {
                        val style = MaterialTheme.typography.labelLarge
                        val layout = rememberTextMeasurer().measure("g", style = style)
                        val needed = with(LocalDensity.current) { style.fontSize.toPx() * 0.207f }
                        SideEffect {
                            measuredDescent = layout.size.height - layout.getLineBaseline(0)
                            requiredDescent = needed
                        }
                    }
                }
            }
            try {
                runCurrent()
                scene.render(testScheduler.currentTime * 1_000_000L).close()
                runCurrent()
                assertTrue(requiredDescent > 0f)
                assertTrue(measuredDescent >= requiredDescent,
                    "The g descender needs $requiredDescent px below the baseline, got $measuredDescent px.")
            } finally { scene.close() }
        }
    }
}
