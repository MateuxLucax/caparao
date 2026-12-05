package dev.mateux.caparao.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import android.widget.Toast
import android.app.TimePickerDialog
import java.text.DateFormat
import java.util.Date
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import androidx.compose.ui.res.pluralStringResource
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.brew.allPrepSteps
import dev.mateux.caparao.ui.components.label
import dev.mateux.caparao.data.diagnostics.CaptureIncompleteReason
import dev.mateux.caparao.data.diagnostics.CaptureWriterState
import dev.mateux.caparao.data.local.SettingsStore
import dev.mateux.caparao.data.local.VibrationTarget
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.ui.components.AppActions
import dev.mateux.caparao.ui.components.ChoiceGroup
import dev.mateux.caparao.ui.components.CopyLogButton
import dev.mateux.caparao.ui.components.ScaleErrorCard
import dev.mateux.caparao.ui.components.ScaleStatusRow
import dev.mateux.caparao.ui.server.ServerForm
import dev.mateux.caparao.ui.components.StatusLine
import dev.mateux.caparao.ui.server.ServerCheck
import dev.mateux.caparao.ui.server.ServerViewModel
import dev.mateux.caparao.ui.server.rememberLocalNetworkAccess
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.format.label
import dev.mateux.caparao.ui.format.title
import dev.mateux.caparao.ui.format.message
import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.animationsOff
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class SettingsDetail { Scale, Server, Diagnostics, PrepSteps }

