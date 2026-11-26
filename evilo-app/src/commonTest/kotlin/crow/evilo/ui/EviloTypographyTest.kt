package crow.evilo.ui

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
class EviloTypographyTest {
    @Test
    fun everyMaterialRoleRetainsLeadingAndLetsTallFontMetricsGrow() {
        val typography = eviloTypography(FontFamily.Default, FontWeight.Medium)
        val styles = listOf(typography.displayLarge, typography.displayMedium, typography.displaySmall,
            typography.headlineLarge, typography.headlineMedium, typography.headlineSmall,
            typography.titleLarge, typography.titleMedium, typography.titleSmall,
            typography.bodyLarge, typography.bodyMedium, typography.bodySmall,
            typography.labelLarge, typography.labelMedium, typography.labelSmall,
            typography.displayLargeEmphasized, typography.displayMediumEmphasized, typography.displaySmallEmphasized,
            typography.headlineLargeEmphasized, typography.headlineMediumEmphasized, typography.headlineSmallEmphasized,
            typography.titleLargeEmphasized, typography.titleMediumEmphasized, typography.titleSmallEmphasized,
            typography.bodyLargeEmphasized, typography.bodyMediumEmphasized, typography.bodySmallEmphasized,
            typography.labelLargeEmphasized, typography.labelMediumEmphasized, typography.labelSmallEmphasized)
        styles.forEach {
            assertEquals(LineHeightStyle.Alignment.Center, it.lineHeightStyle?.alignment)
            assertEquals(LineHeightStyle.Trim.None, it.lineHeightStyle?.trim)
            assertEquals(LineHeightStyle.Mode.Minimum, it.lineHeightStyle?.mode)
            assertEquals(FontFamily.Default, it.fontFamily)
            assertEquals(FontWeight.Medium, it.fontWeight)
            assertEquals(FontSynthesis.None, it.fontSynthesis)
            assertEquals(0.sp, it.letterSpacing)
        }
        assertEquals(14.sp, typography.labelLarge.fontSize)
        assertEquals(20.sp, typography.labelLarge.lineHeight)
    }
}
