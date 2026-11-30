package crow.evilo.feature.reader

import crow.evilo.plugin.api.PluginInteractionEntry
import crow.evilo.plugin.api.PluginInteractionPage
import crow.evilo.plugin.api.PluginLabel

/** The UI never receives the guest's page continuation context. */
data class PluginInteractionScreenState(
    val entry: PluginInteractionEntry,
    val page: PluginInteractionPage? = null,
    val pageRevision: Long = 0,
    val busy: Boolean = true,
    val failure: PluginInteractionFailure? = null,
)

enum class PluginInteractionFailure { REQUEST, INVALID_INPUT }

data class PluginInteractionState(
    val screen: PluginInteractionScreenState? = null,
    val completionMessage: PluginLabel? = null,
)
