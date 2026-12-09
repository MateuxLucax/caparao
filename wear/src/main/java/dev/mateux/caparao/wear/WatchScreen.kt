package dev.mateux.caparao.wear

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.EdgeButtonSize
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ProgressIndicatorDefaults
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimeSource
import androidx.wear.compose.material3.TimeText
import androidx.wear.compose.material3.TimeTextDefaults
import dev.mateux.caparao.watch.WatchGuide
import dev.mateux.caparao.watch.WatchSnapshot
import dev.mateux.caparao.watch.WatchState
import dev.mateux.caparao.watch.WatchStepKind

@Composable
fun WatchScreen(
    snapshot: WatchSnapshot?,
    onTare: () -> Unit,
    onTimer: () -> Unit,
    onReset: () -> Unit,
    timeSource: TimeSource = TimeTextDefaults.rememberTimeSource(TimeTextDefaults.timeFormat()),
) {
    MaterialTheme(colorScheme = BrandWatchColors) {
        AppScaffold(timeText = { TimeText(timeSource = timeSource) }) {
            val tare = snapshot != null && snapshot.state != WatchState.DISCONNECTED && snapshot.state != WatchState.BREWING
            ScreenScaffold {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    pourProgress(snapshot)?.let { progress ->
                        val pace = snapshot?.guide?.let { paceLabel(it) }
                        CircularProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxSize().semantics { if (pace != null) stateDescription = pace },
                            colors = ProgressIndicatorDefaults.colors(indicatorColor = paceColor(snapshot?.guide?.paceMs)),
                        )
                    }
                    Box(
                        Modifier.fillMaxSize().padding(start = 28.dp, end = 28.dp, bottom = if (tare) 28.dp else 0.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            snapshot == null -> Message(stringResource(R.string.open_on_phone))
                            snapshot.state == WatchState.DISCONNECTED -> Message(stringResource(R.string.scale_disconnected))
                            else -> Readout(snapshot, onTimer, onReset)
                        }
                    }
                    if (tare) {
                        EdgeButton(onClick = onTare, modifier = Modifier.align(Alignment.BottomCenter), buttonSize = EdgeButtonSize.Small) {
                            Icon(painterResource(R.drawable.ic_tare), contentDescription = stringResource(R.string.tare))
                        }
                    }
                }
            }
        }
    }
}

private fun pourProgress(snapshot: WatchSnapshot?): Float? {
    if (snapshot?.state != WatchState.BREWING) return null
    val target = snapshot.guide?.targetGrams?.takeIf { it > 0f } ?: return null
    return (snapshot.weightGrams / target).coerceIn(0f, 1f)
}

