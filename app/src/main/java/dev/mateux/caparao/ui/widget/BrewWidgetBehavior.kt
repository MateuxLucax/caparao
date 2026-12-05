package dev.mateux.caparao.ui.widget

import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.components.LauncherShortcut

/** The repeated brew shortcut follows the last saved brew. */
internal fun shortcutForWidget(latestMode: BrewMode?): LauncherShortcut =
    latestMode?.let(LauncherShortcut::forMode) ?: LauncherShortcut.WIDGET_HOME
