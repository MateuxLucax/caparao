package dev.mateux.caparao.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.model.ScaleError
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.ui.components.AppActions
import dev.mateux.caparao.ui.components.CookieBadge
import dev.mateux.caparao.ui.components.EnergyBrewSurface
import dev.mateux.caparao.ui.components.EnergyHaze
import dev.mateux.caparao.ui.components.EnergyHeader
import dev.mateux.caparao.ui.components.GroupedRows
import dev.mateux.caparao.ui.components.HazeState
import dev.mateux.caparao.ui.components.HugeNumber
import dev.mateux.caparao.ui.components.ModeArt
import dev.mateux.caparao.ui.components.scaleHaze
import dev.mateux.caparao.ui.components.ScaleErrorCard
import dev.mateux.caparao.ui.components.StepperRow
import dev.mateux.caparao.ui.components.Subline
import dev.mateux.caparao.ui.components.SurfaceState
import dev.mateux.caparao.ui.components.TonalRow
import dev.mateux.caparao.ui.components.label
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.Spacing
import kotlin.math.ceil
import kotlin.math.roundToInt

internal const val HOME_HAZE_STRENGTH = 0.35f

internal fun autoScale(grams: Double): Double = maxOf(250.0, ceil(grams / 250.0) * 250.0)

internal fun suggestedDose(mode: BrewMode, water: Double): Double {
    val ratio = when (mode) {
        BrewMode.ESPRESSO -> 2.0
        BrewMode.FILTER -> 16.0
        BrewMode.FRENCH_PRESS -> 15.0
    }
    return ((water / ratio) * 2).roundToInt().coerceAtLeast(1) / 2.0
}

@Composable
fun HomeScreen(viewModel: HomeViewModel, actions: AppActions, onBrew: (BrewMode) -> Unit, modifier: Modifier = Modifier, onRate: (String) -> Unit = {}, bottomInset: Dp = 0.dp) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var saving by rememberSaveable { mutableStateOf<List<Double>?>(null) }
    val saved = state.saved
    Box(modifier.fillMaxSize()) {
        if (saved != null) {
            Saved(saved, state, bottomInset, onRate = { onRate(saved.id); viewModel.closeSaved() }, onDone = viewModel::closeSaved)
        } else {
            Live(state, actions, onBrew, viewModel, bottomInset, onSave = { saving = listOf(state.brewedGrams, (state.reading?.timerSeconds ?: 0).toDouble()) })
        }
    }
    saving?.let { (water, seconds) ->
        SaveSheet(state, water, seconds.toInt(), onDismiss = { saving = null }, onSave = { free -> saving = null; viewModel.save(free) })
    }
}

