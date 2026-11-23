package crow.evilo.ui

import android.os.Build
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheetProperties

@OptIn(ExperimentalMaterial3Api::class)
internal actual fun eviloSheetProperties(dark: Boolean, dismissOnBack: Boolean,
    dismissOnOutside: Boolean): ModalBottomSheetProperties = ModalBottomSheetProperties(
    isAppearanceLightStatusBars = !dark,
    isAppearanceLightNavigationBars = !dark && Build.VERSION.SDK_INT >= 26,
    shouldDismissOnBackPress = dismissOnBack,
    shouldDismissOnClickOutside = dismissOnOutside,
)
