package dev.mateux.caparao.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.ui.components.AppActions
import dev.mateux.caparao.ui.components.ScaleErrorCard
import dev.mateux.caparao.ui.components.ScaleReadout
import dev.mateux.caparao.ui.theme.Spacing

/** The brew modes on top, then the live scale readout and its controls (Home wireframe); a mode opens once the scale is connected. */
@Composable
fun HomeScreen(viewModel: HomeViewModel, actions: AppActions, onBrew: (BrewMode) -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val connected = state.scale is ScaleState.Connected
    Column(
        modifier.fillMaxSize().padding(horizontal = Spacing.larger, vertical = Spacing.medium),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        HomeModeSelector(connected, onBrew)
        // Say why the modes are off; a failure already explains itself in the card below.
        if (!connected && state.scale !is ScaleState.Failed) {
            Text(stringResource(R.string.scale_needed), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        (state.scale as? ScaleState.Failed)?.let { ScaleErrorCard(it.error, it.retrying, actions, viewModel::retry) }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Readout(state, connected, Modifier.widthIn(max = 400.dp).fillMaxWidth().alpha(if (connected) 1f else 0.45f))
        }
        Controls(state, connected, viewModel)
        Spacer(Modifier.height(Spacing.extraSmall))
    }
}

@Composable
private fun Readout(state: HomeUiState, connected: Boolean, modifier: Modifier) {
    val reading = state.reading
    ScaleReadout(
        weightGrams = reading?.weightGrams ?: 0.0,
        flowGramsPerSecond = reading?.flowGramsPerSecond ?: 0.0,
        timerSeconds = reading?.timerSeconds ?: 0,
        timerRunning = state.timerRunning,
        modifier = modifier,
        spacious = true,
        live = connected,
    )
}

/** Tare, start or pause, reset: round buttons with their names under them, the timer one bigger. */
@Composable
private fun Controls(state: HomeUiState, connected: Boolean, viewModel: HomeViewModel) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom,
    ) {
        RoundAction(R.drawable.ic_tare, stringResource(R.string.tare), 64.dp, connected, primary = false, onClick = viewModel::tare)
        RoundAction(
            if (state.timerRunning) R.drawable.ic_pause else R.drawable.ic_play_arrow,
            stringResource(if (state.timerRunning) R.string.timer_pause else R.string.timer_start),
            80.dp,
            connected,
            primary = true,
            onClick = viewModel::toggleTimer,
        )
        RoundAction(R.drawable.ic_replay, stringResource(R.string.timer_reset), 64.dp, connected, primary = false, onClick = viewModel::resetTimer)
    }
}

@Composable
private fun RoundAction(@DrawableRes icon: Int, label: String, size: Dp, enabled: Boolean, primary: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val content: @Composable () -> Unit = { Icon(painterResource(icon), contentDescription = label, Modifier.size(size * 0.4f)) }
        if (primary) {
            FilledIconButton(onClick, modifier = Modifier.size(size), enabled = enabled, shapes = IconButtonDefaults.shapes(), content = content)
        } else {
            FilledTonalIconButton(onClick, modifier = Modifier.size(size), enabled = enabled, shapes = IconButtonDefaults.shapes(), content = content)
        }
        Spacer(Modifier.height(Spacing.small))
        // The button already carries the label for screen readers.
        Text(label, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
