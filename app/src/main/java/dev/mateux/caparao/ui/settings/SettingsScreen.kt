package dev.mateux.caparao.ui.settings

import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import dev.mateux.caparao.brew.allPrepSteps
import dev.mateux.caparao.data.diagnostics.CaptureWriterState
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.ui.components.AppActions
import dev.mateux.caparao.ui.components.AppTopBar
import dev.mateux.caparao.ui.components.CookieShape
import dev.mateux.caparao.ui.components.EnergyHaze
import dev.mateux.caparao.ui.components.HazeState
import dev.mateux.caparao.ui.components.groupedShape
import dev.mateux.caparao.ui.components.scaleHaze
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.format.label
import dev.mateux.caparao.ui.format.message
import dev.mateux.caparao.ui.format.title
import dev.mateux.caparao.ui.server.ServerViewModel
import dev.mateux.caparao.ui.theme.LocalChromeExperiment
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.flex

enum class SettingsDetail { Scale, Server, Diagnostics, PrepSteps, Alerts }

@Composable
fun SettingsScreen(
    server: ServerViewModel,
    scale: ScaleStatusViewModel,
    targets: SettingsViewModel,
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
    var sheet by rememberSaveable { mutableStateOf<SettingsSheet?>(null) }
    var permissionGranted by remember { mutableStateOf(actions.bluetoothPermissionGranted()) }
    LifecycleResumeEffect(Unit) {
        permissionGranted = actions.bluetoothPermissionGranted()
        onPauseOrDispose {}
    }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.large, vertical = Spacing.small),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        ScaleCard(scaleState.scale, permissionGranted) { onOpen(SettingsDetail.Scale) }
        SettingsGroup(R.string.settings_brewing) {
            val prepOff = PREP_MODES.sumOf { mode -> allPrepSteps(mode).count { it.optional && it.name in targets.hiddenPrepSteps(mode) } }
            SettingsRow(
                stringResource(R.string.settings_prep_steps),
                icon = R.drawable.ic_receipt_long,
                value = if (prepOff == 0) stringResource(R.string.settings_prep_steps_all)
                else pluralStringResource(R.plurals.settings_prep_steps_off, prepOff, prepOff),
                index = 0, count = 3,
                onClick = { onOpen(SettingsDetail.PrepSteps) },
                testTag = "prep-steps",
            )
            SettingsRow(
                stringResource(R.string.settings_sound_vibration),
                icon = R.drawable.ic_volume_up,
                value = listOfNotNull(
                    stringResource(R.string.guide_sound).takeIf { targets.guideSound },
                    stringResource(R.string.guide_vibration).takeIf { targets.guideVibration },
                ).joinToString(" · ").ifEmpty { stringResource(R.string.settings_off) },
                index = 1, count = 3,
                onClick = { onOpen(SettingsDetail.Alerts) },
                testTag = "sound-vibration",
            )
            SettingsRow(
                stringResource(R.string.rating_reminder_settings),
                icon = R.drawable.ic_notifications,
                value = stringResource(R.string.rating_reminder_delay_value, ratingReminderDelay),
                index = 2, count = 3,
                onClick = { sheet = SettingsSheet.Reminder },
                testTag = "rating-reminder-delay",
            )
        }
        SettingsGroup(R.string.settings_analytics) {
            SettingsRow(
                stringResource(R.string.analytics_bedtime),
                icon = R.drawable.ic_bedtime,
                value = clock(bedtimeMinutes),
                onClick = { sheet = SettingsSheet.Bedtime },
                testTag = "bedtime",
            )
        }
        SettingsGroup(R.string.settings_your_data) {
            val rows = if (diagnostics.available) 2 else 1
            SettingsRow(
                stringResource(R.string.section_server),
                icon = R.drawable.ic_cloud_upload,
                value = when {
                    !sync.serverConfigured -> stringResource(R.string.local_only)
                    sync.lastError != null -> stringResource(sync.lastError!!.kind.message)
                    sync.lastSyncMs > 0 -> stringResource(R.string.last_sync, Format.dateTime(sync.lastSyncMs, locale))
                    else -> stringResource(R.string.nothing_synced_yet)
                },
                index = 0, count = rows,
                onClick = { onOpen(SettingsDetail.Server) },
            )
            if (diagnostics.available) {
                SettingsRow(
                    stringResource(R.string.section_diagnostics),
                    icon = R.drawable.ic_bug_report,
                    value = stringResource(when {
                        capture.capture is CaptureWriterState.Recording -> R.string.capture_running
                        capture.optedIn -> R.string.settings_on
                        else -> R.string.settings_off
                    }),
                    index = 1, count = rows,
                    onClick = { onOpen(SettingsDetail.Diagnostics) },
                )
            }
        }
        SettingsGroup(R.string.settings_app) {
            LocalChromeExperiment.current?.let { experiment ->
                val grayscale by experiment.grayscale.collectAsStateWithLifecycle()
                SettingsRow(
                    stringResource(R.string.settings_grayscale_chrome),
                    icon = R.drawable.ic_bug_report,
                    value = stringResource(R.string.settings_grayscale_chrome_text),
                    index = 0, count = 2,
                    checked = grayscale,
                    onCheckedChange = experiment.setGrayscale,
                    testTag = "grayscale-chrome",
                )
            }
            SettingsRow(
                stringResource(R.string.section_about),
                icon = R.drawable.ic_info,
                value = stringResource(R.string.settings_about, versionName),
                index = if (LocalChromeExperiment.current != null) 1 else 0,
                count = if (LocalChromeExperiment.current != null) 2 else 1,
                onClick = {
                    runCatching { uriHandler.openUri("https://github.com/MateuxLucax/caparao") }
                        .onFailure { Toast.makeText(context, noBrowser, Toast.LENGTH_SHORT).show() }
                },
            )
        }
    }
    when (sheet) {
        SettingsSheet.Reminder -> ReminderSheet(ratingReminderDelay, onDismiss = { sheet = null }) {
            ratingReminderDelay = it
            targets.ratingReminderDelayMinutes = it
            sheet = null
        }
        SettingsSheet.Bedtime -> BedtimeSheet(bedtimeMinutes, onDismiss = { sheet = null }) {
            bedtimeMinutes = it
            targets.bedtimeMinutes = it
            sheet = null
        }
        null -> Unit
    }
}