/** Everyday controls stay on the list; longer controls open a Navigation 3 entry. */
@Composable
fun SettingsScreen(
    server: ServerViewModel,
    scale: ScaleStatusViewModel,
    targets: TargetRatioViewModel,
    diagnostics: CaptureViewModel,
    actions: AppActions, versionName: String,
    onOpen: (SettingsDetail) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scaleState by scale.uiState.collectAsStateWithLifecycle()
    val sync by server.syncStatus.collectAsStateWithLifecycle()
    val capture by diagnostics.uiState.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val noBrowser = stringResource(R.string.settings_no_browser)
    var ratingReminderDelay by rememberSaveable { mutableIntStateOf(targets.ratingReminderDelayMinutes) }
    var bedtimeMinutes by rememberSaveable { mutableIntStateOf(targets.bedtimeMinutes) }
    var editRatingReminderDelay by rememberSaveable { mutableStateOf(false) }
    var permissionGranted by remember { mutableStateOf(actions.bluetoothPermissionGranted()) }
    LifecycleResumeEffect(Unit) {
        permissionGranted = actions.bluetoothPermissionGranted()
        onPauseOrDispose {}
    }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = Spacing.small),
    ) {
        SettingsSection(R.string.settings_brewing)
        SettingsRow(stringResource(R.string.section_scale), subtitle = when {
            !permissionGranted -> stringResource(R.string.settings_allow_nearby)
            scaleState.scale is ScaleState.Failed -> stringResource((scaleState.scale as ScaleState.Failed).error.title)
            scaleState.scale is ScaleState.Connected -> stringResource(R.string.scale_connected) +
                ((scaleState.scale as ScaleState.Connected).battery?.let { " · " + stringResource(R.string.battery_percent, it.percent) } ?: "")
            else -> stringResource(scaleState.scale.label)
        }, onClick = { onOpen(SettingsDetail.Scale) })
        // Read again each time the list shows, so it reflects what the Preparation steps screen just changed.
        val prepOff = PREP_MODES.sumOf { mode -> allPrepSteps(mode).count { it.optional && it.name in targets.hiddenPrepSteps(mode) } }
        SettingsRow(
            stringResource(R.string.settings_prep_steps),
            subtitle = if (prepOff == 0) stringResource(R.string.settings_prep_steps_all)
            else pluralStringResource(R.plurals.settings_prep_steps_off, prepOff, prepOff),
            onClick = { onOpen(SettingsDetail.PrepSteps) },
            testTag = "prep-steps",
        )
        GuideAlertsSection(targets)
        SettingsRow(
            stringResource(R.string.rating_reminder_settings),
            subtitle = stringResource(R.string.rating_reminder_delay_value, ratingReminderDelay),
            onClick = { editRatingReminderDelay = true },
            testTag = "rating-reminder-delay",
        )
        if (editRatingReminderDelay) {
            var selectedDelay by rememberSaveable { mutableFloatStateOf(ratingReminderDelay.toFloat()) }
            AlertDialog(
                onDismissRequest = { editRatingReminderDelay = false },
                title = { Text(stringResource(R.string.rating_reminder_delay_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        Text(stringResource(R.string.rating_reminder_delay_value, selectedDelay.roundToInt()))
                        Slider(
                            value = selectedDelay,
                            onValueChange = { selectedDelay = it.roundToInt().toFloat() },
                            valueRange = SettingsStore.MIN_RATING_REMINDER_DELAY_MINUTES.toFloat()..SettingsStore.MAX_RATING_REMINDER_DELAY_MINUTES.toFloat(),
                            steps = SettingsStore.MAX_RATING_REMINDER_DELAY_MINUTES - SettingsStore.MIN_RATING_REMINDER_DELAY_MINUTES - 1,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.rating_reminder_delay_value, SettingsStore.MIN_RATING_REMINDER_DELAY_MINUTES))
                            Text(stringResource(R.string.rating_reminder_delay_value, SettingsStore.MAX_RATING_REMINDER_DELAY_MINUTES))
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        ratingReminderDelay = selectedDelay.roundToInt().coerceIn(
                            SettingsStore.MIN_RATING_REMINDER_DELAY_MINUTES,
                            SettingsStore.MAX_RATING_REMINDER_DELAY_MINUTES,
                        )
                        targets.ratingReminderDelayMinutes = ratingReminderDelay
                        editRatingReminderDelay = false
                    }) { Text(stringResource(R.string.save)) }
                },
                dismissButton = {
                    TextButton(onClick = { editRatingReminderDelay = false }) { Text(stringResource(R.string.cancel)) }
                },
            )
        }
        SettingsSection(R.string.settings_analytics)
        SettingsRow(
            stringResource(R.string.analytics_bedtime), subtitle = "%02d:%02d".format(bedtimeMinutes / 60, bedtimeMinutes % 60),
            onClick = {
                TimePickerDialog(context, { _, hour, minute ->
                    bedtimeMinutes = hour * 60 + minute
                    targets.bedtimeMinutes = bedtimeMinutes
                }, bedtimeMinutes / 60, bedtimeMinutes % 60, true).show()
            },
            testTag = "bedtime",
        )
        SettingsSection(R.string.settings_your_data)
        SettingsRow(stringResource(R.string.section_server), subtitle = when {
            !sync.serverConfigured -> stringResource(R.string.local_only)
            sync.lastError != null -> stringResource(sync.lastError!!.kind.message)
            sync.lastSyncMs > 0 -> stringResource(R.string.last_sync, Format.dateTime(sync.lastSyncMs, locale))
            else -> stringResource(R.string.nothing_synced_yet)
        }, onClick = { onOpen(SettingsDetail.Server) })
        if (diagnostics.available) SettingsRow(stringResource(R.string.section_diagnostics), subtitle = stringResource(when {
            capture.capture is CaptureWriterState.Recording -> R.string.capture_running
            capture.optedIn -> R.string.settings_on
            else -> R.string.settings_off
        }), onClick = { onOpen(SettingsDetail.Diagnostics) })
        SettingsSection(R.string.settings_app)
        SettingsRow(
            stringResource(R.string.section_about),
            subtitle = stringResource(R.string.settings_about, versionName),
            onClick = {
                runCatching { uriHandler.openUri("https://github.com/MateuxLucax/caparao") }
                    .onFailure { Toast.makeText(context, noBrowser, Toast.LENGTH_SHORT).show() }
            },
        )
    }
}

