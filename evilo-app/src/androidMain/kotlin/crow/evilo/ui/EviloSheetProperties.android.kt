package crow.evilo.ui

import android.os.Build
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.runtime.Composable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal actual fun eviloSheetProperties(dark: Boolean, dismissOnBack: Boolean,
    dismissOnOutside: Boolean): ModalBottomSheetProperties = ModalBottomSheetProperties(
    // A partial sheet does not own the status bar: keep the icons the page already shows.
    isAppearanceLightStatusBars = !LocalEviloStatusBarDark.current,
    isAppearanceLightNavigationBars = !dark && Build.VERSION.SDK_INT >= 26,
    shouldDismissOnBackPress = dismissOnBack,
    shouldDismissOnClickOutside = dismissOnOutside,
)
