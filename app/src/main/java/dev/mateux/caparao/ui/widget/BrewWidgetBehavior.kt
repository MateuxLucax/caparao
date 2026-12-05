package dev.mateux.caparao.ui.widget

import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.components.LauncherShortcut

internal fun shortcutForWidget(latestMode: BrewMode?): LauncherShortcut =
    latestMode?.let(LauncherShortcut::forMode) ?: LauncherShortcut.WIDGET_HOME
