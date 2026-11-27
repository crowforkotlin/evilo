package crow.evilo.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.runtime.Composable

/** Android's system-bar flags are not parameters of the common constructor. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal expect fun eviloSheetProperties(dark: Boolean, dismissOnBack: Boolean = true,
    dismissOnOutside: Boolean = true): ModalBottomSheetProperties
