package crow.evilo.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheetProperties

@OptIn(ExperimentalMaterial3Api::class)
internal actual fun eviloSheetProperties(dark: Boolean, dismissOnBack: Boolean,
    dismissOnOutside: Boolean): ModalBottomSheetProperties = ModalBottomSheetProperties(
    shouldDismissOnBackPress = dismissOnBack,
    shouldDismissOnClickOutside = dismissOnOutside,
)