internal enum class SettingsSheet { Reminder, Bedtime }

internal fun clock(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

@Composable
private fun ScaleCard(scale: ScaleState, permissionGranted: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val battery = (scale as? ScaleState.Connected)?.battery
    val line = when {
        !permissionGranted -> stringResource(R.string.settings_allow_nearby)
        battery != null -> stringResource(R.string.battery) + " " + stringResource(R.string.battery_percent, battery.percent)
        else -> null
    }
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(colors.primaryContainer)
            .clickable(role = Role.Button, onClick = onClick).testTag("settings-scale"),
    ) {
        EnergyHaze(scaleHaze(scale) ?: HazeState.IDLE, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(36.dp))
        Row(
            Modifier.fillMaxWidth().padding(start = Spacing.large, end = Spacing.large, top = Spacing.large, bottom = Spacing.extraLarge),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                CookieShape(Modifier.matchParentSize(), colors.primary)
                if (battery != null) {
                    Text(stringResource(R.string.battery_percent, battery.percent), style = flex(650).copy(fontSize = 14.sp), color = colors.onPrimary)
                } else {
                    Icon(painterResource(R.drawable.ic_scale), null, Modifier.size(24.dp), tint = colors.onPrimary)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.section_scale), style = MaterialTheme.typography.labelLarge, color = colors.onPrimaryContainer.copy(alpha = 0.8f))
                Text(
                    stringResource(if (scale is ScaleState.Failed) scale.error.title else scale.label),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onPrimaryContainer,
                )
                line?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onPrimaryContainer) }
            }
            Icon(painterResource(R.drawable.ic_arrow_forward), null, tint = colors.onPrimaryContainer)
        }
    }
}

@Composable
internal fun SettingsGroup(@StringRes title: Int?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (title != null) {
            Text(
                stringResource(title),
                Modifier.padding(start = Spacing.small, top = Spacing.large, bottom = Spacing.small).semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        content()
    }
}

@Composable
internal fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    value: String? = null,
    index: Int = 0,
    count: Int = 1,
    checked: Boolean? = null,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = when {
        onCheckedChange != null -> Modifier.toggleable(checked == true, role = Role.Switch, onValueChange = onCheckedChange)
        onClick != null -> Modifier.clickable(role = Role.Button, onClick = onClick)
        else -> Modifier
    }
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).clip(groupedShape(index, count)).background(colors.surfaceContainer)
            .then(interaction)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = Spacing.large, vertical = Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        when {
            leading != null -> leading()
            icon != null -> Box(Modifier.size(40.dp).background(colors.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), null, Modifier.size(22.dp), tint = colors.onSecondaryContainer)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
            value?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.primary) }
        }
        when {
            checked != null -> Switch(
                checked = checked,
                onCheckedChange = null,
                thumbContent = if (checked) {
                    { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(SwitchDefaults.IconSize)) }
                } else {
                    null
                },
            )
            onClick != null -> Icon(painterResource(R.drawable.ic_arrow_forward), contentDescription = null, tint = colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun DetailTitle(title: String, modifier: Modifier = Modifier, text: String? = null) {
    Column(modifier.fillMaxWidth().padding(bottom = Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Text(
            title,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, lineHeight = 36.sp),
            color = MaterialTheme.colorScheme.onSurface,
        )
        text?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDetailScreen(
    detail: SettingsDetail, server: ServerViewModel, scale: ScaleStatusViewModel,
    diagnostics: CaptureViewModel, targets: SettingsViewModel, actions: AppActions, onClose: () -> Unit,
) {
    Scaffold(topBar = { AppTopBar(null, onBack = onClose) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(start = Spacing.large, end = Spacing.large, bottom = Spacing.extraLarge),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            when (detail) {
                SettingsDetail.Scale -> ScaleSection(scale, actions)
                SettingsDetail.Server -> ServerSection(server, actions)
                SettingsDetail.Diagnostics -> if (diagnostics.available) DiagnosticsSection(diagnostics)
                SettingsDetail.PrepSteps -> PrepStepsSection(targets)
                SettingsDetail.Alerts -> GuideAlertsSection(targets)
            }
        }
    }
}
