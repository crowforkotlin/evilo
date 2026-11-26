package crow.evilo.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.os.Build
import android.view.View
import android.view.WindowInsetsController
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun platformDynamicColorScheme(dark: Boolean): ColorScheme? {
    if (!platformSupportsDynamicColors()) return null
    val context = LocalContext.current
    // Read current system resources rather than caching across wallpaper/configuration changes.
    return if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
}

internal actual fun platformSupportsDynamicColors(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Suppress("DEPRECATION")
@Composable
internal actual fun platformThemeApplied(dark: Boolean, statusBarDark: Boolean) {
    if (LocalInspectionMode.current) return
    val activity = LocalContext.current.themeActivity() ?: return
    SideEffect {
        val window = activity.window
        window.statusBarColor = AndroidColor.TRANSPARENT
        window.navigationBarColor = if (Build.VERSION.SDK_INT >= 26) AndroidColor.TRANSPARENT
            else AndroidColor.rgb(0x1B, 0x1B, 0x1B)
        if (Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= 30) {
            val status = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
            val navigation = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            val appearance = (if (statusBarDark) 0 else status) or (if (dark) 0 else navigation)
            window.insetsController?.setSystemBarsAppearance(appearance, status or navigation)
        } else {
            val status = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            val navigation = if (Build.VERSION.SDK_INT >= 26) View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0
            val flags = window.decorView.systemUiVisibility and (status or navigation).inv()
            window.decorView.systemUiVisibility = flags or (if (statusBarDark) 0 else status) or
                (if (dark) 0 else navigation)
        }
    }
}

private fun Context.themeActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> if (baseContext !== this) baseContext.themeActivity() else null
    else -> null
}
