package dev.mateux.caparao.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mateux.caparao.R
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.ui.components.AppActions
import dev.mateux.caparao.ui.components.CookieBadge
import dev.mateux.caparao.ui.components.CopyLogButton
import dev.mateux.caparao.ui.components.ScaleErrorCard
import dev.mateux.caparao.ui.components.ScalePanel
import dev.mateux.caparao.ui.components.scaleHaze
import dev.mateux.caparao.ui.components.HazeState
import dev.mateux.caparao.ui.components.TonalRow
import dev.mateux.caparao.ui.format.label
import dev.mateux.caparao.ui.format.title
import dev.mateux.caparao.ui.theme.Spacing

@Composable
internal fun ScaleSection(viewModel: ScaleStatusViewModel, actions: AppActions) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scale = state.scale
    DetailTitle(stringResource(if (scale is ScaleState.Failed) scale.error.title else scale.label))
    ScalePanel(state.reading?.weightGrams?.takeIf { scale is ScaleState.Connected }, haze = scaleHaze(scale) ?: HazeState.IDLE)
    if (scale is ScaleState.Failed) ScaleErrorCard(scale.error, scale.retrying, actions, viewModel::reconnect)
    (scale as? ScaleState.Connected)?.battery?.let { battery ->
        TonalRow {
            CookieBadge(stringResource(R.string.battery_percent, battery.percent), size = 52.dp, textSize = 14.sp)
            Text(stringResource(R.string.battery), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = viewModel::reconnect) { Text(stringResource(R.string.reconnect)) }
        CopyLogButton(state.log)
    }
    PermissionsSection(actions)
}