@Composable
private fun Message(text: String) {
    Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun Readout(snapshot: WatchSnapshot, onTimer: () -> Unit, onReset: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val label = when (snapshot.state) {
            WatchState.SCALE -> null
            WatchState.READY -> stringResource(R.string.state_ready)
            WatchState.DONE -> stringResource(R.string.state_done)
            else -> snapshot.guide?.let { stepLabel(it) } ?: WatchFormat.flow(snapshot.flowGramsPerSecond)
        }
        if (label != null) {
            Text(
                label,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
        WeightReadout(snapshot.weightGrams)
        val time = WatchFormat.time(snapshot.elapsedMs)
        val timeStyle = MaterialTheme.typography.titleLarge
        if (snapshot.state == WatchState.SCALE) {
            Row(
                Modifier.clip(CircleShape).combinedClickable(
                    onClickLabel = stringResource(if (snapshot.timerRunning) R.string.timer_pause else R.string.timer_start),
                    onLongClickLabel = stringResource(R.string.timer_reset),
                    onLongClick = onReset,
                    onClick = onTimer,
                ).padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(if (snapshot.timerRunning) R.drawable.ic_pause else R.drawable.ic_play_arrow),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(4.dp))
                Text(time, style = timeStyle, color = MaterialTheme.colorScheme.primary)
            }
        } else {
            Text(time, style = timeStyle, color = MaterialTheme.colorScheme.primary)
        }
        val due = WatchFormat.nextStepDueMs(snapshot)
        if (due != null) {
            Text(stringResource(R.string.guide_due_in, WatchFormat.seconds(due)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WeightReadout(weightGrams: Float) {
    val number = WatchFormat.weight(weightGrams)
    val unit = stringResource(R.string.unit_grams)
    val spokenWeight = stringResource(R.string.weight_grams, number, unit)
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val numberStyle = MaterialTheme.typography.displayLarge.copy(
            fontSize = MAX_WEIGHT_SP.sp,
            fontWeight = FontWeight.Medium,
        )
        val unitStyle = MaterialTheme.typography.titleLarge
        val numberWidth = textMeasurer.measure(number, style = numberStyle, maxLines = 1, softWrap = false).size.width
        val unitWidth = textMeasurer.measure(unit, style = unitStyle, maxLines = 1, softWrap = false).size.width
        val availableNumberWidth = with(density) { maxWidth.toPx() - 6.dp.toPx() } - unitWidth
        val fontSize = (MAX_WEIGHT_SP * availableNumberWidth / numberWidth).coerceIn(MIN_WEIGHT_SP, MAX_WEIGHT_SP)
        Row(
            Modifier.semantics(mergeDescendants = true) { contentDescription = spokenWeight },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                number,
                style = numberStyle.copy(fontSize = fontSize.sp),
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.width(4.dp))
            Text(unit, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun stepLabel(guide: WatchGuide): String {
    if (guide.index == guide.count && guide.kind == WatchStepKind.WAIT) {
        return stringResource(if (guide.paceMs == 0L) R.string.guide_press_serve else R.string.guide_remove_press)
    }
    if (guide.index >= guide.count || guide.kind == null) return stringResource(R.string.guide_all_done)
    val name = when (guide.kind) {
        WatchStepKind.BLOOM -> stringResource(R.string.step_bloom)
        WatchStepKind.POUR -> stringResource(R.string.step_pour)
        WatchStepKind.WAIT -> stringResource(R.string.step_wait)
        WatchStepKind.SWIRL -> stringResource(R.string.step_swirl)
        WatchStepKind.PRESS -> stringResource(R.string.step_press)
        WatchStepKind.STIR -> stringResource(R.string.step_stir)
        null -> ""
    }
    val step = guide.targetGrams?.let { WatchFormat.wholeGrams(it) } ?: name
    return stringResource(R.string.step_of, guide.index + 1, guide.count, step)
}

@Composable
private fun paceLabel(guide: WatchGuide): String? {
    val pace = guide.paceMs ?: return null
    return when {
        pace < -ON_TIME_MS -> stringResource(R.string.pace_ahead, WatchFormat.seconds(-pace))
        pace > ON_TIME_MS -> stringResource(R.string.pace_behind, WatchFormat.seconds(pace))
        else -> stringResource(R.string.pace_on_time)
    }
}

@Composable
private fun paceColor(pace: Long?): Color = when {
    pace == null -> MaterialTheme.colorScheme.primary
    pace < -ON_TIME_MS -> AHEAD
    pace > ON_TIME_MS -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.primary
}

internal val BrandWatchColors = ColorScheme(
    primary = Color(0xFFFFB59D),
    primaryDim = Color(0xFFE89A6E),
    primaryContainer = Color(0xFF6F2A12),
    onPrimary = Color(0xFF561F0A),
    onPrimaryContainer = Color(0xFFFFDBCF),
    secondary = Color(0xFFE7BDAE),
    secondaryContainer = Color(0xFF5D4035),
    onSecondary = Color(0xFF442A20),
    onSecondaryContainer = Color(0xFFFFDBCF),
    tertiary = Color(0xFFD7C58D),
    tertiaryContainer = Color(0xFF524619),
    onTertiary = Color(0xFF3A3004),
    onTertiaryContainer = Color(0xFFF4E1A7),
    surfaceContainerLow = Color(0xFF1C1918),
    surfaceContainer = Color(0xFF211E1C),
    surfaceContainerHigh = Color(0xFF2C2826),
    onSurface = Color(0xFFE8E2DE),
    onSurfaceVariant = Color(0xFFACA59F),
    outline = Color(0xFF857D78),
    outlineVariant = Color(0xFF4A4541),
)

private val AHEAD = Color(0xFFF0C46C)

private const val ON_TIME_MS = 5_000L
private const val MIN_WEIGHT_SP = 36f
private const val MAX_WEIGHT_SP = 52f
