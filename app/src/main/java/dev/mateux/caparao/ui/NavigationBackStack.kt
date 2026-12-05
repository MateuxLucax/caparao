package dev.mateux.caparao.ui

import androidx.navigation3.runtime.NavKey

internal fun MutableList<NavKey>.popEntry(key: NavKey) {
    if (size > 1 && lastOrNull() == key) removeAt(lastIndex)
}
