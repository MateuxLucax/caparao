package dev.mateux.caparao.ui.brew

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mateux.caparao.R
import dev.mateux.caparao.brew.SavePrompt
import dev.mateux.caparao.model.BrewLimits
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.components.GrindInputDialog
import dev.mateux.caparao.ui.components.GroupedRows
import dev.mateux.caparao.ui.components.HugeNumber
import dev.mateux.caparao.ui.components.Stepper
import dev.mateux.caparao.ui.components.StepperDefaults
import dev.mateux.caparao.ui.components.StepperRow
import dev.mateux.caparao.ui.components.wholeGrams
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.TabularFlex
import dev.mateux.caparao.ui.theme.animationsOff
import dev.mateux.caparao.ui.theme.flex
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

class PrepTweakActions(
    val setGrind: (Int) -> Unit = {},
    val stepGrind: (Int) -> Unit = {},
    val stepTemp: (Int) -> Unit = {},
    val changeDose: (Double) -> Unit = {},
    val confirmDose: (Double) -> Unit = {},
    val tare: () -> Unit = {},
    val stepRinseTarget: (Int) -> Unit = {},
    val vibrate: Boolean = false,
)

@Composable
internal fun GrindTweak(state: BrewUiState, actions: PrepTweakActions) {
    val recipe = state.recipe ?: return
    var typing by rememberSaveable { mutableStateOf(false) }
    val name = stringResource(R.string.recipe_grind)
    val celsius = stringResource(R.string.unit_celsius)
    val rows = if (recipe.waterTempCelsius != null) 2 else 1
    GroupedRows(Modifier.padding(top = Spacing.large)) {
        StepperRow(
            name,
            recipe.grind?.toString() ?: "–",
            onLess = { actions.stepGrind(-1) },
            onMore = { actions.stepGrind(1) },
            lessEnabled = (recipe.grind ?: 0) > BrewLimits.GRIND.first,
            moreEnabled = (recipe.grind ?: 0) < BrewLimits.GRIND.last,
            lessModifier = Modifier.testTag("grind-less"),
            moreModifier = Modifier.testTag("grind-more"),
            valueModifier = Modifier.testTag("prep-grind"),
            onValueClick = { typing = true },
            valueClickLabel = stringResource(R.string.prep_grind_type),
            changed = state.activeAdjustment?.grind != null,
            count = rows,
        )
        recipe.waterTempCelsius?.let { temp ->
            StepperRow(
                stringResource(R.string.recipe_temp_short),
                "$temp $celsius",
                onLess = { actions.stepTemp(-1) },
                onMore = { actions.stepTemp(1) },
                lessModifier = Modifier.testTag("temp-less"),
                moreModifier = Modifier.testTag("temp-more"),
                valueModifier = Modifier.testTag("prep-temp"),
                changed = state.activeAdjustment?.waterTempCelsius != null,
                index = 1,
                count = rows,
            )
        }
    }
    if (typing) GrindInputDialog(recipe.grind, onDone = { actions.setGrind(it); typing = false }, onDismiss = { typing = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DoseSheet(state: BrewUiState, onUse: (Double) -> Unit, onDismiss: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val g = stringResource(R.string.unit_grams)
    val start = state.dose ?: return
    var dose by rememberSaveable { mutableDoubleStateOf(start) }
    val name = stringResource(R.string.recipe_dose)
    val haptic = LocalHapticFeedback.current
    fun step(by: Double) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        dose = (((dose + by) * 2).roundToInt() / 2.0).coerceIn(BrewLimits.DOSE_GRAMS)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.extraLarge).padding(bottom = Spacing.large).navigationBarsPadding().testTag("dose-sheet"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            Text(stringResource(R.string.prep_dose_title), style = MaterialTheme.typography.titleLarge)
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.extraLarge) {
                Stepper(
                    name,
                    onLess = { step(-0.5) },
                    onMore = { step(0.5) },
                    modifier = Modifier.padding(Spacing.medium),
                    lessModifier = Modifier.testTag("dose-less"),
                    moreModifier = Modifier.testTag("dose-more"),
                    colors = StepperDefaults.onPrimaryContainerColors(),
                ) {
                    Text(
                        "${Format.grams(dose, locale)} $g",
                        Modifier.widthIn(min = 140.dp).testTag("dose-value"),
                        style = MaterialTheme.typography.displaySmall.merge(TabularFlex).merge(flex(700, 85)),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            val total = Format.grams(dose * state.targetRatio, locale)
            Text(
                stringResource(if (state.mode == BrewMode.ESPRESSO) R.string.adjustment_yield else R.string.adjustment_water, total).capitalized(locale),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                OutlinedButton(onClick = onDismiss, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) {
                    Text(stringResource(R.string.cancel))
                }
                Button(onClick = { onUse(dose) }, shapes = ButtonDefaults.shapes(), enabled = dose != start, modifier = Modifier.weight(1f).height(56.dp).testTag("dose-use")) {
                    Text(stringResource(R.string.prep_dose_use))
                }
            }
        }
    }
}

@Composable
internal fun TrimDose(state: BrewUiState, target: Double, onTare: () -> Unit, onDone: (Double) -> Unit, vibrate: Boolean = false) {
    val locale = LocalConfiguration.current.locales[0]
    val g = stringResource(R.string.unit_grams)
    val weighed = state.dose ?: target
    val difference = Format.grams(abs(weighed - target), locale)
    val progress by animateFloatAsState((state.weightGrams / target).coerceIn(0.0, 1.0).toFloat(), Motion.standard(), label = "trim")
    val reached = state.connected && abs(state.weightGrams - target) < 0.05
    val still = animationsOff()
    val haptic = LocalHapticFeedback.current
    val openedAtDose = remember { reached }
    var latched by remember { mutableStateOf(false) }
    LaunchedEffect(reached) { if (reached) latched = true }
    val pulse = remember { Animatable(1f) }
    val doneScale = remember { Animatable(1f) }
    LaunchedEffect(latched) {
        if (!latched || openedAtDose) return@LaunchedEffect
        if (vibrate) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (still) return@LaunchedEffect
        val bounce = spring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)
        launch {
            pulse.animateTo(1.06f, bounce)
            pulse.animateTo(1f, bounce)
        }
        doneScale.snapTo(1.06f)
        doneScale.animateTo(1f, bounce)
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(Spacing.extraLarge).testTag("trim-dose")) {
        val ringSize = minOf(240.dp, maxHeight * 0.4f)
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(
                stringResource(if (target < weighed) R.string.prep_trim_remove else R.string.prep_trim_add, difference),
                Modifier.testTag("trim-title"),
                style = MaterialTheme.typography.headlineSmall.merge(flex(700, 85)),
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.prep_trim_text),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(ringSize).graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }, contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = 16.dp,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${Format.grams(state.weightGrams, locale)} $g",
                        Modifier.testTag("trim-weight"),
                        style = MaterialTheme.typography.displaySmall.merge(TabularFlex).merge(flex(800)),
                        color = if (state.connected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(stringResource(R.string.weigh_of, Format.grams(target, locale)), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            FilledTonalButton(onClick = onTare, Modifier.padding(top = Spacing.small).height(56.dp).testTag("trim-tare"), enabled = state.connected) {
                Icon(painterResource(R.drawable.ic_tare), null, Modifier.padding(end = Spacing.small))
                Text(stringResource(R.string.tare))
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { onDone(weighedDose(state.connected, state.weightGrams, target)) },
                modifier = Modifier.testTag("trim-done").fillMaxWidth().height(ButtonDefaults.MediumContainerHeight)
                    .graphicsLayer { scaleX = doneScale.value; scaleY = doneScale.value },
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(R.string.done), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
internal fun RinseWater(state: BrewUiState, actions: PrepTweakActions) {
    val locale = LocalConfiguration.current.locales[0]
    val g = stringResource(R.string.unit_grams)
    val target = state.rinseTargetGrams
    val poured = state.rinsePoured
    val progress by animateFloatAsState((poured / target).coerceIn(0.0, 1.0).toFloat(), Motion.standard(), label = "rinse")
    val reached = state.connected && poured >= target
    val haptic = LocalHapticFeedback.current
    val openedAtTarget = remember { reached }
    var latched by remember { mutableStateOf(false) }
    LaunchedEffect(reached) { if (reached) latched = true }
    LaunchedEffect(latched) {
        if (latched && !openedAtTarget && actions.vibrate) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    val description = stringResource(R.string.prep_rinse_poured, wholeGrams(poured, locale), wholeGrams(target, locale))
    Column(
        Modifier.padding(top = Spacing.large).fillMaxWidth().testTag("rinse-ring").clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
            HugeNumber(wholeGrams(poured, locale), g, Modifier.testTag("rinse-poured"), size = 44.sp, color = if (state.connected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                stringResource(R.string.prep_rinse_of, wholeGrams(target, locale)),
                Modifier.padding(bottom = Spacing.small),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearWavyProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
    }
    StepperRow(
        stringResource(R.string.prep_rinse_target),
        "${wholeGrams(target, locale)} $g",
        onLess = { actions.stepRinseTarget(-1) },
        onMore = { actions.stepRinseTarget(1) },
        modifier = Modifier.padding(top = Spacing.medium),
        lessEnabled = target > RINSE_GRAMS.start,
        moreEnabled = target < RINSE_GRAMS.endInclusive,
        lessModifier = Modifier.testTag("rinse-less"),
        moreModifier = Modifier.testTag("rinse-more"),
        valueModifier = Modifier.testTag("rinse-target"),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SaveAdjustmentSheet(state: BrewUiState, prompt: SavePrompt, onAnswer: (Boolean) -> Unit, onDismiss: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val g = stringResource(R.string.unit_grams)
    val c = stringResource(R.string.unit_celsius)
    val changes = listOfNotNull(
        prompt.grind?.let { stringResource(R.string.adjustment_change_grind, it.from?.toString() ?: "–", it.to.toString()) },
        prompt.temp?.let { stringResource(R.string.adjustment_change_temp, it.from?.let { from -> "$from $c" } ?: "–", "${it.to} $c") },
        prompt.dose?.let { stringResource(R.string.adjustment_change_dose, it.from?.let { from -> "${Format.grams(from, locale)} $g" } ?: "–", "${Format.grams(it.to, locale)} $g") },
    ).joinToString(", ").capitalized(locale)
    val bag = state.bags.firstOrNull { it.id == state.bagId }?.name.orEmpty()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.extraLarge).padding(bottom = Spacing.large).navigationBarsPadding().testTag("save-adjustment-sheet"),
            verticalArrangement = Arrangement.spacedBy(Spacing.small),
        ) {
            Text(stringResource(R.string.prep_save_title), style = MaterialTheme.typography.titleLarge)
            Text(changes, Modifier.testTag("save-adjustment-changes"), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.prep_save_text, bag), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().padding(top = Spacing.small), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                OutlinedButton(onClick = { onAnswer(false) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp).testTag("save-adjustment-once")) {
                    Text(stringResource(R.string.prep_save_once))
                }
                Button(onClick = { onAnswer(true) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp).testTag("save-adjustment-save")) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}

private fun String.capitalized(locale: Locale) = replaceFirstChar { it.titlecase(locale) }
