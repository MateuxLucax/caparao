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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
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
import dev.mateux.caparao.ui.components.AppTopBar
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import androidx.compose.ui.res.pluralStringResource
import dev.mateux.caparao.brew.allPrepSteps
import dev.mateux.caparao.ui.components.label
import dev.mateux.caparao.data.diagnostics.CaptureWriterState
import dev.mateux.caparao.data.local.SettingsStore
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.ui.components.AppActions
import dev.mateux.caparao.ui.server.ServerViewModel
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.format.label
import dev.mateux.caparao.ui.format.title
import dev.mateux.caparao.ui.format.message
import dev.mateux.caparao.ui.theme.Spacing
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
internal fun SettingsSection(@StringRes title: Int) {
    Text(
        stringResource(title),
        Modifier.fillMaxWidth().padding(start = Spacing.large, end = Spacing.large, top = Spacing.extraLarge, bottom = Spacing.small).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** One setting row: same padding, height and text styles for switches and navigation alike. */
@Composable
internal fun SettingsRow(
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
        AppTopBar(title, onBack = onClose)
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
