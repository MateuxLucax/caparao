package dev.mateux.caparao.ui.components

import dev.mateux.caparao.model.BrewMode

sealed interface ShortcutDestination {
    data object Home : ShortcutDestination

    data class Brew(val mode: BrewMode) : ShortcutDestination

    data object Brews : ShortcutDestination

    data object Analytics : ShortcutDestination
}

private const val ACTION_PREFIX = "dev.mateux.caparao.shortcut"

enum class LauncherShortcut(val id: String, val action: String, val destination: ShortcutDestination) {
    ESPRESSO("espresso", "$ACTION_PREFIX.ESPRESSO", ShortcutDestination.Brew(BrewMode.ESPRESSO)),
    FILTER("filter", "$ACTION_PREFIX.FILTER", ShortcutDestination.Brew(BrewMode.FILTER)),
    FRENCH_PRESS("french-press", "$ACTION_PREFIX.FRENCH_PRESS", ShortcutDestination.Brew(BrewMode.FRENCH_PRESS)),
    BREWS("brews", "$ACTION_PREFIX.BREWS", ShortcutDestination.Brews),
    WIDGET_HOME("widget-home", "$ACTION_PREFIX.WIDGET_HOME", ShortcutDestination.Home),
    ANALYTICS("analytics", "$ACTION_PREFIX.ANALYTICS", ShortcutDestination.Analytics),
    ;

    companion object {
        val staticEntries = listOf(ESPRESSO, FILTER, FRENCH_PRESS, BREWS)

        fun fromAction(action: String?): LauncherShortcut? = entries.firstOrNull { it.action == action }

        fun forMode(mode: BrewMode): LauncherShortcut = entries.first { (it.destination as? ShortcutDestination.Brew)?.mode == mode }

        fun fromId(id: String?): LauncherShortcut? = entries.firstOrNull { it.id == id }

        fun pendingOnCreate(savedId: String?, launchAction: String?, recreated: Boolean): LauncherShortcut? =
            if (recreated) fromId(savedId) else fromAction(launchAction)
    }
}
