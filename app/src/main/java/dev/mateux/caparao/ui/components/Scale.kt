package dev.mateux.caparao.ui.components

import android.content.ClipData
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import dev.mateux.caparao.ui.format.Format
import kotlin.math.max
import dev.mateux.caparao.model.ScaleError
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.ui.components.AppActions
import dev.mateux.caparao.ui.format.hint
import dev.mateux.caparao.ui.format.label
import dev.mateux.caparao.ui.format.title
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.animationsOff
import kotlinx.coroutines.launch

@Composable
fun ScaleStatusIcon(state: ScaleState, modifier: Modifier = Modifier) {
    val (icon, tint) = when (state) {
        is ScaleState.Connected -> R.drawable.ic_bluetooth_connected to MaterialTheme.colorScheme.primary
        ScaleState.Searching, ScaleState.Connecting -> R.drawable.ic_bluetooth_searching to MaterialTheme.colorScheme.onSurfaceVariant
        is ScaleState.Failed -> R.drawable.ic_error to MaterialTheme.colorScheme.error
        ScaleState.Idle -> R.drawable.ic_bluetooth_disabled to MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }
    Icon(painterResource(icon), stringResource(state.label), modifier, tint = tint)
}

@Composable
fun ScaleBatteryStatus(state: ScaleState, modifier: Modifier = Modifier) {
    val battery = (state as? ScaleState.Connected)?.battery ?: return
    val low = battery.percent <= 20
    val description = stringResource(R.string.scale_battery_accessibility, battery.percent)
    Row(
        modifier.padding(end = Spacing.small).testTag(if (low) "scale-battery-low" else "scale-battery-normal").clearAndSetSemantics {
            contentDescription = description
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(if (low) R.drawable.ic_battery_low else R.drawable.ic_battery_full),
            null,
            tint = if (low) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(stringResource(R.string.battery_percent, battery.percent), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun ScaleErrorCard(error: ScaleError, retrying: Boolean, actions: AppActions, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(stringResource(error.title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
            Text(stringResource(error.hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            when {
                error == ScaleError.BLUETOOTH_OFF -> Button(shapes = ButtonDefaults.shapes(), onClick = actions.enableBluetooth) { Text(stringResource(R.string.turn_on_bluetooth)) }
                error == ScaleError.PERMISSION_MISSING -> Button(shapes = ButtonDefaults.shapes(), onClick = actions.openAppSettings) { Text(stringResource(R.string.open_app_settings)) }
                retrying -> Text(stringResource(R.string.retrying), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                else -> TextButton(shapes = ButtonDefaults.shapes(), onClick = onRetry) { Text(stringResource(R.string.retry)) }
            }
        }
    }
}

@Composable
fun CopyLogButton(log: List<String>) {
    if (log.isEmpty()) return
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by rememberSaveable { mutableStateOf(false) }
    TextButton(shapes = ButtonDefaults.shapes(), onClick = {
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Caparaó log", log.joinToString("\n"))))
            copied = true
        }
    }) {
        Icon(painterResource(if (copied) R.drawable.ic_check_circle else R.drawable.ic_content_copy), null, Modifier.size(18.dp))
        Spacer(Modifier.size(Spacing.small))
        Text(stringResource(if (copied) R.string.log_copied else R.string.copy_log))
    }
}

@Composable
fun ScalePanel(weightGrams: Double?, modifier: Modifier = Modifier, height: Dp = 200.dp, haze: HazeState = HazeState.IDLE) {
    val locale = LocalConfiguration.current.locales[0]
    val live = weightGrams != null
    val grams = weightGrams ?: 0.0
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        if (live && grams >= 0.5) {
            EnergyBrewSurface(SurfaceState.SETTLING, grams, max(grams * 1.6, 400.0), emptyList(), emptyList(), Modifier.matchParentSize(), showMark = false)
        } else if (!live && haze == HazeState.THINK) {
            EnergyHaze(haze, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(if (haze == HazeState.THINK) 80.dp else 56.dp))
        }
        HugeNumber(
            Format.grams(grams, locale),
            stringResource(R.string.unit_grams),
            Modifier.padding(Spacing.large).testTag("scale-panel-weight"),
            color = if (live) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
        )
    }
}