/** A section title, aligned with the row text and spaced off the section above. */
@Composable
private fun SettingsSection(@StringRes title: Int) {
    Text(
        stringResource(title),
        Modifier.fillMaxWidth().padding(start = Spacing.large, end = Spacing.large, top = Spacing.extraLarge, bottom = Spacing.small).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** One setting row: same padding, height and text styles for switches and navigation alike. */
@Composable
private fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    checked: Boolean? = null,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
    /** A fixed value at the end, for a row that can't change. */
    value: String? = null,
) {
    val interaction = when {
        onCheckedChange != null -> Modifier.toggleable(checked == true, role = Role.Switch, onValueChange = onCheckedChange)
        onClick != null -> Modifier.clickable(role = Role.Button, onClick = onClick)
        else -> Modifier
    }
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).then(interaction)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = Spacing.large, vertical = Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        when {
            value != null -> {
                Spacer(Modifier.width(Spacing.large))
                Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            checked != null -> {
                Spacer(Modifier.width(Spacing.large))
                Switch(
                    checked = checked,
                    onCheckedChange = null,
                    thumbContent = if (checked) {
                        { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(SwitchDefaults.IconSize)) }
                    } else {
                        null
                    },
                )
            }
            onClick != null -> {
                Spacer(Modifier.width(Spacing.large))
                Icon(painterResource(R.drawable.ic_arrow_forward), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDetailScreen(
    detail: SettingsDetail, server: ServerViewModel, scale: ScaleStatusViewModel,
    diagnostics: CaptureViewModel, targets: TargetRatioViewModel, actions: AppActions, onClose: () -> Unit,
) {
    val title = stringResource(when (detail) {
        SettingsDetail.Scale -> R.string.section_scale
        SettingsDetail.Server -> R.string.section_server
        SettingsDetail.Diagnostics -> R.string.section_diagnostics
        SettingsDetail.PrepSteps -> R.string.settings_prep_steps
    })
    Scaffold(topBar = {
        TopAppBar(title = { Text(title, style = MaterialTheme.typography.titleLargeEmphasized) }, navigationIcon = {
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = onClose) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
            }
        })
    }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(vertical = Spacing.large),
            verticalArrangement = Arrangement.spacedBy(Spacing.large),
        ) {
            when (detail) {
                SettingsDetail.Scale -> Column(Modifier.padding(horizontal = Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.large)) {
                    ScaleSection(scale, actions)
                    PermissionsSection(actions)
                }
                SettingsDetail.Server -> Column(Modifier.padding(horizontal = Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.large)) {
                    ServerSection(server, actions)
                }
                SettingsDetail.Diagnostics -> if (diagnostics.available) DiagnosticsSection(diagnostics)
                SettingsDetail.PrepSteps -> Column { PrepStepsSection(targets) }
            }
        }
    }
}

/** The editable server: the shared form, Save and Remove server. */
@Composable
private fun ServerSection(viewModel: ServerViewModel, actions: AppActions) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Text(
        stringResource(R.string.server_detail_text),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    var url by rememberSaveable { mutableStateOf(viewModel.savedUrl) }
    var token by rememberSaveable { mutableStateOf(viewModel.savedToken) }
    val scope = rememberCoroutineScope()
    val localNetworkAccess = rememberLocalNetworkAccess(viewModel::isLocalNetworkBlocked, actions)
    val changed = url.trim() != viewModel.savedUrl || token.trim() != viewModel.savedToken
    ServerForm(viewModel, url, { url = it }, token, { token = it }, actions)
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
                // Check the host, then ask for local network access now, while the user is here; the worker can't ask.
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

/** Nearby devices (Bluetooth): granted or not, re-checked when the app comes back from the system settings. */
@Composable
private fun PermissionsSection(actions: AppActions) {
    var granted by remember { mutableStateOf(actions.bluetoothPermissionGranted()) }
    LifecycleResumeEffect(Unit) {
        granted = actions.bluetoothPermissionGranted()
        onPauseOrDispose {}
    }
    val scope = rememberCoroutineScope()
    if (!granted) {
        Button(shapes = ButtonDefaults.shapes(), onClick = {
            scope.launch {
                // After a "don't ask again", the request returns at once without a dialog: the settings are the way.
                granted = actions.requestBluetoothPermissions()
                if (!granted) actions.openAppSettings()
            }
        }) { Text(stringResource(R.string.allow_bluetooth)) }
    }
}

/** The connection with what went wrong, Reconnect and the debug log. */
@Composable
private fun ScaleSection(viewModel: ScaleStatusViewModel, actions: AppActions) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ScaleStatusRow(state.scale)
    (state.scale as? ScaleState.Failed)?.let { ScaleErrorCard(it.error, it.retrying, actions, viewModel::reconnect) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        TextButton(shapes = ButtonDefaults.shapes(), onClick = viewModel::reconnect) { Text(stringResource(R.string.reconnect)) }
        CopyLogButton(state.log)
    }
}

/** The modes in the order Settings lists their preparation steps. */
private val PREP_MODES = listOf(BrewMode.ESPRESSO, BrewMode.FILTER, BrewMode.FRENCH_PRESS)

/**
 * One switch per preparation screen, grouped by mode (#571). Grind has none: it always stays, as the grind setting
 * lives there.
 */
@Composable
private fun PrepStepsSection(viewModel: TargetRatioViewModel) {
    Text(
        stringResource(R.string.settings_prep_steps_text),
        Modifier.padding(horizontal = Spacing.large),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    PREP_MODES.forEach { mode ->
        var hidden by remember(mode) { mutableStateOf(viewModel.hiddenPrepSteps(mode)) }
        SettingsSection(mode.label)
        allPrepSteps(mode).forEach { step ->
            if (step.optional) {
                SettingsRow(
                    stringResource(step.label),
                    checked = step.name !in hidden,
                    onCheckedChange = { shown ->
                        viewModel.setPrepStepShown(mode, step, shown)
                        hidden = viewModel.hiddenPrepSteps(mode)
                    },
                    testTag = "prep-${mode.name.lowercase()}-${step.name.lowercase().replace('_', '-')}",
                )
            } else {
                SettingsRow(stringResource(step.label), value = stringResource(R.string.settings_prep_step_always))
            }
        }
    }
}

/** Vibration and sound for the guided brew; the visual cue is always on. */
@Composable
private fun GuideAlertsSection(viewModel: TargetRatioViewModel) {
    var vibrate by rememberSaveable { mutableStateOf(viewModel.guideVibration) }
    var sound by rememberSaveable { mutableStateOf(viewModel.guideSound) }
    SettingsRow(stringResource(R.string.guide_sound), checked = sound, onCheckedChange = { sound = it; viewModel.guideSound = it })
    SettingsRow(stringResource(R.string.guide_vibration), checked = vibrate, onCheckedChange = { vibrate = it; viewModel.guideVibration = it })
    AnimatedVisibility(vibrate, enter = fadeIn(Motion.standardOrSnap(animationsOff())) + expandVertically(Motion.standardOrSnap(animationsOff())), exit = fadeOut(Motion.standardOrSnap(animationsOff())) + shrinkVertically(Motion.standardOrSnap(animationsOff()))) {
        var on by rememberSaveable { mutableStateOf(viewModel.guideVibrationOn) }
        ChoiceGroup(
            VibrationTarget.entries,
            selected = on,
            onSelect = { on = it; viewModel.guideVibrationOn = it },
            modifier = Modifier.padding(start = Spacing.large, end = Spacing.large, bottom = Spacing.small),
            label = {
                stringResource(
                    when (it) {
                        VibrationTarget.PHONE -> R.string.vibrate_on_phone
                        VibrationTarget.WATCH -> R.string.vibrate_on_watch
                        VibrationTarget.BOTH -> R.string.vibrate_on_both
                    },
                )
            },
        )
    }
}

/** Opt-in diagnostics upload and capture of the next brew. */
@Composable
private fun DiagnosticsSection(viewModel: CaptureViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val capture = state.capture
    val still = animationsOff()
    SettingsRow(
        stringResource(R.string.diagnostics_on),
        checked = state.optedIn,
        onCheckedChange = viewModel::setOptedIn,
        testTag = "diagnostics-opt-in",
    )
    Column(Modifier.padding(horizontal = Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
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
        Column(Modifier.padding(horizontal = Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(stringResource(R.string.capture_title), style = MaterialTheme.typography.titleMedium)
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
                var elapsedSeconds by remember(capture.startedAtEpochMillis) { mutableStateOf(0L) }
                LaunchedEffect(capture.startedAtEpochMillis) {
                    while (true) {
                        elapsedSeconds = ((System.currentTimeMillis() - capture.startedAtEpochMillis) / 1000).coerceAtLeast(0)
                        delay(1_000)
                    }
                }
                Text(stringResource(R.string.capture_elapsed, elapsedSeconds / 60, elapsedSeconds % 60))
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
