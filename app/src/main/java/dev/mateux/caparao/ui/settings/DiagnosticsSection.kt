package dev.mateux.caparao.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.ui.components.EnergyHaze
import dev.mateux.caparao.ui.components.HazeState
import dev.mateux.caparao.ui.components.HugeNumber
import dev.mateux.caparao.data.diagnostics.CaptureIncompleteReason
import dev.mateux.caparao.data.diagnostics.CaptureWriterState
import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.animationsOff
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.delay

@Composable
internal fun DiagnosticsSection(viewModel: CaptureViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val capture = state.capture
    val still = animationsOff()
    DetailTitle(stringResource(R.string.section_diagnostics))
    SettingsRow(
        stringResource(R.string.diagnostics_on),
        checked = state.optedIn,
        onCheckedChange = viewModel::setOptedIn,
        testTag = "diagnostics-opt-in",
    )
    Column(Modifier.padding(horizontal = Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
        Text(
            stringResource(R.string.diagnostics_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!state.optedIn) {
            Text(
                stringResource(R.string.diagnostics_off_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    AnimatedVisibility(
        visible = state.optedIn,
        enter = fadeIn(Motion.standardOrSnap(still)) + expandVertically(Motion.standardOrSnap(still)),
        exit = fadeOut(Motion.standardOrSnap(still)) + shrinkVertically(Motion.standardOrSnap(still)),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(stringResource(R.string.capture_title), Modifier.padding(start = Spacing.small, top = Spacing.medium), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            SettingsRow(
                stringResource(R.string.capture_every_brew),
                checked = state.captureEveryBrew,
                onCheckedChange = viewModel::setCaptureEveryBrew,
                testTag = "capture-every-brew",
            )
            Text(
                stringResource(R.string.capture_every_brew_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val lastSent = state.history.lastSentAtEpochMillis.takeIf { it > 0L }?.let {
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it))
            } ?: stringResource(R.string.capture_never_sent)
            Text(stringResource(R.string.capture_last_sent, lastSent), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.capture_pending_uploads, state.history.pendingUploads), style = MaterialTheme.typography.bodyMedium)
            val status = if (state.starting) R.string.diagnostics_starting else when (capture) {
                CaptureWriterState.Idle -> null
                CaptureWriterState.Starting -> R.string.diagnostics_starting
                is CaptureWriterState.Recording -> R.string.capture_running
                is CaptureWriterState.Finalizing -> R.string.diagnostics_saving
                is CaptureWriterState.Ready -> when {
                    !capture.complete -> R.string.diagnostics_incomplete
                    capture.sent -> R.string.capture_sent
                    capture.pending -> R.string.capture_pending
                    else -> R.string.diagnostics_saving
                }
                is CaptureWriterState.Failed -> R.string.diagnostics_start_failed
            }
            if (status != null) {
                Text(
                    stringResource(status),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (capture is CaptureWriterState.Failed || capture is CaptureWriterState.Ready && !capture.complete) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            if (capture is CaptureWriterState.Recording) {
                var elapsedSeconds by remember(capture.startedAtEpochMillis) { mutableLongStateOf(0L) }
                LaunchedEffect(capture.startedAtEpochMillis) {
                    while (true) {
                        elapsedSeconds = ((System.currentTimeMillis() - capture.startedAtEpochMillis) / 1000).coerceAtLeast(0)
                        delay(1_000)
                    }
                }
                val elapsed = stringResource(R.string.capture_elapsed, elapsedSeconds / 60, elapsedSeconds % 60)
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.primaryContainer)) {
                    EnergyHaze(HazeState.THINK, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(40.dp))
                    HugeNumber(
                        "%d:%02d".format(elapsedSeconds / 60, elapsedSeconds % 60),
                        null,
                        Modifier.padding(start = Spacing.large, top = Spacing.large, bottom = Spacing.extraLarge)
                            .clearAndSetSemantics { contentDescription = elapsed },
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            if (capture is CaptureWriterState.Ready && !capture.complete) {
                Text(
                    stringResource(incompleteReasonString(capture.reason)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (capture is CaptureWriterState.Ready && !capture.complete && (capture.pending || capture.sent)) {
                Text(
                    stringResource(if (capture.sent) R.string.capture_sent else R.string.capture_pending),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.startFailed && capture !is CaptureWriterState.Failed && !(capture is CaptureWriterState.Ready && capture.pending)) {
                Text(stringResource(R.string.diagnostics_start_failed), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            if (state.stopFailed) {
                Text(stringResource(R.string.diagnostics_stop_failed), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalAlignment = Alignment.CenterVertically) {
                if (!state.starting && (!state.captureEveryBrew || capture is CaptureWriterState.Recording)) {
                    when (capture) {
                        is CaptureWriterState.Recording -> Button(shapes = ButtonDefaults.shapes(), onClick = viewModel::stop) {
                            Text(stringResource(R.string.capture_stop))
                        }
                        CaptureWriterState.Starting, is CaptureWriterState.Finalizing -> Unit
                        else -> {
                            Button(
                                shapes = ButtonDefaults.shapes(),
                                onClick = viewModel::start,
                            ) {
                                Text(stringResource(R.string.capture_start))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun incompleteReasonString(reason: CaptureIncompleteReason?): Int = when (reason) {
    CaptureIncompleteReason.SCALE_DISCONNECTED -> R.string.diagnostics_reason_disconnected
    CaptureIncompleteReason.SESSION_SIZE_LIMIT -> R.string.diagnostics_reason_size_limit
    CaptureIncompleteReason.SESSION_DURATION_LIMIT -> R.string.diagnostics_reason_duration_limit
    CaptureIncompleteReason.WRITER_OVERRUN -> R.string.diagnostics_reason_writer_overrun
    CaptureIncompleteReason.STORAGE_ERROR -> R.string.diagnostics_reason_storage
    CaptureIncompleteReason.PROCESS_INTERRUPTED, null -> R.string.diagnostics_reason_interrupted
}
