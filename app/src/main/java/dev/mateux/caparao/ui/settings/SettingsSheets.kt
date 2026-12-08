package dev.mateux.caparao.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.R
import dev.mateux.caparao.data.local.RatingReminderPrefs
import dev.mateux.caparao.ui.components.CookieBadge
import dev.mateux.caparao.ui.components.GroupedRows
import dev.mateux.caparao.ui.components.HugeNumber
import dev.mateux.caparao.ui.components.StepperRow
import dev.mateux.caparao.ui.theme.Spacing
import kotlin.math.roundToInt

private const val MINUTES_PER_DAY = 24 * 60
private const val MINUTE_STEP = 5
private val BEDTIME_CHOICES = listOf(22 * 60, 23 * 60, 0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(title: String, onDismiss: () -> Unit, onSave: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Spacing.extraLarge).padding(bottom = Spacing.large),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            content()
            Row(Modifier.fillMaxWidth().padding(top = Spacing.small), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) {
                    Text(stringResource(R.string.cancel))
                }
                Button(onClick = onSave, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReminderSheet(minutes: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var selected by rememberSaveable { mutableIntStateOf(minutes) }
    val haptic = LocalHapticFeedback.current
    val min = RatingReminderPrefs.MIN_DELAY_MINUTES
    val max = RatingReminderPrefs.MAX_DELAY_MINUTES
    SettingsSheet(stringResource(R.string.rating_reminder_delay_title), onDismiss, { onSave(selected.coerceIn(min, max)) }) {
        val shown = stringResource(R.string.rating_reminder_delay_value, selected)
        HugeNumber(selected.toString(), shown.removePrefix(selected.toString()).trim())
        val sliderState = remember { SliderState(selected.toFloat(), steps = max - min - 1, trackRange = min.toFloat()..max.toFloat()) }
        SideEffect { sliderState.value = selected.toFloat() }
        Slider(
            state = sliderState,
            onValueChange = { v: Float ->
                val next = v.roundToInt().coerceIn(min, max)
                if (next != selected) {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    selected = next
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("reminder-slider").semantics { stateDescription = shown },
            thumb = { _: SliderState -> CookieBadge("", size = 32.dp, container = MaterialTheme.colorScheme.primary) },
            track = { state: SliderState -> SliderDefaults.Track(sliderState = state, drawTick = { _, _ -> }) },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.rating_reminder_delay_value, min), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.rating_reminder_delay_value, max), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun BedtimeSheet(minutes: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var selected by rememberSaveable { mutableIntStateOf(minutes) }
    val shift = { by: Int -> selected = Math.floorMod(selected + by, MINUTES_PER_DAY) }
    SettingsSheet(stringResource(R.string.analytics_bedtime), onDismiss, { onSave(selected) }) {
        HugeNumber(clock(selected), null, Modifier.testTag("bedtime-value"))
        GroupedRows {
            StepperRow(stringResource(R.string.time_hour), "%02d".format(selected / 60), { shift(-60) }, { shift(60) }, index = 0, count = 2)
            StepperRow(
                stringResource(R.string.time_minute), "%02d".format(selected % 60),
                { shift(-(selected % MINUTE_STEP).takeIf { it > 0 }.let { it ?: MINUTE_STEP }) },
                { shift(MINUTE_STEP - selected % MINUTE_STEP) },
                index = 1, count = 2,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
            BEDTIME_CHOICES.forEach { choice ->
                FilterChip(selected = selected == choice, onClick = { selected = choice }, label = { Text(clock(choice)) })
            }
        }
    }
}
