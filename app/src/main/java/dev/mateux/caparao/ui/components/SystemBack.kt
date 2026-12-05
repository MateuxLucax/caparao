package dev.mateux.caparao.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.compositionLocalOf

internal val LocalSystemBack = compositionLocalOf<((() -> Unit)?) -> Unit> { {} }

@Composable
fun SystemBack(action: () -> Unit) {
    val register = LocalSystemBack.current
    val current by rememberUpdatedState(action)
    DisposableEffect(register) {
        register { current() }
        onDispose { register(null) }
    }
}
