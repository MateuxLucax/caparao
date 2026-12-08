package dev.mateux.caparao.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.ui.components.EnergyHaze
import dev.mateux.caparao.ui.components.HazeState
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.format.message
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.components.AppActions
import dev.mateux.caparao.ui.components.StatusLine
import dev.mateux.caparao.ui.server.ServerCheck
import dev.mateux.caparao.ui.server.ServerForm
import dev.mateux.caparao.ui.server.ServerViewModel
import dev.mateux.caparao.ui.server.rememberLocalNetworkAccess
import kotlinx.coroutines.launch

@Composable
internal fun ServerSection(viewModel: ServerViewModel, actions: AppActions) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sync by viewModel.syncStatus.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    DetailTitle(stringResource(R.string.server_title), text = stringResource(R.string.server_detail_text))
    var url by rememberSaveable { mutableStateOf(viewModel.savedUrl) }
    var token by rememberSaveable { mutableStateOf(viewModel.savedToken) }
    val scope = rememberCoroutineScope()
    val localNetworkAccess = rememberLocalNetworkAccess(viewModel::isLocalNetworkBlocked, actions)
    val changed = url.trim() != viewModel.savedUrl || token.trim() != viewModel.savedToken
    ServerForm(viewModel, url, { url = it }, token, { token = it }, actions)
    if (sync.serverConfigured) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainer)) {
            EnergyHaze(HazeState.IDLE, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(32.dp))
            Column(Modifier.padding(start = Spacing.large, end = Spacing.large, top = Spacing.large, bottom = Spacing.extraLarge).semantics(mergeDescendants = true) {}) {
                Text(
                    stringResource(sync.lastError?.kind?.message ?: if (sync.lastSyncMs > 0) R.string.test_ok else R.string.nothing_synced_yet),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (sync.lastError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                if (sync.lastSyncMs > 0) {
                    Text(
                        stringResource(R.string.last_sync, Format.dateTime(sync.lastSyncMs, locale)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    if (state.justSaved) StatusLine(true, stringResource(R.string.server_saved))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        if (state.configured) {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = {
                viewModel.remove()
                url = ""
                token = ""
            }) { Text(stringResource(R.string.remove_server)) }
        } else {
            Spacer(Modifier)
        }
        Button(
            shapes = ButtonDefaults.shapes(),
            onClick = {
                scope.launch {
                    if (!viewModel.checkHost(url, ServerCheck.Save)) return@launch
                    localNetworkAccess(url.trim())
                    viewModel.save(url, token)
                }
            },
            enabled = changed && viewModel.canSave(url, token) && state.checking == null && !state.urlRefused,
        ) { Text(stringResource(if (state.checking == ServerCheck.Save) R.string.server_checking else R.string.save)) }
    }
}
