package crow.evilo.ui

import androidx.compose.runtime.staticCompositionLocalOf
import crow.evilo.search.SearchHistoryStore

/** Preview components need no persistence; production App supplies its owned store. */
internal val LocalEviloSearchHistory = staticCompositionLocalOf<SearchHistoryStore?> { null }