@Composable
private fun Live(state: HomeUiState, actions: AppActions, onBrew: (BrewMode) -> Unit, viewModel: HomeViewModel, bottomInset: Dp, onSave: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val connected = state.scale is ScaleState.Connected
    val reading = state.reading
    val weight = reading?.weightGrams ?: 0.0
    val target = autoScale(maxOf(weight, state.curve.maxOfOrNull { it.weightGrams } ?: 0.0))
    val surface = when {
        state.timerRunning -> SurfaceState.POURING
        state.paused -> SurfaceState.SETTLING
        else -> SurfaceState.WAITING
    }
    val failed = state.scale as? ScaleState.Failed
    val searching = !connected && failed == null
    Box(Modifier.fillMaxSize()) {
        if (connected) {
            EnergyBrewSurface(surface, weight, target, emptyList(), state.curve, Modifier.matchParentSize(), showMark = false, followWeight = true)
        } else {
            EnergyHaze(
                scaleHaze(state.scale) ?: HazeState.IDLE,
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bottomInset + 64.dp),
                strength = HOME_HAZE_STRENGTH,
            )
        }
        Column(
            Modifier.fillMaxSize().padding(bottom = bottomInset).padding(horizontal = Spacing.extraLarge, vertical = Spacing.medium),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            HomeModeSelector(connected, onBrew)
            val title = when (state.scale) {
                is ScaleState.Connected -> R.string.home_scale_connected
                ScaleState.Connecting -> R.string.home_scale_connecting
                is ScaleState.Failed -> R.string.home_scale_disconnected
                else -> R.string.home_scale_searching
            }
            EnergyHeader(
                stringResource(R.string.home_scale_eyebrow),
                stringResource(title),
                Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
                titleSize = 24.sp,
                trailing = {
                    CookieBadge(
                        Format.timer(reading?.timerSeconds ?: 0),
                        Modifier.alpha(if (connected) 1f else 0.4f).testTag("live-timer"),
                        size = 64.dp,
                        container = if (state.timerRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                        content = if (state.timerRunning) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                },
            )
            if (searching) {
                Text(stringResource(R.string.home_scale_searching_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            failed?.let {
                if (it.error == ScaleError.CONNECTION_LOST) Disconnected(it.retrying, viewModel::retry) else ScaleErrorCard(it.error, it.retrying, actions, viewModel::retry)
            }
            if (failed == null) {
                Column(Modifier.alpha(if (connected) 1f else 0.4f)) {
                    HugeNumber(Format.grams(weight, locale), stringResource(R.string.unit_grams), Modifier.testTag("live-weight"), size = 88.sp)
                    Subline("${Format.flow((reading?.flowGramsPerSecond ?: 0.0).coerceIn(0.0, 99.9), locale)} ${stringResource(R.string.unit_grams_per_second)}")
                }
                if (state.canSave) {
                    FilledTonalButton(onClick = onSave, shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag("home-save")) {
                        Text(stringResource(R.string.free_save))
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Controls(state, connected, viewModel)
        }
    }
}

@Composable
private fun Disconnected(retrying: Boolean, onRetry: () -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(stringResource(R.string.home_scale_lost), style = MaterialTheme.typography.bodyLarge)
            if (!retrying) {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = onRetry) { Text(stringResource(R.string.home_reconnect)) }
            } else {
                FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = onRetry) { Text(stringResource(R.string.home_reconnect)) }
            }
        }
    }
}

@Composable
private fun Saved(brew: Brew, state: HomeUiState, bottomInset: Dp, onRate: () -> Unit, onDone: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val g = stringResource(R.string.unit_grams)
    Box(Modifier.fillMaxSize().testTag("free-saved")) {
        EnergyBrewSurface(SurfaceState.DONE, brew.yieldGrams, autoScale(brew.yieldGrams), emptyList(), state.curve, Modifier.matchParentSize(), showMark = false)
        Column(Modifier.fillMaxSize().padding(bottom = bottomInset).padding(horizontal = Spacing.extraLarge, vertical = Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            EnergyHeader(
                stringResource(R.string.free_saved_eyebrow, Format.timer((brew.durationMs / 1000).toInt())),
                stringResource(R.string.free_saved),
                Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
                titleSize = 32.sp,
                trailing = { ModeArt(brew.mode, size = 64.dp) },
            )
            HugeNumber(Format.grams(brew.yieldGrams, locale), g, size = 88.sp)
            Subline(
                listOfNotNull(
                    brew.coffee,
                    "${Format.grams(brew.doseGrams, locale)} $g",
                    stringResource(R.string.ratio_value, Format.ratio(brew.ratio, locale)),
                ).joinToString(" · "),
            )
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                FilledTonalButton(onClick = onRate, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) { Text(stringResource(R.string.brew_rate_now)) }
                Button(onClick = onDone, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) { Text(stringResource(R.string.done)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SaveSheet(state: HomeUiState, water: Double, seconds: Int, onDismiss: () -> Unit, onSave: (FreeBrew) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val g = stringResource(R.string.unit_grams)
    var mode by rememberSaveable { mutableStateOf(if (water < 80) BrewMode.ESPRESSO else BrewMode.FILTER) }
    var dose by rememberSaveable { mutableDoubleStateOf(suggestedDose(mode, water)) }
    var bagId by rememberSaveable { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf(false) }
    val bag = state.bags.find { it.id == bagId }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(start = Spacing.extraLarge, end = Spacing.extraLarge, bottom = Spacing.extraLarge), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            EnergyHeader(
                stringResource(R.string.free_save_summary, "${Format.grams(water, locale)} $g", Format.timer(seconds)),
                stringResource(R.string.free_save),
                titleSize = 28.sp,
            )
            Text(stringResource(R.string.recipe_method), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                listOf(BrewMode.FILTER, BrewMode.ESPRESSO, BrewMode.FRENCH_PRESS).forEach { option ->
                    FilterChip(
                        selected = mode == option,
                        onClick = { mode = option; dose = suggestedDose(option, water) },
                        label = { Text(stringResource(option.label)) },
                    )
                }
            }
            GroupedRows {
                Box {
                    TonalRow(index = 0, count = 2, onClick = { picking = true }, onClickLabel = stringResource(R.string.brew_coffee)) {
                        Text(stringResource(R.string.brew_coffee), Modifier.weight(1f).padding(vertical = Spacing.medium), style = MaterialTheme.typography.titleSmall)
                        Text(bag?.name ?: stringResource(R.string.free_no_coffee), Modifier.padding(end = Spacing.small), color = MaterialTheme.colorScheme.primary)
                    }
                    DropdownMenu(expanded = picking, onDismissRequest = { picking = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.free_no_coffee)) }, onClick = { bagId = null; picking = false })
                        state.bags.forEach { option ->
                            DropdownMenuItem(text = { Text(option.name) }, onClick = { bagId = option.id; picking = false })
                        }
                    }
                }
                StepperRow(
                    stringResource(R.string.recipe_dose),
                    "${Format.grams(dose, locale)} $g",
                    onLess = { dose = (dose - 0.5).coerceAtLeast(0.5) },
                    onMore = { dose += 0.5 },
                    hint = stringResource(R.string.free_ratio, Format.ratio(water / dose, locale)),
                    index = 1,
                    count = 2,
                )
            }
            Button(
                onClick = { onSave(FreeBrew(mode, bag, dose, water, seconds)) },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().height(56.dp).testTag("free-save-confirm"),
            ) { Text(stringResource(R.string.save), style = MaterialTheme.typography.titleMedium) }
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes(), modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.discard)) }
        }
    }
}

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
        Text(label, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
